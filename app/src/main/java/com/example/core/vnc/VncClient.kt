package com.example.core.vnc

import android.graphics.Bitmap
import android.graphics.Color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder

sealed class VncConnectionState {
    data object Disconnected : VncConnectionState()
    data class Connecting(val host: String, val port: Int) : VncConnectionState()
    data class Connected(val desktopName: String, val width: Int, val height: Int, val host: String, val port: Int) : VncConnectionState()
    data class Error(val message: String) : VncConnectionState()
}

/**
 * Lightweight native TCP RFB 3.3 / 3.8 VNC client (Raw + CopyRect encodings, 32-bit true color).
 * Renders live Linux desktop frames directly into an Android Bitmap with zero external viewer app.
 */
class VncClient(private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<VncConnectionState>(VncConnectionState.Disconnected)
    val state: StateFlow<VncConnectionState> = _state.asStateFlow()

    private val _frameVersion = MutableStateFlow(0L)
    val frameVersion: StateFlow<Long> = _frameVersion.asStateFlow()

    @Volatile
    var framebuffer: Bitmap? = null
        private set

    private var socket: Socket? = null
    private var output: DataOutputStream? = null
    private var readerJob: Job? = null

    @Volatile
    private var running = false

    fun connect(host: String = "127.0.0.1", port: Int = 5901) {
        disconnect()
        running = true
        _state.value = VncConnectionState.Connecting(host, port)

        readerJob = scope.launch(Dispatchers.IO) {
            try {
                val sock = Socket()
                sock.connect(InetSocketAddress(host, port), 5000)
                sock.tcpNoDelay = true
                socket = sock

                val din = DataInputStream(BufferedInputStream(sock.getInputStream(), 64 * 1024))
                val dout = DataOutputStream(sock.getOutputStream())
                output = dout

                // 1. ProtocolVersion handshake
                val serverVerBytes = ByteArray(12)
                din.readFully(serverVerBytes)
                val serverVer = String(serverVerBytes, Charsets.US_ASCII)
                val minor = if (serverVer.startsWith("RFB 003.008") || serverVer.startsWith("RFB 003.007")) 8 else 3
                val clientVer = if (minor == 8) "RFB 003.008\n" else "RFB 003.003\n"
                dout.write(clientVer.toByteArray(Charsets.US_ASCII))
                dout.flush()

                // 2. Security handshake
                if (minor >= 7) {
                    val numTypes = din.readUnsignedByte()
                    if (numTypes == 0) {
                        val reasonLen = din.readInt().coerceIn(0, 1024)
                        val reason = ByteArray(reasonLen).also { din.readFully(it) }
                        throw IllegalStateException("VNC rejected: ${String(reason)}")
                    }
                    val types = ByteArray(numTypes).also { din.readFully(it) }
                    if (!types.contains(1.toByte())) {
                        throw IllegalStateException("Server requires VNC password auth. Start TigerVNC with -SecurityTypes None on localhost.")
                    }
                    dout.writeByte(1) // SecurityType = None
                    dout.flush()
                    val secResult = din.readInt()
                    if (secResult != 0) {
                        throw IllegalStateException("VNC security handshake failed ($secResult)")
                    }
                } else {
                    val secType = din.readInt()
                    if (secType != 1) {
                        throw IllegalStateException("Unsupported RFB 3.3 auth type ($secType). Use -SecurityTypes None on localhost.")
                    }
                }

                // 3. ClientInit (shared = 1)
                dout.writeByte(1)
                dout.flush()

                // 4. ServerInit
                val width = din.readUnsignedShort()
                val height = din.readUnsignedShort()
                val pixelFormat = ByteArray(16).also { din.readFully(it) } // ignore, we set our own
                val nameLen = din.readInt().coerceIn(0, 256)
                val nameBytes = ByteArray(nameLen).also { din.readFully(it) }
                val desktopName = String(nameBytes, Charsets.UTF_8).ifBlank { "Linux Desktop" }

                val bmp = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.rgb(10, 14, 20))
                framebuffer = bmp
                _state.value = VncConnectionState.Connected(desktopName, width, height, host, port)

                // 5. SetPixelFormat (32-bit true color, BGRA little-endian compatible)
                synchronized(dout) {
                    dout.writeByte(0) // msg type SetPixelFormat
                    dout.write(ByteArray(3)) // padding
                    dout.writeByte(32) // bits per pixel
                    dout.writeByte(24) // depth
                    dout.writeByte(0) // bigEndianFlag = 0 (little endian)
                    dout.writeByte(1) // trueColorFlag = 1
                    dout.writeShort(255) // redMax
                    dout.writeShort(255) // greenMax
                    dout.writeShort(255) // blueMax
                    dout.writeByte(16) // redShift
                    dout.writeByte(8) // greenShift
                    dout.writeByte(0) // blueShift
                    dout.write(ByteArray(3)) // padding
                    // 6. SetEncodings: Raw (0), CopyRect (1)
                    dout.writeByte(2)
                    dout.writeByte(0)
                    dout.writeShort(2)
                    dout.writeInt(0) // Raw
                    dout.writeInt(1) // CopyRect
                    dout.flush()
                }

                // Request full initial frame
                requestUpdate(dout, incremental = false, x = 0, y = 0, w = width, h = height)

                val pixelRowScratch = IntArray(width * 64)
                var rawScratch = ByteArray(width * 64 * 4)
                while (running) {
                    val msgType = din.readUnsignedByte()
                    when (msgType) {
                        0 -> { // FramebufferUpdate
                            din.readUnsignedByte() // padding
                            val numRects = din.readUnsignedShort()
                            for (r in 0 until numRects) {
                                val rx = din.readUnsignedShort()
                                val ry = din.readUnsignedShort()
                                val rw = din.readUnsignedShort()
                                val rh = din.readUnsignedShort()
                                val encoding = din.readInt()
                                if (encoding == 0 && rw > 0 && rh > 0) {
                                    // Raw 32-bit BGRA pixels (reusing scratch buffers to avoid GC lag)
                                    val count = rw * rh
                                    val byteCount = count * 4
                                    val raw = if (byteCount <= rawScratch.size) rawScratch else ByteArray(byteCount).also { rawScratch = it }
                                    din.readFully(raw, 0, byteCount)
                                    val bb = ByteBuffer.wrap(raw, 0, byteCount).order(ByteOrder.LITTLE_ENDIAN)
                                    val pixels = if (count <= pixelRowScratch.size) pixelRowScratch else IntArray(count)
                                    for (i in 0 until count) {
                                        pixels[i] = bb.getInt() or (0xFF shl 24)
                                    }
                                    synchronized(bmp) {
                                        if (rx + rw <= bmp.width && ry + rh <= bmp.height) {
                                            bmp.setPixels(pixels, 0, rw, rx, ry, rw, rh)
                                        }
                                    }
                                } else if (encoding == 1 && rw > 0 && rh > 0) {
                                    // CopyRect
                                    val srcX = din.readUnsignedShort()
                                    val srcY = din.readUnsignedShort()
                                    synchronized(bmp) {
                                        if (srcX + rw <= bmp.width && srcY + rh <= bmp.height &&
                                            rx + rw <= bmp.width && ry + rh <= bmp.height
                                        ) {
                                            val region = if (rw * rh <= pixelRowScratch.size) pixelRowScratch else IntArray(rw * rh)
                                            bmp.getPixels(region, 0, rw, srcX, srcY, rw, rh)
                                            bmp.setPixels(region, 0, rw, rx, ry, rw, rh)
                                        }
                                    }
                                }
                            }
                            _frameVersion.update { it + 1L }
                            requestUpdate(dout, incremental = true, x = 0, y = 0, w = width, h = height)
                        }
                        1 -> { // SetColorMapEntries (skip)
                            din.readUnsignedByte()
                            din.readUnsignedShort()
                            val count = din.readUnsignedShort()
                            din.skipBytes(count * 6)
                        }
                        2 -> { /* Bell — ignore */ }
                        3 -> { // ServerCutText (skip)
                            din.skipBytes(3)
                            val len = din.readInt().coerceIn(0, 1024 * 1024)
                            din.skipBytes(len)
                        }
                        else -> Unit
                    }
                }
            } catch (e: Exception) {
                if (running) {
                    _state.value = VncConnectionState.Error(
                        e.message ?: "Could not connect to VNC at $host:$port",
                    )
                }
            } finally {
                running = false
                runCatching { socket?.close() }
                socket = null
                output = null
            }
        }
    }

    fun sendPointer(x: Int, y: Int, buttonMask: Int) {
        val dout = output ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                synchronized(dout) {
                    dout.writeByte(5) // PointerEvent
                    dout.writeByte(buttonMask and 0xFF)
                    dout.writeShort(x.coerceIn(0, 65535))
                    dout.writeShort(y.coerceIn(0, 65535))
                    dout.flush()
                }
            }
        }
    }

    fun sendKey(keySym: Int, down: Boolean) {
        val dout = output ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                synchronized(dout) {
                    dout.writeByte(4) // KeyEvent
                    dout.writeByte(if (down) 1 else 0)
                    dout.writeShort(0) // padding
                    dout.writeInt(keySym)
                    dout.flush()
                }
            }
        }
    }

    fun sendKeyTap(keySym: Int) {
        if (keySym == 0) return
        val dout = output ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                synchronized(dout) {
                    dout.writeByte(4)
                    dout.writeByte(1)
                    dout.writeShort(0)
                    dout.writeInt(keySym)
                    dout.writeByte(4)
                    dout.writeByte(0)
                    dout.writeShort(0)
                    dout.writeInt(keySym)
                    dout.flush()
                }
            }
        }
    }

    fun disconnect() {
        running = false
        readerJob?.cancel()
        readerJob = null
        runCatching { socket?.close() }
        socket = null
        output = null
        if (_state.value !is VncConnectionState.Disconnected) {
            _state.value = VncConnectionState.Disconnected
        }
    }

    private fun requestUpdate(dout: DataOutputStream, incremental: Boolean, x: Int, y: Int, w: Int, h: Int) {
        synchronized(dout) {
            dout.writeByte(3) // FramebufferUpdateRequest
            dout.writeByte(if (incremental) 1 else 0)
            dout.writeShort(x)
            dout.writeShort(y)
            dout.writeShort(w)
            dout.writeShort(h)
            dout.flush()
        }
    }
}

package com.example.ui.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.vnc.VncClient
import com.example.core.vnc.VncConnectionState
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun VncAppWindow(
    vncClient: VncClient,
    isRootAvailable: Boolean,
    hasInstalledDistro: Boolean,
    onStartRootedGui: () -> Unit,
    onOpenDistros: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by vncClient.state.collectAsStateWithLifecycle()
    val frameVersion by vncClient.frameVersion.collectAsStateWithLifecycle()
    var hostPortText by remember { mutableStateOf("127.0.0.1:5901") }
    var rightClickMode by remember { mutableStateOf(false) }
    var showAdvancedPipe by remember { mutableStateOf(false) }

    fun parseAndAttach() {
        val parts = hostPortText.trim().split(":")
        val host = parts.getOrNull(0).orEmpty().ifBlank { "127.0.0.1" }
        val port = parts.getOrNull(1)?.toIntOrNull() ?: 5901
        vncClient.connect(host, port)
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // On-Device Local Display Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = when (val cur = state) {
                    is VncConnectionState.Connected -> "On-Device Display · ${cur.width}×${cur.height}"
                    is VncConnectionState.Connecting -> "Attaching to phone display pipe…"
                    else -> "On-Device Linux Display"
                },
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            if (state is VncConnectionState.Connected) {
                IconButton(
                    onClick = { rightClickMode = !rightClickMode },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mouse,
                        contentDescription = if (rightClickMode) "Right-click mode active" else "Left-click mode active",
                        tint = if (rightClickMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp),
                    )
                }
                IconButton(
                    onClick = { vncClient.disconnect() },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(Icons.Outlined.LinkOff, contentDescription = "Close local display", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(17.dp))
                }
            } else {
                OutlinedButton(
                    onClick = { showAdvancedPipe = !showAdvancedPipe },
                ) {
                    Text(if (showAdvancedPipe) "Hide Pipe" else "Loopback", fontSize = 11.sp)
                }
            }
        }
        if (showAdvancedPipe && state !is VncConnectionState.Connected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    BasicTextField(
                        value = hostPortText,
                        onValueChange = { hostPortText = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Button(
                    onClick = { parseAndAttach() },
                    modifier = Modifier.testTag("vnc_connect_button"),
                ) {
                    Text("Attach", fontSize = 12.sp)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when (val s = state) {
            is VncConnectionState.Connected -> {
                val bmp = vncClient.framebuffer
                if (bmp != null) {
                    val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().background(androidx.compose.ui.graphics.Color.Black)) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(s.width, s.height, rightClickMode) {
                                    detectTapGestures { offset ->
                                        val cw = size.width.toFloat().coerceAtLeast(1f)
                                        val ch = size.height.toFloat().coerceAtLeast(1f)
                                        val scale = minOf(cw / s.width.coerceAtLeast(1), ch / s.height.coerceAtLeast(1))
                                        val drawW = s.width * scale
                                        val drawH = s.height * scale
                                        val left = (cw - drawW) / 2f
                                        val top = (ch - drawH) / 2f
                                        val remoteX = (((offset.x - left) / drawW.coerceAtLeast(1f)) * s.width).toInt().coerceIn(0, s.width)
                                        val remoteY = (((offset.y - top) / drawH.coerceAtLeast(1f)) * s.height).toInt().coerceIn(0, s.height)
                                        val mask = if (rightClickMode) 4 else 1
                                        vncClient.sendPointer(remoteX, remoteY, mask)
                                        vncClient.sendPointer(remoteX, remoteY, 0)
                                    }
                                },
                        ) {
                            // Touch frameVersion so Compose redraws on incoming local framebuffer updates
                            val tick = frameVersion
                            if (tick >= 0L) {
                                val scale = minOf(size.width / bmp.width.coerceAtLeast(1), size.height / bmp.height.coerceAtLeast(1))
                                val drawW = (bmp.width * scale).toInt().coerceAtLeast(1)
                                val drawH = (bmp.height * scale).toInt().coerceAtLeast(1)
                                val left = ((size.width - drawW) / 2f).toInt()
                                val top = ((size.height - drawH) / 2f).toInt()
                                synchronized(bmp) {
                                    drawImage(
                                        image = imageBitmap,
                                        srcOffset = IntOffset.Zero,
                                        srcSize = IntSize(bmp.width, bmp.height),
                                        dstOffset = IntOffset(left, top),
                                        dstSize = IntSize(drawW, drawH),
                                        filterQuality = FilterQuality.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            is VncConnectionState.Connecting -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator()
                        Text("Starting on-device Linux display surface…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            is VncConnectionState.Error, VncConnectionState.Disconnected -> {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DesktopWindows,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(44.dp),
                        )
                        Text("On-Device Linux Display Surface", style = MaterialTheme.typography.titleMedium)
                        if (s is VncConnectionState.Error) {
                            Text(
                                text = s.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                            )
                        } else {
                            Text(
                                text = "Renders your rooted local XFCE4 Linux desktop straight onto this phone screen over an internal loopback pipe. Zero remote PCs, zero external viewer apps, zero network traffic.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        if (isRootAvailable && hasInstalledDistro) {
                            Button(onClick = onStartRootedGui) {
                                Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Start On-Device XFCE4 Desktop")
                            }
                        } else {
                            OutlinedButton(onClick = onOpenDistros) {
                                Text(if (!hasInstalledDistro) "Install Alpine / Ubuntu First" else "Configure Root / Distro")
                            }
                        }
                    }
                }
            }
        }
    }
}

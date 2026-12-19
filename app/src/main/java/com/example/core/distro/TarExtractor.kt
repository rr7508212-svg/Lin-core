package com.example.core.distro

import android.system.Os
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

data class ExtractProgress(
    val filesExtracted: Int,
    val bytesWritten: Long,
    val currentEntry: String,
)

/**
 * Pure-Kotlin POSIX/USTAR + GNU LongLink tar/tar.gz extractor with strict path traversal protection.
 */
object TarExtractor {
    private const val BLOCK_SIZE = 512

    fun extract(
        inputStream: InputStream,
        destinationDir: File,
        isGzipped: Boolean = true,
        isCancelled: () -> Boolean = { false },
        onProgress: (ExtractProgress) -> Unit = {},
    ): ExtractProgress {
        destinationDir.mkdirs()
        val canonicalDest = destinationDir.canonicalPath

        val buffered = BufferedInputStream(inputStream, 64 * 1024)
        val tarStream: InputStream = if (isGzipped) GZIPInputStream(buffered, 64 * 1024) else buffered

        val header = ByteArray(BLOCK_SIZE)
        val copyBuffer = ByteArray(32 * 1024)
        var pendingLongName: String? = null
        var pendingLongLink: String? = null
        var filesExtracted = 0
        var totalBytesWritten = 0L

        tarStream.use { stream ->
            while (true) {
                if (isCancelled()) {
                    throw InterruptedException("Extraction cancelled")
                }

                val readHeader = readFully(stream, header, BLOCK_SIZE)
                if (readHeader < BLOCK_SIZE || isAllZero(header)) {
                    break
                }

                val rawName = readString(header, 0, 100)
                val mode = parseOctal(header, 100, 8)
                val size = parseOctal(header, 124, 12)
                val typeFlag = header[156].toInt().toChar()
                val rawLinkName = readString(header, 157, 100)
                val magic = readString(header, 257, 6)
                val prefix = if (magic.startsWith("ustar")) readString(header, 345, 155) else ""

                // Handle GNU LongName / LongLink metadata entries
                if (typeFlag == 'L') {
                    val data = readExactBytes(stream, size)
                    skipPadding(stream, size)
                    pendingLongName = String(data, Charsets.UTF_8).trimEnd('\u0000', '\n')
                    continue
                }
                if (typeFlag == 'K') {
                    val data = readExactBytes(stream, size)
                    skipPadding(stream, size)
                    pendingLongLink = String(data, Charsets.UTF_8).trimEnd('\u0000', '\n')
                    continue
                }
                // Skip PAX extended headers safely
                if (typeFlag == 'x' || typeFlag == 'g') {
                    skipFully(stream, size)
                    skipPadding(stream, size)
                    continue
                }

                val fullName = pendingLongName ?: if (prefix.isNotEmpty()) "$prefix/$rawName" else rawName
                val linkTarget = pendingLongLink ?: rawLinkName
                pendingLongName = null
                pendingLongLink = null

                val normalizedName = fullName.removePrefix("./").trimStart('/')
                if (normalizedName.isEmpty()) {
                    skipFully(stream, size)
                    skipPadding(stream, size)
                    continue
                }

                // Strict zip-slip protection
                val outFile = File(destinationDir, normalizedName)
                val canonicalOut = outFile.canonicalPath
                if (canonicalOut != canonicalDest && !canonicalOut.startsWith("$canonicalDest${File.separator}")) {
                    skipFully(stream, size)
                    skipPadding(stream, size)
                    continue
                }

                when (typeFlag) {
                    '5' -> {
                        outFile.mkdirs()
                        applyPermissions(outFile, mode)
                    }
                    '2' -> {
                        // Symlink
                        outFile.parentFile?.mkdirs()
                        runCatching {
                            if (outFile.exists()) outFile.delete()
                            Os.symlink(linkTarget, outFile.absolutePath)
                        }
                    }
                    '1' -> {
                        // Hardlink fallback: only link inside rootfs
                        val targetFile = File(destinationDir, linkTarget.removePrefix("./").trimStart('/'))
                        val targetCanon = runCatching { targetFile.canonicalPath }.getOrNull()
                        if (targetCanon != null && targetCanon.startsWith("$canonicalDest${File.separator}")) {
                            outFile.parentFile?.mkdirs()
                            runCatching {
                                if (outFile.exists()) outFile.delete()
                                Os.link(targetFile.absolutePath, outFile.absolutePath)
                            }
                        }
                    }
                    '0', '\u0000' -> {
                        outFile.parentFile?.mkdirs()
                        var remaining = size
                        FileOutputStream(outFile).use { fos ->
                            while (remaining > 0L) {
                                val toRead = minOf(remaining, copyBuffer.size.toLong()).toInt()
                                val n = stream.read(copyBuffer, 0, toRead)
                                if (n <= 0) break
                                fos.write(copyBuffer, 0, n)
                                remaining -= n
                                totalBytesWritten += n
                            }
                        }
                        if (remaining > 0L) skipFully(stream, remaining)
                        applyPermissions(outFile, mode)
                        filesExtracted++
                    }
                    else -> {
                        // Device nodes / FIFOs cannot be created unprivileged; skip safely
                        skipFully(stream, size)
                    }
                }

                skipPadding(stream, size)
                if (filesExtracted % 40 == 0) {
                    onProgress(ExtractProgress(filesExtracted, totalBytesWritten, normalizedName))
                }
            }
        }

        val finalProgress = ExtractProgress(filesExtracted, totalBytesWritten, "Done")
        onProgress(finalProgress)
        return finalProgress
    }

    private fun applyPermissions(file: File, mode: Long) {
        val masked = (mode and 0x1FFL).toInt()
        if (masked == 0) return
        val chmodOk = runCatching {
            Os.chmod(file.absolutePath, masked)
            true
        }.getOrDefault(false)
        if (!chmodOk) {
            if ((masked and 0x40) != 0) file.setExecutable(true, false)
            if ((masked and 0x80) != 0) file.setWritable(true, true)
            if ((masked and 0x100) != 0) file.setReadable(true, false)
        }
    }

    private fun readFully(stream: InputStream, buffer: ByteArray, length: Int): Int {
        var total = 0
        while (total < length) {
            val n = stream.read(buffer, total, length - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    private fun readExactBytes(stream: InputStream, size: Long): ByteArray {
        val len = size.coerceIn(0L, 65536L).toInt()
        val data = ByteArray(len)
        readFully(stream, data, len)
        if (size > len) skipFully(stream, size - len)
        return data
    }

    private fun skipFully(stream: InputStream, count: Long) {
        var remaining = count
        while (remaining > 0L) {
            val skipped = stream.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                if (stream.read() < 0) break
                remaining--
            }
        }
    }

    private fun skipPadding(stream: InputStream, entrySize: Long) {
        val mod = entrySize % BLOCK_SIZE
        if (mod != 0L) {
            skipFully(stream, BLOCK_SIZE - mod)
        }
    }

    private fun isAllZero(block: ByteArray): Boolean {
        for (b in block) {
            if (b.toInt() != 0) return false
        }
        return true
    }

    private fun readString(buffer: ByteArray, offset: Int, length: Int): String {
        var end = offset
        val limit = offset + length
        while (end < limit && buffer[end].toInt() != 0) {
            end++
        }
        return String(buffer, offset, end - offset, Charsets.UTF_8).trim()
    }

    private fun parseOctal(buffer: ByteArray, offset: Int, length: Int): Long {
        var result = 0L
        val limit = offset + length
        var i = offset
        while (i < limit && (buffer[i] == ' '.code.toByte() || buffer[i] == 0.toByte())) {
            i++
        }
        while (i < limit) {
            val b = buffer[i].toInt()
            if (b == 0 || b == ' '.code) break
            if (b in '0'.code..'7'.code) {
                result = (result shl 3) + (b - '0'.code)
            }
            i++
        }
        return result
    }
}

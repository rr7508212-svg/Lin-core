package com.example

import com.example.core.distro.DistroCatalog
import com.example.core.distro.TarExtractor
import com.example.core.kernel.KernelTelemetry
import com.example.core.kernel.formatBytes
import com.example.core.shell.AnsiParser
import com.example.ui.theme.terminalPaletteById
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPOutputStream

class LinCoreUnitTest {

    @Test
    fun `arch mapping resolves real Linux targets`() {
        assertEquals("aarch64", KernelTelemetry.mapToAlpineArch("arm64-v8a"))
        assertEquals("x86_64", KernelTelemetry.mapToAlpineArch("x86_64"))
        assertEquals("armv7", KernelTelemetry.mapToAlpineArch("armeabi-v7a"))
        assertEquals("arm64", KernelTelemetry.mapToUbuntuArch("arm64-v8a"))
        assertEquals("amd64", KernelTelemetry.mapToUbuntuArch("x86_64"))
    }

    @Test
    fun `distro catalog generates architecture-matched HTTPS urls`() {
        val alpine = DistroCatalog.findById("alpine-3.21")!!
        val url = alpine.downloadUrlProvider("arm64-v8a")
        assertTrue(url.startsWith("https://dl-cdn.alpinelinux.org/"))
        assertTrue(url.contains("aarch64"))
    }

    @Test
    fun `ansi parser strips escape codes and preserves styled text`() {
        val raw = "\u001B[1;32mLinCore\u001B[0m \u001B[36mready\u001B[0m"
        assertEquals("LinCore ready", AnsiParser.stripAnsi(raw))
        val parsed = AnsiParser.parse(raw, terminalPaletteById("obsidian"))
        assertEquals("LinCore ready", parsed.text)
        assertTrue(parsed.spanStyles.isNotEmpty())
    }

    @Test
    fun `tar extractor unpacks regular file and blocks path traversal`() {
        val tarBytes = ByteArrayOutputStream().apply {
            writeTarEntry("etc/hello.txt", "hello linux\n".toByteArray(Charsets.UTF_8))
            writeTarEntry("../../escape.txt", "nope".toByteArray(Charsets.UTF_8))
            // Two zero blocks end tar archive
            write(ByteArray(1024))
        }.toByteArray()

        val gzBytes = ByteArrayOutputStream().apply {
            GZIPOutputStream(this).use { it.write(tarBytes) }
        }.toByteArray()

        val tempDir = Files.createTempDirectory("lincore_tar_test").toFile()
        try {
            val result = TarExtractor.extract(ByteArrayInputStream(gzBytes), tempDir, isGzipped = true)
            assertEquals(1, result.filesExtracted)
            assertEquals("hello linux\n", File(tempDir, "etc/hello.txt").readText())
            assertFalse(File(tempDir.parentFile, "escape.txt").exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `byte formatting is human readable`() {
        assertEquals("512 B", formatBytes(512))
        assertEquals("1.0 KB", formatBytes(1024))
        assertEquals("2.0 MB", formatBytes(2 * 1024 * 1024))
    }

    private fun ByteArrayOutputStream.writeTarEntry(name: String, content: ByteArray) {
        val header = ByteArray(512)
        name.toByteArray(Charsets.UTF_8).copyInto(header, 0)
        "0000644\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 100)
        "0000000\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 108)
        "0000000\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 116)
        String.format("%011o\u0000", content.size).toByteArray(Charsets.US_ASCII).copyInto(header, 124)
        "00000000000\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 136)
        // Checksum field filled with spaces while computing
        for (i in 148 until 156) header[i] = ' '.code.toByte()
        header[156] = '0'.code.toByte()
        "ustar\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 257)
        "00".toByteArray(Charsets.US_ASCII).copyInto(header, 263)

        val checksum = header.sumOf { it.toInt() and 0xFF }
        String.format("%06o\u0000 ", checksum).toByteArray(Charsets.US_ASCII).copyInto(header, 148)

        write(header)
        write(content)
        val remainder = content.size % 512
        if (remainder != 0) write(ByteArray(512 - remainder))
    }
}

package com.example

import com.example.core.winapps.PeInspector
import com.example.core.winapps.WindowsFileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PeInspectorTest {
    @get:Rule
    val tempDir = TemporaryFolder()

    @Test
    fun detectsValidPe32PlusX64GuiExecutable() {
        val exe = tempDir.newFile("sample_x64.exe")
        val bytes = ByteArray(512)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        // DOS MZ header
        bytes[0] = 0x4D
        bytes[1] = 0x5A
        buf.putInt(0x3C, 0x80) // e_lfanew
        // PE\0\0
        bytes[0x80] = 'P'.code.toByte()
        bytes[0x81] = 'E'.code.toByte()
        // COFF header
        buf.putShort(0x84, 0x8664.toShort()) // x86_64
        buf.putShort(0x86, 5) // 5 sections
        buf.putShort(0x94, 0x70) // optional header size
        buf.putShort(0x96, 0x0002) // executable
        // Optional header PE32+
        buf.putShort(0x98, 0x020B)
        buf.putShort(0x98 + 68, 2) // Windows GUI subsystem
        exe.writeBytes(bytes)

        val report = PeInspector.inspect(exe)
        assertTrue(report.isValidBinary)
        assertEquals(WindowsFileKind.PE_EXE, report.kind)
        assertEquals("x86_64", report.architecture)
        assertEquals("GUI", report.subsystem)
        assertEquals(5, report.sectionCount)
        assertEquals("Box64 + Wine", report.recommendedRunner)
    }

    @Test
    fun detectsValidMsiOleMagic() {
        val msi = tempDir.newFile("installer.msi")
        val bytes = ByteArray(128)
        byteArrayOf(
            0xD0.toByte(), 0xCF.toByte(), 0x11.toByte(), 0xE0.toByte(),
            0xA1.toByte(), 0xB1.toByte(), 0x1A.toByte(), 0xE1.toByte(),
        ).copyInto(bytes)
        msi.writeBytes(bytes)

        val report = PeInspector.inspect(msi)
        assertTrue(report.isValidBinary)
        assertEquals(WindowsFileKind.MSI_INSTALLER, report.kind)
    }

    @Test
    fun rejectsHtmlErrorPageWithExeExtension() {
        val fake = tempDir.newFile("broken.exe")
        fake.writeText("<html><body>404 Not Found - some long error response padding text to exceed 64 bytes</body></html>")

        val report = PeInspector.inspect(fake)
        assertFalse(report.isValidBinary)
        assertEquals("Non-PE", report.architecture)
        assertTrue(report.compatibilityNote.contains("HTML, not an exe", ignoreCase = true))
    }

    @Test
    fun detectsWindowsPackageExtensions() {
        assertTrue(PeInspector.isWindowsPackageFile("7z-x64.exe"))
        assertTrue(PeInspector.isWindowsPackageFile("putty.MSI"))
        assertFalse(PeInspector.isWindowsPackageFile("script.sh"))
    }
}

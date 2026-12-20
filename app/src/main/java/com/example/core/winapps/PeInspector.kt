package com.example.core.winapps

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

enum class WindowsFileKind {
    PE_EXE,
    PE_DLL,
    MSI_INSTALLER,
    ZIP_PORTABLE,
    UNKNOWN,
}

data class PeInspectionReport(
    val file: File,
    val fileName: String,
    val sizeBytes: Long,
    val kind: WindowsFileKind,
    val isValidBinary: Boolean,
    val bitness: String,
    val architecture: String,
    val subsystem: String,
    val sectionCount: Int,
    val sha256Short: String,
    val compatibilityNote: String,
    val recommendedRunner: String,
) {
    val badgeLabel: String
        get() = when (kind) {
            WindowsFileKind.MSI_INSTALLER -> "MSI Installer"
            WindowsFileKind.ZIP_PORTABLE -> "Portable ZIP"
            WindowsFileKind.PE_EXE, WindowsFileKind.PE_DLL ->
                if (isValidBinary) "$bitness $architecture · $subsystem" else "Invalid PE"
            WindowsFileKind.UNKNOWN -> "Binary"
        }
}

/**
 * Pure-Kotlin Windows PE (EXE/DLL) and MSI (OLE Compound File) binary inspector.
 * Reads real headers from disk without executing any untrusted code.
 */
object PeInspector {
    private val MSI_MAGIC = byteArrayOf(
        0xD0.toByte(), 0xCF.toByte(), 0x11.toByte(), 0xE0.toByte(),
        0xA1.toByte(), 0xB1.toByte(), 0x1A.toByte(), 0xE1.toByte(),
    )

    fun isWindowsPackageFile(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".exe") || lower.endsWith(".msi") || lower.endsWith(".msix")
    }

    fun inspect(file: File): PeInspectionReport {
        val lower = file.name.lowercase()
        val size = if (file.exists()) file.length() else 0L
        val shaShort = if (file.exists() && file.length() in 1L..(128L * 1024L * 1024L)) {
            computeSha256Short(file)
        } else if (file.exists()) {
            "large-file"
        } else {
            "missing"
        }

        if (!file.exists() || size < 64L) {
            return PeInspectionReport(
                file = file,
                fileName = file.name,
                sizeBytes = size,
                kind = if (lower.endsWith(".msi")) WindowsFileKind.MSI_INSTALLER else WindowsFileKind.UNKNOWN,
                isValidBinary = false,
                bitness = "Unknown",
                architecture = "Unknown",
                subsystem = "Unknown",
                sectionCount = 0,
                sha256Short = shaShort,
                compatibilityNote = "File is missing or too small to contain valid Windows headers.",
                recommendedRunner = "Re-download file",
            )
        }

        if (lower.endsWith(".zip")) {
            return PeInspectionReport(
                file = file,
                fileName = file.name,
                sizeBytes = size,
                kind = WindowsFileKind.ZIP_PORTABLE,
                isValidBinary = true,
                bitness = "Archive",
                architecture = "Windows",
                subsystem = "ZIP",
                sectionCount = 0,
                sha256Short = shaShort,
                compatibilityNote = "Portable Windows archive. Extract in Files or run its .exe via Wine / Winlator.",
                recommendedRunner = "Extract → Wine / Winlator",
            )
        }

        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val head = ByteArray(8)
                raf.readFully(head)

                if (head.contentEquals(MSI_MAGIC) || lower.endsWith(".msi")) {
                    val validMsi = head.contentEquals(MSI_MAGIC)
                    return@use PeInspectionReport(
                        file = file,
                        fileName = file.name,
                        sizeBytes = size,
                        kind = WindowsFileKind.MSI_INSTALLER,
                        isValidBinary = validMsi,
                        bitness = "Installer",
                        architecture = "Windows MSI",
                        subsystem = "msiexec",
                        sectionCount = 0,
                        sha256Short = shaShort,
                        compatibilityNote = if (validMsi) {
                            "Valid Windows Installer (.msi) package. Install with Wine using `msiexec /i` or inside Winlator."
                        } else {
                            "Has .msi extension, but OLE Compound File magic bytes were not detected."
                        },
                        recommendedRunner = "Wine (msiexec /i) / Winlator",
                    )
                }

                // Check DOS MZ signature (0x4D, 0x5A)
                if (head[0] != 0x4D.toByte() || head[1] != 0x5A.toByte()) {
                    val sampleLen = size.coerceAtMost(256L).toInt()
                    val sample = ByteArray(sampleLen)
                    raf.seek(0L)
                    raf.readFully(sample)
                    val reason = describeNonPeContent(sample)
                    return@use PeInspectionReport(
                        file = file,
                        fileName = file.name,
                        sizeBytes = size,
                        kind = WindowsFileKind.PE_EXE,
                        isValidBinary = false,
                        bitness = "Invalid",
                        architecture = "Non-PE",
                        subsystem = "Unknown",
                        sectionCount = 0,
                        sha256Short = shaShort,
                        compatibilityNote = reason,
                        recommendedRunner = "Use a direct .exe/.msi download link",
                    )
                }

                // e_lfanew at offset 0x3C (little-endian uint32)
                raf.seek(0x3C)
                val peOffsetBytes = ByteArray(4)
                raf.readFully(peOffsetBytes)
                val peOffset = ByteBuffer.wrap(peOffsetBytes).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
                if (peOffset < 0x40 || peOffset + 24 > size) {
                    return@use PeInspectionReport(
                        file = file,
                        fileName = file.name,
                        sizeBytes = size,
                        kind = WindowsFileKind.PE_EXE,
                        isValidBinary = false,
                        bitness = "DOS",
                        architecture = "16-bit",
                        subsystem = "MZ",
                        sectionCount = 0,
                        sha256Short = shaShort,
                        compatibilityNote = "Legacy DOS executable (no PE header found).",
                        recommendedRunner = "DOSBox",
                    )
                }

                raf.seek(peOffset)
                val peSig = ByteArray(4)
                raf.readFully(peSig)
                if (peSig[0] != 'P'.code.toByte() || peSig[1] != 'E'.code.toByte() ||
                    peSig[2] != 0.toByte() || peSig[3] != 0.toByte()
                ) {
                    return@use PeInspectionReport(
                        file = file,
                        fileName = file.name,
                        sizeBytes = size,
                        kind = WindowsFileKind.PE_EXE,
                        isValidBinary = false,
                        bitness = "Unknown",
                        architecture = "Unknown",
                        subsystem = "Unknown",
                        sectionCount = 0,
                        sha256Short = shaShort,
                        compatibilityNote = "Invalid PE signature at offset 0x${peOffset.toString(16)}.",
                        recommendedRunner = "Re-download file",
                    )
                }

                // COFF Header (20 bytes)
                val coffBytes = ByteArray(20)
                raf.readFully(coffBytes)
                val coff = ByteBuffer.wrap(coffBytes).order(ByteOrder.LITTLE_ENDIAN)
                val machine = coff.short.toInt() and 0xFFFF
                val sectionCount = coff.short.toInt() and 0xFFFF
                coff.position(16)
                val optionalHeaderSize = coff.short.toInt() and 0xFFFF
                val characteristics = coff.short.toInt() and 0xFFFF
                val isDll = (characteristics and 0x2000) != 0

                val archLabel = when (machine) {
                    0x8664 -> "x86_64"
                    0x014C -> "x86"
                    0xAA64 -> "ARM64"
                    0x01C4, 0x01C0 -> "ARM"
                    else -> "0x${machine.toString(16)}"
                }

                var bitness = if (machine == 0x8664 || machine == 0xAA64) "PE32+" else "PE32"
                var subsystem = "GUI/CLI"

                if (optionalHeaderSize >= 70 && peOffset + 24 + 70 <= size) {
                    val optBytes = ByteArray(70)
                    raf.readFully(optBytes)
                    val opt = ByteBuffer.wrap(optBytes).order(ByteOrder.LITTLE_ENDIAN)
                    val optMagic = opt.short.toInt() and 0xFFFF
                    bitness = when (optMagic) {
                        0x20B -> "PE32+ (64-bit)"
                        0x10B -> "PE32 (32-bit)"
                        else -> bitness
                    }
                    val subCode = opt.getShort(68).toInt() and 0xFFFF
                    subsystem = when (subCode) {
                        2 -> "GUI"
                        3 -> "Console"
                        1 -> "Native"
                        else -> "Win32"
                    }
                }

                val compat = when (machine) {
                    0xAA64 -> "ARM64 Windows PE binary — matches phone CPU architecture. Runs with Wine ARM64 (root chroot / Winlator)."
                    0x8664 -> "64-bit Intel/AMD (x86_64) Windows app. Needs Box64 + Wine inside root chroot, PRoot, or Winlator."
                    0x014C -> "32-bit x86 Windows app. Needs Box86/Box64 WoW64 + Wine inside root chroot, PRoot, or Winlator."
                    else -> "Windows PE binary ($archLabel). Launch through Wine/Winlator."
                }
                val runner = when (machine) {
                    0xAA64 -> "Wine ARM64"
                    0x8664 -> "Box64 + Wine"
                    0x014C -> "Box86 + Wine"
                    else -> "Wine"
                }

                PeInspectionReport(
                    file = file,
                    fileName = file.name,
                    sizeBytes = size,
                    kind = if (isDll) WindowsFileKind.PE_DLL else WindowsFileKind.PE_EXE,
                    isValidBinary = true,
                    bitness = bitness,
                    architecture = archLabel,
                    subsystem = subsystem,
                    sectionCount = sectionCount,
                    sha256Short = shaShort,
                    compatibilityNote = compat,
                    recommendedRunner = runner,
                )
            }
        }.getOrElse { err ->
            PeInspectionReport(
                file = file,
                fileName = file.name,
                sizeBytes = size,
                kind = WindowsFileKind.UNKNOWN,
                isValidBinary = false,
                bitness = "Error",
                architecture = "Error",
                subsystem = "Error",
                sectionCount = 0,
                sha256Short = shaShort,
                compatibilityNote = "Could not parse headers: ${err.message ?: "I/O error"}",
                recommendedRunner = "Check file",
            )
        }
    }

    internal fun describeNonPeContent(sample: ByteArray): String {
        val trimmedText = runCatching {
            String(sample, Charsets.UTF_8).trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        }.getOrDefault("")
        val lower = trimmedText.lowercase()
        val hexHead = sample.take(4).joinToString(" ") { "%02X".format(it) }.ifBlank { "empty" }
        return when {
            lower.startsWith("<!doctype html") || lower.startsWith("<html") ||
                lower.startsWith("<head") || lower.startsWith("<body") ->
                "Server returned HTML, not an exe (missing MZ header; starts with HTML markup)."
            lower.startsWith("<?xml") || lower.startsWith("<error") ->
                "Server returned XML instead of an exe (missing MZ header)."
            lower.startsWith("{") || lower.startsWith("[") ->
                "Server returned JSON instead of an exe (missing MZ header)."
            sample.size >= 4 && sample[0] == 0x7F.toByte() && sample[1] == 'E'.code.toByte() &&
                sample[2] == 'L'.code.toByte() && sample[3] == 'F'.code.toByte() ->
                "File is a Linux ELF binary, not a Windows PE executable (missing MZ header)."
            sample.size >= 4 && sample[0] == 'P'.code.toByte() && sample[1] == 'K'.code.toByte() ->
                "File is a ZIP/archive, not a standalone .exe (missing MZ header)."
            trimmedText.isNotEmpty() && sample.all { b ->
                val v = b.toInt() and 0xFF
                v == 9 || v == 10 || v == 13 || v in 32..126
            } ->
                "File contains plain text instead of an exe (missing MZ header; starts with '${trimmedText.take(28)}')."
            else ->
                "Not a valid Windows PE executable — missing MZ header (first bytes: $hexHead)."
        }
    }

    private fun computeSha256Short(file: File): String = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }.take(12)
    }.getOrDefault("n/a")
}

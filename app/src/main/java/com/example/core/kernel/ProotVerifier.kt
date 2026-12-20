package com.example.core.kernel

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

data class ProotCandidateCheck(
    val label: String,
    val path: String,
    val exists: Boolean,
    val sizeBytes: Long,
    val canExecute: Boolean,
    val hasElfMagic: Boolean,
    val headerHex: String,
    val versionAttempted: Boolean,
    val exitCode: Int?,
    val stdout: String,
    val stderr: String,
    val error: String?,
) {
    /** Strictly true only when the file exists, has ELF magic, and `--version` ran with exit code 0. */
    val passed: Boolean
        get() = exists && hasElfMagic && versionAttempted && exitCode == 0 && error == null
}

data class ProotVerificationReport(
    val nativeLibraryDir: String,
    val loaderPath: String,
    val loaderExists: Boolean,
    val loaderSizeBytes: Long,
    val checks: List<ProotCandidateCheck>,
) {
    val passed: Boolean
        get() = checks.any { it.passed }
}

/**
 * Local-only verifier for bundled `nativeLibraryDir/libproot.so` and any user-configured
 * custom PRoot path in Settings. Does not download or install any binaries.
 */
object ProotVerifier {
    suspend fun verify(context: Context, customProotPath: String): ProotVerificationReport =
        withContext(Dispatchers.IO) {
            val nativeLibDir = context.applicationInfo.nativeLibraryDir.orEmpty()
            val bundledProot = File(nativeLibDir, "libproot.so")
            val loaderFile = File(nativeLibDir, "libproot-loader.so")
            val loaderExists = runCatching { loaderFile.exists() && loaderFile.isFile }.getOrDefault(false)
            val loaderSize = if (loaderExists) runCatching { loaderFile.length() }.getOrDefault(0L) else 0L

            val prootTmpDir = File(context.filesDir, "tmp").apply { mkdirs() }
            val candidates = buildList {
                add("Bundled libproot.so" to bundledProot.absolutePath)
                val trimmed = customProotPath.trim()
                if (trimmed.isNotEmpty() && trimmed != bundledProot.absolutePath) {
                    add("Custom Settings path" to trimmed)
                }
            }

            val checks = candidates.map { (label, path) ->
                checkCandidate(
                    label = label,
                    path = path,
                    loaderPath = if (loaderExists) loaderFile.absolutePath else null,
                    tmpDir = prootTmpDir,
                )
            }

            ProotVerificationReport(
                nativeLibraryDir = nativeLibDir,
                loaderPath = loaderFile.absolutePath,
                loaderExists = loaderExists,
                loaderSizeBytes = loaderSize,
                checks = checks,
            )
        }

    private fun checkCandidate(
        label: String,
        path: String,
        loaderPath: String?,
        tmpDir: File,
    ): ProotCandidateCheck {
        val file = File(path)
        val exists = runCatching { file.exists() && file.isFile }.getOrDefault(false)
        if (!exists) {
            return ProotCandidateCheck(
                label = label,
                path = path,
                exists = false,
                sizeBytes = 0L,
                canExecute = false,
                hasElfMagic = false,
                headerHex = "n/a",
                versionAttempted = false,
                exitCode = null,
                stdout = "",
                stderr = "",
                error = "File does not exist at $path",
            )
        }

        val sizeBytes = runCatching { file.length() }.getOrDefault(0L)
        val canExecute = runCatching { file.canExecute() }.getOrDefault(false)

        var headerHex = "unreadable"
        var hasElfMagic = false
        var readError: String? = null
        runCatching {
            file.inputStream().use { input ->
                val head = ByteArray(4)
                val read = input.read(head)
                if (read > 0) {
                    val actual = head.copyOf(read)
                    headerHex = actual.joinToString(" ") { "%02X".format(it) }
                    hasElfMagic = read == 4 &&
                        actual[0] == 0x7F.toByte() &&
                        actual[1] == 'E'.code.toByte() &&
                        actual[2] == 'L'.code.toByte() &&
                        actual[3] == 'F'.code.toByte()
                } else {
                    headerHex = "empty (0 bytes)"
                }
            }
        }.onFailure { err ->
            readError = "Failed to read header: ${err::class.simpleName}: ${err.message}"
        }

        if (readError != null) {
            return ProotCandidateCheck(
                label = label,
                path = path,
                exists = true,
                sizeBytes = sizeBytes,
                canExecute = canExecute,
                hasElfMagic = false,
                headerHex = headerHex,
                versionAttempted = false,
                exitCode = null,
                stdout = "",
                stderr = "",
                error = readError,
            )
        }

        if (!hasElfMagic) {
            return ProotCandidateCheck(
                label = label,
                path = path,
                exists = true,
                sizeBytes = sizeBytes,
                canExecute = canExecute,
                hasElfMagic = false,
                headerHex = headerHex,
                versionAttempted = false,
                exitCode = null,
                stdout = "",
                stderr = "",
                error = "Missing ELF magic bytes (expected 7F 45 4C 46, got $headerHex). Skipping --version.",
            )
        }

        return try {
            val pb = ProcessBuilder(path, "--version")
            pb.environment()["PROOT_TMP_DIR"] = tmpDir.absolutePath
            if (loaderPath != null) {
                pb.environment()["PROOT_LOADER"] = loaderPath
            }
            val proc = pb.start()
            val finished = proc.waitFor(5, TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                return ProotCandidateCheck(
                    label = label,
                    path = path,
                    exists = true,
                    sizeBytes = sizeBytes,
                    canExecute = canExecute,
                    hasElfMagic = true,
                    headerHex = headerHex,
                    versionAttempted = true,
                    exitCode = null,
                    stdout = runCatching { proc.inputStream.bufferedReader().readText().trim() }.getOrDefault(""),
                    stderr = runCatching { proc.errorStream.bufferedReader().readText().trim() }.getOrDefault(""),
                    error = "Timed out after 5 seconds while running --version.",
                )
            }
            val stdout = runCatching { proc.inputStream.bufferedReader().readText().trim() }.getOrDefault("")
            val stderr = runCatching { proc.errorStream.bufferedReader().readText().trim() }.getOrDefault("")
            val exitCode = proc.exitValue()
            ProotCandidateCheck(
                label = label,
                path = path,
                exists = true,
                sizeBytes = sizeBytes,
                canExecute = canExecute,
                hasElfMagic = true,
                headerHex = headerHex,
                versionAttempted = true,
                exitCode = exitCode,
                stdout = stdout,
                stderr = stderr,
                error = if (exitCode == 0) null else "--version exited with code $exitCode",
            )
        } catch (e: Exception) {
            ProotCandidateCheck(
                label = label,
                path = path,
                exists = true,
                sizeBytes = sizeBytes,
                canExecute = canExecute,
                hasElfMagic = true,
                headerHex = headerHex,
                versionAttempted = true,
                exitCode = null,
                stdout = "",
                stderr = "",
                error = "${e::class.simpleName}: ${e.message ?: "failed to execute"}",
            )
        }
    }
}

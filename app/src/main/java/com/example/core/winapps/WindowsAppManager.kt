package com.example.core.winapps

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLDecoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

sealed class WindowsDownloadState {
    data object Idle : WindowsDownloadState()
    data class Resolving(val name: String) : WindowsDownloadState()
    data class Downloading(
        val name: String,
        val bytesRead: Long,
        val totalBytes: Long,
        val bytesPerSec: Long,
    ) : WindowsDownloadState()
    data class Completed(val file: File, val report: PeInspectionReport) : WindowsDownloadState()
    data class Failed(val name: String, val message: String) : WindowsDownloadState()
}

data class WindowsRunnerStatus(
    val id: String,
    val label: String,
    val packageName: String?,
    val installed: Boolean,
    val launchIntent: Intent?,
    val description: String,
)

class WindowsAppManager(
    private val context: Context,
    private val downloadsDir: File,
) {
    val windowsAppsDir: File = File(downloadsDir, "WindowsApps").apply { mkdirs() }

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _downloadState = MutableStateFlow<WindowsDownloadState>(WindowsDownloadState.Idle)
    val downloadState: StateFlow<WindowsDownloadState> = _downloadState.asStateFlow()

    @Volatile
    private var activeCall: Call? = null
    private val cancelFlag = AtomicBoolean(false)

    fun cancelDownload() {
        cancelFlag.set(true)
        runCatching { activeCall?.cancel() }
        _downloadState.value = WindowsDownloadState.Idle
    }

    fun clearStatus() {
        if (_downloadState.value is WindowsDownloadState.Completed ||
            _downloadState.value is WindowsDownloadState.Failed
        ) {
            _downloadState.value = WindowsDownloadState.Idle
        }
    }

    suspend fun scanInstalledWindowsFiles(): List<PeInspectionReport> = withContext(Dispatchers.IO) {
        windowsAppsDir.mkdirs()
        val files = mutableListOf<File>()
        windowsAppsDir.listFiles()?.forEach { f ->
            if (f.isFile && !f.name.endsWith(".part") && isTrackableFile(f.name)) {
                files.add(f)
            }
        }
        // Also surface any .exe/.msi downloaded via Firefox directly into ~/Downloads
        downloadsDir.listFiles()?.forEach { f ->
            if (f.isFile && !f.name.endsWith(".part") && PeInspector.isWindowsPackageFile(f.name)) {
                files.add(f)
            }
        }
        files.sortedByDescending { it.lastModified() }.map { PeInspector.inspect(it) }
    }

    suspend fun downloadTemplate(template: WindowsAppTemplate): Result<PeInspectionReport> =
        withContext(Dispatchers.IO) {
            cancelFlag.set(false)
            _downloadState.value = WindowsDownloadState.Resolving(template.name)

            val resolvedUrl = try {
                when {
                    template.githubRepo != null && template.assetRegex != null -> {
                        resolveGithubLatestAssetUrl(template.githubRepo, Regex(template.assetRegex, RegexOption.IGNORE_CASE))
                            ?: template.directUrl
                            ?: throw IllegalStateException("No matching Windows installer found in latest ${template.githubRepo} release.")
                    }
                    !template.directUrl.isNullOrBlank() -> template.directUrl
                    else -> throw IllegalStateException("No download source configured for ${template.name}.")
                }
            } catch (e: Exception) {
                if (cancelFlag.get()) {
                    _downloadState.value = WindowsDownloadState.Idle
                    return@withContext Result.failure(InterruptedException("Cancelled"))
                }
                _downloadState.value = WindowsDownloadState.Failed(template.name, e.message ?: "Failed to resolve download link")
                return@withContext Result.failure(e)
            }

            downloadFromUrlInternal(template.name, resolvedUrl)
        }

    suspend fun downloadFromUrl(rawUrl: String): Result<PeInspectionReport> =
        withContext(Dispatchers.IO) {
            val trimmed = rawUrl.trim()
            if (!trimmed.startsWith("https://", ignoreCase = true) && !trimmed.startsWith("http://", ignoreCase = true)) {
                val msg = "Enter a valid http:// or https:// direct download link."
                _downloadState.value = WindowsDownloadState.Failed("Custom URL", msg)
                return@withContext Result.failure(IllegalArgumentException(msg))
            }
            cancelFlag.set(false)
            val displayName = guessFileName(trimmed, null)
            downloadFromUrlInternal(displayName, trimmed)
        }

    private fun downloadFromUrlInternal(displayName: String, url: String): Result<PeInspectionReport> {
        windowsAppsDir.mkdirs()
        val guessedName = guessFileName(url, null)
        val tmpFile = File(windowsAppsDir, "$guessedName.part")
        return try {
            _downloadState.value = WindowsDownloadState.Downloading(displayName, 0L, -1L, 0L)
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 LinCore/1.0")
                .build()
            val call = client.newCall(req)
            activeCall = call

            call.execute().use { resp ->
                val httpCode = resp.code
                val contentType = resp.header("Content-Type")?.lowercase().orEmpty()
                if (!resp.isSuccessful) {
                    val hint = if (contentType.contains("html")) " (server returned HTML)" else ""
                    throw IllegalStateException("Server returned HTTP $httpCode ${resp.message}$hint for $guessedName.")
                }
                val body = resp.body ?: throw IllegalStateException("Empty download response (HTTP $httpCode).")
                val finalName = guessFileName(resp.request.url.toString(), resp.header("Content-Disposition"))
                val destFile = uniqueTargetFile(windowsAppsDir, finalName)
                val total = body.contentLength()
                var bytesRead = 0L
                val startMs = System.currentTimeMillis()
                var lastEmit = startMs
                val buf = ByteArray(32 * 1024)

                FileOutputStream(tmpFile, false).use { out ->
                    body.byteStream().use { input ->
                        while (true) {
                            if (cancelFlag.get()) throw InterruptedException("Cancelled")
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            bytesRead += n
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L) {
                                val sec = ((now - startMs).coerceAtLeast(1L)) / 1000.0
                                _downloadState.value = WindowsDownloadState.Downloading(
                                    name = displayName,
                                    bytesRead = bytesRead,
                                    totalBytes = total,
                                    bytesPerSec = (bytesRead / sec).toLong(),
                                )
                                lastEmit = now
                            }
                        }
                    }
                }

                val validationFailure = validateDownloadedFile(
                    file = tmpFile,
                    expectedName = finalName,
                    httpCode = httpCode,
                    contentType = contentType,
                )
                if (validationFailure != null) {
                    runCatching { tmpFile.delete() }
                    _downloadState.value = WindowsDownloadState.Failed(
                        name = displayName,
                        message = validationFailure,
                    )
                    return Result.failure(IllegalStateException(validationFailure))
                }

                if (!tmpFile.renameTo(destFile)) {
                    tmpFile.copyTo(destFile, overwrite = true)
                    tmpFile.delete()
                }
                val report = PeInspector.inspect(destFile)
                if (!report.isValidBinary) {
                    val reason = "${report.compatibilityNote} (HTTP $httpCode, Content-Type: ${contentType.ifBlank { "unknown" }})"
                    runCatching { destFile.delete() }
                    _downloadState.value = WindowsDownloadState.Failed(
                        name = displayName,
                        message = reason,
                    )
                    return Result.failure(IllegalStateException(reason))
                }
                _downloadState.value = WindowsDownloadState.Completed(destFile, report)
                Result.success(report)
            }
        } catch (e: InterruptedException) {
            runCatching { tmpFile.delete() }
            _downloadState.value = WindowsDownloadState.Idle
            Result.failure(e)
        } catch (e: Exception) {
            runCatching { tmpFile.delete() }
            _downloadState.value = WindowsDownloadState.Failed(
                name = displayName,
                message = e.message ?: "Download failed",
            )
            Result.failure(e)
        } finally {
            activeCall = null
        }
    }

    internal fun validateDownloadedFile(
        file: File,
        expectedName: String,
        httpCode: Int,
        contentType: String,
    ): String? {
        val ctLabel = contentType.ifBlank { "unknown" }
        val lowerName = expectedName.lowercase()
        val head = runCatching {
            file.inputStream().use { input ->
                val b = ByteArray(256)
                val n = input.read(b)
                if (n > 0) b.copyOf(n) else ByteArray(0)
            }
        }.getOrDefault(ByteArray(0))

        if (head.isEmpty()) {
            return "Downloaded file is empty (HTTP $httpCode, Content-Type: $ctLabel)."
        }

        val isHtmlType = contentType.contains("text/html") || contentType.contains("application/xhtml")
        val isJsonType = contentType.contains("application/json")
        val isTextType = contentType.startsWith("text/") && !isHtmlType
        val isExeOrDll = lowerName.endsWith(".exe") || lowerName.endsWith(".dll")
        val isMsi = lowerName.endsWith(".msi")
        val isZip = lowerName.endsWith(".zip")

        val hasMz = head.size >= 2 && head[0] == 0x4D.toByte() && head[1] == 0x5A.toByte()
        val hasMsiMagic = head.size >= 8 &&
            head[0] == 0xD0.toByte() && head[1] == 0xCF.toByte() &&
            head[2] == 0x11.toByte() && head[3] == 0xE0.toByte() &&
            head[4] == 0xA1.toByte() && head[5] == 0xB1.toByte() &&
            head[6] == 0x1A.toByte() && head[7] == 0xE1.toByte()
        val hasZipMagic = head.size >= 4 &&
            head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()

        if (isHtmlType) {
            return "Server returned HTML, not an exe (HTTP $httpCode, Content-Type: $ctLabel)."
        }
        if (isJsonType) {
            return "Server returned JSON, not an exe (HTTP $httpCode, Content-Type: $ctLabel)."
        }
        if (isTextType && (isExeOrDll || isMsi || isZip)) {
            return "Server returned text instead of a Windows binary (HTTP $httpCode, Content-Type: $ctLabel)."
        }
        if (isZip) {
            return if (!hasZipMagic) {
                "Invalid ZIP archive: missing PK header (HTTP $httpCode, Content-Type: $ctLabel)."
            } else {
                null
            }
        }
        if (isMsi) {
            return if (!hasMsiMagic) {
                val detail = PeInspector.describeNonPeContent(head)
                "$detail (Expected MSI OLE header; HTTP $httpCode, Content-Type: $ctLabel)."
            } else {
                null
            }
        }
        if (!hasMz) {
            val detail = PeInspector.describeNonPeContent(head)
            return "$detail (HTTP $httpCode, Content-Type: $ctLabel)."
        }
        return null
    }

    suspend fun importLocalWindowsFile(uri: Uri): Result<PeInspectionReport> = withContext(Dispatchers.IO) {
        val result = runCatching {
            windowsAppsDir.mkdirs()
            val name = queryDisplayName(uri) ?: "imported_app.exe"
            val sanitized = name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val dest = uniqueTargetFile(windowsAppsDir, sanitized)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            } ?: throw IllegalStateException("Could not read selected file.")
            val report = PeInspector.inspect(dest)
            if (!report.isValidBinary) {
                runCatching { dest.delete() }
                throw IllegalStateException(report.compatibilityNote)
            }
            report
        }
        result.onFailure { err ->
            _downloadState.value = WindowsDownloadState.Failed(
                name = queryDisplayName(uri) ?: "Imported file",
                message = err.message ?: "Invalid Windows binary",
            )
        }
        result
    }

    suspend fun deleteFile(file: File): Boolean = withContext(Dispatchers.IO) {
        runCatching { file.delete() }.getOrDefault(false)
    }

    fun detectExternalRunners(): List<WindowsRunnerStatus> {
        val pm = context.packageManager
        val specs = listOf(
            Triple("winlator", "Winlator (Wine + Box64)", "com.winlator") to
                "Runs x86/x86_64 Windows .exe/.msi apps natively with GPU acceleration on Android.",
            Triple("winlator_frost", "Winlator Fork", "com.winlator.cmod") to
                "Community Winlator build with Turnip/DXVK tweaks.",
            Triple("termux", "Termux (Box64 + Wine)", "com.termux") to
                "Runs Wine inside proot-distro Ubuntu or Termux X11.",
            Triple("mobox", "Mobox (via Termux)", "com.termux.x11") to
                "High-speed Termux-X11 display server for Wine + Box64.",
        )
        return specs.map { (meta, desc) ->
            val (id, label, pkg) = meta
            val intent = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull()
            WindowsRunnerStatus(
                id = id,
                label = label,
                packageName = pkg,
                installed = intent != null,
                launchIntent = intent,
                description = desc,
            )
        }
    }

    fun buildWineLaunchCommand(report: PeInspectionReport): String {
        val safePath = report.file.absolutePath.replace("\"", "\\\"")
        val prefixDir = File(windowsAppsDir, ".wineprefix").absolutePath
        return when (report.kind) {
            WindowsFileKind.MSI_INSTALLER ->
                """export WINEPREFIX="$prefixDir" WINEDEBUG=-all && wine msiexec /i "$safePath""""
            WindowsFileKind.PE_EXE ->
                """export WINEPREFIX="$prefixDir" WINEDEBUG=-all && wine "$safePath""""
            WindowsFileKind.ZIP_PORTABLE ->
                """unzip -o "$safePath" -d "${report.file.parent}/extracted_${report.file.nameWithoutExtension}""""
            else ->
                """file "$safePath" && echo "Inspect or launch with wine \"$safePath\"""""
        }
    }

    fun buildWineSetupScript(report: PeInspectionReport, packageManager: String = "apt"): String {
        val launchCmd = buildWineLaunchCommand(report)
        val installLine = when (packageManager.lowercase()) {
            "apk" -> "apk add --no-cache wine"
            else -> "apt update && apt install -y wine wine64"
        }
        return buildString {
            appendLine("#!/bin/sh")
            appendLine("# LinCore Wine / Windows App Runner Script")
            appendLine("# Target: ${report.fileName} (${report.badgeLabel})")
            appendLine("# 1) Inside a Linux chroot/PRoot or Termux Ubuntu session:")
            appendLine("command -v wine >/dev/null 2>&1 || ($installLine)")
            if (report.architecture == "x86_64" || report.architecture == "x86") {
                appendLine("# On ARM64 phones, x86/x86_64 apps also need box64/box86:")
                appendLine("# command -v box64 >/dev/null 2>&1 && BOX=box64 || BOX=\"\"")
            }
            appendLine(launchCmd)
        }
    }

    private fun resolveGithubLatestAssetUrl(repo: String, regex: Regex): String? {
        val req = Request.Builder()
            .url("https://api.github.com/repos/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "LinCore/1.0")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("GitHub API returned HTTP ${resp.code} for $repo.")
            }
            val bodyStr = resp.body?.string() ?: return@use null
            val json = JSONObject(bodyStr)
            val assets = json.optJSONArray("assets") ?: return@use null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                val dlUrl = asset.optString("browser_download_url")
                if (name.isNotBlank() && dlUrl.isNotBlank() && regex.containsMatchIn(name)) {
                    return@use dlUrl
                }
            }
            null
        }
    }

    private fun isTrackableFile(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".exe") || lower.endsWith(".msi") ||
            lower.endsWith(".msix") || lower.endsWith(".zip")
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun guessFileName(url: String, contentDisposition: String?): String {
        if (!contentDisposition.isNullOrBlank()) {
            val match = Regex("""filename\*?=(?:UTF-8'')?["']?([^"';]+)""", RegexOption.IGNORE_CASE)
                .find(contentDisposition)
            if (match != null) {
                val decoded = runCatching { URLDecoder.decode(match.groupValues[1], "UTF-8") }
                    .getOrDefault(match.groupValues[1])
                val clean = decoded.substringAfterLast('/').replace(Regex("[^a-zA-Z0-9._-]"), "_")
                if (clean.isNotBlank()) return clean
            }
        }
        val path = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val decoded = runCatching { URLDecoder.decode(path, "UTF-8") }.getOrDefault(path)
        val clean = decoded.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return clean.ifBlank { "windows_app_${System.currentTimeMillis() % 100000}.exe" }
    }

    private fun uniqueTargetFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_($i)$ext")
            i++
        }
        return candidate
    }
}

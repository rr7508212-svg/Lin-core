package com.example.core.browser

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URLDecoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

sealed class BrowserDownloadState {
    data object Idle : BrowserDownloadState()
    data class Downloading(
        val fileName: String,
        val bytesRead: Long,
        val totalBytes: Long,
        val bytesPerSec: Long,
        val backgroundSafe: Boolean = false,
    ) : BrowserDownloadState()
    data class Completed(val file: File, val sizeBytes: Long) : BrowserDownloadState()
    data class Failed(
        val fileName: String,
        val message: String,
        val canResume: Boolean = false,
    ) : BrowserDownloadState()
}

data class PendingDownloadMeta(
    val url: String,
    val fileName: String,
    val contentDisposition: String? = null,
    val userAgent: String? = null,
    val systemDownloadId: Long = -1L,
)

class DownloadPipeline(
    private val downloadsDir: File,
    private val context: Context? = null,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _state = MutableStateFlow<BrowserDownloadState>(BrowserDownloadState.Idle)
    val state: StateFlow<BrowserDownloadState> = _state.asStateFlow()

    @Volatile
    private var activeCall: Call? = null
    @Volatile
    private var activeSystemDownloadId: Long = -1L
    @Volatile
    var lastPendingMeta: PendingDownloadMeta? = null
        private set
    private val cancelFlag = AtomicBoolean(false)

    private val stateMarkerFile: File get() = File(downloadsDir, ".active_download")

    fun cancel() {
        cancelFlag.set(true)
        runCatching { activeCall?.cancel() }
        val dmId = activeSystemDownloadId
        val ctx = context
        if (dmId > 0L && ctx != null) {
            runCatching {
                val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                dm?.remove(dmId)
            }
        }
        activeSystemDownloadId = -1L
        clearPersistedActiveMarker()
        _state.value = BrowserDownloadState.Idle
    }

    fun clearStatus() {
        if (_state.value is BrowserDownloadState.Completed || _state.value is BrowserDownloadState.Failed) {
            _state.value = BrowserDownloadState.Idle
        }
    }

    fun hasActiveOrPersistedSystemDownload(): Boolean {
        if (activeSystemDownloadId > 0L) return true
        return readPersistedActiveMarker()?.systemDownloadId?.let { it > 0L } == true
    }

    suspend fun attachToPersistedSystemDownloadIfAny(): Result<Pair<File, Long>>? {
        val ctx = context ?: return null
        val saved = readPersistedActiveMarker() ?: return null
        if (saved.systemDownloadId <= 0L) return null
        return awaitSystemDownload(ctx, saved.systemDownloadId, saved.fileName, saved.url)
    }

    suspend fun resumeLast(): Result<Pair<File, Long>> {
        val meta = lastPendingMeta ?: return Result.failure(IllegalStateException("Nothing to resume"))
        return download(meta.url, meta.contentDisposition, meta.userAgent, allowResume = true)
    }

    suspend fun download(
        url: String,
        contentDisposition: String? = null,
        userAgent: String? = null,
        allowResume: Boolean = true,
    ): Result<Pair<File, Long>> = withContext(Dispatchers.IO) {
        downloadsDir.mkdirs()
        cancelFlag.set(false)
        val rawName = guessFileName(url, contentDisposition)
        val destFile = if (allowResume && File(downloadsDir, "$rawName.part").exists()) {
            File(downloadsDir, rawName)
        } else {
            uniqueTargetFile(downloadsDir, rawName)
        }
        lastPendingMeta = PendingDownloadMeta(url, destFile.name, contentDisposition, userAgent)

        // Prefer Android system DownloadManager for HTTP/HTTPS so multi-GB downloads keep running
        // even when LinCore is put in the background or the screen turns off, then fall back to
        // resumable OkHttp automatically if DownloadManager rejects or fails the transfer.
        val ctx = context
        val isHttp = url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
        if (ctx != null && isHttp) {
            val dmResult = enqueueSystemDownload(ctx, url, destFile.name, userAgent)
            if (dmResult != null) {
                if (dmResult.isSuccess || cancelFlag.get() || dmResult.exceptionOrNull() is InterruptedException) {
                    return@withContext dmResult
                }
            }
        }

        // Resumable OkHttp fallback (keeps .part file on network error/background freeze!)
        downloadWithResumableOkHttp(url, destFile, userAgent, allowResume)
    }

    private suspend fun enqueueSystemDownload(
        ctx: Context,
        url: String,
        fileName: String,
        userAgent: String?,
    ): Result<Pair<File, Long>>? {
        val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return null
        val extDir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        extDir.mkdirs()

        val downloadId = runCatching {
            val req = DownloadManager.Request(Uri.parse(url))
                .setTitle(fileName)
                .setDescription("Downloading to LinCore ~/Downloads")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
                .setDestinationInExternalFilesDir(ctx, Environment.DIRECTORY_DOWNLOADS, fileName)
            if (!userAgent.isNullOrBlank()) {
                req.addRequestHeader("User-Agent", userAgent)
            }
            dm.enqueue(req)
        }.getOrNull() ?: return null

        persistActiveMarker(downloadId, fileName, url)
        return awaitSystemDownload(ctx, downloadId, fileName, url)
    }

    private suspend fun awaitSystemDownload(
        ctx: Context,
        downloadId: Long,
        fileName: String,
        url: String,
    ): Result<Pair<File, Long>> {
        val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: return Result.failure(IllegalStateException("DownloadManager unavailable"))
        activeSystemDownloadId = downloadId
        lastPendingMeta = PendingDownloadMeta(url, fileName, systemDownloadId = downloadId)

        var lastBytes = 0L
        var lastTimeMs = System.currentTimeMillis()
        _state.value = BrowserDownloadState.Downloading(
            fileName = fileName,
            bytesRead = 0L,
            totalBytes = -1L,
            bytesPerSec = 0L,
            backgroundSafe = true,
        )

        while (!cancelFlag.get()) {
            val query = DownloadManager.Query().setFilterById(downloadId)
            val cursor = runCatching { dm.query(query) }.getOrNull()
            if (cursor == null || !cursor.moveToFirst()) {
                cursor?.close()
                clearPersistedActiveMarker()
                activeSystemDownloadId = -1L
                _state.value = BrowserDownloadState.Idle
                return Result.failure(InterruptedException("Download removed"))
            }
            cursor.use { c ->
                val statusIdx = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val soFarIdx = c.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val totalIdx = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val reasonIdx = c.getColumnIndex(DownloadManager.COLUMN_REASON)

                val status = if (statusIdx >= 0) c.getInt(statusIdx) else DownloadManager.STATUS_FAILED
                val bytesSoFar = if (soFarIdx >= 0) c.getLong(soFarIdx) else 0L
                val totalBytes = if (totalIdx >= 0) c.getLong(totalIdx) else -1L
                val reason = if (reasonIdx >= 0) c.getInt(reasonIdx) else 0

                when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        val extDir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                        val sourceFile = if (extDir != null) File(extDir, fileName) else null
                        val destFile = uniqueTargetFile(downloadsDir, fileName)
                        val size = if (sourceFile != null && sourceFile.exists()) {
                            runCatching {
                                if (!sourceFile.renameTo(destFile)) {
                                    sourceFile.copyTo(destFile, overwrite = true)
                                    sourceFile.delete()
                                }
                                destFile.length()
                            }.getOrElse { sourceFile.length() }
                        } else {
                            bytesSoFar
                        }
                        clearPersistedActiveMarker()
                        activeSystemDownloadId = -1L
                        _state.value = BrowserDownloadState.Completed(destFile, size)
                        return Result.success(destFile to size)
                    }
                    DownloadManager.STATUS_FAILED -> {
                        clearPersistedActiveMarker()
                        activeSystemDownloadId = -1L
                        val msg = "Download failed (code $reason)"
                        _state.value = BrowserDownloadState.Failed(fileName, msg, canResume = true)
                        return Result.failure(IllegalStateException(msg))
                    }
                    else -> {
                        val now = System.currentTimeMillis()
                        val dtSec = ((now - lastTimeMs).coerceAtLeast(1L)) / 1000.0
                        val deltaBytes = (bytesSoFar - lastBytes).coerceAtLeast(0L)
                        val speed = if (dtSec >= 0.4) (deltaBytes / dtSec).toLong() else 0L
                        if (dtSec >= 0.4) {
                            lastBytes = bytesSoFar
                            lastTimeMs = now
                        }
                        _state.value = BrowserDownloadState.Downloading(
                            fileName = fileName,
                            bytesRead = bytesSoFar,
                            totalBytes = totalBytes,
                            bytesPerSec = speed,
                            backgroundSafe = true,
                        )
                    }
                }
            }
            delay(500L)
        }
        return Result.failure(InterruptedException("Cancelled"))
    }

    private fun downloadWithResumableOkHttp(
        url: String,
        destFile: File,
        userAgent: String?,
        allowResume: Boolean,
    ): Result<Pair<File, Long>> {
        val tmpFile = File(downloadsDir, "${destFile.name}.part")
        val existingOffset = if (allowResume && tmpFile.exists()) tmpFile.length() else 0L

        return try {
            _state.value = BrowserDownloadState.Downloading(destFile.name, existingOffset, -1L, 0L)
            val req = Request.Builder()
                .url(url)
                .apply {
                    if (!userAgent.isNullOrBlank()) header("User-Agent", userAgent)
                    if (existingOffset > 0L) header("Range", "bytes=$existingOffset-")
                }
                .build()
            val call = client.newCall(req)
            activeCall = call

            val resp = call.execute()
            resp.use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    throw IllegalStateException("HTTP ${response.code} downloading ${destFile.name}")
                }
                val body = response.body ?: throw IllegalStateException("Empty download body")
                val isAppending = response.code == 206 && existingOffset > 0L
                val total = if (isAppending && body.contentLength() > 0L) {
                    existingOffset + body.contentLength()
                } else {
                    body.contentLength()
                }
                val buf = ByteArray(32 * 1024)
                var readTotal = if (isAppending) existingOffset else 0L
                val startRead = readTotal
                val startMs = System.currentTimeMillis()
                var lastEmitMs = startMs

                FileOutputStream(tmpFile, isAppending).use { fos ->
                    body.byteStream().use { input ->
                        while (true) {
                            if (cancelFlag.get()) throw InterruptedException("Cancelled")
                            val n = input.read(buf)
                            if (n <= 0) break
                            fos.write(buf, 0, n)
                            readTotal += n
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs > 120L) {
                                val sec = ((now - startMs).coerceAtLeast(1L)) / 1000.0
                                _state.value = BrowserDownloadState.Downloading(
                                    fileName = destFile.name,
                                    bytesRead = readTotal,
                                    totalBytes = total,
                                    bytesPerSec = ((readTotal - startRead) / sec).toLong(),
                                    backgroundSafe = false,
                                )
                                lastEmitMs = now
                            }
                        }
                    }
                }
                if (!tmpFile.renameTo(destFile)) {
                    tmpFile.copyTo(destFile, overwrite = true)
                    tmpFile.delete()
                }
                _state.value = BrowserDownloadState.Completed(destFile, readTotal)
                Result.success(destFile to readTotal)
            }
        } catch (e: InterruptedException) {
            runCatching { tmpFile.delete() }
            _state.value = BrowserDownloadState.Idle
            Result.failure(e)
        } catch (e: Exception) {
            // Keep .part file on network error or background socket freeze so user can Resume!
            val canResume = tmpFile.exists() && tmpFile.length() > 0L
            _state.value = BrowserDownloadState.Failed(
                fileName = destFile.name,
                message = e.message ?: "Download interrupted",
                canResume = canResume,
            )
            Result.failure(e)
        } finally {
            activeCall = null
        }
    }

    private fun persistActiveMarker(id: Long, fileName: String, url: String) {
        runCatching {
            downloadsDir.mkdirs()
            stateMarkerFile.writeText("$id\n$fileName\n$url", Charsets.UTF_8)
        }
    }

    private fun readPersistedActiveMarker(): PendingDownloadMeta? = runCatching {
        if (!stateMarkerFile.exists()) return null
        val lines = stateMarkerFile.readLines(Charsets.UTF_8)
        if (lines.size < 3) return null
        val id = lines[0].toLongOrNull() ?: return null
        PendingDownloadMeta(url = lines[2], fileName = lines[1], systemDownloadId = id)
    }.getOrNull()

    private fun clearPersistedActiveMarker() {
        runCatching { if (stateMarkerFile.exists()) stateMarkerFile.delete() }
    }

    private fun guessFileName(url: String, contentDisposition: String?): String {
        if (!contentDisposition.isNullOrBlank()) {
            val match = Regex("""filename\*?=(?:UTF-8'')?["']?([^"';]+)""", RegexOption.IGNORE_CASE)
                .find(contentDisposition)
            if (match != null) {
                val decoded = runCatching { URLDecoder.decode(match.groupValues[1], "UTF-8") }
                    .getOrDefault(match.groupValues[1])
                val sanitized = decoded.substringAfterLast('/').replace(Regex("[^a-zA-Z0-9._-]"), "_")
                if (sanitized.isNotBlank()) return sanitized
            }
        }
        val pathPart = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val decoded = runCatching { URLDecoder.decode(pathPart, "UTF-8") }.getOrDefault(pathPart)
        val clean = decoded.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return clean.ifBlank { "download_${System.currentTimeMillis() % 100000}" }
    }

    private fun uniqueTargetFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_($counter)$ext")
            counter++
        }
        return candidate
    }
}

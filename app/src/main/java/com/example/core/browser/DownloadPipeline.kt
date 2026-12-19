package com.example.core.browser

import kotlinx.coroutines.Dispatchers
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
    ) : BrowserDownloadState()
    data class Completed(val file: File, val sizeBytes: Long) : BrowserDownloadState()
    data class Failed(val fileName: String, val message: String) : BrowserDownloadState()
}

class DownloadPipeline(private val downloadsDir: File) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _state = MutableStateFlow<BrowserDownloadState>(BrowserDownloadState.Idle)
    val state: StateFlow<BrowserDownloadState> = _state.asStateFlow()

    @Volatile
    private var activeCall: Call? = null
    private val cancelFlag = AtomicBoolean(false)

    fun cancel() {
        cancelFlag.set(true)
        runCatching { activeCall?.cancel() }
        _state.value = BrowserDownloadState.Idle
    }

    fun clearStatus() {
        if (_state.value is BrowserDownloadState.Completed || _state.value is BrowserDownloadState.Failed) {
            _state.value = BrowserDownloadState.Idle
        }
    }

    suspend fun download(
        url: String,
        contentDisposition: String? = null,
        userAgent: String? = null,
    ): Result<Pair<File, Long>> = withContext(Dispatchers.IO) {
        downloadsDir.mkdirs()
        cancelFlag.set(false)
        val rawName = guessFileName(url, contentDisposition)
        val destFile = uniqueTargetFile(downloadsDir, rawName)
        val tmpFile = File(downloadsDir, "${destFile.name}.part")

        try {
            _state.value = BrowserDownloadState.Downloading(destFile.name, 0L, -1L, 0L)
            val req = Request.Builder()
                .url(url)
                .apply {
                    if (!userAgent.isNullOrBlank()) header("User-Agent", userAgent)
                }
                .build()
            val call = client.newCall(req)
            activeCall = call

            val resp = call.execute()
            resp.use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code} downloading ${destFile.name}")
                }
                val body = response.body ?: throw IllegalStateException("Empty download body")
                val total = body.contentLength()
                val buf = ByteArray(32 * 1024)
                var readTotal = 0L
                val startMs = System.currentTimeMillis()
                var lastEmitMs = startMs

                FileOutputStream(tmpFile).use { fos ->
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
                                    bytesPerSec = (readTotal / sec).toLong(),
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
            runCatching { tmpFile.delete() }
            _state.value = BrowserDownloadState.Failed(destFile.name, e.message ?: "Download failed")
            Result.failure(e)
        } finally {
            activeCall = null
        }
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

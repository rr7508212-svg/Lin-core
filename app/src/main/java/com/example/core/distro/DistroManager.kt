package com.example.core.distro

import android.content.Context
import android.net.Uri
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

sealed class DistroInstallState {
    data object Idle : DistroInstallState()
    data class Downloading(
        val distroId: String,
        val name: String,
        val bytesRead: Long,
        val totalBytes: Long,
        val bytesPerSec: Long,
    ) : DistroInstallState()

    data class Extracting(
        val distroId: String,
        val name: String,
        val filesExtracted: Int,
        val currentEntry: String,
    ) : DistroInstallState()

    data class Completed(val distroId: String, val name: String, val fileCount: Int, val sizeBytes: Long) : DistroInstallState()
    data class Failed(val distroId: String, val name: String, val message: String) : DistroInstallState()
}

data class InstalledDistroStats(
    val rootfsDir: File,
    val sizeBytes: Long,
    val fileCount: Int,
    val osReleasePretty: String?,
)

class DistroManager(private val context: Context) {
    companion object {
        const val MIN_FREE_SPACE_BYTES: Long = 2L * 1024L * 1024L * 1024L // 2 GB
    }

    val distrosRootDir: File = File(context.filesDir, "distros").also { it.mkdirs() }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _installState = MutableStateFlow<DistroInstallState>(DistroInstallState.Idle)
    val installState: StateFlow<DistroInstallState> = _installState.asStateFlow()

    @Volatile
    private var activeCall: Call? = null
    private val cancelFlag = AtomicBoolean(false)

    fun cancelActiveJob() {
        cancelFlag.set(true)
        runCatching { activeCall?.cancel() }
        _installState.value = DistroInstallState.Idle
    }

    fun clearStatus() {
        if (_installState.value is DistroInstallState.Completed || _installState.value is DistroInstallState.Failed) {
            _installState.value = DistroInstallState.Idle
        }
    }

    fun getRootfsDir(distroId: String): File = File(distrosRootDir, "$distroId/rootfs")

    suspend fun downloadAndInstall(
        template: DistroTemplate,
        primaryAbi: String,
    ): Result<InstalledDistroStats> = withContext(Dispatchers.IO) {
        cancelFlag.set(false)
        val url = template.downloadUrlProvider(primaryAbi)
        val tempArchive = File(context.cacheDir, "${template.id}.tar.gz")
        val targetRootfs = getRootfsDir(template.id)

        try {
            ensureSufficientDiskSpace(template.id, template.name)
            _installState.value = DistroInstallState.Downloading(template.id, template.name, 0L, -1L, 0L)
            var request = Request.Builder()
                .url(url)
                .header("User-Agent", "LinCore-Android/1.0")
                .build()
            var call = client.newCall(request)
            activeCall = call

            var response = call.execute()
            if (response.code == 404) {
                response.close()
                val fallbackUrl = resolveLatestMirrorUrl(url, template.supportedArchLabel(primaryAbi))
                if (fallbackUrl != null && fallbackUrl != url) {
                    request = Request.Builder()
                        .url(fallbackUrl)
                        .header("User-Agent", "LinCore-Android/1.0")
                        .build()
                    call = client.newCall(request)
                    activeCall = call
                    response = call.execute()
                }
            }
            response.use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Mirror returned HTTP ${resp.code} for ${template.supportedArchLabel(primaryAbi)}")
                }
                val body = resp.body ?: throw IllegalStateException("Empty response body from mirror")
                val totalBytes = body.contentLength()
                var bytesRead = 0L
                val startMs = System.currentTimeMillis()
                var lastEmitMs = startMs
                val buf = ByteArray(32 * 1024)

                FileOutputStream(tempArchive).use { fos ->
                    body.byteStream().use { input ->
                        while (true) {
                            if (cancelFlag.get()) throw InterruptedException("Download cancelled")
                            val n = input.read(buf)
                            if (n <= 0) break
                            fos.write(buf, 0, n)
                            bytesRead += n
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs > 120L) {
                                val elapsedSec = ((now - startMs).coerceAtLeast(1L)) / 1000.0
                                _installState.value = DistroInstallState.Downloading(
                                    distroId = template.id,
                                    name = template.name,
                                    bytesRead = bytesRead,
                                    totalBytes = totalBytes,
                                    bytesPerSec = (bytesRead / elapsedSec).toLong(),
                                )
                                lastEmitMs = now
                            }
                        }
                    }
                }
            }
            activeCall = null

            if (targetRootfs.exists()) targetRootfs.deleteRecursively()
            targetRootfs.mkdirs()

            _installState.value = DistroInstallState.Extracting(template.id, template.name, 0, "Preparing archive...")
            val result = FileInputStream(tempArchive).use { fis ->
                TarExtractor.extract(
                    inputStream = fis,
                    destinationDir = targetRootfs,
                    isGzipped = true,
                    isCancelled = { cancelFlag.get() },
                    onProgress = { progress ->
                        _installState.value = DistroInstallState.Extracting(
                            distroId = template.id,
                            name = template.name,
                            filesExtracted = progress.filesExtracted,
                            currentEntry = progress.currentEntry,
                        )
                    },
                )
            }

            ensureBasicConfigs(targetRootfs)
            val stats = inspectRootfs(targetRootfs)
            _installState.value = DistroInstallState.Completed(
                distroId = template.id,
                name = template.name,
                fileCount = result.filesExtracted,
                sizeBytes = stats.sizeBytes,
            )
            Result.success(stats)
        } catch (e: InterruptedException) {
            targetRootfs.deleteRecursively()
            _installState.value = DistroInstallState.Idle
            Result.failure(e)
        } catch (e: Exception) {
            _installState.value = DistroInstallState.Failed(
                distroId = template.id,
                name = template.name,
                message = e.message ?: "Failed to install ${template.name}",
            )
            Result.failure(e)
        } finally {
            activeCall = null
            runCatching { tempArchive.delete() }
        }
    }

    suspend fun importLocalArchive(
        uri: Uri,
        displayName: String,
    ): Result<Pair<String, InstalledDistroStats>> = withContext(Dispatchers.IO) {
        cancelFlag.set(false)
        val cleanSlug = displayName
            .substringBeforeLast(".tar")
            .substringBeforeLast(".tgz")
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "custom-rootfs" }
        val distroId = "custom-$cleanSlug-${System.currentTimeMillis() % 10000}"
        val targetRootfs = getRootfsDir(distroId)
        val isXz = displayName.endsWith(".xz", ignoreCase = true) ||
            displayName.endsWith(".txz", ignoreCase = true)
        if (isXz) {
            val msg = "XZ-compressed archives (.tar.xz) aren't supported yet — please choose a .tar.gz, .tgz, or .tar rootfs archive."
            _installState.value = DistroInstallState.Failed(distroId, displayName, msg)
            return@withContext Result.failure(IllegalArgumentException(msg))
        }
        val isGzipped = displayName.endsWith(".gz", ignoreCase = true) ||
            displayName.endsWith(".tgz", ignoreCase = true)

        try {
            ensureSufficientDiskSpace(distroId, displayName)
            targetRootfs.mkdirs()
            _installState.value = DistroInstallState.Extracting(distroId, displayName, 0, "Reading local archive...")
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Unable to open selected archive.")

            val result = input.use { stream ->
                TarExtractor.extract(
                    inputStream = stream,
                    destinationDir = targetRootfs,
                    isGzipped = isGzipped,
                    isCancelled = { cancelFlag.get() },
                    onProgress = { progress ->
                        _installState.value = DistroInstallState.Extracting(
                            distroId = distroId,
                            name = displayName,
                            filesExtracted = progress.filesExtracted,
                            currentEntry = progress.currentEntry,
                        )
                    },
                )
            }
            ensureBasicConfigs(targetRootfs)
            val stats = inspectRootfs(targetRootfs)
            _installState.value = DistroInstallState.Completed(
                distroId = distroId,
                name = stats.osReleasePretty ?: cleanSlug,
                fileCount = result.filesExtracted,
                sizeBytes = stats.sizeBytes,
            )
            Result.success(distroId to stats)
        } catch (e: Exception) {
            targetRootfs.deleteRecursively()
            _installState.value = DistroInstallState.Failed(
                distroId = distroId,
                name = displayName,
                message = e.message ?: "Could not extract archive",
            )
            Result.failure(e)
        }
    }

    suspend fun deleteDistro(distroId: String) = withContext(Dispatchers.IO) {
        val dir = File(distrosRootDir, distroId)
        if (dir.exists()) dir.deleteRecursively()
    }

    suspend fun inspectRootfs(rootfsDir: File): InstalledDistroStats = withContext(Dispatchers.IO) {
        var totalSize = 0L
        var count = 0
        if (rootfsDir.exists()) {
            rootfsDir.walkTopDown().forEach { file ->
                if (file.isFile) {
                    totalSize += runCatching { file.length() }.getOrDefault(0L)
                    count++
                }
            }
        }
        val prettyName = readOsReleasePrettyName(rootfsDir)
        InstalledDistroStats(
            rootfsDir = rootfsDir,
            sizeBytes = totalSize,
            fileCount = count,
            osReleasePretty = prettyName,
        )
    }

    fun readOsReleasePrettyName(rootfsDir: File): String? {
        val candidates = listOf(
            File(rootfsDir, "etc/os-release"),
            File(rootfsDir, "usr/lib/os-release"),
        )
        for (file in candidates) {
            if (file.isFile && file.canRead()) {
                val lines = runCatching { file.readLines() }.getOrNull().orEmpty()
                val pretty = lines.firstOrNull { it.startsWith("PRETTY_NAME=") }
                    ?.substringAfter("=")
                    ?.trim('"')
                if (!pretty.isNullOrBlank()) return pretty
                val name = lines.firstOrNull { it.startsWith("NAME=") }
                    ?.substringAfter("=")
                    ?.trim('"')
                if (!name.isNullOrBlank()) return name
            }
        }
        return null
    }

    fun generateChrootScript(rootfsDir: File): String {
        val rf = rootfsDir.absolutePath
        return """
            #!/system/bin/sh
            # LinCore native chroot bootstrap (zero VM, zero CPU emulation)
            ROOTFS="$rf"
            mkdir -p "${'$'}ROOTFS/dev" "${'$'}ROOTFS/dev/pts" "${'$'}ROOTFS/proc" "${'$'}ROOTFS/sys" "${'$'}ROOTFS/tmp" "${'$'}ROOTFS/root"
            mount --bind /dev "${'$'}ROOTFS/dev"
            mount --bind /dev/pts "${'$'}ROOTFS/dev/pts"
            mount -t proc proc "${'$'}ROOTFS/proc"
            mount -t sysfs sysfs "${'$'}ROOTFS/sys"
            exec chroot "${'$'}ROOTFS" /usr/bin/env -i \
              HOME=/root TERM=xterm-256color LANG=C.UTF-8 \
              PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin \
              /bin/sh -l
        """.trimIndent()
    }

    @Suppress("unused")
    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(16 * 1024)
            var read: Int
            while (fis.read(buffer).also { read = it } > 0) {
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun ensureSufficientDiskSpace(distroId: String, name: String) {
        val available = runCatching {
            val stat = StatFs(context.filesDir.absolutePath)
            stat.availableBytes
        }.getOrDefault(Long.MAX_VALUE)
        if (available < MIN_FREE_SPACE_BYTES) {
            val availMb = available / (1024L * 1024L)
            val msg = "Not enough storage for $name (${availMb} MB free, at least 2 GB required)."
            _installState.value = DistroInstallState.Failed(distroId, name, msg)
            throw IllegalStateException(msg)
        }
    }

    private fun ensureBasicConfigs(rootfsDir: File) {
        val etcDir = File(rootfsDir, "etc").also { it.mkdirs() }
        val resolv = File(etcDir, "resolv.conf")
        if (!resolv.isFile || resolv.length() == 0L) {
            runCatching {
                if (resolv.exists()) resolv.delete()
                resolv.writeText("nameserver 8.8.8.8\nnameserver 1.1.1.1\n")
            }
        }
        val hosts = File(etcDir, "hosts")
        if (!hosts.isFile || hosts.length() == 0L) {
            runCatching {
                if (hosts.exists()) hosts.delete()
                hosts.writeText("127.0.0.1 localhost\n::1 localhost ip6-localhost\n")
            }
        }
        File(rootfsDir, "root").mkdirs()
        File(rootfsDir, "tmp").mkdirs()
    }

    /**
     * When Canonical or Alpine removes an older point release (HTTP 404),
     * inspect the official release directory index and pick the newest matching tarball.
     */
    private fun resolveLatestMirrorUrl(originalUrl: String, archLabel: String): String? = runCatching {
        val dirUrl = originalUrl.substringBeforeLast('/') + "/"
        val req = Request.Builder()
            .url(dirUrl)
            .header("User-Agent", "LinCore-Android/1.0")
            .build()
        val html = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            resp.body?.string() ?: return@runCatching null
        }
        val pattern = when {
            originalUrl.contains("ubuntu-base-") ->
                Regex("""ubuntu-base-(\d+\.\d+(?:\.\d+)?)-base-${Regex.escape(archLabel)}\.tar\.gz""")
            originalUrl.contains("alpine-minirootfs-") ->
                Regex("""alpine-minirootfs-(\d+\.\d+(?:\.\d+)?)-${Regex.escape(archLabel)}\.tar\.gz""")
            else -> return@runCatching null
        }
        val bestMatch = pattern.findAll(html)
            .map { it.value to it.groupValues[1] }
            .distinctBy { it.first }
            .maxByOrNull { (_, ver) ->
                ver.split('.').map { p -> p.toIntOrNull() ?: 0 }.let { parts ->
                    parts.getOrElse(0) { 0 } * 1_000_000 +
                        parts.getOrElse(1) { 0 } * 1_000 +
                        parts.getOrElse(2) { 0 }
                }
            }?.first ?: return@runCatching null
        dirUrl + bestMatch
    }.getOrNull()
}

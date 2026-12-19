package com.example.core.kernel

import android.content.Context
import android.os.Build
import android.os.Process
import android.os.StatFs
import android.system.Os
import java.io.File

data class KernelSnapshot(
    val kernelRelease: String,
    val kernelVersion: String,
    val sysname: String,
    val nodename: String,
    val machine: String,
    val primaryAbi: String,
    val supportedAbis: List<String>,
    val alpineArch: String,
    val ubuntuArch: String,
    val androidRelease: String,
    val apiLevel: Int,
    val deviceModel: String,
    val uid: Int,
    val pid: Int,
    val cpuCores: Int,
    val cpuModel: String,
    val memTotalKb: Long,
    val memAvailableKb: Long,
    val swapTotalKb: Long,
    val swapFreeKb: Long,
    val storageTotalBytes: Long,
    val storageFreeBytes: Long,
    val uptimeSeconds: Long,
    val loadAvg1: String,
    val loadAvg5: String,
    val loadAvg15: String,
    val seLinuxStatus: String,
    val shellPath: String,
    val hasToybox: Boolean,
    val suPath: String?,
    val prootPath: String?,
    val filesystems: List<String>,
    val pageSizeBytes: Long,
    val timestampMs: Long,
) {
    val memUsedKb: Long get() = (memTotalKb - memAvailableKb).coerceAtLeast(0L)
    val memUsedFraction: Float get() = if (memTotalKb > 0L) memUsedKb.toFloat() / memTotalKb else 0f
    val storageUsedBytes: Long get() = (storageTotalBytes - storageFreeBytes).coerceAtLeast(0L)
    val storageUsedFraction: Float get() = if (storageTotalBytes > 0L) storageUsedBytes.toFloat() / storageTotalBytes else 0f
    val isRootAvailable: Boolean get() = suPath != null
    val isProotAvailable: Boolean get() = prootPath != null

    fun formatUptime(): String {
        val days = uptimeSeconds / 86400
        val hours = (uptimeSeconds % 86400) / 3600
        val mins = (uptimeSeconds % 3600) / 60
        val secs = uptimeSeconds % 60
        return buildString {
            if (days > 0) append("${days}d ")
            if (hours > 0 || days > 0) append("${hours}h ")
            append("${mins}m ${secs}s")
        }
    }

    fun formatDiagnosticReport(): String = buildString {
        appendLine("=== LinCore Kernel Report ===")
        appendLine("Execution Layer : Direct Host Linux Kernel (No VM, No Emulation)")
        appendLine("OS / Kernel     : $sysname $kernelRelease ($machine)")
        appendLine("Version String  : $kernelVersion")
        appendLine("Host Node       : $nodename")
        appendLine("Device          : $deviceModel (Android $androidRelease, API $apiLevel)")
        appendLine("Native ABI      : $primaryAbi [${supportedAbis.joinToString()}]")
        appendLine("Linux Arch Maps : Alpine=$alpineArch | Ubuntu=$ubuntuArch")
        appendLine("CPU             : $cpuCores cores — $cpuModel")
        appendLine("Load Average    : $loadAvg1 / $loadAvg5 / $loadAvg15")
        appendLine("Memory          : ${formatKb(memUsedKb)} / ${formatKb(memTotalKb)} used")
        appendLine("Swap            : ${formatKb(swapTotalKb - swapFreeKb)} / ${formatKb(swapTotalKb)} used")
        appendLine("App Storage     : ${formatBytes(storageUsedBytes)} / ${formatBytes(storageTotalBytes)} used")
        appendLine("Uptime          : ${formatUptime()}")
        appendLine("Page Size       : $pageSizeBytes bytes")
        appendLine("Process IDs     : PID=$pid UID=$uid")
        appendLine("SELinux         : $seLinuxStatus")
        appendLine("Host Shell      : $shellPath (toybox=${if (hasToybox) "yes" else "no"})")
        appendLine("Root (su)       : ${suPath ?: "not detected"}")
        appendLine("PRoot binary    : ${prootPath ?: "not configured"}")
        if (filesystems.isNotEmpty()) {
            appendLine("Filesystems     : ${filesystems.take(18).joinToString(", ")}")
        }
    }
}

object KernelTelemetry {

    fun collect(context: Context, customProotPath: String = ""): KernelSnapshot {
        val uname = runCatching { Os.uname() }.getOrNull()
        val sysname = uname?.sysname ?: "Linux"
        val nodename = uname?.nodename ?: "localhost"
        val kernelRelease = uname?.release ?: System.getProperty("os.version") ?: "unknown"
        val machine = uname?.machine ?: Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        val kernelVersion = readProcFirstLine("/proc/version") ?: uname?.version ?: "unknown"

        val abis = Build.SUPPORTED_ABIS.toList()
        val primaryAbi = abis.firstOrNull() ?: "unknown"
        val alpineArch = mapToAlpineArch(primaryAbi)
        val ubuntuArch = mapToUbuntuArch(primaryAbi)

        val memMap = readMemInfo()
        val memTotal = memMap["MemTotal"] ?: 0L
        val memAvailable = memMap["MemAvailable"] ?: ((memMap["MemFree"] ?: 0L) + (memMap["Cached"] ?: 0L))
        val swapTotal = memMap["SwapTotal"] ?: 0L
        val swapFree = memMap["SwapFree"] ?: 0L

        val statFs = runCatching { StatFs(context.filesDir.absolutePath) }.getOrNull()
        val storageTotal = statFs?.totalBytes ?: 0L
        val storageFree = statFs?.availableBytes ?: 0L

        val uptimeSec = readProcFirstLine("/proc/uptime")
            ?.split(" ")
            ?.firstOrNull()
            ?.toDoubleOrNull()
            ?.toLong() ?: 0L

        val loadParts = readProcFirstLine("/proc/loadavg")?.split(" ").orEmpty()
        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val cpuModel = readCpuModel()

        val shellPath = findShellPath()
        val hasToybox = File("/system/bin/toybox").exists() || File("/vendor/bin/toybox").exists()
        val suPath = findSuBinary()
        val prootPath = findProotBinary(context, customProotPath)
        val seLinuxStatus = readSeLinuxStatus()
        val filesystems = readFilesystems()
        val pageSize = runCatching { Os.sysconf(android.system.OsConstants._SC_PAGESIZE) }.getOrDefault(4096L)

        return KernelSnapshot(
            kernelRelease = kernelRelease,
            kernelVersion = kernelVersion,
            sysname = sysname,
            nodename = nodename,
            machine = machine,
            primaryAbi = primaryAbi,
            supportedAbis = abis,
            alpineArch = alpineArch,
            ubuntuArch = ubuntuArch,
            androidRelease = Build.VERSION.RELEASE ?: "?",
            apiLevel = Build.VERSION.SDK_INT,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            uid = Process.myUid(),
            pid = Process.myPid(),
            cpuCores = cpuCores,
            cpuModel = cpuModel,
            memTotalKb = memTotal,
            memAvailableKb = memAvailable,
            swapTotalKb = swapTotal,
            swapFreeKb = swapFree,
            storageTotalBytes = storageTotal,
            storageFreeBytes = storageFree,
            uptimeSeconds = uptimeSec,
            loadAvg1 = loadParts.getOrNull(0) ?: "--",
            loadAvg5 = loadParts.getOrNull(1) ?: "--",
            loadAvg15 = loadParts.getOrNull(2) ?: "--",
            seLinuxStatus = seLinuxStatus,
            shellPath = shellPath,
            hasToybox = hasToybox,
            suPath = suPath,
            prootPath = prootPath,
            filesystems = filesystems,
            pageSizeBytes = pageSize,
            timestampMs = System.currentTimeMillis(),
        )
    }

    fun mapToAlpineArch(abi: String): String = when (abi.lowercase()) {
        "arm64-v8a" -> "aarch64"
        "armeabi-v7a", "armeabi" -> "armv7"
        "x86_64" -> "x86_64"
        "x86" -> "x86"
        else -> "aarch64"
    }

    fun mapToUbuntuArch(abi: String): String = when (abi.lowercase()) {
        "arm64-v8a" -> "arm64"
        "armeabi-v7a", "armeabi" -> "armhf"
        "x86_64" -> "amd64"
        else -> "arm64"
    }

    fun findShellPath(): String {
        val candidates = listOf("/system/bin/sh", "/bin/sh", "/system/xbin/sh")
        return candidates.firstOrNull { File(it).canExecute() } ?: "/system/bin/sh"
    }

    fun findSuBinary(): String? {
        val candidates = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/vendor/bin/su",
            "/data/adb/ksu/bin/su",
            "/data/adb/ap/bin/su",
            "/system/bin/.ext/.su",
        )
        return candidates.firstOrNull { runCatching { File(it).exists() && File(it).canExecute() }.getOrDefault(false) }
    }

    fun findProotBinary(context: Context, customPath: String = ""): String? {
        val candidates = buildList {
            if (customPath.isNotBlank()) add(customPath.trim())
            add("${context.applicationInfo.nativeLibraryDir}/libproot.so")
            add("${context.applicationInfo.nativeLibraryDir}/proot")
            add("/data/data/com.termux/files/usr/bin/proot")
            add("/system/xbin/proot")
            add("/system/bin/proot")
        }
        return candidates.firstOrNull { path ->
            runCatching {
                val f = File(path)
                f.exists() && f.isFile && f.canExecute()
            }.getOrDefault(false)
        }
    }

    private fun readProcFirstLine(path: String): String? = runCatching {
        File(path).bufferedReader().use { it.readLine()?.trim() }
    }.getOrNull()

    private fun readMemInfo(): Map<String, Long> = runCatching {
        val map = mutableMapOf<String, Long>()
        File("/proc/meminfo").forEachLine { line ->
            val idx = line.indexOf(':')
            if (idx > 0) {
                val key = line.substring(0, idx).trim()
                val valueToken = line.substring(idx + 1).trim().split(Regex("\\s+")).firstOrNull()
                val value = valueToken?.toLongOrNull()
                if (value != null) map[key] = value
            }
        }
        map
    }.getOrDefault(emptyMap())

    private fun readCpuModel(): String = runCatching {
        val lines = File("/proc/cpuinfo").readLines()
        val interesting = lines.firstOrNull {
            it.startsWith("Hardware", ignoreCase = true) ||
                it.startsWith("model name", ignoreCase = true) ||
                it.startsWith("Processor", ignoreCase = true)
        }
        interesting?.substringAfter(":")?.trim()?.takeIf { it.isNotBlank() }
            ?: Build.HARDWARE.takeIf { it.isNotBlank() }
            ?: Build.SOC_MODEL.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.isNotBlank() }
            ?: "ARM/x86 Linux Processor"
    }.getOrElse { Build.HARDWARE ?: "Linux Processor" }

    private fun readSeLinuxStatus(): String {
        val enforceFile = File("/sys/fs/selinux/enforce")
        runCatching {
            if (enforceFile.canRead()) {
                val v = enforceFile.readText().trim()
                return when (v) {
                    "1" -> "Enforcing"
                    "0" -> "Permissive"
                    else -> v
                }
            }
        }
        return runCatching {
            val proc = ProcessBuilder("/system/bin/getenforce").redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader().readText().trim()
            proc.waitFor()
            if (out.isNotBlank() && !out.contains("denied", ignoreCase = true)) out
            else "Enforcing (restricted)"
        }.getOrDefault("Enforcing (sandboxed)")
    }

    private fun readFilesystems(): List<String> = runCatching {
        File("/proc/filesystems").readLines()
            .mapNotNull { line ->
                val token = line.trim().split(Regex("\\s+")).lastOrNull()
                token?.takeIf { it.isNotBlank() }
            }
            .distinct()
            .sorted()
    }.getOrDefault(emptyList())
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format("%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format("%.2f GB", gb)
}

fun formatKb(kb: Long): String = formatBytes(kb * 1024L)

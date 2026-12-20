package com.example.core.shell

import com.example.core.kernel.KernelSnapshot
import com.example.core.kernel.KernelTelemetry
import com.example.core.kernel.formatKb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

enum class ShellMode(val label: String, val badge: String) {
    HOST_SHELL("Host Kernel Shell", "KERNEL"),
    CHROOT("Native Root chroot", "CHROOT"),
    PROOT("PRoot Userspace", "PROOT"),
}

enum class LineKind {
    BANNER,
    COMMAND,
    STDOUT,
    STDERR,
    SYSTEM,
}

data class TerminalLine(
    val id: Long,
    val text: String,
    val kind: LineKind,
    val promptPrefix: String = "",
    val timestampMs: Long = System.currentTimeMillis(),
)

data class TerminalSessionUiState(
    val id: String,
    val title: String,
    val mode: ShellMode,
    val distroName: String?,
    val rootfsPath: String?,
    val cwd: String,
    val osPid: Int?,
    val isRunning: Boolean,
    val isBusy: Boolean,
    val lastExitCode: Int?,
    val lines: List<TerminalLine>,
    val userLabel: String,
)

class TerminalSession(
    val id: String = UUID.randomUUID().toString(),
    initialTitle: String,
    val mode: ShellMode,
    private val homeDir: File,
    private val cacheDir: File,
    private val shellPath: String,
    private val distroName: String? = null,
    private val rootfsPath: String? = null,
    private val suPath: String? = null,
    private val prootPath: String? = null,
    private val scope: CoroutineScope,
    private val initialSnapshot: KernelSnapshot,
) {
    companion object {
        private const val MAX_LINES = 1800
        private const val STATE_MARKER = "__LINCORE_STATE__:"
        private val lineCounter = AtomicLong(1L)
    }

    @Volatile
    private var hostnameLabel: String = "lincore"

    private val _state = MutableStateFlow(
        TerminalSessionUiState(
            id = id,
            title = initialTitle,
            mode = mode,
            distroName = distroName,
            rootfsPath = rootfsPath,
            cwd = when (mode) {
                ShellMode.HOST_SHELL -> homeDir.absolutePath
                else -> "/root"
            },
            osPid = null,
            isRunning = false,
            isBusy = false,
            lastExitCode = null,
            lines = emptyList(),
            userLabel = when (mode) {
                ShellMode.CHROOT, ShellMode.PROOT -> "root"
                ShellMode.HOST_SHELL -> "android"
            },
        ),
    )
    val state: StateFlow<TerminalSessionUiState> = _state.asStateFlow()

    fun updateIdentity(username: String, hostname: String) {
        val cleanHost = hostname.trim().ifBlank { "lincore" }
        hostnameLabel = cleanHost
        if (mode == ShellMode.HOST_SHELL) {
            val cleanUser = username.trim().ifBlank { "android" }
            _state.update { it.copy(userLabel = cleanUser) }
        }
    }

    private val commandHistory = mutableListOf<String>()
    private var historyIndex = -1

    @Volatile
    private var process: Process? = null

    @Volatile
    private var stdinWriter: BufferedWriter? = null

    private var stdoutJob: Job? = null
    private var stderrJob: Job? = null
    private var waitJob: Job? = null

    fun start(showBanner: Boolean = true) {
        if (process?.isProcessAlive() == true) return
        scope.launch(Dispatchers.IO) {
            if (showBanner) {
                appendBanner()
            }
            launchProcess()
        }
    }

    private fun appendBanner() {
        val s = initialSnapshot
        val modeDesc = when (mode) {
            ShellMode.HOST_SHELL -> "Direct host ${s.shellPath} on ${s.sysname} ${s.kernelRelease}"
            ShellMode.CHROOT -> "Native chroot into ${distroName ?: "rootfs"} (no VM)"
            ShellMode.PROOT -> "PRoot userspace in ${distroName ?: "rootfs"} (ptrace, no VM)"
        }
        val banner = buildString {
            appendLine("\u001B[1;32mLinCore\u001B[0m \u001B[36mv1.0\u001B[0m  —  Native Linux · Zero VM · Zero Emulation")
            appendLine("\u001B[90m────────────────────────────────────────────────────\u001B[0m")
            appendLine("\u001B[36mKernel :\u001B[0m ${s.sysname} ${s.kernelRelease} (${s.machine})")
            appendLine("\u001B[36mCPU    :\u001B[0m ${s.cpuCores} cores · ABI ${s.primaryAbi} · Page ${s.pageSizeBytes}B")
            appendLine("\u001B[36mMemory :\u001B[0m ${formatKb(s.memAvailableKb)} free / ${formatKb(s.memTotalKb)} total")
            appendLine("\u001B[36mEngine :\u001B[0m $modeDesc")
            appendLine("\u001B[90m────────────────────────────────────────────────────\u001B[0m")
            appendLine("\u001B[90mTip: try `help`, `curl`, `wget`, `jq`, `tree`, `unzip`, `uname -a`, or `sh sysinfo.sh`\u001B[0m")
        }
        banner.trimEnd().lines().forEach { addLine(it, LineKind.BANNER) }
    }

    private fun launchProcess() {
        try {
            homeDir.mkdirs()
            cacheDir.mkdirs()

            val pb = when (mode) {
                ShellMode.HOST_SHELL -> {
                    ProcessBuilder(shellPath).apply {
                        directory(homeDir)
                        environment()["HOME"] = homeDir.absolutePath
                        environment()["TMPDIR"] = cacheDir.absolutePath
                        environment()["TERM"] = "xterm-256color"
                        environment()["LANG"] = "C.UTF-8"
                        environment()["LC_ALL"] = "C.UTF-8"
                        environment()["LINCORE_MODE"] = "kernel"
                        val existingPath = environment()["PATH"].orEmpty()
                        environment()["PATH"] = buildString {
                            append("/system/bin:/system/xbin:/vendor/bin:/sbin")
                            if (existingPath.isNotBlank()) {
                                append(":")
                                append(existingPath)
                            }
                        }
                    }
                }
                ShellMode.CHROOT -> {
                    val su = suPath ?: throw IllegalStateException("Root binary (su) not found on device.")
                    val rf = rootfsPath ?: throw IllegalStateException("Rootfs path missing.")
                    val escapedRf = rf.replace("'", "'\"'\"'")
                    val chrootScript = """
                        RF='$escapedRf'
                        mkdir -p "${'$'}RF/dev" "${'$'}RF/dev/pts" "${'$'}RF/proc" "${'$'}RF/sys" "${'$'}RF/tmp" "${'$'}RF/root" "${'$'}RF/etc"
                        mountpoint -q "${'$'}RF/dev" 2>/dev/null || mount --bind /dev "${'$'}RF/dev"
                        mountpoint -q "${'$'}RF/dev/pts" 2>/dev/null || mount --bind /dev/pts "${'$'}RF/dev/pts"
                        mountpoint -q "${'$'}RF/proc" 2>/dev/null || mount -t proc proc "${'$'}RF/proc"
                        mountpoint -q "${'$'}RF/sys" 2>/dev/null || mount -t sysfs sysfs "${'$'}RF/sys"
                        if [ ! -s "${'$'}RF/etc/resolv.conf" ]; then
                          printf 'nameserver 1.1.1.1\nnameserver 8.8.8.8\n' > "${'$'}RF/etc/resolv.conf"
                        fi
                        exec chroot "${'$'}RF" /usr/bin/env -i HOME=/root TERM=xterm-256color PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin LANG=C.UTF-8 /bin/sh -l
                    """.trimIndent()
                    ProcessBuilder(su, "-c", chrootScript).directory(homeDir)
                }
                ShellMode.PROOT -> {
                    val proot = prootPath ?: throw IllegalStateException(
                        "PRoot binary not configured. Bundle libproot.so in jniLibs/arm64-v8a or set a local PRoot path in Settings -> Terminal.",
                    )
                    val rf = rootfsPath ?: throw IllegalStateException("Rootfs path missing.")
                    val rfDir = File(rf)
                    if (!rfDir.isDirectory) {
                        throw IllegalStateException("Rootfs directory does not exist: $rf")
                    }
                    val prootTmpDir = File(homeDir.parentFile ?: cacheDir, "tmp").apply { mkdirs() }
                    val hasBash = File(rfDir, "bin/bash").exists() || File(rfDir, "usr/bin/bash").exists()
                    val shellArgs = if (hasBash) listOf("/bin/bash", "--login") else listOf("/bin/sh", "-l")
                    val cmd = buildList {
                        add(proot)
                        add("--link2symlink")
                        add("-0")
                        add("-r")
                        add(rf)
                        add("-b")
                        add("/dev")
                        add("-b")
                        add("/proc")
                        add("-b")
                        add("/sys")
                        if (File("/sdcard").exists()) {
                            add("-b")
                            add("/sdcard")
                        }
                        add("-w")
                        add("/root")
                        add("/usr/bin/env")
                        add("-i")
                        add("HOME=/root")
                        add("TERM=xterm-256color")
                        add("PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin")
                        addAll(shellArgs)
                    }
                    ProcessBuilder(cmd).apply {
                        directory(homeDir)
                        environment()["PROOT_TMP_DIR"] = prootTmpDir.absolutePath
                    }
                }
            }

            val proc = pb.start()
            process = proc
            stdinWriter = BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8))

            _state.update {
                it.copy(
                    isRunning = true,
                    isBusy = false,
                    lastExitCode = null,
                    osPid = tryGetPid(proc),
                )
            }

            // Probe actual shell PID and initial cwd silently
            if (mode == ShellMode.HOST_SHELL) {
                writeRaw("echo \"${STATE_MARKER}0:\$(pwd):\$\$\"")
            }

            stdoutJob?.cancel()
            stdoutJob = scope.launch(Dispatchers.IO) {
                runCatching {
                    BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            val current = line ?: continue
                            if (current.startsWith(STATE_MARKER)) {
                                handleStateMarker(current.removePrefix(STATE_MARKER))
                            } else {
                                addLine(current, LineKind.STDOUT)
                            }
                        }
                    }
                }
            }

            stderrJob?.cancel()
            stderrJob = scope.launch(Dispatchers.IO) {
                runCatching {
                    BufferedReader(InputStreamReader(proc.errorStream, Charsets.UTF_8)).use { reader ->
                        var line: String?
                        while (reader.readLine().also { line = it } != null) {
                            val current = line ?: continue
                            addLine(current, LineKind.STDERR)
                        }
                    }
                }
            }

            waitJob?.cancel()
            waitJob = scope.launch(Dispatchers.IO) {
                val exit = runCatching { proc.waitFor() }.getOrDefault(-1)
                _state.update {
                    it.copy(isRunning = false, isBusy = false, lastExitCode = exit, osPid = null)
                }
                addLine("[process exited with code $exit]", LineKind.SYSTEM)
                if (mode == ShellMode.PROOT && exit != 0) {
                    addLine(
                        "[proot] Exited abnormally (code $exit). Check stderr above; binary=${prootPath ?: "unset"}, rootfs=${rootfsPath ?: "unset"}.",
                        LineKind.STDERR,
                    )
                }
            }
        } catch (e: Exception) {
            _state.update { it.copy(isRunning = false, isBusy = false) }
            addLine("Failed to start shell: ${e.message ?: e::class.simpleName}", LineKind.STDERR)
        }
    }

    private fun handleStateMarker(payload: String) {
        val parts = payload.split(":", limit = 3)
        val exitCode = parts.getOrNull(0)?.toIntOrNull()
        val cwd = parts.getOrNull(1)?.takeIf { it.isNotBlank() }
        val pid = parts.getOrNull(2)?.toIntOrNull()
        _state.update { current ->
            current.copy(
                lastExitCode = exitCode ?: current.lastExitCode,
                cwd = cwd ?: current.cwd,
                osPid = pid ?: current.osPid,
                isBusy = false,
            )
        }
    }

    fun sendCommand(rawCommand: String) {
        val command = rawCommand.trimEnd('\r', '\n')
        if (command.isNotBlank()) {
            if (commandHistory.lastOrNull() != command) {
                commandHistory.add(command)
                if (commandHistory.size > 500) commandHistory.removeAt(0)
            }
            historyIndex = -1
        }

        if (command == "clear" || command == "cls") {
            clear()
            return
        }

        val current = _state.value
        val displayCwd = shortenPath(current.cwd)
        val promptPrefix = "${current.userLabel}@$hostnameLabel:$displayCwd\$ "
        addLine(command, LineKind.COMMAND, promptPrefix = promptPrefix)

        if (process?.isProcessAlive() != true) {
            addLine("[session not running — restarting...]", LineKind.SYSTEM)
            restart(showBanner = false)
            return
        }

        scope.launch(Dispatchers.IO) {
            _state.update { it.copy(isBusy = true) }
            if (mode == ShellMode.HOST_SHELL && BuiltInCliRunner.canHandle(command)) {
                val cwdDir = File(current.cwd).takeIf { it.isDirectory } ?: homeDir
                val res = BuiltInCliRunner.execute(
                    rawCommand = command,
                    cwd = cwdDir,
                    userLabel = current.userLabel,
                    hostnameLabel = hostnameLabel,
                    hasRoot = !suPath.isNullOrBlank(),
                    hasProot = !prootPath.isNullOrBlank(),
                )
                res.systemNotes.forEach { addLine(it, LineKind.SYSTEM) }
                res.stdout.forEach { addLine(it, LineKind.STDOUT) }
                res.stderr.forEach { addLine(it, LineKind.STDERR) }
                _state.update { it.copy(isBusy = false, lastExitCode = res.exitCode) }
                return@launch
            }
            val ok = writeRaw(command)
            if (ok && mode == ShellMode.HOST_SHELL) {
                writeRaw("echo \"${STATE_MARKER}\$?:\$(pwd):\$\$\"")
            } else if (!ok) {
                _state.update { it.copy(isBusy = false) }
                addLine("Unable to write to shell stdin.", LineKind.STDERR)
            }
        }
    }

    fun sendControlChar(char: Char) {
        scope.launch(Dispatchers.IO) {
            when (char.lowercaseChar()) {
                'c' -> sendInterrupt()
                'd' -> {
                    addLine("^D", LineKind.SYSTEM)
                    runCatching { stdinWriter?.close() }
                }
                'l' -> clear()
                else -> {
                    val code = char.uppercaseChar().code - 64
                    if (code in 1..26) {
                        writeRaw(code.toChar().toString(), addNewline = false)
                    }
                }
            }
        }
    }

    fun sendInterrupt() {
        scope.launch(Dispatchers.IO) {
            addLine("^C", LineKind.SYSTEM)
            val proc = process
            val pid = _state.value.osPid
            if (proc != null && proc.isProcessAlive()) {
                // Attempt POSIX SIGINT via kill first, then graceful restart if needed
                val signaled = if (pid != null && pid > 0) {
                    runCatching {
                        val killProc = ProcessBuilder(
                            KernelTelemetry.findShellPath(),
                            "-c",
                            "pkill -INT -P $pid 2>/dev/null || kill -INT $pid 2>/dev/null",
                        ).start()
                        killProc.waitFor() == 0
                    }.getOrDefault(false)
                } else {
                    false
                }
                if (!signaled) {
                    runCatching { proc.destroy() }
                } else {
                    _state.update { it.copy(isBusy = false) }
                }
            }
        }
    }

    fun navigateHistoryUp(): String? {
        if (commandHistory.isEmpty()) return null
        if (historyIndex == -1) {
            historyIndex = commandHistory.lastIndex
        } else if (historyIndex > 0) {
            historyIndex--
        }
        return commandHistory.getOrNull(historyIndex)
    }

    fun navigateHistoryDown(): String {
        if (historyIndex == -1) return ""
        return if (historyIndex < commandHistory.lastIndex) {
            historyIndex++
            commandHistory[historyIndex]
        } else {
            historyIndex = -1
            ""
        }
    }

    fun tabComplete(input: String): String {
        val token = input.substringAfterLast(' ')
        if (token.isBlank()) return input
        val prefix = input.substring(0, input.length - token.length)

        val cwd = File(_state.value.cwd)
        val searchDir: File
        val namePrefix: String
        val pathPrefix: String

        val slashIdx = token.lastIndexOf('/')
        if (slashIdx >= 0) {
            pathPrefix = token.substring(0, slashIdx + 1)
            namePrefix = token.substring(slashIdx + 1)
            searchDir = if (pathPrefix.startsWith("/")) File(pathPrefix) else File(cwd, pathPrefix)
        } else {
            pathPrefix = ""
            namePrefix = token
            searchDir = cwd
        }

        val matches = mutableListOf<String>()
        runCatching {
            searchDir.listFiles()
                ?.filter { it.name.startsWith(namePrefix) }
                ?.sortedBy { it.name }
                ?.forEach { file ->
                    val suffix = if (file.isDirectory) "/" else ""
                    matches.add("$pathPrefix${file.name}$suffix")
                }
        }

        // Also check common system commands if completing first word
        if (prefix.isEmpty() && slashIdx < 0) {
            listOf("/system/bin", "/system/xbin").forEach { binPath ->
                runCatching {
                    File(binPath).listFiles()
                        ?.filter { it.name.startsWith(namePrefix) && it.canExecute() }
                        ?.take(20)
                        ?.forEach { matches.add(it.name) }
                }
            }
        }

        val unique = matches.distinct().sorted()
        return when {
            unique.isEmpty() -> input
            unique.size == 1 -> prefix + unique.first()
            else -> {
                val lcp = longestCommonPrefix(unique)
                if (lcp.length > token.length) {
                    prefix + lcp
                } else {
                    addLine(unique.take(24).joinToString("  "), LineKind.SYSTEM)
                    input
                }
            }
        }
    }

    fun rename(newTitle: String) {
        if (newTitle.isNotBlank()) {
            _state.update { it.copy(title = newTitle.trim()) }
        }
    }

    fun clear() {
        _state.update { it.copy(lines = emptyList()) }
    }

    fun restart(showBanner: Boolean = true) {
        close()
        clear()
        start(showBanner = showBanner)
    }

    fun appendSystemNote(text: String) {
        addLine(text, LineKind.SYSTEM)
    }

    @Volatile
    private var lastCols: Int = 80

    @Volatile
    private var lastRows: Int = 24

    /**
     * Guards terminal resize against <= 0 dimensions and closed/dead sessions.
     * Minimum size is clamped to 1x1.
     */
    fun resize(cols: Int, rows: Int) {
        val proc = process ?: return
        if (!_state.value.isRunning || !proc.isProcessAlive()) return
        val safeCols = cols.coerceAtLeast(1)
        val safeRows = rows.coerceAtLeast(1)
        if (safeCols == lastCols && safeRows == lastRows) return
        lastCols = safeCols
        lastRows = safeRows
    }

    fun restoreTranscript(transcript: String, restoredCwd: String? = null) {
        if (!restoredCwd.isNullOrBlank()) {
            _state.update { it.copy(cwd = restoredCwd) }
            scope.launch(Dispatchers.IO) {
                val escaped = restoredCwd.replace("'", "'\"'\"'")
                writeRaw("cd '$escaped' 2>/dev/null")
            }
        }
        if (transcript.isNotBlank()) {
            addLine("── restored previous session ──", LineKind.SYSTEM)
            transcript.lines().takeLast(120).forEach { line ->
                if (line.isNotEmpty()) addLine(line, LineKind.STDOUT)
            }
        }
    }

    fun getPlainTranscript(): String = buildString {
        _state.value.lines.forEach { line ->
            if (line.kind == LineKind.COMMAND) {
                append(line.promptPrefix)
            }
            appendLine(AnsiParser.stripAnsi(line.text))
        }
    }

    fun getTranscriptForSave(): String =
        _state.value.lines
            .takeLast(80)
            .joinToString("\n") { AnsiParser.stripAnsi(it.text) }

    fun close() {
        stdoutJob?.cancel()
        stderrJob?.cancel()
        waitJob?.cancel()
        runCatching { stdinWriter?.close() }
        runCatching { process?.destroy() }
        stdinWriter = null
        process = null
        _state.update { it.copy(isRunning = false, isBusy = false, osPid = null) }
    }

    private fun writeRaw(text: String, addNewline: Boolean = true): Boolean {
        return try {
            val writer = stdinWriter ?: return false
            writer.write(text)
            if (addNewline) writer.newLine()
            writer.flush()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun addLine(text: String, kind: LineKind, promptPrefix: String = "") {
        val newLine = TerminalLine(
            id = lineCounter.getAndIncrement(),
            text = text,
            kind = kind,
            promptPrefix = promptPrefix,
        )
        _state.update { current ->
            val updated = if (current.lines.size >= MAX_LINES) {
                current.lines.drop(current.lines.size - MAX_LINES + 1) + newLine
            } else {
                current.lines + newLine
            }
            current.copy(lines = updated)
        }
    }

    private fun shortenPath(path: String): String {
        val home = homeDir.absolutePath
        return when {
            path == home -> "~"
            path.startsWith("$home/") -> "~${path.removePrefix(home)}"
            else -> path
        }
    }

    private fun Process.isProcessAlive(): Boolean = try {
        exitValue()
        false
    } catch (_: IllegalThreadStateException) {
        true
    }

    private fun tryGetPid(proc: Process): Int? = runCatching {
        val field = proc.javaClass.getDeclaredField("pid")
        field.isAccessible = true
        field.getInt(proc)
    }.getOrNull()

    private fun longestCommonPrefix(values: List<String>): String {
        if (values.isEmpty()) return ""
        var prefix = values.first()
        for (item in values.drop(1)) {
            while (!item.startsWith(prefix)) {
                prefix = prefix.dropLast(1)
                if (prefix.isEmpty()) return ""
            }
        }
        return prefix
    }
}

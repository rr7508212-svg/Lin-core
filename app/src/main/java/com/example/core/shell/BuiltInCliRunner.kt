package com.example.core.shell

import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import android.util.Base64
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

data class BuiltInResult(
    val exitCode: Int,
    val stdout: List<String> = emptyList(),
    val stderr: List<String> = emptyList(),
    val systemNotes: List<String> = emptyList(),
)

/**
 * Real pure-Kotlin CLI utilities for LinCore's unrooted Android host shell.
 * Android 10+ (targetSdk 29+) blocks executing binaries downloaded into writable
 * app data directories, so these tools run natively inside the JVM using OkHttp,
 * org.json, java.util.zip, and java.security — zero root and zero fake output.
 */
object BuiltInCliRunner {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val availableTools: Set<String> = setOf(
        "curl", "wget", "jq", "tree", "unzip",
        "sha256sum", "md5sum", "base64",
        "whoami", "hostname", "lpm", "help",
    )

    private val handledCommands: Set<String> = availableTools + setOf(
        "sudo", "apt", "apt-get", "dpkg", "apk", "pkg", "dnf", "yum", "pacman",
    )

    fun canHandle(rawCommand: String): Boolean {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) return false
        val tokens = tokenize(trimmed)
        val cmd = tokens.firstOrNull() ?: return false
        // Let shell redirections/loops/subshells pass through to /system/bin/sh unless
        // it's a single built-in or sudo/pkg command without shell chaining operators.
        if (trimmed.contains("&&") || trimmed.contains("||") || trimmed.contains(";")) {
            return cmd in setOf("apt", "apt-get", "dpkg", "apk", "pkg", "sudo")
        }
        if (trimmed.contains("|")) {
            // Handle simple `curl <url> | jq <filter>`
            val pipeParts = trimmed.split("|", limit = 2)
            if (pipeParts.size == 2) {
                val left = tokenize(pipeParts[0].trim()).firstOrNull()
                val right = tokenize(pipeParts[1].trim()).firstOrNull()
                if (left == "curl" && right == "jq") return true
            }
            return false
        }
        return cmd in handledCommands
    }

    fun execute(
        rawCommand: String,
        cwd: File,
        userLabel: String,
        hostnameLabel: String,
        hasRoot: Boolean,
        hasProot: Boolean,
    ): BuiltInResult {
        val trimmed = rawCommand.trim()

        // Simple built-in pipe: `curl ... | jq ...`
        if (trimmed.contains("|") && !trimmed.contains("&&") && !trimmed.contains("||") && !trimmed.contains(";")) {
            val parts = trimmed.split("|", limit = 2)
            val leftTokens = tokenize(parts[0].trim())
            val rightTokens = tokenize(parts[1].trim())
            if (leftTokens.firstOrNull() == "curl" && rightTokens.firstOrNull() == "jq") {
                val curlRes = runCurl(leftTokens.drop(1), cwd)
                if (curlRes.exitCode != 0) return curlRes
                val body = curlRes.stdout.joinToString("\n")
                return runJq(rightTokens.drop(1), cwd, stdinOverride = body)
            }
        }

        val tokens = tokenize(trimmed)
        val cmd = tokens.firstOrNull() ?: return BuiltInResult(0)
        val args = tokens.drop(1)

        return when (cmd) {
            "whoami" -> BuiltInResult(0, stdout = listOf(userLabel))
            "hostname" -> BuiltInResult(0, stdout = listOf(hostnameLabel))
            "curl" -> runCurl(args, cwd)
            "wget" -> runWget(args, cwd)
            "jq" -> runJq(args, cwd, stdinOverride = null)
            "tree" -> runTree(args, cwd)
            "unzip" -> runUnzip(args, cwd)
            "sha256sum" -> runDigest("SHA-256", args, cwd)
            "md5sum" -> runDigest("MD5", args, cwd)
            "base64" -> runBase64(args, cwd)
            "help", "lpm" -> runHelp(hasRoot, hasProot)
            "sudo" -> runSudo(args, cwd, userLabel, hostnameLabel, hasRoot, hasProot)
            "apt", "apt-get", "dpkg", "apk", "pkg", "dnf", "yum", "pacman" ->
                runPackageNotice(cmd, args, hasRoot, hasProot)
            else -> BuiltInResult(127, stderr = listOf("$cmd: command not found"))
        }
    }

    private fun runSudo(
        args: List<String>,
        cwd: File,
        userLabel: String,
        hostnameLabel: String,
        hasRoot: Boolean,
        hasProot: Boolean,
    ): BuiltInResult {
        if (args.isEmpty()) {
            return BuiltInResult(1, stderr = listOf("usage: sudo <command>"))
        }
        val innerCmd = args.first()
        if (innerCmd in availableTools) {
            val res = execute(
                rawCommand = args.joinToString(" ") { quoteIfNeeded(it) },
                cwd = cwd,
                userLabel = userLabel,
                hostnameLabel = hostnameLabel,
                hasRoot = hasRoot,
                hasProot = hasProot,
            )
            return res.copy(
                systemNotes = listOf("[note] Running built-in '$innerCmd' without root (Android host shell has no sudo).") + res.systemNotes,
            )
        }
        if (innerCmd in setOf("apt", "apt-get", "dpkg", "apk", "pkg", "dnf", "yum", "pacman")) {
            return runPackageNotice(innerCmd, args.drop(1), hasRoot, hasProot)
        }
        return BuiltInResult(
            exitCode = 1,
            stderr = listOf("sudo: unavailable on unrooted Android host shell (/system/bin/sh)"),
            systemNotes = listOf(
                if (hasRoot) {
                    "[tip] Root (su) detected — open 'Distros & Root' and launch a Chroot terminal for full sudo/root."
                } else {
                    "[tip] Android does not allow sudo on unrooted phones. For full Linux packages (apt/apk/npm/python/Claude Code), open 'Distros & Root' -> Unrooted Workarounds (Termux + proot-distro)."
                },
            ),
        )
    }

    private fun runPackageNotice(
        pkgCmd: String,
        args: List<String>,
        hasRoot: Boolean,
        hasProot: Boolean,
    ): BuiltInResult {
        val action = args.firstOrNull()?.lowercase().orEmpty()
        val requested = args.drop(1).filterNot { it.startsWith("-") }
        val builtInMatches = requested.filter { it.lowercase() in availableTools }
        val externalMissing = requested.filter { it.lowercase() !in availableTools }

        val notes = mutableListOf<String>()

        if (action == "list" || action == "list-builtin" || args.isEmpty()) {
            notes += "LinCore built-in tools (ready now, no root needed):"
            notes += "  curl, wget, jq, tree, unzip, sha256sum, md5sum, base64, whoami, hostname"
            notes += "For full Debian/Ubuntu/Alpine packages (apt/apk/git/python3/nodejs/claude-code):"
            notes += "  Open 'Distros & Root' -> Unrooted Workarounds (Termux + proot-distro)."
            return BuiltInResult(0, stdout = notes)
        }

        if (builtInMatches.isNotEmpty() && externalMissing.isEmpty() && (action == "install" || action == "add")) {
            return BuiltInResult(
                exitCode = 0,
                stdout = builtInMatches.map { "✓ '$it' is already built into LinCore and ready to use right now!" },
                systemNotes = listOf("[tip] Try running `${builtInMatches.first()} --help` or `help` to see all built-in tools."),
            )
        }

        if (builtInMatches.isNotEmpty()) {
            notes += "✓ Already built in (no install needed): ${builtInMatches.joinToString(", ")}"
        }

        val missingLabel = if (externalMissing.isNotEmpty()) externalMissing.joinToString(" ") else "packages"
        notes += when {
            hasRoot ->
                "[root available] Open 'Distros & Root', install Ubuntu/Alpine, then tap 'Chroot' to run `$pkgCmd ${args.joinToString(" ")}` natively."
            hasProot ->
                "[PRoot ready] Open 'Distros & Root', install Ubuntu/Alpine, then tap 'PRoot' to run `$pkgCmd ${args.joinToString(" ")}`."
            else ->
                "[why] Android (targetSdk 37) blocks executing downloaded native binaries in app folders without root (chroot) or a bundled PRoot engine."
        }

        if (!hasRoot && !hasProot) {
            notes += "[workaround] Install Termux (from F-Droid) and run:"
            notes += "  pkg update && pkg install proot-distro"
            notes += "  proot-distro install ubuntu && proot-distro login ubuntu"
            notes += "  apt update && apt install -y $missingLabel"
            if (externalMissing.any { it.contains("claude", ignoreCase = true) }) {
                notes += "[Claude Code CLI] Inside Termux Ubuntu: apt install -y nodejs npm && npm install -g @anthropic-ai/claude-code"
            }
            notes += "[tip] Open 'Distros & Root' for one-tap copy buttons and direct Termux launch."
        }

        return BuiltInResult(
            exitCode = if (builtInMatches.isNotEmpty() && externalMissing.isEmpty()) 0 else 1,
            stderr = if (externalMissing.isNotEmpty()) {
                listOf("$pkgCmd: cannot install native binary package(s) [$missingLabel] inside /system/bin/sh")
            } else {
                emptyList()
            },
            systemNotes = notes,
        )
    }

    private fun runHelp(hasRoot: Boolean, hasProot: Boolean): BuiltInResult {
        val lines = buildList {
            add("LinCore Built-in CLI Tools (work right now without root):")
            add("  curl <url>      Real HTTP/HTTPS client (-s, -I, -o file, -O, -X, -H, -d)")
            add("  wget <url>      Download file to current folder (-O file, -P dir)")
            add("  jq [filter]     Format or query JSON (supports `curl <url> | jq .key`)")
            add("  tree [-L n]     Print directory tree")
            add("  unzip <file>    List (-l) or extract (-d dir) .zip archives")
            add("  sha256sum <f>   Compute SHA-256 checksum")
            add("  md5sum <f>      Compute MD5 checksum")
            add("  base64 [-d] <f> Encode or decode Base64")
            add("  whoami          Show your local Linux username")
            add("  hostname        Show your local device hostname")
            add("  lpm list        List built-in tools & package manager status")
            add("")
            add("Linux Rootfs Status: root=${if (hasRoot) "READY" else "no"} | PRoot=${if (hasProot) "READY" else "not set"}")
            if (!hasRoot && !hasProot) {
                add("Run inside LinCore (no root): open 'Distros & Root' for Claude, Ubuntu VM (Codespaces w/ real sudo apt + Claude Code CLI), VS Code, Colab, StackBlitz & Photopea.")
                add("Or for local offline Ubuntu: 'Distros & Root' -> Unrooted Workarounds (Termux + proot-distro).")
            }
        }
        return BuiltInResult(0, stdout = lines)
    }

    private fun runCurl(args: List<String>, cwd: File): BuiltInResult {
        if (args.isEmpty() || "-h" in args || "--help" in args) {
            return BuiltInResult(
                0,
                stdout = listOf(
                    "usage: curl [options] <url>",
                    "  -s, --silent     Hide status summary",
                    "  -I, --head       Fetch HTTP headers only",
                    "  -i, --include    Include response headers in output",
                    "  -o <file>        Write body to file",
                    "  -O               Write body using remote filename",
                    "  -X <method>      HTTP method (GET, POST, PUT, DELETE)",
                    "  -H <header>      Add header ('Key: Value')",
                    "  -d <data>        Request body data (implies POST)",
                ),
            )
        }
        var url: String? = null
        var method = "GET"
        var headOnly = false
        var includeHeaders = false
        var silent = false
        var outputPath: String? = null
        var useRemoteName = false
        var bodyData: String? = null
        val headers = mutableListOf<Pair<String, String>>()

        var i = 0
        while (i < args.size) {
            val a = args[i]
            when {
                a == "-s" || a == "--silent" || a == "-sS" || a == "-fsSL" || a == "-L" || a == "--location" || a == "-S" -> {
                    if (a.contains("s")) silent = true
                }
                a == "-I" || a == "--head" -> {
                    headOnly = true
                    method = "HEAD"
                }
                a == "-i" || a == "--include" -> includeHeaders = true
                a == "-O" -> useRemoteName = true
                a == "-o" || a == "--output" -> outputPath = args.getOrNull(++i)
                a == "-X" || a == "--request" -> method = args.getOrNull(++i)?.uppercase() ?: "GET"
                a == "-H" || a == "--header" -> {
                    val h = args.getOrNull(++i).orEmpty()
                    val colon = h.indexOf(':')
                    if (colon > 0) {
                        headers += h.substring(0, colon).trim() to h.substring(colon + 1).trim()
                    }
                }
                a == "-d" || a == "--data" || a == "--data-raw" -> {
                    bodyData = args.getOrNull(++i).orEmpty()
                    if (method == "GET") method = "POST"
                }
                a.startsWith("http://") || a.startsWith("https://") -> url = a
                !a.startsWith("-") && url == null -> url = if (a.contains('.')) "https://$a" else a
            }
            i++
        }

        val targetUrl = url ?: return BuiltInResult(2, stderr = listOf("curl: no URL specified"))
        return runCatching {
            val reqBuilder = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", "curl/8.6.0 LinCore-Android")
            headers.forEach { (k, v) -> reqBuilder.header(k, v) }
            val reqBody = when {
                bodyData != null -> {
                    val ct = headers.firstOrNull { it.first.equals("Content-Type", ignoreCase = true) }?.second
                        ?: "application/x-www-form-urlencoded"
                    bodyData.toRequestBody(ct.toMediaTypeOrNull())
                }
                method in setOf("POST", "PUT", "PATCH") -> ByteArray(0).toRequestBody(null)
                else -> null
            }
            reqBuilder.method(method, reqBody)

            client.newCall(reqBuilder.build()).execute().use { resp ->
                val out = mutableListOf<String>()
                if (headOnly || includeHeaders) {
                    out += "HTTP/${if (resp.protocol.name.contains("2")) "2" else "1.1"} ${resp.code} ${resp.message}"
                    resp.headers.forEach { (k, v) -> out += "$k: $v" }
                    if (includeHeaders && !headOnly) out += ""
                }
                if (!headOnly) {
                    val bodyBytes = resp.body?.bytes() ?: ByteArray(0)
                    val destFile = when {
                        !outputPath.isNullOrBlank() -> resolveFile(cwd, outputPath)
                        useRemoteName -> {
                            val name = targetUrl.substringBefore('?').substringAfterLast('/').ifBlank { "index.html" }
                            File(cwd, name)
                        }
                        else -> null
                    }
                    if (destFile != null) {
                        destFile.parentFile?.mkdirs()
                        destFile.writeBytes(bodyBytes)
                        if (!silent) out += "Saved ${bodyBytes.size} bytes -> ${destFile.absolutePath}"
                    } else {
                        val text = String(bodyBytes, Charsets.UTF_8)
                        val lines = text.lines()
                        if (lines.size > 400) {
                            out.addAll(lines.take(400))
                            out += "... (${lines.size - 400} more lines truncated; use -o <file> to save full response)"
                        } else {
                            out.addAll(lines)
                        }
                    }
                }
                BuiltInResult(if (resp.isSuccessful) 0 else 22, stdout = out)
            }
        }.getOrElse { err ->
            BuiltInResult(1, stderr = listOf("curl: ${err.message ?: err::class.simpleName}"))
        }
    }

    private fun runWget(args: List<String>, cwd: File): BuiltInResult {
        if (args.isEmpty() || "-h" in args || "--help" in args) {
            return BuiltInResult(0, stdout = listOf("usage: wget [-q] [-O file] [-P dir] <url>"))
        }
        var url: String? = null
        var outputFile: String? = null
        var outputDir: File = cwd
        var quiet = false
        var i = 0
        while (i < args.size) {
            when (val a = args[i]) {
                "-q", "--quiet" -> quiet = true
                "-O", "--output-document" -> outputFile = args.getOrNull(++i)
                "-P", "--directory-prefix" -> args.getOrNull(++i)?.let { outputDir = resolveFile(cwd, it) }
                else -> if (!a.startsWith("-") && url == null) url = a
            }
            i++
        }
        val targetUrl = url ?: return BuiltInResult(1, stderr = listOf("wget: missing URL"))
        val destName = outputFile ?: targetUrl.substringBefore('?').substringAfterLast('/').ifBlank { "index.html" }
        val dest = if (outputFile != null) resolveFile(cwd, outputFile) else File(outputDir, destName)
        return runCatching {
            val req = Request.Builder().url(targetUrl).header("User-Agent", "Wget/1.21 LinCore-Android").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return BuiltInResult(8, stderr = listOf("wget: HTTP ${resp.code} ${resp.message}"))
                }
                dest.parentFile?.mkdirs()
                val bytes = resp.body?.bytes() ?: ByteArray(0)
                dest.writeBytes(bytes)
                val out = if (quiet) emptyList() else listOf("Saved '${dest.name}' (${bytes.size} bytes) -> ${dest.parentFile?.absolutePath}")
                BuiltInResult(0, stdout = out)
            }
        }.getOrElse { err ->
            BuiltInResult(1, stderr = listOf("wget: ${err.message ?: err::class.simpleName}"))
        }
    }

    private fun runJq(args: List<String>, cwd: File, stdinOverride: String?): BuiltInResult {
        val filter = args.firstOrNull { !it.startsWith("-") } ?: "."
        val fileArg = args.filterNot { it.startsWith("-") }.getOrNull(1)
        val raw = when {
            stdinOverride != null -> stdinOverride
            fileArg != null -> {
                val f = resolveFile(cwd, fileArg)
                if (!f.isFile) return BuiltInResult(1, stderr = listOf("jq: $fileArg: No such file"))
                runCatching { f.readText() }.getOrElse { return BuiltInResult(1, stderr = listOf("jq: ${it.message}")) }
            }
            else -> return BuiltInResult(0, stdout = listOf("usage: jq [filter] <file.json>   or   curl <url> | jq .field"))
        }
        return runCatching {
            val parsed = JSONTokener(raw.trim()).nextValue()
            val selected = applyJqPath(parsed, filter.trim())
            val formatted = when (selected) {
                is JSONObject -> selected.toString(2)
                is JSONArray -> selected.toString(2)
                else -> selected?.toString() ?: "null"
            }
            BuiltInResult(0, stdout = formatted.lines().take(400))
        }.getOrElse { err ->
            BuiltInResult(5, stderr = listOf("jq: parse error: ${err.message}"))
        }
    }

    private fun applyJqPath(root: Any?, filter: String): Any? {
        if (filter.isBlank() || filter == ".") return root
        val segments = filter.removePrefix(".").split(".").filter { it.isNotBlank() }
        var cur: Any? = root
        for (seg in segments) {
            val bracketIdx = seg.indexOf('[')
            if (bracketIdx >= 0 && seg.endsWith("]")) {
                val key = seg.substring(0, bracketIdx)
                val idxStr = seg.substring(bracketIdx + 1, seg.length - 1)
                if (key.isNotEmpty() && cur is JSONObject) {
                    cur = if (cur.has(key)) cur.get(key) else return null
                }
                val idx = idxStr.toIntOrNull()
                cur = if (cur is JSONArray && idx != null && idx in 0 until cur.length()) cur.get(idx) else return null
            } else {
                cur = when (cur) {
                    is JSONObject -> if (cur.has(seg)) cur.get(seg) else return null
                    else -> return null
                }
            }
        }
        return cur
    }

    private fun runTree(args: List<String>, cwd: File): BuiltInResult {
        var maxDepth = 3
        var target = cwd
        var i = 0
        while (i < args.size) {
            when (val a = args[i]) {
                "-L" -> maxDepth = args.getOrNull(++i)?.toIntOrNull()?.coerceIn(1, 6) ?: 3
                else -> if (!a.startsWith("-")) target = resolveFile(cwd, a)
            }
            i++
        }
        if (!target.exists()) return BuiltInResult(1, stderr = listOf("tree: ${target.path}: No such file or directory"))
        val out = mutableListOf(target.name.ifBlank { target.absolutePath })
        var dirs = 0
        var files = 0
        fun walk(dir: File, prefix: String, depth: Int) {
            if (depth > maxDepth || out.size > 300) return
            val entries = dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })).orEmpty()
            entries.forEachIndexed { idx, f ->
                val isLast = idx == entries.lastIndex
                val branch = if (isLast) "└── " else "├── "
                out += "$prefix$branch${f.name}${if (f.isDirectory) "/" else ""}"
                if (f.isDirectory) {
                    dirs++
                    walk(f, prefix + if (isLast) "    " else "│   ", depth + 1)
                } else {
                    files++
                }
            }
        }
        if (target.isDirectory) walk(target, "", 1)
        out += ""
        out += "$dirs directories, $files files"
        return BuiltInResult(0, stdout = out)
    }

    private fun runUnzip(args: List<String>, cwd: File): BuiltInResult {
        if (args.isEmpty() || "-h" in args || "--help" in args) {
            return BuiltInResult(0, stdout = listOf("usage: unzip [-l] <archive.zip> [-d dest_dir]"))
        }
        val listOnly = "-l" in args
        var archiveArg: String? = null
        var destDir = cwd
        var i = 0
        while (i < args.size) {
            when (val a = args[i]) {
                "-l" -> Unit
                "-d" -> args.getOrNull(++i)?.let { destDir = resolveFile(cwd, it) }
                else -> if (!a.startsWith("-") && archiveArg == null) archiveArg = a
            }
            i++
        }
        val archFile = archiveArg?.let { resolveFile(cwd, it) }
            ?: return BuiltInResult(1, stderr = listOf("unzip: missing archive path"))
        if (!archFile.isFile) return BuiltInResult(9, stderr = listOf("unzip: cannot find $archiveArg"))

        return runCatching {
            val out = mutableListOf<String>()
            val canonicalDest = destDir.canonicalFile
            var extracted = 0
            ZipInputStream(FileInputStream(archFile)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (listOnly) {
                        out += "${entry.size.coerceAtLeast(0)}\t${entry.name}"
                    } else {
                        val target = File(destDir, entry.name).canonicalFile
                        if (!target.path.startsWith(canonicalDest.path)) {
                            throw SecurityException("Blocked zip path traversal: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            target.mkdirs()
                        } else {
                            target.parentFile?.mkdirs()
                            FileOutputStream(target).use { fos -> zis.copyTo(fos) }
                            extracted++
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            if (!listOnly) out += "Extracted $extracted files -> ${destDir.absolutePath}"
            BuiltInResult(0, stdout = out)
        }.getOrElse { err ->
            BuiltInResult(1, stderr = listOf("unzip: ${err.message ?: err::class.simpleName}"))
        }
    }

    private fun runDigest(algo: String, args: List<String>, cwd: File): BuiltInResult {
        if (args.isEmpty()) return BuiltInResult(1, stderr = listOf("${algo.lowercase()}sum: missing file operand"))
        val out = mutableListOf<String>()
        val err = mutableListOf<String>()
        args.forEach { name ->
            val f = resolveFile(cwd, name)
            if (!f.isFile) {
                err += "$name: No such file"
            } else {
                val md = MessageDigest.getInstance(algo)
                FileInputStream(f).use { fis ->
                    val buf = ByteArray(16 * 1024)
                    var n: Int
                    while (fis.read(buf).also { n = it } > 0) md.update(buf, 0, n)
                }
                val hex = md.digest().joinToString("") { "%02x".format(it) }
                out += "$hex  $name"
            }
        }
        return BuiltInResult(if (err.isEmpty()) 0 else 1, stdout = out, stderr = err)
    }

    private fun runBase64(args: List<String>, cwd: File): BuiltInResult {
        val decode = "-d" in args || "--decode" in args
        val target = args.firstOrNull { !it.startsWith("-") }
            ?: return BuiltInResult(1, stderr = listOf("usage: base64 [-d] <file>"))
        val f = resolveFile(cwd, target)
        if (!f.isFile) return BuiltInResult(1, stderr = listOf("base64: $target: No such file"))
        return runCatching {
            val out = if (decode) {
                String(Base64.decode(f.readText(), Base64.DEFAULT), Charsets.UTF_8)
            } else {
                Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)
            }
            BuiltInResult(0, stdout = out.lines())
        }.getOrElse { BuiltInResult(1, stderr = listOf("base64: ${it.message}")) }
    }

    private fun resolveFile(cwd: File, path: String): File {
        val expanded = if (path.startsWith("~/")) File(cwd, path.removePrefix("~/")) else File(path)
        return if (expanded.isAbsolute) expanded else File(cwd, path)
    }

    private fun quoteIfNeeded(s: String): String =
        if (s.any { it.isWhitespace() }) "'${s.replace("'", "'\\''")}'" else s

    internal fun tokenize(input: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inSingle = false
        var inDouble = false
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c == '\\' && !inSingle && i + 1 < input.length -> {
                    cur.append(input[++i])
                }
                c == '\'' && !inDouble -> inSingle = !inSingle
                c == '"' && !inSingle -> inDouble = !inDouble
                c.isWhitespace() && !inSingle && !inDouble -> {
                    if (cur.isNotEmpty()) {
                        result += cur.toString()
                        cur.clear()
                    }
                }
                else -> cur.append(c)
            }
            i++
        }
        if (cur.isNotEmpty()) result += cur.toString()
        return result
    }
}

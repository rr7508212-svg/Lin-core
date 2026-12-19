package com.example.core.files

import android.content.Context
import android.system.Os
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class WorkspaceFileItem(
    val file: File,
    val name: String,
    val isDirectory: Boolean,
    val isSymlink: Boolean,
    val symlinkTarget: String?,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val permissions: String,
    val isExecutable: Boolean,
)

class FileWorkspaceManager(private val context: Context) {
    val homeDir: File = File(context.filesDir, "home").also { it.mkdirs() }
    val desktopDir: File get() = File(homeDir, "Desktop").also { it.mkdirs() }
    val downloadsDir: File get() = File(homeDir, "Downloads").also { it.mkdirs() }
    val documentsDir: File get() = File(homeDir, "Documents").also { it.mkdirs() }
    val scriptsDir: File get() = File(homeDir, "Scripts").also { it.mkdirs() }
    val configDir: File get() = File(homeDir, ".config/lincore").also { it.mkdirs() }

    fun ensureStarterScripts() {
        desktopDir
        downloadsDir
        documentsDir
        scriptsDir
        configDir

        val sysinfo = File(scriptsDir, "sysinfo.sh")
        if (!sysinfo.exists()) {
            sysinfo.writeText(
                """
                #!/system/bin/sh
                echo "=== LinCore Host Kernel Snapshot ==="
                echo "Kernel : $(uname -a)"
                echo "User   : $(id)"
                echo "PWD    : $(pwd)"
                echo ""
                echo "--- Memory ---"
                head -n 5 /proc/meminfo
                echo ""
                echo "--- Storage ---"
                df -h "$homeDir" 2>/dev/null || df -h
                """.trimIndent() + "\n",
            )
            sysinfo.setExecutable(true, false)
        }

        val netcheck = File(scriptsDir, "netcheck.sh")
        if (!netcheck.exists()) {
            netcheck.writeText(
                """
                #!/system/bin/sh
                echo "=== Network Interfaces ==="
                ip addr 2>/dev/null || ifconfig 2>/dev/null || cat /proc/net/dev
                """.trimIndent() + "\n",
            )
            netcheck.setExecutable(true, false)
        }

        val readme = File(documentsDir, "README.txt")
        if (!readme.exists()) {
            readme.writeText(
                """
                Welcome to LinCore Desktop — Local Linux Pocket PC
                ===================================================
                No virtual machine. No CPU emulation.
                Runs natively on your phone's Linux kernel.

                Your persistent folders (kept even when shut down):
                  ~/Desktop            Desktop files
                  ~/Downloads          Browser downloads (shared in rooted chroot!)
                  ~/Documents          Notes & projects
                  ~/Scripts            Runnable shell scripts
                  ~/.config/lincore/   shell.json (UI layout) & session.json (auto-resume)

                Use the Power button in the panel to Save & Power Off with
                zero background processes remaining.
                """.trimIndent() + "\n",
            )
        }
    }

    suspend fun listDirectory(dir: File): List<WorkspaceFileItem> = withContext(Dispatchers.IO) {
        if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
        val entries = dir.listFiles().orEmpty()
        entries.map { file ->
            val lstat = runCatching { Os.lstat(file.absolutePath) }.getOrNull()
            val isSymlink = lstat != null && android.system.OsConstants.S_ISLNK(lstat.st_mode)
            val symlinkTarget = if (isSymlink) runCatching { Os.readlink(file.absolutePath) }.getOrNull() else null
            val perms = if (lstat != null) formatPosixMode(lstat.st_mode) else fallbackPerms(file)
            WorkspaceFileItem(
                file = file,
                name = file.name,
                isDirectory = file.isDirectory && !isSymlink,
                isSymlink = isSymlink,
                symlinkTarget = symlinkTarget,
                sizeBytes = if (file.isFile) runCatching { file.length() }.getOrDefault(0L) else 0L,
                lastModifiedMs = runCatching { file.lastModified() }.getOrDefault(0L),
                permissions = perms,
                isExecutable = file.canExecute() && !file.isDirectory,
            )
        }.sortedWith(compareByDescending<WorkspaceFileItem> { it.isDirectory }.thenBy { it.name.lowercase() })
    }

    suspend fun readTextFile(file: File, maxBytes: Int = 256 * 1024): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists()) throw IllegalStateException("File does not exist.")
            if (file.length() > maxBytes) {
                throw IllegalStateException("File is larger than ${maxBytes / 1024} KB (binary/large file preview skipped).")
            }
            file.readText(Charsets.UTF_8)
        }
    }

    suspend fun writeTextFile(file: File, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(content, Charsets.UTF_8)
            if (file.name.endsWith(".sh")) {
                file.setExecutable(true, false)
            }
        }
    }

    suspend fun createFile(parentDir: File, name: String, initialContent: String = ""): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = name.trim().replace("/", "")
                if (safeName.isBlank()) throw IllegalArgumentException("File name cannot be empty.")
                val target = File(parentDir, safeName)
                if (target.exists()) throw IllegalStateException("A file with that name already exists.")
                target.writeText(initialContent, Charsets.UTF_8)
                if (safeName.endsWith(".sh")) {
                    target.setExecutable(true, false)
                }
                target
            }
        }

    suspend fun createFolder(parentDir: File, name: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = name.trim().replace("/", "")
            if (safeName.isBlank()) throw IllegalArgumentException("Folder name cannot be empty.")
            val target = File(parentDir, safeName)
            if (target.exists()) throw IllegalStateException("Folder already exists.")
            if (!target.mkdirs()) throw IllegalStateException("Could not create folder.")
            target
        }
    }

    suspend fun renameItem(file: File, newName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = newName.trim().replace("/", "")
            if (safeName.isBlank()) throw IllegalArgumentException("Name cannot be empty.")
            val dest = File(file.parentFile, safeName)
            if (dest.exists()) throw IllegalStateException("An item named '$safeName' already exists.")
            if (!file.renameTo(dest)) throw IllegalStateException("Rename failed.")
            dest
        }
    }

    suspend fun deleteItem(file: File): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            if (file.isDirectory) file.deleteRecursively() else file.delete()
        }
    }

    private fun formatPosixMode(mode: Int): String {
        val type = when {
            android.system.OsConstants.S_ISDIR(mode) -> 'd'
            android.system.OsConstants.S_ISLNK(mode) -> 'l'
            else -> '-'
        }
        val chars = charArrayOf(
            type,
            if ((mode and 0b100_000_000) != 0) 'r' else '-',
            if ((mode and 0b010_000_000) != 0) 'w' else '-',
            if ((mode and 0b001_000_000) != 0) 'x' else '-',
            if ((mode and 0b000_100_000) != 0) 'r' else '-',
            if ((mode and 0b000_010_000) != 0) 'w' else '-',
            if ((mode and 0b000_001_000) != 0) 'x' else '-',
            if ((mode and 0b000_000_100) != 0) 'r' else '-',
            if ((mode and 0b000_000_010) != 0) 'w' else '-',
            if ((mode and 0b000_000_001) != 0) 'x' else '-',
        )
        return String(chars)
    }

    private fun fallbackPerms(file: File): String = buildString {
        append(if (file.isDirectory) 'd' else '-')
        append(if (file.canRead()) 'r' else '-')
        append(if (file.canWrite()) 'w' else '-')
        append(if (file.canExecute()) 'x' else '-')
        append("------")
    }
}

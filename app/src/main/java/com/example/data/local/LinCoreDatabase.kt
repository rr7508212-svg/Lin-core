package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DistroEntity::class,
        SnippetEntity::class,
        CommandHistoryEntity::class,
        BookmarkEntity::class,
        DownloadEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class LinCoreDatabase : RoomDatabase() {
    abstract fun distroDao(): DistroDao
    abstract fun snippetDao(): SnippetDao
    abstract fun historyDao(): CommandHistoryDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun downloadDao(): DownloadDao

    companion object {
        @Volatile
        private var INSTANCE: LinCoreDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS browser_bookmarks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        url TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS download_log (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        fileName TEXT NOT NULL,
                        filePath TEXT NOT NULL,
                        sourceUrl TEXT NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        completedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        fun getInstance(context: Context): LinCoreDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LinCoreDatabase::class.java,
                    "lincore_local.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        val seedBookmarks: List<BookmarkEntity> = listOf(
            BookmarkEntity(title = "Firefox Home", url = "about:firefox-home"),
            BookmarkEntity(title = "DuckDuckGo", url = "https://duckduckgo.com/"),
            BookmarkEntity(title = "Mozilla", url = "https://www.mozilla.org/en-US/firefox/"),
            BookmarkEntity(title = "GitHub", url = "https://github.com/"),
            BookmarkEntity(title = "Alpine Downloads", url = "https://alpinelinux.org/downloads/"),
            BookmarkEntity(title = "Ubuntu Base", url = "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/"),
            BookmarkEntity(title = "Arch Wiki", url = "https://wiki.archlinux.org/"),
        )

        val seedSnippets: List<SnippetEntity> = listOf(
            SnippetEntity(
                title = "Kernel & Arch",
                command = "uname -a && getprop ro.product.cpu.abi",
                description = "Print live Linux kernel release, machine architecture, and Android native ABI.",
                category = "System",
                isBuiltIn = true,
            ),
            SnippetEntity(
                title = "Identity & Groups",
                command = "id && whoami",
                description = "Verify UID, GID, and sandbox SELinux context.",
                category = "System",
                isBuiltIn = true,
            ),
            SnippetEntity(
                title = "CPU Hardware",
                command = "cat /proc/cpuinfo | head -n 30",
                description = "Read real processor cores and feature flags directly from /proc.",
                category = "System",
                isBuiltIn = true,
            ),
            SnippetEntity(
                title = "Memory Breakdown",
                command = "cat /proc/meminfo | head -n 14",
                description = "Inspect live RAM, caches, buffers, and swap usage from the kernel.",
                category = "System",
                isBuiltIn = true,
            ),
            SnippetEntity(
                title = "Running Processes",
                command = "ps -A -o PID,USER,NAME | head -n 30",
                description = "List active host processes visible to this Linux user.",
                category = "System",
                isBuiltIn = true,
            ),
            SnippetEntity(
                title = "Storage Mounts",
                command = "df -h",
                description = "Check free disk capacity across mounted Android filesystems.",
                category = "Files",
                isBuiltIn = true,
            ),
            SnippetEntity(
                title = "List Downloads",
                command = "ls -la ~/Downloads",
                description = "View files downloaded via the LinCore Browser.",
                category = "Files",
                isBuiltIn = true,
            ),
            SnippetEntity(
                title = "Network Interfaces",
                command = "ip addr 2>/dev/null || cat /proc/net/dev",
                description = "Inspect active Wi-Fi, cellular, and loopback network adapters.",
                category = "Network",
                isBuiltIn = true,
            ),
            SnippetEntity(
                title = "Run System Info Script",
                command = "sh ~/Scripts/sysinfo.sh",
                description = "Execute the starter hardware/kernel diagnostic script.",
                category = "Shell",
                isBuiltIn = true,
            ),
            SnippetEntity(
                title = "Alpine Update (chroot)",
                command = "apk update && apk upgrade",
                description = "Refresh packages inside an Alpine Linux chroot session.",
                category = "Packages",
                isBuiltIn = true,
            ),
            SnippetEntity(
                title = "Ubuntu Update (chroot)",
                command = "apt update && apt list --upgradable",
                description = "Refresh apt package indexes inside an Ubuntu Base chroot session.",
                category = "Packages",
                isBuiltIn = true,
            ),
        )
    }
}

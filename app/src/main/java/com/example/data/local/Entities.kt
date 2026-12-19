package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "installed_distros")
data class DistroEntity(
    @PrimaryKey val id: String,
    val name: String,
    val version: String,
    val arch: String,
    val rootfsPath: String,
    val sizeBytes: Long,
    val fileCount: Int,
    val packageManager: String,
    val installedAtMs: Long,
)

@Entity(tableName = "command_snippets")
data class SnippetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val command: String,
    val description: String,
    val category: String,
    val isBuiltIn: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "command_history")
data class CommandHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val command: String,
    val executedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "browser_bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val url: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "download_log")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fileName: String,
    val filePath: String,
    val sourceUrl: String,
    val sizeBytes: Long,
    val completedAtMs: Long = System.currentTimeMillis(),
)

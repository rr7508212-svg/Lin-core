package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DistroDao {
    @Query("SELECT * FROM installed_distros ORDER BY installedAtMs DESC")
    fun observeAll(): Flow<List<DistroEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(distro: DistroEntity)

    @Query("DELETE FROM installed_distros WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SnippetDao {
    @Query("SELECT * FROM command_snippets ORDER BY isBuiltIn ASC, createdAtMs DESC")
    fun observeAll(): Flow<List<SnippetEntity>>

    @Query("SELECT COUNT(*) FROM command_snippets")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(snippet: SnippetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(snippets: List<SnippetEntity>)

    @Update
    suspend fun update(snippet: SnippetEntity)

    @Delete
    suspend fun delete(snippet: SnippetEntity)
}

@Dao
interface CommandHistoryDao {
    @Query("SELECT * FROM command_history ORDER BY executedAtMs DESC LIMIT 100")
    fun observeRecent(): Flow<List<CommandHistoryEntity>>

    @Insert
    suspend fun insert(entry: CommandHistoryEntity)

    @Query("DELETE FROM command_history")
    suspend fun clearAll()
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM browser_bookmarks ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT COUNT(*) FROM browser_bookmarks")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(bookmarks: List<BookmarkEntity>)

    @Delete
    suspend fun delete(bookmark: BookmarkEntity)
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM download_log ORDER BY completedAtMs DESC LIMIT 100")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Insert
    suspend fun insert(entry: DownloadEntity)

    @Query("DELETE FROM download_log WHERE id = :id")
    suspend fun deleteById(id: Long)
}

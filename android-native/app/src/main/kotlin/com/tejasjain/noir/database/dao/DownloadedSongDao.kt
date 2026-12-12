package com.tejasjain.noir.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.tejasjain.noir.database.entity.DownloadedSongEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadedSongDao {
    @Query("SELECT * FROM downloaded_songs ORDER BY downloadedAtMs DESC")
    fun observeAll(): Flow<List<DownloadedSongEntity>>

    @Query("SELECT * FROM downloaded_songs ORDER BY downloadedAtMs DESC")
    suspend fun getAll(): List<DownloadedSongEntity>

    @Query("SELECT * FROM downloaded_songs WHERE songId = :songId LIMIT 1")
    suspend fun getById(songId: String): DownloadedSongEntity?

    @Query("SELECT COUNT(*) FROM downloaded_songs WHERE isAutoDownload = 1")
    suspend fun getAutoDownloadCount(): Int

    @Upsert
    suspend fun upsert(entity: DownloadedSongEntity)

    @Query("DELETE FROM downloaded_songs WHERE songId = :songId")
    suspend fun deleteById(songId: String)

    @Query("DELETE FROM downloaded_songs")
    suspend fun deleteAll()
}

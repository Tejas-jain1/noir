package com.tejasjain.noir.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.tejasjain.noir.database.entity.SongPlayStatsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SongPlayStatsDao {
    @Query("SELECT * FROM song_play_stats WHERE trackKey = :trackKey LIMIT 1")
    suspend fun findByKey(trackKey: String): SongPlayStatsEntity?

    @Query("SELECT * FROM song_play_stats ORDER BY playCount DESC, lastPlayedAtMs DESC LIMIT :limit")
    fun observeTopPlayed(limit: Int = 50): Flow<List<SongPlayStatsEntity>>

    @Query("SELECT * FROM song_play_stats ORDER BY playCount DESC, lastPlayedAtMs DESC LIMIT :limit")
    suspend fun getTopPlayed(limit: Int = 100): List<SongPlayStatsEntity>

    @Query("SELECT * FROM song_play_stats WHERE lastPlayedAtMs >= :sinceMs ORDER BY playCount DESC, totalListenMs DESC LIMIT :limit")
    suspend fun mostPlayedSince(sinceMs: Long, limit: Int = 100): List<SongPlayStatsEntity>

    @Query("SELECT * FROM song_play_stats WHERE lastPlayedAtMs >= :sinceMs ORDER BY playCount DESC, totalListenMs DESC LIMIT :limit")
    fun observeMostPlayedSince(sinceMs: Long, limit: Int = 100): Flow<List<SongPlayStatsEntity>>

    @Query("SELECT * FROM song_play_stats ORDER BY lastPlayedAtMs DESC LIMIT :limit")
    suspend fun recentlyPlayed(limit: Int = 30): List<SongPlayStatsEntity>

    @Query("SELECT SUM(totalListenMs) FROM song_play_stats WHERE lastPlayedAtMs >= :sinceMs")
    fun observeTotalListenMsSince(sinceMs: Long): Flow<Long?>

    @Query("SELECT SUM(playCount) FROM song_play_stats WHERE lastPlayedAtMs >= :sinceMs")
    fun observeTotalPlaysSince(sinceMs: Long): Flow<Int?>

    @Upsert
    suspend fun upsert(entity: SongPlayStatsEntity)

    @Query("DELETE FROM song_play_stats")
    suspend fun clearAll()
}

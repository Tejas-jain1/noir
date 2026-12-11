package com.tejasjain.noir.database.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import com.tejasjain.noir.database.entity.ListeningHistoryEntity
import com.tejasjain.noir.database.entity.SongEntity
import kotlinx.coroutines.flow.Flow

data class ListeningHistoryWithSong(
    val historyId: Long,
    val playedAtMs: Long,
    val progressMs: Long,
    @Embedded val song: SongEntity
)

@Dao
interface ListeningHistoryDao {
    @Query(
        """
        SELECT h.id AS historyId, h.playedAtMs AS playedAtMs, h.progressMs AS progressMs, s.*
        FROM listening_history h
        INNER JOIN songs s ON s.id = h.songId
        ORDER BY h.playedAtMs DESC
        LIMIT :limit
        """
    )
    fun observeRecentHistory(limit: Int = 50): Flow<List<ListeningHistoryWithSong>>

    @Insert
    suspend fun insertHistory(entry: ListeningHistoryEntity)

    @Query("DELETE FROM listening_history")
    suspend fun clearHistory()
}

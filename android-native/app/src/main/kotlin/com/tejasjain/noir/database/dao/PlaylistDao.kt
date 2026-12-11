package com.tejasjain.noir.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.tejasjain.noir.database.entity.PlaylistEntity
import com.tejasjain.noir.database.entity.PlaylistTrackCrossRef
import com.tejasjain.noir.database.entity.SongEntity
import kotlinx.coroutines.flow.Flow

data class PlaylistSummaryRow(
    val id: String,
    val name: String,
    val description: String,
    val coverUri: String?,
    val sourceType: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val trackCount: Int
)

@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT p.*, COUNT(pt.songId) AS trackCount
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON p.id = pt.playlistId
        GROUP BY p.id
        ORDER BY p.updatedAtMs DESC
        """
    )
    fun observePlaylistSummaries(): Flow<List<PlaylistSummaryRow>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    fun observePlaylistById(playlistId: String): Flow<PlaylistEntity?>

    @Query(
        """
        SELECT s.* FROM songs s
        INNER JOIN playlist_tracks pt ON s.id = pt.songId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """
    )
    fun observeSongsForPlaylist(playlistId: String): Flow<List<SongEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Query("UPDATE playlists SET name = :name, description = :description, updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun updatePlaylistMeta(playlistId: String, name: String, description: String, updatedAtMs: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun nextTrackPosition(playlistId: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistTrack(crossRef: PlaylistTrackCrossRef)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: String, songId: String)

    @Query("UPDATE playlists SET updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun touchPlaylist(playlistId: String, updatedAtMs: Long)

    @Transaction
    suspend fun addSongToPlaylist(playlistId: String, songId: String, nowMs: Long = System.currentTimeMillis()) {
        val nextPos = nextTrackPosition(playlistId)
        insertPlaylistTrack(PlaylistTrackCrossRef(playlistId = playlistId, songId = songId, position = nextPos, addedAtMs = nowMs))
        touchPlaylist(playlistId, nowMs)
    }
}

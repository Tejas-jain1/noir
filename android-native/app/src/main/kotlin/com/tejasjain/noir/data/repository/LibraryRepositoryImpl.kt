package com.tejasjain.noir.data.repository

import com.tejasjain.noir.data.download.OfflineDownloadManager
import com.tejasjain.noir.data.mapper.toDomain
import com.tejasjain.noir.data.mapper.toEntity
import com.tejasjain.noir.database.dao.LikedSongDao
import com.tejasjain.noir.database.dao.ListeningHistoryDao
import com.tejasjain.noir.database.dao.PlaylistDao
import com.tejasjain.noir.database.dao.SongDao
import com.tejasjain.noir.database.entity.LikedSongEntity
import com.tejasjain.noir.database.entity.ListeningHistoryEntity
import com.tejasjain.noir.database.entity.PlaylistEntity
import com.tejasjain.noir.domain.model.ListeningHistoryItem
import com.tejasjain.noir.domain.model.Playlist
import com.tejasjain.noir.domain.model.PlaylistWithSongs
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.LibraryRepository
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

@Singleton
class LibraryRepositoryImpl @Inject constructor(
    private val songDao: SongDao,
    private val likedSongDao: LikedSongDao,
    private val playlistDao: PlaylistDao,
    private val listeningHistoryDao: ListeningHistoryDao,
    private val offlineDownloadManager: OfflineDownloadManager
) : LibraryRepository {

    override fun observeLikedSongs(): Flow<List<Song>> =
        likedSongDao.observeLikedSongs().map { list -> list.map { it.toDomain() } }

    override fun observeIsLiked(songId: String): Flow<Boolean> =
        likedSongDao.observeIsLiked(songId)

    override suspend fun toggleLike(song: Song) {
        if (likedSongDao.isLiked(song.id)) {
            likedSongDao.removeLike(song.id)
        } else {
            songDao.upsertSongs(listOf(song.toEntity()))
            likedSongDao.insertLike(LikedSongEntity(songId = song.id))
            offlineDownloadManager.onSongLiked(song)
        }
    }

    override fun observePlaylists(): Flow<List<Playlist>> =
        playlistDao.observePlaylistSummaries().map { rows -> rows.map { it.toDomain() } }

    override fun observePlaylistWithSongs(playlistId: String): Flow<PlaylistWithSongs?> =
        combine(
            playlistDao.observePlaylistById(playlistId),
            playlistDao.observeSongsForPlaylist(playlistId)
        ) { playlistEntity, songEntities ->
            playlistEntity?.let { entity ->
                val songs = songEntities.map { it.toDomain() }
                PlaylistWithSongs(
                    playlist = entity.toDomain(trackCount = songs.size),
                    songs = songs
                )
            }
        }

    override suspend fun createPlaylist(name: String, description: String): Playlist {
        val now = System.currentTimeMillis()
        val entity = PlaylistEntity(
            id = "pl-${UUID.randomUUID()}",
            name = name.trim().ifEmpty { "Untitled Playlist" },
            description = description.trim(),
            createdAtMs = now,
            updatedAtMs = now
        )
        playlistDao.upsertPlaylist(entity)
        return entity.toDomain(trackCount = 0)
    }

    override suspend fun renamePlaylist(playlistId: String, name: String, description: String) {
        playlistDao.updatePlaylistMeta(
            playlistId = playlistId,
            name = name.trim().ifEmpty { "Untitled Playlist" },
            description = description.trim(),
            updatedAtMs = System.currentTimeMillis()
        )
    }

    override suspend fun deletePlaylist(playlistId: String) {
        playlistDao.deletePlaylist(playlistId)
    }

    override suspend fun addSongToPlaylist(playlistId: String, songId: String) {
        playlistDao.addSongToPlaylist(playlistId = playlistId, songId = songId)
    }

    override suspend fun addSongToPlaylist(playlistId: String, song: Song) {
        songDao.upsertSongs(listOf(song.toEntity()))
        playlistDao.addSongToPlaylist(playlistId = playlistId, songId = song.id)
    }

    override suspend fun removeSongFromPlaylist(playlistId: String, songId: String) {
        playlistDao.removeSongFromPlaylist(playlistId = playlistId, songId = songId)
        playlistDao.touchPlaylist(playlistId = playlistId, updatedAtMs = System.currentTimeMillis())
    }

    override fun observeListeningHistory(limit: Int): Flow<List<ListeningHistoryItem>> =
        listeningHistoryDao.observeRecentHistory(limit).map { rows -> rows.map { it.toDomain() } }

    override suspend fun recordPlayback(song: Song, progressMs: Long) {
        songDao.upsertSongs(listOf(song.toEntity()))
        listeningHistoryDao.insertHistory(
            ListeningHistoryEntity(
                songId = song.id,
                playedAtMs = System.currentTimeMillis(),
                progressMs = progressMs
            )
        )
    }

    override suspend fun clearHistory() {
        listeningHistoryDao.clearHistory()
    }
}

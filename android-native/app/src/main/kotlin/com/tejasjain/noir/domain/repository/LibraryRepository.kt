package com.tejasjain.noir.domain.repository

import com.tejasjain.noir.domain.model.ListeningHistoryItem
import com.tejasjain.noir.domain.model.Playlist
import com.tejasjain.noir.domain.model.PlaylistWithSongs
import com.tejasjain.noir.domain.model.Song
import kotlinx.coroutines.flow.Flow

interface LibraryRepository {
    fun observeLikedSongs(): Flow<List<Song>>
    fun observeIsLiked(songId: String): Flow<Boolean>
    suspend fun toggleLike(song: Song)

    fun observePlaylists(): Flow<List<Playlist>>
    fun observePlaylistWithSongs(playlistId: String): Flow<PlaylistWithSongs?>
    suspend fun createPlaylist(name: String, description: String = ""): Playlist
    suspend fun renamePlaylist(playlistId: String, name: String, description: String)
    suspend fun deletePlaylist(playlistId: String)
    suspend fun addSongToPlaylist(playlistId: String, songId: String)
    suspend fun addSongToPlaylist(playlistId: String, song: Song)
    suspend fun removeSongFromPlaylist(playlistId: String, songId: String)

    fun observeListeningHistory(limit: Int = 50): Flow<List<ListeningHistoryItem>>
    suspend fun recordPlayback(song: Song, progressMs: Long = 0L)
    suspend fun clearHistory()
}

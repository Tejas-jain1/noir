package com.tejasjain.noir.domain.repository

import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.network.saavn.SaavnAlbumDetails
import com.tejasjain.noir.network.saavn.SaavnArtistDetails
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class OnlineDiscoveryFeed(
    val isLoading: Boolean = false,
    val trendingTracks: List<Song> = emptyList(),
    val newReleases: List<Song> = emptyList(),
    val recommendedTracks: List<Song> = emptyList(),
    val heroTracks: List<Song> = emptyList(),
    val errorMessage: String? = null,
    val lastUpdatedMs: Long = 0L
) {
    val allTracks: List<Song>
        get() = (heroTracks + trendingTracks + newReleases + recommendedTracks).distinctBy { it.id }
}

interface MusicRepository {
    fun observeAllSongs(): Flow<List<Song>>
    fun observeLocalSongs(): Flow<List<Song>>
    fun observeOnlineDiscovery(): StateFlow<OnlineDiscoveryFeed>
    fun searchSongs(query: String): Flow<List<Song>>
    fun observeSongsByArtist(artist: String): Flow<List<Song>>
    fun observeSongsByAlbum(album: String): Flow<List<Song>>
    suspend fun getSongById(songId: String): Song?
    suspend fun refreshLocalLibrary(): Result<Int>
    suspend fun refreshOnlineDiscovery(forceRefresh: Boolean = false): Result<OnlineDiscoveryFeed>
    suspend fun searchOnlineMusic(query: String, maxResults: Int = 24): Result<List<Song>>
    suspend fun fetchOnlineMoodTracks(moodQuery: String): Result<List<Song>>
    suspend fun fetchArtistDetails(artistName: String): Result<SaavnArtistDetails?>
    suspend fun fetchAlbumDetails(albumTitle: String): Result<SaavnAlbumDetails?>
}

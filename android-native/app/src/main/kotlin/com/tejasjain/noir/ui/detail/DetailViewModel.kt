package com.tejasjain.noir.ui.detail

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.LibraryRepository
import com.tejasjain.noir.domain.repository.MusicRepository
import com.tejasjain.noir.network.saavn.SaavnAlbumDetails
import com.tejasjain.noir.network.saavn.SaavnArtistDetails
import com.tejasjain.noir.network.saavn.SaavnArtworkUtils
import com.tejasjain.noir.playback.PlaybackState
import com.tejasjain.noir.playback.PlayerController
import com.tejasjain.noir.ui.explore.ArtistGroup
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ArtistDetailUiState(
    val artistName: String = "",
    val artworkUri: String? = null,
    val monthlyListeners: String = "Verified Artist",
    val tracks: List<Song> = emptyList(),
    val similarArtists: List<ArtistGroup> = emptyList(),
    val likedIds: Set<String> = emptySet()
)

data class AlbumDetailUiState(
    val albumTitle: String = "",
    val artistName: String = "",
    val artworkUri: String? = null,
    val year: Int = 0,
    val tracks: List<Song> = emptyList(),
    val likedIds: Set<String> = emptySet()
)

@HiltViewModel
class ArtistDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val musicRepository: MusicRepository,
    private val libraryRepository: LibraryRepository,
    private val playerController: PlayerController
) : ViewModel() {

    private val artistName: String = Uri.decode(savedStateHandle.get<String>("artistName") ?: "").trim()
    private val remoteArtistDetails = MutableStateFlow<SaavnArtistDetails?>(null)
    val playbackState: StateFlow<PlaybackState> = playerController.playbackState

    init {
        if (artistName.isNotBlank()) {
            viewModelScope.launch {
                musicRepository.fetchArtistDetails(artistName)
                    .onSuccess { details -> remoteArtistDetails.value = details }
            }
        }
    }

    val uiState: StateFlow<ArtistDetailUiState> = combine(
        musicRepository.observeSongsByArtist(artistName),
        musicRepository.observeOnlineDiscovery(),
        musicRepository.observeAllSongs(),
        remoteArtistDetails,
        libraryRepository.observeLikedSongs()
    ) { localArtistTracks, discovery, allSongs, remoteDetails, liked ->
        val discoveryMatches = discovery.allTracks.filter {
            it.artist.equals(artistName, ignoreCase = true) ||
                it.artist.contains(artistName, ignoreCase = true)
        }
        val remoteTracks = remoteDetails?.tracks.orEmpty()
        val mergedArtistTracks = (remoteTracks + discoveryMatches + localArtistTracks)
            .distinctBy { it.id }

        val similarPool = (discovery.allTracks + allSongs).distinctBy { it.id }
        val similar = similarPool
            .groupBy { it.artist.ifBlank { "Unknown Artist" } }
            .entries
            .filter { !it.key.equals(artistName, ignoreCase = true) }
            .sortedByDescending { it.value.size }
            .take(8)
            .map { (name, list) ->
                ArtistGroup(
                    name = name,
                    songs = list,
                    artworkUri = SaavnArtworkUtils.findFeaturedArtistPortrait(name)
                        ?: list.firstNotNullOfOrNull { it.artworkUri }
                )
            }

        val resolvedName = remoteDetails?.name?.takeIf { it.isNotBlank() } ?: artistName.ifBlank { "Artist" }
        val portrait = remoteDetails?.portraitUrl
            ?: SaavnArtworkUtils.findFeaturedArtistPortrait(resolvedName)
            ?: mergedArtistTracks.firstNotNullOfOrNull { it.artworkUri }

        ArtistDetailUiState(
            artistName = resolvedName,
            artworkUri = portrait,
            monthlyListeners = remoteDetails?.monthlyListeners ?: "Verified Artist",
            tracks = mergedArtistTracks,
            similarArtists = similar,
            likedIds = liked.map { it.id }.toSet()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ArtistDetailUiState(artistName = artistName)
    )

    fun playAll(shuffle: Boolean = false) {
        val list = uiState.value.tracks
        if (list.isEmpty()) return
        val target = if (shuffle) list.shuffled() else list
        playerController.playSong(target.first(), target)
    }

    fun playSong(song: Song, queue: List<Song> = uiState.value.tracks) =
        playerController.playSong(song, queue)

    fun toggleLike(song: Song) {
        viewModelScope.launch { libraryRepository.toggleLike(song) }
    }

    fun addToQueue(song: Song) = playerController.addToQueue(song)

    fun playNext(song: Song) = playerController.playNext(song)
}

@HiltViewModel
class AlbumDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val musicRepository: MusicRepository,
    private val libraryRepository: LibraryRepository,
    private val playerController: PlayerController
) : ViewModel() {

    private val albumTitle: String = Uri.decode(savedStateHandle.get<String>("albumTitle") ?: "").trim()
    private val remoteAlbumDetails = MutableStateFlow<SaavnAlbumDetails?>(null)
    val playbackState: StateFlow<PlaybackState> = playerController.playbackState

    init {
        if (albumTitle.isNotBlank()) {
            viewModelScope.launch {
                musicRepository.fetchAlbumDetails(albumTitle)
                    .onSuccess { details -> remoteAlbumDetails.value = details }
            }
        }
    }

    val uiState: StateFlow<AlbumDetailUiState> = combine(
        musicRepository.observeSongsByAlbum(albumTitle),
        musicRepository.observeOnlineDiscovery(),
        remoteAlbumDetails,
        libraryRepository.observeLikedSongs()
    ) { localTracks, discovery, remoteDetails, liked ->
        val discoveryMatches = discovery.allTracks.filter {
            it.album.equals(albumTitle, ignoreCase = true)
        }
        val remoteTracks = remoteDetails?.tracks.orEmpty()
        val merged = (remoteTracks + discoveryMatches + localTracks)
            .distinctBy { it.id }

        AlbumDetailUiState(
            albumTitle = remoteDetails?.title?.takeIf { it.isNotBlank() } ?: albumTitle.ifBlank { "Album" },
            artistName = remoteDetails?.artist?.takeIf { it.isNotBlank() }
                ?: merged.firstOrNull()?.artist
                ?: "Various Artists",
            artworkUri = remoteDetails?.posterUrl
                ?: merged.firstNotNullOfOrNull { it.artworkUri },
            year = remoteDetails?.year?.takeIf { it > 0 }
                ?: merged.firstOrNull { it.year > 0 }?.year
                ?: 0,
            tracks = merged,
            likedIds = liked.map { it.id }.toSet()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AlbumDetailUiState(albumTitle = albumTitle)
    )

    fun playAll(shuffle: Boolean = false) {
        val list = uiState.value.tracks
        if (list.isEmpty()) return
        val target = if (shuffle) list.shuffled() else list
        playerController.playSong(target.first(), target)
    }

    fun playSong(song: Song) = playerController.playSong(song, uiState.value.tracks)

    fun toggleLike(song: Song) {
        viewModelScope.launch { libraryRepository.toggleLike(song) }
    }

    fun addToQueue(song: Song) = playerController.addToQueue(song)

    fun playNext(song: Song) = playerController.playNext(song)
}

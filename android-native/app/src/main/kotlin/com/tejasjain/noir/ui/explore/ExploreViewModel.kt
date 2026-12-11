package com.tejasjain.noir.ui.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.domain.model.Playlist
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.LibraryRepository
import com.tejasjain.noir.domain.repository.MusicRepository
import com.tejasjain.noir.network.saavn.SaavnArtworkUtils
import com.tejasjain.noir.playback.PlaybackState
import com.tejasjain.noir.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ExploreTab(val label: String) {
    ALL("All Discovery"),
    CHARTS("Charts & Drops"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists")
}

data class ArtistGroup(
    val name: String,
    val songs: List<Song>,
    val artworkUri: String?
)

data class AlbumGroup(
    val title: String,
    val artist: String,
    val year: Int,
    val songs: List<Song>,
    val artworkUri: String?
)

data class ExploreUiState(
    val selectedTab: ExploreTab = ExploreTab.ALL,
    val isRefreshing: Boolean = false,
    val refreshGeneration: Int = 0,
    val trendingTracks: List<Song> = emptyList(),
    val newReleases: List<Song> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val likedIds: Set<String> = emptySet(),
    val totalTracks: Int = 0
)

@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val libraryRepository: LibraryRepository,
    private val playerController: PlayerController
) : ViewModel() {

    private val selectedTab = MutableStateFlow(ExploreTab.ALL)
    private val isRefreshing = MutableStateFlow(false)
    private val refreshGeneration = MutableStateFlow(0)

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState

    init {
        viewModelScope.launch {
            musicRepository.refreshOnlineDiscovery(forceRefresh = false)
        }
    }

    private val libraryMetaFlow = combine(
        musicRepository.observeAllSongs(),
        libraryRepository.observePlaylists(),
        libraryRepository.observeLikedSongs()
    ) { localSongs, playlists, liked ->
        Triple(localSongs, playlists, liked)
    }

    val uiState: StateFlow<ExploreUiState> = combine(
        musicRepository.observeOnlineDiscovery(),
        libraryMetaFlow,
        selectedTab,
        combine(isRefreshing, refreshGeneration) { refreshing, gen -> refreshing to gen }
    ) { discovery, (localSongs, playlists, liked), tab, (refreshing, gen) ->
        val likedSet = liked.map { it.id }.toSet()
        val combinedSongs = (discovery.allTracks + liked + localSongs).distinctBy { it.id }

        val trendingPool = (discovery.trendingTracks + liked + localSongs).distinctBy { it.id }
        val rotatedTrending = if (trendingPool.isEmpty()) {
            emptyList()
        } else {
            val shift = (gen * 4) % trendingPool.size
            (trendingPool.drop(shift) + trendingPool.take(shift)).take(15)
        }

        val newReleases = (
            discovery.newReleases +
                localSongs.sortedWith(compareByDescending<Song> { it.year }.thenByDescending { it.dateAddedSec })
            ).distinctBy { it.id }.take(15)

        val artists = combinedSongs
            .filter { it.artist.isNotBlank() }
            .groupBy { it.artist }
            .entries
            .sortedByDescending { it.value.size }
            .map { (name, list) ->
                ArtistGroup(
                    name = name,
                    songs = list,
                    artworkUri = SaavnArtworkUtils.findFeaturedArtistPortrait(name)
                        ?: list.firstNotNullOfOrNull { it.artworkUri }
                )
            }

        val albums = combinedSongs
            .filter { it.album.isNotBlank() }
            .groupBy { it.album }
            .entries
            .sortedByDescending { it.value.size }
            .map { (title, list) ->
                AlbumGroup(
                    title = title,
                    artist = list.firstOrNull()?.artist ?: "Various Artists",
                    year = list.maxOfOrNull { it.year } ?: 0,
                    songs = list,
                    artworkUri = list.firstNotNullOfOrNull { it.artworkUri }
                )
            }

        ExploreUiState(
            selectedTab = tab,
            isRefreshing = refreshing || discovery.isLoading,
            refreshGeneration = gen,
            trendingTracks = rotatedTrending,
            newReleases = newReleases,
            artists = artists,
            albums = albums,
            playlists = playlists,
            likedIds = likedSet,
            totalTracks = combinedSongs.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ExploreUiState()
    )

    fun selectTab(tab: ExploreTab) {
        selectedTab.value = tab
    }

    fun refreshCollection() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            musicRepository.refreshOnlineDiscovery(forceRefresh = true)
            refreshGeneration.value += 1
            isRefreshing.value = false
        }
    }

    fun playSong(song: Song, queue: List<Song>) {
        if (playbackState.value.currentSong?.id == song.id) {
            playerController.togglePlayPause()
        } else {
            playerController.playSong(song, queue)
        }
    }

    fun playGroup(songs: List<Song>) {
        val first = songs.firstOrNull() ?: return
        playerController.playSong(first, songs)
    }

    fun toggleLike(song: Song) {
        viewModelScope.launch { libraryRepository.toggleLike(song) }
    }

    fun addToQueue(song: Song) = playerController.addToQueue(song)

    fun playNext(song: Song) = playerController.playNext(song)
}

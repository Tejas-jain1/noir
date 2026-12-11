package com.tejasjain.noir.ui.playlist

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.domain.model.Playlist
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.LibraryRepository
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

data class ListeningInsights(
    val totalPlays: Int = 0,
    val totalListeningMs: Long = 0L,
    val topArtist: String = "—",
    val uniqueTracks: Int = 0
)

data class PlaylistUiState(
    val title: String = "Playlist",
    val subtitle: String = "",
    val coverUri: String? = null,
    val songs: List<Song> = emptyList(),
    val filteredSongs: List<Song> = emptyList(),
    val filterQuery: String = "",
    val totalDurationMs: Long = 0L,
    val likedIds: Set<String> = emptySet(),
    val isEditable: Boolean = false,
    val isSystemCollection: Boolean = false,
    val playlist: Playlist? = null,
    val listeningInsights: ListeningInsights? = null
)

@HiltViewModel
class PlaylistViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val libraryRepository: LibraryRepository,
    private val playerController: PlayerController
) : ViewModel() {

    val playlistId: String = savedStateHandle.get<String>("playlistId") ?: SPECIAL_LIKED
    val playbackState: StateFlow<PlaybackState> = playerController.playbackState
    private val filterQuery = MutableStateFlow("")

    val uiState: StateFlow<PlaylistUiState> = when (playlistId) {
        SPECIAL_LIKED -> {
            combine(
                libraryRepository.observeLikedSongs(),
                filterQuery
            ) { songs, query ->
                val trimmed = query.trim().lowercase()
                val filtered = if (trimmed.isEmpty()) {
                    songs
                } else {
                    songs.filter {
                        it.title.lowercase().contains(trimmed) ||
                            it.artist.lowercase().contains(trimmed) ||
                            it.album.lowercase().contains(trimmed)
                    }
                }
                PlaylistUiState(
                    title = "Liked Songs",
                    subtitle = "${songs.size} ${if (songs.size == 1) "song" else "songs"}",
                    coverUri = songs.firstOrNull()?.artworkUri,
                    songs = songs,
                    filteredSongs = filtered,
                    filterQuery = query,
                    totalDurationMs = songs.sumOf { it.durationMs.coerceAtLeast(0L) },
                    likedIds = songs.map { it.id }.toSet(),
                    isEditable = false,
                    isSystemCollection = true
                )
            }
        }
        SPECIAL_RECENT -> {
            combine(
                libraryRepository.observeListeningHistory(limit = 100),
                libraryRepository.observeLikedSongs(),
                filterQuery
            ) { history, liked, query ->
                val songs = history.map { it.song }.distinctBy { it.id }
                val trimmed = query.trim().lowercase()
                val filtered = if (trimmed.isEmpty()) {
                    songs
                } else {
                    songs.filter {
                        it.title.lowercase().contains(trimmed) ||
                            it.artist.lowercase().contains(trimmed)
                    }
                }
                val topArtist = history
                    .groupingBy { it.song.artist.ifBlank { "Unknown Artist" } }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key ?: "—"
                val totalListeningMs = history.sumOf { item ->
                    if (item.progressMs > 0L) item.progressMs else item.song.durationMs.coerceAtLeast(0L)
                }

                PlaylistUiState(
                    title = "Recently Played",
                    subtitle = "${songs.size} ${if (songs.size == 1) "track" else "tracks"} in recent rotation",
                    coverUri = songs.firstOrNull()?.artworkUri,
                    songs = songs,
                    filteredSongs = filtered,
                    filterQuery = query,
                    totalDurationMs = songs.sumOf { it.durationMs.coerceAtLeast(0L) },
                    likedIds = liked.map { it.id }.toSet(),
                    isEditable = false,
                    isSystemCollection = true,
                    listeningInsights = if (history.isNotEmpty()) {
                        ListeningInsights(
                            totalPlays = history.size,
                            totalListeningMs = totalListeningMs,
                            topArtist = topArtist,
                            uniqueTracks = songs.size
                        )
                    } else null
                )
            }
        }
        else -> {
            combine(
                libraryRepository.observePlaylistWithSongs(playlistId),
                libraryRepository.observeLikedSongs(),
                filterQuery
            ) { data, liked, query ->
                val songs = data?.songs.orEmpty()
                val trimmed = query.trim().lowercase()
                val filtered = if (trimmed.isEmpty()) {
                    songs
                } else {
                    songs.filter {
                        it.title.lowercase().contains(trimmed) ||
                            it.artist.lowercase().contains(trimmed)
                    }
                }
                PlaylistUiState(
                    title = data?.playlist?.name ?: "Playlist",
                    subtitle = data?.playlist?.description?.ifBlank {
                        "${songs.size} ${if (songs.size == 1) "track" else "tracks"}"
                    } ?: "${songs.size} tracks",
                    coverUri = data?.playlist?.coverUri ?: songs.firstOrNull()?.artworkUri,
                    songs = songs,
                    filteredSongs = filtered,
                    filterQuery = query,
                    totalDurationMs = songs.sumOf { it.durationMs.coerceAtLeast(0L) },
                    likedIds = liked.map { it.id }.toSet(),
                    isEditable = data != null,
                    isSystemCollection = false,
                    playlist = data?.playlist
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PlaylistUiState()
    )

    fun updateFilterQuery(value: String) {
        filterQuery.value = value
    }

    fun playAll(shuffle: Boolean = false) {
        val songs = uiState.value.songs
        if (songs.isEmpty()) return
        val targetList = if (shuffle) songs.shuffled() else songs
        playerController.playSong(targetList.first(), targetList)
    }

    fun playSong(song: Song) {
        val songs = uiState.value.filteredSongs.ifEmpty { uiState.value.songs }
        playerController.playSong(song, songs)
    }

    fun toggleLike(song: Song) {
        viewModelScope.launch { libraryRepository.toggleLike(song) }
    }

    fun removeTrack(songId: String) {
        if (uiState.value.isSystemCollection) return
        viewModelScope.launch { libraryRepository.removeSongFromPlaylist(playlistId, songId) }
    }

    fun renamePlaylist(name: String, description: String) {
        if (uiState.value.isSystemCollection) return
        viewModelScope.launch { libraryRepository.renamePlaylist(playlistId, name, description) }
    }

    fun deletePlaylist(onDeleted: () -> Unit) {
        if (uiState.value.isSystemCollection) return
        viewModelScope.launch {
            libraryRepository.deletePlaylist(playlistId)
            onDeleted()
        }
    }

    fun clearHistory() {
        if (playlistId != SPECIAL_RECENT) return
        viewModelScope.launch { libraryRepository.clearHistory() }
    }

    fun addToQueue(song: Song) = playerController.addToQueue(song)

    fun playNext(song: Song) = playerController.playNext(song)

    companion object {
        const val SPECIAL_LIKED = "liked"
        const val SPECIAL_RECENT = "recent"
    }
}

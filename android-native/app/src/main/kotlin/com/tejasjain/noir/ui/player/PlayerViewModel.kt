package com.tejasjain.noir.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.domain.model.Playlist
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.LibraryRepository
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.playback.PlaybackState
import com.tejasjain.noir.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playerController: PlayerController,
    private val libraryRepository: LibraryRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState

    val playlists: StateFlow<List<Playlist>> = libraryRepository.observePlaylists()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val likedCount: StateFlow<Int> = libraryRepository.observeLikedSongs()
        .map { it.size }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = 0
        )

    val autoplayEnabled: StateFlow<Boolean> = preferencesRepository.preferences
        .map { it.autoplayEnabled }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = true
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val isCurrentSongLiked: StateFlow<Boolean> = playbackState
        .map { it.currentSong?.id }
        .flatMapLatest { id ->
            if (id == null) flowOf(false) else libraryRepository.observeIsLiked(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = false
        )

    fun togglePlayPause() = playerController.togglePlayPause()

    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)

    fun skipToNext() = playerController.skipToNext()

    fun skipToPrevious() = playerController.skipToPrevious()

    fun toggleShuffle() = playerController.toggleShuffle()

    fun cycleRepeatMode() = playerController.cycleRepeatMode()

    fun toggleAutoplay() {
        val next = !autoplayEnabled.value
        viewModelScope.launch { preferencesRepository.setAutoplayEnabled(next) }
    }

    fun setPlaybackSpeed(speed: Float) {
        playerController.setPlaybackSpeed(speed)
        viewModelScope.launch { preferencesRepository.setPlaybackSpeed(speed) }
    }

    fun playSong(song: Song, queue: List<Song> = listOf(song)) =
        playerController.playSong(song, queue)

    fun playAtQueueIndex(index: Int) = playerController.playAtQueueIndex(index)

    fun removeFromQueue(index: Int) = playerController.removeFromQueue(index)

    fun moveQueueItem(fromIndex: Int, toIndex: Int) = playerController.moveQueueItem(fromIndex, toIndex)

    fun clearQueue() = playerController.clearQueue()

    fun clearError() = playerController.clearError()

    fun toggleLikeCurrent() {
        val song = playbackState.value.currentSong ?: return
        viewModelScope.launch { libraryRepository.toggleLike(song) }
    }

    fun addToQueue(song: Song) = playerController.addToQueue(song)

    fun addSongToPlaylist(playlistId: String, song: Song) {
        viewModelScope.launch { libraryRepository.addSongToPlaylist(playlistId, song) }
    }

    fun saveQueueAsPlaylist(name: String) {
        val queue = playbackState.value.queue
        if (queue.isEmpty()) return
        viewModelScope.launch {
            val created = libraryRepository.createPlaylist(
                name = name.trim().ifBlank { "Queue Mix" },
                description = "Saved from Play Queue (${queue.size} tracks)"
            )
            queue.forEach { song ->
                libraryRepository.addSongToPlaylist(created.id, song)
            }
        }
    }
}

package com.tejasjain.noir.ui.player

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.core.util.RingtoneHelper
import com.tejasjain.noir.data.download.OfflineDownloadManager
import com.tejasjain.noir.data.stats.ListeningStatsRepository
import com.tejasjain.noir.domain.model.Playlist
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.model.UserPreferences
import com.tejasjain.noir.domain.repository.LibraryRepository
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.network.odesli.OdesliShareService
import com.tejasjain.noir.playback.AudioPipelineInfo
import com.tejasjain.noir.playback.AudioPipelineTelemetry
import com.tejasjain.noir.playback.BeatAnalyzerEngine
import com.tejasjain.noir.playback.BeatSnapshot
import com.tejasjain.noir.playback.PlaybackState
import com.tejasjain.noir.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playerController: PlayerController,
    private val libraryRepository: LibraryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val downloadManager: OfflineDownloadManager,
    private val statsRepository: ListeningStatsRepository,
    private val odesliShareService: OdesliShareService,
    beatAnalyzerEngine: BeatAnalyzerEngine,
    telemetry: AudioPipelineTelemetry
) : ViewModel() {

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState
    val beatSnapshot: StateFlow<BeatSnapshot> = beatAnalyzerEngine.snapshot
    val pipelineInfo: StateFlow<AudioPipelineInfo> = telemetry.info

    val userPreferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UserPreferences()
        )

    val downloadedIds: StateFlow<Set<String>> = downloadManager.downloadedIds
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptySet()
        )

    val downloadProgress: StateFlow<Map<String, Float>> = downloadManager.progressMap

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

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

    fun setPlaybackPitch(pitch: Float) {
        playerController.setPlaybackPitch(pitch)
        viewModelScope.launch { preferencesRepository.setPlaybackPitch(pitch) }
    }

    fun startSleepTimer(minutes: Int) {
        playerController.startSleepTimer(minutes)
        _actionMessage.value = "Sleep timer set for $minutes min."
    }

    fun startSleepTimerEndOfTrack() {
        playerController.startSleepTimerEndOfTrack()
        _actionMessage.value = "Playback will pause after this track."
    }

    fun cancelSleepTimer() {
        playerController.cancelSleepTimer()
        _actionMessage.value = "Sleep timer cleared."
    }

    fun downloadSong(song: Song) {
        viewModelScope.launch {
            if (song.id in downloadedIds.value) {
                downloadManager.deleteDownload(song.id)
                _actionMessage.value = "Removed offline download for ${song.title}."
            } else {
                _actionMessage.value = "Downloading ${song.title}..."
                downloadManager.downloadSong(song)
                    .onSuccess { _actionMessage.value = "Saved offline: ${song.title}" }
                    .onFailure { _actionMessage.value = it.localizedMessage ?: "Download failed." }
            }
        }
    }

    fun excludeFromRecommendations(song: Song) {
        viewModelScope.launch {
            statsRepository.excludeSongFromRecommendations(song)
            _actionMessage.value = "Excluded \"${song.title}\" from mixes."
            skipToNext()
        }
    }

    fun resolveAndShareOdesli(context: Context, song: Song) {
        viewModelScope.launch {
            _actionMessage.value = "Resolving universal song.link..."
            val links = odesliShareService.resolveShareLinks(song)
            odesliShareService.launchShareSheet(context, song, links)
            _actionMessage.value = null
        }
    }

    fun saveAsRingtone(context: Context, song: Song) {
        viewModelScope.launch {
            _actionMessage.value = "Creating 30s ringtone clip..."
            RingtoneHelper.saveTrackAsRingtone(
                context = context,
                song = song,
                startMs = playbackState.value.positionMs.coerceAtLeast(0L),
                endMs = (playbackState.value.positionMs.coerceAtLeast(0L) + 30_000L)
            ).onSuccess { uri ->
                _actionMessage.value = "Ringtone saved! Opening picker..."
                RingtoneHelper.openRingtonePicker(context, uri)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Unable to create ringtone."
            }
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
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

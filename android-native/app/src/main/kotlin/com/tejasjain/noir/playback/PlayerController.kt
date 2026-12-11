package com.tejasjain.noir.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.LibraryRepository
import com.tejasjain.noir.domain.repository.PreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Singleton
class PlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val libraryRepository: LibraryRepository,
    private val preferencesRepository: PreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var positionTickerJob: Job? = null

    private var queueSongs: MutableList<Song> = mutableListOf()
    private var currentQueueIndex: Int = -1
    private var pendingStartIndex: Int? = null
    private var lastRecordedSongId: String? = null

    private var autoplayEnabled: Boolean = true
    private var preferredPlaybackSpeed: Float = 1.0f

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncStateFromMedia3()
            if (isPlaying) startPositionTicker() else stopPositionTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncStateFromMedia3()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            currentQueueIndex = controller?.currentMediaItemIndex ?: currentQueueIndex
            if (!autoplayEnabled && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                controller?.pause()
            }
            syncStateFromMedia3()
            recordCurrentTrackIfNeeded()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _playbackState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _playbackState.update { it.copy(repeatMode = mapMedia3Repeat(repeatMode)) }
        }

        override fun onPlayerError(error: PlaybackException) {
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = error.localizedMessage ?: "Unable to play selected track."
                )
            }
        }
    }

    private val controllerListener = object : MediaController.Listener {
        override fun onDisconnected(controller: MediaController) {
            if (this@PlayerController.controller === controller) {
                this@PlayerController.controller = null
                stopPositionTicker()
                _playbackState.update { it.copy(isPlaying = false, isBuffering = false) }
            }
        }
    }

    init {
        observePreferences()
        connectController()
    }

    private fun connectedController(): MediaController? = controller?.takeIf { it.isConnected }

    private fun observePreferences() {
        scope.launch {
            preferencesRepository.preferences.collect { prefs ->
                autoplayEnabled = prefs.autoplayEnabled
                preferredPlaybackSpeed = prefs.playbackSpeed
                if (abs(_playbackState.value.playbackSpeed - prefs.playbackSpeed) > 0.01f) {
                    _playbackState.update { it.copy(playbackSpeed = prefs.playbackSpeed) }
                }
                connectedController()?.let { active ->
                    if (abs(active.playbackParameters.speed - prefs.playbackSpeed) > 0.01f) {
                        active.setPlaybackSpeed(prefs.playbackSpeed)
                    }
                }
            }
        }
    }

    private fun connectController() {
        val sessionToken = SessionToken(context, ComponentName(context, NoirPlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken)
            .setListener(controllerListener)
            .buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mediaController ->
                    if (!mediaController.isConnected) return@onSuccess
                    controller = mediaController
                    mediaController.addListener(playerListener)
                    mediaController.setPlaybackSpeed(preferredPlaybackSpeed)
                    val pendingIdx = pendingStartIndex
                    pendingStartIndex = null
                    if (pendingIdx != null && pendingIdx in queueSongs.indices) {
                        startMedia3Queue(mediaController, pendingIdx)
                    } else {
                        syncStateFromMedia3()
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun playSong(song: Song, queue: List<Song> = listOf(song)) {
        val playableQueue = queue.filter { it.isPlayable }.ifEmpty {
            if (song.isPlayable) listOf(song) else emptyList()
        }
        if (playableQueue.isEmpty() || !song.isPlayable) {
            _playbackState.update { it.copy(errorMessage = "Selected track has no playable audio stream.") }
            return
        }
        queueSongs = playableQueue.toMutableList()
        val targetIndex = queueSongs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        currentQueueIndex = targetIndex
        lastRecordedSongId = null

        val activeController = connectedController()
        if (activeController == null) {
            pendingStartIndex = targetIndex
            connectController()
            _playbackState.update {
                it.copy(
                    currentSong = song,
                    queue = queueSongs.toList(),
                    currentIndex = targetIndex,
                    isBuffering = true,
                    errorMessage = null
                )
            }
            return
        }
        startMedia3Queue(activeController, targetIndex)
    }

    private fun startMedia3Queue(activeController: MediaController, index: Int) {
        if (index !in queueSongs.indices) return
        currentQueueIndex = index
        val mediaItems = queueSongs.map(MediaItemMapper::toMediaItem)
        activeController.setMediaItems(mediaItems, index, 0L)
        activeController.shuffleModeEnabled = _playbackState.value.shuffleEnabled
        activeController.repeatMode = toMedia3Repeat(_playbackState.value.repeatMode)
        activeController.setPlaybackSpeed(preferredPlaybackSpeed)
        activeController.prepare()
        activeController.play()
        _playbackState.update { it.copy(errorMessage = null) }
        syncStateFromMedia3()
        recordCurrentTrackIfNeeded()
    }

    fun togglePlayPause() {
        val activeController = connectedController()
        if (activeController == null) {
            if (queueSongs.isNotEmpty()) {
                pendingStartIndex = currentQueueIndex.coerceIn(0, queueSongs.lastIndex)
                connectController()
                _playbackState.update { it.copy(isBuffering = true, errorMessage = null) }
            }
            return
        }
        if (activeController.isPlaying) {
            activeController.pause()
        } else {
            if (activeController.playbackState == Player.STATE_IDLE && queueSongs.isNotEmpty()) {
                activeController.prepare()
            }
            activeController.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val activeController = connectedController() ?: return
        val duration = activeController.duration.takeIf { it > 0L }
            ?: _playbackState.value.durationMs.coerceAtLeast(0L)
        val clamped = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        activeController.seekTo(clamped)
        _playbackState.update { it.copy(positionMs = clamped) }
    }

    fun skipToNext() {
        val activeController = connectedController() ?: return
        if (activeController.hasNextMediaItem()) {
            activeController.seekToNextMediaItem()
        } else if (queueSongs.isNotEmpty()) {
            activeController.seekToDefaultPosition(0)
            activeController.play()
        }
    }

    fun skipToPrevious() {
        val activeController = connectedController() ?: return
        if (_playbackState.value.positionMs > 3_000L) {
            seekTo(0L)
            return
        }
        if (activeController.hasPreviousMediaItem()) {
            activeController.seekToPreviousMediaItem()
        } else if (queueSongs.isNotEmpty()) {
            activeController.seekToDefaultPosition(queueSongs.lastIndex)
            activeController.play()
        }
    }

    fun playAtQueueIndex(index: Int) {
        if (index !in queueSongs.indices) return
        val activeController = connectedController() ?: return
        activeController.seekToDefaultPosition(index)
        activeController.play()
    }

    fun addToQueue(song: Song) {
        if (!song.isPlayable) return
        if (queueSongs.isEmpty()) {
            playSong(song)
            return
        }
        queueSongs.add(song)
        controller?.addMediaItem(MediaItemMapper.toMediaItem(song))
        _playbackState.update { it.copy(queue = queueSongs.toList()) }
    }

    fun playNext(song: Song) {
        if (!song.isPlayable) return
        if (queueSongs.isEmpty()) {
            playSong(song)
            return
        }
        val insertIndex = (currentQueueIndex + 1).coerceIn(0, queueSongs.size)
        queueSongs.add(insertIndex, song)
        controller?.addMediaItem(insertIndex, MediaItemMapper.toMediaItem(song))
        _playbackState.update { it.copy(queue = queueSongs.toList()) }
    }

    fun removeFromQueue(index: Int) {
        if (index !in queueSongs.indices) return
        val removingCurrent = index == currentQueueIndex
        queueSongs.removeAt(index)
        controller?.removeMediaItem(index)
        if (queueSongs.isEmpty()) {
            controller?.clearMediaItems()
            currentQueueIndex = -1
            _playbackState.update { PlaybackState(playbackSpeed = preferredPlaybackSpeed) }
            return
        }
        if (index < currentQueueIndex) {
            currentQueueIndex -= 1
        } else if (removingCurrent) {
            currentQueueIndex = currentQueueIndex.coerceIn(0, queueSongs.lastIndex)
        }
        _playbackState.update {
            it.copy(
                queue = queueSongs.toList(),
                currentIndex = currentQueueIndex,
                currentSong = queueSongs.getOrNull(currentQueueIndex)
            )
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in queueSongs.indices || toIndex !in queueSongs.indices || fromIndex == toIndex) return
        val item = queueSongs.removeAt(fromIndex)
        queueSongs.add(toIndex, item)
        currentQueueIndex = when (currentQueueIndex) {
            fromIndex -> toIndex
            in (fromIndex + 1)..toIndex -> currentQueueIndex - 1
            in toIndex until fromIndex -> currentQueueIndex + 1
            else -> currentQueueIndex
        }
        controller?.moveMediaItem(fromIndex, toIndex)
        _playbackState.update {
            it.copy(
                queue = queueSongs.toList(),
                currentIndex = currentQueueIndex
            )
        }
    }

    fun clearQueue() {
        val current = queueSongs.getOrNull(currentQueueIndex)
        if (current != null) {
            val prevIdx = currentQueueIndex
            queueSongs = mutableListOf(current)
            currentQueueIndex = 0
            controller?.let { active ->
                if (prevIdx > 0) active.removeMediaItems(0, prevIdx)
                val totalAfter = active.mediaItemCount
                if (totalAfter > 1) active.removeMediaItems(1, totalAfter)
            }
        } else {
            queueSongs.clear()
            currentQueueIndex = -1
            controller?.clearMediaItems()
        }
        _playbackState.update {
            it.copy(
                queue = queueSongs.toList(),
                currentIndex = currentQueueIndex,
                currentSong = current
            )
        }
    }

    fun toggleShuffle() {
        val next = !_playbackState.value.shuffleEnabled
        _playbackState.update { it.copy(shuffleEnabled = next) }
        controller?.shuffleModeEnabled = next
    }

    fun cycleRepeatMode() {
        val next = when (_playbackState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _playbackState.update { it.copy(repeatMode = next) }
        controller?.repeatMode = toMedia3Repeat(next)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        preferredPlaybackSpeed = clamped
        controller?.setPlaybackSpeed(clamped)
        _playbackState.update { it.copy(playbackSpeed = clamped) }
    }

    fun clearError() {
        _playbackState.update { it.copy(errorMessage = null) }
    }

    private fun syncStateFromMedia3() {
        val activeController = connectedController() ?: return
        val index = activeController.currentMediaItemIndex
        currentQueueIndex = index
        val activeSong = queueSongs.getOrNull(index)
        val duration = activeController.duration.takeIf { it > 0L }
            ?: activeSong?.durationMs
            ?: 0L

        _playbackState.update { prev ->
            prev.copy(
                currentSong = activeSong,
                queue = queueSongs.toList(),
                currentIndex = index,
                isPlaying = activeController.isPlaying,
                isBuffering = activeController.playbackState == Player.STATE_BUFFERING,
                positionMs = activeController.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffleEnabled = activeController.shuffleModeEnabled,
                repeatMode = mapMedia3Repeat(activeController.repeatMode),
                playbackSpeed = activeController.playbackParameters.speed
            )
        }
    }

    private fun mapMedia3Repeat(mode: Int): RepeatMode = when (mode) {
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        else -> RepeatMode.OFF
    }

    private fun toMedia3Repeat(mode: RepeatMode): Int = when (mode) {
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = scope.launch {
            while (isActive) {
                val activeController = controller
                if (activeController != null && activeController.isPlaying) {
                    val pos = activeController.currentPosition.coerceAtLeast(0L)
                    val dur = activeController.duration.takeIf { it > 0L }
                        ?: _playbackState.value.durationMs
                    _playbackState.update { it.copy(positionMs = pos, durationMs = dur) }
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun recordCurrentTrackIfNeeded() {
        val song = _playbackState.value.currentSong ?: return
        if (song.id == lastRecordedSongId) return
        lastRecordedSongId = song.id
        scope.launch(Dispatchers.IO) {
            runCatching { libraryRepository.recordPlayback(song, 0L) }
        }
    }
}

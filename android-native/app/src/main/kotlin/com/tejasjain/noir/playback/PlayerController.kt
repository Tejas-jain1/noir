package com.tejasjain.noir.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.tejasjain.noir.database.dao.DownloadedSongDao
import com.tejasjain.noir.database.dao.RecommendationExclusionDao
import com.tejasjain.noir.database.dao.SongPlayStatsDao
import com.tejasjain.noir.database.entity.SongPlayStatsEntity
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.model.UserPreferences
import com.tejasjain.noir.domain.repository.LibraryRepository
import com.tejasjain.noir.domain.repository.MusicRepository
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.network.extension.ExtensionAudioClient
import com.tejasjain.noir.playback.dsp.AudioDspController
import com.tejasjain.noir.playback.dsp.EqualPowerCurve
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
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
    private val musicRepository: MusicRepository,
    private val preferencesRepository: PreferencesRepository,
    private val downloadedSongDao: DownloadedSongDao,
    private val songPlayStatsDao: SongPlayStatsDao,
    private val exclusionDao: RecommendationExclusionDao,
    private val extensionAudioClient: ExtensionAudioClient,
    private val audioDspController: AudioDspController,
    private val beatAnalyzerEngine: BeatAnalyzerEngine,
    private val audioPipelineTelemetry: AudioPipelineTelemetry,
    private val sleepTimer: SleepTimer
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var positionTickerJob: Job? = null
    private var crossfadeInJob: Job? = null

    private var queueSongs: MutableList<Song> = mutableListOf()
    private var localPathsCache: Map<String, String> = emptyMap()
    private var currentQueueIndex: Int = -1
    private var pendingStartIndex: Int? = null
    private var lastRecordedSongId: String? = null

    private var activeListenSong: Song? = null
    private var accumulatedListenMs: Long = 0L
    private var lastTickAtMs: Long = 0L
    private var echoBrainFetching = false

    private var latestPrefs: UserPreferences = UserPreferences()
    private var preferredPlaybackSpeed: Float = 1.0f
    private var preferredPlaybackPitch: Float = 1.0f

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            beatAnalyzerEngine.setPlaying(isPlaying)
            syncStateFromMedia3()
            if (isPlaying) {
                lastTickAtMs = System.currentTimeMillis()
                startPositionTicker()
            } else {
                flushAccumulatedListen(skippedEarly = false)
                stopPositionTicker()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                sleepTimer.onTrackEndedOrTransitioned()
            }
            syncStateFromMedia3()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val previousSong = activeListenSong
            val skippedEarly = reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK &&
                previousSong != null &&
                accumulatedListenMs in 1_000L..25_000L
            flushAccumulatedListen(skippedEarly = skippedEarly)

            currentQueueIndex = controller?.currentMediaItemIndex ?: currentQueueIndex
            if (!latestPrefs.autoplayEnabled && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                controller?.pause()
            }
            sleepTimer.onTrackEndedOrTransitioned()
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && latestPrefs.crossfadeSeconds > 0) {
                runCrossfadeIn()
            } else {
                controller?.volume = 1f
            }

            syncStateFromMedia3()
            recordCurrentTrackIfNeeded()
            maybeExtendQueueWithEchoBrain()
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
        observeDownloads()
        observeSleepTimer()
        setupDspSilenceListener()
        connectController()
    }

    private fun connectedController(): MediaController? = controller?.takeIf { it.isConnected }

    private fun observePreferences() {
        scope.launch {
            preferencesRepository.preferences.collect { prefs ->
                latestPrefs = prefs
                preferredPlaybackSpeed = prefs.playbackSpeed
                preferredPlaybackPitch = prefs.playbackPitch
                if (abs(_playbackState.value.playbackSpeed - prefs.playbackSpeed) > 0.01f ||
                    abs(_playbackState.value.playbackPitch - prefs.playbackPitch) > 0.01f
                ) {
                    _playbackState.update {
                        it.copy(playbackSpeed = prefs.playbackSpeed, playbackPitch = prefs.playbackPitch)
                    }
                }
                connectedController()?.let { active ->
                    val params = active.playbackParameters
                    if (abs(params.speed - prefs.playbackSpeed) > 0.01f ||
                        abs(params.pitch - prefs.playbackPitch) > 0.01f
                    ) {
                        active.playbackParameters = PlaybackParameters(prefs.playbackSpeed, prefs.playbackPitch)
                    }
                }
                _playbackState.value.currentSong?.let { updateTelemetryForSong(it) }
            }
        }
    }

    private fun observeDownloads() {
        scope.launch(Dispatchers.IO) {
            downloadedSongDao.observeAll().collect { entries ->
                localPathsCache = entries.associate { it.songId to it.localFilePath }
            }
        }
    }

    private fun observeSleepTimer() {
        sleepTimer.setFadePauseHandler {
            val active = connectedController() ?: return@setFadePauseHandler
            val initialVol = active.volume.coerceIn(0.05f, 1f)
            val steps = 25
            for (i in steps downTo 1) {
                active.volume = initialVol * (i.toFloat() / steps)
                delay(110L)
            }
            active.pause()
            active.volume = initialVol
        }
        scope.launch {
            sleepTimer.state.collect { st ->
                _playbackState.update { it.copy(sleepTimer = st) }
            }
        }
    }

    private fun setupDspSilenceListener() {
        audioDspController.setOnLongSilenceListener {
            scope.launch {
                val active = connectedController() ?: return@launch
                if (!active.isPlaying) return@launch
                val pos = active.currentPosition
                val dur = active.duration
                if (dur > 0L && dur - pos < 4_000L && active.hasNextMediaItem()) {
                    active.seekToNextMediaItem()
                } else if (dur <= 0L || pos + 1_500L < dur) {
                    active.seekTo(pos + 1_200L)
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
                    mediaController.playbackParameters = PlaybackParameters(preferredPlaybackSpeed, preferredPlaybackPitch)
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
        val playableQueue = queue.filter { it.isPlayable || hasOfflineFile(it.id) }.ifEmpty {
            if (song.isPlayable || hasOfflineFile(song.id)) listOf(song) else emptyList()
        }
        if (playableQueue.isEmpty() || (!song.isPlayable && !hasOfflineFile(song.id))) {
            _playbackState.update { it.copy(errorMessage = "Selected track has no playable audio stream.") }
            return
        }
        flushAccumulatedListen(skippedEarly = false)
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

    private fun hasOfflineFile(songId: String): Boolean {
        val path = localPathsCache[songId] ?: return false
        return File(path).exists()
    }

    private fun toMediaItemWithQuality(song: Song): MediaItem {
        val bitrate = if (latestPrefs.dataSaverMode) 96 else latestPrefs.audioQuality.bitrateKbps
        return MediaItemMapper.toMediaItem(
            song = song,
            localFilePath = localPathsCache[song.id],
            preferredBitrateKbps = bitrate
        )
    }

    private fun startMedia3Queue(activeController: MediaController, index: Int) {
        if (index !in queueSongs.indices) return
        currentQueueIndex = index
        val mediaItems = queueSongs.map(::toMediaItemWithQuality)
        activeController.volume = 1f
        activeController.setMediaItems(mediaItems, index, 0L)
        activeController.shuffleModeEnabled = _playbackState.value.shuffleEnabled
        activeController.repeatMode = toMedia3Repeat(_playbackState.value.repeatMode)
        activeController.playbackParameters = PlaybackParameters(preferredPlaybackSpeed, preferredPlaybackPitch)
        activeController.prepare()
        activeController.play()
        _playbackState.update { it.copy(errorMessage = null, isCrossfading = false) }
        syncStateFromMedia3()
        recordCurrentTrackIfNeeded()
        maybeExtendQueueWithEchoBrain()
        maybeUpgradeCurrentTrackFromExtension(index)
    }

    private fun maybeUpgradeCurrentTrackFromExtension(index: Int) {
        val song = queueSongs.getOrNull(index) ?: return
        val extUrl = latestPrefs.customExtensionUrl.trim()
        if (!latestPrefs.preferExtensionAudio || extUrl.isBlank() || !song.isStreaming || hasOfflineFile(song.id)) {
            return
        }
        scope.launch(Dispatchers.IO) {
            val resolved = extensionAudioClient.findBestLosslessStream(
                rawUrl = extUrl,
                title = song.title,
                artist = song.artist,
                durationMs = song.durationMs.takeIf { it > 0L }
            ) ?: return@launch

            scope.launch(Dispatchers.Main.immediate) {
                val active = connectedController() ?: return@launch
                val current = queueSongs.getOrNull(index) ?: return@launch
                if (current.id != song.id) return@launch
                val upgraded = current.copy(
                    contentUri = resolved.url,
                    mimeType = resolved.mimeType ?: current.mimeType
                )
                queueSongs[index] = upgraded
                if (active.currentMediaItemIndex == index) {
                    val pos = active.currentPosition.coerceAtLeast(0L)
                    val wasPlaying = active.isPlaying
                    active.replaceMediaItem(index, toMediaItemWithQuality(upgraded))
                    if (pos > 0L) active.seekTo(pos)
                    if (wasPlaying) active.play()
                    syncStateFromMedia3()
                } else {
                    active.replaceMediaItem(index, toMediaItemWithQuality(upgraded))
                }
            }
        }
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
            activeController.volume = 1f
            if (activeController.playbackState == Player.STATE_IDLE && queueSongs.isNotEmpty()) {
                activeController.prepare()
            }
            activeController.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val activeController = connectedController() ?: return
        activeController.volume = 1f
        val duration = activeController.duration.takeIf { it > 0L }
            ?: _playbackState.value.durationMs.coerceAtLeast(0L)
        val clamped = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        activeController.seekTo(clamped)
        _playbackState.update { it.copy(positionMs = clamped, isCrossfading = false) }
    }

    fun skipToNext() {
        val activeController = connectedController() ?: return
        activeController.volume = 1f
        if (activeController.hasNextMediaItem()) {
            activeController.seekToNextMediaItem()
        } else if (queueSongs.isNotEmpty()) {
            activeController.seekToDefaultPosition(0)
            activeController.play()
        }
    }

    fun skipToPrevious() {
        val activeController = connectedController() ?: return
        activeController.volume = 1f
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
        activeController.volume = 1f
        activeController.seekToDefaultPosition(index)
        activeController.play()
    }

    fun addToQueue(song: Song) {
        if (!song.isPlayable && !hasOfflineFile(song.id)) return
        if (queueSongs.isEmpty()) {
            playSong(song)
            return
        }
        queueSongs.add(song)
        controller?.addMediaItem(toMediaItemWithQuality(song))
        _playbackState.update { it.copy(queue = queueSongs.toList()) }
    }

    fun playNext(song: Song) {
        if (!song.isPlayable && !hasOfflineFile(song.id)) return
        if (queueSongs.isEmpty()) {
            playSong(song)
            return
        }
        val insertIndex = (currentQueueIndex + 1).coerceIn(0, queueSongs.size)
        queueSongs.add(insertIndex, song)
        controller?.addMediaItem(insertIndex, toMediaItemWithQuality(song))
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
            _playbackState.update {
                PlaybackState(playbackSpeed = preferredPlaybackSpeed, playbackPitch = preferredPlaybackPitch)
            }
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
        controller?.playbackParameters = PlaybackParameters(clamped, preferredPlaybackPitch)
        _playbackState.update { it.copy(playbackSpeed = clamped) }
    }

    fun setPlaybackPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.5f, 1.5f)
        preferredPlaybackPitch = clamped
        controller?.playbackParameters = PlaybackParameters(preferredPlaybackSpeed, clamped)
        _playbackState.update { it.copy(playbackPitch = clamped) }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimer.startMinutes(minutes)
    }

    fun startSleepTimerEndOfTrack() {
        sleepTimer.startEndOfTrack()
    }

    fun cancelSleepTimer() {
        sleepTimer.clear()
        controller?.volume = 1f
    }

    fun clearError() {
        _playbackState.update { it.copy(errorMessage = null) }
    }

    private fun runCrossfadeIn() {
        crossfadeInJob?.cancel()
        val fadeMs = (latestPrefs.crossfadeSeconds.coerceIn(1, 10) * 600L).coerceAtMost(3500L)
        crossfadeInJob = scope.launch {
            val active = connectedController() ?: return@launch
            val steps = 16
            val stepMs = fadeMs / steps
            for (i in 1..steps) {
                val gains = EqualPowerCurve.calculateGains(i.toFloat() / steps)
                active.volume = gains.incomingGain.coerceIn(0.05f, 1f)
                delay(stepMs)
            }
            active.volume = 1f
            _playbackState.update { it.copy(isCrossfading = false) }
        }
    }

    private fun syncStateFromMedia3() {
        val activeController = connectedController() ?: return
        val index = activeController.currentMediaItemIndex
        currentQueueIndex = index
        val activeSong = queueSongs.getOrNull(index)
        val duration = activeController.duration.takeIf { it > 0L }
            ?: activeSong?.durationMs
            ?: 0L

        if (activeSong != null) {
            updateTelemetryForSong(activeSong)
        }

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
                playbackSpeed = activeController.playbackParameters.speed,
                playbackPitch = activeController.playbackParameters.pitch
            )
        }
    }

    private fun updateTelemetryForSong(song: Song) {
        val cur = audioPipelineTelemetry.info.value
        audioPipelineTelemetry.updateTrackFormat(
            song = song,
            sampleRateHz = cur.sampleRateHz,
            channelCount = cur.channelCount,
            codec = null,
            qualityTier = latestPrefs.audioQuality,
            isDspActive = audioDspController.isAnyDspActive()
        )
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
                    val now = System.currentTimeMillis()
                    if (lastTickAtMs > 0L) {
                        accumulatedListenMs += (now - lastTickAtMs).coerceIn(0L, 1000L)
                    }
                    lastTickAtMs = now
                    activeListenSong = _playbackState.value.currentSong

                    val pos = activeController.currentPosition.coerceAtLeast(0L)
                    val dur = activeController.duration.takeIf { it > 0L }
                        ?: _playbackState.value.durationMs

                    val crossfadeSec = latestPrefs.crossfadeSeconds
                    if (crossfadeSec > 0 &&
                        dur > (crossfadeSec * 1000L + 4_000L) &&
                        _playbackState.value.repeatMode != RepeatMode.ONE &&
                        activeController.hasNextMediaItem()
                    ) {
                        val remaining = dur - pos
                        val fadeWindowMs = crossfadeSec * 1000L
                        if (remaining in 1L..fadeWindowMs) {
                            val progress = 1f - (remaining.toFloat() / fadeWindowMs.toFloat())
                            val gains = EqualPowerCurve.calculateGains(progress)
                            activeController.volume = gains.outgoingGain.coerceIn(0.04f, 1f)
                            if (!_playbackState.value.isCrossfading) {
                                _playbackState.update { it.copy(isCrossfading = true) }
                            }
                            if (remaining <= 260L) {
                                activeController.seekToNextMediaItem()
                            }
                        } else if (_playbackState.value.isCrossfading) {
                            activeController.volume = 1f
                            _playbackState.update { it.copy(isCrossfading = false) }
                        }
                    }

                    _playbackState.update { it.copy(positionMs = pos, durationMs = dur) }
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
        lastTickAtMs = 0L
    }

    private fun recordCurrentTrackIfNeeded() {
        val song = _playbackState.value.currentSong ?: return
        if (song.id == lastRecordedSongId) return
        lastRecordedSongId = song.id
        activeListenSong = song
        accumulatedListenMs = 0L
        lastTickAtMs = System.currentTimeMillis()
        scope.launch(Dispatchers.IO) {
            runCatching { libraryRepository.recordPlayback(song, 0L) }
            runCatching { incrementPlayStats(song, listenMs = 0L, skipped = false, countNewPlay = true) }
        }
    }

    private fun flushAccumulatedListen(skippedEarly: Boolean) {
        val song = activeListenSong ?: return
        val delta = accumulatedListenMs
        accumulatedListenMs = 0L
        if (delta < 1_000L && !skippedEarly) return
        scope.launch(Dispatchers.IO) {
            runCatching { incrementPlayStats(song, listenMs = delta, skipped = skippedEarly, countNewPlay = false) }
        }
    }

    private suspend fun incrementPlayStats(
        song: Song,
        listenMs: Long,
        skipped: Boolean,
        countNewPlay: Boolean
    ) {
        val key = "${song.title.trim().lowercase()}|${song.artist.trim().lowercase()}"
        val existing = songPlayStatsDao.findByKey(key)
        val now = System.currentTimeMillis()
        val entity = if (existing != null) {
            existing.copy(
                songId = song.id,
                artworkUri = song.artworkUri ?: existing.artworkUri,
                playCount = existing.playCount + if (countNewPlay) 1 else 0,
                totalListenMs = existing.totalListenMs + listenMs,
                skipCount = existing.skipCount + if (skipped) 1 else 0,
                lastPlayedAtMs = now
            )
        } else {
            SongPlayStatsEntity(
                trackKey = key,
                songId = song.id,
                title = song.title,
                artist = song.artist,
                album = song.album,
                artworkUri = song.artworkUri,
                playCount = if (countNewPlay) 1 else 0,
                totalListenMs = listenMs,
                skipCount = if (skipped) 1 else 0,
                lastPlayedAtMs = now
            )
        }
        songPlayStatsDao.upsert(entity)
    }

    private fun maybeExtendQueueWithEchoBrain() {
        if (!latestPrefs.echoBrainEnabled || !latestPrefs.autoplayEnabled) return
        if (echoBrainFetching) return
        if (queueSongs.isEmpty() || currentQueueIndex < queueSongs.lastIndex) return
        val current = queueSongs.getOrNull(currentQueueIndex) ?: return

        echoBrainFetching = true
        scope.launch(Dispatchers.IO) {
            try {
                val excluded = exclusionDao.getAll().mapTo(mutableSetOf()) { it.trackKey }
                val existingIds = queueSongs.mapTo(mutableSetOf()) { it.id }
                val query = "${current.artist.substringBefore(',').trim()} similar hits".trim()
                val candidates = musicRepository.searchOnlineMusic(query, maxResults = 10)
                    .getOrDefault(emptyList())
                    .filter { candidate ->
                        val key = "${candidate.title.trim().lowercase()}|${candidate.artist.trim().lowercase()}"
                        candidate.isPlayable && candidate.id !in existingIds && key !in excluded
                    }
                    .take(3)
                if (candidates.isNotEmpty()) {
                    scope.launch(Dispatchers.Main.immediate) {
                        candidates.forEach { addToQueue(it) }
                    }
                }
            } finally {
                echoBrainFetching = false
            }
        }
    }
}

package com.tejasjain.noir.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.tejasjain.noir.MainActivity
import com.tejasjain.noir.R
import com.tejasjain.noir.domain.model.UserPreferences
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.playback.dsp.AudioDspController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@AndroidEntryPoint
class NoirPlaybackService : MediaSessionService() {

    @Inject lateinit var audioDspController: AudioDspController
    @Inject lateinit var beatAnalyzerEngine: BeatAnalyzerEngine
    @Inject lateinit var audioPipelineTelemetry: AudioPipelineTelemetry
    @Inject lateinit var preferencesRepository: PreferencesRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var latestPrefs: UserPreferences = UserPreferences()
    private var volumeReceiverRegistered = false

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "android.media.VOLUME_CHANGED_ACTION" && latestPrefs.pauseOnMute) {
                val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
                if (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
                    if (player?.isPlaying == true) {
                        player?.pause()
                    }
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        ensurePlaybackNotificationChannel()

        serviceScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                latestPrefs = prefs
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                val processors = audioDspController.createAudioProcessors().toTypedArray()
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(processors)
                    .build()
            }
        }

        val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                beatAnalyzerEngine.setPlaying(isPlaying)
                if (isPlaying) {
                    audioPipelineTelemetry.refreshOutputDevice()
                    runCatching { beatAnalyzerEngine.attachAudioSession(exoPlayer.audioSessionId) }
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                beatAnalyzerEngine.attachAudioSession(audioSessionId)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val format = exoPlayer.audioFormat
                    audioPipelineTelemetry.updateTrackFormat(
                        song = null,
                        sampleRateHz = format?.sampleRate ?: 44100,
                        channelCount = format?.channelCount ?: 2,
                        codec = format?.codecs ?: format?.sampleMimeType?.substringAfter('/'),
                        qualityTier = latestPrefs.audioQuality,
                        isDspActive = audioDspController.isAnyDspActive()
                    )
                }
            }
        })

        audioPipelineTelemetry.setBluetoothReconnectListener {
            if (latestPrefs.resumeOnBluetooth && exoPlayer.mediaItemCount > 0 && !exoPlayer.isPlaying) {
                exoPlayer.play()
            }
        }

        registerVolumeReceiver()

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val session = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelId(PLAYBACK_CHANNEL_ID)
                .setChannelName(R.string.playback_channel_name)
                .build()
        )

        player = exoPlayer
        mediaSession = session
    }

    private fun registerVolumeReceiver() {
        if (volumeReceiverRegistered) return
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(volumeReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(volumeReceiver, filter)
        }
        volumeReceiverRegistered = true
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0 || currentPlayer.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        if (volumeReceiverRegistered) {
            runCatching { unregisterReceiver(volumeReceiver) }
            volumeReceiverRegistered = false
        }
        audioPipelineTelemetry.setBluetoothReconnectListener(null)
        beatAnalyzerEngine.setPlaying(false)
        beatAnalyzerEngine.releaseVisualizer()
        audioDspController.clearRegisteredProcessors()
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }

    private fun ensurePlaybackNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(PLAYBACK_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                PLAYBACK_CHANNEL_ID,
                getString(R.string.playback_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.playback_channel_description)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val PLAYBACK_CHANNEL_ID = "noir_playback_channel"
    }
}

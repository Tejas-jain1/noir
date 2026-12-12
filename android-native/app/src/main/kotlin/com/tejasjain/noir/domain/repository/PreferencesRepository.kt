package com.tejasjain.noir.domain.repository

import com.tejasjain.noir.domain.model.AiProviderOption
import com.tejasjain.noir.domain.model.AudioQualityTier
import com.tejasjain.noir.domain.model.LyricAnimationStyle
import com.tejasjain.noir.domain.model.NoirThemeMode
import com.tejasjain.noir.domain.model.ReverbPreset
import com.tejasjain.noir.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setThemeMode(mode: NoirThemeMode)
    suspend fun setPureBlackBackground(enabled: Boolean)
    suspend fun setDynamicArtworkTint(enabled: Boolean)
    suspend fun setAutoplayEnabled(enabled: Boolean)
    suspend fun setPlaybackSpeed(speed: Float)
    suspend fun setPlaybackPitch(pitch: Float)
    suspend fun setFavoriteGenres(genres: Set<String>)
    suspend fun setFavoriteArtists(artists: Set<String>)
    suspend fun setSkippedUpdateVersion(version: String)

    suspend fun setEqualizerEnabled(enabled: Boolean)
    suspend fun setEqProfile(presetId: String, bandGainsDb: List<Float>, preampDb: Float)
    suspend fun setStereoWidth(width: Float)
    suspend fun setReverbPreset(preset: ReverbPreset)
    suspend fun setSpatial8dEnabled(enabled: Boolean)
    suspend fun setBassBoostStrength(strength: Int)
    suspend fun setSkipSilenceEnabled(enabled: Boolean)
    suspend fun setCrossfadeSeconds(seconds: Int)
    suspend fun setVolumeNormalization(enabled: Boolean)
    suspend fun setPauseOnMute(enabled: Boolean)
    suspend fun setResumeOnBluetooth(enabled: Boolean)

    suspend fun setAudioQuality(quality: AudioQualityTier)
    suspend fun setDataSaverMode(enabled: Boolean)
    suspend fun setAutoDownloadOnLike(enabled: Boolean)
    suspend fun setAutoDownloadCap(cap: Int)
    suspend fun setWifiOnlyDownloads(enabled: Boolean)
    suspend fun setCustomExtension(name: String, url: String, prefer: Boolean)
    suspend fun setPreferExtensionAudio(prefer: Boolean)

    suspend fun setLyricAnimationStyle(style: LyricAnimationStyle)
    suspend fun setLyricFontScale(scale: Float)
    suspend fun setLyricsTranslation(enabled: Boolean, targetLang: String)
    suspend fun setAiConfiguration(provider: AiProviderOption, apiKey: String, baseUrl: String, model: String)

    suspend fun setVisualPreferences(
        beatReactiveLighting: Boolean? = null,
        squigglySliderEnabled: Boolean? = null,
        canvasVisualsEnabled: Boolean? = null,
        hidePlayerThumbnail: Boolean? = null,
        cropCircularArtwork: Boolean? = null,
        hideVideoNoise: Boolean? = null,
        uiDensityScale: Float? = null,
        highRefreshRate: Boolean? = null,
        echoBrainEnabled: Boolean? = null,
        interestOnboardingCompleted: Boolean? = null
    )
}

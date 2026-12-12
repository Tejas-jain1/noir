package com.tejasjain.noir.data.repository

import com.tejasjain.noir.data.datastore.UserPreferencesDataStore
import com.tejasjain.noir.domain.model.AiProviderOption
import com.tejasjain.noir.domain.model.AudioQualityTier
import com.tejasjain.noir.domain.model.LyricAnimationStyle
import com.tejasjain.noir.domain.model.NoirThemeMode
import com.tejasjain.noir.domain.model.ReverbPreset
import com.tejasjain.noir.domain.model.UserPreferences
import com.tejasjain.noir.domain.repository.PreferencesRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class PreferencesRepositoryImpl @Inject constructor(
    private val dataStore: UserPreferencesDataStore
) : PreferencesRepository {

    override val preferences: Flow<UserPreferences> = dataStore.preferences

    override suspend fun setThemeMode(mode: NoirThemeMode) = dataStore.setThemeMode(mode)

    override suspend fun setPureBlackBackground(enabled: Boolean) =
        dataStore.setPureBlackBackground(enabled)

    override suspend fun setDynamicArtworkTint(enabled: Boolean) =
        dataStore.setDynamicArtworkTint(enabled)

    override suspend fun setAutoplayEnabled(enabled: Boolean) =
        dataStore.setAutoplayEnabled(enabled)

    override suspend fun setPlaybackSpeed(speed: Float) =
        dataStore.setPlaybackSpeed(speed)

    override suspend fun setPlaybackPitch(pitch: Float) =
        dataStore.setPlaybackPitch(pitch)

    override suspend fun setFavoriteGenres(genres: Set<String>) =
        dataStore.setFavoriteGenres(genres)

    override suspend fun setFavoriteArtists(artists: Set<String>) =
        dataStore.setFavoriteArtists(artists)

    override suspend fun setSkippedUpdateVersion(version: String) =
        dataStore.setSkippedUpdateVersion(version)

    override suspend fun setEqualizerEnabled(enabled: Boolean) =
        dataStore.setEqualizerEnabled(enabled)

    override suspend fun setEqProfile(presetId: String, bandGainsDb: List<Float>, preampDb: Float) =
        dataStore.setEqProfile(presetId, bandGainsDb, preampDb)

    override suspend fun setStereoWidth(width: Float) =
        dataStore.setStereoWidth(width)

    override suspend fun setReverbPreset(preset: ReverbPreset) =
        dataStore.setReverbPreset(preset)

    override suspend fun setSpatial8dEnabled(enabled: Boolean) =
        dataStore.setSpatial8dEnabled(enabled)

    override suspend fun setBassBoostStrength(strength: Int) =
        dataStore.setBassBoostStrength(strength)

    override suspend fun setSkipSilenceEnabled(enabled: Boolean) =
        dataStore.setSkipSilenceEnabled(enabled)

    override suspend fun setCrossfadeSeconds(seconds: Int) =
        dataStore.setCrossfadeSeconds(seconds)

    override suspend fun setVolumeNormalization(enabled: Boolean) =
        dataStore.setVolumeNormalization(enabled)

    override suspend fun setPauseOnMute(enabled: Boolean) =
        dataStore.setPauseOnMute(enabled)

    override suspend fun setResumeOnBluetooth(enabled: Boolean) =
        dataStore.setResumeOnBluetooth(enabled)

    override suspend fun setAudioQuality(quality: AudioQualityTier) =
        dataStore.setAudioQuality(quality)

    override suspend fun setDataSaverMode(enabled: Boolean) =
        dataStore.setDataSaverMode(enabled)

    override suspend fun setAutoDownloadOnLike(enabled: Boolean) =
        dataStore.setAutoDownloadOnLike(enabled)

    override suspend fun setAutoDownloadCap(cap: Int) =
        dataStore.setAutoDownloadCap(cap)

    override suspend fun setWifiOnlyDownloads(enabled: Boolean) =
        dataStore.setWifiOnlyDownloads(enabled)

    override suspend fun setCustomExtension(name: String, url: String, prefer: Boolean) =
        dataStore.setCustomExtension(name, url, prefer)

    override suspend fun setPreferExtensionAudio(prefer: Boolean) =
        dataStore.setPreferExtensionAudio(prefer)

    override suspend fun setLyricAnimationStyle(style: LyricAnimationStyle) =
        dataStore.setLyricAnimationStyle(style)

    override suspend fun setLyricFontScale(scale: Float) =
        dataStore.setLyricFontScale(scale)

    override suspend fun setLyricsTranslation(enabled: Boolean, targetLang: String) =
        dataStore.setLyricsTranslation(enabled, targetLang)

    override suspend fun setAiConfiguration(
        provider: AiProviderOption,
        apiKey: String,
        baseUrl: String,
        model: String
    ) = dataStore.setAiConfiguration(provider, apiKey, baseUrl, model)

    override suspend fun setVisualPreferences(
        beatReactiveLighting: Boolean?,
        squigglySliderEnabled: Boolean?,
        canvasVisualsEnabled: Boolean?,
        hidePlayerThumbnail: Boolean?,
        cropCircularArtwork: Boolean?,
        hideVideoNoise: Boolean?,
        uiDensityScale: Float?,
        highRefreshRate: Boolean?,
        echoBrainEnabled: Boolean?,
        interestOnboardingCompleted: Boolean?
    ) = dataStore.setVisualPreferences(
        beatReactiveLighting = beatReactiveLighting,
        squigglySliderEnabled = squigglySliderEnabled,
        canvasVisualsEnabled = canvasVisualsEnabled,
        hidePlayerThumbnail = hidePlayerThumbnail,
        cropCircularArtwork = cropCircularArtwork,
        hideVideoNoise = hideVideoNoise,
        uiDensityScale = uiDensityScale,
        highRefreshRate = highRefreshRate,
        echoBrainEnabled = echoBrainEnabled,
        interestOnboardingCompleted = interestOnboardingCompleted
    )
}

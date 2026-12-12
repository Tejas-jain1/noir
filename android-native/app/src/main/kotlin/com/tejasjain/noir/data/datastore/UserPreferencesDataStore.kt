package com.tejasjain.noir.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tejasjain.noir.domain.model.AiProviderOption
import com.tejasjain.noir.domain.model.AudioQualityTier
import com.tejasjain.noir.domain.model.LyricAnimationStyle
import com.tejasjain.noir.domain.model.NoirThemeMode
import com.tejasjain.noir.domain.model.ReverbPreset
import com.tejasjain.noir.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.noirPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "noir_user_preferences")

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PURE_BLACK = booleanPreferencesKey("pure_black_background")
        val DYNAMIC_ARTWORK_TINT = booleanPreferencesKey("dynamic_artwork_tint")
        val AUTOPLAY_ENABLED = booleanPreferencesKey("autoplay_enabled")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val PLAYBACK_PITCH = floatPreferencesKey("playback_pitch")
        val FAVORITE_GENRES = stringSetPreferencesKey("favorite_genres")
        val FAVORITE_ARTISTS = stringSetPreferencesKey("favorite_artists")
        val SKIPPED_UPDATE_VERSION = stringPreferencesKey("skipped_update_version")

        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_ID = stringPreferencesKey("eq_preset_id")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_csv")
        val EQ_PREAMP_DB = floatPreferencesKey("eq_preamp_db")
        val STEREO_WIDTH = floatPreferencesKey("stereo_width")
        val REVERB_PRESET = stringPreferencesKey("reverb_preset")
        val SPATIAL_8D = booleanPreferencesKey("spatial_8d_enabled")
        val BASS_BOOST_STRENGTH = intPreferencesKey("bass_boost_strength")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence_enabled")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val VOLUME_NORMALIZATION = booleanPreferencesKey("volume_normalization")
        val PAUSE_ON_MUTE = booleanPreferencesKey("pause_on_mute")
        val RESUME_ON_BLUETOOTH = booleanPreferencesKey("resume_on_bluetooth")

        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val DATA_SAVER = booleanPreferencesKey("data_saver_mode")
        val AUTO_DOWNLOAD_ON_LIKE = booleanPreferencesKey("auto_download_on_like")
        val AUTO_DOWNLOAD_CAP = intPreferencesKey("auto_download_cap")
        val WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        val CUSTOM_EXT_NAME = stringPreferencesKey("custom_ext_name")
        val CUSTOM_EXT_URL = stringPreferencesKey("custom_ext_url")
        val PREFER_EXT_AUDIO = booleanPreferencesKey("prefer_ext_audio")

        val LYRIC_STYLE = stringPreferencesKey("lyric_animation_style")
        val LYRIC_FONT_SCALE = floatPreferencesKey("lyric_font_scale")
        val LYRICS_TRANSLATION_ENABLED = booleanPreferencesKey("lyrics_translation_enabled")
        val LYRICS_TARGET_LANG = stringPreferencesKey("lyrics_target_lang")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_MODEL = stringPreferencesKey("ai_model")

        val BEAT_REACTIVE_LIGHTING = booleanPreferencesKey("beat_reactive_lighting")
        val SQUIGGLY_SLIDER = booleanPreferencesKey("squiggly_slider_enabled")
        val CANVAS_VISUALS = booleanPreferencesKey("canvas_visuals_enabled")
        val HIDE_PLAYER_THUMBNAIL = booleanPreferencesKey("hide_player_thumbnail")
        val CROP_CIRCULAR_ARTWORK = booleanPreferencesKey("crop_circular_artwork")
        val HIDE_VIDEO_NOISE = booleanPreferencesKey("hide_video_noise")
        val UI_DENSITY_SCALE = floatPreferencesKey("ui_density_scale")
        val HIGH_REFRESH_RATE = booleanPreferencesKey("high_refresh_rate")
        val ECHO_BRAIN_ENABLED = booleanPreferencesKey("echo_brain_enabled")
        val INTEREST_ONBOARDING_DONE = booleanPreferencesKey("interest_onboarding_done")
    }

    val preferences: Flow<UserPreferences> = context.noirPrefsDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            val themeMode = runCatching {
                NoirThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: NoirThemeMode.DARK.name)
            }.getOrDefault(NoirThemeMode.DARK)

            val bands = parseBandsCsv(prefs[Keys.EQ_BANDS_CSV])
            val reverb = runCatching {
                ReverbPreset.valueOf(prefs[Keys.REVERB_PRESET] ?: ReverbPreset.OFF.name)
            }.getOrDefault(ReverbPreset.OFF)
            val quality = runCatching {
                AudioQualityTier.valueOf(prefs[Keys.AUDIO_QUALITY] ?: AudioQualityTier.HIGH.name)
            }.getOrDefault(AudioQualityTier.HIGH)
            val lyricStyle = runCatching {
                LyricAnimationStyle.valueOf(prefs[Keys.LYRIC_STYLE] ?: LyricAnimationStyle.KARAOKE_SWEEP.name)
            }.getOrDefault(LyricAnimationStyle.KARAOKE_SWEEP)
            val aiProvider = runCatching {
                AiProviderOption.valueOf(prefs[Keys.AI_PROVIDER] ?: AiProviderOption.FREE_TRANSLATE.name)
            }.getOrDefault(AiProviderOption.FREE_TRANSLATE)

            UserPreferences(
                themeMode = themeMode,
                pureBlackBackground = prefs[Keys.PURE_BLACK] ?: false,
                dynamicArtworkTint = prefs[Keys.DYNAMIC_ARTWORK_TINT] ?: true,
                autoplayEnabled = prefs[Keys.AUTOPLAY_ENABLED] ?: true,
                playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
                playbackPitch = (prefs[Keys.PLAYBACK_PITCH] ?: 1.0f).coerceIn(0.5f, 2.0f),
                favoriteGenres = prefs[Keys.FAVORITE_GENRES] ?: emptySet(),
                favoriteArtists = prefs[Keys.FAVORITE_ARTISTS] ?: emptySet(),
                skippedUpdateVersion = prefs[Keys.SKIPPED_UPDATE_VERSION] ?: "",

                equalizerEnabled = prefs[Keys.EQ_ENABLED] ?: false,
                eqPresetId = prefs[Keys.EQ_PRESET_ID] ?: "flat",
                eqBandGainsDb = bands,
                eqPreampDb = (prefs[Keys.EQ_PREAMP_DB] ?: 0f).coerceIn(-12f, 12f),
                stereoWidth = (prefs[Keys.STEREO_WIDTH] ?: 1.0f).coerceIn(1.0f, 2.0f),
                reverbPreset = reverb,
                spatial8dEnabled = prefs[Keys.SPATIAL_8D] ?: false,
                bassBoostStrength = (prefs[Keys.BASS_BOOST_STRENGTH] ?: 0).coerceIn(0, 1000),
                skipSilenceEnabled = prefs[Keys.SKIP_SILENCE] ?: false,
                crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 12),
                volumeNormalization = prefs[Keys.VOLUME_NORMALIZATION] ?: false,
                pauseOnMute = prefs[Keys.PAUSE_ON_MUTE] ?: false,
                resumeOnBluetooth = prefs[Keys.RESUME_ON_BLUETOOTH] ?: false,

                audioQuality = quality,
                dataSaverMode = prefs[Keys.DATA_SAVER] ?: false,
                autoDownloadOnLike = prefs[Keys.AUTO_DOWNLOAD_ON_LIKE] ?: false,
                autoDownloadCap = (prefs[Keys.AUTO_DOWNLOAD_CAP] ?: 50).coerceIn(5, 500),
                wifiOnlyDownloads = prefs[Keys.WIFI_ONLY_DOWNLOADS] ?: false,
                customExtensionName = prefs[Keys.CUSTOM_EXT_NAME] ?: "",
                customExtensionUrl = prefs[Keys.CUSTOM_EXT_URL] ?: "",
                preferExtensionAudio = prefs[Keys.PREFER_EXT_AUDIO] ?: false,

                lyricAnimationStyle = lyricStyle,
                lyricFontScale = (prefs[Keys.LYRIC_FONT_SCALE] ?: 1.0f).coerceIn(0.8f, 1.4f),
                lyricsTranslationEnabled = prefs[Keys.LYRICS_TRANSLATION_ENABLED] ?: false,
                lyricsTargetLanguage = prefs[Keys.LYRICS_TARGET_LANG] ?: "en",
                aiProvider = aiProvider,
                aiApiKey = prefs[Keys.AI_API_KEY] ?: "",
                aiBaseUrl = prefs[Keys.AI_BASE_URL] ?: "",
                aiModel = prefs[Keys.AI_MODEL] ?: "",

                beatReactiveLighting = prefs[Keys.BEAT_REACTIVE_LIGHTING] ?: true,
                squigglySliderEnabled = prefs[Keys.SQUIGGLY_SLIDER] ?: true,
                canvasVisualsEnabled = prefs[Keys.CANVAS_VISUALS] ?: true,
                hidePlayerThumbnail = prefs[Keys.HIDE_PLAYER_THUMBNAIL] ?: false,
                cropCircularArtwork = prefs[Keys.CROP_CIRCULAR_ARTWORK] ?: false,
                hideVideoNoise = prefs[Keys.HIDE_VIDEO_NOISE] ?: true,
                uiDensityScale = (prefs[Keys.UI_DENSITY_SCALE] ?: 1.0f).coerceIn(0.85f, 1.15f),
                highRefreshRate = prefs[Keys.HIGH_REFRESH_RATE] ?: true,
                echoBrainEnabled = prefs[Keys.ECHO_BRAIN_ENABLED] ?: true,
                interestOnboardingCompleted = prefs[Keys.INTEREST_ONBOARDING_DONE] ?: false
            )
        }

    suspend fun setThemeMode(mode: NoirThemeMode) {
        context.noirPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setPureBlackBackground(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.PURE_BLACK] = enabled }
    }

    suspend fun setDynamicArtworkTint(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.DYNAMIC_ARTWORK_TINT] = enabled }
    }

    suspend fun setAutoplayEnabled(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.AUTOPLAY_ENABLED] = enabled }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.noirPrefsDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setPlaybackPitch(pitch: Float) {
        context.noirPrefsDataStore.edit { it[Keys.PLAYBACK_PITCH] = pitch.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setFavoriteGenres(genres: Set<String>) {
        context.noirPrefsDataStore.edit { it[Keys.FAVORITE_GENRES] = genres }
    }

    suspend fun setFavoriteArtists(artists: Set<String>) {
        context.noirPrefsDataStore.edit { it[Keys.FAVORITE_ARTISTS] = artists }
    }

    suspend fun setSkippedUpdateVersion(version: String) {
        context.noirPrefsDataStore.edit { it[Keys.SKIPPED_UPDATE_VERSION] = version }
    }

    suspend fun setEqualizerEnabled(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.EQ_ENABLED] = enabled }
    }

    suspend fun setEqProfile(presetId: String, bandGainsDb: List<Float>, preampDb: Float) {
        val normalized = (0 until 10).map { idx -> (bandGainsDb.getOrElse(idx) { 0f }).coerceIn(-12f, 12f) }
        context.noirPrefsDataStore.edit {
            it[Keys.EQ_PRESET_ID] = presetId
            it[Keys.EQ_BANDS_CSV] = normalized.joinToString(",")
            it[Keys.EQ_PREAMP_DB] = preampDb.coerceIn(-12f, 12f)
        }
    }

    suspend fun setStereoWidth(width: Float) {
        context.noirPrefsDataStore.edit { it[Keys.STEREO_WIDTH] = width.coerceIn(1.0f, 2.0f) }
    }

    suspend fun setReverbPreset(preset: ReverbPreset) {
        context.noirPrefsDataStore.edit { it[Keys.REVERB_PRESET] = preset.name }
    }

    suspend fun setSpatial8dEnabled(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.SPATIAL_8D] = enabled }
    }

    suspend fun setBassBoostStrength(strength: Int) {
        context.noirPrefsDataStore.edit { it[Keys.BASS_BOOST_STRENGTH] = strength.coerceIn(0, 1000) }
    }

    suspend fun setSkipSilenceEnabled(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.SKIP_SILENCE] = enabled }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.noirPrefsDataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 12) }
    }

    suspend fun setVolumeNormalization(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.VOLUME_NORMALIZATION] = enabled }
    }

    suspend fun setPauseOnMute(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.PAUSE_ON_MUTE] = enabled }
    }

    suspend fun setResumeOnBluetooth(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.RESUME_ON_BLUETOOTH] = enabled }
    }

    suspend fun setAudioQuality(quality: AudioQualityTier) {
        context.noirPrefsDataStore.edit { it[Keys.AUDIO_QUALITY] = quality.name }
    }

    suspend fun setDataSaverMode(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.DATA_SAVER] = enabled }
    }

    suspend fun setAutoDownloadOnLike(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.AUTO_DOWNLOAD_ON_LIKE] = enabled }
    }

    suspend fun setAutoDownloadCap(cap: Int) {
        context.noirPrefsDataStore.edit { it[Keys.AUTO_DOWNLOAD_CAP] = cap.coerceIn(5, 500) }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.WIFI_ONLY_DOWNLOADS] = enabled }
    }

    suspend fun setCustomExtension(name: String, url: String, prefer: Boolean) {
        context.noirPrefsDataStore.edit {
            it[Keys.CUSTOM_EXT_NAME] = name.trim()
            it[Keys.CUSTOM_EXT_URL] = url.trim()
            it[Keys.PREFER_EXT_AUDIO] = prefer
        }
    }

    suspend fun setPreferExtensionAudio(prefer: Boolean) {
        context.noirPrefsDataStore.edit { it[Keys.PREFER_EXT_AUDIO] = prefer }
    }

    suspend fun setLyricAnimationStyle(style: LyricAnimationStyle) {
        context.noirPrefsDataStore.edit { it[Keys.LYRIC_STYLE] = style.name }
    }

    suspend fun setLyricFontScale(scale: Float) {
        context.noirPrefsDataStore.edit { it[Keys.LYRIC_FONT_SCALE] = scale.coerceIn(0.8f, 1.4f) }
    }

    suspend fun setLyricsTranslation(enabled: Boolean, targetLang: String) {
        context.noirPrefsDataStore.edit {
            it[Keys.LYRICS_TRANSLATION_ENABLED] = enabled
            it[Keys.LYRICS_TARGET_LANG] = targetLang.trim().ifBlank { "en" }
        }
    }

    suspend fun setAiConfiguration(provider: AiProviderOption, apiKey: String, baseUrl: String, model: String) {
        context.noirPrefsDataStore.edit {
            it[Keys.AI_PROVIDER] = provider.name
            it[Keys.AI_API_KEY] = apiKey.trim()
            it[Keys.AI_BASE_URL] = baseUrl.trim()
            it[Keys.AI_MODEL] = model.trim()
        }
    }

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
    ) {
        context.noirPrefsDataStore.edit { prefs ->
            beatReactiveLighting?.let { prefs[Keys.BEAT_REACTIVE_LIGHTING] = it }
            squigglySliderEnabled?.let { prefs[Keys.SQUIGGLY_SLIDER] = it }
            canvasVisualsEnabled?.let { prefs[Keys.CANVAS_VISUALS] = it }
            hidePlayerThumbnail?.let { prefs[Keys.HIDE_PLAYER_THUMBNAIL] = it }
            cropCircularArtwork?.let { prefs[Keys.CROP_CIRCULAR_ARTWORK] = it }
            hideVideoNoise?.let { prefs[Keys.HIDE_VIDEO_NOISE] = it }
            uiDensityScale?.let { prefs[Keys.UI_DENSITY_SCALE] = it.coerceIn(0.85f, 1.15f) }
            highRefreshRate?.let { prefs[Keys.HIGH_REFRESH_RATE] = it }
            echoBrainEnabled?.let { prefs[Keys.ECHO_BRAIN_ENABLED] = it }
            interestOnboardingCompleted?.let { prefs[Keys.INTEREST_ONBOARDING_DONE] = it }
        }
    }

    private fun parseBandsCsv(csv: String?): List<Float> {
        if (csv.isNullOrBlank()) return List(10) { 0f }
        val parts = csv.split(",").mapNotNull { it.trim().toFloatOrNull() }
        return (0 until 10).map { idx -> (parts.getOrElse(idx) { 0f }).coerceIn(-12f, 12f) }
    }
}

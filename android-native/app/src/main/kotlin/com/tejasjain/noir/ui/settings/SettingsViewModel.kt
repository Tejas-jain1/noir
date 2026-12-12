package com.tejasjain.noir.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.data.download.OfflineDownloadManager
import com.tejasjain.noir.data.stats.ListeningStatsRepository
import com.tejasjain.noir.database.entity.RecommendationExclusionEntity
import com.tejasjain.noir.domain.model.AiProviderOption
import com.tejasjain.noir.domain.model.AppUpdateStatus
import com.tejasjain.noir.domain.model.AudioQualityTier
import com.tejasjain.noir.domain.model.AuthState
import com.tejasjain.noir.domain.model.LyricAnimationStyle
import com.tejasjain.noir.domain.model.NoirThemeMode
import com.tejasjain.noir.domain.model.ReverbPreset
import com.tejasjain.noir.domain.model.UserPreferences
import com.tejasjain.noir.domain.repository.AuthRepository
import com.tejasjain.noir.domain.repository.MusicRepository
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.domain.repository.UpdateRepository
import com.tejasjain.noir.network.extension.ExtensionAudioClient
import com.tejasjain.noir.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val authState: AuthState = AuthState.Unconfigured,
    val isSupabaseConfigured: Boolean = false,
    val isAuthBusy: Boolean = false,
    val statusMessage: String? = null,
    val updateStatus: AppUpdateStatus = AppUpdateStatus.Idle,
    val installedVersionName: String = "",
    val installedVersionCode: Long = 1L,
    val offlineTrackCount: Int = 0,
    val offlineStorageBytes: Long = 0L,
    val exclusions: List<RecommendationExclusionEntity> = emptyList(),
    val isTestingExtension: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val authRepository: AuthRepository,
    private val musicRepository: MusicRepository,
    private val playerController: PlayerController,
    private val updateRepository: UpdateRepository,
    private val downloadManager: OfflineDownloadManager,
    private val statsRepository: ListeningStatsRepository,
    private val extensionAudioClient: ExtensionAudioClient
) : ViewModel() {

    private val isAuthBusy = MutableStateFlow(false)
    private val isTestingExtension = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    private val echoMetaFlow = combine(
        downloadManager.downloadedSongs,
        downloadManager.totalStorageBytes,
        statsRepository.observeExclusions(),
        isTestingExtension
    ) { downloaded, bytes, exclusions, testing ->
        listOf(downloaded.size, bytes, exclusions, testing)
    }

    private val baseFlow = combine(
        preferencesRepository.preferences,
        authRepository.authState,
        isAuthBusy,
        statusMessage,
        updateRepository.status
    ) { prefs, auth, busy, msg, update ->
        listOf(prefs, auth, busy, msg, update)
    }

    val uiState: StateFlow<SettingsUiState> = combine(baseFlow, echoMetaFlow) { base, echo ->
        val prefs = base[0] as UserPreferences
        val auth = base[1] as AuthState
        val busy = base[2] as Boolean
        val msg = base[3] as String?
        val update = base[4] as AppUpdateStatus

        val dlCount = echo[0] as Int
        val dlBytes = echo[1] as Long
        @Suppress("UNCHECKED_CAST")
        val exclusions = echo[2] as List<RecommendationExclusionEntity>
        val testingExt = echo[3] as Boolean

        SettingsUiState(
            preferences = prefs,
            authState = auth,
            isSupabaseConfigured = authRepository.isConfigured,
            isAuthBusy = busy,
            statusMessage = msg,
            updateStatus = update,
            installedVersionName = updateRepository.installedVersionName,
            installedVersionCode = updateRepository.installedVersionCode,
            offlineTrackCount = dlCount,
            offlineStorageBytes = dlBytes,
            exclusions = exclusions,
            isTestingExtension = testingExt
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(
            installedVersionName = updateRepository.installedVersionName,
            installedVersionCode = updateRepository.installedVersionCode
        )
    )

    fun setThemeMode(mode: NoirThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setPureBlack(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setPureBlackBackground(enabled) }
    }

    fun setDynamicArtworkTint(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDynamicArtworkTint(enabled) }
    }

    fun setAutoplay(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoplayEnabled(enabled) }
    }

    fun setPlaybackSpeed(speed: Float) {
        playerController.setPlaybackSpeed(speed)
        viewModelScope.launch { preferencesRepository.setPlaybackSpeed(speed) }
    }

    fun setPlaybackPitch(pitch: Float) {
        playerController.setPlaybackPitch(pitch)
        viewModelScope.launch { preferencesRepository.setPlaybackPitch(pitch) }
    }

    // Echo-Music DSP & Playback Controls
    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setCrossfadeSeconds(seconds) }
    }

    fun setSkipSilence(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSkipSilenceEnabled(enabled) }
    }

    fun setVolumeNormalization(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setVolumeNormalization(enabled) }
    }

    fun setPauseOnMute(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setPauseOnMute(enabled) }
    }

    fun setResumeOnBluetooth(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setResumeOnBluetooth(enabled) }
    }

    fun setReverbPreset(preset: ReverbPreset) {
        viewModelScope.launch { preferencesRepository.setReverbPreset(preset) }
    }

    fun setSpatial8d(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSpatial8dEnabled(enabled) }
    }

    // Streaming, Offline & Extensions
    fun setAudioQuality(quality: AudioQualityTier) {
        viewModelScope.launch { preferencesRepository.setAudioQuality(quality) }
    }

    fun setDataSaverMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDataSaverMode(enabled) }
    }

    fun setAutoDownloadOnLike(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoDownloadOnLike(enabled) }
    }

    fun setAutoDownloadCap(cap: Int) {
        viewModelScope.launch { preferencesRepository.setAutoDownloadCap(cap) }
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setWifiOnlyDownloads(enabled) }
    }

    fun clearOfflineDownloads() {
        viewModelScope.launch {
            downloadManager.clearAllDownloads()
            statusMessage.value = "Cleared all offline downloaded audio."
        }
    }

    fun saveAndTestExtension(url: String, preferExtension: Boolean) {
        val clean = extensionAudioClient.sanitizeUrl(url)
        viewModelScope.launch {
            if (clean.isBlank()) {
                preferencesRepository.setCustomExtension("", "", false)
                statusMessage.value = "Extension cleared."
                return@launch
            }
            isTestingExtension.value = true
            extensionAudioClient.fetchManifestName(clean)
                .onSuccess { name ->
                    preferencesRepository.setCustomExtension(name, clean, preferExtension)
                    statusMessage.value = "Connected extension: $name"
                }
                .onFailure { err ->
                    preferencesRepository.setCustomExtension("Custom Extension", clean, preferExtension)
                    statusMessage.value = "Saved URL, manifest check failed: ${err.localizedMessage}"
                }
            isTestingExtension.value = false
        }
    }

    fun setPreferExtensionAudio(prefer: Boolean) {
        viewModelScope.launch { preferencesRepository.setPreferExtensionAudio(prefer) }
    }

    // Lyrics & AI Configuration
    fun setLyricAnimationStyle(style: LyricAnimationStyle) {
        viewModelScope.launch { preferencesRepository.setLyricAnimationStyle(style) }
    }

    fun setLyricFontScale(scale: Float) {
        viewModelScope.launch { preferencesRepository.setLyricFontScale(scale) }
    }

    fun setLyricsTranslation(enabled: Boolean, targetLang: String) {
        viewModelScope.launch { preferencesRepository.setLyricsTranslation(enabled, targetLang) }
    }

    fun saveAiConfiguration(provider: AiProviderOption, apiKey: String, baseUrl: String, model: String) {
        viewModelScope.launch {
            preferencesRepository.setAiConfiguration(provider, apiKey.trim(), baseUrl.trim(), model.trim())
            statusMessage.value = "AI provider saved (${provider.label})."
        }
    }

    // Visuals, Crazy Animations & Personalization
    fun updateVisuals(
        beatReactiveLighting: Boolean? = null,
        squigglySliderEnabled: Boolean? = null,
        canvasVisualsEnabled: Boolean? = null,
        hidePlayerThumbnail: Boolean? = null,
        cropCircularArtwork: Boolean? = null,
        hideVideoNoise: Boolean? = null,
        uiDensityScale: Float? = null,
        highRefreshRate: Boolean? = null,
        echoBrainEnabled: Boolean? = null
    ) {
        viewModelScope.launch {
            preferencesRepository.setVisualPreferences(
                beatReactiveLighting = beatReactiveLighting,
                squigglySliderEnabled = squigglySliderEnabled,
                canvasVisualsEnabled = canvasVisualsEnabled,
                hidePlayerThumbnail = hidePlayerThumbnail,
                cropCircularArtwork = cropCircularArtwork,
                hideVideoNoise = hideVideoNoise,
                uiDensityScale = uiDensityScale,
                highRefreshRate = highRefreshRate,
                echoBrainEnabled = echoBrainEnabled
            )
        }
    }

    fun removeExclusion(trackKey: String) {
        viewModelScope.launch {
            statsRepository.removeExclusion(trackKey)
        }
    }

    fun rescanLocalLibrary() {
        viewModelScope.launch {
            musicRepository.refreshLocalLibrary()
                .onSuccess { count -> statusMessage.value = "Scanned $count local audio tracks." }
                .onFailure { err -> statusMessage.value = err.localizedMessage ?: "Scan failed." }
        }
    }

    fun checkForUpdates() {
        viewModelScope.launch {
            updateRepository.checkForUpdates(manual = true)
        }
    }

    fun openUpdateDialog() {
        updateRepository.reopenUpdateDialog()
    }

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            isAuthBusy.value = true
            authRepository.signInWithEmail(email, password)
                .onSuccess { statusMessage.value = "Signed in." }
                .onFailure { statusMessage.value = it.localizedMessage ?: "Sign in failed." }
            isAuthBusy.value = false
        }
    }

    fun signUp(email: String, password: String, displayName: String) {
        viewModelScope.launch {
            isAuthBusy.value = true
            authRepository.signUpWithEmail(email, password, displayName)
                .onSuccess { statusMessage.value = "Account created. Verify your email if required." }
                .onFailure { statusMessage.value = it.localizedMessage ?: "Sign up failed." }
            isAuthBusy.value = false
        }
    }

    fun signOut() {
        viewModelScope.launch {
            isAuthBusy.value = true
            authRepository.signOut()
            statusMessage.value = "Signed out."
            isAuthBusy.value = false
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}

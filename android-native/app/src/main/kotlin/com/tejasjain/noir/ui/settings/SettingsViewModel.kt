package com.tejasjain.noir.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.domain.model.AppUpdateStatus
import com.tejasjain.noir.domain.model.AuthState
import com.tejasjain.noir.domain.model.NoirThemeMode
import com.tejasjain.noir.domain.model.UserPreferences
import com.tejasjain.noir.domain.repository.AuthRepository
import com.tejasjain.noir.domain.repository.MusicRepository
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.domain.repository.UpdateRepository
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
    val installedVersionCode: Long = 1L
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val authRepository: AuthRepository,
    private val musicRepository: MusicRepository,
    private val playerController: PlayerController,
    private val updateRepository: UpdateRepository
) : ViewModel() {

    private val isAuthBusy = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        authRepository.authState,
        isAuthBusy,
        statusMessage,
        updateRepository.status
    ) { prefs, auth, busy, msg, update ->
        SettingsUiState(
            preferences = prefs,
            authState = auth,
            isSupabaseConfigured = authRepository.isConfigured,
            isAuthBusy = busy,
            statusMessage = msg,
            updateStatus = update,
            installedVersionName = updateRepository.installedVersionName,
            installedVersionCode = updateRepository.installedVersionCode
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

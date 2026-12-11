package com.tejasjain.noir.ui.update

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.data.update.AndroidApkInstaller
import com.tejasjain.noir.domain.model.AppReleaseInfo
import com.tejasjain.noir.domain.model.AppUpdateStatus
import com.tejasjain.noir.domain.repository.UpdateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val updateRepository: UpdateRepository,
    private val apkInstaller: AndroidApkInstaller
) : ViewModel() {

    val status: StateFlow<AppUpdateStatus> = updateRepository.status
    val showUpdateDialog: StateFlow<Boolean> = updateRepository.showUpdateDialog
    val installedVersionName: String get() = updateRepository.installedVersionName
    val installedVersionCode: Long get() = updateRepository.installedVersionCode

    fun checkOnStartup() {
        viewModelScope.launch {
            updateRepository.checkForUpdates(manual = false)
        }
    }

    fun checkManually() {
        viewModelScope.launch {
            updateRepository.checkForUpdates(manual = true)
        }
    }

    fun startUpdate(release: AppReleaseInfo) {
        updateRepository.startUpdateDownload(release)
    }

    fun retryInstall() {
        updateRepository.retryInstallIfReady()
    }

    fun cancelDownload() {
        updateRepository.cancelDownload()
    }

    fun onPermissionUpdated() {
        updateRepository.onInstallPermissionUpdated()
    }

    fun dismiss(skipThisVersion: Boolean = false) {
        updateRepository.dismissUpdateDialog(skipThisVersion)
    }

    fun createManageUnknownSourcesIntent(): Intent {
        return apkInstaller.createManageUnknownSourcesIntent()
    }
}

package com.tejasjain.noir.domain.repository

import com.tejasjain.noir.domain.model.AppReleaseInfo
import com.tejasjain.noir.domain.model.AppUpdateStatus
import kotlinx.coroutines.flow.StateFlow

interface UpdateRepository {
    val status: StateFlow<AppUpdateStatus>
    val showUpdateDialog: StateFlow<Boolean>
    val installedVersionName: String
    val installedVersionCode: Long

    suspend fun checkForUpdates(manual: Boolean = false)
    fun startUpdateDownload(release: AppReleaseInfo)
    fun retryInstallIfReady()
    fun cancelDownload()
    fun onInstallPermissionUpdated()
    fun reopenUpdateDialog()
    fun dismissUpdateDialog(skipThisVersion: Boolean = false)
}

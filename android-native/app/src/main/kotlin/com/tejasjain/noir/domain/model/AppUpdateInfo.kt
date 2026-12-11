package com.tejasjain.noir.domain.model

import android.content.Intent

data class AppReleaseInfo(
    val versionName: String,
    val versionCode: Long? = null,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val expectedSha256: String? = null,
    val htmlUrl: String = "",
    val publishedAt: String? = null
)

sealed interface AppUpdateStatus {
    data object Idle : AppUpdateStatus

    data class Checking(val isManual: Boolean) : AppUpdateStatus

    data class UpToDate(
        val currentVersion: String,
        val currentVersionCode: Long,
        val checkedAtMs: Long
    ) : AppUpdateStatus

    data class Available(val release: AppReleaseInfo) : AppUpdateStatus

    data class Downloading(
        val release: AppReleaseInfo,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val progressFraction: Float?
    ) : AppUpdateStatus

    data class NeedsInstallPermission(
        val release: AppReleaseInfo,
        val apkFilePath: String,
        val sha256Verified: Boolean = false
    ) : AppUpdateStatus

    data class Installing(
        val release: AppReleaseInfo,
        val sha256Verified: Boolean = false
    ) : AppUpdateStatus

    data class AwaitingUserConfirmation(
        val release: AppReleaseInfo,
        val confirmationIntent: Intent,
        val sha256Verified: Boolean = false
    ) : AppUpdateStatus

    data class Installed(
        val release: AppReleaseInfo,
        val sha256Verified: Boolean = false
    ) : AppUpdateStatus

    data class Error(
        val message: String,
        val release: AppReleaseInfo? = null,
        val canRetryInstall: Boolean = false
    ) : AppUpdateStatus
}

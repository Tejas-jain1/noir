package com.tejasjain.noir.data.repository

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.tejasjain.noir.BuildConfig
import com.tejasjain.noir.data.update.AndroidApkInstaller
import com.tejasjain.noir.domain.model.AppReleaseInfo
import com.tejasjain.noir.domain.model.AppUpdateStatus
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.domain.repository.UpdateRepository
import com.tejasjain.noir.network.update.GitHubReleaseApi
import com.tejasjain.noir.network.update.UpdateVersionComparator
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Singleton
class UpdateRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gitHubReleaseApi: GitHubReleaseApi,
    private val apkInstaller: AndroidApkInstaller,
    private val preferencesRepository: PreferencesRepository
) : UpdateRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _status = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle)
    override val status: StateFlow<AppUpdateStatus> = _status.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    override val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val installedPackageInfo by lazy {
        runCatching {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
        }.getOrNull()
    }

    override val installedVersionName: String
        get() = UpdateVersionComparator.normalizeVersion(
            installedPackageInfo?.versionName ?: BuildConfig.VERSION_NAME
        )

    override val installedVersionCode: Long
        get() = installedPackageInfo?.let { PackageInfoCompat.getLongVersionCode(it) }
            ?: BuildConfig.VERSION_CODE.toLong()

    private var downloadJob: Job? = null
    private var pendingApkFile: File? = null
    private var pendingRelease: AppReleaseInfo? = null
    private var pendingShaVerified: Boolean = false

    override suspend fun checkForUpdates(manual: Boolean) {
        val current = _status.value
        if (current is AppUpdateStatus.Downloading ||
            current is AppUpdateStatus.Installing ||
            current is AppUpdateStatus.AwaitingUserConfirmation
        ) {
            if (manual) _showUpdateDialog.value = true
            return
        }
        if (current is AppUpdateStatus.Checking) return

        _status.value = AppUpdateStatus.Checking(isManual = manual)

        try {
            val latestRelease = gitHubReleaseApi.fetchLatestRelease()
            if (latestRelease == null) {
                _status.value = AppUpdateStatus.UpToDate(
                    currentVersion = installedVersionName,
                    currentVersionCode = installedVersionCode,
                    checkedAtMs = System.currentTimeMillis()
                )
                return
            }

            val updateAvailable = UpdateVersionComparator.isUpdateAvailable(
                releaseVersionName = latestRelease.versionName,
                releaseVersionCode = latestRelease.versionCode,
                installedVersionName = installedVersionName,
                installedVersionCode = installedVersionCode
            )

            if (updateAvailable) {
                pendingRelease = latestRelease
                val prefs = preferencesRepository.preferences.first()
                _status.value = AppUpdateStatus.Available(latestRelease)

                val isSkipped = prefs.skippedUpdateVersion.isNotBlank() &&
                    UpdateVersionComparator.compareVersions(
                        prefs.skippedUpdateVersion,
                        latestRelease.versionName
                    ) == 0

                if (manual) {
                    if (isSkipped) {
                        preferencesRepository.setSkippedUpdateVersion("")
                    }
                    _showUpdateDialog.value = true
                } else if (!isSkipped) {
                    _showUpdateDialog.value = true
                }
            } else {
                _status.value = AppUpdateStatus.UpToDate(
                    currentVersion = installedVersionName,
                    currentVersionCode = installedVersionCode,
                    checkedAtMs = System.currentTimeMillis()
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            _status.value = AppUpdateStatus.Error(
                message = t.localizedMessage ?: "Failed to check GitHub Releases for updates."
            )
            if (manual) {
                _showUpdateDialog.value = true
            }
        }
    }

    override fun startUpdateDownload(release: AppReleaseInfo) {
        downloadJob?.cancel()
        pendingRelease = release
        pendingShaVerified = false
        _showUpdateDialog.value = true

        val sanitizedFileName = release.apkName
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .ifBlank { "noir-${release.versionName}.apk" }
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean stale APKs from older attempts before downloading
        updatesDir.listFiles()?.forEach { file ->
            if (file.name != sanitizedFileName) {
                runCatching { file.delete() }
            }
        }
        val targetApk = File(updatesDir, sanitizedFileName)
        pendingApkFile = targetApk

        downloadJob = scope.launch {
            _status.value = AppUpdateStatus.Downloading(
                release = release,
                bytesDownloaded = 0L,
                totalBytes = release.apkSizeBytes,
                progressFraction = if (release.apkSizeBytes > 0L) 0f else null
            )

            try {
                val downloadResult = gitHubReleaseApi.downloadApk(
                    url = release.apkDownloadUrl,
                    destinationFile = targetApk,
                    expectedSizeBytes = release.apkSizeBytes,
                    expectedSha256 = release.expectedSha256
                ) { downloaded, total ->
                    val fraction = if (total > 0L) {
                        (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    } else {
                        null
                    }
                    _status.value = AppUpdateStatus.Downloading(
                        release = release,
                        bytesDownloaded = downloaded,
                        totalBytes = total,
                        progressFraction = fraction
                    )
                }

                pendingShaVerified = downloadResult.sha256Verified
                val pkgInfo = apkInstaller.validateApkArchive(
                    apkFile = downloadResult.file,
                    installedVersionCode = installedVersionCode
                ).getOrThrow()

                val resolvedRelease = if (release.versionCode == null) {
                    release.copy(versionCode = PackageInfoCompat.getLongVersionCode(pkgInfo))
                } else {
                    release
                }
                pendingRelease = resolvedRelease

                if (!apkInstaller.canRequestPackageInstalls()) {
                    _status.value = AppUpdateStatus.NeedsInstallPermission(
                        release = resolvedRelease,
                        apkFilePath = downloadResult.file.absolutePath,
                        sha256Verified = downloadResult.sha256Verified
                    )
                    return@launch
                }

                proceedWithInstall(downloadResult.file, resolvedRelease, downloadResult.sha256Verified)
            } catch (_: CancellationException) {
                _status.value = AppUpdateStatus.Available(release)
            } catch (t: Throwable) {
                _status.value = AppUpdateStatus.Error(
                    message = t.localizedMessage ?: "Failed to download update APK.",
                    release = release,
                    canRetryInstall = false
                )
            }
        }
    }

    override fun retryInstallIfReady() {
        val file = pendingApkFile
        val release = pendingRelease ?: return
        if (file == null || !file.exists()) {
            startUpdateDownload(release)
            return
        }
        scope.launch {
            if (!apkInstaller.canRequestPackageInstalls()) {
                _status.value = AppUpdateStatus.NeedsInstallPermission(
                    release = release,
                    apkFilePath = file.absolutePath,
                    sha256Verified = pendingShaVerified
                )
            } else {
                proceedWithInstall(file, release, pendingShaVerified)
            }
        }
    }

    override fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        val release = pendingRelease
        if (release != null) {
            _status.value = AppUpdateStatus.Available(release)
        } else {
            _status.value = AppUpdateStatus.Idle
        }
    }

    override fun onInstallPermissionUpdated() {
        val current = _status.value
        if (current is AppUpdateStatus.NeedsInstallPermission && apkInstaller.canRequestPackageInstalls()) {
            val apkFile = File(current.apkFilePath)
            if (apkFile.exists()) {
                scope.launch {
                    proceedWithInstall(apkFile, current.release, current.sha256Verified)
                }
            } else {
                startUpdateDownload(current.release)
            }
        }
    }

    override fun reopenUpdateDialog() {
        _showUpdateDialog.value = true
    }

    override fun dismissUpdateDialog(skipThisVersion: Boolean) {
        _showUpdateDialog.value = false
        val currentRelease = when (val st = _status.value) {
            is AppUpdateStatus.Available -> st.release
            is AppUpdateStatus.Error -> st.release
            is AppUpdateStatus.NeedsInstallPermission -> st.release
            else -> pendingRelease
        }
        if (skipThisVersion && currentRelease != null) {
            scope.launch {
                preferencesRepository.setSkippedUpdateVersion(currentRelease.versionName)
            }
        }
    }

    private suspend fun proceedWithInstall(
        apkFile: File,
        release: AppReleaseInfo,
        sha256Verified: Boolean
    ) {
        apkInstaller.installApk(apkFile, release, sha256Verified) { updatedStatus ->
            _status.value = updatedStatus
        }
    }
}

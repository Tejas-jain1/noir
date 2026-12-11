package com.tejasjain.noir.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.IntentCompat
import androidx.core.content.pm.PackageInfoCompat
import com.tejasjain.noir.domain.model.AppReleaseInfo
import com.tejasjain.noir.domain.model.AppUpdateStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class AndroidApkInstaller @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val lock = Any()
    private var activeSessionId: Int = -1
    private var activeRelease: AppReleaseInfo? = null
    private var activeApkFile: File? = null
    private var activeShaVerified: Boolean = false
    private var activeCallback: ((AppUpdateStatus) -> Unit)? = null

    fun canRequestPackageInstalls(): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun createManageUnknownSourcesIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        )
    }

    suspend fun validateApkArchive(
        apkFile: File,
        installedVersionCode: Long
    ): Result<PackageInfo> = withContext(Dispatchers.IO) {
        runCatching {
            require(apkFile.exists() && apkFile.length() > 0L) {
                "Downloaded APK file is missing or empty."
            }

            // Verify ZIP/APK magic bytes ("PK") before invoking PackageManager parser
            val header = ByteArray(2)
            FileInputStream(apkFile).use { input ->
                val read = input.read(header)
                require(read == 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()) {
                    "Downloaded file is not a valid Android APK package."
                }
            }

            val pkgInfo = getArchivePackageInfo(apkFile.absolutePath)
                ?: throw IllegalStateException("Unable to read APK package metadata. The download may be corrupted.")

            val archivePkg = pkgInfo.packageName
            if (archivePkg.isNotBlank() && archivePkg != context.packageName) {
                throw IllegalStateException(
                    "APK package ID ($archivePkg) does not match installed app (${context.packageName})."
                )
            }

            val archiveVersionCode = PackageInfoCompat.getLongVersionCode(pkgInfo)
            if (archiveVersionCode < installedVersionCode) {
                throw IllegalStateException(
                    "Downloaded APK version (Build $archiveVersionCode) is older than installed (Build $installedVersionCode)."
                )
            }

            verifyCompatibleSigningCertificate(pkgInfo)
            pkgInfo
        }
    }

    suspend fun installApk(
        apkFile: File,
        release: AppReleaseInfo,
        sha256Verified: Boolean = false,
        onStateUpdate: (AppUpdateStatus) -> Unit
    ) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            activeSessionId = -1
            activeRelease = null
            activeApkFile = null
            activeShaVerified = false
            activeCallback = null
        }
        onStateUpdate(AppUpdateStatus.Installing(release, sha256Verified))

        val packageInstaller = context.packageManager.packageInstaller
        abandonPreviousSessions(packageInstaller)

        val params = PackageInstaller.SessionParams(
            PackageInstaller.SessionParams.MODE_FULL_INSTALL
        ).apply {
            setAppPackageName(context.packageName)
            setSize(apkFile.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
        }

        var sessionId = -1
        var session: PackageInstaller.Session? = null
        try {
            sessionId = packageInstaller.createSession(params)
            synchronized(lock) {
                activeSessionId = sessionId
                activeRelease = release
                activeApkFile = apkFile
                activeShaVerified = sha256Verified
                activeCallback = onStateUpdate
            }
            session = packageInstaller.openSession(sessionId)

            FileInputStream(apkFile).use { input ->
                session.openWrite("noir_update.apk", 0L, apkFile.length()).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                    session.fsync(output)
                }
            }

            val callbackIntent = Intent(context, UpdateInstallReceiver::class.java).apply {
                setPackage(context.packageName)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                sessionId,
                callbackIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )

            session.commit(pendingIntent.intentSender)
            session.close()
            session = null
        } catch (t: Throwable) {
            synchronized(lock) {
                if (activeSessionId == sessionId) {
                    activeSessionId = -1
                }
            }
            runCatching { session?.abandon() }
            if (sessionId != -1) {
                runCatching { packageInstaller.abandonSession(sessionId) }
            }
            onStateUpdate(
                AppUpdateStatus.Error(
                    message = t.localizedMessage ?: "Failed to prepare APK installation.",
                    release = release,
                    canRetryInstall = apkFile.exists()
                )
            )
        }
    }

    fun handleInstallResult(intent: Intent) {
        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val status = intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS,
            PackageInstaller.STATUS_FAILURE
        )
        val extraMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

        val (release, apkFile, shaVerified, callback) = synchronized(lock) {
            if (activeSessionId == -1 || (sessionId != -1 && sessionId != activeSessionId)) {
                return
            }
            val data = Quad(activeRelease, activeApkFile, activeShaVerified, activeCallback)
            if (status != PackageInstaller.STATUS_PENDING_USER_ACTION) {
                activeSessionId = -1
                activeRelease = null
                activeApkFile = null
                activeShaVerified = false
                activeCallback = null
            }
            data
        }
        if (callback == null || release == null) return

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java
                )
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    callback(
                        AppUpdateStatus.AwaitingUserConfirmation(
                            release = release,
                            confirmationIntent = confirmIntent,
                            sha256Verified = shaVerified
                        )
                    )
                } else {
                    callback(
                        AppUpdateStatus.Error(
                            message = "System installer confirmation dialog was unavailable.",
                            release = release,
                            canRetryInstall = apkFile?.exists() == true
                        )
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                runCatching { apkFile?.delete() }
                callback(AppUpdateStatus.Installed(release, shaVerified))
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                callback(
                    AppUpdateStatus.Error(
                        message = "Installation was cancelled.",
                        release = release,
                        canRetryInstall = apkFile?.exists() == true
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                callback(
                    AppUpdateStatus.Error(
                        message = "Update signature or version conflicts with the installed app. " +
                            "Existing data was preserved and nothing was overwritten.",
                        release = release,
                        canRetryInstall = apkFile?.exists() == true
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> {
                callback(
                    AppUpdateStatus.Error(
                        message = "This APK is incompatible with your device or Android version.",
                        release = release,
                        canRetryInstall = false
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                callback(
                    AppUpdateStatus.Error(
                        message = "Insufficient storage space to install this update.",
                        release = release,
                        canRetryInstall = apkFile?.exists() == true
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_INVALID -> {
                callback(
                    AppUpdateStatus.Error(
                        message = "The downloaded APK package is invalid or corrupted.",
                        release = release,
                        canRetryInstall = false
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_BLOCKED -> {
                callback(
                    AppUpdateStatus.Error(
                        message = "Installation was blocked by system policy or device settings.",
                        release = release,
                        canRetryInstall = apkFile?.exists() == true
                    )
                )
            }

            else -> {
                callback(
                    AppUpdateStatus.Error(
                        message = extraMessage?.takeIf { it.isNotBlank() }
                            ?: "Package installation failed (status $status).",
                        release = release,
                        canRetryInstall = apkFile?.exists() == true
                    )
                )
            }
        }
    }

    private fun verifyCompatibleSigningCertificate(archiveInfo: PackageInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return

        val installedSigners = runCatching {
            val installedFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNING_CERTIFICATES
            }
            val installedInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    installedFlags as PackageManager.PackageInfoFlags
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(
                    context.packageName,
                    installedFlags as Int
                )
            }
            extractSignerDigests(installedInfo)
        }.getOrDefault(emptySet())

        val archiveSigners = extractSignerDigests(archiveInfo)
        if (installedSigners.isNotEmpty() && archiveSigners.isNotEmpty()) {
            val matches = installedSigners.any { it in archiveSigners }
            if (!matches) {
                throw IllegalStateException(
                    "APK signing certificate does not match the installed NOIR app. " +
                        "In-place update aborted to protect your data."
                )
            }
        }
    }

    private fun extractSignerDigests(pkgInfo: PackageInfo): Set<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return emptySet()
        val signingInfo = pkgInfo.signingInfo ?: return emptySet()
        val signatures = if (signingInfo.hasMultipleSigners()) {
            signingInfo.apkContentsSigners
        } else {
            signingInfo.signingCertificateHistory
        } ?: return emptySet()

        val md = MessageDigest.getInstance("SHA-256")
        return signatures.map { sig ->
            md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfo(apkPath: String): PackageInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val flags = PackageManager.GET_SIGNING_CERTIFICATES.toLong()
            context.packageManager.getPackageArchiveInfo(
                apkPath,
                PackageManager.PackageInfoFlags.of(flags)
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            context.packageManager.getPackageArchiveInfo(
                apkPath,
                PackageManager.GET_SIGNING_CERTIFICATES
            )
        } else {
            context.packageManager.getPackageArchiveInfo(apkPath, 0)
        }
    }

    private fun abandonPreviousSessions(packageInstaller: PackageInstaller) {
        runCatching {
            packageInstaller.mySessions.forEach { info ->
                runCatching { packageInstaller.abandonSession(info.sessionId) }
            }
        }
    }

    private data class Quad<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )
}

package com.tejasjain.noir

import android.content.Intent
import androidx.core.content.pm.PackageInfoCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tejasjain.noir.data.update.UpdateInstallReceiver
import com.tejasjain.noir.domain.model.AppReleaseInfo
import com.tejasjain.noir.domain.model.AppUpdateStatus
import dagger.hilt.android.EntryPointAccessors
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppUpdateInstallerInstrumentedTest {

    @Test
    fun manageUnknownSourcesIntentResolvesOnAndroidDevice() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val installer = EntryPointAccessors.fromApplication(
            appContext,
            UpdateInstallReceiver.UpdateReceiverEntryPoint::class.java
        ).apkInstaller()

        val intent = installer.createManageUnknownSourcesIntent()
        assertNotNull(intent.resolveActivity(appContext.packageManager))
    }

    @Test
    fun validateApkArchiveRejectsInvalidPayload() = runBlocking {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val installer = EntryPointAccessors.fromApplication(
            appContext,
            UpdateInstallReceiver.UpdateReceiverEntryPoint::class.java
        ).apkInstaller()

        val fakeApk = File(appContext.cacheDir, "updates/invalid-test.apk").apply {
            parentFile?.mkdirs()
            writeText("NOT_A_VALID_APK_ARCHIVE")
        }
        try {
            val result = installer.validateApkArchive(fakeApk, installedVersionCode = 1L)
            assertTrue(result.isFailure)
        } finally {
            fakeApk.delete()
        }
    }

    @Test
    fun validateApkArchiveValidatesInstalledApkAndRejectsDowngrade() = runBlocking {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val installer = EntryPointAccessors.fromApplication(
            appContext,
            UpdateInstallReceiver.UpdateReceiverEntryPoint::class.java
        ).apkInstaller()

        val installedSourceApk = File(appContext.applicationInfo.sourceDir)
        assertTrue(installedSourceApk.exists())

        // Same versionCode + matching signing certificate succeeds
        val validResult = installer.validateApkArchive(installedSourceApk, installedVersionCode = 1L)
        assertTrue(validResult.isSuccess)
        assertEquals(appContext.packageName, validResult.getOrThrow().packageName)

        // Higher installedVersionCode triggers downgrade protection failure
        val downgradeResult = installer.validateApkArchive(installedSourceApk, installedVersionCode = 999L)
        assertTrue(downgradeResult.isFailure)
        assertTrue(
            downgradeResult.exceptionOrNull()?.message?.contains("older than installed") == true
        )
    }

    @Test
    fun packageInstallerStagesV2ApkAndEmitsPendingUserConfirmation() = runBlocking {
        val pushedV2Apk = File("/data/local/tmp/noir-v1.0.1-debug.apk")
        assumeTrue("Staged v2 test APK must exist at /data/local/tmp/noir-v1.0.1-debug.apk", pushedV2Apk.exists())

        val appContext = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val installer = EntryPointAccessors.fromApplication(
            appContext,
            UpdateInstallReceiver.UpdateReceiverEntryPoint::class.java
        ).apkInstaller()

        val stagedFile = File(appContext.cacheDir, "updates/noir-v1.0.1-debug.apk").apply {
            parentFile?.mkdirs()
            pushedV2Apk.copyTo(this, overwrite = true)
        }

        val packageInfo = installer.validateApkArchive(stagedFile, installedVersionCode = 1L).getOrThrow()
        assertEquals(appContext.packageName, packageInfo.packageName)
        assertEquals(2L, PackageInfoCompat.getLongVersionCode(packageInfo))

        val release = AppReleaseInfo(
            versionName = "1.0.1-alpha01",
            versionCode = 2L,
            tagName = "v1.0.1-alpha01",
            title = "NOIR v1.0.1-alpha01",
            releaseNotes = "Instrumented PackageInstaller upgrade test",
            apkName = stagedFile.name,
            apkDownloadUrl = "https://github.com/Tejas-jain1/noir/releases/download/v1.0.1-alpha01/noir.apk",
            apkSizeBytes = stagedFile.length()
        )

        val confirmationDeferred = CompletableDeferred<AppUpdateStatus>()
        installer.installApk(stagedFile, release, sha256Verified = true) { status ->
            if (status !is AppUpdateStatus.Installing && !confirmationDeferred.isCompleted) {
                confirmationDeferred.complete(status)
            }
        }

        val resultStatus = withTimeout(20_000L) { confirmationDeferred.await() }
        assertTrue(
            "Expected AwaitingUserConfirmation, got $resultStatus",
            resultStatus is AppUpdateStatus.AwaitingUserConfirmation
        )
        val awaiting = resultStatus as AppUpdateStatus.AwaitingUserConfirmation
        assertTrue(awaiting.sha256Verified)
        assertNotNull(awaiting.confirmationIntent.resolveActivity(appContext.packageManager))

        // Optionally launch confirmation UI when requested via instrumentation arg
        val args = InstrumentationRegistry.getArguments()
        if (args.getString("launchInstallPrompt") == "true") {
            awaiting.confirmationIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(awaiting.confirmationIntent)
            val waitMs = args.getString("waitAfterLaunchMs")?.toLongOrNull() ?: 0L
            if (waitMs > 0L) {
                kotlinx.coroutines.delay(waitMs)
            }
        }
    }
}

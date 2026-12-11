package com.tejasjain.noir.ui.update

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirPalette
import com.tejasjain.noir.core.designsystem.NoirTheme
import com.tejasjain.noir.domain.model.AppReleaseInfo
import com.tejasjain.noir.domain.model.AppUpdateStatus
import java.util.Locale

@Composable
fun NoirUpdateDialog(
    status: AppUpdateStatus,
    installedVersionName: String,
    installedVersionCode: Long,
    onStartUpdate: (AppReleaseInfo) -> Unit,
    onRetryInstall: () -> Unit,
    onCancelDownload: () -> Unit,
    onCheckAgain: () -> Unit,
    onPermissionUpdated: () -> Unit,
    onCreatePermissionIntent: () -> Intent,
    onDismiss: (skipThisVersion: Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val noirColors = LocalNoirColors.current
    var launchedConfirmSession by remember { mutableStateOf<Intent?>(null) }

    // Resume installation automatically after the user grants "Allow from this source" in Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onPermissionUpdated()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun launchSystemConfirmation(confirmIntent: Intent) {
        val pm = context.packageManager
        if (confirmIntent.resolveActivity(pm) != null) {
            try {
                context.startActivity(confirmIntent)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, "Unable to open Android package installer.", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "No package installer available on this device.", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(status) {
        if (status is AppUpdateStatus.AwaitingUserConfirmation &&
            launchedConfirmSession !== status.confirmationIntent
        ) {
            launchedConfirmSession = status.confirmationIntent
            launchSystemConfirmation(status.confirmationIntent)
        } else if (status !is AppUpdateStatus.AwaitingUserConfirmation) {
            launchedConfirmSession = null
        }
    }

    val isDownloading = status is AppUpdateStatus.Downloading
    val isInstalling = status is AppUpdateStatus.Installing

    Dialog(
        onDismissRequest = {
            if (!isDownloading && !isInstalling) {
                onDismiss(false)
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !isDownloading && !isInstalling,
            dismissOnClickOutside = !isDownloading && !isInstalling,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(26.dp),
            color = noirColors.glassSurfaceStrong,
            border = BorderStroke(1.dp, noirColors.borderMedium),
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(noirColors.echoAccentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            val icon = when (status) {
                                is AppUpdateStatus.Error -> Icons.Rounded.ErrorOutline
                                is AppUpdateStatus.NeedsInstallPermission -> Icons.Rounded.Security
                                is AppUpdateStatus.Installed -> Icons.Rounded.CheckCircle
                                is AppUpdateStatus.Downloading -> Icons.Rounded.Download
                                is AppUpdateStatus.Installing,
                                is AppUpdateStatus.AwaitingUserConfirmation -> Icons.Rounded.InstallMobile
                                else -> Icons.Rounded.SystemUpdate
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (status is AppUpdateStatus.Error) {
                                    NoirPalette.DangerRed
                                } else {
                                    noirColors.echoAccent
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column {
                            Text(
                                text = when (status) {
                                    is AppUpdateStatus.Available -> "Update Available"
                                    is AppUpdateStatus.Downloading -> "Downloading Update"
                                    is AppUpdateStatus.NeedsInstallPermission -> "Install Permission Needed"
                                    is AppUpdateStatus.Installing -> "Preparing Installer"
                                    is AppUpdateStatus.AwaitingUserConfirmation -> "Confirm Update"
                                    is AppUpdateStatus.Installed -> "Update Installed"
                                    is AppUpdateStatus.Error -> "Update Issue"
                                    is AppUpdateStatus.Checking -> "Checking for Updates"
                                    else -> "NOIR Updater"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "GitHub Releases • Preserves your library & data",
                                style = MaterialTheme.typography.labelMedium,
                                color = noirColors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!isDownloading && !isInstalling) {
                        IconButton(
                            onClick = { onDismiss(false) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = noirColors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Body per state
                when (status) {
                    is AppUpdateStatus.Checking -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.4.dp,
                                color = noirColors.echoAccent
                            )
                            Text(
                                text = "Checking GitHub Releases for a newer NOIR build...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is AppUpdateStatus.Available -> {
                        val release = status.release
                        ReleaseVersionHeader(
                            installedVersion = installedVersionName,
                            installedVersionCode = installedVersionCode,
                            release = release
                        )
                        ReleaseNotesBox(notes = release.releaseNotes)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onDismiss(false) },
                                shape = CircleShape,
                                modifier = Modifier.weight(0.9f)
                            ) {
                                Text("Later")
                            }
                            Button(
                                onClick = { onStartUpdate(release) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = noirColors.echoAccent,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.weight(1.6f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Download Update", fontWeight = FontWeight.Bold)
                            }
                        }

                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            TextButton(onClick = { onDismiss(true) }) {
                                Text(
                                    text = "Skip v${release.versionName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = noirColors.textMuted
                                )
                            }
                        }
                    }

                    is AppUpdateStatus.Downloading -> {
                        val release = status.release
                        ReleaseVersionHeader(
                            installedVersion = installedVersionName,
                            installedVersionCode = installedVersionCode,
                            release = release
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (status.progressFraction != null) {
                                LinearProgressIndicator(
                                    progress = { status.progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(CircleShape),
                                    color = noirColors.echoAccent,
                                    trackColor = noirColors.glassPill
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(CircleShape),
                                    color = noirColors.echoAccent,
                                    trackColor = noirColors.glassPill
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val percentText = status.progressFraction?.let {
                                    "${(it * 100f).toInt()}%"
                                } ?: "Downloading..."
                                Text(
                                    text = percentText,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = noirColors.echoAccent
                                )
                                Text(
                                    text = formatProgressBytes(status.bytesDownloaded, status.totalBytes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = noirColors.textMuted
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = onCancelDownload,
                                shape = CircleShape
                            ) {
                                Text("Cancel")
                            }
                        }
                    }

                    is AppUpdateStatus.NeedsInstallPermission -> {
                        if (status.sha256Verified) {
                            IntegrityVerifiedBadge()
                        }
                        Text(
                            text = "To install NOIR v${status.release.versionName} in place without removing your " +
                                "playlists, history, or account, allow NOIR to install app updates in Android Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onDismiss(false) },
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = {
                                    val intent = onCreatePermissionIntent()
                                    if (intent.resolveActivity(context.packageManager) != null) {
                                        context.startActivity(intent)
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Open Settings -> Apps -> NOIR -> Install unknown apps",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = noirColors.echoAccent,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.weight(1.4f)
                            ) {
                                Text("Allow & Install", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is AppUpdateStatus.Installing -> {
                        if (status.sha256Verified) {
                            IntegrityVerifiedBadge()
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.4.dp,
                                color = noirColors.echoAccent
                            )
                            Text(
                                text = "Staging v${status.release.versionName} with Android PackageInstaller...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is AppUpdateStatus.AwaitingUserConfirmation -> {
                        if (status.sha256Verified) {
                            IntegrityVerifiedBadge()
                        }
                        Text(
                            text = "Android is ready to update NOIR to v${status.release.versionName}. " +
                                "Confirm the system installation prompt to apply the update while keeping all your data.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onDismiss(false) },
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Dismiss")
                            }
                            Button(
                                onClick = { launchSystemConfirmation(status.confirmationIntent) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = noirColors.echoAccent,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.weight(1.4f)
                            ) {
                                Text("Confirm Install", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is AppUpdateStatus.Installed -> {
                        Text(
                            text = "NOIR v${status.release.versionName} has been installed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = { onDismiss(false) },
                                shape = CircleShape
                            ) {
                                Text("Done", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is AppUpdateStatus.Error -> {
                        Text(
                            text = status.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = NoirPalette.DangerRed
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onDismiss(false) },
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Close")
                            }
                            Button(
                                onClick = {
                                    when {
                                        status.canRetryInstall -> onRetryInstall()
                                        status.release != null -> onStartUpdate(status.release)
                                        else -> onCheckAgain()
                                    }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = noirColors.echoAccent,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.weight(1.2f)
                            ) {
                                Text("Retry", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is AppUpdateStatus.UpToDate -> {
                        Text(
                            text = "You are already running the latest version: v${status.currentVersion} (Build ${status.currentVersionCode}).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = { onDismiss(false) },
                                shape = CircleShape
                            ) {
                                Text("OK", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    AppUpdateStatus.Idle -> Unit
                }
            }
        }
    }
}

@Composable
private fun IntegrityVerifiedBadge() {
    val noirColors = LocalNoirColors.current
    Surface(
        shape = CircleShape,
        color = noirColors.echoAccentSoft,
        border = BorderStroke(1.dp, noirColors.echoAccentBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = noirColors.echoAccent,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "SHA-256 checksum & signature verified",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = noirColors.echoAccent
            )
        }
    }
}

@Composable
private fun ReleaseVersionHeader(
    installedVersion: String,
    installedVersionCode: Long,
    release: AppReleaseInfo
) {
    val noirColors = LocalNoirColors.current
    val releaseBuildSuffix = release.versionCode?.let { " (Build $it)" }.orEmpty()
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = noirColors.cardElevated,
        border = BorderStroke(1.dp, noirColors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = release.title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Installed: v$installedVersion (Build $installedVersionCode)",
                    style = MaterialTheme.typography.labelSmall,
                    color = noirColors.textMuted
                )
                Text(
                    text = "Release: v${release.versionName}$releaseBuildSuffix",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = noirColors.echoAccent
                )
            }
            if (release.apkSizeBytes > 0L) {
                Surface(
                    shape = CircleShape,
                    color = noirColors.glassPill
                ) {
                    Text(
                        text = formatMegabytes(release.apkSizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReleaseNotesBox(notes: String) {
    val noirColors = LocalNoirColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = noirColors.glassSurface,
        border = BorderStroke(1.dp, noirColors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp, max = 210.dp)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "WHAT'S NEW",
                style = MaterialTheme.typography.labelSmall,
                color = noirColors.textMuted
            )
            Text(
                text = notes,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatMegabytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}

private fun formatProgressBytes(downloaded: Long, total: Long): String {
    return if (total > 0L) {
        "${formatMegabytes(downloaded)} / ${formatMegabytes(total)}"
    } else {
        formatMegabytes(downloaded)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF09090C)
@Composable
private fun NoirUpdateDialogAvailablePreview() {
    NoirTheme {
        NoirUpdateDialog(
            status = AppUpdateStatus.Available(
                AppReleaseInfo(
                    versionName = "1.0.1-alpha01",
                    versionCode = 2L,
                    tagName = "v1.0.1-alpha01",
                    title = "NOIR v1.0.1-alpha01",
                    releaseNotes = "- Added in-app GitHub Releases updater\n- Improved JioSaavn poster caching\n- Fixed queue reorder stability",
                    apkName = "noir-universal-release.apk",
                    apkDownloadUrl = "https://github.com/Tejas-jain1/noir/releases/download/v1.0.1-alpha01/noir-universal-release.apk",
                    apkSizeBytes = 24_600_000L
                )
            ),
            installedVersionName = "1.0.0-alpha01",
            installedVersionCode = 1L,
            onStartUpdate = {},
            onRetryInstall = {},
            onCancelDownload = {},
            onCheckAgain = {},
            onPermissionUpdated = {},
            onCreatePermissionIntent = { Intent() },
            onDismiss = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF09090C)
@Composable
private fun NoirUpdateDialogDownloadingPreview() {
    NoirTheme {
        NoirUpdateDialog(
            status = AppUpdateStatus.Downloading(
                release = AppReleaseInfo(
                    versionName = "1.0.1-alpha01",
                    versionCode = 2L,
                    tagName = "v1.0.1-alpha01",
                    title = "NOIR v1.0.1-alpha01",
                    releaseNotes = "Update notes",
                    apkName = "noir-universal-release.apk",
                    apkDownloadUrl = "https://github.com/Tejas-jain1/noir/releases/download/v1.0.1-alpha01/noir-universal-release.apk",
                    apkSizeBytes = 24_600_000L
                ),
                bytesDownloaded = 15_250_000L,
                totalBytes = 24_600_000L,
                progressFraction = 0.62f
            ),
            installedVersionName = "1.0.0-alpha01",
            installedVersionCode = 1L,
            onStartUpdate = {},
            onRetryInstall = {},
            onCancelDownload = {},
            onCheckAgain = {},
            onPermissionUpdated = {},
            onCreatePermissionIntent = { Intent() },
            onDismiss = {}
        )
    }
}

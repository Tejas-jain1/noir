package com.tejasjain.noir.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tejasjain.noir.BuildConfig
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirChip
import com.tejasjain.noir.core.designsystem.NoirChipRow
import com.tejasjain.noir.core.designsystem.NoirGroupedCard
import com.tejasjain.noir.core.designsystem.NoirGroupedDivider
import com.tejasjain.noir.core.designsystem.NoirPageHeader
import com.tejasjain.noir.core.designsystem.NoirPalette
import com.tejasjain.noir.core.designsystem.NoirSegmentedControl
import com.tejasjain.noir.core.designsystem.NoirSegmentedItem
import com.tejasjain.noir.core.designsystem.NoirSurfaceCard
import com.tejasjain.noir.domain.model.AppUpdateStatus
import com.tejasjain.noir.domain.model.AuthState
import com.tejasjain.noir.domain.model.NoirThemeMode
import kotlin.math.abs

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenRecent: () -> Unit,
    bottomContentPadding: Dp = 120.dp,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.rescanLocalLibrary()
    }

    val q = searchQuery.trim().lowercase()
    fun matches(vararg keywords: String): Boolean = q.isEmpty() || keywords.any { it.contains(q) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 14.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NoirChip(
                    label = "Back",
                    selected = false,
                    leadingIcon = Icons.Rounded.ChevronLeft,
                    onClick = onBack
                )
                NoirPageHeader(
                    eyebrow = "Preferences",
                    title = "Settings"
                )
            }
        }

        // Searchable Settings Pill
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search settings...", color = noirColors.textMuted) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = noirColors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = noirColors.glassPill,
                    unfocusedContainerColor = noirColors.glassPill,
                    focusedBorderColor = noirColors.borderMedium,
                    unfocusedBorderColor = noirColors.borderSubtle
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (!uiState.statusMessage.isNullOrBlank()) {
            item {
                NoirSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    highlighted = true
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = uiState.statusMessage ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = noirColors.echoAccent,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = viewModel::clearStatusMessage, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // 1. Account & Profile (Supabase)
        if (matches("account", "profile", "supabase", "sign in", "sign out", "cloud")) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ACCOUNT & PROFILE",
                        style = MaterialTheme.typography.labelMedium,
                        color = noirColors.textMuted,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    NoirGroupedCard {
                        when (val auth = uiState.authState) {
                            AuthState.Unconfigured -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(noirColors.cardElevated)
                                            .border(1.dp, noirColors.borderMedium, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Person, contentDescription = null, tint = noirColors.textMuted)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Local Listener",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "Supabase credentials not configured in local.properties. Room & DataStore storage remain active.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = noirColors.textMuted
                                        )
                                    }
                                }
                            }
                            is AuthState.SignedIn -> {
                                val initial = (auth.displayName ?: auth.email ?: "U").first().uppercaseChar()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = initial.toString(),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = auth.displayName ?: auth.email?.substringBefore("@") ?: "Listener",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = auth.email ?: auth.userId,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = noirColors.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = noirColors.echoAccentSoft
                                    ) {
                                        Text(
                                            text = "SYNCED",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = noirColors.echoAccent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                NoirGroupedDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !uiState.isAuthBusy, onClick = viewModel::signOut)
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = null,
                                        tint = NoirPalette.DangerRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Sign Out",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = NoirPalette.DangerRed
                                    )
                                }
                            }
                            AuthState.SignedOut -> {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Sign in to sync your NOIR profile",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    OutlinedTextField(
                                        value = email,
                                        onValueChange = { email = it },
                                        label = { Text("Email") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = password,
                                        onValueChange = { password = it },
                                        label = { Text("Password") },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            onClick = { viewModel.signIn(email, password) },
                                            enabled = !uiState.isAuthBusy && email.isNotBlank() && password.length >= 6,
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            )
                                        ) {
                                            Text("Sign In", fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.signUp(email, password, email.substringBefore("@")) },
                                            enabled = !uiState.isAuthBusy && email.isNotBlank() && password.length >= 6,
                                            shape = CircleShape
                                        ) {
                                            Text("Sign Up")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Appearance Theme Group
        if (matches("appearance", "theme", "dark", "light", "oled", "black", "glass")) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "APPEARANCE",
                        style = MaterialTheme.typography.labelMedium,
                        color = noirColors.textMuted,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    NoirGroupedCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NoirSegmentedControl(
                                items = listOf(
                                    NoirSegmentedItem(NoirThemeMode.DARK, "Dark", Icons.Rounded.DarkMode),
                                    NoirSegmentedItem(NoirThemeMode.LIGHT, "Light", Icons.Rounded.LightMode),
                                    NoirSegmentedItem(NoirThemeMode.SYSTEM, "System", Icons.Rounded.PhoneAndroid)
                                ),
                                selected = uiState.preferences.themeMode,
                                onSelect = viewModel::setThemeMode
                            )
                        }

                        NoirGroupedDivider()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pure Black OLED",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Use #000000 canvas in dark mode",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = noirColors.textMuted
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = uiState.preferences.pureBlackBackground,
                                onCheckedChange = viewModel::setPureBlack
                            )
                        }
                    }
                }
            }
        }

        // 3. Audio, Playback & Insights Group
        if (matches("audio", "playback", "autoplay", "speed", "scan", "library", "insights", "history", "recent")) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "AUDIO & PLAYBACK",
                        style = MaterialTheme.typography.labelMedium,
                        color = noirColors.textMuted,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    NoirGroupedCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = noirColors.echoAccent,
                                    modifier = Modifier.size(19.dp)
                                )
                                Column {
                                    Text(
                                        text = "Continuous Autoplay",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "Keep playing through queued tracks",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = noirColors.textMuted
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = uiState.preferences.autoplayEnabled,
                                onCheckedChange = viewModel::setAutoplay
                            )
                        }

                        NoirGroupedDivider()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Playback Speed",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            NoirChipRow {
                                listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { speed ->
                                    NoirChip(
                                        label = "${speed}x",
                                        selected = abs(uiState.preferences.playbackSpeed - speed) < 0.05f,
                                        onClick = { viewModel.setPlaybackSpeed(speed) }
                                    )
                                }
                            }
                        }

                        NoirGroupedDivider()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        audioPermission
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        viewModel.rescanLocalLibrary()
                                    } else {
                                        audioPermissionLauncher.launch(audioPermission)
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 15.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Rescan Device Audio",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "Refresh MediaStore & local track metadata",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = noirColors.textMuted
                                    )
                                }
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = noirColors.textMuted)
                        }

                        NoirGroupedDivider()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenRecent)
                                .padding(horizontal = 16.dp, vertical = 15.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BarChart,
                                    contentDescription = null,
                                    tint = noirColors.echoAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Listening Insights & History",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "View recently played tracks and listening stats",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = noirColors.textMuted
                                    )
                                }
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = noirColors.textMuted)
                        }
                    }
                }
            }
        }

        // 4. App Updates (GitHub Releases)
        if (matches("update", "version", "release", "github", "apk", "upgrade")) {
            item {
                val updateStatus = uiState.updateStatus
                val isBusy = updateStatus is AppUpdateStatus.Checking ||
                    updateStatus is AppUpdateStatus.Downloading ||
                    updateStatus is AppUpdateStatus.Installing
                val canOpenDialog = updateStatus is AppUpdateStatus.Available ||
                    updateStatus is AppUpdateStatus.Downloading ||
                    updateStatus is AppUpdateStatus.NeedsInstallPermission ||
                    updateStatus is AppUpdateStatus.AwaitingUserConfirmation ||
                    updateStatus is AppUpdateStatus.Error

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "APP UPDATES",
                        style = MaterialTheme.typography.labelMedium,
                        color = noirColors.textMuted,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    NoirGroupedCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "NOIR v${uiState.installedVersionName} (Build ${uiState.installedVersionCode})",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Source: GitHub Releases (${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = noirColors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (updateStatus is AppUpdateStatus.Available) {
                                Surface(
                                    shape = CircleShape,
                                    color = noirColors.echoAccentSoft
                                ) {
                                    val codeTag = updateStatus.release.versionCode?.let { " • B$it" } ?: ""
                                    Text(
                                        text = "v${updateStatus.release.versionName}$codeTag",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = noirColors.echoAccent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        NoirGroupedDivider()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isBusy || canOpenDialog) {
                                    if (canOpenDialog) {
                                        viewModel.openUpdateDialog()
                                    } else {
                                        viewModel.checkForUpdates()
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 15.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (updateStatus is AppUpdateStatus.Checking) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = noirColors.echoAccent
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.SystemUpdate,
                                        contentDescription = null,
                                        tint = if (canOpenDialog) noirColors.echoAccent else MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = when (updateStatus) {
                                            is AppUpdateStatus.Available -> "Download Update (v${updateStatus.release.versionName})"
                                            is AppUpdateStatus.Downloading -> "Downloading v${updateStatus.release.versionName}..."
                                            is AppUpdateStatus.NeedsInstallPermission -> "Grant Install Permission"
                                            is AppUpdateStatus.AwaitingUserConfirmation -> "Confirm Pending Update"
                                            is AppUpdateStatus.Checking -> "Checking GitHub Releases..."
                                            else -> "Check for Updates"
                                        },
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (canOpenDialog) noirColors.echoAccent else MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = when (updateStatus) {
                                            is AppUpdateStatus.UpToDate -> "You're on the latest version (v${updateStatus.currentVersion}, Build ${updateStatus.currentVersionCode})."
                                            is AppUpdateStatus.Available -> "Tap to view release notes and download."
                                            is AppUpdateStatus.Downloading -> {
                                                val pct = updateStatus.progressFraction?.let { "${(it * 100).toInt()}%" } ?: "In progress"
                                                "Download $pct • Tap to view progress"
                                            }
                                            is AppUpdateStatus.NeedsInstallPermission -> "Tap to allow app installs and continue."
                                            is AppUpdateStatus.AwaitingUserConfirmation -> "Tap to open the Android installer confirmation."
                                            is AppUpdateStatus.Installed -> "Updated to v${updateStatus.release.versionName}."
                                            is AppUpdateStatus.Error -> updateStatus.message
                                            is AppUpdateStatus.Checking -> "Querying latest release from GitHub..."
                                            is AppUpdateStatus.Installing -> "Preparing PackageInstaller session..."
                                            AppUpdateStatus.Idle -> "Checks GitHub Releases & updates in place"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (updateStatus is AppUpdateStatus.Error) NoirPalette.DangerRed else noirColors.textMuted
                                    )
                                }
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = noirColors.textMuted)
                        }
                    }
                }
            }
        }
    }
}

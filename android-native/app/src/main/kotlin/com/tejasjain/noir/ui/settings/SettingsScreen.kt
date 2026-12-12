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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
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
import com.tejasjain.noir.domain.model.AiProviderOption
import com.tejasjain.noir.domain.model.AppUpdateStatus
import com.tejasjain.noir.domain.model.AudioQualityTier
import com.tejasjain.noir.domain.model.AuthState
import com.tejasjain.noir.domain.model.LyricAnimationStyle
import com.tejasjain.noir.domain.model.NoirThemeMode
import com.tejasjain.noir.domain.model.ReverbPreset
import kotlin.math.abs

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenRecent: () -> Unit,
    onOpenAudioLab: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenInterests: () -> Unit = {},
    bottomContentPadding: Dp = 120.dp,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current
    val prefs = uiState.preferences

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }

    var extUrlInput by remember(prefs.customExtensionUrl) { mutableStateOf(prefs.customExtensionUrl) }
    var selectedAiProvider by remember(prefs.aiProvider) { mutableStateOf(prefs.aiProvider) }
    var aiKeyInput by remember(prefs.aiApiKey) { mutableStateOf(prefs.aiApiKey) }
    var aiBaseUrlInput by remember(prefs.aiBaseUrl) { mutableStateOf(prefs.aiBaseUrl) }
    var aiModelInput by remember(prefs.aiModel) { mutableStateOf(prefs.aiModel) }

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
                    eyebrow = "Preferences & Echo Engine",
                    title = "Settings"
                )
            }
        }

        // Searchable Settings Pill
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search EQ, offline, lyrics, AI, theme...", color = noirColors.textMuted) },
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
                SettingsGroupHeader("ACCOUNT & PROFILE")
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
                                Surface(shape = CircleShape, color = noirColors.echoAccentSoft) {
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

        // 2. Audio Lab & DSP Engine
        if (matches("audio", "eq", "equalizer", "dsp", "reverb", "8d", "spatial", "crossfade", "silence", "normalization", "bluetooth", "mute", "speed", "pitch")) {
            item {
                SettingsGroupHeader("AUDIO LAB & DSP")
                NoirGroupedCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenAudioLab)
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = noirColors.echoAccent, modifier = Modifier.size(20.dp))
                            Column {
                                Text("Open Audio Lab & 10-Band EQ", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    text = "EQ (${if (prefs.equalizerEnabled) prefs.eqPresetId else "Off"}), Stereo Width, Radar & Telemetry",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = noirColors.textMuted
                                )
                            }
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = noirColors.textMuted)
                    }

                    NoirGroupedDivider()
                    SettingsSwitchRow("Spatial 8D Orbit Audio", "Binaural rotating soundstage", prefs.spatial8dEnabled, viewModel::setSpatial8d)
                    NoirGroupedDivider()

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Acoustic Reverb Room", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                        NoirChipRow {
                            ReverbPreset.entries.forEach { preset ->
                                NoirChip(
                                    label = preset.label,
                                    selected = prefs.reverbPreset == preset,
                                    onClick = { viewModel.setReverbPreset(preset) }
                                )
                            }
                        }
                    }

                    NoirGroupedDivider()

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Equal-Power Crossfade", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                            Text(if (prefs.crossfadeSeconds == 0) "Off" else "${prefs.crossfadeSeconds}s", style = MaterialTheme.typography.labelMedium, color = noirColors.echoAccent)
                        }
                        Slider(
                            value = prefs.crossfadeSeconds.toFloat(),
                            onValueChange = { viewModel.setCrossfadeSeconds(it.toInt()) },
                            valueRange = 0f..10f,
                            steps = 9
                        )
                    }

                    NoirGroupedDivider()
                    SettingsSwitchRow("Skip Silence", "Jump past silent gaps automatically", prefs.skipSilenceEnabled, viewModel::setSkipSilence)
                    NoirGroupedDivider()
                    SettingsSwitchRow("Volume Normalization", "Consistent loudness with soft limiter", prefs.volumeNormalization, viewModel::setVolumeNormalization)
                    NoirGroupedDivider()
                    SettingsSwitchRow("Pause on Mute", "Pause playback when volume hits zero", prefs.pauseOnMute, viewModel::setPauseOnMute)
                    NoirGroupedDivider()
                    SettingsSwitchRow("Resume on Bluetooth", "Auto-resume when headset reconnects", prefs.resumeOnBluetooth, viewModel::setResumeOnBluetooth)
                    NoirGroupedDivider()
                    SettingsSwitchRow("Continuous Autoplay", "Echo Brain seamless queue continuation", prefs.autoplayEnabled, viewModel::setAutoplay)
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
                            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Playback Speed", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                        }
                        NoirChipRow {
                            listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { speed ->
                                NoirChip(
                                    label = "${speed}x",
                                    selected = abs(prefs.playbackSpeed - speed) < 0.05f,
                                    onClick = { viewModel.setPlaybackSpeed(speed) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Streaming, Offline Vault & Extensions
        if (matches("streaming", "quality", "bitrate", "offline", "download", "wifi", "data saver", "extension", "lossless", "flac")) {
            item {
                SettingsGroupHeader("STREAMING, OFFLINE & EXTENSIONS")
                NoirGroupedCard {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Streaming Audio Quality", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                        NoirChipRow {
                            AudioQualityTier.entries.forEach { tier ->
                                NoirChip(
                                    label = tier.label,
                                    selected = prefs.audioQuality == tier,
                                    onClick = { viewModel.setAudioQuality(tier) }
                                )
                            }
                        }
                    }

                    NoirGroupedDivider()
                    SettingsSwitchRow("Data Saver Mode", "Force 96 kbps bandwidth-friendly streams", prefs.dataSaverMode, viewModel::setDataSaverMode)
                    NoirGroupedDivider()
                    SettingsSwitchRow("Auto-Download Liked Songs", "Save favorite tracks offline automatically", prefs.autoDownloadOnLike, viewModel::setAutoDownloadOnLike)
                    NoirGroupedDivider()
                    SettingsSwitchRow("Wi-Fi Only Downloads", "Pause offline transfers on cellular data", prefs.wifiOnlyDownloads, viewModel::setWifiOnlyDownloads)
                    NoirGroupedDivider()

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Auto-Download Cache Cap", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                        NoirChipRow {
                            listOf(25, 50, 100, 200).forEach { cap ->
                                NoirChip(
                                    label = "$cap tracks",
                                    selected = prefs.autoDownloadCap == cap,
                                    onClick = { viewModel.setAutoDownloadCap(cap) }
                                )
                            }
                        }
                    }

                    NoirGroupedDivider()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = noirColors.echoAccent, modifier = Modifier.size(19.dp))
                            Column {
                                Text("Offline Storage (${uiState.offlineTrackCount} tracks)", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                                Text(formatBytes(uiState.offlineStorageBytes), style = MaterialTheme.typography.bodyMedium, color = noirColors.textMuted)
                            }
                        }
                        if (uiState.offlineTrackCount > 0) {
                            OutlinedButton(onClick = viewModel::clearOfflineDownloads, shape = CircleShape) {
                                Text("Clear")
                            }
                        }
                    }

                    NoirGroupedDivider()

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Extension, contentDescription = null, tint = noirColors.echoAccent, modifier = Modifier.size(18.dp))
                            Text("Echo Extension Audio Source", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                        }
                        OutlinedTextField(
                            value = extUrlInput,
                            onValueChange = { extUrlInput = it },
                            label = { Text("Extension Base URL (https://...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Prefer Extension Lossless Streams", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = prefs.preferExtensionAudio, onCheckedChange = viewModel::setPreferExtensionAudio)
                        }
                        Button(
                            onClick = { viewModel.saveAndTestExtension(extUrlInput, prefs.preferExtensionAudio) },
                            enabled = !uiState.isTestingExtension,
                            shape = CircleShape
                        ) {
                            if (uiState.isTestingExtension) {
                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Text("Test & Save Extension", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 4. Lyrics & AI Provider
        if (matches("lyrics", "karaoke", "translate", "translation", "ai", "openrouter", "openai", "gpt", "claude", "playlist")) {
            item {
                SettingsGroupHeader("LYRICS & AI CURATOR")
                NoirGroupedCard {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = noirColors.echoAccent, modifier = Modifier.size(18.dp))
                            Text("Lyric Animation Style", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                        }
                        NoirChipRow {
                            LyricAnimationStyle.entries.forEach { style ->
                                NoirChip(
                                    label = style.label,
                                    selected = prefs.lyricAnimationStyle == style,
                                    onClick = { viewModel.setLyricAnimationStyle(style) }
                                )
                            }
                        }
                    }

                    NoirGroupedDivider()

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Lyric Font Scale", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                            Text("${String.format(java.util.Locale.US, "%.2fx", prefs.lyricFontScale)}", style = MaterialTheme.typography.labelMedium, color = noirColors.echoAccent)
                        }
                        Slider(
                            value = prefs.lyricFontScale,
                            onValueChange = viewModel::setLyricFontScale,
                            valueRange = 0.8f..1.4f
                        )
                    }

                    NoirGroupedDivider()
                    SettingsSwitchRow(
                        title = "Auto-Translate Lyrics",
                        subtitle = "Show translated lyric line underneath",
                        checked = prefs.lyricsTranslationEnabled,
                        onCheckedChange = { viewModel.setLyricsTranslation(it, prefs.lyricsTargetLanguage) }
                    )
                    NoirGroupedDivider()

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Translation Language", style = MaterialTheme.typography.bodyMedium, color = noirColors.textMuted)
                        NoirChipRow {
                            listOf("en" to "English", "hi" to "Hindi", "es" to "Spanish", "fr" to "French", "ja" to "Japanese", "ko" to "Korean").forEach { (code, name) ->
                                NoirChip(
                                    label = name,
                                    selected = prefs.lyricsTargetLanguage == code,
                                    onClick = { viewModel.setLyricsTranslation(prefs.lyricsTranslationEnabled, code) }
                                )
                            }
                        }
                    }

                    NoirGroupedDivider()

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = noirColors.echoAccent, modifier = Modifier.size(18.dp))
                            Text("AI Provider (Playlist Curator & Lyrics)", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                        }
                        NoirChipRow {
                            AiProviderOption.entries.forEach { opt ->
                                NoirChip(
                                    label = opt.label,
                                    selected = selectedAiProvider == opt,
                                    onClick = {
                                        selectedAiProvider = opt
                                        if (aiBaseUrlInput.isBlank() && opt.defaultBaseUrl.isNotBlank()) {
                                            aiBaseUrlInput = opt.defaultBaseUrl
                                        }
                                        if (aiModelInput.isBlank() && opt.defaultModel.isNotBlank()) {
                                            aiModelInput = opt.defaultModel
                                        }
                                    }
                                )
                            }
                        }
                        if (selectedAiProvider != AiProviderOption.FREE_TRANSLATE) {
                            OutlinedTextField(
                                value = aiKeyInput,
                                onValueChange = { aiKeyInput = it },
                                label = { Text("API Key") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (selectedAiProvider == AiProviderOption.CUSTOM_OPENAI) {
                                OutlinedTextField(
                                    value = aiBaseUrlInput,
                                    onValueChange = { aiBaseUrlInput = it },
                                    label = { Text("Endpoint URL") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            OutlinedTextField(
                                value = aiModelInput,
                                onValueChange = { aiModelInput = it },
                                label = { Text("Model ID (${selectedAiProvider.defaultModel})") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Button(
                            onClick = {
                                viewModel.saveAiConfiguration(
                                    selectedAiProvider,
                                    aiKeyInput,
                                    aiBaseUrlInput,
                                    aiModelInput
                                )
                            },
                            shape = CircleShape
                        ) {
                            Text("Save AI Settings", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 5. Visuals, Crazy Animations & Display
        if (matches("appearance", "theme", "dark", "light", "oled", "black", "aurora", "beat", "squiggly", "vinyl", "circular", "refresh", "120hz", "density", "animation", "visual")) {
            item {
                SettingsGroupHeader("APPEARANCE & CRAZY ANIMATIONS")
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
                            selected = prefs.themeMode,
                            onSelect = viewModel::setThemeMode
                        )
                    }
                    NoirGroupedDivider()
                    SettingsSwitchRow("Pure Black OLED", "Use #000000 canvas in dark mode", prefs.pureBlackBackground, viewModel::setPureBlack)
                    NoirGroupedDivider()
                    SettingsSwitchRow("Beat-Reactive Aurora Lighting", "Dynamic glowing orbs synced to audio bass & treble", prefs.beatReactiveLighting) {
                        viewModel.updateVisuals(beatReactiveLighting = it)
                    }
                    NoirGroupedDivider()
                    SettingsSwitchRow("Squiggly Scrubber Waveform", "Animated wave seekbar during playback", prefs.squigglySliderEnabled) {
                        viewModel.updateVisuals(squigglySliderEnabled = it)
                    }
                    NoirGroupedDivider()
                    SettingsSwitchRow("Canvas Spectrum Visualizer", "Real-time FFT equalizer bars in Now Playing", prefs.canvasVisualsEnabled) {
                        viewModel.updateVisuals(canvasVisualsEnabled = it)
                    }
                    NoirGroupedDivider()
                    SettingsSwitchRow("Circular Vinyl Disc", "Spinning vinyl artwork in Now Playing", prefs.cropCircularArtwork) {
                        viewModel.updateVisuals(cropCircularArtwork = it)
                    }
                    NoirGroupedDivider()
                    SettingsSwitchRow("Lyric-First Player Mode", "Replace artwork box with synced lyrics", prefs.hidePlayerThumbnail) {
                        viewModel.updateVisuals(hidePlayerThumbnail = it)
                    }
                    NoirGroupedDivider()
                    SettingsSwitchRow("High Refresh Rate (120Hz)", "Request peak display refresh rate for animations", prefs.highRefreshRate) {
                        viewModel.updateVisuals(highRefreshRate = it)
                    }
                    NoirGroupedDivider()
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("UI Density Scale", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                        NoirChipRow {
                            listOf(0.9f to "Compact", 1.0f to "Default", 1.1f to "Cozy").forEach { (scale, label) ->
                                NoirChip(
                                    label = label,
                                    selected = abs(prefs.uiDensityScale - scale) < 0.03f,
                                    onClick = { viewModel.updateVisuals(uiDensityScale = scale) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Personalization, Insights & Library
        if (matches("echo brain", "stats", "wrapped", "interests", "taste", "exclusions", "scan", "local", "history", "recent", "library")) {
            item {
                SettingsGroupHeader("PERSONALIZATION, STATS & LIBRARY")
                NoirGroupedCard {
                    SettingsSwitchRow("Echo Brain Smart Queue", "Automatically extend queue with matching tracks", prefs.echoBrainEnabled) {
                        viewModel.updateVisuals(echoBrainEnabled = it)
                    }
                    NoirGroupedDivider()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenStats)
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Rounded.BarChart, contentDescription = null, tint = noirColors.echoAccent, modifier = Modifier.size(18.dp))
                            Column {
                                Text("Listening Stats & NOIR Wrapped", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                                Text("Timeframes, vibe archetype, top artists & receipt", style = MaterialTheme.typography.bodyMedium, color = noirColors.textMuted)
                            }
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = noirColors.textMuted)
                    }

                    NoirGroupedDivider()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenInterests)
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Column {
                                Text("Tune Music Taste DNA", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                                Text(
                                    text = if (prefs.favoriteGenres.isEmpty()) "Pick favorite genres & vibes" else prefs.favoriteGenres.joinToString(", "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = noirColors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = noirColors.textMuted)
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Column {
                                Text("Rescan Device Audio", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                                Text("Refresh MediaStore & local track metadata", style = MaterialTheme.typography.bodyMedium, color = noirColors.textMuted)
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Rounded.BarChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Column {
                                Text("Recently Played History", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                                Text("Browse recent track rotation", style = MaterialTheme.typography.bodyMedium, color = noirColors.textMuted)
                            }
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = noirColors.textMuted)
                    }

                    if (uiState.exclusions.isNotEmpty()) {
                        NoirGroupedDivider()
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Excluded from Mixes (${uiState.exclusions.size})", style = MaterialTheme.typography.bodyMedium, color = noirColors.textMuted)
                            uiState.exclusions.forEach { excl ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(excl.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(excl.artist, style = MaterialTheme.typography.labelSmall, color = noirColors.textMuted, maxLines = 1)
                                    }
                                    IconButton(onClick = { viewModel.removeExclusion(excl.trackKey) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Restore track", modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. App Updates (GitHub Releases)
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

                SettingsGroupHeader("APP UPDATES")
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
                            Surface(shape = CircleShape, color = noirColors.echoAccentSoft) {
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

@Composable
private fun SettingsGroupHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = LocalNoirColors.current.textMuted,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = LocalNoirColors.current.textMuted
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB cached"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(java.util.Locale.US, "%.2f GB cached", mb / 1024.0)
    } else {
        String.format(java.util.Locale.US, "%.1f MB cached", mb)
    }
}

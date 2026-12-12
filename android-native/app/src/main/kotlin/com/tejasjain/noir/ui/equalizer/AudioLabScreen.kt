package com.tejasjain.noir.ui.equalizer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.core.designsystem.AudioSpectrumVisualizer
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirCircleButton
import com.tejasjain.noir.domain.model.ReverbPreset
import com.tejasjain.noir.domain.model.UserPreferences
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.playback.AudioPipelineInfo
import com.tejasjain.noir.playback.AudioPipelineTelemetry
import com.tejasjain.noir.playback.BeatAnalyzerEngine
import com.tejasjain.noir.playback.BeatSnapshot
import com.tejasjain.noir.playback.OutputDeviceType
import com.tejasjain.noir.playback.PlayerController
import com.tejasjain.noir.playback.SleepTimerState
import com.tejasjain.noir.playback.dsp.AudioDspController
import com.tejasjain.noir.playback.dsp.CustomEqProfile
import com.tejasjain.noir.playback.dsp.EqPreset
import com.tejasjain.noir.playback.dsp.EqPresets
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AudioLabViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val audioDspController: AudioDspController,
    private val telemetry: AudioPipelineTelemetry,
    private val beatAnalyzerEngine: BeatAnalyzerEngine,
    private val playerController: PlayerController
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UserPreferences())

    val customProfiles: StateFlow<List<CustomEqProfile>> = audioDspController.savedProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val pipelineInfo: StateFlow<AudioPipelineInfo> = telemetry.info

    val beatSnapshot: StateFlow<BeatSnapshot> = beatAnalyzerEngine.snapshot

    val sleepTimer: StateFlow<SleepTimerState> = playerController.playbackState
        .map { it.sleepTimer }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), SleepTimerState())

    fun computeCurveDb(frequencies: List<Double>): List<Float> =
        audioDspController.computeResponseCurveDb(frequencies)

    fun setEqualizerEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setEqualizerEnabled(enabled) }
    }

    fun selectPreset(preset: EqPreset) {
        viewModelScope.launch {
            preferencesRepository.setEqualizerEnabled(true)
            preferencesRepository.setEqProfile(preset.id, preset.bandGainsDb, preset.preampDb)
        }
    }

    fun selectCustomProfile(profile: CustomEqProfile) {
        viewModelScope.launch {
            preferencesRepository.setEqualizerEnabled(true)
            preferencesRepository.setEqProfile(profile.id, profile.bandGainsDb, profile.preampDb)
        }
    }

    fun updateBandGain(index: Int, gainDb: Float) {
        val current = preferences.value
        val updated = current.eqBandGainsDb.toMutableList()
        while (updated.size < 10) updated.add(0f)
        updated[index] = gainDb.coerceIn(-12f, 12f)
        viewModelScope.launch {
            preferencesRepository.setEqualizerEnabled(true)
            preferencesRepository.setEqProfile("custom", updated, current.eqPreampDb)
        }
    }

    fun applyRadarBassMidTreble(bass: Float, mid: Float, treble: Float) {
        val gains = listOf(
            bass * 0.9f, bass, bass * 0.7f,
            mid * 0.6f, mid, mid * 0.8f,
            treble * 0.6f, treble * 0.85f, treble, treble * 0.95f
        ).map { it.coerceIn(-12f, 12f) }
        val current = preferences.value
        viewModelScope.launch {
            preferencesRepository.setEqualizerEnabled(true)
            preferencesRepository.setEqProfile("radar", gains, current.eqPreampDb)
        }
    }

    fun setPreampDb(preampDb: Float) {
        val current = preferences.value
        viewModelScope.launch {
            preferencesRepository.setEqProfile(current.eqPresetId, current.eqBandGainsDb, preampDb)
        }
    }

    fun saveCustomProfile(name: String) {
        val p = preferences.value
        viewModelScope.launch {
            audioDspController.saveCustomProfile(name, p.eqBandGainsDb, p.eqPreampDb)
        }
    }

    fun deleteCustomProfile(id: String) {
        viewModelScope.launch { audioDspController.deleteCustomProfile(id) }
    }

    fun setStereoWidth(width: Float) {
        viewModelScope.launch { preferencesRepository.setStereoWidth(width) }
    }

    fun setReverbPreset(preset: ReverbPreset) {
        viewModelScope.launch { preferencesRepository.setReverbPreset(preset) }
    }

    fun setSpatial8dEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSpatial8dEnabled(enabled) }
    }

    fun setBassBoostStrength(strength: Int) {
        viewModelScope.launch { preferencesRepository.setBassBoostStrength(strength) }
    }

    fun setVolumeNormalization(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setVolumeNormalization(enabled) }
    }

    fun setSkipSilence(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSkipSilenceEnabled(enabled) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setCrossfadeSeconds(seconds) }
    }

    fun setPlaybackSpeed(speed: Float) {
        playerController.setPlaybackSpeed(speed)
        viewModelScope.launch { preferencesRepository.setPlaybackSpeed(speed) }
    }

    fun setPlaybackPitch(pitch: Float) {
        playerController.setPlaybackPitch(pitch)
        viewModelScope.launch { preferencesRepository.setPlaybackPitch(pitch) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        when {
            minutes < 0 -> playerController.startSleepTimerEndOfTrack()
            minutes == 0 -> playerController.cancelSleepTimer()
            else -> playerController.startSleepTimer(minutes)
        }
    }
}

@Composable
fun AudioLabScreen(
    onBack: () -> Unit,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 32.dp,
    viewModel: AudioLabViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val customProfiles by viewModel.customProfiles.collectAsStateWithLifecycle()
    val pipeline by viewModel.pipelineInfo.collectAsStateWithLifecycle()
    val beat by viewModel.beatSnapshot.collectAsStateWithLifecycle()
    val sleepTimer by viewModel.sleepTimer.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current
    var showSaveDialog by remember { mutableStateOf(false) }

    val curveFrequencies = remember {
        List(48) { idx ->
            val t = idx / 47.0
            25.0 * (20000.0 / 25.0).pow(t)
        }
    }
    val curveDb = remember(prefs.equalizerEnabled, prefs.eqBandGainsDb, prefs.eqPreampDb, prefs.bassBoostStrength) {
        viewModel.computeCurveDb(curveFrequencies)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NoirCircleButton(onClick = onBack, contentDescription = "Back") {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    }
                    Column {
                        Text(
                            text = "Audio Lab & DSP",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold)
                        )
                        Text(
                            text = "10-Band Biquad EQ • Spatial 8D • Crossfade",
                            style = MaterialTheme.typography.labelMedium,
                            color = noirColors.textMuted
                        )
                    }
                }
                Switch(
                    checked = prefs.equalizerEnabled,
                    onCheckedChange = viewModel::setEqualizerEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = noirColors.echoAccent
                    )
                )
            }
        }

        // Hardware Pipeline Telemetry Card + Live Spectrum
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = noirColors.cardSurface,
                border = BorderStroke(1.dp, noirColors.borderMedium)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(noirColors.echoAccentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when (pipeline.deviceType) {
                                        OutputDeviceType.USB_DAC -> Icons.Rounded.Usb
                                        OutputDeviceType.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                                        OutputDeviceType.WIRED_HEADSET -> Icons.Rounded.Headphones
                                        OutputDeviceType.SPEAKER -> Icons.Rounded.Speaker
                                    },
                                    contentDescription = null,
                                    tint = noirColors.echoAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = pipeline.deviceName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${pipeline.deviceType.label} • ${pipeline.sampleRateHz / 1000.0} kHz • ${pipeline.codecLabel} ${pipeline.bitrateKbps} kbps",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = noirColors.textMuted
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (pipeline.isDspProcessing) noirColors.echoAccentSoft else noirColors.glassPill,
                            border = BorderStroke(
                                1.dp,
                                if (pipeline.isDspProcessing) noirColors.echoAccentBorder else noirColors.borderSubtle
                            )
                        ) {
                            Text(
                                text = if (pipeline.isHiRes) "HI-RES DSP" else "32-BIT PCM",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (pipeline.isDspProcessing) noirColors.echoAccent else noirColors.textMuted
                            )
                        }
                    }

                    AudioSpectrumVisualizer(
                        bars = beat.spectrumBars,
                        primaryColor = noirColors.echoAccent,
                        secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        mirrored = true
                    )
                }
            }
        }

        // Live Frequency Response Curve
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = noirColors.cardSurface,
                border = BorderStroke(1.dp, noirColors.borderMedium)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Frequency Response Curve",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        TextButton(onClick = { showSaveDialog = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save Curve")
                        }
                    }

                    FrequencyResponseCanvas(
                        curveDb = curveDb,
                        accentColor = noirColors.echoAccent,
                        gridColor = noirColors.borderSubtle,
                        enabled = prefs.equalizerEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("31Hz", "125Hz", "500Hz", "2kHz", "8kHz", "16kHz").forEach { lbl ->
                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = noirColors.textMuted)
                        }
                    }
                }
            }
        }

        // Presets Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Sound Signatures & Presets",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EqPresets.BUILT_IN.forEach { preset ->
                        val selected = prefs.eqPresetId == preset.id && prefs.equalizerEnabled
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectPreset(preset) },
                            label = { Text(preset.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = noirColors.echoAccentSoft,
                                selectedLabelColor = noirColors.echoAccent
                            )
                        )
                    }
                    customProfiles.forEach { custom ->
                        val selected = prefs.eqPresetId == custom.id && prefs.equalizerEnabled
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectCustomProfile(custom) },
                            label = { Text(custom.name) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete preset",
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { viewModel.deleteCustomProfile(custom.id) }
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = noirColors.echoAccentSoft,
                                selectedLabelColor = noirColors.echoAccent
                            )
                        )
                    }
                }
            }
        }

        // Circular Bass / Mid / Treble Radar Control (Echo-Music signature!)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = noirColors.cardSurface,
                border = BorderStroke(1.dp, noirColors.borderMedium)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Touch Vector Radar (Bass • Mid • Treble)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Drag inside the radar to sculpt tonal balance dynamically",
                        style = MaterialTheme.typography.labelSmall,
                        color = noirColors.textMuted
                    )
                    CircularEqRadar(
                        gains = prefs.eqBandGainsDb,
                        accentColor = noirColors.echoAccent,
                        trackColor = noirColors.borderMedium,
                        onSculpt = viewModel::applyRadarBassMidTreble,
                        modifier = Modifier.size(210.dp)
                    )
                }
            }
        }

        // 10-Band EQ Band Sliders + Preamp
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = noirColors.cardSurface,
                border = BorderStroke(1.dp, noirColors.borderMedium)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "10-Band ISO Parametric Sliders",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Preamp", style = MaterialTheme.typography.labelMedium, color = noirColors.textMuted)
                        Text(
                            text = "%+.1f dB".format(prefs.eqPreampDb),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = noirColors.echoAccent
                        )
                    }
                    Slider(
                        value = prefs.eqPreampDb,
                        onValueChange = viewModel::setPreampDb,
                        valueRange = -12f..12f,
                        colors = SliderDefaults.colors(
                            thumbColor = noirColors.echoAccent,
                            activeTrackColor = noirColors.echoAccent
                        )
                    )

                    val labels = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
                    EqPresets.ISO_10_FREQUENCIES.forEachIndexed { idx, _ ->
                        val gain = prefs.eqBandGainsDb.getOrElse(idx) { 0f }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = labels[idx],
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.width(34.dp)
                            )
                            Slider(
                                value = gain,
                                onValueChange = { viewModel.updateBandGain(idx, it) },
                                valueRange = -12f..12f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = if (prefs.equalizerEnabled) noirColors.echoAccent else noirColors.textMuted,
                                    activeTrackColor = if (prefs.equalizerEnabled) noirColors.echoAccent else noirColors.textMuted
                                )
                            )
                            Text(
                                text = "%+.1f".format(gain),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.width(38.dp),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }
            }
        }

        // Spatial 8D, Stereo Widener, Reverb & Bass Boost
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = noirColors.cardSurface,
                border = BorderStroke(1.dp, noirColors.borderMedium)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.SurroundSound, contentDescription = null, tint = noirColors.echoAccent)
                        Text(
                            text = "Spatial & Acoustic Engine",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("8D Spatial Panning", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text("360° rotating headphone soundstage", style = MaterialTheme.typography.labelSmall, color = noirColors.textMuted)
                        }
                        Switch(
                            checked = prefs.spatial8dEnabled,
                            onCheckedChange = viewModel::setSpatial8dEnabled,
                            colors = SwitchDefaults.colors(checkedTrackColor = noirColors.echoAccent)
                        )
                    }

                    Text("Stereo Width: %.2fx".format(prefs.stereoWidth), style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = prefs.stereoWidth,
                        onValueChange = viewModel::setStereoWidth,
                        valueRange = 1.0f..2.0f,
                        colors = SliderDefaults.colors(thumbColor = noirColors.echoAccent, activeTrackColor = noirColors.echoAccent)
                    )

                    Text("Bass Boost: ${(prefs.bassBoostStrength / 10)}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = prefs.bassBoostStrength.toFloat(),
                        onValueChange = { viewModel.setBassBoostStrength(it.toInt()) },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(thumbColor = noirColors.echoAccent, activeTrackColor = noirColors.echoAccent)
                    )

                    Text("Schroeder Room Reverb", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReverbPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = prefs.reverbPreset == preset,
                                onClick = { viewModel.setReverbPreset(preset) },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = noirColors.echoAccentSoft,
                                    selectedLabelColor = noirColors.echoAccent
                                )
                            )
                        }
                    }
                }
            }
        }

        // Crossfade, Speed/Pitch, Normalization, Silence Skip & Sleep Timer
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = noirColors.cardSurface,
                border = BorderStroke(1.dp, noirColors.borderMedium)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = noirColors.echoAccent)
                        Text(
                            text = "Dynamics, Transitions & Sleep Timer",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Text(
                        text = if (prefs.crossfadeSeconds == 0) "Equal-Power Crossfade: Off" else "Equal-Power Crossfade: ${prefs.crossfadeSeconds}s",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = prefs.crossfadeSeconds.toFloat(),
                        onValueChange = { viewModel.setCrossfadeSeconds(it.toInt()) },
                        valueRange = 0f..10f,
                        steps = 9,
                        colors = SliderDefaults.colors(thumbColor = noirColors.echoAccent, activeTrackColor = noirColors.echoAccent)
                    )

                    Text("Playback Speed: %.2fx".format(prefs.playbackSpeed), style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = prefs.playbackSpeed,
                        onValueChange = viewModel::setPlaybackSpeed,
                        valueRange = 0.5f..2.0f,
                        colors = SliderDefaults.colors(thumbColor = noirColors.echoAccent, activeTrackColor = noirColors.echoAccent)
                    )

                    Text("Playback Pitch: %.2fx (Nightcore / Slowed)".format(prefs.playbackPitch), style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = prefs.playbackPitch,
                        onValueChange = viewModel::setPlaybackPitch,
                        valueRange = 0.65f..1.35f,
                        colors = SliderDefaults.colors(thumbColor = noirColors.echoAccent, activeTrackColor = noirColors.echoAccent)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Skip Silence", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text("Automatically skips long silent intros & outros", style = MaterialTheme.typography.labelSmall, color = noirColors.textMuted)
                        }
                        Switch(checked = prefs.skipSilenceEnabled, onCheckedChange = viewModel::setSkipSilence)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Volume Normalization", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text("Smooth dynamic soft-limiter across tracks", style = MaterialTheme.typography.labelSmall, color = noirColors.textMuted)
                        }
                        Switch(checked = prefs.volumeNormalization, onCheckedChange = viewModel::setVolumeNormalization)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = noirColors.echoAccent, modifier = Modifier.size(18.dp))
                        val timerLabel = when {
                            sleepTimer.pauseAtEndOfTrack -> "Sleep Timer: End of track"
                            sleepTimer.isActive -> "Sleep Timer: ${(sleepTimer.remainingMs / 60_000L) + 1}m left"
                            else -> "Sleep Timer: Off"
                        }
                        Text(timerLabel, style = MaterialTheme.typography.labelMedium)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "Off", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m", -1 to "End of Track").forEach { (mins, lbl) ->
                            val selected = when {
                                mins == 0 -> !sleepTimer.isActive
                                mins < 0 -> sleepTimer.pauseAtEndOfTrack
                                else -> sleepTimer.isActive && !sleepTimer.pauseAtEndOfTrack
                            }
                            FilterChip(
                                selected = selected && (mins == 0 || mins < 0),
                                onClick = { viewModel.setSleepTimerMinutes(mins) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Custom EQ Profile") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCustomProfile(name.ifBlank { "My Curve" })
                        showSaveDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = noirColors.echoAccent)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FrequencyResponseCanvas(
    curveDb: List<Float>,
    accentColor: Color,
    gridColor: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val lineColor by animateColorAsState(
        targetValue = if (enabled) accentColor else gridColor.copy(alpha = 0.6f),
        label = "eqCurveColor"
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cy = h / 2f

        // Grid horizontal lines (-6, 0, +6 dB)
        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            drawLine(
                color = gridColor.copy(alpha = if (frac == 0.5f) 0.55f else 0.25f),
                start = Offset(0f, h * frac),
                end = Offset(w, h * frac),
                strokeWidth = 1.dp.toPx()
            )
        }
        // Vertical log grid hints
        listOf(0.15f, 0.35f, 0.55f, 0.75f, 0.9f).forEach { frac ->
            drawLine(
                color = gridColor.copy(alpha = 0.2f),
                start = Offset(w * frac, 0f),
                end = Offset(w * frac, h),
                strokeWidth = 1.dp.toPx()
            )
        }

        if (curveDb.size < 2) return@Canvas
        val path = Path()
        val fillPath = Path()
        val stepX = w / (curveDb.size - 1).toFloat()

        fun dbToY(db: Float): Float {
            val clamped = db.coerceIn(-14f, 14f)
            return cy - (clamped / 14f) * (h * 0.44f)
        }

        val firstY = dbToY(curveDb.first())
        path.moveTo(0f, firstY)
        fillPath.moveTo(0f, cy)
        fillPath.lineTo(0f, firstY)

        for (i in 1 until curveDb.size) {
            val prevX = (i - 1) * stepX
            val prevY = dbToY(curveDb[i - 1])
            val currX = i * stepX
            val currY = dbToY(curveDb[i])
            val midX = (prevX + currX) / 2f
            path.cubicTo(midX, prevY, midX, currY, currX, currY)
            fillPath.cubicTo(midX, prevY, midX, currY, currX, currY)
        }

        fillPath.lineTo(w, cy)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f))
            )
        )
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun CircularEqRadar(
    gains: List<Float>,
    accentColor: Color,
    trackColor: Color,
    onSculpt: (bass: Float, mid: Float, treble: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val bass = gains.getOrElse(1) { 0f }
    val mid = gains.getOrElse(4) { 0f }
    val treble = gains.getOrElse(8) { 0f }

    fun updateFromOffset(offset: Offset, width: Float, height: Float) {
        val cx = width / 2f
        val cy = height / 2f
        val maxR = minOf(width, height) * 0.42f
        val dx = offset.x - cx
        val dy = offset.y - cy
        val dist = hypot(dx, dy).coerceAtMost(maxR)
        val normDist = (dist / maxR).coerceIn(0f, 1f)
        val angle = kotlin.math.atan2(dy, dx)

        // 3 axes: Bass (-150 deg / bottom-left), Mid (-90 deg / top), Treble (-30 deg / bottom-right)
        val bBias = cos(angle - (5.0 * PI / 6.0).toFloat())
        val mBias = cos(angle + (PI / 2.0).toFloat())
        val tBias = cos(angle - (PI / 6.0).toFloat())
        onSculpt(
            (bBias * normDist * 10f).coerceIn(-10f, 10f),
            (mBias * normDist * 10f).coerceIn(-10f, 10f),
            (tBias * normDist * 10f).coerceIn(-10f, 10f)
        )
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset -> updateFromOffset(offset, size.width.toFloat(), size.height.toFloat()) }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        updateFromOffset(change.position, size.width.toFloat(), size.height.toFloat())
                    }
                }
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxR = size.minDimension * 0.42f

            listOf(0.35f, 0.68f, 1f).forEach { frac ->
                drawCircle(
                    color = trackColor.copy(alpha = 0.4f),
                    radius = maxR * frac,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }

            // Triangle polygon representing current Bass / Mid / Treble levels
            val angles = listOf((5.0 * PI / 6.0).toFloat(), (-PI / 2.0).toFloat(), (PI / 6.0).toFloat())
            val vals = listOf(bass, mid, treble).map { ((it + 12f) / 24f).coerceIn(0.15f, 1f) }
            val poly = Path()
            vals.forEachIndexed { idx, v ->
                val r = maxR * v
                val px = cx + cos(angles[idx]) * r
                val py = cy + sin(angles[idx]) * r
                if (idx == 0) poly.moveTo(px, py) else poly.lineTo(px, py)
            }
            poly.close()

            drawPath(poly, color = accentColor.copy(alpha = 0.25f))
            drawPath(poly, color = accentColor, style = Stroke(width = 2.5.dp.toPx()))

            // Handle dot weighted by current values
            val hx = cx + cos(angles[0]) * (bass * 3f) + cos(angles[2]) * (treble * 3f)
            val hy = cy + sin(angles[1]) * (mid * 3f) + sin(angles[0]) * (bass * 3f) + sin(angles[2]) * (treble * 3f)
            drawCircle(color = accentColor.copy(alpha = 0.35f), radius = 14.dp.toPx(), center = Offset(hx, hy))
            drawCircle(color = accentColor, radius = 7.dp.toPx(), center = Offset(hx, hy))
        }
    }
}

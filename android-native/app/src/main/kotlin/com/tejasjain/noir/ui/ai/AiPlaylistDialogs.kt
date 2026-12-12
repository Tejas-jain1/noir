package com.tejasjain.noir.ui.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.domain.model.Playlist
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.network.ai.AiPlaylistService
import com.tejasjain.noir.network.weather.WeatherMoodInfo
import com.tejasjain.noir.network.weather.WeatherMoodRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AiPlaylistViewModel @Inject constructor(
    private val aiPlaylistService: AiPlaylistService,
    private val weatherMoodRepository: WeatherMoodRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val _isWorking = MutableStateFlow(false)
    val isWorking: StateFlow<Boolean> = _isWorking.asStateFlow()

    private val _statusText = MutableStateFlow("")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private val _weather = MutableStateFlow<WeatherMoodInfo?>(null)
    val weather: StateFlow<WeatherMoodInfo?> = _weather.asStateFlow()

    val favoriteGenres: StateFlow<Set<String>> = preferencesRepository.preferences
        .map { it.favoriteGenres }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptySet())

    fun loadWeatherIfNeeded() {
        if (_weather.value != null) return
        viewModelScope.launch {
            _weather.value = weatherMoodRepository.fetchWeatherMood().getOrNull()
        }
    }

    fun generate(
        prompt: String,
        trackCount: Int,
        includeWeather: Boolean,
        onCreated: (Playlist) -> Unit
    ) {
        viewModelScope.launch {
            _isWorking.value = true
            _statusText.value = "Preparing AI curator..."
            val result = aiPlaylistService.generatePlaylist(
                prompt = prompt,
                trackCount = trackCount,
                weather = if (includeWeather) _weather.value else null,
                onStatus = { _statusText.value = it }
            )
            _isWorking.value = false
            result.fold(
                onSuccess = { pl ->
                    _statusText.value = ""
                    onCreated(pl)
                },
                onFailure = { err ->
                    _statusText.value = err.localizedMessage ?: "Failed to generate playlist."
                }
            )
        }
    }

    fun modify(
        playlistId: String,
        instruction: String,
        onModified: (Int) -> Unit
    ) {
        viewModelScope.launch {
            _isWorking.value = true
            _statusText.value = "Analyzing playlist..."
            val res = aiPlaylistService.modifyPlaylist(
                playlistId = playlistId,
                instruction = instruction,
                onStatus = { _statusText.value = it }
            )
            _isWorking.value = false
            res.fold(
                onSuccess = { count ->
                    _statusText.value = ""
                    onModified(count)
                },
                onFailure = { err ->
                    _statusText.value = err.localizedMessage ?: "Failed to update playlist."
                }
            )
        }
    }

    fun saveInterests(genres: Set<String>) {
        viewModelScope.launch {
            preferencesRepository.setFavoriteGenres(genres)
            preferencesRepository.setVisualPreferences(interestOnboardingCompleted = true)
        }
    }
}

@Composable
fun GenerateAiPlaylistDialog(
    onDismiss: () -> Unit,
    onPlaylistCreated: (Playlist) -> Unit,
    viewModel: AiPlaylistViewModel = hiltViewModel()
) {
    var prompt by remember { mutableStateOf("") }
    var count by remember { mutableFloatStateOf(12f) }
    var useWeather by remember { mutableStateOf(true) }

    val isWorking by viewModel.isWorking.collectAsStateWithLifecycle()
    val statusText by viewModel.statusText.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current

    LaunchedEffect(Unit) { viewModel.loadWeatherIfNeeded() }

    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = noirColors.echoAccent) },
        title = { Text("AI Playlist Curator", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Describe your mood, vibe, or era") },
                    placeholder = { Text("e.g., Rainy midnight Bollywood lo-fi drive") },
                    enabled = !isWorking,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Tracks: ${count.toInt()}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = count,
                    onValueChange = { count = it },
                    valueRange = 6f..24f,
                    enabled = !isWorking,
                    colors = SliderDefaults.colors(thumbColor = noirColors.echoAccent, activeTrackColor = noirColors.echoAccent)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Weather Mood Sync", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        Text(
                            text = weather?.let { "${it.emoji} ${it.condition} (${it.temperatureC.toInt()}°C)" } ?: "Sync with local weather",
                            style = MaterialTheme.typography.labelSmall,
                            color = noirColors.textMuted
                        )
                    }
                    Switch(checked = useWeather, onCheckedChange = { useWeather = it }, enabled = !isWorking)
                }

                if (statusText.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isWorking) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = noirColors.echoAccent)
                        }
                        Text(statusText, style = MaterialTheme.typography.labelSmall, color = noirColors.echoAccent)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    viewModel.generate(prompt, count.toInt(), useWeather) { created ->
                        onPlaylistCreated(created)
                    }
                },
                enabled = !isWorking,
                colors = ButtonDefaults.buttonColors(containerColor = noirColors.echoAccent)
            ) {
                Text(if (isWorking) "Curating..." else "Generate Mix")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isWorking) { Text("Cancel") }
        }
    )
}

@Composable
fun ModifyPlaylistAiDialog(
    playlistId: String,
    playlistName: String,
    onDismiss: () -> Unit,
    viewModel: AiPlaylistViewModel = hiltViewModel()
) {
    var instruction by remember { mutableStateOf("") }
    val isWorking by viewModel.isWorking.collectAsStateWithLifecycle()
    val statusText by viewModel.statusText.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current

    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = noirColors.echoAccent) },
        title = { Text("AI Enhance \"$playlistName\"", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = instruction,
                    onValueChange = { instruction = it },
                    label = { Text("What should we add or shift?") },
                    placeholder = { Text("e.g., Add 5 upbeat evening drive tracks") },
                    enabled = !isWorking,
                    modifier = Modifier.fillMaxWidth()
                )
                if (statusText.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isWorking) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(statusText, style = MaterialTheme.typography.labelSmall, color = noirColors.echoAccent)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { viewModel.modify(playlistId, instruction) { onDismiss() } },
                enabled = !isWorking,
                colors = ButtonDefaults.buttonColors(containerColor = noirColors.echoAccent)
            ) {
                Text(if (isWorking) "Updating..." else "Enhance")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isWorking) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InterestPickerDialog(
    onDismiss: () -> Unit,
    viewModel: AiPlaylistViewModel = hiltViewModel()
) {
    val saved by viewModel.favoriteGenres.collectAsStateWithLifecycle()
    var selected by remember(saved) { mutableStateOf(saved) }
    val noirColors = LocalNoirColors.current
    val allInterests = remember {
        listOf(
            "Bollywood", "Punjabi", "Lo-Fi", "Indie Pop", "Hip-Hop",
            "Electronic", "Acoustic", "R&B", "Rock", "Synthwave",
            "Jazz", "Classical", "Phonk", "Sufi", "Ambient"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tune Your Sonic DNA", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Pick genres you love to personalize Home, Music Flow, and My Taste Mix:",
                    style = MaterialTheme.typography.bodySmall,
                    color = noirColors.textMuted
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allInterests.forEach { genre ->
                        val active = genre in selected
                        FilterChip(
                            selected = active,
                            onClick = {
                                selected = if (active) selected - genre else selected + genre
                            },
                            label = { Text(genre) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = noirColors.echoAccentSoft,
                                selectedLabelColor = noirColors.echoAccent
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    viewModel.saveInterests(selected)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = noirColors.echoAccent)
            ) {
                Text("Save Taste")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Later") }
        }
    )
}

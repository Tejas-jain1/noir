package com.tejasjain.noir.ui.player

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.network.dna.SongDnaInfo
import com.tejasjain.noir.network.dna.SongDnaRepository
import com.tejasjain.noir.playback.AudioPipelineInfo
import com.tejasjain.noir.playback.AudioPipelineTelemetry
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class SongDnaViewModel @Inject constructor(
    private val songDnaRepository: SongDnaRepository,
    telemetry: AudioPipelineTelemetry
) : ViewModel() {
    private val _dna = MutableStateFlow<SongDnaInfo?>(null)
    val dna: StateFlow<SongDnaInfo?> = _dna.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    val pipeline: StateFlow<AudioPipelineInfo> = telemetry.info

    fun load(song: Song) {
        viewModelScope.launch {
            _loading.value = true
            _dna.value = runCatching { songDnaRepository.getSongDna(song) }.getOrNull()
            _loading.value = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongDnaSheet(
    song: Song,
    onDismiss: () -> Unit,
    viewModel: SongDnaViewModel = hiltViewModel()
) {
    val dna by viewModel.dna.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val pipeline by viewModel.pipeline.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(song.id) {
        viewModel.load(song)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = noirColors.glassSurfaceStrong
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(noirColors.echoAccentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = noirColors.echoAccent)
                }
                Column {
                    Text("Song DNA", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
                    Text("${song.title} • ${song.artist}", style = MaterialTheme.typography.labelMedium, color = noirColors.textMuted)
                }
            }

            // Technical Audio Telemetry Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = noirColors.cardSurface,
                border = BorderStroke(1.dp, noirColors.borderMedium)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("AUDIO ENGINE TELEMETRY", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = noirColors.echoAccent)
                    Text(
                        text = "${pipeline.codecLabel} • ${pipeline.bitrateKbps} kbps • ${pipeline.sampleRateHz / 1000.0} kHz • ${pipeline.channelCount}ch",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "Output: ${pipeline.deviceName} (${pipeline.deviceType.label})" +
                            if (song.year > 0) " • Year: ${song.year}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = noirColors.textMuted
                    )
                }
            }

            if (loading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = noirColors.echoAccent)
                }
            } else {
                val info = dna
                if (info != null) {
                    if (info.geniusHighlights.isNotEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = noirColors.cardSurface,
                            border = BorderStroke(1.dp, noirColors.borderMedium)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("GENIUS METADATA", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = noirColors.echoAccent)
                                info.geniusHighlights.forEach { hl ->
                                    Text(hl, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    if (!info.songStory.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = noirColors.cardSurface,
                            border = BorderStroke(1.dp, noirColors.borderMedium)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("TRACK STORY • ${info.songStoryTitle.orEmpty()}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = noirColors.echoAccent)
                                Text(info.songStory, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    if (!info.artistBio.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = noirColors.cardSurface,
                            border = BorderStroke(1.dp, noirColors.borderMedium)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (!info.artistImageUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = info.artistImageUrl,
                                            contentDescription = info.artistBioTitle,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                        )
                                    }
                                    Text(
                                        text = "ARTIST BIO • ${info.artistBioTitle ?: song.artist}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = noirColors.echoAccent
                                    )
                                }
                                Text(info.artistBio, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    if (info.songStory.isNullOrBlank() && info.artistBio.isNullOrBlank() && info.geniusHighlights.isEmpty()) {
                        Text(
                            text = "No Wikipedia or Genius lore found for this track yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = noirColors.textMuted
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

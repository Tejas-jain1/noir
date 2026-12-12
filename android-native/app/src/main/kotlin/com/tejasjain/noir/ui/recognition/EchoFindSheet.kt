package com.tejasjain.noir.ui.recognition

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.SonarPulseRings
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.playback.PlayerController
import com.tejasjain.noir.playback.recognition.EchoFindRepository
import com.tejasjain.noir.playback.recognition.EchoFindStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class EchoFindViewModel @Inject constructor(
    private val echoFindRepository: EchoFindRepository,
    private val playerController: PlayerController
) : ViewModel() {
    val status: StateFlow<EchoFindStatus> = echoFindRepository.status
    val micLevel: StateFlow<Float> = echoFindRepository.micLevel
    private var job: Job? = null

    fun hasPermission(): Boolean = echoFindRepository.hasMicPermission()

    fun startListening() {
        job?.cancel()
        job = viewModelScope.launch {
            echoFindRepository.identifyAroundYou()
        }
    }

    fun reset() {
        job?.cancel()
        echoFindRepository.reset()
    }

    fun playMatched(song: Song) {
        playerController.playSong(song)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EchoFindSheet(
    onDismiss: () -> Unit,
    onSearchFallback: (String) -> Unit,
    viewModel: EchoFindViewModel = hiltViewModel()
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val micLevel by viewModel.micLevel.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startListening()
    }

    ModalBottomSheet(
        onDismissRequest = {
            viewModel.reset()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = noirColors.glassSurfaceStrong
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Echo Find",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold)
            )
            Text(
                text = "Identify any song playing around you via Shazam acoustic fingerprinting",
                style = MaterialTheme.typography.bodySmall,
                color = noirColors.textMuted,
                textAlign = TextAlign.Center
            )

            Box(
                modifier = Modifier.size(190.dp),
                contentAlignment = Alignment.Center
            ) {
                SonarPulseRings(
                    level = micLevel,
                    isActive = status is EchoFindStatus.Listening || status is EchoFindStatus.Matching,
                    accentColor = noirColors.echoAccent,
                    modifier = Modifier.size(190.dp)
                )
                Surface(
                    onClick = {
                        if (status is EchoFindStatus.Listening || status is EchoFindStatus.Matching) {
                            viewModel.reset()
                        } else if (viewModel.hasPermission()) {
                            viewModel.startListening()
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier.size(92.dp),
                    shape = CircleShape,
                    color = noirColors.echoAccent,
                    shadowElevation = 14.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (status is EchoFindStatus.Matching) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                            contentDescription = "Listen",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
            }

            when (val st = status) {
                EchoFindStatus.Idle -> {
                    Text(
                        text = "Tap the crimson radar to listen for 7 seconds",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                EchoFindStatus.Listening -> {
                    Text(
                        text = "Listening to room audio...",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = noirColors.echoAccent
                    )
                }
                EchoFindStatus.Matching -> {
                    Text(
                        text = "Matching acoustic fingerprint...",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = noirColors.echoAccent
                    )
                }
                is EchoFindStatus.Matched -> {
                    val match = st.match
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = noirColors.cardSurface,
                        border = BorderStroke(1.dp, noirColors.echoAccentBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = match.artworkUrl ?: match.playableSong?.artworkUri,
                                contentDescription = match.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(noirColors.glassPill)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(match.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                Text(match.artist, style = MaterialTheme.typography.bodySmall, color = noirColors.textMuted)
                                if (match.album.isNotBlank()) {
                                    Text(match.album, style = MaterialTheme.typography.labelSmall, color = noirColors.echoAccent)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val song = match.playableSong
                        if (song != null) {
                            Button(
                                onClick = {
                                    viewModel.playMatched(song)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = noirColors.echoAccent)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Play in NOIR")
                            }
                        } else {
                            Button(
                                onClick = {
                                    onDismiss()
                                    onSearchFallback("${match.title} ${match.artist}")
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = noirColors.echoAccent)
                            ) {
                                Text("Search in NOIR")
                            }
                        }
                        OutlinedButton(onClick = { viewModel.startListening() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                is EchoFindStatus.NoMatch -> {
                    Text(st.reason, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                }
                is EchoFindStatus.Error -> {
                    Text(st.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

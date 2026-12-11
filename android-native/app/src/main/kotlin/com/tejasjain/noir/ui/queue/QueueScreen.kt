package com.tejasjain.noir.ui.queue

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirArtwork
import com.tejasjain.noir.core.designsystem.NoirChip
import com.tejasjain.noir.core.designsystem.NoirCircleButton
import com.tejasjain.noir.core.designsystem.NoirEqualizerIndicator
import com.tejasjain.noir.core.designsystem.NoirGroupedCard
import com.tejasjain.noir.core.designsystem.NoirGroupedDivider
import com.tejasjain.noir.core.designsystem.NoirSurfaceCard
import com.tejasjain.noir.ui.player.PlayerViewModel

@Composable
fun QueueScreen(
    onBack: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel()
) {
    val state by viewModel.playbackState.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current
    var queueFilter by remember { mutableStateOf("") }
    var showSaveDialog by remember { mutableStateOf(false) }

    val filteredQueue = remember(state.queue, state.currentIndex, queueFilter) {
        val q = queueFilter.trim().lowercase()
        state.queue.mapIndexed { idx, song -> idx to song }
            .filter { (idx, song) ->
                if (idx == state.currentIndex) return@filter false
                if (q.isEmpty()) true else {
                    song.title.lowercase().contains(q) || song.artist.lowercase().contains(q)
                }
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NoirCircleButton(
                    onClick = onBack,
                    contentDescription = "Back",
                    size = 38.dp
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(text = "Up Next", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${state.queue.size} ${if (state.queue.size == 1) "track" else "tracks"} in queue",
                        style = MaterialTheme.typography.bodyMedium,
                        color = noirColors.textMuted
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.queue.size > 1) {
                    NoirChip(
                        label = "Save",
                        selected = false,
                        leadingIcon = Icons.Rounded.Save,
                        onClick = { showSaveDialog = true }
                    )
                }
                if (state.queue.isNotEmpty()) {
                    NoirChip(
                        label = "Clear",
                        selected = false,
                        leadingIcon = Icons.Rounded.ClearAll,
                        onClick = viewModel::clearQueue
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (state.queue.isEmpty()) {
            NoirSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Your playback queue is empty. Add songs from Home, Search, or Explore!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = noirColors.textMuted,
                    modifier = Modifier.padding(22.dp)
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val activeSong = state.currentSong
                if (activeSong != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "NOW PLAYING",
                                style = MaterialTheme.typography.labelMedium,
                                color = noirColors.textMuted
                            )
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = noirColors.cardSurface,
                                border = BorderStroke(1.dp, noirColors.echoAccentBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NoirArtwork(
                                        artworkUri = activeSong.artworkUri,
                                        contentDescription = activeSong.title,
                                        size = 48.dp,
                                        cornerRadius = 12.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = activeSong.title,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                            color = noirColors.echoAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = activeSong.artist,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    NoirEqualizerIndicator(
                                        isPlaying = state.isPlaying,
                                        color = noirColors.echoAccent
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "QUEUED TRACKS",
                            style = MaterialTheme.typography.labelMedium,
                            color = noirColors.textMuted
                        )
                        if (state.queue.size > 3) {
                            OutlinedTextField(
                                value = queueFilter,
                                onValueChange = { queueFilter = it },
                                placeholder = { Text("Filter queue...", color = noirColors.textMuted) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Search, contentDescription = null, tint = noirColors.textMuted, modifier = Modifier.size(17.dp))
                                },
                                trailingIcon = {
                                    if (queueFilter.isNotEmpty()) {
                                        IconButton(onClick = { queueFilter = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Clear filter", modifier = Modifier.size(16.dp))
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
                    }
                }

                if (filteredQueue.isEmpty()) {
                    item {
                        NoirSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (queueFilter.isNotBlank()) {
                                    "No queued tracks match \"$queueFilter\"."
                                } else {
                                    "Queue is empty after the current track. Add songs from Search or Explore!"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = noirColors.textMuted,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    item {
                        NoirGroupedCard(cornerRadius = 22.dp) {
                            filteredQueue.forEachIndexed { pos, (queueIndex, song) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NoirCircleButton(
                                        onClick = { viewModel.playAtQueueIndex(queueIndex) },
                                        contentDescription = "Play ${song.title}",
                                        size = 32.dp
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    NoirArtwork(
                                        artworkUri = song.artworkUri,
                                        contentDescription = song.title,
                                        size = 40.dp,
                                        cornerRadius = 10.dp
                                    )

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = song.artist,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (queueIndex > 0) {
                                        IconButton(
                                            onClick = { viewModel.moveQueueItem(queueIndex, queueIndex - 1) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    if (queueIndex < state.queue.lastIndex) {
                                        IconButton(
                                            onClick = { viewModel.moveQueueItem(queueIndex, queueIndex + 1) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    IconButton(
                                        onClick = { viewModel.removeFromQueue(queueIndex) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                                    }
                                }
                                if (pos < filteredQueue.lastIndex) {
                                    NoirGroupedDivider()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        var playlistName by remember { mutableStateOf("Queue Mix") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = noirColors.cardElevated,
            title = { Text("Save Queue as Playlist") },
            text = {
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveQueueAsPlaylist(playlistName)
                        showSaveDialog = false
                    },
                    enabled = playlistName.isNotBlank()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

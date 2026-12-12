package com.tejasjain.noir.ui.playlist

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirChip
import com.tejasjain.noir.core.designsystem.NoirCircleButton
import com.tejasjain.noir.core.designsystem.NoirPalette
import com.tejasjain.noir.core.designsystem.NoirSurfaceCard
import com.tejasjain.noir.core.designsystem.NoirTrackRow
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.ui.ai.ModifyPlaylistAiDialog
import com.tejasjain.noir.ui.detail.BlurredHeroBanner
import com.tejasjain.noir.ui.library.CreatePlaylistDialog

@Composable
fun PlaylistScreen(
    onBack: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    showBackButton: Boolean = true,
    bottomContentPadding: Dp = 120.dp,
    viewModel: PlaylistViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current

    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAiModifyDialog by remember { mutableStateOf(false) }
    var showInsights by rememberSaveable { mutableStateOf(true) }

    val isLikedMode = viewModel.playlistId == PlaylistViewModel.SPECIAL_LIKED
    val isRecentMode = viewModel.playlistId == PlaylistViewModel.SPECIAL_RECENT
    val totalMinutes = (uiState.totalDurationMs / 60_000L).toInt()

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
        if (showBackButton || uiState.isEditable) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBackButton) {
                        NoirChip(
                            label = "Back",
                            selected = false,
                            leadingIcon = Icons.Rounded.ChevronLeft,
                            onClick = onBack
                        )
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    if (uiState.isEditable) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NoirChip(
                                label = "AI Enhance",
                                selected = false,
                                leadingIcon = Icons.Rounded.AutoAwesome,
                                onClick = { showAiModifyDialog = true }
                            )
                            NoirCircleButton(
                                onClick = { showEditDialog = true },
                                contentDescription = "Edit playlist",
                                size = 38.dp
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                            }
                            NoirCircleButton(
                                onClick = { showDeleteConfirm = true },
                                contentDescription = "Delete playlist",
                                size = 38.dp
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = NoirPalette.DangerRed,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hero Banner tailored to Liked / Recent / User Playlist
        item {
            when {
                isLikedMode -> {
                    LikedHeroBanner(
                        songCount = uiState.songs.size,
                        totalMinutes = totalMinutes
                    )
                }
                isRecentMode -> {
                    RecentHeroBanner(songCount = uiState.songs.size)
                }
                else -> {
                    BlurredHeroBanner(
                        artworkUri = uiState.coverUri,
                        isCircularArtwork = false,
                        badgeIcon = Icons.AutoMirrored.Rounded.QueueMusic,
                        badgeLabel = "Playlist",
                        title = uiState.title,
                        subtitle = buildString {
                            if (uiState.playlist?.description?.isNotBlank() == true) {
                                append(uiState.playlist?.description)
                                append(" • ")
                            }
                            append("${uiState.songs.size} ")
                            append(if (uiState.songs.size == 1) "song" else "songs")
                            if (totalMinutes > 0) append(" • about $totalMinutes min")
                        }
                    )
                }
            }
        }

        // Action Controls & Filter Bar
        if (uiState.songs.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { viewModel.playAll(shuffle = false) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 11.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isRecentMode) "Play History" else "Play All",
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (!isRecentMode) {
                                NoirChip(
                                    label = "Shuffle",
                                    selected = false,
                                    leadingIcon = Icons.Rounded.Shuffle,
                                    onClick = { viewModel.playAll(shuffle = true) }
                                )
                            }
                        }

                        if (isRecentMode) {
                            NoirChip(
                                label = "Clear History",
                                selected = false,
                                leadingIcon = Icons.Rounded.Delete,
                                onClick = viewModel::clearHistory
                            )
                        }
                    }

                    if (isLikedMode || uiState.songs.size > 4) {
                        OutlinedTextField(
                            value = uiState.filterQuery,
                            onValueChange = viewModel::updateFilterQuery,
                            placeholder = {
                                Text(
                                    if (isLikedMode) "Filter liked songs..." else "Filter tracks...",
                                    color = noirColors.textMuted
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = noirColors.textMuted, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                if (uiState.filterQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateFilterQuery("") }) {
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
        }

        // Listening Insights Card (Recently Played only)
        if (isRecentMode && uiState.listeningInsights != null) {
            val insights = uiState.listeningInsights!!
            item {
                NoirSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BarChart,
                                    contentDescription = null,
                                    tint = noirColors.echoAccent,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = "Listening Insights · Weekly Vibe",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                                )
                            }
                            NoirChip(
                                label = if (showInsights) "Hide" else "Show",
                                selected = false,
                                onClick = { showInsights = !showInsights }
                            )
                        }

                        if (showInsights) {
                            val totalMins = (insights.totalListeningMs / 60_000L).toInt()
                            val timeStr = when {
                                totalMins < 1 -> "< 1m"
                                totalMins >= 60 -> "${totalMins / 60}h ${totalMins % 60}m"
                                else -> "${totalMins}m"
                            }
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val twoRows = maxWidth < 520.dp
                                val stats = listOf(
                                    "Listening Time" to (timeStr to false),
                                    "Total Plays" to ("${insights.totalPlays}" to false),
                                    "Top Artist" to (insights.topArtist to true),
                                    "Unique Tracks" to ("${insights.uniqueTracks}" to false)
                                )
                                val chunks = if (twoRows) stats.chunked(2) else listOf(stats)
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    chunks.forEach { rowStats ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            rowStats.forEach { (label, valAndAccent) ->
                                                InsightStatTile(
                                                    label = label,
                                                    value = valAndAccent.first,
                                                    accentValue = valAndAccent.second,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tracks or Empty State
        if (uiState.songs.isEmpty()) {
            item {
                NoirSurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 38.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                isLikedMode -> Icons.Rounded.Favorite
                                isRecentMode -> Icons.Rounded.MusicNote
                                else -> Icons.AutoMirrored.Rounded.QueueMusic
                            },
                            contentDescription = null,
                            tint = if (isLikedMode) noirColors.echoAccent else noirColors.textMuted,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = when {
                                isLikedMode -> "Songs you like will appear here"
                                isRecentMode -> "No listening history yet"
                                else -> "This playlist is empty"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = when {
                                isLikedMode -> "Tap the heart icon on any song to save it to your favorites collection."
                                isRecentMode -> "Tracks you play will be remembered here so you can easily jump back in."
                                else -> "Use the three-dot menu on any song across Home, Search, or Explore to add tracks here."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onOpenExplore,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(
                                text = if (isRecentMode) "Browse Home" else "Explore Music",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else if (uiState.filteredSongs.isEmpty()) {
            item {
                NoirSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No tracks match \"${uiState.filterQuery}\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = noirColors.textMuted,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            itemsIndexed(uiState.filteredSongs, key = { _, song -> song.id }) { idx, song ->
                NoirTrackRow(
                    song = song,
                    index = idx,
                    isCurrent = playbackState.currentSong?.id == song.id,
                    isPlaying = playbackState.isPlaying,
                    isLiked = song.id in uiState.likedIds,
                    onClick = { viewModel.playSong(song) },
                    onToggleLike = { viewModel.toggleLike(song) },
                    onAddToQueue = { viewModel.addToQueue(song) },
                    onPlayNext = { viewModel.playNext(song) },
                    onAddToPlaylist = { onAddToPlaylist(song) },
                    onOpenArtist = if (song.artist.isNotBlank()) ({ onOpenArtist(song.artist) }) else null,
                    onOpenAlbum = if (song.album.isNotBlank()) ({ onOpenAlbum(song.album) }) else null,
                    onRemoveFromPlaylist = if (!uiState.isSystemCollection) {
                        { viewModel.removeTrack(song.id) }
                    } else null
                )
            }
        }
    }

    if (showEditDialog) {
        CreatePlaylistDialog(
            initialName = uiState.playlist?.name ?: uiState.title,
            initialDescription = uiState.playlist?.description ?: "",
            titleText = "Edit Playlist",
            confirmText = "Save",
            onDismiss = { showEditDialog = false },
            onConfirm = { name, desc ->
                viewModel.renamePlaylist(name, desc)
                showEditDialog = false
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = noirColors.cardElevated,
            title = { Text("Delete Playlist?") },
            text = {
                Text("Are you sure you want to delete \"${uiState.title}\"? Your audio files on device will not be affected.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deletePlaylist(onBack)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NoirPalette.DangerRed)
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAiModifyDialog) {
        ModifyPlaylistAiDialog(
            playlistId = viewModel.playlistId,
            playlistName = uiState.title,
            onDismiss = { showAiModifyDialog = false }
        )
    }
}

@Composable
private fun LikedHeroBanner(
    songCount: Int,
    totalMinutes: Int
) {
    val noirColors = LocalNoirColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, noirColors.echoAccentBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0x3DED5564),
                            noirColors.cardSurface
                        )
                    )
                )
                .padding(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(noirColors.echoAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "FAVORITES COLLECTION",
                        style = MaterialTheme.typography.labelMedium,
                        color = noirColors.echoAccent
                    )
                    Text(
                        text = "Liked Songs",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("You • $songCount ")
                            append(if (songCount == 1) "song" else "songs")
                            if (totalMinutes > 0) append(" • about $totalMinutes min")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentHeroBanner(songCount: Int) {
    val noirColors = LocalNoirColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, noirColors.borderMedium)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            noirColors.cardElevated,
                            noirColors.cardSurface
                        )
                    )
                )
                .padding(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(noirColors.glassPillActive)
                        .border(1.dp, noirColors.borderMedium, RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = noirColors.echoAccent,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "LISTENING HISTORY & INSIGHTS",
                        style = MaterialTheme.typography.labelMedium,
                        color = noirColors.textMuted
                    )
                    Text(
                        text = "Recently Played",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$songCount ${if (songCount == 1) "track" else "tracks"} in recent rotation",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightStatTile(
    label: String,
    value: String,
    accentValue: Boolean,
    modifier: Modifier = Modifier
) {
    val noirColors = LocalNoirColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = noirColors.cardElevated,
        border = BorderStroke(1.dp, noirColors.borderSubtle)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = noirColors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = if (accentValue) noirColors.echoAccent else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

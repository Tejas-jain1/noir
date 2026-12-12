package com.tejasjain.noir.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirArtwork
import com.tejasjain.noir.core.designsystem.NoirChip
import com.tejasjain.noir.core.designsystem.NoirChipRow
import com.tejasjain.noir.core.designsystem.NoirCircleButton
import com.tejasjain.noir.core.designsystem.NoirPageHeader
import com.tejasjain.noir.core.designsystem.NoirSegmentedControl
import com.tejasjain.noir.core.designsystem.NoirSegmentedItem
import com.tejasjain.noir.core.designsystem.NoirSurfaceCard
import com.tejasjain.noir.domain.model.Playlist
import com.tejasjain.noir.domain.model.Song

private sealed interface LibraryCardItem {
    data class Liked(val count: Int) : LibraryCardItem
    data class UserPlaylist(val playlist: Playlist) : LibraryCardItem
}

@Composable
fun LibraryScreen(
    onOpenPlaylist: (String) -> Unit,
    onOpenLiked: () -> Unit,
    onOpenRecent: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAiCurator: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenAudioLab: () -> Unit = {},
    bottomContentPadding: Dp = 120.dp,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current
    var showCreateDialog by remember { mutableStateOf(false) }

    val cards = remember(uiState.chipFilter, uiState.segmentFilter, uiState.likedCount, uiState.playlists) {
        buildList {
            if (uiState.segmentFilter == LibrarySegmentFilter.ALL &&
                (uiState.chipFilter == LibraryChipFilter.ALL || uiState.chipFilter == LibraryChipFilter.LIKED)
            ) {
                add(LibraryCardItem.Liked(uiState.likedCount))
            }
            if (uiState.chipFilter == LibraryChipFilter.ALL || uiState.chipFilter == LibraryChipFilter.PLAYLISTS) {
                uiState.playlists.forEach { add(LibraryCardItem.UserPlaylist(it)) }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTablet = maxWidth >= 700.dp
        val columns = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }
        val rows = remember(cards, columns) { cards.chunked(columns) }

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
                NoirPageHeader(
                    eyebrow = "Your Personal Collection",
                    title = "Library",
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NoirChip(
                                label = "AI Mix",
                                selected = false,
                                leadingIcon = Icons.Rounded.AutoAwesome,
                                onClick = onOpenAiCurator
                            )
                            Button(
                                onClick = { showCreateDialog = true },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Playlist", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                )
            }

            item {
                NoirChipRow {
                    LibraryChipFilter.entries.forEach { filter ->
                        NoirChip(
                            label = filter.label,
                            selected = uiState.chipFilter == filter,
                            onClick = { viewModel.setChipFilter(filter) }
                        )
                    }
                }
            }

            item {
                NoirSegmentedControl(
                    items = listOf(
                        NoirSegmentedItem(
                            value = LibrarySegmentFilter.ALL,
                            label = LibrarySegmentFilter.ALL.label,
                            icon = Icons.Rounded.LibraryMusic
                        ),
                        NoirSegmentedItem(
                            value = LibrarySegmentFilter.POPULATED,
                            label = LibrarySegmentFilter.POPULATED.label,
                            icon = Icons.Rounded.FolderCopy
                        )
                    ),
                    selected = uiState.segmentFilter,
                    onSelect = viewModel::setSegmentFilter,
                    modifier = Modifier.widthIn(max = 520.dp)
                )
            }

            // 2-up / 4-up Quick Action Pill Grid
            item {
                val pills = listOf(
                    Triple(
                        "Liked (${uiState.likedCount})",
                        Icons.Rounded.Favorite to noirColors.echoAccent,
                        onOpenLiked
                    ),
                    Triple(
                        "Recent (${uiState.historyCount})",
                        Icons.Rounded.History to MaterialTheme.colorScheme.onBackground,
                        onOpenRecent
                    ),
                    Triple(
                        "Audio Lab",
                        Icons.Rounded.GraphicEq to noirColors.echoAccent,
                        onOpenAudioLab
                    ),
                    Triple(
                        "Stats & Wrapped",
                        Icons.Rounded.BarChart to MaterialTheme.colorScheme.onBackground,
                        onOpenStats
                    ),
                    Triple(
                        "Audio & Theme",
                        Icons.Rounded.Tune to MaterialTheme.colorScheme.onBackground,
                        onOpenSettings
                    ),
                    Triple(
                        "Top Discovery",
                        Icons.AutoMirrored.Rounded.TrendingUp to MaterialTheme.colorScheme.onBackground,
                        onOpenExplore
                    )
                )

                val pillColumns = if (isTablet) 3 else 2
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    pills.chunked(pillColumns).forEach { rowPills ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowPills.forEach { (label, iconAndTint, action) ->
                                LibraryQuickPill(
                                    label = label,
                                    icon = iconAndTint.first,
                                    iconTint = iconAndTint.second,
                                    onClick = action,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Playlists Header + Sort Controls
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (uiState.segmentFilter == LibrarySegmentFilter.POPULATED) {
                            "Populated Playlists"
                        } else {
                            "Playlists"
                        },
                        style = MaterialTheme.typography.titleLarge
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NoirChip(
                            label = uiState.sortBy.label,
                            selected = false,
                            leadingIcon = Icons.AutoMirrored.Rounded.QueueMusic,
                            onClick = viewModel::cycleSort
                        )
                        NoirCircleButton(
                            onClick = viewModel::toggleSortDirection,
                            contentDescription = if (uiState.sortAsc) "Sort Ascending" else "Sort Descending",
                            size = 36.dp
                        ) {
                            Icon(
                                imageVector = if (uiState.sortAsc) {
                                    Icons.Rounded.ArrowDownward
                                } else {
                                    Icons.Rounded.ArrowUpward
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (rows.isEmpty()) {
                item {
                    NoirSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = noirColors.textMuted,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = if (uiState.segmentFilter == LibrarySegmentFilter.POPULATED) {
                                    "No populated playlists yet"
                                } else {
                                    "Your playlists will show up here"
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Tap + New Playlist above to create a collection stored locally in Room.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(rows) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { card ->
                            when (card) {
                                is LibraryCardItem.Liked -> {
                                    LikedSongsLibraryCard(
                                        count = card.count,
                                        onClick = onOpenLiked,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                is LibraryCardItem.UserPlaylist -> {
                                    PlaylistLibraryCard(
                                        playlist = card.playlist,
                                        onClick = { onOpenPlaylist(card.playlist.id) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            if (uiState.chipFilter == LibraryChipFilter.OFFLINE ||
                (uiState.chipFilter == LibraryChipFilter.ALL && uiState.downloadedSongs.isNotEmpty())
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DownloadDone,
                                contentDescription = null,
                                tint = noirColors.echoAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Offline Vault (${uiState.downloadedSongs.size})",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        Text(
                            text = formatBytes(uiState.offlineStorageBytes),
                            style = MaterialTheme.typography.labelMedium,
                            color = noirColors.textMuted
                        )
                    }
                }

                if (uiState.downloadedSongs.isEmpty()) {
                    item {
                        NoirSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No offline tracks downloaded yet. Tap Download in Now Playing or enable Auto-Download on Like in Settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = noirColors.textMuted,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(uiState.downloadedSongs, key = { "dl_${it.songId}" }) { dl ->
                        NoirSurfaceCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { viewModel.playDownloadedSong(dl, uiState.downloadedSongs) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                NoirArtwork(
                                    artworkUri = dl.artworkUri,
                                    contentDescription = dl.title,
                                    size = 48.dp,
                                    cornerRadius = 12.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dl.title,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${dl.artist} • ${formatBytes(dl.fileSizeBytes)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = noirColors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.playDownloadedSong(dl, uiState.downloadedSongs) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play offline", modifier = Modifier.size(19.dp))
                                }
                                IconButton(
                                    onClick = { viewModel.deleteOfflineDownload(dl.songId) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove offline", tint = noirColors.textMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, desc ->
                viewModel.createPlaylist(name, desc)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun LibraryQuickPill(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val noirColors = LocalNoirColors.current
    Surface(
        onClick = onClick,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(16.dp),
        color = noirColors.cardSurface,
        border = BorderStroke(1.dp, noirColors.borderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LikedSongsLibraryCard(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val noirColors = LocalNoirColors.current
    Surface(
        modifier = modifier
            .height(184.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, noirColors.echoAccentBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            noirColors.echoAccentSoft,
                            noirColors.cardSurface
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(noirColors.echoAccent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.align(Alignment.BottomStart)) {
                Text(
                    text = "Liked Songs",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "$count ${if (count == 1) "track" else "tracks"} saved",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PlaylistLibraryCard(
    playlist: Playlist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val noirColors = LocalNoirColors.current
    NoirSurfaceCard(
        modifier = modifier.height(184.dp),
        onClick = onClick,
        cornerRadius = 24.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (!playlist.coverUri.isNullOrBlank()) {
                NoirArtwork(
                    artworkUri = playlist.coverUri,
                    contentDescription = playlist.name,
                    size = 64.dp,
                    cornerRadius = 14.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(noirColors.cardElevated)
                        .border(1.dp, noirColors.borderMedium, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = playlist.description.ifBlank {
                        "${playlist.trackCount} ${if (playlist.trackCount == 1) "song" else "songs"}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${playlist.trackCount} ${if (playlist.trackCount == 1) "song" else "songs"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = noirColors.textMuted
                )
            }
        }
    }
}

@Composable
fun CreatePlaylistDialog(
    initialName: String = "",
    initialDescription: String = "",
    titleText: String = "Create Playlist",
    confirmText: String = "Create",
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var description by remember(initialDescription) { mutableStateOf(initialDescription) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalNoirColors.current.cardElevated,
        title = { Text(titleText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, description) },
                enabled = name.isNotBlank()
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun AddToPlaylistDialog(
    song: Song,
    playlists: List<Playlist>,
    onSelectPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalNoirColors.current.cardElevated,
        title = { Text("Add to Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (playlists.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.height((playlists.size.coerceAtMost(4) * 54).dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(playlists, key = { it.id }) { pl ->
                            NoirSurfaceCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    onSelectPlaylist(pl.id)
                                    onDismiss()
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = pl.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${pl.trackCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LocalNoirColors.current.textMuted
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Or create new playlist") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            if (newName.isNotBlank()) {
                Button(onClick = {
                    onCreatePlaylist(newName.trim())
                    onDismiss()
                }) {
                    Text("Create & Add")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(java.util.Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(java.util.Locale.US, "%.1f MB", mb)
    }
}

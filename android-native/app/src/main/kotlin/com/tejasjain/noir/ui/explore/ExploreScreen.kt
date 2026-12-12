package com.tejasjain.noir.ui.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirArtistCard
import com.tejasjain.noir.core.designsystem.NoirChip
import com.tejasjain.noir.core.designsystem.NoirChipRow
import com.tejasjain.noir.core.designsystem.NoirMusicCard
import com.tejasjain.noir.core.designsystem.NoirPageHeader
import com.tejasjain.noir.core.designsystem.NoirSectionHeader
import com.tejasjain.noir.core.designsystem.NoirSurfaceCard
import com.tejasjain.noir.domain.model.Song

@Composable
fun ExploreScreen(
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenEchoFind: () -> Unit = {},
    onOpenMusicFlow: () -> Unit = {},
    onOpenAiCurator: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    bottomContentPadding: Dp = 120.dp,
    viewModel: ExploreViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current
    val tab = uiState.selectedTab

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 14.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item {
            NoirPageHeader(
                eyebrow = "NOIR Discovery",
                title = "Explore Music",
                trailing = {
                    NoirChip(
                        label = if (uiState.isRefreshing) "Refreshing" else "Refresh",
                        selected = false,
                        leadingIcon = Icons.Rounded.Refresh,
                        onClick = viewModel::refreshCollection
                    )
                }
            )
        }

        item {
            NoirChipRow {
                ExploreTab.entries.forEach { item ->
                    NoirChip(
                        label = item.label,
                        selected = tab == item,
                        leadingIcon = if (item == ExploreTab.ALL) Icons.Rounded.Explore else null,
                        onClick = { viewModel.selectTab(item) }
                    )
                }
            }
        }

        item {
            NoirChipRow {
                NoirChip(
                    label = "Echo Find",
                    selected = false,
                    leadingIcon = Icons.Rounded.Mic,
                    onClick = onOpenEchoFind
                )
                NoirChip(
                    label = "Music Flow",
                    selected = false,
                    leadingIcon = Icons.Rounded.Whatshot,
                    onClick = onOpenMusicFlow
                )
                NoirChip(
                    label = "AI Curator",
                    selected = false,
                    leadingIcon = Icons.Rounded.AutoAwesome,
                    onClick = onOpenAiCurator
                )
                NoirChip(
                    label = "Wrapped & Stats",
                    selected = false,
                    leadingIcon = Icons.Rounded.BarChart,
                    onClick = onOpenStats
                )
            }
        }

        if (uiState.totalTracks == 0 && uiState.playlists.isEmpty()) {
            item {
                NoirSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = noirColors.echoAccent,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = if (uiState.isRefreshing) "Loading discovery..." else "Nothing to explore yet",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Tap Refresh to fetch trending music charts, new releases, and artists from JioSaavn.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = viewModel::refreshCollection,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            if (uiState.isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("Refresh Discovery", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if ((tab == ExploreTab.ALL || tab == ExploreTab.CHARTS) && uiState.trendingTracks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NoirSectionHeader(
                        eyebrow = if (uiState.refreshGeneration == 0) "Live Chart Favorites" else "Fresh Catalog Rotation",
                        title = "Trending Now",
                        artworkUri = uiState.trendingTracks.firstOrNull()?.artworkUri
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(uiState.trendingTracks, key = { "trend_${it.id}" }) { song ->
                            NoirMusicCard(
                                song = song,
                                isCurrent = playbackState.currentSong?.id == song.id,
                                isPlaying = playbackState.isPlaying,
                                isLiked = song.id in uiState.likedIds,
                                onClick = { viewModel.playSong(song, uiState.trendingTracks) },
                                onToggleLike = { viewModel.toggleLike(song) },
                                onPlayNext = { viewModel.playNext(song) },
                                onAddToQueue = { viewModel.addToQueue(song) },
                                onAddToPlaylist = { onAddToPlaylist(song) },
                                onOpenArtist = { onOpenArtist(song.artist) },
                                onOpenAlbum = if (song.album.isNotBlank()) ({ onOpenAlbum(song.album) }) else null,
                                modifier = Modifier.width(166.dp)
                            )
                        }
                    }
                }
            }
        }

        if ((tab == ExploreTab.ALL || tab == ExploreTab.CHARTS) && uiState.newReleases.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NoirSectionHeader(
                        eyebrow = "Recent Songs & Drops",
                        title = "New Releases",
                        artworkUri = uiState.newReleases.firstOrNull()?.artworkUri
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(uiState.newReleases, key = { "new_${it.id}" }) { song ->
                            NoirMusicCard(
                                song = song,
                                isCurrent = playbackState.currentSong?.id == song.id,
                                isPlaying = playbackState.isPlaying,
                                isLiked = song.id in uiState.likedIds,
                                onClick = { viewModel.playSong(song, uiState.newReleases) },
                                onToggleLike = { viewModel.toggleLike(song) },
                                onPlayNext = { viewModel.playNext(song) },
                                onAddToQueue = { viewModel.addToQueue(song) },
                                onAddToPlaylist = { onAddToPlaylist(song) },
                                onOpenArtist = { onOpenArtist(song.artist) },
                                onOpenAlbum = if (song.album.isNotBlank()) ({ onOpenAlbum(song.album) }) else null,
                                modifier = Modifier.width(166.dp)
                            )
                        }
                    }
                }
            }
        }

        if (tab == ExploreTab.ALL || tab == ExploreTab.ARTISTS) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NoirSectionHeader(
                        eyebrow = "Trending Profiles",
                        title = "Popular Artists",
                        artworkUri = uiState.artists.firstOrNull()?.artworkUri
                    )
                    if (uiState.artists.isEmpty()) {
                        ExploreEmptyNote("Artist discovery will populate once tracks are indexed.")
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(uiState.artists, key = { it.name }) { artist ->
                                NoirArtistCard(
                                    name = artist.name,
                                    subtitle = "${artist.songs.size} ${if (artist.songs.size == 1) "track" else "tracks"}",
                                    artworkUri = artist.artworkUri,
                                    onClick = { onOpenArtist(artist.name) },
                                    onPlayClick = { viewModel.playGroup(artist.songs) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (tab == ExploreTab.ALL || tab == ExploreTab.ALBUMS) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NoirSectionHeader(
                        eyebrow = "Studio & Soundtracks",
                        title = "Albums to Explore",
                        artworkUri = uiState.albums.firstOrNull()?.artworkUri
                    )
                    if (uiState.albums.isEmpty()) {
                        ExploreEmptyNote("Albums will appear here when tracks include album metadata.")
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(uiState.albums, key = { "${it.title}_${it.artist}" }) { album ->
                                ExploreAlbumCard(
                                    album = album,
                                    onOpen = { onOpenAlbum(album.title) },
                                    onPlay = { viewModel.playGroup(album.songs) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (tab == ExploreTab.ALL || tab == ExploreTab.PLAYLISTS) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NoirSectionHeader(
                        eyebrow = "Curated Mixes & Collections",
                        title = "Saved Playlists",
                        artworkUri = uiState.playlists.firstOrNull()?.coverUri
                    )
                    if (uiState.playlists.isEmpty()) {
                        ExploreEmptyNote("Create playlists in Library to access your curated mixes here.")
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(uiState.playlists, key = { it.id }) { playlist ->
                                NoirSurfaceCard(
                                    modifier = Modifier.width(160.dp),
                                    onClick = { onOpenPlaylist(playlist.id) },
                                    cornerRadius = 22.dp
                                ) {
                                    Column(modifier = Modifier.padding(11.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(138.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(noirColors.cardElevated)
                                                .border(1.dp, noirColors.borderSubtle, RoundedCornerShape(14.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                                contentDescription = null,
                                                tint = noirColors.textMuted,
                                                modifier = Modifier.size(34.dp)
                                            )
                                            if (!playlist.coverUri.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = playlist.coverUri,
                                                    contentDescription = playlist.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            Surface(
                                                onClick = { onOpenPlaylist(playlist.id) },
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(8.dp)
                                                    .size(36.dp),
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ) {
                                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                        contentDescription = "Open ${playlist.name}",
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = playlist.name,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${playlist.trackCount} ${if (playlist.trackCount == 1) "track" else "tracks"}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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

@Composable
private fun ExploreAlbumCard(
    album: AlbumGroup,
    onOpen: () -> Unit,
    onPlay: () -> Unit
) {
    val noirColors = LocalNoirColors.current
    NoirSurfaceCard(
        modifier = Modifier.width(160.dp),
        onClick = onOpen,
        cornerRadius = 22.dp
    ) {
        Column(modifier = Modifier.padding(11.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(138.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(noirColors.cardElevated)
                    .border(1.dp, noirColors.borderSubtle, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = null,
                    tint = noirColors.textMuted,
                    modifier = Modifier.size(34.dp)
                )
                if (!album.artworkUri.isNullOrBlank()) {
                    AsyncImage(
                        model = album.artworkUri,
                        contentDescription = album.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Surface(
                    onClick = onPlay,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(36.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 4.dp
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play ${album.title}",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = album.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(album.artist)
                    if (album.year > 0) append(" · ${album.year}")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExploreEmptyNote(message: String) {
    NoirSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalNoirColors.current.textMuted,
            modifier = Modifier.padding(18.dp)
        )
    }
}

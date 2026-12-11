package com.tejasjain.noir.ui.detail

import android.os.Build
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirArtistCard
import com.tejasjain.noir.core.designsystem.NoirArtwork
import com.tejasjain.noir.core.designsystem.NoirChip
import com.tejasjain.noir.core.designsystem.NoirSectionHeader
import com.tejasjain.noir.core.designsystem.NoirSurfaceCard
import com.tejasjain.noir.core.designsystem.NoirTrackRow
import com.tejasjain.noir.domain.model.Song

@Composable
fun ArtistDetailScreen(
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 110.dp,
    viewModel: ArtistDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current
    val totalMins = (uiState.tracks.sumOf { it.durationMs } / 60_000L).toInt()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 14.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            NoirChip(
                label = "Back",
                selected = false,
                leadingIcon = Icons.Rounded.ChevronLeft,
                onClick = onBack
            )
        }

        item {
            BlurredHeroBanner(
                artworkUri = uiState.artworkUri,
                isCircularArtwork = true,
                badgeIcon = Icons.Rounded.CheckCircle,
                badgeLabel = "Verified Artist",
                title = uiState.artistName,
                subtitle = buildString {
                    append("${uiState.tracks.size} ")
                    append(if (uiState.tracks.size == 1) "track" else "tracks")
                    if (totalMins > 0) append(" • $totalMins min")
                    append(" • ${uiState.monthlyListeners}")
                }
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { viewModel.playAll(shuffle = false) },
                    enabled = uiState.tracks.isNotEmpty(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 11.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play Top Tracks", fontWeight = FontWeight.Bold)
                }

                NoirChip(
                    label = "Shuffle",
                    selected = false,
                    leadingIcon = Icons.Rounded.Shuffle,
                    onClick = { viewModel.playAll(shuffle = true) }
                )
            }
        }

        item {
            NoirSectionHeader(
                eyebrow = "Catalog Highlights",
                title = "Popular Releases",
                artworkUri = uiState.artworkUri
            )
        }

        if (uiState.tracks.isEmpty()) {
            item {
                NoirSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No tracks found for ${uiState.artistName}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = noirColors.textMuted,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            itemsIndexed(uiState.tracks, key = { _, song -> song.id }) { idx, song ->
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
                    onOpenAlbum = if (song.album.isNotBlank()) ({ onOpenAlbum(song.album) }) else null
                )
            }
        }

        if (uiState.similarArtists.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NoirSectionHeader(
                        eyebrow = "More To Discover",
                        title = "Similar Soundscapes"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(uiState.similarArtists, key = { it.name }) { artist ->
                            NoirArtistCard(
                                name = artist.name,
                                subtitle = "${artist.songs.size} tracks",
                                artworkUri = artist.artworkUri,
                                onClick = { onOpenArtist(artist.name) },
                                onPlayClick = {
                                    artist.songs.firstOrNull()?.let { viewModel.playSong(it, artist.songs) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AlbumDetailScreen(
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 110.dp,
    viewModel: AlbumDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current
    val totalMins = (uiState.tracks.sumOf { it.durationMs } / 60_000L).toInt()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 14.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            NoirChip(
                label = "Back",
                selected = false,
                leadingIcon = Icons.Rounded.ChevronLeft,
                onClick = onBack
            )
        }

        item {
            BlurredHeroBanner(
                artworkUri = uiState.artworkUri,
                isCircularArtwork = false,
                badgeIcon = Icons.Rounded.Album,
                badgeLabel = "Studio Album",
                title = uiState.albumTitle,
                subtitle = buildString {
                    append(uiState.artistName)
                    if (uiState.tracks.isNotEmpty()) {
                        append(" • ${uiState.tracks.size} ")
                        append(if (uiState.tracks.size == 1) "track" else "tracks")
                    }
                    if (totalMins > 0) append(" • $totalMins min")
                    if (uiState.year > 0) append(" • ${uiState.year}")
                },
                onSubtitleClick = if (uiState.artistName.isNotBlank()) ({ onOpenArtist(uiState.artistName) }) else null
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { viewModel.playAll(shuffle = false) },
                    enabled = uiState.tracks.isNotEmpty(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 11.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play Album", fontWeight = FontWeight.Bold)
                }

                NoirChip(
                    label = "Shuffle",
                    selected = false,
                    leadingIcon = Icons.Rounded.Shuffle,
                    onClick = { viewModel.playAll(shuffle = true) }
                )
            }
        }

        if (uiState.tracks.isEmpty()) {
            item {
                NoirSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No tracks found for ${uiState.albumTitle}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = noirColors.textMuted,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            itemsIndexed(uiState.tracks, key = { _, song -> song.id }) { idx, song ->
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
                    onOpenArtist = if (song.artist.isNotBlank()) ({ onOpenArtist(song.artist) }) else null
                )
            }
        }
    }
}

@Composable
fun BlurredHeroBanner(
    artworkUri: String?,
    isCircularArtwork: Boolean,
    badgeIcon: androidx.compose.ui.graphics.vector.ImageVector,
    badgeLabel: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    accentGradient: Brush? = null,
    onSubtitleClick: (() -> Unit)? = null
) {
    val noirColors = LocalNoirColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF121218),
        border = BorderStroke(1.dp, noirColors.borderMedium),
        shadowElevation = 6.dp
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 520.dp

            if (!artworkUri.isNullOrBlank()) {
                val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Modifier.blur(46.dp)
                } else {
                    Modifier.alpha(0.32f)
                }
                AsyncImage(
                    model = artworkUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .then(blurMod)
                )
            }

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        accentGradient ?: Brush.linearGradient(
                            colors = listOf(
                                Color(0x8C0A0A10),
                                Color(0xE00A0A10)
                            )
                        )
                    )
            )

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeroBannerArtwork(
                        artworkUri = artworkUri,
                        title = title,
                        isCircular = isCircularArtwork,
                        size = 132.dp
                    )
                    HeroBannerMeta(
                        badgeIcon = badgeIcon,
                        badgeLabel = badgeLabel,
                        title = title,
                        subtitle = subtitle,
                        centered = false,
                        onSubtitleClick = onSubtitleClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HeroBannerArtwork(
                        artworkUri = artworkUri,
                        title = title,
                        isCircular = isCircularArtwork,
                        size = 108.dp
                    )
                    HeroBannerMeta(
                        badgeIcon = badgeIcon,
                        badgeLabel = badgeLabel,
                        title = title,
                        subtitle = subtitle,
                        centered = true,
                        onSubtitleClick = onSubtitleClick
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroBannerArtwork(
    artworkUri: String?,
    title: String,
    isCircular: Boolean,
    size: androidx.compose.ui.unit.Dp
) {
    val shape = if (isCircular) CircleShape else RoundedCornerShape(22.dp)
    if (!artworkUri.isNullOrBlank()) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(Color(0x14FFFFFF))
                .border(1.5.dp, Color(0x38FFFFFF), shape),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = artworkUri,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(Color(0x18FFFFFF))
                .border(1.5.dp, Color(0x33FFFFFF), shape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isCircular) Icons.Rounded.Person else Icons.Rounded.Album,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(size * 0.44f)
            )
        }
    }
}

@Composable
private fun HeroBannerMeta(
    badgeIcon: androidx.compose.ui.graphics.vector.ImageVector,
    badgeLabel: String,
    title: String,
    subtitle: String,
    centered: Boolean,
    onSubtitleClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val noirColors = LocalNoirColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0x1FFFFFFF),
            contentColor = Color.White
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = noirColors.echoAccent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = badgeLabel.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
            }
        }

        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.78f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = if (onSubtitleClick != null) Modifier.clickable(onClick = onSubtitleClick) else Modifier
        )
    }
}

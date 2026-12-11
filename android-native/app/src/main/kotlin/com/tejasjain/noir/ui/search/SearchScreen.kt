package com.tejasjain.noir.ui.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirArtwork
import com.tejasjain.noir.core.designsystem.NoirChip
import com.tejasjain.noir.core.designsystem.NoirCircleButton
import com.tejasjain.noir.core.designsystem.NoirGlassCard
import com.tejasjain.noir.core.designsystem.NoirGroupedCard
import com.tejasjain.noir.core.designsystem.NoirGroupedDivider
import com.tejasjain.noir.core.designsystem.NoirPageHeader
import com.tejasjain.noir.core.designsystem.NoirSectionHeader
import com.tejasjain.noir.core.designsystem.NoirTrackRow
import com.tejasjain.noir.domain.model.Song

@Composable
fun SearchScreen(
    onOpenExplore: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    bottomContentPadding: Dp = 120.dp,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current
    val activeCategory = uiState.activeCategory
    val hasActiveView = activeCategory != null || query.isNotBlank()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val horizontalPadding = if (maxWidth >= 700.dp) 28.dp else 16.dp
        val genreColumns = when {
            maxWidth >= 960.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 16.dp,
                bottom = bottomContentPadding
            ),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // 1. Header
            item {
                NoirPageHeader(
                    eyebrow = if (activeCategory != null) "Genre & Vibe Discovery" else "JioSaavn & Device Library",
                    title = activeCategory?.label ?: "Search",
                    trailing = {
                        NoirCircleButton(
                            onClick = onOpenExplore,
                            contentDescription = "Browse Explore"
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Explore,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                )
            }

            // 2. Frosted Pill Search Field
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (hasActiveView) {
                        NoirCircleButton(
                            onClick = viewModel::clearToBrowse,
                            contentDescription = "Back to Browse Genres & Vibes"
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = viewModel::onQueryChange,
                        placeholder = { Text("Artists, songs, or albums") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = viewModel::clearToBrowse) {
                                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = noirColors.cardSurface,
                            unfocusedContainerColor = noirColors.cardSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = noirColors.borderMedium
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3. Idle Browse State (Genres Grid + Recents)
            if (!hasActiveView) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        NoirSectionHeader(
                            eyebrow = "Quick Discovery",
                            title = "Browse Genres & Vibes"
                        )

                        val rows = NOIR_GENRE_CATEGORIES.chunked(genreColumns)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowItems.forEach { category ->
                                        val globalIndex = NOIR_GENRE_CATEGORIES.indexOf(category)
                                        val tileArt = uiState.tileArtworks.getOrNull(globalIndex)
                                        GenreTileCard(
                                            category = category,
                                            artworkUri = tileArt,
                                            onClick = { viewModel.selectCategory(category) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(genreColumns - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        NoirSectionHeader(
                            eyebrow = "Your Search History",
                            title = "Recents",
                            actionLabel = if (uiState.recentTracks.isNotEmpty()) "Clear All" else null,
                            onAction = if (uiState.recentTracks.isNotEmpty()) viewModel::clearRecents else null
                        )

                        if (uiState.recentTracks.isEmpty()) {
                            NoirGroupedCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 36.dp, horizontal = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = noirColors.textMuted,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = "No recent tracks yet",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Songs you play will appear here for instant replay.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = noirColors.textMuted
                                    )
                                }
                            }
                        } else {
                            NoirGroupedCard {
                                uiState.recentTracks.forEachIndexed { idx, song ->
                                    if (idx > 0) NoirGroupedDivider()
                                    val isCurrent = playbackState.currentSong?.id == song.id
                                    val isLiked = song.id in uiState.likedIds

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.playSong(song, uiState.recentTracks) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        NoirArtwork(
                                            artworkUri = song.artworkUri,
                                            contentDescription = song.title,
                                            size = 46.dp,
                                            cornerRadius = 10.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = song.title,
                                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                                color = if (isCurrent) noirColors.echoAccent else MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Song • ${song.artist}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = noirColors.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { viewModel.toggleLike(song) }) {
                                            Icon(
                                                imageVector = if (isLiked) Icons.Rounded.CheckCircle else Icons.Rounded.FavoriteBorder,
                                                contentDescription = if (isLiked) "Saved" else "Save",
                                                tint = if (isLiked) noirColors.echoAccent else noirColors.textMuted,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // 4. Active Genre Banner
                if (activeCategory != null) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(28.dp),
                            border = BorderStroke(1.dp, Color(0x2EFFFFFF)),
                            shadowElevation = 6.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(activeCategory.startColor, activeCategory.endColor)
                                        )
                                    )
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (uiState.isGenreCuratedFallback) {
                                            "LIBRARY VIBE MIX"
                                        } else {
                                            "BROWSE GENRE"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                    Text(
                                        text = activeCategory.label,
                                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = activeCategory.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }

                                if (uiState.results.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Surface(
                                            onClick = { viewModel.playAllResults(shuffle = false) },
                                            shape = CircleShape,
                                            color = Color.White,
                                            contentColor = Color(0xFF09090D)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Text("Play All", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold))
                                            }
                                        }
                                        Surface(
                                            onClick = { viewModel.playAllResults(shuffle = true) },
                                            shape = CircleShape,
                                            color = Color(0x2EFFFFFF),
                                            contentColor = Color.White,
                                            border = BorderStroke(1.dp, Color(0x40FFFFFF))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Text("Shuffle", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Loading or Empty Search Results
                if (uiState.isLoading && uiState.results.isEmpty()) {
                    item {
                        NoirGroupedCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 44.dp, horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 2.6.dp,
                                    color = noirColors.echoAccent
                                )
                                Text(
                                    text = if (activeCategory != null) {
                                        "Loading ${activeCategory.label} tracks..."
                                    } else {
                                        "Searching music for “$query”..."
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                } else if (uiState.results.isEmpty()) {
                    item {
                        NoirGroupedCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 44.dp, horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = noirColors.textMuted,
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = uiState.errorMessage ?: if (query.isBlank()) {
                                        "No tracks found for this category"
                                    } else {
                                        "No results found for “$query”"
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                NoirChip(
                                    label = "Back to Browse Genres & Vibes",
                                    selected = false,
                                    onClick = viewModel::clearToBrowse
                                )
                            }
                        }
                    }
                } else {
                    // Top Result Glass Card (for text search)
                    val topResult = uiState.results.firstOrNull()
                    if (topResult != null && activeCategory == null) {
                        item {
                            val isTopCurrent = playbackState.currentSong?.id == topResult.id
                            val isTopPlaying = isTopCurrent && playbackState.isPlaying
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                NoirSectionHeader(
                                    eyebrow = "Best Match",
                                    title = "Top Result"
                                )
                                NoirGlassCard(
                                    onClick = { viewModel.playSong(topResult, uiState.results) },
                                    cornerRadius = 26.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        NoirArtwork(
                                            artworkUri = topResult.artworkUri,
                                            contentDescription = topResult.title,
                                            size = 82.dp,
                                            cornerRadius = 20.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = topResult.title,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = topResult.artist,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Surface(
                                                    shape = CircleShape,
                                                    color = noirColors.glassPill
                                                ) {
                                                    Text(
                                                        text = "SONG",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = noirColors.textMuted,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Surface(
                                            onClick = { viewModel.playSong(topResult, uiState.results) },
                                            modifier = Modifier.size(48.dp),
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                            shadowElevation = 4.dp
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                Icon(
                                                    imageVector = if (isTopPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = if (isTopPlaying) "Pause" else "Play",
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        NoirSectionHeader(
                            eyebrow = if (activeCategory != null) {
                                "${uiState.results.size} ${activeCategory.label} songs"
                            } else {
                                "${uiState.results.size} matches"
                            },
                            title = if (activeCategory != null) "${activeCategory.label} Tracks" else "Songs"
                        )
                    }

                    itemsIndexed(
                        items = uiState.results,
                        key = { _, song -> song.id }
                    ) { idx, song ->
                        NoirTrackRow(
                            song = song,
                            index = idx,
                            isCurrent = playbackState.currentSong?.id == song.id,
                            isPlaying = playbackState.isPlaying,
                            isLiked = song.id in uiState.likedIds,
                            onClick = { viewModel.playSong(song, uiState.results) },
                            onToggleLike = { viewModel.toggleLike(song) },
                            onAddToQueue = { viewModel.addToQueue(song) },
                            onPlayNext = { viewModel.playNext(song) },
                            onAddToPlaylist = { onAddToPlaylist(song) },
                            onOpenArtist = { onOpenArtist(song.artist) },
                            onOpenAlbum = if (song.album.isNotBlank()) ({ onOpenAlbum(song.album) }) else null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreTileCard(
    category: BrowseGenreCategory,
    artworkUri: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(92.dp),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color(0x24FFFFFF)),
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(category.startColor, category.endColor)))
        ) {
            if (!artworkUri.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .fillMaxWidth(0.58f)
                ) {
                    AsyncImage(
                        model = artworkUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.45f)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(category.startColor, Color.Transparent)
                                )
                            )
                    )
                }
            }

            Text(
                text = category.label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            )
        }
    }
}

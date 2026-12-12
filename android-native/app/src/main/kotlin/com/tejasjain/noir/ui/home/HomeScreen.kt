package com.tejasjain.noir.ui.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirArtistCard
import com.tejasjain.noir.core.designsystem.NoirChip
import com.tejasjain.noir.core.designsystem.NoirChipRow
import com.tejasjain.noir.core.designsystem.NoirCircleButton
import com.tejasjain.noir.core.designsystem.NoirMusicCard
import com.tejasjain.noir.core.designsystem.NoirPageHeader
import com.tejasjain.noir.core.designsystem.NoirSectionHeader
import com.tejasjain.noir.core.designsystem.NoirSurfaceCard
import com.tejasjain.noir.core.designsystem.NoirTopBrandBar
import com.tejasjain.noir.core.designsystem.NoirTrackRow
import com.tejasjain.noir.domain.model.Song

@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenRecent: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenMusicFlow: () -> Unit = {},
    onOpenEchoFind: () -> Unit = {},
    onOpenAudioLab: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenAiCurator: () -> Unit = {},
    onOpenInterests: () -> Unit = {},
    bottomContentPadding: Dp = 120.dp,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            viewModel.scanLocalAudio(silentIfEmpty = false)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, audioPermission) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAudioPermission = ContextCompat.checkSelfPermission(
                    context,
                    audioPermission
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Silently index device audio as an additional source if permission is already granted
    LaunchedEffect(hasAudioPermission) {
        if (hasAudioPermission && uiState.localSongs.isEmpty()) {
            viewModel.scanLocalAudio(silentIfEmpty = true)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val horizontalPadding = if (maxWidth >= 700.dp) 28.dp else 16.dp
        val cardWidth = if (maxWidth >= 700.dp) 184.dp else 164.dp
        val heroEndPadding = if (maxWidth >= 700.dp) 180.dp else 52.dp
        val isBusy = uiState.isLoadingDiscovery || uiState.isScanning

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 10.dp,
                bottom = bottomContentPadding
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // 1. Compact NOIR Brand Bar
            item {
                NoirTopBrandBar(
                    onOpenRecent = onOpenRecent,
                    onOpenSettings = onOpenSettings,
                    extraAction = {
                        NoirCircleButton(
                            onClick = { viewModel.refreshDiscovery(hasAudioPermission) },
                            contentDescription = "Discover fresh music",
                            accentActive = isBusy
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh discovery",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                )
            }

            // 2. Echo Bold Display Header
            item {
                NoirPageHeader(
                    eyebrow = if (uiState.listenerName != null) {
                        "Welcome back, ${uiState.listenerName}"
                    } else {
                        "NOIR Soundscape"
                    },
                    title = if (uiState.listenerName != null) "Listen Now" else "Discover Music",
                    trailing = {
                        NoirChip(
                            label = if (uiState.isLoadingDiscovery) "Loading..." else "Discover Fresh",
                            selected = false,
                            leadingIcon = Icons.Rounded.Refresh,
                            onClick = { viewModel.refreshDiscovery(hasAudioPermission) }
                        )
                    }
                )
            }

            // 3. Echo Mood Filter Chips Strip
            item {
                NoirChipRow {
                    HomeMood.entries.forEach { mood ->
                        NoirChip(
                            label = mood.label,
                            selected = uiState.selectedMood == mood,
                            leadingIcon = if (mood == HomeMood.FOR_YOU) Icons.Rounded.AutoAwesome else null,
                            onClick = { viewModel.selectMood(mood) }
                        )
                    }
                }
            }

            // 3b. Echo-Music Feature Quick-Launch Strip
            item {
                NoirChipRow {
                    NoirChip(
                        label = "Music Flow",
                        selected = false,
                        leadingIcon = Icons.Rounded.Whatshot,
                        onClick = onOpenMusicFlow
                    )
                    NoirChip(
                        label = "Echo Find",
                        selected = false,
                        leadingIcon = Icons.Rounded.Mic,
                        onClick = onOpenEchoFind
                    )
                    NoirChip(
                        label = "Audio Lab",
                        selected = false,
                        leadingIcon = Icons.Rounded.GraphicEq,
                        onClick = onOpenAudioLab
                    )
                    NoirChip(
                        label = "AI Mix",
                        selected = false,
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        onClick = onOpenAiCurator
                    )
                    NoirChip(
                        label = "Stats & Wrapped",
                        selected = false,
                        leadingIcon = Icons.Rounded.BarChart,
                        onClick = onOpenStats
                    )
                    NoirChip(
                        label = "Taste DNA",
                        selected = uiState.shouldPromptInterests,
                        leadingIcon = Icons.Rounded.Tune,
                        onClick = onOpenInterests
                    )
                }
            }

            // 3c. Live Weather Mood Banner
            uiState.weatherMood?.let { weather ->
                item {
                    NoirSurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = viewModel::playWeatherVibe,
                        cornerRadius = 22.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = weather.emoji,
                                    style = MaterialTheme.typography.headlineMedium
                                )
                                Column {
                                    Text(
                                        text = "${weather.city} • ${weather.temperatureC.toInt()}°C • ${weather.condition}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = noirColors.echoAccent
                                    )
                                    Text(
                                        text = "Play ${weather.moodTag} Vibe",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play Weather Vibe", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Optional scan or API status message
            if (!uiState.scanMessage.isNullOrBlank()) {
                item {
                    NoirSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = uiState.scanMessage ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // Initial Online Loading Card
            if (uiState.isLoadingDiscovery && uiState.songs.isEmpty()) {
                item {
                    NoirSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.4.dp,
                                color = noirColors.echoAccent
                            )
                            Column {
                                Text(
                                    text = "Loading online music discovery...",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Fetching trending charts, new releases, and personalized tracks from JioSaavn.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = noirColors.textMuted
                                )
                            }
                        }
                    }
                }
            }

            // Online discovery error fallback banner (only if no tracks loaded yet)
            if (!uiState.isLoadingDiscovery && uiState.songs.isEmpty()) {
                item {
                    NoirSurfaceCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = noirColors.echoAccent,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "Unable to load online discovery",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = uiState.discoveryError
                                    ?: "Check your internet connection and tap Retry to load JioSaavn charts.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { viewModel.refreshDiscovery(hasAudioPermission) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text("Retry", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (!uiState.discoveryError.isNullOrBlank() && uiState.songs.isNotEmpty()) {
                item {
                    NoirSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = uiState.discoveryError ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = noirColors.textMuted,
                                modifier = Modifier.weight(1f)
                            )
                            NoirChip(
                                label = "Retry",
                                selected = false,
                                onClick = { viewModel.refreshDiscovery(hasAudioPermission) }
                            )
                        }
                    }
                }
            }

            // Active Mood Mix Shelf
            if (uiState.selectedMood != HomeMood.FOR_YOU) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        NoirSectionHeader(
                            eyebrow = "Mood Mix",
                            title = "${uiState.selectedMood.label} Picks",
                            artworkUri = uiState.moodTracks.firstOrNull()?.artworkUri,
                            actionLabel = "Show All",
                            onAction = { viewModel.selectMood(HomeMood.FOR_YOU) }
                        )

                        if (uiState.isMoodLoading && uiState.moodTracks.isEmpty()) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = noirColors.echoAccent
                                )
                                Text(
                                    text = "Curating ${uiState.selectedMood.label} tracks...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = noirColors.textMuted
                                )
                            }
                        } else if (uiState.moodTracks.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(uiState.moodTracks, key = { "mood_${it.id}" }) { song ->
                                    NoirMusicCard(
                                        song = song,
                                        isCurrent = playbackState.currentSong?.id == song.id,
                                        isPlaying = playbackState.isPlaying,
                                        isLiked = song.id in uiState.likedIds,
                                        onClick = { viewModel.playSong(song, uiState.moodTracks) },
                                        onToggleLike = { viewModel.toggleLike(song) },
                                        onPlayNext = { viewModel.playNext(song) },
                                        onAddToQueue = { viewModel.addToQueue(song) },
                                        onAddToPlaylist = { onAddToPlaylist(song) },
                                        onOpenArtist = { onOpenArtist(song.artist) },
                                        onOpenAlbum = if (song.album.isNotBlank()) ({ onOpenAlbum(song.album) }) else null,
                                        modifier = Modifier.width(cardWidth)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Peeking Hero Spotlight Carousel
            if (uiState.heroSlides.isNotEmpty()) {
                item {
                    val pagerState = rememberPagerState(pageCount = { uiState.heroSlides.size })
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(end = heroEndPadding),
                        pageSpacing = 14.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                        val slide = uiState.heroSlides[page]
                        val isSlideCurrent = playbackState.currentSong?.id == slide.id
                        val isSlidePlaying = isSlideCurrent && playbackState.isPlaying
                        val isSlideLiked = slide.id in uiState.likedIds

                        HeroSpotlightSlideCard(
                            song = slide,
                            isFirst = page == 0,
                            isPlaying = isSlidePlaying,
                            isLiked = isSlideLiked,
                            onPlayClick = { viewModel.playSong(slide, (uiState.heroSlides + uiState.trendingTracks).distinctBy { it.id }) },
                            onToggleLike = { viewModel.toggleLike(slide) }
                        )
                    }
                }
            }

            // 4b. Personalized My Taste Mix Shelf
            if (uiState.tasteMixTracks.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        NoirSectionHeader(
                            artworkUri = uiState.tasteMixTracks.firstOrNull()?.artworkUri,
                            eyebrow = "Echo Brain · Tailored For You",
                            title = "My Taste Mix",
                            actionLabel = "Refresh Mix",
                            onAction = viewModel::refreshTasteMix
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(uiState.tasteMixTracks, key = { "taste_${it.id}" }) { song ->
                                NoirMusicCard(
                                    song = song,
                                    isCurrent = playbackState.currentSong?.id == song.id,
                                    isPlaying = playbackState.isPlaying,
                                    isLiked = song.id in uiState.likedIds,
                                    onClick = { viewModel.playSong(song, uiState.tasteMixTracks) },
                                    onToggleLike = { viewModel.toggleLike(song) },
                                    onPlayNext = { viewModel.playNext(song) },
                                    onAddToQueue = { viewModel.addToQueue(song) },
                                    onAddToPlaylist = { onAddToPlaylist(song) },
                                    onOpenArtist = { onOpenArtist(song.artist) },
                                    onOpenAlbum = if (song.album.isNotBlank()) ({ onOpenAlbum(song.album) }) else null,
                                    modifier = Modifier.width(cardWidth)
                                )
                            }
                        }
                    }
                }
            }

            // 5. Trending Now
            if (uiState.trendingTracks.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        NoirSectionHeader(
                            artworkUri = uiState.trendingTracks.firstOrNull()?.artworkUri,
                            eyebrow = "Live Music Charts",
                            title = "Trending Now",
                            actionLabel = "Explore All",
                            onAction = onOpenExplore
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
                                    modifier = Modifier.width(cardWidth)
                                )
                            }
                        }
                    }
                }
            }

            // 6. Fresh Drops / New Releases
            if (uiState.newReleases.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        NoirSectionHeader(
                            artworkUri = uiState.newReleases.firstOrNull()?.artworkUri,
                            eyebrow = "Fresh Drops & Releases",
                            title = "New Releases"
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
                                    modifier = Modifier.width(cardWidth)
                                )
                            }
                        }
                    }
                }
            }

            // 7. Recommended For You
            if (uiState.recommendedTracks.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        NoirSectionHeader(
                            artworkUri = uiState.recommendedTracks.firstOrNull()?.artworkUri,
                            eyebrow = "Curated Discovery",
                            title = "Picked For You"
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(uiState.recommendedTracks, key = { "rec_${it.id}" }) { song ->
                                NoirMusicCard(
                                    song = song,
                                    isCurrent = playbackState.currentSong?.id == song.id,
                                    isPlaying = playbackState.isPlaying,
                                    isLiked = song.id in uiState.likedIds,
                                    onClick = { viewModel.playSong(song, uiState.recommendedTracks) },
                                    onToggleLike = { viewModel.toggleLike(song) },
                                    onPlayNext = { viewModel.playNext(song) },
                                    onAddToQueue = { viewModel.addToQueue(song) },
                                    onAddToPlaylist = { onAddToPlaylist(song) },
                                    onOpenArtist = { onOpenArtist(song.artist) },
                                    onOpenAlbum = if (song.album.isNotBlank()) ({ onOpenAlbum(song.album) }) else null,
                                    modifier = Modifier.width(cardWidth)
                                )
                            }
                        }
                    }
                }
            }

            // 8. Popular Artists
            if (uiState.popularArtists.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        NoirSectionHeader(
                            eyebrow = "Featured Creators",
                            title = "Popular Artists"
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(uiState.popularArtists, key = { "artist_${it.name}" }) { artistGroup ->
                                NoirArtistCard(
                                    name = artistGroup.name,
                                    subtitle = "${artistGroup.songs.size} ${if (artistGroup.songs.size == 1) "track" else "tracks"}",
                                    artworkUri = artistGroup.artworkUri,
                                    onClick = { onOpenArtist(artistGroup.name) },
                                    onPlayClick = {
                                        artistGroup.songs.firstOrNull()?.let {
                                            viewModel.playSong(it, artistGroup.songs)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 9. Recently Played Shelf
            if (uiState.recentHistory.isNotEmpty()) {
                item {
                    val distinctRecent = uiState.recentHistory.map { it.song }.distinctBy { it.id }
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        NoirSectionHeader(
                            artworkUri = distinctRecent.firstOrNull()?.artworkUri,
                            eyebrow = "Jump Back In",
                            title = "Recently Played",
                            actionLabel = "View All",
                            onAction = onOpenRecent
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(distinctRecent, key = { "recent_${it.id}" }) { song ->
                                NoirMusicCard(
                                    song = song,
                                    isCurrent = playbackState.currentSong?.id == song.id,
                                    isPlaying = playbackState.isPlaying,
                                    isLiked = song.id in uiState.likedIds,
                                    onClick = { viewModel.playSong(song, distinctRecent) },
                                    onToggleLike = { viewModel.toggleLike(song) },
                                    onPlayNext = { viewModel.playNext(song) },
                                    onAddToQueue = { viewModel.addToQueue(song) },
                                    onAddToPlaylist = { onAddToPlaylist(song) },
                                    onOpenArtist = { onOpenArtist(song.artist) },
                                    onOpenAlbum = if (song.album.isNotBlank()) ({ onOpenAlbum(song.album) }) else null,
                                    modifier = Modifier.width(cardWidth)
                                )
                            }
                        }
                    }
                }
            }

            // 10. Optional Local Device Audio Section (Secondary source)
            if (uiState.localSongs.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "ON THIS DEVICE",
                                style = MaterialTheme.typography.labelMedium,
                                color = noirColors.textMuted
                            )
                            Text(
                                text = "Local Audio (${uiState.localSongs.size})",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NoirCircleButton(
                                onClick = {
                                    val shuffled = uiState.localSongs.shuffled()
                                    viewModel.playSong(shuffled.first(), shuffled)
                                },
                                contentDescription = "Shuffle local tracks"
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Button(
                                onClick = { viewModel.playSong(uiState.localSongs.first(), uiState.localSongs) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Play Local", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                itemsIndexed(
                    items = uiState.localSongs,
                    key = { _, song -> "local_${song.id}" }
                ) { idx, song ->
                    NoirTrackRow(
                        song = song,
                        index = idx,
                        isCurrent = playbackState.currentSong?.id == song.id,
                        isPlaying = playbackState.isPlaying,
                        isLiked = song.id in uiState.likedIds,
                        onClick = { viewModel.playSong(song, uiState.localSongs) },
                        onToggleLike = { viewModel.toggleLike(song) },
                        onAddToQueue = { viewModel.addToQueue(song) },
                        onPlayNext = { viewModel.playNext(song) },
                        onAddToPlaylist = { onAddToPlaylist(song) },
                        onOpenArtist = { onOpenArtist(song.artist) },
                        onOpenAlbum = if (song.album.isNotBlank()) ({ onOpenAlbum(song.album) }) else null
                    )
                }
            } else {
                item {
                    NoirSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = noirColors.textMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Local Device Audio",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = if (hasAudioPermission) {
                                            "Scan device folders for offline MP3, FLAC, or M4A tracks"
                                        } else {
                                            "Optional: grant audio permission to include offline files"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = noirColors.textMuted
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            NoirChip(
                                label = if (hasAudioPermission) "Scan" else "Allow",
                                selected = false,
                                onClick = {
                                    if (hasAudioPermission) {
                                        viewModel.scanLocalAudio(silentIfEmpty = false)
                                    } else {
                                        permissionLauncher.launch(audioPermission)
                                    }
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
private fun HeroSpotlightSlideCard(
    song: Song,
    isFirst: Boolean,
    isPlaying: Boolean,
    isLiked: Boolean,
    onPlayClick: () -> Unit,
    onToggleLike: () -> Unit
) {
    val noirColors = LocalNoirColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(256.dp)
            .clickable(onClick = onPlayClick),
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF14141A),
        border = BorderStroke(1.dp, noirColors.borderMedium),
        shadowElevation = 6.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF281820), Color(0xFF12121A))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier.size(72.dp)
                )
            }

            if (!song.artworkUri.isNullOrBlank()) {
                AsyncImage(
                    model = song.artworkUri,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x2406060A),
                                Color(0x8806060A),
                                Color(0xF006060A)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0x850A0A0E),
                    border = BorderStroke(1.dp, Color(0x29FFFFFF))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = noirColors.echoAccent,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (isFirst) "FEATURED SPOTLIGHT" else "QUICK PICK",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(song.artist)
                            if (song.album.isNotBlank()) append(" • ${song.album}")
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = onPlayClick,
                            shape = CircleShape,
                            color = Color.White,
                            contentColor = Color(0xFF09090D),
                            shadowElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = if (isPlaying) "Pause" else "Play",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0x2EFFFFFF))
                                .border(1.dp, Color(0x33FFFFFF), CircleShape)
                                .clickable(onClick = onToggleLike),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (isLiked) "Saved" else "Like",
                                tint = if (isLiked) noirColors.echoAccent else Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

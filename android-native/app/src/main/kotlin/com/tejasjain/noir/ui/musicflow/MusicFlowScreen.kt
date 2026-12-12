package com.tejasjain.noir.ui.musicflow

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.tejasjain.noir.core.designsystem.AudioSpectrumVisualizer
import com.tejasjain.noir.core.designsystem.BeatReactiveAuroraBackdrop
import com.tejasjain.noir.core.designsystem.HeartBurstButton
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirCircleButton
import com.tejasjain.noir.core.designsystem.SquigglySlider
import com.tejasjain.noir.core.util.ArtworkColorExtractor
import com.tejasjain.noir.core.util.ArtworkPalette
import com.tejasjain.noir.data.download.OfflineDownloadManager
import com.tejasjain.noir.data.stats.ListeningStatsRepository
import com.tejasjain.noir.domain.model.LyricLine
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.domain.repository.LibraryRepository
import com.tejasjain.noir.domain.repository.LyricsRepository
import com.tejasjain.noir.domain.repository.MusicRepository
import com.tejasjain.noir.domain.repository.PreferencesRepository
import com.tejasjain.noir.network.lyrics.LrcParser
import com.tejasjain.noir.network.odesli.OdesliShareService
import com.tejasjain.noir.playback.BeatAnalyzerEngine
import com.tejasjain.noir.playback.BeatSnapshot
import com.tejasjain.noir.playback.PlaybackState
import com.tejasjain.noir.playback.PlayerController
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
class MusicFlowViewModel @Inject constructor(
    private val statsRepository: ListeningStatsRepository,
    private val musicRepository: MusicRepository,
    private val libraryRepository: LibraryRepository,
    private val lyricsRepository: LyricsRepository,
    private val downloadManager: OfflineDownloadManager,
    private val odesliShareService: OdesliShareService,
    private val playerController: PlayerController,
    private val beatAnalyzerEngine: BeatAnalyzerEngine,
    preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val _feed = MutableStateFlow<List<Song>>(emptyList())
    val feed: StateFlow<List<Song>> = _feed.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _currentLyrics = MutableStateFlow<List<LyricLine>>(emptyList())
    val currentLyrics: StateFlow<List<LyricLine>> = _currentLyrics.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState
    val beatSnapshot: StateFlow<BeatSnapshot> = beatAnalyzerEngine.snapshot
    val likedIds: StateFlow<Set<String>> = libraryRepository.observeLikedSongs()
        .map { list -> list.mapTo(mutableSetOf()) { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptySet())
    val downloadedIds: StateFlow<Set<String>> = downloadManager.downloadedIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptySet())
    val preferences = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), com.tejasjain.noir.domain.model.UserPreferences())

    init {
        loadFlowFeed()
    }

    fun loadFlowFeed() {
        viewModelScope.launch {
            _isLoading.value = true
            val taste = runCatching { statsRepository.buildMyTasteMix(25) }.getOrDefault(emptyList())
            val discovery = musicRepository.observeOnlineDiscovery().value.allTracks
            val combined = (taste + discovery).distinctBy { it.id }.filter { it.isPlayable }
            _feed.value = combined.ifEmpty {
                musicRepository.searchOnlineMusic("trending hits 2025", 20).getOrDefault(emptyList())
            }
            _isLoading.value = false
        }
    }

    fun playFlowTrack(index: Int) {
        val list = _feed.value
        val song = list.getOrNull(index) ?: return
        val currentId = playbackState.value.currentSong?.id
        if (currentId != song.id) {
            playerController.playSong(song, list)
        }
        loadLyricsFor(song)
    }

    private fun loadLyricsFor(song: Song) {
        viewModelScope.launch {
            _currentLyrics.value = emptyList()
            val doc = lyricsRepository.getLyricsForSong(song).getOrNull()
            _currentLyrics.value = doc?.syncedLines.orEmpty()
        }
    }

    fun togglePlayPause() = playerController.togglePlayPause()

    fun seekToFraction(fraction: Float) {
        val dur = playbackState.value.durationMs
        if (dur > 0L) playerController.seekTo((dur * fraction).toLong())
    }

    fun toggleLike(song: Song, onlyIfNotLiked: Boolean = false) {
        viewModelScope.launch {
            if (onlyIfNotLiked && song.id in likedIds.value) return@launch
            libraryRepository.toggleLike(song)
        }
    }

    fun downloadSong(song: Song) {
        viewModelScope.launch { downloadManager.downloadSong(song) }
    }

    fun addToQueue(song: Song) = playerController.addToQueue(song)

    fun shareSong(context: android.content.Context, song: Song) {
        viewModelScope.launch {
            val links = odesliShareService.resolveShareLinks(song)
            odesliShareService.launchShareSheet(context, song, links)
        }
    }
}

@Composable
fun MusicFlowScreen(
    onBack: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenSongDna: (Song) -> Unit,
    viewModel: MusicFlowViewModel = hiltViewModel()
) {
    val feed by viewModel.feed.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val beat by viewModel.beatSnapshot.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedIds.collectAsStateWithLifecycle()
    val downloadedIds by viewModel.downloadedIds.collectAsStateWithLifecycle()
    val syncedLyrics by viewModel.currentLyrics.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val noirColors = LocalNoirColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    if (isLoading && feed.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = noirColors.echoAccent)
        }
        return
    }

    if (feed.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("No Music Flow tracks loaded.", style = MaterialTheme.typography.titleMedium)
                NoirCircleButton(onClick = onBack, contentDescription = "Back") {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                }
            }
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { feed.size })

    LaunchedEffect(pagerState.currentPage, feed.size) {
        viewModel.playFlowTrack(pagerState.currentPage)
    }

    val activeSong = feed.getOrNull(pagerState.currentPage) ?: feed.first()
    var palette by remember {
        mutableStateOf(ArtworkPalette(noirColors.echoAccent, Color(0xFF6B0F26), Color(0xFF1F060D)))
    }
    LaunchedEffect(activeSong.artworkUri) {
        palette = ArtworkColorExtractor.extractPalette(activeSong.artworkUri)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BeatReactiveAuroraBackdrop(
            palette = palette,
            beat = beat,
            isPlaying = playbackState.isPlaying,
            enabled = prefs.beatReactiveLighting
        )

        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val song = feed[page]
            val isThisCurrent = playbackState.currentSong?.id == song.id
            val isLiked = song.id in likedIds
            val isDownloaded = song.id in downloadedIds
            var showDoubleTapHeart by remember { mutableStateOf(false) }
            val doubleHeartScale = remember { Animatable(0f) }

            LaunchedEffect(showDoubleTapHeart) {
                if (showDoubleTapHeart) {
                    doubleHeartScale.snapTo(0.4f)
                    doubleHeartScale.animateTo(1.35f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                    doubleHeartScale.animateTo(0f, tween(260))
                    showDoubleTapHeart = false
                }
            }

            val activeLyricIdx = if (isThisCurrent && syncedLyrics.isNotEmpty()) {
                LrcParser.findActiveLineIndex(syncedLyrics, playbackState.positionMs)
            } else -1
            val currentLyricText = syncedLyrics.getOrNull(activeLyricIdx)?.text

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(song.id) {
                        detectTapGestures(
                            onDoubleTap = {
                                showDoubleTapHeart = true
                                viewModel.toggleLike(song, onlyIfNotLiked = true)
                            },
                            onTap = { viewModel.togglePlayPause() }
                        )
                    }
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NoirCircleButton(onClick = onBack, contentDescription = "Back") {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    }
                    Surface(
                        shape = CircleShape,
                        color = noirColors.glassSurface,
                        border = BorderStroke(1.dp, noirColors.borderMedium)
                    ) {
                        Text(
                            text = "MUSIC FLOW • ${page + 1}/${feed.size}",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = noirColors.echoAccent
                        )
                    }
                    Spacer(Modifier.size(40.dp))
                }

                // Center Artwork + Live Lyric Capsule + Spectrum
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(end = 56.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AnimatedVisibility(
                        visible = !currentLyricText.isNullOrBlank(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = noirColors.glassSurfaceStrong,
                            border = BorderStroke(1.dp, noirColors.echoAccentBorder),
                            modifier = Modifier.clickable(onClick = onOpenLyrics)
                        ) {
                            Text(
                                text = currentLyricText.orEmpty(),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val artPulse = 1f + beat.beatPulse * 0.045f
                    Surface(
                        modifier = Modifier
                            .size(265.dp)
                            .scale(artPulse),
                        shape = RoundedCornerShape(28.dp),
                        color = noirColors.cardElevated,
                        shadowElevation = 24.dp,
                        border = BorderStroke(1.5.dp, palette.primary.copy(alpha = 0.5f))
                    ) {
                        AsyncImage(
                            model = song.artworkUri,
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    AudioSpectrumVisualizer(
                        bars = if (isThisCurrent) beat.spectrumBars else List(24) { 0.06f },
                        primaryColor = palette.primary,
                        secondaryColor = noirColors.echoAccent,
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .height(34.dp),
                        mirrored = true
                    )
                }

                // Double-tap Heart Pop
                if (doubleHeartScale.value > 0.05f) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = noirColors.echoAccent,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(110.dp)
                            .scale(doubleHeartScale.value)
                            .alpha((doubleHeartScale.value / 1.35f).coerceIn(0f, 1f))
                    )
                }

                // Right Vertical Action Rail
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 94.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HeartBurstButton(
                        isLiked = isLiked,
                        onToggle = { viewModel.toggleLike(song) },
                        accentColor = noirColors.echoAccent,
                        inactiveTint = Color.White,
                        iconSize = 28.dp
                    )
                    NoirCircleButton(onClick = onOpenLyrics, contentDescription = "Lyrics") {
                        Icon(Icons.Rounded.Lyrics, contentDescription = null)
                    }
                    NoirCircleButton(onClick = { onOpenSongDna(song) }, contentDescription = "Song DNA") {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                    }
                    NoirCircleButton(onClick = { viewModel.downloadSong(song) }, contentDescription = "Download") {
                        Icon(
                            imageVector = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                            contentDescription = null,
                            tint = if (isDownloaded) noirColors.echoAccent else MaterialTheme.colorScheme.onBackground
                        )
                    }
                    NoirCircleButton(onClick = { viewModel.addToQueue(song) }, contentDescription = "Queue") {
                        Icon(Icons.Rounded.QueueMusic, contentDescription = null)
                    }
                    NoirCircleButton(onClick = { viewModel.shareSong(context, song) }, contentDescription = "Share") {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                    }
                }

                // Bottom Track Info + Squiggly Scrubber + Play/Pause
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = song.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .clickable { scope.launch { viewModel.togglePlayPause() } },
                            shape = CircleShape,
                            color = noirColors.echoAccent
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isThisCurrent && playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }

                    val progress = if (isThisCurrent && playbackState.durationMs > 0L) {
                        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    SquigglySlider(
                        value = progress,
                        onValueChange = { viewModel.seekToFraction(it) },
                        onValueChangeFinished = {},
                        isPlaying = isThisCurrent && playbackState.isPlaying,
                        squigglyEnabled = prefs.squigglySliderEnabled,
                        activeColor = noirColors.echoAccent,
                        inactiveColor = Color.White.copy(alpha = 0.25f)
                    )
                }
            }
        }
    }
}

package com.tejasjain.noir.ui.player

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription as semanticsContentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.tejasjain.noir.core.designsystem.AudioSpectrumVisualizer
import com.tejasjain.noir.core.designsystem.BeatReactiveAuroraBackdrop
import com.tejasjain.noir.core.designsystem.HeartBurstButton
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirArtwork
import com.tejasjain.noir.core.designsystem.NoirEqualizerIndicator
import com.tejasjain.noir.core.designsystem.NoirPalette
import com.tejasjain.noir.core.designsystem.NoirSegmentedControl
import com.tejasjain.noir.core.designsystem.NoirSegmentedItem
import com.tejasjain.noir.core.designsystem.SquigglySlider
import com.tejasjain.noir.core.designsystem.noirBouncyPress
import com.tejasjain.noir.core.util.ArtworkColorExtractor
import com.tejasjain.noir.core.util.ArtworkPalette
import com.tejasjain.noir.core.util.TimeFormatter
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.playback.AudioPipelineInfo
import com.tejasjain.noir.playback.PlaybackState
import com.tejasjain.noir.playback.RepeatMode
import com.tejasjain.noir.ui.lyrics.EchoLyricLineRow
import com.tejasjain.noir.ui.lyrics.LyricsUiState
import com.tejasjain.noir.ui.lyrics.LyricsViewModel
import kotlin.math.abs

private enum class NowPlayingTab {
    SONG,
    LYRICS,
    AMBIENT
}

@Composable
fun NowPlayingScreen(
    onBack: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenAudioLab: () -> Unit = {},
    onOpenSongDna: (Song) -> Unit = {},
    viewModel: PlayerViewModel = hiltViewModel(),
    lyricsViewModel: LyricsViewModel = hiltViewModel()
) {
    val state by viewModel.playbackState.collectAsStateWithLifecycle()
    val beat by viewModel.beatSnapshot.collectAsStateWithLifecycle()
    val pipeline by viewModel.pipelineInfo.collectAsStateWithLifecycle()
    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val downloadedIds by viewModel.downloadedIds.collectAsStateWithLifecycle()
    val downloadProgress by viewModel.downloadProgress.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isLiked by viewModel.isCurrentSongLiked.collectAsStateWithLifecycle()
    val autoplayEnabled by viewModel.autoplayEnabled.collectAsStateWithLifecycle()
    val lyricsState by lyricsViewModel.uiState.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current
    val context = LocalContext.current
    val song = state.currentSong

    var selectedTab by rememberSaveable { mutableStateOf(NowPlayingTab.SONG) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var palette by remember {
        mutableStateOf(
            ArtworkPalette(
                primary = Color(0xFFFF1E42),
                secondary = Color(0xFF7E1228),
                ambient = Color(0xFF280812)
            )
        )
    }

    LaunchedEffect(song?.artworkUri) {
        palette = ArtworkColorExtractor.extractPalette(song?.artworkUri)
    }

    LaunchedEffect(actionMessage) {
        if (actionMessage != null) {
            kotlinx.coroutines.delay(3_200L)
            viewModel.clearActionMessage()
        }
    }

    val durationFloat = state.durationMs.coerceAtLeast(1L).toFloat()
    val sliderPos = if (isScrubbing) scrubValue else state.positionMs.toFloat().coerceIn(0f, durationFloat)

    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
    val cycleSpeed = {
        val nextIdx = (speeds.indexOfFirst { abs(it - state.playbackSpeed) < 0.05f } + 1) % speeds.size
        viewModel.setPlaybackSpeed(speeds[nextIdx])
    }

    val spinTransition = rememberInfiniteTransition(label = "vinylSpin")
    val spinAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing), AnimRepeatMode.Restart),
        label = "spin"
    )
    val artworkPulse by animateFloatAsState(
        targetValue = if (state.isPlaying && prefs.beatReactiveLighting) 1f + beat.beatPulse * 0.035f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "artPulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF09090D))
    ) {
        BeatReactiveAuroraBackdrop(
            palette = palette,
            beat = beat,
            isPlaying = state.isPlaying,
            enabled = prefs.beatReactiveLighting
        )

        // Blurred Ambient Artwork Backdrop
        if (song?.artworkUri != null) {
            val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(72.dp).alpha(0.38f)
            } else {
                Modifier.alpha(0.24f)
            }
            AsyncImage(
                model = song.artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurMod)
            )
        }

        // Echo Dark Crimson + Obsidian Radial Scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x77140C10),
                            Color(0xAD09090D),
                            Color(0xEC08080C)
                        )
                    )
                )
        )

        if (song == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color(0x1FFFFFFF),
                    contentColor = Color.White,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close")
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "No track playing",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Select a track from Home or Search to begin playback.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
            }
            return@Box
        }

        if (selectedTab == NowPlayingTab.AMBIENT) {
            AmbientCinemaContent(
                song = song,
                state = state,
                isLiked = isLiked,
                lyricsState = lyricsState,
                sliderPos = sliderPos,
                durationFloat = durationFloat,
                squigglyEnabled = prefs.squigglySliderEnabled,
                accentColor = noirColors.echoAccent,
                onScrubChange = {
                    isScrubbing = true
                    scrubValue = it
                },
                onScrubFinished = {
                    viewModel.seekTo(scrubValue.toLong())
                    isScrubbing = false
                },
                onSeekMs = lyricsViewModel::seekToMs,
                onRetryLyrics = lyricsViewModel::retry,
                onTogglePlayPause = viewModel::togglePlayPause,
                onPrevious = viewModel::skipToPrevious,
                onNext = viewModel::skipToNext,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onToggleLike = viewModel::toggleLikeCurrent,
                onOpenArtist = { onOpenArtist(song.artist) },
                onExitAmbient = { selectedTab = NowPlayingTab.SONG }
            )
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Sticky Header with Echo Segmented Pill Switcher (Song | Lyrics | Ambient)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerGlassCircleButton(
                    onClick = onBack,
                    contentDescription = "Minimize player"
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }

                NoirSegmentedControl(
                    items = listOf(
                        NoirSegmentedItem(NowPlayingTab.SONG, "Song", Icons.Rounded.MusicNote),
                        NoirSegmentedItem(NowPlayingTab.LYRICS, "Lyrics", Icons.AutoMirrored.Rounded.FormatAlignLeft),
                        NoirSegmentedItem(NowPlayingTab.AMBIENT, "Ambient", Icons.Rounded.AutoAwesome)
                    ),
                    selected = selectedTab,
                    onSelect = { selectedTab = it },
                    darkGlassOverride = true,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                        .widthIn(max = 340.dp)
                )

                PlayerGlassCircleButton(
                    onClick = { onAddToPlaylist(song) },
                    contentDescription = "Add to playlist"
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = !actionMessage.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    onClick = viewModel::clearActionMessage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 2.dp),
                    shape = CircleShape,
                    color = noirColors.echoAccentSoft,
                    border = BorderStroke(1.dp, noirColors.echoAccentBorder)
                ) {
                    Text(
                        text = actionMessage.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }

            if (selectedTab == NowPlayingTab.SONG) {
                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val artworkSize = (maxWidth - 64.dp).coerceIn(220.dp, 350.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (prefs.hidePlayerThumbnail) {
                            // Lyric-First Minimalist Stage
                            SyncedLyricsStage(
                                lyricsState = lyricsState,
                                onSeekMs = lyricsViewModel::seekToMs,
                                onRetry = lyricsViewModel::retry,
                                accentColor = noirColors.echoAccent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(artworkSize)
                            )
                        } else {
                            // Hero Artwork Card (Square or Vinyl Circular + Beat Pulse)
                            val artShape = if (prefs.cropCircularArtwork) CircleShape else RoundedCornerShape(26.dp)
                            Box(
                                modifier = Modifier
                                    .size(artworkSize)
                                    .graphicsLayer {
                                        scaleX = artworkPulse
                                        scaleY = artworkPulse
                                        if (prefs.cropCircularArtwork && state.isPlaying) {
                                            rotationZ = spinAngle
                                        }
                                    }
                                    .clip(artShape)
                                    .background(Color(0x14FFFFFF))
                                    .border(1.dp, Color(0x28FFFFFF), artShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.4f),
                                    modifier = Modifier.size(72.dp)
                                )
                                if (!song.artworkUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = song.artworkUri,
                                        contentDescription = song.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                if (prefs.cropCircularArtwork) {
                                    // Vinyl center spindle dot
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xEE09090D))
                                            .border(2.dp, Color(0x66FFFFFF), CircleShape)
                                    )
                                } else {
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(12.dp),
                                        shape = CircleShape,
                                        color = Color(0xAD08080C),
                                        border = BorderStroke(1.dp, Color(0x24FFFFFF))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            NoirEqualizerIndicator(
                                                isPlaying = state.isPlaying,
                                                color = Color.White
                                            )
                                            Text(
                                                text = if (state.isPlaying) "NOW PLAYING" else "PAUSED",
                                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Live Beat Spectrum Visualizer
                        if (prefs.canvasVisualsEnabled && beat.spectrumBars.isNotEmpty()) {
                            AudioSpectrumVisualizer(
                                bars = beat.spectrumBars,
                                primaryColor = palette.primary,
                                secondaryColor = noirColors.echoAccent,
                                mirrored = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 520.dp)
                                    .height(26.dp)
                            )
                        }

                        // Title, Artist & Squircle Action Buttons
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 520.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = song.artist,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { onOpenArtist(song.artist) }
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = onOpenQueue,
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0x1FFFFFFF),
                                    border = BorderStroke(1.dp, Color(0x24FFFFFF)),
                                    contentColor = Color.White,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                            contentDescription = "Queue",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isLiked) Color.White else Color(0x1FFFFFFF),
                                    border = BorderStroke(1.dp, Color(0x24FFFFFF)),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    HeartBurstButton(
                                        isLiked = isLiked,
                                        onToggle = viewModel::toggleLikeCurrent,
                                        accentColor = noirColors.echoAccent,
                                        inactiveTint = Color.White,
                                        iconSize = 18.dp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }

                        if (!state.errorMessage.isNullOrBlank()) {
                            Text(
                                text = state.errorMessage ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NoirPalette.DangerRed
                            )
                        }

                        // Squiggly Scrubber + Live Audio Telemetry Pill + Sculptural Transport
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 520.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            PlayerScrubberWithBadge(
                                sliderPos = sliderPos,
                                durationFloat = durationFloat,
                                durationMs = state.durationMs,
                                playbackSpeed = state.playbackSpeed,
                                isPlaying = state.isPlaying,
                                squigglyEnabled = prefs.squigglySliderEnabled,
                                accentColor = noirColors.echoAccent,
                                pipeline = pipeline,
                                isStreaming = song.isStreaming,
                                onScrubChange = {
                                    isScrubbing = true
                                    scrubValue = it
                                },
                                onScrubFinished = {
                                    viewModel.seekTo(scrubValue.toLong())
                                    isScrubbing = false
                                },
                                onOpenAudioLab = onOpenAudioLab
                            )

                            SculpturalTransportControls(
                                state = state,
                                onToggleShuffle = viewModel::toggleShuffle,
                                onPrevious = viewModel::skipToPrevious,
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onNext = viewModel::skipToNext,
                                onCycleRepeat = viewModel::cycleRepeatMode
                            )

                            // Echo-Music Quick Action Capsule Strip
                            val isDownloaded = song.id in downloadedIds
                            val dlProg = downloadProgress[song.id]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                EchoPlayerActionChip(
                                    icon = Icons.Rounded.GraphicEq,
                                    label = if (pipeline.isDspProcessing) "Audio Lab • ON" else "Audio Lab",
                                    highlighted = pipeline.isDspProcessing,
                                    accentColor = noirColors.echoAccent,
                                    onClick = onOpenAudioLab
                                )
                                EchoPlayerActionChip(
                                    icon = Icons.Rounded.AutoAwesome,
                                    label = "Song DNA",
                                    highlighted = false,
                                    accentColor = noirColors.echoAccent,
                                    onClick = { onOpenSongDna(song) }
                                )
                                if (song.isStreaming) {
                                    EchoPlayerActionChip(
                                        icon = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                        label = when {
                                            dlProg != null -> "${(dlProg * 100).toInt()}%"
                                            isDownloaded -> "Offline"
                                            else -> "Download"
                                        },
                                        highlighted = isDownloaded,
                                        accentColor = noirColors.echoAccent,
                                        onClick = { viewModel.downloadSong(song) }
                                    )
                                }
                                EchoPlayerActionChip(
                                    icon = Icons.Rounded.NightsStay,
                                    label = when {
                                        state.sleepTimer.pauseAtEndOfTrack -> "Timer: Track End"
                                        state.sleepTimer.isActive -> "Timer: ${(state.sleepTimer.remainingMs / 60_000L) + 1}m"
                                        else -> "Sleep Timer"
                                    },
                                    highlighted = state.sleepTimer.isActive || state.sleepTimer.pauseAtEndOfTrack,
                                    accentColor = noirColors.echoAccent,
                                    onClick = { showSleepTimerDialog = true }
                                )
                                EchoPlayerActionChip(
                                    icon = Icons.Rounded.Share,
                                    label = "Song.link",
                                    highlighted = false,
                                    accentColor = noirColors.echoAccent,
                                    onClick = { viewModel.resolveAndShareOdesli(context, song) }
                                )
                                EchoPlayerActionChip(
                                    icon = Icons.Rounded.NotificationsActive,
                                    label = "Ringtone",
                                    highlighted = false,
                                    accentColor = noirColors.echoAccent,
                                    onClick = { viewModel.saveAsRingtone(context, song) }
                                )
                                EchoPlayerActionChip(
                                    icon = Icons.Rounded.VisibilityOff,
                                    label = "Exclude",
                                    highlighted = false,
                                    accentColor = noirColors.echoAccent,
                                    onClick = { viewModel.excludeFromRecommendations(song) }
                                )
                            }

                            // Bottom Utility Capsule (Autoplay, Queue, Speed)
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = CircleShape,
                                color = Color(0x14FFFFFF),
                                border = BorderStroke(1.dp, Color(0x1FFFFFFF))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = viewModel::toggleAutoplay,
                                        shape = CircleShape,
                                        color = if (autoplayEnabled) Color(0x26FFFFFF) else Color.Transparent,
                                        contentColor = if (autoplayEnabled) Color.White else Color.White.copy(alpha = 0.58f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(13.dp))
                                            Text("Autoplay", style = MaterialTheme.typography.labelMedium, color = Color.Unspecified)
                                        }
                                    }

                                    Surface(
                                        onClick = onOpenQueue,
                                        shape = CircleShape,
                                        color = Color.Transparent,
                                        contentColor = Color.White.copy(alpha = 0.88f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Text("Queue (${state.queue.size})", style = MaterialTheme.typography.labelMedium, color = Color.Unspecified)
                                        }
                                    }

                                    Surface(
                                        onClick = cycleSpeed,
                                        shape = CircleShape,
                                        color = Color.Transparent,
                                        contentColor = Color.White.copy(alpha = 0.88f)
                                    ) {
                                        Text(
                                            text = "${state.playbackSpeed}x",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.Unspecified,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            // Inline Lyrics Preview Card
                            InlineLyricsPreviewCard(
                                lyricsState = lyricsState,
                                onExpandTab = { selectedTab = NowPlayingTab.LYRICS },
                                onOpenFullLyrics = onOpenLyrics,
                                onOpenAmbient = { selectedTab = NowPlayingTab.AMBIENT },
                                onRetry = lyricsViewModel::retry,
                                onSeekMs = lyricsViewModel::seekToMs
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            } else {
                // LYRICS TAB inside Fullscreen Player
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SyncedLyricsStage(
                        lyricsState = lyricsState,
                        onSeekMs = lyricsViewModel::seekToMs,
                        onRetry = lyricsViewModel::retry,
                        accentColor = noirColors.echoAccent,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )

                    // Compact Track Row anchored above scrubber
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NoirArtwork(
                                artworkUri = song.artworkUri,
                                contentDescription = song.title,
                                size = 48.dp,
                                cornerRadius = 12.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PlayerGlassCircleButton(
                                onClick = onOpenLyrics,
                                contentDescription = "Open full lyrics screen",
                                size = 38.dp
                            ) {
                                Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            PlayerGlassCircleButton(
                                onClick = viewModel::toggleLikeCurrent,
                                contentDescription = if (isLiked) "Unlike" else "Like",
                                size = 38.dp
                            ) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = null,
                                    tint = if (isLiked) noirColors.echoAccent else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    PlayerScrubberWithBadge(
                        sliderPos = sliderPos,
                        durationFloat = durationFloat,
                        durationMs = state.durationMs,
                        playbackSpeed = state.playbackSpeed,
                        isPlaying = state.isPlaying,
                        squigglyEnabled = prefs.squigglySliderEnabled,
                        accentColor = noirColors.echoAccent,
                        pipeline = pipeline,
                        isStreaming = song.isStreaming,
                        onScrubChange = {
                            isScrubbing = true
                            scrubValue = it
                        },
                        onScrubFinished = {
                            viewModel.seekTo(scrubValue.toLong())
                            isScrubbing = false
                        },
                        onOpenAudioLab = onOpenAudioLab
                    )

                    SculpturalTransportControls(
                        state = state,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onPrevious = viewModel::skipToPrevious,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onNext = viewModel::skipToNext,
                        onCycleRepeat = viewModel::cycleRepeatMode
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }

    if (showSleepTimerDialog) {
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            containerColor = noirColors.glassSurfaceStrong,
            title = { Text("Sleep Timer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 15, 30, 45, 60).forEach { mins ->
                        Surface(
                            onClick = {
                                viewModel.startSleepTimer(mins)
                                showSleepTimerDialog = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = noirColors.cardElevated,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "$mins minutes",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            viewModel.startSleepTimerEndOfTrack()
                            showSleepTimerDialog = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = noirColors.cardElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "End of current track",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                if (state.sleepTimer.isActive || state.sleepTimer.pauseAtEndOfTrack) {
                    TextButton(
                        onClick = {
                            viewModel.cancelSleepTimer()
                            showSleepTimerDialog = false
                        }
                    ) {
                        Text("Turn Off Timer", color = NoirPalette.DangerRed)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showSleepTimerDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun EchoPlayerActionChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.noirBouncyPress(),
        shape = CircleShape,
        color = if (highlighted) accentColor.copy(alpha = 0.24f) else Color(0x16FFFFFF),
        border = BorderStroke(1.dp, if (highlighted) accentColor else Color(0x22FFFFFF)),
        contentColor = Color.White
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) accentColor else Color.White,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White
            )
        }
    }
}

@Composable
private fun AmbientCinemaContent(
    song: Song,
    state: PlaybackState,
    isLiked: Boolean,
    lyricsState: LyricsUiState,
    sliderPos: Float,
    durationFloat: Float,
    squigglyEnabled: Boolean,
    accentColor: Color,
    onScrubChange: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onRetryLyrics: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenArtist: () -> Unit,
    onExitAmbient: () -> Unit
) {
    val noirColors = LocalNoirColors.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        val isWide = maxWidth >= 700.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Ambient Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0x1AFFFFFF),
                    border = BorderStroke(1.dp, Color(0x24FFFFFF))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = noirColors.echoAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "AMBIENT CINEMA",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerGlassCircleButton(
                        onClick = onToggleLike,
                        contentDescription = if (isLiked) "Unlike" else "Like",
                        size = 38.dp
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            tint = if (isLiked) noirColors.echoAccent else Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    PlayerGlassCircleButton(
                        onClick = onExitAmbient,
                        contentDescription = "Exit Ambient Mode",
                        size = 38.dp
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        NoirArtwork(
                            artworkUri = song.artworkUri,
                            contentDescription = song.title,
                            size = 250.dp,
                            cornerRadius = 26.dp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = song.artist,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(onClick = onOpenArtist)
                        )
                    }

                    SyncedLyricsStage(
                        lyricsState = lyricsState,
                        onSeekMs = onSeekMs,
                        onRetry = onRetryLyrics,
                        accentColor = accentColor,
                        largeCinema = true,
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                    )
                }
            } else {
                // Portrait Cinema
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    NoirArtwork(
                        artworkUri = song.artworkUri,
                        contentDescription = song.title,
                        size = 66.dp,
                        cornerRadius = 16.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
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
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(onClick = onOpenArtist)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                SyncedLyricsStage(
                    lyricsState = lyricsState,
                    onSeekMs = onSeekMs,
                    onRetry = onRetryLyrics,
                    accentColor = accentColor,
                    largeCinema = true,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .align(Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SquigglySlider(
                    value = (sliderPos / durationFloat).coerceIn(0f, 1f),
                    onValueChange = { frac -> onScrubChange(frac * durationFloat) },
                    onValueChangeFinished = onScrubFinished,
                    isPlaying = state.isPlaying,
                    squigglyEnabled = squigglyEnabled,
                    activeColor = Color.White,
                    inactiveColor = Color(0x38FFFFFF)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = TimeFormatter.formatMs(sliderPos.toLong()),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Text(
                        text = TimeFormatter.formatMs(state.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }

                SculpturalTransportControls(
                    state = state,
                    onToggleShuffle = onToggleShuffle,
                    onPrevious = onPrevious,
                    onTogglePlayPause = onTogglePlayPause,
                    onNext = onNext,
                    onCycleRepeat = onCycleRepeat
                )
            }
        }
    }
}

@Composable
private fun SyncedLyricsStage(
    lyricsState: LyricsUiState,
    onSeekMs: (Long) -> Unit,
    onRetry: () -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    largeCinema: Boolean = false
) {
    val listState = rememberLazyListState()

    LaunchedEffect(lyricsState.activeLineIndex) {
        if (lyricsState.activeLineIndex >= 0) {
            listState.animateScrollToItem(
                index = (lyricsState.activeLineIndex - 2).coerceAtLeast(0)
            )
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0x12FFFFFF))
            .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            lyricsState.isLoading -> {
                CircularProgressIndicator(color = Color.White)
            }
            lyricsState.lyrics?.isInstrumental == true -> {
                Text(
                    text = "Instrumental ♪",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
            lyricsState.lyrics?.hasSyncedLyrics == true -> {
                val lines = lyricsState.lyrics.syncedLines
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(lines, key = { idx, line -> "${idx}_${line.timestampMs}" }) { index, line ->
                        val isActive = index == lyricsState.activeLineIndex
                        val dist = if (lyricsState.activeLineIndex >= 0) abs(index - lyricsState.activeLineIndex) else 0
                        EchoLyricLineRow(
                            line = line,
                            translation = lyricsState.translatedLines.getOrNull(index),
                            isActive = isActive,
                            distanceFromActive = dist,
                            positionMs = lyricsState.positionMs,
                            style = lyricsState.animationStyle,
                            fontScale = if (largeCinema) lyricsState.fontScale * 1.1f else lyricsState.fontScale,
                            accentColor = accentColor,
                            onClick = { onSeekMs(line.timestampMs) }
                        )
                    }
                }
            }
            !lyricsState.lyrics?.plainLyrics.isNullOrBlank() -> {
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 22.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Text(
                            text = lyricsState.lyrics.plainLyrics,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = if (largeCinema) 19.sp else 17.sp,
                                lineHeight = 30.sp
                            ),
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }
            else -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text(
                        text = lyricsState.errorMessage ?: "Synchronized lyrics are unavailable for this track.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        onClick = onRetry,
                        shape = CircleShape,
                        color = Color(0x24FFFFFF),
                        contentColor = Color.White
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("Retry Lyrics", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineLyricsPreviewCard(
    lyricsState: LyricsUiState,
    onExpandTab: () -> Unit,
    onOpenFullLyrics: () -> Unit,
    onOpenAmbient: () -> Unit,
    onRetry: () -> Unit,
    onSeekMs: (Long) -> Unit
) {
    val noirColors = LocalNoirColors.current
    Surface(
        onClick = onExpandTab,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color(0x16FFFFFF),
        border = BorderStroke(1.dp, Color(0x20FFFFFF))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.FormatAlignLeft,
                        contentDescription = null,
                        tint = noirColors.echoAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "LYRICS PREVIEW",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onOpenAmbient, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Ambient mode",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onOpenFullLyrics, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "Open full lyrics",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            when {
                lyricsState.isLoading -> {
                    Text(
                        text = "Fetching synced lyrics...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
                lyricsState.lyrics?.hasSyncedLyrics == true -> {
                    val lines = lyricsState.lyrics.syncedLines
                    val activeIdx = lyricsState.activeLineIndex.coerceAtLeast(0)
                    val start = (activeIdx - 1).coerceAtLeast(0)
                    val slice = lines.subList(start, (start + 3).coerceAtMost(lines.size))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        slice.forEachIndexed { offset, line ->
                            val isCurrent = (start + offset) == lyricsState.activeLineIndex
                            Text(
                                text = line.text.ifBlank { "♪" },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Medium
                                ),
                                color = if (isCurrent) Color.White else Color.White.copy(alpha = 0.55f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { onSeekMs(line.timestampMs) }
                            )
                        }
                    }
                }
                !lyricsState.lyrics?.plainLyrics.isNullOrBlank() -> {
                    Text(
                        text = lyricsState.lyrics.plainLyrics.lines().take(3).joinToString("\n"),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                else -> {
                    Text(
                        text = "Tap to open lyrics or retry multi-provider lookup.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.clickable(onClick = onRetry)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerScrubberWithBadge(
    sliderPos: Float,
    durationFloat: Float,
    durationMs: Long,
    playbackSpeed: Float,
    isPlaying: Boolean,
    squigglyEnabled: Boolean,
    accentColor: Color,
    pipeline: AudioPipelineInfo,
    isStreaming: Boolean,
    onScrubChange: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onOpenAudioLab: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SquigglySlider(
            value = (sliderPos / durationFloat).coerceIn(0f, 1f),
            onValueChange = { frac -> onScrubChange(frac * durationFloat) },
            onValueChangeFinished = onScrubFinished,
            isPlaying = isPlaying,
            squigglyEnabled = squigglyEnabled,
            activeColor = Color.White,
            inactiveColor = Color(0x38FFFFFF)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = TimeFormatter.formatMs(sliderPos.toLong()),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f)
            )

            Surface(
                onClick = onOpenAudioLab,
                shape = CircleShape,
                color = if (pipeline.isDspProcessing) accentColor.copy(alpha = 0.2f) else Color(0x1FFFFFFF),
                border = BorderStroke(1.dp, if (pipeline.isDspProcessing) accentColor else Color(0x24FFFFFF))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = if (pipeline.isDspProcessing) accentColor else Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = buildString {
                            append(if (isStreaming) "${pipeline.bitrateKbps}KBPS" else "LOCAL HI-FI")
                            append(" • ${pipeline.deviceType.label}")
                            if (abs(playbackSpeed - 1.0f) > 0.05f) {
                                append(" • ${playbackSpeed}x")
                            }
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
            }

            Text(
                text = TimeFormatter.formatMs(durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun SculpturalTransportControls(
    state: PlaybackState,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    val noirColors = LocalNoirColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onToggleShuffle, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                tint = if (state.shuffleEnabled) Color.White else Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(21.dp)
            )
        }

        Surface(
            onClick = onPrevious,
            shape = RoundedCornerShape(18.dp),
            color = Color(0x1AFFFFFF),
            contentColor = Color.White,
            modifier = Modifier
                .size(54.dp)
                .noirBouncyPress()
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Surface(
            onClick = onTogglePlayPause,
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            contentColor = Color(0xFF09090D),
            shadowElevation = 10.dp,
            modifier = Modifier
                .size(70.dp)
                .noirBouncyPress(0.92f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        Surface(
            onClick = onNext,
            shape = RoundedCornerShape(18.dp),
            color = Color(0x1AFFFFFF),
            contentColor = Color.White,
            modifier = Modifier
                .size(54.dp)
                .noirBouncyPress()
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        IconButton(onClick = onCycleRepeat, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = if (state.repeatMode == RepeatMode.ONE) {
                    Icons.Rounded.RepeatOne
                } else {
                    Icons.Rounded.Repeat
                },
                contentDescription = "Repeat mode",
                tint = if (state.repeatMode != RepeatMode.OFF) {
                    noirColors.echoAccent
                } else {
                    Color.White.copy(alpha = 0.45f)
                },
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun PlayerGlassCircleButton(
    onClick: () -> Unit,
    contentDescription: String,
    size: androidx.compose.ui.unit.Dp = 38.dp,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color(0x1AFFFFFF),
        border = BorderStroke(1.dp, Color(0x24FFFFFF)),
        contentColor = Color.White,
        modifier = Modifier
            .size(size)
            .noirBouncyPress()
            .semantics { semanticsContentDescription = contentDescription }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            content()
        }
    }
}

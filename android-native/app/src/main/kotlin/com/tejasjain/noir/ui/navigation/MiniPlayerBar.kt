package com.tejasjain.noir.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tejasjain.noir.core.designsystem.AudioSpectrumVisualizer
import com.tejasjain.noir.core.designsystem.HeartBurstButton
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirArtwork
import com.tejasjain.noir.core.designsystem.NoirEqualizerIndicator
import com.tejasjain.noir.domain.model.Song
import com.tejasjain.noir.playback.PlaybackState
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun MiniPlayerBar(
    playbackState: PlaybackState,
    isLiked: Boolean,
    autoplayEnabled: Boolean,
    isCompact: Boolean,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenLyrics: () -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    modifier: Modifier = Modifier,
    beatBars: List<Float> = emptyList()
) {
    val song = playbackState.currentSong ?: return
    val noirColors = LocalNoirColors.current
    val scope = rememberCoroutineScope()
    val dragOffsetX = remember { Animatable(0f) }
    val progress = if (playbackState.durationMs > 0L) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    var menuExpanded by remember { mutableStateOf(false) }

    val swipeModifier = Modifier
        .offset { IntOffset(dragOffsetX.value.roundToInt(), 0) }
        .pointerInput(song.id) {
            detectHorizontalDragGestures(
                onHorizontalDrag = { _, dragAmount ->
                    scope.launch {
                        val next = (dragOffsetX.value + dragAmount * 0.65f).coerceIn(-160f, 160f)
                        dragOffsetX.snapTo(next)
                    }
                },
                onDragEnd = {
                    val delta = dragOffsetX.value
                    if (delta < -90f) {
                        onNext()
                    } else if (delta > 90f) {
                        onPrevious()
                    }
                    scope.launch {
                        dragOffsetX.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    }
                },
                onDragCancel = {
                    scope.launch { dragOffsetX.animateTo(0f) }
                }
            )
        }

    if (isCompact) {
        Surface(
            modifier = modifier
                .then(swipeModifier)
                .fillMaxWidth()
                .widthIn(max = 540.dp)
                .clickable(onClick = onClick),
            shape = CircleShape,
            color = noirColors.glassSurfaceStrong,
            border = BorderStroke(1.dp, noirColors.borderMedium),
            shadowElevation = 10.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(start = 8.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Circular Progress Ring around Artwork
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = noirColors.borderMedium
                    val accentColor = noirColors.echoAccent
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 2.4.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        if (progress > 0f) {
                            drawArc(
                                color = accentColor,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                    }
                    NoirArtwork(
                        artworkUri = song.artworkUri,
                        contentDescription = song.title,
                        size = 40.dp,
                        cornerRadius = 12.dp
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (playbackState.isPlaying && beatBars.isNotEmpty()) {
                            AudioSpectrumVisualizer(
                                bars = beatBars.take(8),
                                primaryColor = noirColors.echoAccent,
                                secondaryColor = noirColors.echoAccent.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .width(26.dp)
                                    .height(12.dp)
                            )
                        }
                    }
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                HeartBurstButton(
                    isLiked = isLiked,
                    onToggle = onToggleLike,
                    accentColor = noirColors.echoAccent,
                    inactiveTint = noirColors.textMuted,
                    iconSize = 18.dp,
                    modifier = Modifier.size(36.dp)
                )

                // Squircle Play/Pause button matching NOIR web MusicPlayer
                Surface(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(38.dp),
                    shape = RoundedCornerShape(13.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 3.dp
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(onClick = onNext, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "More options",
                            tint = noirColors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    MiniPlayerOptionsMenu(
                        expanded = menuExpanded,
                        onDismiss = { menuExpanded = false },
                        song = song,
                        queueSize = playbackState.queue.size,
                        autoplayEnabled = autoplayEnabled,
                        onOpenNowPlaying = onClick,
                        onOpenLyrics = onOpenLyrics,
                        onOpenQueue = onOpenQueue,
                        onToggleAutoplay = onToggleAutoplay,
                        onAddToPlaylist = { onAddToPlaylist(song) }
                    )
                }
            }
        }
    } else {
        // Wide / Tablet / Landscape Floating Dock
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(24.dp),
            color = noirColors.glassSurfaceStrong,
            border = BorderStroke(1.dp, noirColors.borderMedium),
            shadowElevation = 10.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NoirArtwork(
                            artworkUri = song.artworkUri,
                            contentDescription = song.title,
                            size = 46.dp,
                            cornerRadius = 13.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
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
                        HeartBurstButton(
                            isLiked = isLiked,
                            onToggle = onToggleLike,
                            accentColor = noirColors.echoAccent,
                            inactiveTint = noirColors.textMuted,
                            iconSize = 18.dp,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(onClick = onPrevious, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous")
                        }
                        Surface(
                            onClick = onTogglePlayPause,
                            modifier = Modifier.size(42.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playbackState.isPlaying) "Pause" else "Play"
                                )
                            }
                        }
                        IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next")
                        }
                        IconButton(onClick = onToggleAutoplay, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Autoplay",
                                tint = if (autoplayEnabled) noirColors.echoAccent else noirColors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.weight(0.75f),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NoirEqualizerIndicator(
                            isPlaying = playbackState.isPlaying,
                            color = noirColors.echoAccent,
                            modifier = Modifier.padding(end = 10.dp)
                        )
                        IconButton(onClick = onOpenLyrics, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Lyrics,
                                contentDescription = "Lyrics",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onOpenQueue, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = "Queue",
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.MoreHoriz, contentDescription = "More options")
                            }
                            MiniPlayerOptionsMenu(
                                expanded = menuExpanded,
                                onDismiss = { menuExpanded = false },
                                song = song,
                                queueSize = playbackState.queue.size,
                                autoplayEnabled = autoplayEnabled,
                                onOpenNowPlaying = onClick,
                                onOpenLyrics = onOpenLyrics,
                                onOpenQueue = onOpenQueue,
                                onToggleAutoplay = onToggleAutoplay,
                                onAddToPlaylist = { onAddToPlaylist(song) }
                            )
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = noirColors.echoAccent,
                    trackColor = noirColors.borderSubtle
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerOptionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    song: Song,
    queueSize: Int,
    autoplayEnabled: Boolean,
    onOpenNowPlaying: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    val noirColors = LocalNoirColors.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = noirColors.glassSurfaceStrong
    ) {
        DropdownMenuItem(
            text = { Text("Now Playing View") },
            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
            onClick = {
                onDismiss()
                onOpenNowPlaying()
            }
        )
        DropdownMenuItem(
            text = { Text("Lyrics") },
            leadingIcon = { Icon(Icons.Rounded.Lyrics, contentDescription = null) },
            onClick = {
                onDismiss()
                onOpenLyrics()
            }
        )
        DropdownMenuItem(
            text = { Text("Add \"${song.title}\" to Playlist") },
            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
            onClick = {
                onDismiss()
                onAddToPlaylist()
            }
        )
        DropdownMenuItem(
            text = { Text(if (autoplayEnabled) "Autoplay: On" else "Autoplay: Off") },
            leadingIcon = {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = if (autoplayEnabled) noirColors.echoAccent else noirColors.textMuted
                )
            },
            onClick = {
                onDismiss()
                onToggleAutoplay()
            }
        )
        DropdownMenuItem(
            text = { Text("Queue ($queueSize)") },
            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
            onClick = {
                onDismiss()
                onOpenQueue()
            }
        )
    }
}

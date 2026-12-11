package com.tejasjain.noir.core.designsystem

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription as semanticsContentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.tejasjain.noir.core.util.TimeFormatter
import com.tejasjain.noir.domain.model.Song

@Composable
fun NoirTopBrandBar(
    onOpenRecent: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    extraAction: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val noirColors = LocalNoirColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                noirColors.echoAccent,
                                MaterialTheme.colorScheme.primary
                            )
                        )
                    )
                    .border(1.dp, noirColors.glassRim, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = "NOIR",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = "NOIR",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.4.sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (extraAction != null) {
                extraAction()
            }
            if (onOpenRecent != null) {
                NoirCircleButton(
                    onClick = onOpenRecent,
                    contentDescription = "Listening history"
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            if (onOpenSettings != null) {
                NoirCircleButton(
                    onClick = onOpenSettings,
                    contentDescription = "Settings"
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun NoirCircleButton(
    onClick: () -> Unit,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    accentActive: Boolean = false,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val noirColors = LocalNoirColors.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .size(size)
            .semantics {
                if (!contentDescription.isNullOrBlank()) {
                    semanticsContentDescription = contentDescription
                }
            },
        shape = CircleShape,
        color = if (accentActive) noirColors.echoAccentSoft else noirColors.glassPill,
        contentColor = if (accentActive) noirColors.echoAccent else MaterialTheme.colorScheme.onBackground,
        border = BorderStroke(
            1.dp,
            if (accentActive) noirColors.echoAccentBorder else noirColors.borderSubtle
        )
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            content()
        }
    }
}

@Composable
fun NoirPageHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = eyebrow.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = LocalNoirColors.current.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun NoirSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    artworkUri: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val noirColors = LocalNoirColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!artworkUri.isNullOrBlank()) {
                NoirArtwork(
                    artworkUri = artworkUri,
                    contentDescription = title,
                    size = 44.dp,
                    cornerRadius = 10.dp
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                if (!eyebrow.isNullOrBlank()) {
                    Text(
                        text = eyebrow.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = noirColors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.width(10.dp))
            NoirChip(
                label = actionLabel,
                selected = false,
                onClick = onAction
            )
        }
    }
}

@Composable
fun NoirChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    accentWhenSelected: Boolean = false
) {
    val noirColors = LocalNoirColors.current
    val bgColor = when {
        selected && accentWhenSelected -> noirColors.echoAccentSoft
        selected -> MaterialTheme.colorScheme.primary
        else -> noirColors.glassPill
    }
    val fgColor = when {
        selected && accentWhenSelected -> noirColors.echoAccent
        selected -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = when {
        selected && accentWhenSelected -> noirColors.echoAccentBorder
        selected -> Color.Transparent
        else -> noirColors.borderSubtle
    }

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1
            )
        }
    }
}

data class NoirSegmentedItem<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null
)

@Composable
fun <T> NoirSegmentedControl(
    items: List<NoirSegmentedItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    darkGlassOverride: Boolean = false
) {
    val noirColors = LocalNoirColors.current
    val containerColor = if (darkGlassOverride) Color(0x1AFFFFFF) else noirColors.glassPill
    val borderColor = if (darkGlassOverride) Color(0x24FFFFFF) else noirColors.borderSubtle
    val activeBg = if (darkGlassOverride) Color(0x33FFFFFF) else noirColors.glassPillActive

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val isSelected = item.value == selected
                Surface(
                    onClick = { onSelect(item.value) },
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                    color = if (isSelected) activeBg else Color.Transparent,
                    contentColor = when {
                        darkGlassOverride && isSelected -> Color.White
                        darkGlassOverride -> Color.White.copy(alpha = 0.72f)
                        isSelected -> MaterialTheme.colorScheme.onBackground
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.icon != null) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NoirSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlighted: Boolean = false,
    cornerRadius: Dp = 22.dp,
    content: @Composable () -> Unit
) {
    val noirColors = LocalNoirColors.current
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = RoundedCornerShape(cornerRadius),
        color = if (highlighted) noirColors.cardElevated else noirColors.cardSurface,
        border = BorderStroke(
            1.dp,
            if (highlighted) noirColors.echoAccentBorder else noirColors.borderSubtle
        ),
        content = content
    )
}

@Composable
fun NoirGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    strong: Boolean = false,
    cornerRadius: Dp = 24.dp,
    borderColor: Color? = null,
    content: @Composable () -> Unit
) {
    val noirColors = LocalNoirColors.current
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = RoundedCornerShape(cornerRadius),
        color = if (strong) noirColors.glassSurfaceStrong else noirColors.glassSurface,
        border = BorderStroke(1.dp, borderColor ?: noirColors.borderMedium),
        content = content
    )
}

@Composable
fun NoirGroupedCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val noirColors = LocalNoirColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = noirColors.cardSurface,
        border = BorderStroke(1.dp, noirColors.borderSubtle)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun NoirGroupedDivider() {
    HorizontalDivider(color = LocalNoirColors.current.borderSubtle, thickness = 1.dp)
}

@Composable
fun NoirArtwork(
    artworkUri: String?,
    contentDescription: String,
    size: Dp,
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val noirColors = LocalNoirColors.current
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(noirColors.cardElevated)
            .border(1.dp, noirColors.borderSubtle, RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = noirColors.textMuted,
            modifier = Modifier.size(size * 0.42f)
        )
        if (!artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = artworkUri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

@Composable
fun NoirEqualizerIndicator(
    isPlaying: Boolean,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "eq")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "b1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(360), RepeatMode.Reverse),
        label = "b2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(480), RepeatMode.Reverse),
        label = "b3"
    )
    val heights = if (isPlaying) listOf(bar1, bar2, bar3) else listOf(0.32f, 0.32f, 0.32f)

    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight(fraction)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
fun NoirMusicCard(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isLiked: Boolean,
    onClick: () -> Unit,
    onToggleLike: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onOpenArtist: (() -> Unit)? = null,
    onOpenAlbum: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val noirColors = LocalNoirColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    NoirSurfaceCard(
        modifier = modifier,
        onClick = onClick,
        highlighted = isCurrent,
        cornerRadius = 22.dp
    ) {
        Column(modifier = Modifier.padding(11.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(noirColors.cardElevated)
                    .border(1.dp, noirColors.borderSubtle, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = noirColors.textMuted,
                    modifier = Modifier.size(36.dp)
                )
                if (!song.artworkUri.isNullOrBlank()) {
                    AsyncImage(
                        model = song.artworkUri,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Top-left disc or playing equalizer badge
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xB80A0A0E))
                            .border(1.dp, Color(0x29FFFFFF), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        NoirEqualizerIndicator(
                            isPlaying = isPlaying,
                            color = noirColors.echoAccent
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0x730A0A0E))
                            .border(1.dp, Color(0x29FFFFFF), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                // Bottom-right floating play button
                Surface(
                    onClick = onClick,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(9.dp)
                        .size(38.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 4.dp
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = if (isCurrent && isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isCurrent && isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (isCurrent) noirColors.echoAccent else MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                val hasMenu = onPlayNext != null || onAddToQueue != null || onAddToPlaylist != null ||
                    onToggleLike != null || onOpenArtist != null || onOpenAlbum != null
                if (hasMenu) {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "More options",
                                tint = noirColors.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        SongActionDropdown(
                            expanded = menuExpanded,
                            onDismiss = { menuExpanded = false },
                            isLiked = isLiked,
                            onToggleLike = onToggleLike,
                            onPlayNext = onPlayNext,
                            onAddToQueue = onAddToQueue,
                            onAddToPlaylist = onAddToPlaylist,
                            onOpenArtist = onOpenArtist,
                            onOpenAlbum = onOpenAlbum
                        )
                    }
                }
            }

            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (onOpenArtist != null) Modifier.clickable(onClick = onOpenArtist) else Modifier
            )

            if (song.durationMs > 0L) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = TimeFormatter.formatMs(song.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = noirColors.textMuted
                )
            }
        }
    }
}

@Composable
fun NoirArtistCard(
    name: String,
    subtitle: String,
    artworkUri: String?,
    onClick: () -> Unit,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val noirColors = LocalNoirColors.current
    NoirSurfaceCard(
        modifier = modifier.width(136.dp),
        onClick = onClick,
        cornerRadius = 22.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.size(86.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(noirColors.cardElevated)
                        .border(1.dp, noirColors.borderSubtle, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = noirColors.textMuted,
                        modifier = Modifier.size(34.dp)
                    )
                    if (!artworkUri.isNullOrBlank()) {
                        AsyncImage(
                            model = artworkUri,
                            contentDescription = name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Surface(
                    onClick = onPlayClick,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(30.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 3.dp
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play $name",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = noirColors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun NoirTrackRow(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isLiked: Boolean = false,
    index: Int? = null,
    onClick: () -> Unit,
    onToggleLike: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onOpenArtist: (() -> Unit)? = null,
    onOpenAlbum: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val noirColors = LocalNoirColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isCurrent) noirColors.glassPillActive else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (isCurrent) noirColors.echoAccentBorder else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (index != null) {
            Box(
                modifier = Modifier.width(26.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isCurrent) {
                    NoirEqualizerIndicator(
                        isPlaying = isPlaying,
                        color = noirColors.echoAccent
                    )
                } else {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = noirColors.textMuted
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        NoirArtwork(
            artworkUri = song.artworkUri,
            contentDescription = song.title,
            size = 44.dp,
            cornerRadius = 10.dp
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (index == null && isCurrent) {
                    NoirEqualizerIndicator(
                        isPlaying = isPlaying,
                        color = noirColors.echoAccent,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (isCurrent) noirColors.echoAccent else MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = buildString {
                    append(song.artist)
                    if (song.album.isNotBlank()) {
                        append(" • ")
                        append(song.album)
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (onToggleLike != null) {
            IconButton(onClick = onToggleLike, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isLiked) "Unlike" else "Like",
                    tint = if (isLiked) noirColors.echoAccent else noirColors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (song.durationMs > 0L) {
            Text(
                text = TimeFormatter.formatMs(song.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = noirColors.textMuted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        val hasMenu = onAddToQueue != null || onPlayNext != null || onAddToPlaylist != null ||
            onRemoveFromPlaylist != null || onOpenArtist != null || onOpenAlbum != null
        if (hasMenu) {
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "Track options",
                        tint = noirColors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                SongActionDropdown(
                    expanded = menuExpanded,
                    onDismiss = { menuExpanded = false },
                    isLiked = isLiked,
                    onToggleLike = onToggleLike,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylist = onAddToPlaylist,
                    onOpenArtist = onOpenArtist,
                    onOpenAlbum = onOpenAlbum,
                    onRemoveFromPlaylist = onRemoveFromPlaylist
                )
            }
        }
    }
}

@Composable
private fun SongActionDropdown(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isLiked: Boolean,
    onToggleLike: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onOpenArtist: (() -> Unit)? = null,
    onOpenAlbum: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    val noirColors = LocalNoirColors.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = noirColors.glassSurfaceStrong
    ) {
        if (onPlayNext != null) {
            DropdownMenuItem(
                text = { Text("Play Next") },
                onClick = {
                    onDismiss()
                    onPlayNext()
                }
            )
        }
        if (onAddToQueue != null) {
            DropdownMenuItem(
                text = { Text("Add to Queue") },
                onClick = {
                    onDismiss()
                    onAddToQueue()
                }
            )
        }
        if (onAddToPlaylist != null) {
            DropdownMenuItem(
                text = { Text("Add to Playlist") },
                onClick = {
                    onDismiss()
                    onAddToPlaylist()
                }
            )
        }
        if (onToggleLike != null) {
            DropdownMenuItem(
                text = { Text(if (isLiked) "Remove Like" else "Like Song") },
                onClick = {
                    onDismiss()
                    onToggleLike()
                }
            )
        }
        if (onOpenArtist != null) {
            DropdownMenuItem(
                text = { Text("View Artist") },
                onClick = {
                    onDismiss()
                    onOpenArtist()
                }
            )
        }
        if (onOpenAlbum != null) {
            DropdownMenuItem(
                text = { Text("View Album") },
                onClick = {
                    onDismiss()
                    onOpenAlbum()
                }
            )
        }
        if (onRemoveFromPlaylist != null) {
            DropdownMenuItem(
                text = { Text("Remove from Playlist", color = NoirPalette.DangerRed) },
                onClick = {
                    onDismiss()
                    onRemoveFromPlaylist()
                }
            )
        }
    }
}

@Composable
fun NoirChipRow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

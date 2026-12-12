package com.tejasjain.noir.ui.lyrics

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.tejasjain.noir.core.designsystem.BeatReactiveAuroraBackdrop
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirSurfaceCard
import com.tejasjain.noir.core.util.ArtworkColorExtractor
import com.tejasjain.noir.core.util.ArtworkPalette
import com.tejasjain.noir.domain.model.LyricAnimationStyle
import com.tejasjain.noir.domain.model.LyricLine
import kotlin.math.abs

private val TRANSLATION_LANGUAGES = listOf(
    "en" to "EN",
    "hi" to "HI",
    "es" to "ES",
    "fr" to "FR",
    "ja" to "JA",
    "ko" to "KO"
)

@Composable
fun LyricsScreen(
    onBack: () -> Unit,
    viewModel: LyricsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val beat by viewModel.beatSnapshot.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val noirColors = LocalNoirColors.current
    var palette by remember {
        mutableStateOf(
            ArtworkPalette(
                primary = Color(0xFFFF1E42),
                secondary = Color(0xFF7E1228),
                ambient = Color(0xFF280812)
            )
        )
    }
    var showLangMenu by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.song?.artworkUri) {
        palette = ArtworkColorExtractor.extractPalette(uiState.song?.artworkUri)
    }

    LaunchedEffect(uiState.activeLineIndex) {
        if (uiState.activeLineIndex >= 0) {
            listState.animateScrollToItem(
                index = (uiState.activeLineIndex - 2).coerceAtLeast(0)
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF09090D))
    ) {
        BeatReactiveAuroraBackdrop(
            palette = palette,
            beat = beat,
            isPlaying = playbackState.isPlaying,
            enabled = uiState.beatReactiveLighting
        )

        if (!uiState.song?.artworkUri.isNullOrBlank()) {
            val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(64.dp).alpha(0.32f)
            } else {
                Modifier.alpha(0.22f)
            }
            AsyncImage(
                model = uiState.song?.artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurMod)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x8A09090D),
                            Color(0xB809090D),
                            Color(0xDD09090D)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color(0x1FFFFFFF),
                    contentColor = Color.White,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(18.dp))
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = uiState.song?.title ?: "Lyrics",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = uiState.song?.artist ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    onClick = viewModel::retry,
                    shape = CircleShape,
                    color = Color(0x1FFFFFFF),
                    contentColor = Color.White,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reload lyrics", modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Echo Karaoke & Translation Control Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = viewModel::cycleAnimationStyle,
                    shape = CircleShape,
                    color = Color(0x1FFFFFFF),
                    border = BorderStroke(1.dp, Color(0x28FFFFFF))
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
                            text = uiState.animationStyle.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }

                Surface(
                    onClick = viewModel::toggleTranslation,
                    shape = CircleShape,
                    color = if (uiState.translationEnabled) noirColors.echoAccent else Color(0x1FFFFFFF),
                    border = BorderStroke(1.dp, if (uiState.translationEnabled) noirColors.echoAccent else Color(0x28FFFFFF))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (uiState.isTranslating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.6.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = if (uiState.translationEnabled) {
                                "Translated (${uiState.targetLanguage.uppercase()})"
                            } else {
                                "Translate"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }

                Box {
                    Surface(
                        onClick = { showLangMenu = true },
                        shape = CircleShape,
                        color = Color(0x18FFFFFF),
                        border = BorderStroke(1.dp, Color(0x24FFFFFF))
                    ) {
                        Text(
                            text = "Lang: ${uiState.targetLanguage.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showLangMenu,
                        onDismissRequest = { showLangMenu = false },
                        containerColor = noirColors.glassSurfaceStrong
                    ) {
                        TRANSLATION_LANGUAGES.forEach { (code, label) ->
                            DropdownMenuItem(
                                text = { Text("$label ($code)") },
                                onClick = {
                                    showLangMenu = false
                                    viewModel.setTargetLanguage(code)
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when {
                uiState.song == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Play a track to load synchronized lyrics.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                }
                uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
                uiState.lyrics?.isInstrumental == true -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Instrumental track ♪",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
                uiState.lyrics?.hasSyncedLyrics == true -> {
                    val lines = uiState.lyrics!!.syncedLines
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(vertical = 42.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        itemsIndexed(lines, key = { idx, line -> "${idx}_${line.timestampMs}" }) { index, line ->
                            val isActive = index == uiState.activeLineIndex
                            val distance = if (uiState.activeLineIndex >= 0) abs(index - uiState.activeLineIndex) else 0
                            val translation = uiState.translatedLines.getOrNull(index)
                            EchoLyricLineRow(
                                line = line,
                                translation = translation,
                                isActive = isActive,
                                distanceFromActive = distance,
                                positionMs = uiState.positionMs,
                                style = uiState.animationStyle,
                                fontScale = uiState.fontScale,
                                accentColor = noirColors.echoAccent,
                                onClick = { viewModel.seekToMs(line.timestampMs) }
                            )
                        }
                    }
                }
                !uiState.lyrics?.plainLyrics.isNullOrBlank() -> {
                    val plainLines = uiState.lyrics?.plainLyrics.orEmpty().lines()
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(plainLines) { idx, line ->
                            Column {
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = (17f * uiState.fontScale).sp,
                                        lineHeight = (27f * uiState.fontScale).sp
                                    ),
                                    color = Color.White.copy(alpha = 0.92f)
                                )
                                val trans = uiState.translatedLines.getOrNull(idx)
                                if (!trans.isNullOrBlank() && trans != line) {
                                    Text(
                                        text = trans,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                        color = Color.White.copy(alpha = 0.62f)
                                    )
                                }
                            }
                        }
                    }
                }
                else -> {
                    NoirSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = uiState.errorMessage ?: "No lyrics found across LRCLIB, SimpMusic, YouLyPlus & KuGou.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EchoLyricLineRow(
    line: LyricLine,
    translation: String?,
    isActive: Boolean,
    distanceFromActive: Int,
    positionMs: Long,
    style: LyricAnimationStyle,
    fontScale: Float,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = when {
            isActive && style != LyricAnimationStyle.CLASSIC -> 1.03f
            distanceFromActive <= 1 -> 0.98f
            else -> 0.94f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "lyricScale"
    )
    val baseColor by animateColorAsState(
        targetValue = if (isActive) Color.White else Color.White.copy(
            alpha = when {
                distanceFromActive == 1 -> 0.48f
                distanceFromActive == 2 -> 0.32f
                else -> 0.22f
            }
        ),
        animationSpec = tween(220),
        label = "lyricAlpha"
    )
    val blurRadius = if (style == LyricAnimationStyle.BLUR_CINEMA && !isActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (distanceFromActive.coerceAtMost(3) * 1.4f).dp
    } else {
        0.dp
    }

    val fontSize = ((if (isActive) 25f else 19f) * fontScale).coerceIn(14f, 36f).sp
    val lineHeight = ((if (isActive) 33f else 26f) * fontScale).coerceIn(20f, 46f).sp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .let { mod -> if (blurRadius > 0.dp) mod.blur(blurRadius) else mod }
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (isActive && line.words.isNotEmpty() && (style == LyricAnimationStyle.KARAOKE_SWEEP || style == LyricAnimationStyle.WORD_FOCUS)) {
            val annotated = buildAnnotatedString {
                line.words.forEachIndexed { idx, w ->
                    val wordColor = when {
                        positionMs >= w.endMs -> Color.White
                        positionMs >= w.startMs -> {
                            if (style == LyricAnimationStyle.WORD_FOCUS) accentColor else Color.White
                        }
                        else -> Color.White.copy(alpha = 0.42f)
                    }
                    withStyle(
                        SpanStyle(
                            color = wordColor,
                            fontWeight = if (positionMs in w.startMs..w.endMs || positionMs >= w.endMs) {
                                FontWeight.ExtraBold
                            } else {
                                FontWeight.SemiBold
                            }
                        )
                    ) {
                        append(w.text)
                    }
                    if (idx < line.words.lastIndex) append(" ")
                }
            }
            Text(
                text = annotated,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = fontSize,
                    lineHeight = lineHeight
                )
            )
        } else {
            Text(
                text = line.text.ifBlank { "♪" },
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Medium,
                    fontStyle = if (line.isBackground) FontStyle.Italic else FontStyle.Normal
                ),
                color = baseColor
            )
        }

        if (!translation.isNullOrBlank() && translation != line.text) {
            Text(
                text = translation,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = (14f * fontScale).sp,
                    fontStyle = FontStyle.Italic
                ),
                color = if (isActive) Color.White.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.38f)
            )
        }
    }
}

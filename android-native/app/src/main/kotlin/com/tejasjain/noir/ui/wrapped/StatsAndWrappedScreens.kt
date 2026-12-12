package com.tejasjain.noir.ui.wrapped

import android.content.Intent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.tejasjain.noir.core.designsystem.LocalNoirColors
import com.tejasjain.noir.core.designsystem.NoirCircleButton
import com.tejasjain.noir.data.stats.ListeningStatsRepository
import com.tejasjain.noir.data.stats.StatsDashboardData
import com.tejasjain.noir.data.stats.StatsTimeframe
import com.tejasjain.noir.data.stats.WrappedSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val statsRepository: ListeningStatsRepository
) : ViewModel() {

    private val _timeframe = MutableStateFlow(StatsTimeframe.WEEK)
    val timeframe: StateFlow<StatsTimeframe> = _timeframe.asStateFlow()

    private val _dashboard = MutableStateFlow<StatsDashboardData?>(null)
    val dashboard: StateFlow<StatsDashboardData?> = _dashboard.asStateFlow()

    private val _wrapped = MutableStateFlow<WrappedSummary?>(null)
    val wrapped: StateFlow<WrappedSummary?> = _wrapped.asStateFlow()

    init {
        selectTimeframe(StatsTimeframe.WEEK)
        loadWrapped()
    }

    fun selectTimeframe(tf: StatsTimeframe) {
        _timeframe.value = tf
        viewModelScope.launch {
            _dashboard.value = statsRepository.loadStats(tf)
        }
    }

    fun loadWrapped() {
        viewModelScope.launch {
            _wrapped.value = statsRepository.buildWrappedSummary()
        }
    }
}

@Composable
fun StatsScreen(
    onBack: () -> Unit,
    onOpenWrapped: () -> Unit,
    bottomContentPadding: Dp = 32.dp,
    viewModel: StatsViewModel = hiltViewModel()
) {
    val timeframe by viewModel.timeframe.collectAsStateWithLifecycle()
    val dashboard by viewModel.dashboard.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NoirCircleButton(onClick = onBack, contentDescription = "Back") {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    }
                    Column {
                        Text(
                            text = "Listening Stats",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold)
                        )
                        Text(
                            text = "Echo Analytics & Taste DNA",
                            style = MaterialTheme.typography.labelMedium,
                            color = noirColors.textMuted
                        )
                    }
                }
                Button(
                    onClick = onOpenWrapped,
                    colors = ButtonDefaults.buttonColors(containerColor = noirColors.echoAccent),
                    shape = CircleShape
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Wrapped")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatsTimeframe.entries.forEach { tf ->
                    FilterChip(
                        selected = timeframe == tf,
                        onClick = { viewModel.selectTimeframe(tf) },
                        label = { Text(tf.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = noirColors.echoAccentSoft,
                            selectedLabelColor = noirColors.echoAccent
                        )
                    )
                }
            }
        }

        val data = dashboard
        if (data == null) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = noirColors.echoAccent)
                }
            }
        } else {
            // Metrics Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatMetricBox(
                        value = "${(data.totalListenMs / 60_000L)}m",
                        label = "Listen Time",
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricBox(
                        value = "${data.totalPlays}",
                        label = "Plays",
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricBox(
                        value = "${data.uniqueTracks}",
                        label = "Tracks",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Vibe Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = noirColors.echoAccentSoft,
                    border = BorderStroke(1.dp, noirColors.echoAccentBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "YOUR LISTENING VIBE • ${data.peakHourLabel.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = noirColors.echoAccent
                        )
                        Text(
                            text = data.vibeTitle,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                        )
                        Text(
                            text = data.vibeSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Animated Expressive Bar Chart
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = noirColors.cardSurface,
                    border = BorderStroke(1.dp, noirColors.borderMedium)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.BarChart, contentDescription = null, tint = noirColors.echoAccent)
                            Text(
                                text = "Listening Cadence",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            data.barBuckets.forEach { (lbl, frac) ->
                                val animFrac by animateFloatAsState(
                                    targetValue = frac,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                    label = "bar_$lbl"
                                )
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(22.dp)
                                            .fillMaxHeight(animFrac.coerceIn(0.08f, 0.85f))
                                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(noirColors.echoAccent, noirColors.echoAccent.copy(alpha = 0.35f))
                                                )
                                            )
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(lbl, style = MaterialTheme.typography.labelSmall, color = noirColors.textMuted)
                                }
                            }
                        }
                    }
                }
            }

            // Top Songs
            item {
                Text(
                    text = "Top Tracks (${data.topSongs.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
            if (data.topSongs.isEmpty()) {
                item {
                    Text(
                        text = "No playback stats recorded for this window yet. Play tracks to populate your charts!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = noirColors.textMuted
                    )
                }
            } else {
                itemsIndexed(data.topSongs) { idx, item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = noirColors.cardSurface,
                        border = BorderStroke(1.dp, noirColors.borderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "#${idx + 1}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (idx < 3) noirColors.echoAccent else noirColors.textMuted,
                                modifier = Modifier.width(28.dp)
                            )
                            AsyncImage(
                                model = item.artworkUri,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(noirColors.glassPill)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.artist, style = MaterialTheme.typography.labelSmall, color = noirColors.textMuted, maxLines = 1)
                            }
                            Text(
                                text = "${item.playCount}x",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = noirColors.echoAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMetricBox(value: String, label: String, modifier: Modifier = Modifier) {
    val noirColors = LocalNoirColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = noirColors.cardSurface,
        border = BorderStroke(1.dp, noirColors.borderMedium)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), color = noirColors.echoAccent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = noirColors.textMuted)
        }
    }
}

@Composable
fun WrappedScreen(
    onBack: () -> Unit,
    viewModel: StatsViewModel = hiltViewModel()
) {
    val wrapped by viewModel.wrapped.collectAsStateWithLifecycle()
    val noirColors = LocalNoirColors.current
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.loadWrapped()
    }

    val summary = wrapped
    if (summary == null) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = noirColors.echoAccent)
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { 4 })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1A050A), Color(0xFF09090C), Color(0xFF050507))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { slide ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                when (slide) {
                    0 -> WrappedIntroSlide(summary)
                    1 -> WrappedTopTrackSlide(summary)
                    2 -> WrappedVibeAndArtistsSlide(summary)
                    else -> WrappedReceiptSlide(
                        summary = summary,
                        onShare = {
                            val shareText = buildString {
                                append("NOIR WRAPPED RECEIPT\n")
                                append("Archetype: ${summary.archetype}\n")
                                append("Vibe: ${summary.vibeTitle}\n")
                                append("Minutes Played: ${summary.totalMinutes}m (${summary.totalPlays} plays)\n")
                                summary.topSong?.let { append("Top Track: ${it.title} — ${it.artist}\n") }
                                summary.topArtist?.let { append("Top Artist: ${it.name}\n") }
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share NOIR Wrapped"))
                        }
                    )
                }
            }
        }

        // Top Story Indicators + Close
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(4) { idx ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (idx <= pagerState.currentPage) noirColors.echoAccent else Color.White.copy(alpha = 0.2f))
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NoirCircleButton(onClick = onBack, contentDescription = "Back") {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                }
                Text(
                    text = "NOIR WRAPPED",
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 3.sp, fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Spacer(Modifier.size(40.dp))
            }
        }
    }
}

@Composable
private fun WrappedIntroSlide(summary: WrappedSummary) {
    val noirColors = LocalNoirColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "YOUR SONIC IDENTITY",
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.5.sp),
            color = noirColors.echoAccent
        )
        Text(
            text = summary.archetype,
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black),
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            text = "${summary.totalMinutes} minutes • ${summary.totalPlays} plays • ${summary.uniqueArtists} artists",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White.copy(alpha = 0.8f),
            textAlign = TextAlign.Center
        )
        Text(
            text = "Swipe left to explore →",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.5f)
        )
    }
}

@Composable
private fun WrappedTopTrackSlide(summary: WrappedSummary) {
    val noirColors = LocalNoirColors.current
    val top = summary.topSong
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("MOST REPLAYED TRACK", style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.5.sp), color = noirColors.echoAccent)
        if (top != null) {
            Surface(
                modifier = Modifier.size(210.dp),
                shape = RoundedCornerShape(28.dp),
                shadowElevation = 20.dp,
                border = BorderStroke(1.5.dp, noirColors.echoAccent)
            ) {
                AsyncImage(
                    model = top.artworkUri,
                    contentDescription = top.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Text(
                text = top.title,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = "${top.artist} • ${top.playCount} plays",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.78f)
            )
        } else {
            Text("Play music to reveal your #1 track!", color = Color.White, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun WrappedVibeAndArtistsSlide(summary: WrappedSummary) {
    val noirColors = LocalNoirColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("YOUR VIBE & TOP ARTISTS", style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp), color = noirColors.echoAccent)
        Text(
            text = summary.vibeTitle,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
            color = Color.White
        )
        Text(
            text = "${summary.peakWindow} • ${summary.vibeDescription}",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.78f),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        summary.topArtists.forEachIndexed { idx, artist ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.08f)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("#${idx + 1}  ${artist.name}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                    Text("${artist.playCount} plays", style = MaterialTheme.typography.labelMedium, color = noirColors.echoAccent)
                }
            }
        }
    }
}

@Composable
private fun WrappedReceiptSlide(summary: WrappedSummary, onShare: () -> Unit) {
    val noirColors = LocalNoirColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFF6F5F7)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "NOIR AUDIO RECEIPT",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black
                    ),
                    color = Color(0xFF141218)
                )
                Text(
                    text = "ARCHETYPE: ${summary.archetype.uppercase()} • ${summary.peakWindow.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = Color(0xFF54505C)
                )
                HorizontalDivider(color = Color(0xFF141218).copy(alpha = 0.25f))
                summary.topSongs.forEachIndexed { idx, s ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "0${idx + 1} ${s.title}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = Color(0xFF141218),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${s.playCount}x",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color(0xFFE04657)
                        )
                    }
                }
                HorizontalDivider(color = Color(0xFF141218).copy(alpha = 0.25f))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("TOTAL LISTEN TIME", style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold), color = Color(0xFF141218))
                    Text("${summary.totalMinutes} MIN", style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold), color = Color(0xFF141218))
                }
            }
        }

        Button(
            onClick = onShare,
            colors = ButtonDefaults.buttonColors(containerColor = noirColors.echoAccent),
            shape = CircleShape
        ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Share NOIR Receipt")
        }
    }
}

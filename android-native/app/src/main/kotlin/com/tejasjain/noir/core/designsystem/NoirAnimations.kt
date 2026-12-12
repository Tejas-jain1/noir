package com.tejasjain.noir.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tejasjain.noir.core.util.ArtworkPalette
import com.tejasjain.noir.playback.BeatSnapshot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun Modifier.noirBouncyPress(pressedScale: Float = 0.95f): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "noirPressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun BeatReactiveAuroraBackdrop(
    palette: ArtworkPalette,
    beat: BeatSnapshot,
    isPlaying: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "auroraOrbs")
    val orbitA by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbitA"
    )
    val orbitB by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(21_000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbitB"
    )
    val smoothBass by animateFloatAsState(
        targetValue = if (enabled && isPlaying) beat.bass else 0.08f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "auroraBass"
    )
    val smoothPulse by animateFloatAsState(
        targetValue = if (enabled && isPlaying) beat.beatPulse else 0f,
        animationSpec = tween(160),
        label = "auroraPulse"
    )
    val smoothTreble by animateFloatAsState(
        targetValue = if (enabled && isPlaying) beat.treble else 0.05f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "auroraTreble"
    )

    val bg = MaterialTheme.colorScheme.background
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(bg)
        if (!enabled) return@Canvas

        val w = size.width
        val h = size.height
        val baseDim = minOf(w, h)

        // Orb 1: Primary Artwork / Crimson Bass Orb
        val r1 = baseDim * (0.62f + smoothBass * 0.28f + smoothPulse * 0.14f)
        val c1 = Offset(
            x = w * (0.28f + 0.18f * cos(orbitA)),
            y = h * (0.22f + 0.10f * sin(orbitA * 1.2f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.primary.copy(alpha = (0.36f + smoothBass * 0.24f).coerceIn(0.18f, 0.65f)),
                    palette.primary.copy(alpha = 0.06f),
                    Color.Transparent
                ),
                center = c1,
                radius = r1
            ),
            radius = r1,
            center = c1
        )

        // Orb 2: Secondary Mid-Range Drift Orb
        val r2 = baseDim * (0.70f + beat.mid * 0.22f)
        val c2 = Offset(
            x = w * (0.76f + 0.16f * sin(orbitB)),
            y = h * (0.38f + 0.14f * cos(orbitB * 0.9f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.secondary.copy(alpha = (0.32f + beat.mid * 0.20f).coerceIn(0.15f, 0.55f)),
                    Color.Transparent
                ),
                center = c2,
                radius = r2
            ),
            radius = r2,
            center = c2
        )

        // Orb 3: Lower Ambient Treble Shimmer
        val r3 = baseDim * (0.58f + smoothTreble * 0.24f)
        val c3 = Offset(
            x = w * (0.50f + 0.22f * cos(orbitB * 1.3f + 1.2f)),
            y = h * (0.78f + 0.08f * sin(orbitA * 0.8f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.ambient.copy(alpha = (0.45f + smoothTreble * 0.25f).coerceIn(0.2f, 0.72f)),
                    Color.Transparent
                ),
                center = c3,
                radius = r3
            ),
            radius = r3,
            center = c3
        )
    }
}

@Composable
fun SquigglySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    isPlaying: Boolean,
    squigglyEnabled: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(value) }
    val displayValue = if (dragging) dragValue else value.coerceIn(0f, 1f)

    val wavePhaseTransition = rememberInfiniteTransition(label = "squigglyPhase")
    val wavePhase by wavePhaseTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
    val amplitudeFactor by animateFloatAsState(
        targetValue = if (squigglyEnabled && isPlaying && !dragging) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "squigglyAmp"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(frac)
                    onValueChangeFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        dragValue = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onValueChange(dragValue)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragValue = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onValueChange(dragValue)
                    },
                    onDragEnd = {
                        dragging = false
                        onValueChangeFinished()
                    },
                    onDragCancel = {
                        dragging = false
                        onValueChangeFinished()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            val pad = 8.dp.toPx()
            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
            val thumbX = pad + usableW * displayValue

            // Inactive straight track
            drawLine(
                color = inactiveColor,
                start = Offset(thumbX, cy),
                end = Offset(pad + usableW, cy),
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Active squiggly path
            val activeLen = (thumbX - pad).coerceAtLeast(0f)
            if (activeLen > 1f) {
                val maxAmp = 3.6.dp.toPx() * amplitudeFactor
                if (maxAmp < 0.25f) {
                    drawLine(
                        color = activeColor,
                        start = Offset(pad, cy),
                        end = Offset(thumbX, cy),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                } else {
                    val path = Path()
                    val step = 3.dp.toPx()
                    val wavelength = 28.dp.toPx()
                    path.moveTo(pad, cy)
                    var x = 0f
                    while (x <= activeLen) {
                        val edgeTaper = minOf(1f, x / 18f, (activeLen - x) / 14f).coerceIn(0f, 1f)
                        val y = cy + sin((x / wavelength) * (2f * PI.toFloat()) - wavePhase) * maxAmp * edgeTaper
                        path.lineTo(pad + x, y)
                        x += step
                    }
                    path.lineTo(thumbX, cy)
                    drawPath(
                        path = path,
                        color = activeColor,
                        style = Stroke(width = 3.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Glowing Thumb
            val thumbR = if (dragging) 9.dp.toPx() else 6.5.dp.toPx()
            drawCircle(
                color = activeColor.copy(alpha = 0.28f),
                radius = thumbR * 1.9f,
                center = Offset(thumbX, cy)
            )
            drawCircle(
                color = activeColor,
                radius = thumbR,
                center = Offset(thumbX, cy)
            )
        }
    }
}

@Composable
fun HeartBurstButton(
    isLiked: Boolean,
    onToggle: () -> Unit,
    accentColor: Color,
    inactiveTint: Color,
    iconSize: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val scale = remember { Animatable(1f) }
    val burstProgress = remember { Animatable(0f) }
    var previousLiked by remember { mutableStateOf(isLiked) }

    LaunchedEffect(isLiked) {
        if (isLiked && !previousLiked) {
            scale.snapTo(0.75f)
            burstProgress.snapTo(0f)
            scale.animateTo(
                targetValue = 1.28f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh)
            )
            scale.animateTo(1f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
        previousLiked = isLiked
    }

    LaunchedEffect(isLiked) {
        if (isLiked) {
            burstProgress.snapTo(0.01f)
            burstProgress.animateTo(1f, animationSpec = tween(480, easing = FastOutSlowInEasing))
        }
    }

    Box(modifier = modifier.size(44.dp), contentAlignment = Alignment.Center) {
        if (burstProgress.value in 0.01f..0.98f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = burstProgress.value
                val cx = size.width / 2f
                val cy = size.height / 2f
                val alpha = (1f - p).coerceIn(0f, 1f)
                val maxR = size.minDimension * 0.48f
                drawCircle(
                    color = accentColor.copy(alpha = alpha * 0.4f),
                    radius = maxR * p,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx())
                )
                for (i in 0 until 8) {
                    val angle = (i * 45.0) * (PI / 180.0)
                    val dist = maxR * (0.35f + p * 0.65f)
                    val px = cx + (cos(angle) * dist).toFloat()
                    val py = cy + (sin(angle) * dist).toFloat()
                    drawCircle(
                        color = accentColor.copy(alpha = alpha),
                        radius = (2.8.dp.toPx() * (1f - p * 0.5f)).coerceAtLeast(1f),
                        center = Offset(px, py)
                    )
                }
            }
        }
        IconButton(onClick = onToggle) {
            Icon(
                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isLiked) "Unlike" else "Like",
                tint = if (isLiked) accentColor else inactiveTint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    }
            )
        }
    }
}

@Composable
fun AudioSpectrumVisualizer(
    bars: List<Float>,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
    mirrored: Boolean = false
) {
    Canvas(modifier = modifier) {
        if (bars.isEmpty()) return@Canvas
        val count = bars.size
        val slotW = size.width / count.toFloat()
        val barW = (slotW * 0.56f).coerceAtLeast(2.dp.toPx())
        val radius = CornerRadius(barW / 2f, barW / 2f)

        bars.forEachIndexed { idx, level ->
            val clamped = level.coerceIn(0.04f, 1f)
            val x = idx * slotW + (slotW - barW) / 2f
            val h = size.height * clamped
            val y = if (mirrored) (size.height - h) / 2f else size.height - h
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(primaryColor, secondaryColor)),
                topLeft = Offset(x, y),
                size = Size(barW, h),
                cornerRadius = radius
            )
        }
    }
}

@Composable
fun SonarPulseRings(
    level: Float,
    isActive: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "sonar")
    val p1 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "s1"
    )
    val p2 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, delayMillis = 700, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "s2"
    )
    val p3 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, delayMillis = 1400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "s3"
    )

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = size.minDimension / 2f
        val boost = 1f + level * 0.25f

        if (isActive) {
            listOf(p1, p2, p3).forEach { p ->
                val radius = (maxR * 0.34f + maxR * 0.64f * p) * boost.coerceAtMost(1.18f)
                val alpha = (1f - p).coerceIn(0f, 1f) * (0.45f + level * 0.4f)
                drawCircle(
                    color = accentColor.copy(alpha = alpha),
                    radius = radius.coerceAtMost(maxR),
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        } else {
            drawCircle(
                color = accentColor.copy(alpha = 0.22f),
                radius = maxR * 0.45f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}

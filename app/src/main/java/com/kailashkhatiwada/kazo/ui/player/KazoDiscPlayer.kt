package com.kailashkhatiwada.kazo.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kailashkhatiwada.kazo.ui.extras.KazoSignatureGradient
import com.kailashkhatiwada.kazo.ui.extras.KazoWave
import com.kailashkhatiwada.kazo.utils.ThumbnailUtils
import kotlin.math.abs
import kotlin.math.sin

/** Kazo signature colours (violet -> magenta -> cyan), shared by the disc player. */
internal val KazoViolet = Color(0xFF8B5CF6)
internal val KazoMagenta = Color(0xFFD946EF)
internal val KazoCyan = Color(0xFF22D3EE)

internal fun kazoGradientColor(t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return if (f < 0.5f) lerp(KazoViolet, KazoMagenta, f * 2f)
    else lerp(KazoMagenta, KazoCyan, (f - 0.5f) * 2f)
}

/**
 * Rotation that only advances while [isPlaying]; pausing freezes the disc
 * exactly where it is instead of snapping back. One Animatable, no blur.
 */
@Composable
internal fun rememberDiscRotation(isPlaying: Boolean, millisPerTurn: Int = 14000): Float {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (true) {
                val start = rotation.value % 360f
                rotation.snapTo(start)
                rotation.animateTo(
                    targetValue = start + 360f,
                    animationSpec = tween(
                        durationMillis = (millisPerTurn * (360f - start) / 360f).toInt().coerceAtLeast(1),
                        easing = LinearEasing
                    )
                )
            }
        }
    }
    return rotation.value
}

/**
 * The Kazo vinyl: circular artwork pressed into a grooved disc with a
 * gradient centre label carrying the Kazo Wave. Rotates while playing.
 * [accent] is the artwork's dominant colour, used for the outer glow ring.
 */
@Composable
internal fun KazoVinylDisc(
    thumbnailUrl: String?,
    title: String?,
    isPlaying: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    showTonearm: Boolean = true
) {
    val rotation = rememberDiscRotation(isPlaying)
    var thumbUrl by remember(thumbnailUrl) {
        androidx.compose.runtime.mutableStateOf(
            thumbnailUrl?.let { ThumbnailUtils.getHighQualityThumbnail(it) }.orEmpty()
        )
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // Coloured halo behind the disc (cheap radial gradient, no blur).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { scaleX = 1.12f; scaleY = 1.12f }
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.45f), Color.Transparent)
                    ),
                    shape = CircleShape
                )
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(28.dp, CircleShape, spotColor = accent.copy(alpha = 0.55f))
                .clip(CircleShape)
                .background(Color(0xFF0B0B18))
                .border(2.dp, KazoSignatureGradient, CircleShape)
                .graphicsLayer { rotationZ = rotation },
            contentAlignment = Alignment.Center
        ) {
            if (thumbUrl.isNotBlank()) {
                AsyncImage(
                    model = thumbUrl,
                    contentDescription = title ?: "Album art",
                    modifier = Modifier
                        .fillMaxSize(0.86f)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop,
                    onError = {
                        val fallback = thumbnailUrl?.let { ThumbnailUtils.getMediumQualityThumbnail(it) }.orEmpty()
                        if (thumbUrl != fallback) thumbUrl = fallback
                    }
                )
            }
            // Vinyl grooves + sheen, drawn once per frame of rotation.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                var groove = 0.96f
                while (groove > 0.30f) {
                    drawCircle(
                        color = Color.Black.copy(alpha = if (groove > 0.86f) 0.28f else 0.16f),
                        radius = r * groove,
                        style = Stroke(width = size.minDimension * 0.006f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.05f),
                        radius = r * (groove - 0.018f),
                        style = Stroke(width = size.minDimension * 0.004f)
                    )
                    groove -= 0.055f
                }
            }
            // Centre label with the Kazo Wave.
            Box(
                modifier = Modifier
                    .fillMaxSize(0.30f)
                    .clip(CircleShape)
                    .background(KazoSignatureGradient)
                    .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                KazoWave(
                    modifier = Modifier.fillMaxSize(0.62f),
                    barCount = 11,
                    color = Color.White
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize(0.16f)
                        .clip(CircleShape)
                        .background(Color(0xFF0B0B18))
                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                )
            }
        }

        if (showTonearm) {
            // Tonearm-style accent: a fixed arc + pivot dot over the disc edge.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                drawArc(
                    color = Color.White.copy(alpha = 0.55f),
                    startAngle = -72f,
                    sweepAngle = 58f,
                    useCenter = false,
                    topLeft = Offset(center.x - r * 0.98f, center.y - r * 0.98f),
                    size = androidx.compose.ui.geometry.Size(r * 1.96f, r * 1.96f),
                    style = Stroke(width = size.minDimension * 0.012f, cap = StrokeCap.Round)
                )
                val pivot = Offset(center.x + r * 0.72f, center.y - r * 0.72f)
                drawCircle(color = KazoMagenta, radius = size.minDimension * 0.030f, center = pivot)
                drawCircle(color = Color.White, radius = size.minDimension * 0.013f, center = pivot)
            }
        }
    }
}

/**
 * Waveform seek bar: a row of vertical bars; the played portion is painted
 * in the Kazo gradient. Tap or drag to seek, wired to the same callbacks the
 * old Slider used ([onSeekChange] fraction while scrubbing, [onSeekFinished]
 * on release/tap).
 */
@Composable
internal fun KazoWaveformSeekBar(
    fraction: Float,
    isPlaying: Boolean,
    onSeekChange: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    modifier: Modifier = Modifier,
    barCount: Int = 52
) {
    val heights = remember(barCount) {
        FloatArray(barCount) { i ->
            val a = abs(sin(i * 0.55f)) * 0.55f
            val b = abs(sin(i * 0.17f + 1.3f)) * 0.35f
            val c = abs(sin(i * 1.31f + 0.4f)) * 0.18f
            (0.22f + a + b + c).coerceIn(0.18f, 1f)
        }
    }
    val primary = MaterialTheme.colorScheme.primary
    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onSeekChange((offset.x / size.width).coerceIn(0f, 1f))
                    onSeekFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = { onSeekFinished() },
                    onDragCancel = { onSeekFinished() }
                ) { change, _ ->
                    change.consume()
                    onSeekChange((change.position.x / size.width).coerceIn(0f, 1f))
                }
            }
    ) {
        if (barCount <= 0 || size.width <= 0f) return@Canvas
        val slot = size.width / barCount
        val barWidth = (slot * 0.52f).coerceAtLeast(2f)
        val playedX = size.width * fraction.coerceIn(0f, 1f)
        for (i in 0 until barCount) {
            val x = slot * i + slot / 2f
            val h = size.height * heights[i]
            val played = x <= playedX
            val nearHead = abs(x - playedX) < slot
            drawLine(
                color = when {
                    played -> kazoGradientColor(i.toFloat() / barCount)
                    else -> Color.White.copy(alpha = 0.22f)
                },
                start = Offset(x, (size.height - h) / 2f),
                end = Offset(x, (size.height + h) / 2f),
                strokeWidth = if (nearHead && isPlaying) barWidth * 1.35f else barWidth,
                cap = StrokeCap.Round
            )
        }
        // Playhead dot.
        drawCircle(
            color = Color.White,
            radius = size.height * 0.075f,
            center = Offset(playedX.coerceIn(0f, size.width), size.height / 2f)
        )
        drawCircle(
            color = primary.copy(alpha = 0.35f),
            radius = size.height * 0.14f,
            center = Offset(playedX.coerceIn(0f, size.width), size.height / 2f)
        )
    }
}

/** Small animated wave bars for the mini player; static when paused. */
@Composable
internal fun KazoAnimatedWaveBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 5
) {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            val anim = Animatable(0f)
            while (true) {
                anim.snapTo(0f)
                anim.animateTo(6.283f, tween(900, easing = LinearEasing)) { phase = value }
            }
        }
    }
    Canvas(modifier = modifier) {
        if (barCount <= 0) return@Canvas
        val slot = size.width / barCount
        val barWidth = (slot * 0.45f).coerceAtLeast(2f)
        for (i in 0 until barCount) {
            val level = if (isPlaying) {
                0.30f + 0.70f * abs(sin(phase + i * 0.9f))
            } else {
                0.30f + 0.25f * abs(sin(i * 0.9f))
            }
            val h = size.height * level
            val x = slot * i + slot / 2f
            drawLine(
                color = kazoGradientColor(i.toFloat() / barCount.coerceAtLeast(1)),
                start = Offset(x, (size.height - h) / 2f),
                end = Offset(x, (size.height + h) / 2f),
                strokeWidth = barWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

/** Fixed-size disc thumbnail for the mini player. */
@Composable
internal fun KazoMiniDisc(
    thumbnailUrl: String?,
    title: String?,
    isPlaying: Boolean,
    size: Dp,
    modifier: Modifier = Modifier
) {
    KazoVinylDisc(
        thumbnailUrl = thumbnailUrl,
        title = title,
        isPlaying = isPlaying,
        accent = MaterialTheme.colorScheme.primary,
        modifier = modifier.size(size),
        showTonearm = false
    )
}

/**
 * Animated sound waves while playing: three layered sine strokes in the
 * Kazo gradient. One Animatable, three paths per frame — cheap on budget
 * phones. Freezes (flat, dim) when paused.
 */
@Composable
internal fun KazoPlayingWaves(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            val anim = Animatable(0f)
            while (true) {
                anim.snapTo(0f)
                anim.animateTo(6.283f, tween(1600, easing = LinearEasing)) { phase = value }
            }
        }
    }
    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val layers = listOf(
            Triple(KazoViolet, 1.0f, 0.85f),
            Triple(KazoMagenta, 0.72f, 0.60f),
            Triple(KazoCyan, 0.48f, 0.45f)
        )
        val steps = 64
        layers.forEachIndexed { layer, (color, ampScale, alpha) ->
            val path = androidx.compose.ui.graphics.Path()
            for (i in 0..steps) {
                val x = size.width * i / steps
                val envelope = sin(3.14159f * i / steps)
                val amp = if (isPlaying) size.height * 0.42f * ampScale * envelope else size.height * 0.04f
                val y = size.height / 2f + amp * sin(phase * (1f + layer * 0.35f) + i * 0.42f + layer * 1.7f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = color.copy(alpha = if (isPlaying) alpha else alpha * 0.4f),
                style = Stroke(width = size.height * 0.07f, cap = StrokeCap.Round)
            )
        }
    }
}

package com.kailashkhatiwada.kazo.ui.player

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kailashkhatiwada.kazo.model.MusicItem
import com.kailashkhatiwada.kazo.ui.extras.KazoSignatureGradient
import com.kailashkhatiwada.kazo.viewmodel.MusicPlayerViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private data class MiniPlayerUiState(
    val track: MusicItem? = null,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val isBuffering: Boolean = false,
    val canSkipNext: Boolean = false
)

private data class MiniPlayerProgressState(
    val currentPosition: Long = 0L,
    val duration: Long = 0L
)

/**
 * Kazo floating-pill mini player (v2.3.0): a glass pill with a small rotating
 * vinyl disc, title/artist, animated wave bars while playing, gradient
 * play/pause + next, and a gradient progress hairline along the bottom.
 * Click expands, horizontal swipe on the text skips, hairline tap/drag seeks
 * — all behaviours preserved from the previous mini player.
 */
@Composable
fun MiniPlayer(
    viewModel: MusicPlayerViewModel,
    onNavigateToPlayer: () -> Unit,
    onCollapseToFloating: (() -> Unit)? = null,
    isDocked: Boolean = true,
    modifier: Modifier = Modifier,
    transition: PlayerTransition? = null
) {
    val miniPlayerUiStateFlow = remember(viewModel) {
        viewModel.playbackState
            .map { state ->
                MiniPlayerUiState(
                    track = state.currentTrack,
                    isPlaying = state.isPlaying,
                    isLoading = state.isLoading,
                    isBuffering = state.isBuffering,
                    canSkipNext = state.playlist.size > 1
                )
            }
            .distinctUntilChanged()
    }
    val miniPlayerUiState by miniPlayerUiStateFlow.collectAsStateWithLifecycle(initialValue = MiniPlayerUiState())
    val track = miniPlayerUiState.track ?: return
    val isPlaying = miniPlayerUiState.isPlaying
    val isBusy = miniPlayerUiState.isLoading || miniPlayerUiState.isBuffering

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val compactLayout = maxWidth < 360.dp
        val cardHeight = if (compactLayout) 66.dp else 72.dp
        val artworkSize = if (compactLayout) 46.dp else 52.dp
        val playButtonSize = if (compactLayout) 40.dp else 44.dp
        val statusText = when {
            miniPlayerUiState.isBuffering -> "Buffering"
            miniPlayerUiState.isLoading -> "Loading track"
            track.isLive -> "Live"
            isPlaying -> ""
            else -> "Paused"
        }
        val supportingText = track.artist.ifBlank { statusText }.ifBlank { "Playing now" }

        val cardInteractionSource = remember { MutableInteractionSource() }
        val pillShape = RoundedCornerShape(999.dp)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(cardHeight)
                .shadow(
                    elevation = if (isDocked) 10.dp else 16.dp,
                    shape = pillShape,
                    spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                )
                .clip(pillShape)
                .onPlaced { if (it.isAttached) transition?.dockPlayer = it.boundsInRoot() }
                .onGloballyPositioned { coordinates ->
                    transition?.dockPlayer = coordinates.boundsInRoot()
                }
                .graphicsLayer {
                    alpha = if (transition?.origin != null) 1f - transition.stage(0.01f, 0.08f) else 1f
                }
                .clickable(
                    interactionSource = cardInteractionSource,
                    indication = LocalIndication.current
                ) { onNavigateToPlayer() }
                .animateContentSize(),
            shape = pillShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            ),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Signature sheen across the pill.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    KazoViolet.copy(alpha = 0.16f),
                                    Color.Transparent,
                                    KazoCyan.copy(alpha = 0.12f)
                                )
                            )
                        )
                )

                val swipeTravel = remember { floatArrayOf(0f) }
                val horizontalDragState = rememberDraggableState { delta -> swipeTravel[0] += delta }
                val haptics = LocalHapticFeedback.current
                val density = LocalDensity.current
                val swipeThreshold = with(density) { 48.dp.toPx() }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(artworkSize)
                            .onPlaced { if (it.isAttached) transition?.dockArtwork = it.boundsInRoot() }
                            .onGloballyPositioned { coordinates ->
                                transition?.dockArtwork = coordinates.boundsInRoot()
                            }
                            .graphicsLayer {
                                alpha = if (transition?.origin?.artwork != null) {
                                    1f - transition.stage(0.01f, 0.04f)
                                } else 1f
                            }
                    ) {
                        coil.compose.AsyncImage(
                            model = track.thumbnailUrl,
                            contentDescription = track.title,
                            modifier = Modifier
                                .size(artworkSize)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    }

                    Spacer(modifier = Modifier.width(if (compactLayout) 10.dp else 12.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .onPlaced { if (it.isAttached) transition?.dockTitle = it.boundsInRoot() }
                            .onGloballyPositioned { coordinates ->
                                transition?.dockTitle = coordinates.boundsInRoot()
                            }
                            .graphicsLayer {
                                alpha = if (transition?.origin?.title != null) {
                                    1f - transition.stage(0.01f, 0.04f)
                                } else 1f
                            }
                            .draggable(
                                state = horizontalDragState,
                                orientation = Orientation.Horizontal,
                                onDragStopped = { velocity ->
                                    val travel = swipeTravel[0]
                                    if (kotlin.math.abs(travel) >= swipeThreshold || kotlin.math.abs(velocity) >= 1200f) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (travel < 0f || velocity < -1200f) {
                                            viewModel.next()
                                        } else {
                                            viewModel.previous()
                                        }
                                    }
                                    swipeTravel[0] = 0f
                                }
                            ),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            KazoAnimatedWaveBars(
                                isPlaying = isPlaying,
                                modifier = Modifier.width(22.dp).height(12.dp),
                                barCount = 5
                            )
                            Text(
                                text = supportingText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (compactLayout) 2.dp else 4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (isPlaying) viewModel.pause() else viewModel.resume()
                            },
                            enabled = !miniPlayerUiState.isLoading || isPlaying,
                            modifier = Modifier
                                .size(playButtonSize)
                                .shadow(8.dp, CircleShape, spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                                .background(brush = KazoSignatureGradient, shape = CircleShape)
                        ) {
                            if (isBusy && !isPlaying) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        if (!compactLayout && miniPlayerUiState.canSkipNext) {
                            IconButton(
                                onClick = { viewModel.next() },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SkipNext,
                                    contentDescription = "Next",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        if (onCollapseToFloating != null) {
                            IconButton(
                                onClick = onCollapseToFloating,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloseFullscreen,
                                    contentDescription = "Collapse to floating",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                MiniPlayerProgress(
                    viewModel = viewModel,
                    isLive = track.isLive,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 22.dp)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerProgress(
    viewModel: MusicPlayerViewModel,
    isLive: Boolean,
    modifier: Modifier = Modifier
) {
    if (isLive) return

    val miniPlayerProgressFlow = remember(viewModel) {
        viewModel.playbackState
            .map { state ->
                MiniPlayerProgressState(
                    currentPosition = state.currentPosition,
                    duration = state.duration
                )
            }
            .distinctUntilChanged()
    }
    val miniPlayerProgress by miniPlayerProgressFlow.collectAsStateWithLifecycle(initialValue = MiniPlayerProgressState())
    val duration = miniPlayerProgress.duration
    if (duration <= 0L) return

    val progressFraction =
        (miniPlayerProgress.currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(3.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.14f))
            .pointerInput(duration) {
                if (duration <= 0L) return@pointerInput
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                    viewModel.seekTo((fraction * duration).toLong())
                }
            }
            .pointerInput(duration) {
                if (duration <= 0L) return@pointerInput
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                    viewModel.seekTo((fraction * duration).toLong())
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(progressFraction)
                .clip(RoundedCornerShape(999.dp))
                .background(KazoSignatureGradient)
        )
    }
}

@Composable
fun MiniVisualizer(modifier: Modifier = Modifier) {
    val barCount = 4
    val infiniteTransition = rememberInfiniteTransition(label = "visualizer")

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(barCount) { index ->
            val heightPercent by infiniteTransition.animateFloat(
                initialValue = 0.2f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 300 + (index * 100),
                        delayMillis = index * 50,
                        easing = FastOutSlowInEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar_$index"
            )

            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(heightPercent)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
        }
    }
}

private fun formatMiniPlayerTime(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format("%d:%02d", minutes, seconds)
}

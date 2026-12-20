package com.kailashkhatiwada.kazo.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kailashkhatiwada.kazo.data.db.DownloadEntity
import com.kailashkhatiwada.kazo.model.MusicItem
import com.kailashkhatiwada.kazo.model.PlaybackMediaMode
import com.kailashkhatiwada.kazo.model.PlaybackState
import com.kailashkhatiwada.kazo.model.RepeatMode
import com.kailashkhatiwada.kazo.ui.extras.KazoSignatureGradient
import com.kailashkhatiwada.kazo.ui.extras.KazoWave
import com.kailashkhatiwada.kazo.ui.player.PlayerTransition
import com.kailashkhatiwada.kazo.ui.player.easeOutCubic
import com.kailashkhatiwada.kazo.ui.player.flyTitle
import com.kailashkhatiwada.kazo.ui.playlist.rememberPlaylistDominantColor
import com.kailashkhatiwada.kazo.ui.theme.Emerald500
import com.kailashkhatiwada.kazo.utils.ShareUtils
import com.kailashkhatiwada.kazo.utils.ThumbnailUtils
import com.kailashkhatiwada.kazo.viewmodel.MusicPlayerViewModel

/**
 * Kazo player controls (v2.3.3, clean default): centred title/artist,
 * default timeline slider, shuffle/prev/play/next/repeat, download, and one
 * quiet action row (Like / Lyrics / Queue / More). Everything else lives
 * in the More sheet so the playing screen breathes.
 */
@Composable
internal fun PlayerControlsAndActionsSection(
    viewModel: MusicPlayerViewModel,
    playbackState: PlaybackState,
    favoriteTracks: List<MusicItem>,
    progress: Long,
    duration: Long,
    isDraggingSlider: Boolean,
    dragFraction: Float,
    onSliderChange: (Float) -> Unit,
    onSliderFinished: () -> Unit,
    hasQueueOrRelated: Boolean,
    onShowQueueSheet: () -> Unit,
    onShowLyrics: () -> Unit = {},
    onShowMore: () -> Unit = {},
    transition: PlayerTransition? = null,
    cardTop: () -> Float = { 0f }
) {
    val context = LocalContext.current
    val currentTrack = playbackState.currentTrack
    val songAccentColor = rememberPlaylistDominantColor(
        coverUrl = currentTrack?.thumbnailUrl.orEmpty(),
        fallbackColor = MaterialTheme.colorScheme.primary
    )
    val isPlaying = playbackState.isPlaying
    val isLiked = currentTrack?.let { t -> favoriteTracks.any { it.id == t.id } } == true
    val allDownloads by viewModel.dbAllDownloads.collectAsStateWithLifecycle()
    val isDownloaded = currentTrack?.let { t ->
        allDownloads.any { it.trackId == t.id && it.status == DownloadEntity.STATUS_COMPLETED }
    } == true

    val titleRest = remember { floatArrayOf(Float.NaN, Float.NaN) }
    fun updateTitleRest(coords: LayoutCoordinates) {
        val card = transition?.cardCoordinates
        if (card != null && card.isAttached && coords.isAttached) {
            val local = card.localPositionOf(coords, Offset.Zero)
            titleRest[0] = local.x; titleRest[1] = local.y
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                if (transition != null) {
                    val shown = easeOutCubic(transition.stage(0.25f, 1f))
                    alpha = shown
                    translationY = 16.dp.toPx() * (1f - shown)
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // --- Big centred typography + Kazo Wave signature ---
        AnimatedContent(
            targetState = currentTrack,
            transitionSpec = {
                (fadeIn(animationSpec = tween(300)) + slideInVertically { height -> height / 4 })
                    .togetherWith(fadeOut(animationSpec = tween(300)) + slideOutVertically { height -> -height / 4 })
            },
            label = "SongInfoTransition"
        ) { track ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onPlaced { if (it.isAttached) updateTitleRest(it) }
                    .onGloballyPositioned { updateTitleRest(it) }
                    .graphicsLayer {
                        if (transition != null) {
                            flyTitle(
                                from = transition.origin?.title,
                                playerOrigin = transition.origin?.player,
                                restX = titleRest[0],
                                restY = titleRest[1],
                                progress = transition.expansion.value,
                                cardTop = cardTop()
                            )
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = track?.title ?: "Not Playing",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    lineHeight = 34.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = track?.artist ?: "Unknown Artist",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // --- Default timeline slider ---
        val sliderFraction = when {
            isDraggingSlider -> dragFraction
            duration > 0L -> (progress.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
        Slider(
            value = sliderFraction,
            onValueChange = onSliderChange,
            onValueChangeFinished = onSliderFinished,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.30f)
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatPlayerTime(progress),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.9f)
            )
            Text(
                text = "-${formatPlayerTime((duration - progress).coerceAtLeast(0L))}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.55f)
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        // --- Shuffle chip | floating glass transport pill | Repeat chip ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PlayerToggleChip(
                icon = Icons.Default.Shuffle,
                label = "Shuffle",
                active = playbackState.isShuffleEnabled,
                accent = songAccentColor,
                onClick = { viewModel.toggleShuffle() }
            )

            val isTrackBusy = (playbackState.isLoading || playbackState.isBuffering) && !isPlaying
            Row(
                modifier = Modifier
                    .shadow(18.dp, RoundedCornerShape(999.dp), spotColor = songAccentColor.copy(alpha = 0.45f))
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(onClick = { viewModel.previous() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .shadow(16.dp, CircleShape, spotColor = songAccentColor.copy(alpha = 0.6f))
                        .clip(CircleShape)
                        .background(KazoSignatureGradient)
                        .clickable { if (isPlaying) viewModel.pause() else viewModel.resume() },
                    contentAlignment = Alignment.Center
                ) {
                    if (isTrackBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                IconButton(onClick = { viewModel.next() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                }
            }

            PlayerToggleChip(
                icon = if (playbackState.repeatMode == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                label = when (playbackState.repeatMode) {
                    RepeatMode.ONE -> "Repeat 1"
                    RepeatMode.ALL -> "Repeat all"
                    RepeatMode.OFF -> "Repeat"
                },
                active = playbackState.repeatMode != RepeatMode.OFF,
                accent = songAccentColor,
                onClick = { viewModel.toggleRepeat() }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // --- Clean action row: Like / Lyrics / Queue / More only.
        // Radio, Share, Speed, Sleep, EQ and Download live in More. ---
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerActionChip(
                icon = if (isDownloaded) Icons.Default.CheckCircle else Icons.Default.Download,
                label = if (isDownloaded) "Saved" else "Download",
                active = isDownloaded,
                onClick = {
                    currentTrack?.let {
                        viewModel.downloadTrack(it)
                        Toast.makeText(context, "Downloading…", Toast.LENGTH_SHORT).show()
                    }
                }
            )
            PlayerActionChip(
                icon = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                label = if (isLiked) "Liked" else "Like",
                active = isLiked,
                activeColor = Color(0xFFFF4D6D),
                onClick = { currentTrack?.let { viewModel.toggleFavorite(it) } }
            )
            PlayerActionChip(
                icon = Icons.Default.Lyrics,
                label = "Lyrics",
                onClick = onShowLyrics
            )
            PlayerActionChip(
                icon = Icons.Default.QueueMusic,
                label = "Queue",
                active = hasQueueOrRelated,
                onClick = onShowQueueSheet
            )
            PlayerActionChip(
                icon = Icons.Default.MoreHoriz,
                label = "More",
                onClick = onShowMore
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun PlayerToggleChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(64.dp)
            .clip(RoundedCornerShape(20.dp))
            .then(
                if (active) Modifier.background(
                    Brush.linearGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.45f)))
                ) else Modifier.background(Color.White.copy(alpha = 0.08f))
            )
            .border(
                1.dp,
                if (active) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.12f),
                RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color.White else Color.White.copy(alpha = 0.75f),
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (active) Color.White else Color.White.copy(alpha = 0.6f),
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(if (active) Color.White else Color.Transparent)
        )
    }
}

@Composable
private fun PlayerActionChip(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    activeColor: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = if (active) 0.16f else 0.08f))
            .border(
                1.dp,
                if (active) activeColor.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.12f),
                RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) activeColor else Color.White.copy(alpha = 0.88f),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

internal fun formatPlayerTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%d:%02d", minutes, seconds)
}

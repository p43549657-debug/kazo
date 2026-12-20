package com.kailashkhatiwada.kazo.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kailashkhatiwada.kazo.data.db.DownloadEntity
import com.kailashkhatiwada.kazo.model.MusicItem
import com.kailashkhatiwada.kazo.model.PlaybackState
import com.kailashkhatiwada.kazo.model.RepeatMode
import com.kailashkhatiwada.kazo.ui.extras.KazoSignatureGradient
import com.kailashkhatiwada.kazo.ui.player.PlayerTransition
import com.kailashkhatiwada.kazo.ui.player.easeOutCubic
import com.kailashkhatiwada.kazo.viewmodel.MusicPlayerViewModel
import kotlinx.coroutines.delay

/**
 * Now Playing controls (v2.4 clean, Raazi-style layout with a Kazo touch):
 * title left + heart right, artist below, slim timeline with elapsed/total,
 * small quality line, shuffle/prev/big play/next/repeat, and a bottom row
 * with only download (green check when downloaded) + queue. Subtle violet
 * gradient play button is the Kazo signature; everything else is quiet.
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
    val isPlaying = playbackState.isPlaying
    val isLiked = currentTrack?.let { t -> favoriteTracks.any { it.id == t.id } } == true
    val allDownloads by viewModel.dbAllDownloads.collectAsStateWithLifecycle()
    val isDownloaded = currentTrack?.let { t ->
        allDownloads.any { it.trackId == t.id && it.status == DownloadEntity.STATUS_COMPLETED }
    } == true

    // Small quality line from the actual player audio format (AAC 128 kbps · 44.1 kHz)
    var qualityText by remember(currentTrack?.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(currentTrack?.id, isPlaying) {
        repeat(6) {
            val format = runCatching { viewModel.getPlayer()?.audioFormat }.getOrNull()
            if (format != null && format.sampleRate > 0) {
                val codec = when {
                    format.sampleMimeType?.contains("mp4a") == true -> "AAC"
                    format.sampleMimeType?.contains("opus") == true -> "Opus"
                    format.sampleMimeType?.contains("flac") == true -> "FLAC"
                    format.sampleMimeType?.contains("mpeg") == true -> "MP3"
                    else -> "Audio"
                }
                val kbps = if (format.bitrate > 0) " ${format.bitrate / 1000} kbps" else ""
                val khz = String.format("%.1f kHz", format.sampleRate / 1000f)
                qualityText = "$codec$kbps · $khz"
                return@LaunchedEffect
            }
            delay(1200)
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
            }
    ) {
        // --- Title left + heart right, artist below ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentTrack?.title ?: "Not Playing",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = currentTrack?.artist ?: "Unknown Artist",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { currentTrack?.let { viewModel.toggleFavorite(it) } }) {
                Icon(
                    imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (isLiked) "Liked" else "Like",
                    tint = if (isLiked) Color(0xFFFF4D6D) else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // --- Slim timeline with elapsed / total ---
        val sliderFraction = when {
            isDraggingSlider -> dragFraction
            duration > 0L -> (progress.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
        Slider(
            value = sliderFraction,
            onValueChange = onSliderChange,
            onValueChangeFinished = onSliderFinished,
            modifier = Modifier.fillMaxWidth().height(28.dp),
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
                color = Color.White.copy(alpha = 0.85f)
            )
            Text(
                text = formatPlayerTime(duration),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.55f)
            )
        }
        if (qualityText != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = qualityText!!,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.45f),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // --- Shuffle / prev / big play-pause / next / repeat ---
        val isTrackBusy = (playbackState.isLoading || playbackState.isBuffering) && !isPlaying
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { viewModel.toggleShuffle() }, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Default.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (playbackState.isShuffleEnabled) Color(0xFFA78BFA)
                    else Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(onClick = { viewModel.previous() }, modifier = Modifier.size(56.dp)) {
                Icon(
                    Icons.Default.SkipPrevious,
                    contentDescription = "Previous",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .shadow(16.dp, CircleShape, spotColor = Color(0xFF8B5CF6).copy(alpha = 0.55f))
                    .clip(CircleShape)
                    .background(KazoSignatureGradient)
                    .clickable { if (isPlaying) viewModel.pause() else viewModel.resume() },
                contentAlignment = Alignment.Center
            ) {
                if (isTrackBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
            IconButton(onClick = { viewModel.next() }, modifier = Modifier.size(56.dp)) {
                Icon(
                    Icons.Default.SkipNext,
                    contentDescription = "Next",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }
            IconButton(onClick = { viewModel.toggleRepeat() }, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = if (playbackState.repeatMode == RepeatMode.ONE)
                        Icons.Default.RepeatOne else Icons.Default.Repeat,
                    contentDescription = "Repeat",
                    tint = if (playbackState.repeatMode != RepeatMode.OFF) Color(0xFFA78BFA)
                    else Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // --- Bottom row: download only (queue lives top-left) ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = {
                    currentTrack?.let {
                        if (!isDownloaded) {
                            viewModel.downloadTrack(it)
                            Toast.makeText(context, "Downloading…", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (isDownloaded) Icons.Default.CheckCircle else Icons.Default.Download,
                    contentDescription = if (isDownloaded) "Downloaded" else "Download",
                    tint = if (isDownloaded) Color(0xFF22C55E) else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

internal fun formatPlayerTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%d:%02d", minutes, seconds)
}

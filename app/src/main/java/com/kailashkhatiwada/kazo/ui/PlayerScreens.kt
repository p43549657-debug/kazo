package com.kailashkhatiwada.kazo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.kailashkhatiwada.kazo.data.LyricsRepo
import com.kailashkhatiwada.kazo.data.LyricsResult
import com.kailashkhatiwada.kazo.data.formatMs
import com.kailashkhatiwada.kazo.player.PlayerController
import com.kailashkhatiwada.kazo.player.PlayerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope

/** Ambient color: extract a vibrant color from the cover art
 *  with Android Palette and wash the player background with it. */
@Composable
fun rememberAmbientColor(thumbnail: String?): Color {
    val context = LocalContext.current
    val fallback = MaterialTheme.colorScheme.primary
    var color by remember(thumbnail) { mutableStateOf(fallback) }
    LaunchedEffect(thumbnail) {
        if (thumbnail.isNullOrBlank()) {
            color = fallback
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(thumbnail)
                    .allowHardware(false)
                    .size(160)
                    .build()
                val result = ImageLoader(context).execute(request)
                val bitmap = (result as? SuccessResult)?.drawable?.let {
                    (it as? android.graphics.drawable.BitmapDrawable)?.bitmap
                } ?: return@runCatching null
                val palette = Palette.from(bitmap).generate()
                val swatch = palette.vibrantSwatch ?: palette.dominantSwatch
                swatch?.rgb?.let { Color(it) }
            }.getOrNull()
        }
        color = extracted ?: fallback
    }
    return color
}

@Composable
fun MiniPlayer(vm: AppViewModel) {
    val state by PlayerController.state.collectAsState()
    val status by PlayerService.status.collectAsState()
    val song = state.currentSong ?: return
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable { vm.navigate(Screen.NowPlaying) },
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 6.dp,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(song.thumbnail, size = 46, corner = 8)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        song.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        when {
                            status != null -> status!!
                            state.isBuffering ->
                                "Buffering ${state.bufferedPercent}%…"
                            else -> song.artist
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (state.isBuffering) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                }
                IconButton(onClick = { PlayerController.togglePlayPause() }) {
                    Icon(
                        if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = "Play or pause",
                    )
                }
                IconButton(onClick = { PlayerController.next() }) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "Next")
                }
            }
            if (state.durationMs > 0) {
                LinearProgressIndicator(
                    progress = {
                        (state.positionMs.toFloat() / state.durationMs.toFloat())
                            .coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun NowPlayingScreen(vm: AppViewModel) {
    val state by PlayerController.state.collectAsState()
    val liked by vm.liked.collectAsState()
    val sleepLeft by PlayerController.sleepMinutesLeft.collectAsState()
    val status by PlayerService.status.collectAsState()
    var bufferingSince by remember { mutableStateOf(0L) }
    LaunchedEffect(state.isBuffering, state.currentSong?.id) {
        bufferingSince = if (state.isBuffering) System.currentTimeMillis() else 0L
    }
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(bufferingSince) {
        slow = false
        if (bufferingSince > 0) {
            kotlinx.coroutines.delay(12_000)
            slow = true
        }
    }
    val song = state.currentSong
    var sleepDialog by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableFloatStateOf(-1f) }

    if (song == null) {
        EmptyState("Nothing is playing yet. Search for a song 🎵")
        return
    }
    val isLiked = liked.any { it.id == song.id }
    val ambient = rememberAmbientColor(song.thumbnail)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        ambient.copy(alpha = 0.45f),
                        MaterialTheme.colorScheme.background,
                    ),
                ),
            )
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .size(300.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            CoverArt(song.thumbnail, size = 300, corner = 24)
        }
        Spacer(Modifier.height(22.dp))
        Text(
            song.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            song.artist,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (status != null || state.isBuffering) {
            Spacer(Modifier.height(10.dp))
            Text(
                status ?: "Buffering ${state.bufferedPercent}%…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (slow && state.isBuffering) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Taking too long? YouTube may be slow or blocking.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Row {
                TextButton(onClick = { vm.retryPlayback() }) { Text("Retry") }
                TextButton(onClick = { vm.playSoundCloudVersion() }) {
                    Text("Play from SoundCloud")
                }
                TextButton(onClick = { vm.navigate(Screen.SignIn) }) { Text("Sign in") }
            }
        }
        Spacer(Modifier.height(18.dp))

        val duration = state.durationMs.coerceAtLeast(1)
        val position = if (sliderValue >= 0) (sliderValue * duration).toLong()
        else state.positionMs
        Slider(
            value = (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f),
            onValueChange = { sliderValue = it },
            onValueChangeFinished = {
                if (sliderValue >= 0) PlayerController.seekTo((sliderValue * duration).toLong())
                sliderValue = -1f
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(formatMs(position), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.weight(1f))
            Text(
                formatMs(state.durationMs),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { PlayerController.setShuffle(!state.shuffle) }) {
                Icon(
                    Icons.Filled.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (state.shuffle) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = { PlayerController.previous() },
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    Icons.Filled.SkipPrevious,
                    contentDescription = "Previous",
                    modifier = Modifier.size(36.dp),
                )
            }
            FilledIconButton(
                onClick = { PlayerController.togglePlayPause() },
                modifier = Modifier.size(72.dp),
                shape = CircleShape,
            ) {
                if (state.isBuffering) {
                    CircularProgressIndicator(modifier = Modifier.size(30.dp))
                } else {
                    Icon(
                        if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = "Play or pause",
                        modifier = Modifier.size(40.dp),
                    )
                }
            }
            IconButton(
                onClick = { PlayerController.next() },
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    Icons.Filled.SkipNext,
                    contentDescription = "Next",
                    modifier = Modifier.size(36.dp),
                )
            }
            IconButton(onClick = { PlayerController.cycleRepeat() }) {
                Icon(
                    if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne
                    else Icons.Filled.Repeat,
                    contentDescription = "Repeat",
                    tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            IconButton(onClick = { vm.toggleLike(song) }) {
                Icon(
                    if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (isLiked) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(onClick = { vm.download(song) }) {
                Icon(Icons.Filled.Download, contentDescription = "Download")
            }
            IconButton(onClick = { vm.navigate(Screen.Lyrics) }) {
                Icon(Icons.Filled.Lyrics, contentDescription = "Lyrics")
            }
            IconButton(onClick = { vm.navigate(Screen.Queue) }) {
                Icon(Icons.Filled.QueueMusic, contentDescription = "Queue")
            }
            IconButton(onClick = { sleepDialog = true }) {
                Icon(
                    Icons.Filled.Timer,
                    contentDescription = "Sleep timer",
                    tint = if (sleepLeft > 0) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        if (sleepLeft > 0) {
            Text(
                "Sleep timer: music stops in $sleepLeft min",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (sleepDialog) {
        AlertDialog(
            onDismissRequest = { sleepDialog = false },
            title = { Text("Sleep timer") },
            text = {
                Column {
                    listOf(0, 5, 10, 15, 30, 45, 60).forEach { minutes ->
                        TextButton(onClick = {
                            PlayerController.setSleepTimer(minutes)
                            sleepDialog = false
                            vm.showMessage(
                                if (minutes == 0) "Sleep timer off"
                                else "Music will stop in $minutes minutes",
                            )
                        }) {
                            Text(if (minutes == 0) "Off" else "$minutes minutes")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { sleepDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun QueueScreen(vm: AppViewModel) {
    val state by PlayerController.state.collectAsState()
    Column(modifier = Modifier.fillMaxSize()) {
        SectionTitle("Queue (${state.queue.size})")
        if (state.queue.isEmpty()) {
            EmptyState("Queue is empty")
            return@Column
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(state.queue) { index, song ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) {
                        SongRow(
                            song = song,
                            vm = vm,
                            onClick = { PlayerController.jumpTo(index) },
                            modifier = if (index == state.currentIndex) {
                                Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                            } else {
                                Modifier
                            },
                        )
                    }
                    Column {
                        IconButton(
                            onClick = {
                                if (index > 0) PlayerController.moveInQueue(index, index - 1)
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                Icons.Filled.ArrowUpward,
                                contentDescription = "Move up",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                if (index < state.queue.lastIndex) {
                                    PlayerController.moveInQueue(index, index + 1)
                                }
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                Icons.Filled.ArrowDownward,
                                contentDescription = "Move down",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    IconButton(onClick = { PlayerController.removeFromQueue(index) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove from queue")
                    }
                }
            }
            item { Spacer(Modifier.height(90.dp)) }
        }
    }
}

@Composable
fun LyricsScreen(vm: AppViewModel) {
    val state by PlayerController.state.collectAsState()
    val song = state.currentSong
    var lyrics by remember { mutableStateOf<LyricsResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var romanized by remember { mutableStateOf(false) }
    var translated by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(song?.id) {
        lyrics = null
        error = null
        translated = null
        if (song != null) {
            try {
                lyrics = LyricsRepo.fetch(song)
            } catch (e: Exception) {
                error = e.message ?: e.toString()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SectionTitle("Lyrics")
        if (song == null) {
            EmptyState("Play a song first")
            return@Column
        }
        Text(
            "${song.title} — ${song.artist}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Row(modifier = Modifier.padding(horizontal = 8.dp)) {
            TextButton(onClick = { romanized = !romanized }) {
                Text(if (romanized) "Original script" else "Romanize (abc)")
            }
            TextButton(onClick = {
                val plain = lyrics?.plain ?: return@TextButton
                scope.launch {
                    try {
                        translated = withContext(Dispatchers.IO) {
                            LyricsRepo.translateToEnglish(plain)
                        }
                    } catch (e: Exception) {
                        vm.showMessage("Translation failed: ${e.message}")
                    }
                }
            }) { Text("Translate to English") }
        }

        when {
            error != null -> ErrorCard(error!!)
            lyrics == null -> EmptyState("Loading lyrics…")
            lyrics!!.instrumental -> EmptyState("This track is instrumental 🎹")
            lyrics!!.synced.isNotEmpty() -> {
                val lines = lyrics!!.synced
                val currentIndex = lines.indexOfLast { it.timeMs <= state.positionMs }
                val listState = rememberLazyListState()
                LaunchedEffect(currentIndex) {
                    if (currentIndex >= 0) {
                        listState.animateScrollToItem(
                            (currentIndex - 2).coerceAtLeast(0),
                        )
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                ) {
                    itemsIndexed(lines) { index, line ->
                        val isCurrent = index == currentIndex
                        val displayText =
                            if (romanized) LyricsRepo.romanize(line.text) else line.text
                        // Karaoke word glow: words already sung in the
                        // current line light up in the accent color.
                        val karaokeText = if (isCurrent) {
                            val nextMs = lines.getOrNull(index + 1)?.timeMs
                                ?: (line.timeMs + 4000)
                            val span = (nextMs - line.timeMs).coerceAtLeast(1)
                            val frac = ((state.positionMs - line.timeMs)
                                .toFloat() / span).coerceIn(0f, 1f)
                            val words = displayText.split(" ")
                            val litCount = (words.size * frac).toInt()
                            androidx.compose.ui.text.buildAnnotatedString {
                                words.forEachIndexed { wi, word ->
                                    if (wi > 0) append(" ")
                                    val start = length
                                    append(word)
                                    if (wi < litCount) {
                                        addStyle(
                                            androidx.compose.ui.text.SpanStyle(
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.ExtraBold,
                                            ),
                                            start, length,
                                        )
                                    }
                                }
                            }
                        } else {
                            androidx.compose.ui.text.AnnotatedString(displayText)
                        }
                        Text(
                            text = karaokeText,
                            style = if (isCurrent) {
                                MaterialTheme.typography.titleLarge
                            } else {
                                MaterialTheme.typography.bodyLarge
                            },
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { PlayerController.seekTo(line.timeMs) }
                                .padding(vertical = 8.dp),
                        )
                    }
                    if (translated != null) {
                        item {
                            Spacer(Modifier.height(20.dp))
                            Text("Translation (first part):", fontWeight = FontWeight.Bold)
                            Text(translated!!)
                        }
                    }
                    item { Spacer(Modifier.height(90.dp)) }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                ) {
                    item {
                        Text(
                            if (romanized) LyricsRepo.romanize(lyrics!!.plain)
                            else lyrics!!.plain,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (translated != null) {
                            Spacer(Modifier.height(20.dp))
                            Text("Translation (first part):", fontWeight = FontWeight.Bold)
                            Text(translated!!)
                        }
                        Spacer(Modifier.height(90.dp))
                    }
                }
            }
        }
    }
}

package com.kailashkhatiwada.kazo.ui.extras

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kailashkhatiwada.kazo.data.db.PlaybackHistoryEntity
import com.kailashkhatiwada.kazo.model.MusicItem
import com.kailashkhatiwada.kazo.model.Playlist
import com.kailashkhatiwada.kazo.model.canPlayAsTrack
import com.kailashkhatiwada.kazo.viewmodel.MusicPlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// ---------------------------------------------------------------------------
// Listening Stats
// ---------------------------------------------------------------------------

@Composable
fun ListeningStatsScreen(
    viewModel: MusicPlayerViewModel,
    onBack: () -> Unit,
    onNavigateToPlayer: () -> Unit
) {
    var history by remember { mutableStateOf<List<PlaybackHistoryEntity>?>(null) }
    LaunchedEffect(Unit) {
        history = withContext(Dispatchers.IO) {
            runCatching { viewModel.musicDao.getAllPlaybackHistoryDirect() }
                .getOrDefault(emptyList())
        }
    }
    val rows = history
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            KazoTopBar(
                title = "Your Listening Stats",
                subtitle = "Your Kazo journey, on this device",
                onBack = onBack
            )
        }
        if (rows == null) {
            item { ExtrasLoadingRow("Counting your plays…") }
        } else if (rows.isEmpty()) {
            item {
                KazoEmptyState(
                    title = "No stats yet",
                    message = "Play some songs and Kazo will build your stats here."
                )
            }
        } else {
            val totalPlays = rows.sumOf { it.playCount }
            val estimatedMinutes = rows.sumOf { row ->
                val perPlayMs = if (row.duration in 1..3_600_000L) row.duration else 210_000L
                perPlayMs * row.playCount
            } / 60_000L
            val topSongs = rows.sortedWith(
                compareByDescending<PlaybackHistoryEntity> { it.playCount }
                    .thenByDescending { it.timestamp }
            ).take(10)
            val topArtists = rows
                .groupBy { it.artist.substringBefore(",").trim() }
                .filterKeys { it.isNotBlank() }
                .mapValues { entry -> entry.value.sumOf { it.playCount } }
                .entries.sortedByDescending { it.value }
                .take(8)
            val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val activeDays = rows.map { dayFormat.format(it.timestamp) }.toSet()
            val streak = run {
                var count = 0
                val cal = Calendar.getInstance()
                // Allow the streak to start today or yesterday.
                if (dayFormat.format(cal.time) !in activeDays) {
                    cal.add(Calendar.DAY_OF_YEAR, -1)
                }
                while (dayFormat.format(cal.time) in activeDays) {
                    count++
                    cal.add(Calendar.DAY_OF_YEAR, -1)
                }
                count
            }
            val last7 = (6 downTo 0).map { daysAgo ->
                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
                val key = dayFormat.format(cal.time)
                val label = SimpleDateFormat("EEE", Locale.US).format(cal.time)
                val plays = rows.filter { dayFormat.format(it.timestamp) == key }
                    .sumOf { it.playCount }
                label to plays
            }
            val maxDayPlays = last7.maxOf { it.second }.coerceAtLeast(1)

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCard("$totalPlays", "total plays", Modifier.weight(1f))
                    StatCard("${rows.size}", "different songs", Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCard(
                        if (estimatedMinutes >= 60) {
                            "${estimatedMinutes / 60}h ${estimatedMinutes % 60}m"
                        } else {
                            "${estimatedMinutes}m"
                        },
                        "listening time (estimate)",
                        Modifier.weight(1f)
                    )
                    StatCard("$streak day${if (streak == 1) "" else "s"}", "listening streak", Modifier.weight(1f))
                }
            }
            item {
                KazoSectionTitle(
                    title = "Last 7 days",
                    subtitle = "Plays by last-played date"
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    last7.forEach { (label, plays) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "$plays",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(26.dp)
                                    .height((14 + 86 * plays / maxDayPlays).dp)
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                    .background(KazoSignatureGradient)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            item { KazoSectionTitle(title = "Top artists") }
            items(topArtists, key = { "artist_${it.key}" }) { (artist, plays) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(KazoSignatureGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            artist.take(1).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        artist,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "$plays plays",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            item { KazoSectionTitle(title = "Top songs", subtitle = "Tap to play") }
            items(topSongs.distinctBy { it.id }, key = { "song_${it.id}" }) { row ->
                val item = MusicItem(
                    id = row.id,
                    title = row.title,
                    artist = row.artist,
                    duration = row.duration,
                    thumbnailUrl = row.thumbnailUrl,
                    audioUrl = row.audioUrl,
                    videoUrl = row.videoUrl
                )
                ExtrasSongRow(
                    item = item,
                    subtitle = "${row.artist} · ${row.playCount} plays",
                    onClick = {
                        val queue = topSongs.map {
                            MusicItem(
                                id = it.id,
                                title = it.title,
                                artist = it.artist,
                                duration = it.duration,
                                thumbnailUrl = it.thumbnailUrl,
                                audioUrl = it.audioUrl,
                                videoUrl = it.videoUrl
                            )
                        }
                        viewModel.playPlaylist(
                            queue,
                            queue.indexOfFirst { it.id == row.id }.coerceAtLeast(0)
                        )
                        onNavigateToPlayer()
                    }
                )
            }
            item { ExtrasHistoryHint() }
        }
        item { Spacer(Modifier.height(90.dp)) }
    }
}

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomEnd = 22.dp, bottomStart = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            KazoWave(modifier = Modifier.width(44.dp).height(10.dp), barCount = 12)
            Spacer(Modifier.height(8.dp))
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Discover
// ---------------------------------------------------------------------------

@Composable
fun DiscoverScreen(
    viewModel: MusicPlayerViewModel,
    onBack: () -> Unit,
    onNavigateToPlayer: () -> Unit,
    onNavigateToPlaylist: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val history by viewModel.playbackHistory.collectAsState()
    val favorites by viewModel.favoriteTracks.collectAsState()
    var becauseTracks by remember { mutableStateOf<List<MusicItem>>(emptyList()) }
    var becauseLabel by remember { mutableStateOf<String?>(null) }
    var newReleases by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var moodLoading by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(history, favorites) {
        val seed = (history + favorites).firstOrNull { it.canPlayAsTrack() }
        loading = true
        val (tracks, releases) = withContext(Dispatchers.IO) {
            val related = if (seed != null) {
                runCatching { viewModel.repository.getRecommendations(seed.id) }
                    .getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val albums = runCatching { viewModel.repository.getNewReleaseAlbums() }
                .getOrDefault(emptyList())
            related to albums
        }
        becauseTracks = tracks.filter { it.canPlayAsTrack() }.distinctBy { it.id }.take(15)
        becauseLabel = seed?.let { "Because you listened to ${it.title}" }
        newReleases = releases.take(15)
        loading = false
    }

    val moods = listOf(
        "Romantic" to Color(0xFFEC4899),
        "Party" to Color(0xFFF59E0B),
        "Chill" to Color(0xFF22D3EE),
        "Workout" to Color(0xFFEF4444),
        "Focus" to Color(0xFF8B5CF6),
        "Sad" to Color(0xFF6366F1),
        "Happy" to Color(0xFF10B981),
        "Devotional" to Color(0xFFF97316)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            KazoTopBar(
                title = "Discover",
                subtitle = "New music, tuned to your taste",
                onBack = onBack
            )
        }
        item { KazoSectionTitle(title = "Mood Radio", subtitle = "Tap a mood, Kazo plays it") }
        item {
            LazyRow(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(moods.distinctBy { it.first }, key = { "mood_${it.first}" }) { (mood, color) ->
                    Box(
                        modifier = Modifier
                            .size(width = 118.dp, height = 92.dp)
                            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomEnd = 22.dp, bottomStart = 6.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(color, color.copy(alpha = 0.55f))
                                )
                            )
                            .clickable(enabled = moodLoading == null) {
                                moodLoading = mood
                                status = null
                                scope.launch {
                                    val tracks = withContext(Dispatchers.IO) {
                                        val playlists = runCatching {
                                            viewModel.repository.getMoodPlaylists(mood)
                                        }.getOrDefault(emptyList())
                                        val fromPlaylist = playlists.firstOrNull()?.items
                                            .orEmpty()
                                            .filter { it.canPlayAsTrack() }
                                        if (fromPlaylist.size >= 5) {
                                            fromPlaylist
                                        } else {
                                            runCatching {
                                                viewModel.repository.searchMusic("$mood songs")
                                            }.getOrNull()?.items
                                                .orEmpty()
                                                .filter { it.canPlayAsTrack() }
                                        }
                                    }.distinctBy { it.id }
                                    moodLoading = null
                                    if (tracks.isNotEmpty()) {
                                        viewModel.playPlaylist(
                                            smartShuffleOrder(tracks),
                                            0
                                        )
                                        onNavigateToPlayer()
                                    } else {
                                        status = "Could not load $mood radio right now. Try again."
                                    }
                                }
                            }
                            .padding(14.dp)
                    ) {
                        Column(modifier = Modifier.align(Alignment.BottomStart)) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                mood,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (moodLoading == mood) {
                                Text(
                                    "Loading…",
                                    color = Color.White.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
            status?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }
        if (loading) {
            item { ExtrasLoadingRow("Finding music for you…") }
        }
        if (becauseTracks.isNotEmpty()) {
            item {
                KazoSectionTitle(
                    title = "Made for your taste",
                    subtitle = becauseLabel
                )
            }
            items(becauseTracks.distinctBy { it.id }, key = { "because_${it.id}" }) { item ->
                ExtrasSongRow(
                    item = item,
                    onClick = {
                        viewModel.playPlaylist(
                            becauseTracks,
                            becauseTracks.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                        )
                        onNavigateToPlayer()
                    }
                )
            }
        } else if (!loading) {
            item {
                KazoEmptyState(
                    title = "Your taste profile is warming up",
                    message = "Play or like a few songs and personal picks will appear here."
                )
            }
        }
        if (newReleases.isNotEmpty()) {
            item { KazoSectionTitle(title = "New releases") }
            item {
                LazyRow(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(newReleases.distinctBy { it.id }, key = { "release_${it.id}" }) { playlist ->
                        Column(
                            modifier = Modifier
                                .width(132.dp)
                                .clickable { onNavigateToPlaylist(playlist.id) }
                        ) {
                            AsyncImage(
                                model = playlist.thumbnailUrl,
                                contentDescription = playlist.title,
                                modifier = Modifier
                                    .size(132.dp)
                                    .clip(
                                        RoundedCornerShape(
                                            topStart = 20.dp,
                                            topEnd = 20.dp,
                                            bottomEnd = 20.dp,
                                            bottomStart = 6.dp
                                        )
                                    )
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                playlist.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (playlist.description.isNotBlank()) {
                                Text(
                                    playlist.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(90.dp)) }
    }
}

// ---------------------------------------------------------------------------
// Smart Downloads
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartDownloadsScreen(
    viewModel: MusicPlayerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(KazoExtrasPrefs.smartDownloads(context)) }
    var wifiOnly by remember { mutableStateOf(KazoExtrasPrefs.smartDownloadsWifiOnly(context)) }
    var capMb by remember { mutableStateOf(KazoExtrasPrefs.smartDownloadsCapMb(context)) }
    var status by remember { mutableStateOf<String?>(null) }
    val completed by viewModel.dbCompletedDownloads.collectAsState()
    val downloaded by viewModel.downloadedTracks.collectAsState()
    val favorites by viewModel.favoriteTracks.collectAsState()
    val history by viewModel.playbackHistory.collectAsState()

    val usedMb = completed.sumOf { it.fileSize } / (1024L * 1024L)
    val downloadedIds = downloaded.map { it.id }.toSet() + completed.map { it.trackId }.toSet()
    val candidates = (favorites + history)
        .distinctBy { it.id }
        .filter { it.id !in downloadedIds && it.canPlayAsTrack() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            KazoTopBar(
                title = "Smart Downloads",
                subtitle = "Your favourites, ready offline",
                onBack = onBack
            )
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomEnd = 24.dp, bottomStart = 6.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Auto-download favourites",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Liked and most-played songs download automatically when Kazo opens.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = {
                                enabled = it
                                KazoExtrasPrefs.setSmartDownloads(context, it)
                            }
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Wi-Fi only",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (isOnWifi(context)) "You are on Wi-Fi now." else "You are not on Wi-Fi now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = wifiOnly,
                            onCheckedChange = {
                                wifiOnly = it
                                KazoExtrasPrefs.setSmartDownloadsWifiOnly(context, it)
                            }
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Storage limit",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(200, 500, 1000, 2000).forEach { option ->
                            FilterChip(
                                selected = capMb == option,
                                onClick = {
                                    capMb = option
                                    KazoExtrasPrefs.setSmartDownloadsCapMb(context, option)
                                },
                                label = {
                                    Text(if (option >= 1000) "${option / 1000} GB" else "$option MB")
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Downloaded so far: $usedMb MB of $capMb MB · ${completed.size} songs offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            val queued = runSmartDownloadsPass(context, viewModel)
                            status = when {
                                !enabled -> "Turn on auto-download first."
                                queued > 0 -> "Queued $queued song(s) for download. See Downloads tab."
                                wifiOnly && !isOnWifi(context) ->
                                    "Waiting for Wi-Fi (Wi-Fi only is on)."
                                usedMb >= capMb -> "Storage limit reached. Raise it or delete downloads."
                                else -> "Everything is already downloaded."
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Download now")
                    }
                    status?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        item {
            KazoSectionTitle(
                title = "Up next for smart download",
                subtitle = "${candidates.size} liked / most-played songs not offline yet"
            )
        }
        if (candidates.isEmpty()) {
            item {
                KazoEmptyState(
                    title = "All caught up",
                    message = "Like or play songs and they will queue up here for offline."
                )
            }
        } else {
            items(candidates.distinctBy { it.id }.take(20), key = { "candidate_${it.id}" }) { item ->
                ExtrasSongRow(item = item, onClick = {})
            }
        }
        item { Spacer(Modifier.height(90.dp)) }
    }
}

// ---------------------------------------------------------------------------
// Duplicate Cleaner
// ---------------------------------------------------------------------------

@Composable
fun DuplicateCleanerScreen(
    viewModel: MusicPlayerViewModel,
    onBack: () -> Unit
) {
    val completed by viewModel.dbCompletedDownloads.collectAsState()
    val downloaded by viewModel.downloadedTracks.collectAsState()
    var confirmDelete by remember { mutableStateOf<List<String>?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    fun normalize(text: String): String = text
        .lowercase()
        .replace(Regex("\\(.*?\\)|\\[.*?]"), " ")
        .replace(Regex("[^a-z0-9 ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    // Group completed downloads by normalized title + artist. Same song
    // downloaded under different ids (e.g. audio + video version) lands here.
    val groups = remember(completed) {
        completed
            .groupBy { normalize(it.title) + "|" + normalize(it.artist.substringBefore(",")) }
            .values
            .filter { it.size > 1 }
            .sortedByDescending { it.size }
    }
    val extraCount = groups.sumOf { it.size - 1 }
    val reclaimMb = groups.sumOf { group ->
        group.drop(1).sumOf { it.fileSize }
    } / (1024L * 1024L)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            KazoTopBar(
                title = "Duplicate Cleaner",
                subtitle = "Same song downloaded more than once",
                onBack = onBack
            )
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomEnd = 24.dp, bottomStart = 6.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        if (groups.isEmpty()) {
                            "No duplicates found in ${completed.size} downloaded songs."
                        } else {
                            "${groups.size} duplicate group(s) · $extraCount extra copy/copies · about $reclaimMb MB reclaimable"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Kazo keeps the first copy of each song and deletes only the extras you confirm.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (groups.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                confirmDelete = groups.flatMap { group ->
                                    group.drop(1).map { it.trackId }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Delete $extraCount duplicate(s)")
                        }
                    }
                    status?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        if (groups.isEmpty()) {
            item {
                KazoEmptyState(
                    title = "Clean library",
                    message = "No duplicate downloads. Your storage is tidy."
                )
            }
        } else {
            items(groups.filter { it.isNotEmpty() }.distinctBy { it.first().trackId }, key = { "dup_${it.first().trackId}" }) { group ->
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        group.first().title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${group.first().artist} · ${group.size} copies",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    group.forEachIndexed { index, download ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = download.thumbnailUrl,
                                contentDescription = download.title,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (index == 0) "Keep this copy" else "Duplicate copy",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (index == 0) FontWeight.Bold else FontWeight.Normal,
                                    color = if (index == 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    "${download.fileSize / (1024L * 1024L)} MB · " +
                                        "${(download.duration / 1000L)} sec",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (index > 0) {
                                OutlinedButton(
                                    onClick = { confirmDelete = listOf(download.trackId) }
                                ) {
                                    Text("Delete")
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(90.dp)) }
    }

    confirmDelete?.let { trackIds ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete duplicates?") },
            text = {
                Text(
                    "${trackIds.size} downloaded copy/copies will be deleted from this phone. " +
                        "The kept copy of each song stays, and songs can be downloaded again."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        trackIds.forEach { viewModel.advancedDownloadManager.deleteDownloadedFile(it) }
                        status = "Deleting ${trackIds.size} duplicate(s)…"
                        confirmDelete = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancel") }
            }
        )
    }
}

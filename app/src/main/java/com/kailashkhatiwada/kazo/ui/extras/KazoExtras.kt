package com.kailashkhatiwada.kazo.ui.extras

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kailashkhatiwada.kazo.model.MusicContentType
import com.kailashkhatiwada.kazo.model.MusicItem
import com.kailashkhatiwada.kazo.model.canPlayAsTrack
import com.kailashkhatiwada.kazo.viewmodel.MusicPlayerViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

// ---------------------------------------------------------------------------
// Kazo signature identity: the "Kazo Wave" — a row of rounded sound bars whose
// heights follow a sine curve, in the violet -> magenta -> cyan signature
// gradient. Used in headers, empty states, the Lab and the nav orb so Kazo
// has a recognisable mark of its own everywhere.
// ---------------------------------------------------------------------------

val KazoSignatureGradient: Brush
    get() = Brush.linearGradient(
        colors = listOf(Color(0xFF8B5CF6), Color(0xFFD946EF), Color(0xFF22D3EE))
    )

@Composable
fun KazoWave(
    modifier: Modifier = Modifier,
    barCount: Int = 28,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val accent = color
    Canvas(modifier = modifier) {
        if (barCount <= 0) return@Canvas
        val gap = size.width / (barCount * 2f)
        val barWidth = gap
        for (i in 0 until barCount) {
            val phase = i.toFloat() / barCount * PI.toFloat() * 2.2f
            val level = 0.28f + 0.72f * kotlin.math.abs(sin(phase))
            val barHeight = size.height * level
            val x = gap / 2f + i * (barWidth + gap)
            val y = (size.height - barHeight) / 2f
            val t = i.toFloat() / barCount.coerceAtLeast(1)
            val barColor = when {
                t < 0.5f -> androidx.compose.ui.graphics.lerp(Color(0xFF8B5CF6), Color(0xFFD946EF), t * 2f)
                else -> androidx.compose.ui.graphics.lerp(Color(0xFFD946EF), Color(0xFF22D3EE), (t - 0.5f) * 2f)
            }
            drawRoundRect(
                color = if (accent == Color.Unspecified) barColor else barColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/** Signature section header: small wave mark + bold title + optional subtitle. */
@Composable
fun KazoSectionTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(horizontal = 16.dp)) {
        KazoWave(modifier = Modifier.width(54.dp).height(12.dp), barCount = 14)
        Spacer(Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun KazoTopBar(title: String, subtitle: String? = null, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                        Color.Transparent
                    )
                )
            )
            .padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            KazoWave(modifier = Modifier.width(64.dp).height(22.dp), barCount = 16)
        }
    }
}

@Composable
fun KazoEmptyState(title: String, message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(KazoSignatureGradient),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "K",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        }
        Spacer(Modifier.height(14.dp))
        KazoWave(modifier = Modifier.width(120.dp).height(20.dp), barCount = 22)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---------------------------------------------------------------------------
// Extras preferences (small, local only)
// ---------------------------------------------------------------------------

object KazoExtrasPrefs {
    private fun prefs(context: Context) =
        context.getSharedPreferences("kazo_extras", Context.MODE_PRIVATE)

    fun smartShuffle(context: Context): Boolean = prefs(context).getBoolean("smart_shuffle", true)
    fun setSmartShuffle(context: Context, value: Boolean) =
        prefs(context).edit().putBoolean("smart_shuffle", value).apply()

    fun smartDownloads(context: Context): Boolean =
        prefs(context).getBoolean("smart_downloads", false)

    fun setSmartDownloads(context: Context, value: Boolean) =
        prefs(context).edit().putBoolean("smart_downloads", value).apply()

    fun smartDownloadsWifiOnly(context: Context): Boolean =
        prefs(context).getBoolean("smart_downloads_wifi", true)

    fun setSmartDownloadsWifiOnly(context: Context, value: Boolean) =
        prefs(context).edit().putBoolean("smart_downloads_wifi", value).apply()

    fun smartDownloadsCapMb(context: Context): Int =
        prefs(context).getInt("smart_downloads_cap_mb", 500)

    fun setSmartDownloadsCapMb(context: Context, value: Int) =
        prefs(context).edit().putInt("smart_downloads_cap_mb", value).apply()
}

/**
 * Smart Shuffle ordering: liked and recently played songs are more likely to
 * come early, the same artist is spread out, and exact repeats are removed.
 * Pure ordering helper — playback itself is untouched.
 */
fun smartShuffleOrder(
    items: List<MusicItem>,
    likedIds: Set<String> = emptySet(),
    recentIds: List<String> = emptyList(),
    random: Random = Random.Default
): List<MusicItem> {
    val unique = items.distinctBy { it.id }
    if (unique.size <= 2) return unique.shuffled(random)
    val recentRank = recentIds.withIndex().associate { it.value to it.index }
    val scored = unique.map { item ->
        var weight = 1.0
        if (item.id in likedIds) weight += 1.6
        recentRank[item.id]?.let { rank ->
            weight += (1.0 - (rank.coerceAtMost(50) / 50.0)) * 1.2
        }
        // Exponential race: higher weight tends to sort earlier.
        val key = -kotlin.math.ln(random.nextDouble(0.0001, 1.0)) / weight
        item to key
    }.sortedBy { it.second }.map { it.first }

    // Spread same-artist tracks so they do not clump together.
    val result = mutableListOf<MusicItem>()
    val pool = scored.toMutableList()
    while (pool.isNotEmpty()) {
        val lastArtist = result.lastOrNull()?.artist?.lowercase()
        val pickIndex = pool.indexOfFirst { it.artist.lowercase() != lastArtist }
            .takeIf { it >= 0 } ?: 0
        result.add(pool.removeAt(pickIndex))
    }
    return result
}

fun isOnWifi(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val network = manager.activeNetwork ?: return false
    val caps = manager.getNetworkCapabilities(network) ?: return false
    return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}

/**
 * Smart Downloads pass: downloads liked + most-played songs that are not yet
 * downloaded, respecting the Wi-Fi rule and storage cap. Runs a bounded
 * number per pass through the existing download manager. Returns how many
 * downloads were queued.
 */
fun runSmartDownloadsPass(context: Context, viewModel: MusicPlayerViewModel): Int {
    if (!KazoExtrasPrefs.smartDownloads(context)) return 0
    if (KazoExtrasPrefs.smartDownloadsWifiOnly(context) && !isOnWifi(context)) return 0
    val capBytes = KazoExtrasPrefs.smartDownloadsCapMb(context).toLong() * 1024L * 1024L
    val usedBytes = viewModel.dbCompletedDownloads.value.sumOf { it.fileSize }
    if (usedBytes >= capBytes) return 0
    val downloadedIds = viewModel.downloadedTracks.value.map { it.id }.toSet() +
        viewModel.dbCompletedDownloads.value.map { it.trackId }.toSet() +
        viewModel.dbActiveDownloads.value.map { it.trackId }.toSet()
    val candidates = (viewModel.favoriteTracks.value + viewModel.playbackHistory.value)
        .distinctBy { it.id }
        .filter { it.id !in downloadedIds && it.canPlayAsTrack() }
    // Estimate ~4 MB per song so the cap is respected before files land.
    val estimatePerSong = 4L * 1024L * 1024L
    var budget = capBytes - usedBytes
    var queued = 0
    for (item in candidates) {
        if (queued >= 10 || budget < estimatePerSong) break
        viewModel.advancedDownloadManager.downloadTrack(item)
        budget -= estimatePerSong
        queued++
    }
    return queued
}

/** Fire-and-forget pass used on app start; safe to call repeatedly. */
fun maybeRunSmartDownloads(context: Context, viewModel: MusicPlayerViewModel) {
    CoroutineScope(Dispatchers.IO).launch {
        runCatching { runSmartDownloadsPass(context.applicationContext, viewModel) }
    }
}

// ---------------------------------------------------------------------------
// Kazo Lab hub
// ---------------------------------------------------------------------------

@Composable
fun KazoLabScreen(
    viewModel: MusicPlayerViewModel,
    onBack: () -> Unit,
    onOpenArtistMix: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenSmartDownloads: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onNavigateToPlayer: () -> Unit,
    onOpenWrapped: () -> Unit = {},
    onOpenDailyMixes: () -> Unit = {},
    onOpenCarMode: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    var smartShuffle by remember { mutableStateOf(KazoExtrasPrefs.smartShuffle(context)) }
    val favorites by viewModel.favoriteTracks.collectAsState()
    val history by viewModel.playbackHistory.collectAsState()
    val labPlusState = remember { LabPlusState(context) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "lab_topbar") {
            KazoTopBar(
                title = "Kazo Lab",
                subtitle = "Advanced extras, made for you",
                onBack = onBack
            )
        }
        item(key = "lab_artist_mix") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clickable { onOpenArtistMix() },
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(KazoSignatureGradient)
                        .padding(20.dp)
                ) {
                    Column {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Artist Mix Maker",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            "Pick your favourite artists and Kazo builds a playlist from their best songs.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }
        item(key = "lab_smart_shuffle") {
            LabCard(
                icon = Icons.Default.Shuffle,
                title = "Smart Shuffle",
                subtitle = "Liked + recent songs come first, artists spread out, no repeats",
                trailing = {
                    Switch(
                        checked = smartShuffle,
                        onCheckedChange = {
                            smartShuffle = it
                            KazoExtrasPrefs.setSmartShuffle(context, it)
                        }
                    )
                }
            )
        }
        item(key = "lab_shuffle_button") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val source = (favorites + history).distinctBy { it.id }
                            .filter { it.canPlayAsTrack() }
                        if (source.isNotEmpty()) {
                            val ordered = if (smartShuffle) {
                                smartShuffleOrder(
                                    source,
                                    likedIds = favorites.map { it.id }.toSet(),
                                    recentIds = history.map { it.id }
                                )
                            } else {
                                source.shuffled()
                            }
                            viewModel.playPlaylist(ordered, 0)
                            onNavigateToPlayer()
                        }
                    },
                    enabled = favorites.isNotEmpty() || history.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Smart shuffle my music")
                }
            }
            if (favorites.isEmpty() && history.isEmpty()) {
                Text(
                    "Like or play some songs first, then Smart Shuffle can learn your taste.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }
        item(key = "lab_stats") {
            LabCard(
                icon = Icons.Default.GraphicEq,
                title = "Your Listening Stats",
                subtitle = "Top songs, top artists, streak and weekly chart",
                onClick = onOpenStats
            )
        }
        item(key = "lab_discover") {
            LabCard(
                icon = Icons.Default.Search,
                title = "Discover",
                subtitle = "Mood radio, because-you-listened picks and new releases",
                onClick = onOpenDiscover
            )
        }
        item(key = "lab_smart_downloads") {
            LabCard(
                icon = Icons.Default.Download,
                title = "Smart Downloads",
                subtitle = "Auto-download liked and most-played songs on Wi-Fi",
                onClick = onOpenSmartDownloads
            )
        }
        item(key = "lab_duplicates") {
            LabCard(
                icon = Icons.Default.DeleteSweep,
                title = "Duplicate Cleaner",
                subtitle = "Find duplicate downloads and free up space",
                onClick = onOpenDuplicates
            )
        }
        labPlusItems(
            viewModel = viewModel,
            state = labPlusState,
            onOpenWrapped = onOpenWrapped,
            onOpenDailyMixes = onOpenDailyMixes,
            onOpenCarMode = onOpenCarMode,
            onOpenEqualizer = onOpenEqualizer,
            onOpenSettings = onOpenSettings,
            onNavigateToPlayer = onNavigateToPlayer
        )
        item { Spacer(Modifier.height(90.dp)) }
    }
}

@Composable
private fun LabCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomEnd = 24.dp, bottomStart = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(KazoSignatureGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            trailing?.invoke()
        }
    }
}

// ---------------------------------------------------------------------------
// Artist Mix Maker (paras's requested feature)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArtistMixMakerScreen(
    viewModel: MusicPlayerViewModel,
    onBack: () -> Unit,
    onNavigateToPlayer: () -> Unit,
    onCreated: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val favorites by viewModel.favoriteTracks.collectAsState()
    val history by viewModel.playbackHistory.collectAsState()

    var query by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var selectedArtists by remember { mutableStateOf<List<String>>(emptyList()) }
    var mood by remember { mutableStateOf("Any mood") }
    var era by remember { mutableStateOf("Any era") }
    var length by remember { mutableStateOf(30) }
    var generating by remember { mutableStateOf(false) }
    var generated by remember { mutableStateOf<List<MusicItem>>(emptyList()) }
    var playlistName by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val suggestedArtists = remember(favorites, history) {
        (favorites + history)
            .map { it.artist.substringBefore(",").substringBefore(" & ").trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries.sortedByDescending { it.value }
            .map { it.key }
            .take(12)
    }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(450)
        searching = true
        val names = withContext(Dispatchers.IO) {
            runCatching { viewModel.repository.searchMusic(q) }.getOrNull()
        }?.let { result ->
            val artistNames = result.items
                .filter { it.contentType == MusicContentType.ARTIST }
                .map { it.title.trim() }
            val songArtists = result.items
                .filter { it.canPlayAsTrack() }
                .map { it.artist.substringBefore(",").trim() }
            (artistNames + songArtists)
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }
                .take(8)
        } ?: emptyList()
        suggestions = names
        searching = false
    }

    fun addArtist(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        if (selectedArtists.none { it.equals(clean, ignoreCase = true) }) {
            selectedArtists = selectedArtists + clean
        }
        query = ""
        suggestions = emptyList()
    }

    fun generate() {
        if (selectedArtists.isEmpty() || generating) return
        generating = true
        status = null
        scope.launch {
            val perArtist = withContext(Dispatchers.IO) {
                selectedArtists.map { artist ->
                    val moodPart = if (mood == "Any mood") "" else " $mood"
                    val eraPart = when (era) {
                        "Latest" -> " latest"
                        "2010s" -> " 2010s hits"
                        "2000s" -> " 2000s hits"
                        "Classics" -> " old classics"
                        else -> ""
                    }
                    val queries = listOf(
                        "$artist$moodPart$eraPart top songs",
                        "$artist best songs"
                    ).distinct()
                    val found = mutableListOf<MusicItem>()
                    for (searchQuery in queries) {
                        val result = runCatching {
                            viewModel.repository.searchMusic(searchQuery)
                        }.getOrNull() ?: continue
                        val playable = result.items.filter { item ->
                            item.canPlayAsTrack() &&
                                (item.duration == 0L || item.duration in 45_000L..12 * 60_000L)
                        }
                        // Prefer tracks actually credited to this artist; fall
                        // back to all playable results if credits are messy.
                        val credited = playable.filter { item ->
                            item.artist.contains(artist, ignoreCase = true) ||
                                artist.split(" ").firstOrNull()?.let { first ->
                                    first.length > 2 && item.artist.contains(first, ignoreCase = true)
                                } == true
                        }
                        found += if (credited.size >= 4) credited else playable
                        if (found.distinctBy { it.id }.size >= 15) break
                    }
                    found.distinctBy { it.id }
                }
            }
            // Round-robin interleave so every selected artist is represented.
            val merged = mutableListOf<MusicItem>()
            val seen = mutableSetOf<String>()
            var index = 0
            while (merged.size < length) {
                var addedThisRound = false
                for (tracks in perArtist) {
                    val item = tracks.getOrNull(index) ?: continue
                    if (seen.add(item.id)) {
                        merged.add(item)
                        addedThisRound = true
                        if (merged.size >= length) break
                    }
                }
                if (!addedThisRound && perArtist.all { index >= it.size }) break
                index++
                if (index > 60) break
            }
            generated = merged
            if (playlistName.isBlank()) {
                playlistName = selectedArtists.joinToString(" × ") + " Mix"
            }
            status = if (merged.isEmpty()) {
                "No songs found for these artists. Check the names and try again."
            } else {
                "Made ${merged.size} songs from ${selectedArtists.size} artist(s). Preview below."
            }
            generating = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            KazoTopBar(
                title = "Artist Mix Maker",
                subtitle = "Select artists, Kazo builds the playlist",
                onBack = onBack
            )
        }
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Search artist") },
                    placeholder = { Text("e.g. Arijit Singh") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searching) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else if (query.isNotBlank()) {
                            IconButton(onClick = { addArtist(query) }) {
                                Icon(Icons.Default.Check, contentDescription = "Add artist")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp)
                )
                if (suggestions.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        suggestions.forEach { name ->
                            FilterChip(
                                selected = false,
                                onClick = { addArtist(name) },
                                label = { Text(name) },
                                leadingIcon = {
                                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }
                if (selectedArtists.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Selected artists", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        selectedArtists.forEach { name ->
                            FilterChip(
                                selected = true,
                                onClick = { selectedArtists = selectedArtists - name },
                                label = { Text(name) },
                                trailingIcon = {
                                    Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }
                if (suggestedArtists.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "From your listening",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        suggestedArtists.forEach { name ->
                            FilterChip(
                                selected = selectedArtists.any { it.equals(name, ignoreCase = true) },
                                onClick = {
                                    if (selectedArtists.any { it.equals(name, ignoreCase = true) }) {
                                        selectedArtists = selectedArtists.filterNot {
                                            it.equals(name, ignoreCase = true)
                                        }
                                    } else {
                                        addArtist(name)
                                    }
                                },
                                label = { Text(name) }
                            )
                        }
                    }
                }
            }
        }
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text("Mood", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Any mood", "Romantic", "Party", "Chill", "Workout", "Sad", "Happy").forEach { option ->
                        FilterChip(
                            selected = mood == option,
                            onClick = { mood = option },
                            label = { Text(option) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Era", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Any era", "Latest", "2010s", "2000s", "Classics").forEach { option ->
                        FilterChip(
                            selected = era == option,
                            onClick = { era = option },
                            label = { Text(option) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Playlist length", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(20, 30, 50).forEach { option ->
                        FilterChip(
                            selected = length == option,
                            onClick = { length = option },
                            label = { Text("$option songs") }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { generate() },
                    enabled = selectedArtists.isNotEmpty() && !generating,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (generating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Building your mix…")
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Generate playlist")
                    }
                }
                status?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (generated.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    OutlinedTextField(
                        value = playlistName,
                        onValueChange = { playlistName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Playlist name") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                viewModel.playPlaylist(generated, 0)
                                onNavigateToPlayer()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Play")
                        }
                        OutlinedButton(
                            onClick = {
                                val ordered = smartShuffleOrder(
                                    generated,
                                    likedIds = favorites.map { it.id }.toSet(),
                                    recentIds = history.map { it.id }
                                )
                                viewModel.playPlaylist(ordered, 0)
                                onNavigateToPlayer()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Shuffle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Smart shuffle")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (saving) return@Button
                            saving = true
                            scope.launch {
                                val result = runCatching {
                                    val playlist = viewModel.repository.createPlaylist(
                                        playlistName.ifBlank { "Artist Mix" }
                                    )
                                    viewModel.repository.addToPlaylist(generated, playlist)
                                    playlist.id
                                }
                                saving = false
                                result.onSuccess { id -> onCreated(id) }
                                    .onFailure { status = "Could not save: ${it.message}" }
                            }
                        },
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (saving) "Saving…" else "Save as playlist")
                    }
                }
            }
            item {
                KazoSectionTitle(
                    title = "Preview",
                    subtitle = "${generated.size} songs · tap a song to play from there"
                )
            }
            items(generated.distinctBy { it.id }, key = { "mix_${it.id}" }) { item ->
                ExtrasSongRow(
                    item = item,
                    onClick = {
                        val start = generated.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                        viewModel.playPlaylist(generated, start)
                        onNavigateToPlayer()
                    },
                    trailing = {
                        IconButton(onClick = {
                            generated = generated.filterNot { it.id == item.id }
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Remove from mix")
                        }
                    }
                )
            }
        }
        item { Spacer(Modifier.height(90.dp)) }
    }
}

@Composable
fun ExtrasSongRow(
    item: MusicItem,
    onClick: () -> Unit,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = item.thumbnailUrl,
            contentDescription = item.title,
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                item.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle ?: item.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun ExtrasLoadingRow(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ExtrasHistoryHint() {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "Based on your on-device listening history. Nothing leaves your phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

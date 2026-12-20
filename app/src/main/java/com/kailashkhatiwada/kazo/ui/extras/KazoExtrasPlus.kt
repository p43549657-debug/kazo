package com.kailashkhatiwada.kazo.ui.extras

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.kailashkhatiwada.kazo.data.db.PlaybackHistoryEntity
import com.kailashkhatiwada.kazo.model.MusicItem
import com.kailashkhatiwada.kazo.model.canPlayAsTrack
import com.kailashkhatiwada.kazo.viewmodel.MusicPlayerViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// ---------------------------------------------------------------------------
// Extra on-device preferences
// ---------------------------------------------------------------------------

object KazoPlusPrefs {
    private fun prefs(context: Context) =
        context.getSharedPreferences("kazo_extras", Context.MODE_PRIVATE)

    fun privateSession(context: Context) = prefs(context).getBoolean("private_session", false)
    fun setPrivateSession(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("private_session", v).apply()

    fun explicitFilter(context: Context) = prefs(context).getBoolean("explicit_filter", false)
    fun setExplicitFilter(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("explicit_filter", v).apply()

    fun discoveryMode(context: Context) = prefs(context).getBoolean("discovery_mode", false)
    fun setDiscoveryMode(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("discovery_mode", v).apply()

    fun highContrast(context: Context) = prefs(context).getBoolean("high_contrast", false)
    fun setHighContrast(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("high_contrast", v).apply()

    fun largeText(context: Context) = prefs(context).getBoolean("large_text", false)
    fun setLargeText(context: Context, v: Boolean) =
        prefs(context).edit().putBoolean("large_text", v).apply()

    fun tasteMore(context: Context): Set<String> =
        prefs(context).getStringSet("taste_more", emptySet()) ?: emptySet()

    fun tasteLess(context: Context): Set<String> =
        prefs(context).getStringSet("taste_less", emptySet()) ?: emptySet()

    fun setTaste(context: Context, artist: String, more: Boolean?) {
        val moreSet = tasteMore(context).toMutableSet()
        val lessSet = tasteLess(context).toMutableSet()
        moreSet.remove(artist); lessSet.remove(artist)
        when (more) {
            true -> moreSet.add(artist)
            false -> lessSet.add(artist)
            null -> Unit
        }
        prefs(context).edit()
            .putStringSet("taste_more", moreSet)
            .putStringSet("taste_less", lessSet)
            .apply()
    }
}

fun isExplicitMarked(item: MusicItem): Boolean {
    val text = (item.title + " " + item.artist).lowercase()
    return "[explicit]" in text || "(explicit)" in text || " explicit" in text
}

fun applyTasteAndFilters(
    context: Context,
    items: List<MusicItem>,
    historyIds: Set<String> = emptySet()
): List<MusicItem> {
    var result = items.distinctBy { it.id }
    if (KazoPlusPrefs.explicitFilter(context)) {
        result = result.filterNot { isExplicitMarked(it) }
    }
    if (KazoPlusPrefs.discoveryMode(context) && historyIds.isNotEmpty()) {
        val unheard = result.filter { it.id !in historyIds }
        if (unheard.size >= 5) result = unheard
    }
    val less = KazoPlusPrefs.tasteLess(context).map { it.lowercase() }
    if (less.isNotEmpty()) {
        result = result.filterNot { item ->
            less.any { item.artist.lowercase().contains(it) }
        }
    }
    val more = KazoPlusPrefs.tasteMore(context).map { it.lowercase() }
    if (more.isNotEmpty()) {
        result = result.sortedByDescending { item ->
            more.any { item.artist.lowercase().contains(it) }
        }
    }
    return result
}

fun shareText(context: Context, subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, subject))
    }
}

fun connectedOutputName(context: Context): String? {
    val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return null
    val devices = runCatching {
        manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
    }.getOrDefault(emptyList())
    val preferred = devices.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET
    } ?: return null
    val name = runCatching { preferred.productName?.toString() }.getOrNull()
    return name?.takeIf { it.isNotBlank() }
}

// Sleep fade + wake timer (in-app; honest about needing Kazo alive)
object KazoSleepWake {
    private var sleepJob: Job? = null
    private var wakeJob: Job? = null
    var status: String? = null
        private set

    fun startSleepFade(viewModel: MusicPlayerViewModel, minutes: Int) {
        sleepJob?.cancel()
        status = "Sleep fade in $minutes min"
        sleepJob = CoroutineScope(Dispatchers.Main).launch {
            val totalMs = minutes * 60_000L
            val fadeMs = 30_000L
            if (totalMs > fadeMs) delay(totalMs - fadeMs)
            val steps = 30
            for (i in steps downTo 0) {
                viewModel.setPlayerVolume(i.toFloat() / steps)
                delay(fadeMs / steps)
            }
            viewModel.pause()
            viewModel.setPlayerVolume(1f)
            status = null
        }
    }

    fun cancelSleep() {
        sleepJob?.cancel(); sleepJob = null; status = null
    }

    fun startWake(viewModel: MusicPlayerViewModel, hoursFromNow: Int, label: String) {
        wakeJob?.cancel()
        status = "Wake-up mix in $hoursFromNow h ($label)"
        wakeJob = CoroutineScope(Dispatchers.Main).launch {
            delay(hoursFromNow * 3_600_000L)
            val tracks = (viewModel.favoriteTracks.value + viewModel.playbackHistory.value)
                .distinctBy { it.id }.filter { it.canPlayAsTrack() }
            if (tracks.isNotEmpty()) {
                viewModel.setPlayerVolume(0.3f)
                viewModel.playPlaylist(smartShuffleOrder(tracks), 0)
                delay(20_000)
                viewModel.setPlayerVolume(1f)
            }
            status = null
        }
    }

    fun cancelWake() {
        wakeJob?.cancel(); wakeJob = null; status = null
    }
}

// ---------------------------------------------------------------------------
// Lab additions — emitted as separate LazyColumn items (one card per item).
// Previously this was ONE mega-item Column composing every card at once,
// which crashed while scrolling on budget phones. Never re-merge into a
// single item, and never nest a scrollable inside these items.
// ---------------------------------------------------------------------------

class LabPlusState(context: Context) {
    var privateSession by mutableStateOf(KazoPlusPrefs.privateSession(context))
    var explicitFilter by mutableStateOf(KazoPlusPrefs.explicitFilter(context))
    var discovery by mutableStateOf(KazoPlusPrefs.discoveryMode(context))
    var highContrast by mutableStateOf(KazoPlusPrefs.highContrast(context))
    var largeText by mutableStateOf(KazoPlusPrefs.largeText(context))
    var speed by mutableStateOf(1.0f)
    var status by mutableStateOf<String?>(null)
    val outputName: String? = runCatching { connectedOutputName(context) }.getOrNull()
}

@OptIn(ExperimentalLayoutApi::class)
fun androidx.compose.foundation.lazy.LazyListScope.labPlusItems(
    viewModel: MusicPlayerViewModel,
    state: LabPlusState,
    onOpenWrapped: () -> Unit,
    onOpenDailyMixes: () -> Unit,
    onOpenCarMode: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigateToPlayer: () -> Unit
) {
    item(key = "lab_plus_wrapped") {
        PlusCard(
            Icons.Default.AutoAwesome, "Kazo Wrapped",
            "Your month and year in music, with a shareable card",
            onClick = onOpenWrapped
        )
    }
    item(key = "lab_plus_daily") {
        PlusCard(
            Icons.Default.GraphicEq, "AI Daily Mixes",
            "Mixes by time of day, mood and activity — made on your phone",
            onClick = onOpenDailyMixes
        )
    }
    item(key = "lab_plus_car") {
        PlusCard(
            Icons.Default.DirectionsCar, "Car Mode",
            "Big buttons, simple screen for driving",
            onClick = onOpenCarMode
        )
    }
    item(key = "lab_plus_radio") {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        PlusCard(
            Icons.Default.RadioButtonUnchecked, "Similar-song Radio",
            "Start radio from the song that is playing now",
            onClick = {
                val track = viewModel.playbackState.value.currentTrack
                if (track == null) {
                    state.status = "Play a song first."
                } else {
                    scope.launch {
                        val related = withContext(Dispatchers.IO) {
                            runCatching { viewModel.repository.getRecommendations(track.id) }
                                .getOrDefault(emptyList())
                        }.filter { it.canPlayAsTrack() }
                        if (related.isNotEmpty()) {
                            viewModel.playPlaylist(
                                listOf(track) + applyTasteAndFilters(context, related),
                                0
                            )
                            onNavigateToPlayer()
                        } else {
                            state.status = "No radio songs found for this track."
                        }
                    }
                }
            }
        )
    }
    item(key = "lab_plus_eq") {
        PlusCard(
            Icons.Default.Equalizer, "Smart EQ Presets",
            state.outputName?.let { "Output: $it · genre presets inside" }
                ?: "Genre presets for bass, vocals, party and more",
            onClick = onOpenEqualizer
        )
    }
    item(key = "lab_plus_quality") {
        PlusCard(
            Icons.Default.HighQuality, "Quality, Lossless & Crossfade",
            "Streaming quality incl. FLAC mirrors, gapless is built in, crossfade in Settings",
            onClick = onOpenSettings
        )
    }
    item(key = "lab_plus_speed_sleep") {
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomEnd = 24.dp, bottomStart = 6.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Playback speed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                KazoChipFlow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { option ->
                        FilterChip(
                            selected = state.speed == option,
                            onClick = {
                                state.speed = option
                                viewModel.setPlaybackSpeed(option)
                            },
                            label = { Text("${option}x") }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Sleep timer with fade-out", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                KazoChipFlow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60).forEach { minutes ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                KazoSleepWake.startSleepFade(viewModel, minutes)
                                state.status = "Sleep fade set for $minutes minutes."
                            },
                            label = { Text("$minutes min") }
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = {
                            KazoSleepWake.cancelSleep()
                            viewModel.setPlayerVolume(1f)
                            state.status = "Sleep timer cancelled."
                        },
                        label = { Text("Cancel") }
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text("Wake-up mix", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Starts your favourites gently. Keep Kazo open in background overnight.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                KazoChipFlow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(6, 7, 8).forEach { hours ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                KazoSleepWake.startWake(viewModel, hours, "in $hours h")
                                state.status = "Wake-up mix set for $hours hours from now."
                            },
                            label = { Text("in $hours h") }
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = {
                            KazoSleepWake.cancelWake()
                            state.status = "Wake-up mix cancelled."
                        },
                        label = { Text("Cancel") }
                    )
                }
            }
        }
    }
    item(key = "lab_plus_toggles") {
        val context = LocalContext.current
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomEnd = 24.dp, bottomStart = 6.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ToggleRow(
                    "Private session",
                    "Songs you play won't be saved to history or stats",
                    state.privateSession
                ) {
                    state.privateSession = it
                    KazoPlusPrefs.setPrivateSession(context, it)
                }
                ToggleRow(
                    "Hide explicit songs",
                    "Filters songs marked explicit in mixes and discovery",
                    state.explicitFilter
                ) {
                    state.explicitFilter = it
                    KazoPlusPrefs.setExplicitFilter(context, it)
                }
                ToggleRow(
                    "Discovery mode",
                    "Mixes prefer songs you have never played",
                    state.discovery
                ) {
                    state.discovery = it
                    KazoPlusPrefs.setDiscoveryMode(context, it)
                }
                ToggleRow(
                    "High contrast",
                    "Stronger colours and text contrast (restart Kazo to apply fully)",
                    state.highContrast
                ) {
                    state.highContrast = it
                    KazoPlusPrefs.setHighContrast(context, it)
                }
                ToggleRow(
                    "Larger text",
                    "Bigger fonts across Kazo (restart Kazo to apply fully)",
                    state.largeText
                ) {
                    state.largeText = it
                    KazoPlusPrefs.setLargeText(context, it)
                }
            }
        }
    }
    item(key = "lab_plus_share_export") {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val track = viewModel.playbackState.value.currentTrack
                    if (track == null) {
                        state.status = "Play a song first to share it."
                    } else {
                        shareText(
                            context,
                            "Share song",
                            "🎵 ${track.title} — ${track.artist}\n" +
                                "Listen: https://music.youtube.com/watch?v=${track.id}\n" +
                                "Shared from Kazo"
                        )
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Share song")
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val json = withContext(Dispatchers.IO) {
                            buildExportJson(viewModel)
                        }
                        val file = withContext(Dispatchers.IO) {
                            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
                            File(dir, "kazo-export.json").apply { writeText(json) }
                        }
                        runCatching {
                            val uri = FileProvider.getUriForFile(
                                context,
                                context.packageName + ".fileprovider",
                                file
                            )
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, "Kazo library export")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "Export Kazo data"))
                        }.onFailure {
                            shareText(context, "Kazo library export", json)
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Lock, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Export data")
            }
        }
    }
    item(key = "lab_plus_status") {
        state.status?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
    item(key = "lab_plus_tip") {
        val favorites by viewModel.favoriteTracks.collectAsState()
        val history by viewModel.playbackHistory.collectAsState()
        if (favorites.isEmpty() && history.isEmpty()) {
            Text(
                "Tip: like and play songs so Wrapped, mixes and radio learn your taste.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun PlusCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomEnd = 24.dp, bottomStart = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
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
        }
    }
}

internal fun buildExportJson(viewModel: MusicPlayerViewModel): String {
    val root = JSONObject()
    root.put("app", "Kazo")
    root.put("exportedAt", System.currentTimeMillis())
    fun songs(items: List<MusicItem>): JSONArray {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("artist", item.artist)
                    .put("durationMs", item.duration)
            )
        }
        return array
    }
    root.put("likedSongs", songs(viewModel.favoriteTracks.value))
    root.put("recentHistory", songs(viewModel.playbackHistory.value))
    root.put("downloadedSongs", songs(viewModel.downloadedTracks.value))
    val playlists = JSONArray()
    viewModel.userPlaylistsWithTracks.value.forEach { playlistWithTracks ->
        playlists.put(
            JSONObject()
                .put("name", playlistWithTracks.playlist.displayTitle)
                .put("trackCount", playlistWithTracks.tracks.size)
        )
    }
    root.put("playlists", playlists)
    return root.toString(2)
}

// ---------------------------------------------------------------------------
// Kazo Wrapped
// ---------------------------------------------------------------------------

@Composable
fun WrappedScreen(
    viewModel: MusicPlayerViewModel,
    onBack: () -> Unit,
    onNavigateToPlayer: () -> Unit
) {
    val context = LocalContext.current
    var period by remember { mutableStateOf("Month") }
    var allHistory by remember { mutableStateOf<List<PlaybackHistoryEntity>?>(null) }
    LaunchedEffect(Unit) {
        allHistory = withContext(Dispatchers.IO) {
            runCatching { viewModel.musicDao.getAllPlaybackHistoryDirect() }
                .getOrDefault(emptyList())
        }
    }
    val rowsAll = allHistory
    val cutoff = remember(period) {
        val cal = Calendar.getInstance()
        if (period == "Month") cal.add(Calendar.DAY_OF_YEAR, -30)
        else cal.add(Calendar.DAY_OF_YEAR, -365)
        cal.timeInMillis
    }
    // History rows carry last-played time + total play count, so period
    // filtering is by last-played date (labelled honestly in UI).
    val rows = rowsAll?.filter { it.timestamp >= cutoff }.orEmpty()
    val totalPlays = rows.sumOf { it.playCount }
    val minutes = rows.sumOf { row ->
        (if (row.duration in 1..3_600_000L) row.duration else 210_000L) * row.playCount
    } / 60_000L
    val topSongs = rows.sortedByDescending { it.playCount }.take(5)
    val topArtists = rows.groupBy { it.artist.substringBefore(",").trim() }
        .filterKeys { it.isNotBlank() }
        .mapValues { it.value.sumOf { row -> row.playCount } }
        .entries.sortedByDescending { it.value }.take(5)
    val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val activeDays = rows.map { dayFormat.format(it.timestamp) }.toSet()
    val badges = buildList {
        if (totalPlays >= 10) add("🎧 First 10 plays")
        if (totalPlays >= 100) add("🔥 100 plays club")
        if (totalPlays >= 500) add("👑 500 plays legend")
        if (activeDays.size >= 7) add("📅 7 active days")
        if (activeDays.size >= 30) add("🏆 30 active days")
        if (topArtists.size >= 5) add("🌍 Explorer: 5+ top artists")
        if (minutes >= 600) add("⏰ 10 hours of music")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            KazoTopBar(
                title = "Kazo Wrapped",
                subtitle = "Your ${period.lowercase()} in music",
                onBack = onBack
            )
        }
        item {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Month", "Year").forEach { option ->
                    FilterChip(
                        selected = period == option,
                        onClick = { period = option },
                        label = { Text(option) }
                    )
                }
            }
        }
        if (rowsAll == null) {
            item { ExtrasLoadingRow("Wrapping your music…") }
        } else if (rows.isEmpty()) {
            item {
                KazoEmptyState(
                    title = "Nothing to wrap yet",
                    message = "Play songs this ${period.lowercase()} and your Wrapped will appear."
                )
            }
        } else {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomEnd = 28.dp, bottomStart = 8.dp))
                        .background(KazoSignatureGradient)
                        .padding(22.dp)
                ) {
                    Column {
                        Text(
                            "KAZO WRAPPED",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "$minutes minutes",
                            color = Color.White,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "$totalPlays plays · ${rows.size} songs · ${activeDays.size} active days",
                            color = Color.White.copy(alpha = 0.92f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        topArtists.firstOrNull()?.let {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Top artist: ${it.key}",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        topSongs.firstOrNull()?.let {
                            Text(
                                "Top song: ${it.title}",
                                color = Color.White.copy(alpha = 0.92f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        KazoWave(modifier = Modifier.width(150.dp).height(22.dp), barCount = 26)
                    }
                }
            }
            if (badges.isNotEmpty()) {
                item { KazoSectionTitle(title = "Your badges") }
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        badges.forEach { badge ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                )
                            ) {
                                Text(
                                    badge,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
            item { KazoSectionTitle(title = "Top artists") }
            items(topArtists, key = { "wrapped_artist_${it.key}" }) { (artist, plays) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        artist,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("$plays plays", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
            item { KazoSectionTitle(title = "Top songs", subtitle = "Tap to play your Wrapped") }
            items(topSongs.distinctBy { it.id }, key = { "wrapped_song_${it.id}" }) { row ->
                val item = MusicItem(
                    id = row.id, title = row.title, artist = row.artist,
                    duration = row.duration, thumbnailUrl = row.thumbnailUrl,
                    audioUrl = row.audioUrl, videoUrl = row.videoUrl
                )
                ExtrasSongRow(
                    item = item,
                    subtitle = "${row.artist} · ${row.playCount} plays",
                    onClick = {
                        val queue = topSongs.map {
                            MusicItem(
                                id = it.id, title = it.title, artist = it.artist,
                                duration = it.duration, thumbnailUrl = it.thumbnailUrl,
                                audioUrl = it.audioUrl, videoUrl = it.videoUrl
                            )
                        }
                        viewModel.playPlaylist(queue, queue.indexOfFirst { it.id == row.id }.coerceAtLeast(0))
                        onNavigateToPlayer()
                    }
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            shareText(
                                context,
                                "My Kazo Wrapped",
                                wrappedShareText(period, minutes, totalPlays, topArtists, topSongs)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Share text")
                    }
                    OutlinedButton(
                        onClick = {
                            shareWrappedCard(
                                context, period, minutes, totalPlays,
                                topArtists.firstOrNull()?.key,
                                topSongs.firstOrNull()?.title
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Favorite, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Share card")
                    }
                }
                Text(
                    "Based on last-played dates and play counts stored on this phone. Minutes are an estimate.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
        item { Spacer(Modifier.height(90.dp)) }
    }
}

private fun wrappedShareText(
    period: String,
    minutes: Long,
    plays: Int,
    topArtists: List<Map.Entry<String, Int>>,
    topSongs: List<PlaybackHistoryEntity>
): String = buildString {
    appendLine("🎵 My Kazo Wrapped (${period.lowercase()})")
    appendLine("$minutes minutes · $plays plays")
    topArtists.firstOrNull()?.let { appendLine("Top artist: ${it.key}") }
    topSongs.firstOrNull()?.let { appendLine("Top song: ${it.title}") }
    append("Made with Kazo")
}

private fun shareWrappedCard(
    context: Context,
    period: String,
    minutes: Long,
    plays: Int,
    topArtist: String?,
    topSong: String?
) {
    runCatching {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(0xFF8B5CF6.toInt(), 0xFFD946EF.toInt(), 0xFF1E1B4B.toInt()),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        val soft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(220, 255, 255, 255)
        }
        white.textSize = 64f; white.isFakeBoldText = true
        canvas.drawText("KAZO WRAPPED", 80f, 180f, white)
        soft.textSize = 48f
        canvas.drawText("My ${period.lowercase()} in music", 80f, 260f, soft)
        white.textSize = 150f
        canvas.drawText("$minutes", 80f, 520f, white)
        soft.textSize = 56f
        canvas.drawText("minutes of music", 80f, 600f, soft)
        canvas.drawText("$plays plays", 80f, 700f, soft)
        topArtist?.let {
            white.textSize = 58f
            canvas.drawText("Top artist", 80f, 860f, soft.apply { textSize = 44f })
            white.textSize = 68f
            canvas.drawText(it.take(24), 80f, 950f, white)
        }
        topSong?.let {
            soft.textSize = 44f
            canvas.drawText("Top song", 80f, 1080f, soft)
            white.textSize = 60f
            canvas.drawText(it.take(28), 80f, 1160f, white)
        }
        // Signature wave bars
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        for (i in 0 until 28) {
            val level = 0.3f + 0.7f * kotlin.math.abs(
                kotlin.math.sin(i.toFloat() / 28f * Math.PI.toFloat() * 2.2f)
            )
            val barHeight = 90f * level
            val x = 80f + i * 32f
            canvas.drawRoundRect(
                x, 1280f - barHeight, x + 16f, 1280f, 8f, 8f, barPaint
            )
        }
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, "kazo-wrapped.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "My Kazo Wrapped")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Kazo Wrapped"))
    }
}

// ---------------------------------------------------------------------------
// AI Daily Mixes + taste profile
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyMixesScreen(
    viewModel: MusicPlayerViewModel,
    onBack: () -> Unit,
    onNavigateToPlayer: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val favorites by viewModel.favoriteTracks.collectAsState()
    val history by viewModel.playbackHistory.collectAsState()
    var generating by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var tasteVersion by remember { mutableStateOf(0) }
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val timeMix = when (hour) {
        in 5..10 -> "Morning Energy" to "morning fresh upbeat songs"
        in 11..16 -> "Afternoon Flow" to "feel good afternoon songs"
        in 17..21 -> "Evening Vibes" to "evening romantic chill songs"
        else -> "Night Calm" to "night calm slow songs"
    }
    val activities = listOf(
        "Workout" to "workout gym motivation songs",
        "Focus" to "focus study instrumental calm music",
        "Commute" to "travel road trip songs",
        "Sleep" to "sleep calm relaxing music",
        "Party" to "party dance hits",
        "Chill" to "chill lofi relaxing songs"
    )
    val topArtists = remember(favorites, history) {
        (favorites + history)
            .map { it.artist.substringBefore(",").trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .map { it.key }.take(8)
    }

    fun playMix(name: String, query: String) {
        if (generating != null) return
        generating = name
        status = null
        scope.launch {
            val searched = withContext(Dispatchers.IO) {
                runCatching { viewModel.repository.searchMusic(query) }
                    .getOrNull()?.items.orEmpty()
            }.filter { it.canPlayAsTrack() }
            val personal = (favorites + history).filter { it.canPlayAsTrack() }
            val blended = (searched.take(18) + personal.shuffled().take(12))
            val filtered = applyTasteAndFilters(
                context, blended, historyIds = history.map { it.id }.toSet()
            )
            generating = null
            if (filtered.isEmpty()) {
                status = "Could not build $name right now. Check connection and retry."
            } else {
                viewModel.playPlaylist(
                    smartShuffleOrder(
                        filtered,
                        likedIds = favorites.map { it.id }.toSet(),
                        recentIds = history.map { it.id }
                    ),
                    0
                )
                onNavigateToPlayer()
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            KazoTopBar(
                title = "AI Daily Mixes",
                subtitle = "On-device mixes from your taste + fresh picks",
                onBack = onBack
            )
        }
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomEnd = 28.dp, bottomStart = 8.dp))
                    .background(KazoSignatureGradient)
                    .clickable { playMix(timeMix.first, timeMix.second) }
                    .padding(20.dp)
            ) {
                Column {
                    Text(
                        "FOR RIGHT NOW",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        timeMix.first,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        if (generating == timeMix.first) "Building mix…"
                        else "Tap to play · blends your favourites with fresh songs",
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    KazoWave(modifier = Modifier.width(130.dp).height(20.dp), barCount = 24)
                }
            }
        }
        item { KazoSectionTitle(title = "Activity mixes") }
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                activities.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { (name, query) ->
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { playMix(name, query) },
                                shape = RoundedCornerShape(
                                    topStart = 22.dp, topEnd = 22.dp,
                                    bottomEnd = 22.dp, bottomStart = 6.dp
                                ),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                )
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        if (generating == name) "Building…" else "Tap to play",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        if (topArtists.isNotEmpty()) {
            item {
                KazoSectionTitle(
                    title = "Tune your taste",
                    subtitle = "More = boost in mixes · Less = hide from mixes"
                )
            }
            items(topArtists.distinct(), key = { "taste_$it" }) { artist ->
                val more = remember(tasteVersion) { KazoPlusPrefs.tasteMore(context) }
                val less = remember(tasteVersion) { KazoPlusPrefs.tasteLess(context) }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        artist,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    FilterChip(
                        selected = artist in more,
                        onClick = {
                            KazoPlusPrefs.setTaste(
                                context, artist,
                                if (artist in more) null else true
                            )
                            tasteVersion++
                        },
                        label = { Text("More") }
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = artist in less,
                        onClick = {
                            KazoPlusPrefs.setTaste(
                                context, artist,
                                if (artist in less) null else false
                            )
                            tasteVersion++
                        },
                        label = { Text("Less") }
                    )
                }
            }
        }
        status?.let {
            item {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
        item { ExtrasHistoryHint() }
        item { Spacer(Modifier.height(90.dp)) }
    }
}

// ---------------------------------------------------------------------------
// Car Mode
// ---------------------------------------------------------------------------

@Composable
fun CarModeScreen(
    viewModel: MusicPlayerViewModel,
    onBack: () -> Unit
) {
    val playbackState by viewModel.playbackState.collectAsState()
    val track = playbackState.currentTrack
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        KazoTopBar(title = "Car Mode", subtitle = "Big buttons, eyes on the road", onBack = onBack)
        Spacer(Modifier.height(24.dp))
        KazoWave(modifier = Modifier.width(180.dp).height(30.dp), barCount = 30)
        Spacer(Modifier.height(24.dp))
        Text(
            track?.title ?: "Nothing playing",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Text(
            track?.artist ?: "Play a song, then come back here",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { viewModel.previous() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.SkipPrevious,
                    contentDescription = "Previous",
                    modifier = Modifier.size(44.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(KazoSignatureGradient)
                    .clickable { viewModel.playPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play or pause",
                    tint = Color.White,
                    modifier = Modifier.size(60.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { viewModel.next() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.SkipNext,
                    contentDescription = "Next",
                    modifier = Modifier.size(44.dp)
                )
            }
        }
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { viewModel.toggleShuffle() },
                modifier = Modifier.height(56.dp)
            ) {
                Text(
                    if (playbackState.isShuffleEnabled) "Shuffle: On" else "Shuffle: Off",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            OutlinedButton(
                onClick = { track?.let { viewModel.toggleFavorite(it) } },
                modifier = Modifier.height(56.dp)
            ) {
                Icon(Icons.Default.Favorite, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Like", style = MaterialTheme.typography.titleMedium)
            }
        }
        Spacer(Modifier.height(36.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "Drive safe. Use voice or steering controls where possible.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}

/** Wrap layout replacing FlowRow (runtime NoSuchMethodError on paras's phone with the bundled Compose version). */
@androidx.compose.runtime.Composable
internal fun KazoChipFlow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(8.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(8.dp),
    content: @androidx.compose.runtime.Composable () -> Unit
) {
    Layout(modifier = modifier, content = content) { measurables, constraints ->
        val spacing = 8.dp.roundToPx()
        val maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val placeables = measurables.map { it.measure(Constraints(maxWidth = maxWidth)) }
        var x = 0; var y = 0; var rowHeight = 0; var width = 0
        val positions = placeables.map { placeable ->
            if (x > 0 && x + placeable.width > maxWidth) { x = 0; y += rowHeight + spacing; rowHeight = 0 }
            val pos = x to y
            x += placeable.width + spacing
            if (x - spacing > width) width = x - spacing
            if (placeable.height > rowHeight) rowHeight = placeable.height
            pos
        }
        val height = if (placeables.isEmpty()) 0 else y + rowHeight
        layout(width.coerceIn(constraints.minWidth, maxWidth.coerceAtLeast(0)), height) {
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative(positions[index].first, positions[index].second)
            }
        }
    }
}

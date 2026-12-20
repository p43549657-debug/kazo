package com.kailashkhatiwada.kazo.ui.extras

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kailashkhatiwada.kazo.data.ai.GeminiClient
import com.kailashkhatiwada.kazo.data.ai.GeminiException
import com.kailashkhatiwada.kazo.data.ai.GeminiKeyStore
import com.kailashkhatiwada.kazo.data.ai.ImagePayload
import com.kailashkhatiwada.kazo.model.MusicItem
import com.kailashkhatiwada.kazo.model.canPlayAsTrack
import com.kailashkhatiwada.kazo.viewmodel.MusicPlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Screenshot to Downloads (v2.4, paras's request): pick a photo/screenshot
 * of a song list -> Gemini cloud AI reads it online with the user's own
 * Gemini API key (same key as AI Song Finder, no bundled models) ->
 * parse lines into song queries -> match each on
 * YouTube Music via the existing search -> preview with checkboxes ->
 * download all (existing download manager, cloud-folder copy included)
 * and/or save as playlist. Manual paste-list fallback included.
 * No FlowRow anywhere (runtime crash on paras's phone).
 */

private data class ShotMatch(
    val query: String,
    val item: MusicItem?,
    val selected: Boolean = true
)

private val NOISE_LINES = setOf(
    "search", "home", "library", "downloads", "download", "settings", "profile",
    "discover", "create", "liked songs", "recently played", "playlists", "playlist",
    "songs", "albums", "artists", "trending", "charts", "new releases", "see all",
    "show all", "play all", "shuffle", "queue", "now playing", "your library",
    "made for you", "quick picks", "daily mix", "top songs", "popular", "follow",
    "following", "subscribe", "subscribed", "views", "likes", "share", "more",
    "spotify", "youtube", "youtube music", "kazo", "raazi", "premium", "free",
    "offline", "online", "wifi", "sign in", "log in", "account", "notifications"
)

/** Turn raw OCR/pasted lines into clean song search queries. */
internal fun parseSongLines(rawLines: List<String>): List<String> {
    val seen = mutableSetOf<String>()
    val out = mutableListOf<String>()
    for (raw in rawLines) {
        var line = raw.trim()
        if (line.isBlank()) continue
        // Strip leading numbering / bullets: "1.", "12)", "- ", "• ", "#3"
        line = line.replace(Regex("^\\s*(#?\\d{1,3}\\s*[.)\\-:]*|[-•·*▪◦]+)\\s*"), "")
        // Strip trailing durations / timestamps: "3:45", "(3:45)", "• 12:03"
        line = line.replace(Regex("[\\s•·|\\-–—(\\[]*\\d{1,2}:\\d{2}(:\\d{2})?\\s*[])]?\\s*$"), "")
        // Strip trailing view/play counts: "1.2M views", "345K plays"
        line = line.replace(Regex("[\\s•·|\\-–—]*[\\d.,]+\\s*[KMB]?\\s*(views|plays|streams)\\s*$", RegexOption.IGNORE_CASE), "")
        line = line.trim(' ', '-', '–', '—', '|', '•', '·', '"', '\'')
        if (line.length < 3 || line.length > 90) continue
        if (line.count { it.isLetter() } < 3) continue
        val lower = line.lowercase()
        if (lower in NOISE_LINES) continue
        if (NOISE_LINES.any { lower == it || lower.startsWith("$it ") && line.length < it.length + 4 }) continue
        // Pure numbers / dates / times are not songs
        if (line.all { it.isDigit() || it in " :/.-" }) continue
        if (seen.add(lower)) out.add(line)
        if (out.size >= 50) break
    }
    return out
}

@Composable
fun ScreenshotDownloadsScreen(
    viewModel: MusicPlayerViewModel,
    onBack: () -> Unit,
    onOpenGeminiGuide: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activeDownloads by viewModel.dbActiveDownloads.collectAsState()
    val completedDownloads by viewModel.dbCompletedDownloads.collectAsState()

    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var matches by remember { mutableStateOf<List<ShotMatch>>(emptyList()) }
    var pasteText by remember { mutableStateOf("") }
    var showPaste by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("Screenshot Songs") }
    var queuedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val keyStore = remember(context) { GeminiKeyStore(context) }
    var hasGeminiKey by remember { mutableStateOf(keyStore.isConfigured()) }

    fun matchQueries(queries: List<String>) {
        if (queries.isEmpty()) {
            status = "No song names found. Try a clearer screenshot, or paste the list below."
            showPaste = true
            return
        }
        busy = true
        status = null
        matches = emptyList()
        scope.launch {
            val found = mutableListOf<ShotMatch>()
            queries.forEachIndexed { index, query ->
                progressText = "Matching ${index + 1} of ${queries.size}: $query"
                val item = withContext(Dispatchers.IO) {
                    runCatching { viewModel.repository.searchMusic(query) }.getOrNull()
                }?.items
                    ?.filter { it.canPlayAsTrack() && (it.duration == 0L || it.duration in 45_000L..12 * 60_000L) }
                    ?.let { playable ->
                        val words = query.lowercase().split(Regex("[^\\p{L}\\p{N}]+"))
                            .filter { it.length > 2 }
                        playable.maxByOrNull { candidate ->
                            val title = candidate.title.lowercase()
                            words.count { title.contains(it) }
                        } ?: playable.firstOrNull()
                    }
                found.add(ShotMatch(query = query, item = item, selected = item != null))
                matches = found.toList()
            }
            progressText = null
            busy = false
            val matchedCount = found.count { it.item != null }
            status = "Found $matchedCount of ${queries.size} songs. Untick any wrong ones, then Download all."
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        imageUri = uri
        hasGeminiKey = keyStore.isConfigured()
        if (!hasGeminiKey) {
            status = "This feature uses Gemini AI online with your own free Gemini key (same key as AI Song Finder). Add your key first, or paste the list below."
            showPaste = true
            return@rememberLauncherForActivityResult
        }
        busy = true
        status = null
        progressText = "Gemini AI is reading your screenshot online…"
        scope.launch {
            val lines = runCatching {
                val apiKey = keyStore.readKey() ?: throw GeminiException(0, "No Gemini key saved.")
                val jpeg = ImagePayload.prepare(context, uri, maxDimension = 2048)
                GeminiClient().extractSongList(apiKey, keyStore.readModel(), jpeg)
            }
            progressText = null
            busy = false
            lines.onSuccess { found ->
                if (found.isEmpty()) {
                    status = "Gemini couldn't find songs in that photo. Try a sharper screenshot, or paste the list below."
                    showPaste = true
                } else {
                    matchQueries(parseSongLines(found))
                }
            }.onFailure { error ->
                status = when {
                    error is GeminiException && error.statusCode == 429 ->
                        "Gemini quota reached for your key. Wait a bit and try again, or paste the list below."
                    error is GeminiException && (error.statusCode == 400 || error.statusCode == 403) ->
                        "Gemini rejected the request (${error.message}). Check your key in Settings, or paste the list below."
                    else ->
                        "Couldn't read the screenshot: ${error.message ?: "network error"}. Check internet and try again, or paste the list below."
                }
                showPaste = true
            }
        }
    }

    val selectedItems = matches.filter { it.selected && it.item != null }.mapNotNull { it.item }
    val completedIds = completedDownloads.map { it.trackId }.toSet()
    val downloadedCount = selectedItems.count { it.id in completedIds }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "shot_header") {
            KazoTopBar(
                title = "Screenshot to Downloads",
                subtitle = "Photo of a song list → all songs downloaded",
                onBack = onBack
            )
        }
        item(key = "shot_pick") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                if (imageUri != null) {
                    AsyncImage(
                        model = imageUri,
                        contentDescription = "Your screenshot",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(20.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Button(
                    onClick = {
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(Icons.Default.ImageSearch, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (imageUri == null) "Pick screenshot / photo" else "Pick another photo")
                }
                if (!hasGeminiKey) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Gemini AI reads your screenshot online using your own free Gemini key (same key as AI Song Finder). Add it once and this works.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenGeminiGuide,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text("Add my Gemini key")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showPaste = !showPaste },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(if (showPaste) "Hide paste list" else "Or paste a song list")
                }
                if (showPaste) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pasteText,
                        onValueChange = { pasteText = it },
                        modifier = Modifier.fillMaxWidth().height(140.dp),
                        label = { Text("One song per line") },
                        placeholder = { Text("Sahiba - Jasleen Royal\nKesariya - Arijit Singh") },
                        shape = RoundedCornerShape(18.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { matchQueries(parseSongLines(pasteText.lines())) },
                        enabled = !busy && pasteText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp)
                    ) { Text("Find these songs") }
                }
                if (busy) {
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = progressText ?: "Working…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (status != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = status!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (matches.isNotEmpty()) {
            item(key = "shot_actions") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${selectedItems.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                matches = matches.map { it.copy(selected = it.item != null) }
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("Select all") }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { matches = matches.map { it.copy(selected = false) } },
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("None") }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            // Strict list order (paras): download sequentially,
                            // first song in the screenshot first, last last, so
                            // completion order == list order. Keep this screen
                            // open while the queue runs.
                            val toQueue = selectedItems.filter { it.id !in completedIds }
                            if (toQueue.isEmpty()) {
                                status = "All selected songs are already downloaded."
                            } else {
                                queuedIds = queuedIds + toQueue.map { it.id }
                                status = "Downloading ${toQueue.size} song(s) in list order… keep this screen open. They also copy to your cloud folder if set."
                                scope.launch {
                                    var done = 0
                                    var failed = 0
                                    for (track in toQueue) {
                                        viewModel.downloadTrack(track)
                                        // Wait for this song before starting the next.
                                        var waitedMs = 0L
                                        while (waitedMs < 6 * 60_000L) {
                                            val completed = viewModel.dbCompletedDownloads.value
                                                .any { it.trackId == track.id }
                                            val active = viewModel.dbActiveDownloads.value
                                                .firstOrNull { it.trackId == track.id }
                                            if (completed) { done++; break }
                                            if (active != null && active.status == 3) { failed++; break }
                                            kotlinx.coroutines.delay(1500)
                                            waitedMs += 1500
                                        }
                                    }
                                    status = "Done in list order: $done downloaded" +
                                        if (failed > 0) ", $failed failed (tap Download all to retry)." else "."
                                }
                            }
                        },
                        enabled = selectedItems.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Download all (${selectedItems.size})")
                    }
                    if (queuedIds.isNotEmpty() || downloadedCount > 0) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Downloaded $downloadedCount of ${selectedItems.size} selected",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = playlistName,
                            onValueChange = { playlistName = it },
                            modifier = Modifier.weight(1f),
                            label = { Text("Playlist name") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = {
                                if (selectedItems.isNotEmpty() && playlistName.isNotBlank()) {
                                    viewModel.createPlaylistWithTracks(
                                        playlistName.trim(),
                                        selectedItems
                                    )
                                    status = "Saved playlist \"${playlistName.trim()}\" with ${selectedItems.size} songs."
                                }
                            },
                            enabled = selectedItems.isNotEmpty() && playlistName.isNotBlank(),
                            shape = RoundedCornerShape(18.dp)
                        ) { Text("Save playlist") }
                    }
                }
            }

            items(matches, key = { "shot_${it.query}" }) { match ->
                val item = match.item
                Card(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = match.selected && item != null,
                            onCheckedChange = { checked ->
                                matches = matches.map {
                                    if (it.query == match.query) it.copy(selected = checked) else it
                                }
                            },
                            enabled = item != null
                        )
                        if (item != null) {
                            AsyncImage(
                                model = item.thumbnailUrl,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val active = activeDownloads.firstOrNull { it.trackId == item.id }
                                val stateText = when {
                                    item.id in completedIds -> "Downloaded ✓"
                                    active != null && active.status == 3 -> "Download failed — tap Download all to retry"
                                    active != null -> "Downloading ${active.progress}%"
                                    item.id in queuedIds -> "Queued…"
                                    else -> "From: ${match.query}"
                                }
                                Text(
                                    text = stateText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = match.query,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "No match found",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        IconButton(onClick = {
                            matches = matches.filter { it.query != match.query }
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Remove")
                        }
                    }
                }
            }
            item(key = "shot_bottom") { Spacer(Modifier.height(24.dp)) }
        }
    }
}

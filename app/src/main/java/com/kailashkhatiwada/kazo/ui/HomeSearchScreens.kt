package com.kailashkhatiwada.kazo.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kailashkhatiwada.kazo.data.SearchKind
import com.kailashkhatiwada.kazo.data.Song
import com.kailashkhatiwada.kazo.player.PlayerController

private data class Mood(
    val name: String,
    val emoji: String,
    val query: String,
    val colors: List<Color>,
)

private val MOODS = listOf(
    Mood("Happy", "😊", "happy hindi songs hits", listOf(Color(0xFFF59E0B), Color(0xFFEF4444))),
    Mood("Romantic", "❤️", "romantic hindi songs love", listOf(Color(0xFFEC4899), Color(0xFF8B5CF6))),
    Mood("Sad", "🌧️", "sad hindi songs emotional", listOf(Color(0xFF3B82F6), Color(0xFF1E3A8A))),
    Mood("Chill", "🌙", "chill lofi songs relax", listOf(Color(0xFF06B6D4), Color(0xFF0F766E))),
    Mood("Workout", "💪", "workout motivation songs gym", listOf(Color(0xFF22C55E), Color(0xFF15803D))),
    Mood("Party", "🎉", "party dance songs hindi punjabi", listOf(Color(0xFFF97316), Color(0xFFDB2777))),
    Mood("Focus", "🎧", "focus study instrumental music", listOf(Color(0xFF6366F1), Color(0xFF312E81))),
    Mood("Devotional", "🙏", "bhajan devotional songs morning", listOf(Color(0xFFFACC15), Color(0xFFB45309))),
    Mood("Nepali", "🇳🇵", "nepali songs hits new", listOf(Color(0xFFDC2626), Color(0xFF1D4ED8))),
    Mood("Hindi Hits", "🔥", "latest hindi songs hits 2026", listOf(Color(0xFF7C3AED), Color(0xFFDB2777))),
    Mood("Punjabi", "🎤", "punjabi songs hits latest", listOf(Color(0xFF16A34A), Color(0xFFF59E0B))),
    Mood("Old Classics", "📻", "old hindi songs classics kishore kumar", listOf(Color(0xFF92400E), Color(0xFF451A03))),
)

/** Home feed (greeting, search shortcut, Quick Picks,
 *  recently played rail, trending) plus Kazo's extra mood picker. */
@Composable
fun HomeScreen(vm: AppViewModel) {
    val history by vm.history.collectAsState()
    val trending by vm.trending.collectAsState()
    val homeError by vm.homeError.collectAsState()
    val busy by vm.busy.collectAsState()
    val moodName by vm.moodName.collectAsState()
    val moodSongs by vm.moodSongs.collectAsState()
    val moodError by vm.moodError.collectAsState()

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
                val hour = java.util.Calendar.getInstance()
                    .get(java.util.Calendar.HOUR_OF_DAY)
                Text(
                    when (hour) {
                        in 5..11 -> "Good morning ☀️"
                        in 12..16 -> "Good afternoon 🌤️"
                        in 17..20 -> "Good evening 🌆"
                        else -> "Good night 🌙"
                    },
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Kazo • How are you feeling today?",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                // Search shortcut bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { vm.goTab(Screen.Search) }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Search a song or artist",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(18.dp)) }
        // Mood grid, 2 per row, big colorful cards
        items(MOODS.chunked(2)) { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                row.forEach { mood ->
                    MoodCard(
                        mood = mood,
                        selected = moodName == mood.name,
                        modifier = Modifier.weight(1f),
                    ) { vm.loadMood(mood.name, mood.query) }
                    Spacer(Modifier.width(12.dp))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        if (moodName != null) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 14.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        SectionTitle("$moodName songs")
                    }
                    TextButton(onClick = { vm.clearMood() }) { Text("Clear") }
                }
            }
            if (busy && moodSongs.isEmpty()) {
                item { EmptyState("Finding $moodName songs for you…") }
            }
            if (moodError != null && moodSongs.isEmpty()) {
                item {
                    ErrorCard("Could not load mood songs: $moodError") {
                        MOODS.firstOrNull { it.name == moodName }
                            ?.let { vm.loadMood(it.name, it.query) }
                    }
                }
            }
            itemsIndexed(moodSongs) { index, song ->
                SongRow(song, vm, onClick = { PlayerController.playSongs(moodSongs, index) })
            }
        }

        item { Spacer(Modifier.height(22.dp)) }
        item {
            Text(
                "Explore",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }

        if (trending.isNotEmpty()) {
            item { SectionTitle("Quick picks ⚡") }
            item {
                LazyRow(modifier = Modifier.padding(horizontal = 12.dp)) {
                    items(trending.take(10)) { song ->
                        SongCard(song) {
                            PlayerController.playSongs(trending, trending.indexOf(song))
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item { SectionTitle("Recently played", "History") { vm.navigate(Screen.History) } }
            item {
                LazyRow(modifier = Modifier.padding(horizontal = 12.dp)) {
                    items(history.take(15)) { song ->
                        SongCard(song) {
                            PlayerController.playSongs(history, history.indexOf(song))
                        }
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    SectionTitle("Trending music 🔥")
                }
                IconButton(onClick = { vm.loadHome() }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh trending")
                }
            }
        }
        if (busy && trending.isEmpty() && moodName == null) {
            item { EmptyState("Loading trending music…") }
        }
        if (homeError != null && trending.isEmpty()) {
            item {
                ErrorCard(
                    "Could not load trending: $homeError\n" +
                        "Pick a mood above, or search in the Search menu.",
                ) { vm.loadHome() }
            }
        }
        itemsIndexed(trending) { index, song ->
            SongRow(song, vm, onClick = { PlayerController.playSongs(trending, index) })
        }
        item { Spacer(Modifier.height(110.dp)) }
    }
}

@Composable
private fun MoodCard(
    mood: Mood,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(84.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(mood.colors))
            .clickable { onClick() }
            .padding(16.dp),
    ) {
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(mood.emoji, fontSize = 22.sp)
            Text(
                mood.name + if (selected) " ✓" else "",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun SongCard(song: Song, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .width(150.dp)
            .padding(6.dp),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(modifier = Modifier.clip(RoundedCornerShape(12.dp))) {
                CoverArt(song.thumbnail, size = 130, corner = 12)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                song.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                song.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Menu 2 — Search by song or artist name. */
@Composable
fun SearchScreen(vm: AppViewModel) {
    val query by vm.searchQuery.collectAsState()
    val suggestions by vm.suggestions.collectAsState()
    val results by vm.searchResults.collectAsState()
    val error by vm.searchError.collectAsState()
    val kind by vm.searchKind.collectAsState()
    val source by vm.searchSource.collectAsState()
    val busy by vm.busy.collectAsState()

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) vm.runSearch(spoken)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            "Search",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 20.dp, top = 24.dp),
        )
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { vm.onQueryChange(it) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = { Text("Song or artist name…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                Row {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { vm.onQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear")
                        }
                    }
                    IconButton(onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                            )
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a song or artist")
                        }
                        runCatching { voiceLauncher.launch(intent) }
                            .onFailure { vm.showMessage("Voice search is not available on this phone") }
                    }) {
                        Icon(Icons.Filled.Mic, contentDescription = "Voice search")
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.runSearch() }),
            shape = RoundedCornerShape(28.dp),
        )
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            SearchKind.entries.forEach { k ->
                FilterChip(
                    selected = kind == k,
                    onClick = { vm.setSearchKind(k) },
                    label = { Text(k.label) },
                )
                Spacer(Modifier.width(8.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            FilterChip(
                selected = source == Song.SOURCE_YOUTUBE,
                onClick = { vm.setSearchSource(Song.SOURCE_YOUTUBE) },
                label = { Text("YouTube Music") },
            )
            Spacer(Modifier.width(8.dp))
            FilterChip(
                selected = source == Song.SOURCE_SOUNDCLOUD,
                onClick = { vm.setSearchSource(Song.SOURCE_SOUNDCLOUD) },
                label = { Text("SoundCloud") },
            )
        }
        Spacer(Modifier.height(10.dp))

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            if (suggestions.isNotEmpty()) {
                items(suggestions) { suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.runSearch(suggestion) }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null)
                        Spacer(Modifier.width(14.dp))
                        Text(suggestion, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (busy) {
                item { EmptyState("Searching…") }
            }
            if (error != null) {
                item {
                    ErrorCard(
                        "$error\n\nTip: if YouTube is blocking, switch to SoundCloud above, " +
                            "or sign in from Settings.",
                    ) { vm.runSearch() }
                }
            }
            if (results.collections.isNotEmpty()) {
                items(results.collections) { item ->
                    CollectionRow(item) {
                        vm.loadCollection(item)
                        vm.navigate(Screen.CollectionDetail(item))
                    }
                }
            }
            itemsIndexed(results.songs) { index, song ->
                SongRow(song, vm, onClick = {
                    PlayerController.playSongs(results.songs, index)
                })
            }
            if (!busy && error == null && results.songs.isEmpty() &&
                results.collections.isEmpty() && query.isBlank() &&
                suggestions.isEmpty()
            ) {
                item {
                    EmptyState(
                        "Type a song or artist name above.\n" +
                            "Example: Arijit Singh, Marte Dam Tak, Nepali song…",
                    )
                }
            }
            if (!busy && error == null && results.songs.isEmpty() &&
                results.collections.isEmpty() && query.isNotBlank() &&
                suggestions.isEmpty()
            ) {
                item { EmptyState("No results. Try another spelling or source.") }
            }
            item { Spacer(Modifier.height(110.dp)) }
        }
    }
}

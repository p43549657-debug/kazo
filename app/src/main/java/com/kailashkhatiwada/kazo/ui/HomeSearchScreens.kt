package com.kailashkhatiwada.kazo.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kailashkhatiwada.kazo.data.SearchKind
import com.kailashkhatiwada.kazo.data.Song
import com.kailashkhatiwada.kazo.player.PlayerController

@Composable
fun HomeScreen(vm: AppViewModel) {
    val history by vm.history.collectAsState()
    val trending by vm.trending.collectAsState()
    val homeError by vm.homeError.collectAsState()
    val liked by vm.liked.collectAsState()
    val busy by vm.busy.collectAsState()

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    "Kazo 🎵",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Free music, no ads. Every language.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                QuickAction("❤ Liked", liked.size) { vm.navigate(Screen.Liked) }
                Spacer(Modifier.width(10.dp))
                QuickAction("⬇ Downloads", null) { vm.navigate(Screen.Downloads) }
                Spacer(Modifier.width(10.dp))
                QuickAction("✨ AI finder", null) { vm.navigate(Screen.AiFinder) }
                Spacer(Modifier.width(10.dp))
                QuickAction("🎲 Smart shuffle", null) {
                    val pool = (liked + history + trending).distinctBy { it.id }
                    if (pool.isEmpty()) vm.showMessage("Play some songs first")
                    else vm.playSmartShuffle(pool)
                }
            }
        }

        if (history.isNotEmpty()) {
            item { SectionTitle("Recently played", "History") { vm.navigate(Screen.History) } }
            item {
                LazyRow(modifier = Modifier.padding(horizontal = 8.dp)) {
                    items(history.take(15)) { song ->
                        SongCard(song) {
                            PlayerController.playSongs(history, history.indexOf(song))
                        }
                    }
                }
            }
        }

        if (liked.isNotEmpty()) {
            item { SectionTitle("Your liked songs", "See all") { vm.navigate(Screen.Liked) } }
            items(liked.take(5)) { song ->
                SongRow(song, vm, onClick = {
                    PlayerController.playSongs(liked, liked.indexOf(song))
                })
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
        if (busy && trending.isEmpty()) {
            item { EmptyState("Loading trending music…") }
        }
        if (homeError != null && trending.isEmpty()) {
            item {
                ErrorCard(
                    "Could not load trending: $homeError\n" +
                        "You can still search, or try SoundCloud in Search.",
                ) { vm.loadHome() }
            }
        }
        itemsIndexed(trending) { index, song ->
            SongRow(song, vm, onClick = { PlayerController.playSongs(trending, index) })
        }
        item { Spacer(Modifier.height(90.dp)) }
    }
}

@Composable
private fun QuickAction(label: String, count: Int?, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            if (count != null) {
                Text(
                    "$count songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun SongCard(song: Song, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .width(140.dp)
            .padding(6.dp),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(modifier = Modifier.clip(RoundedCornerShape(10.dp))) {
                CoverArt(song.thumbnail, size = 120, corner = 10)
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
        OutlinedTextField(
            value = query,
            onValueChange = { vm.onQueryChange(it) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            placeholder = { Text("Search songs, artists, albums…") },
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
        Spacer(Modifier.height(8.dp))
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

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            if (suggestions.isNotEmpty()) {
                items(suggestions) { suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        TextButton(onClick = { vm.runSearch(suggestion) }) {
                            Text(suggestion, color = MaterialTheme.colorScheme.onSurface)
                        }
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
                results.collections.isEmpty() && query.isNotBlank() &&
                suggestions.isEmpty()
            ) {
                item { EmptyState("No results. Try another spelling or source.") }
            }
            item { Spacer(Modifier.height(90.dp)) }
        }
    }
}

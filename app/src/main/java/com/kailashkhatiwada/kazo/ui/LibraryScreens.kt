package com.kailashkhatiwada.kazo.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kailashkhatiwada.kazo.data.CollectionItem
import com.kailashkhatiwada.kazo.data.LibraryRepo
import com.kailashkhatiwada.kazo.data.Song
import com.kailashkhatiwada.kazo.player.PlayerController

/** Menu 3 — Library: Downloads, Liked songs, Playlists (+ more below). */
@Composable
fun LibraryScreen(vm: AppViewModel) {
    val liked by vm.liked.collectAsState()
    val downloads by vm.downloads.collectAsState()
    val playlists by vm.playlists.collectAsState()
    val history by vm.history.collectAsState()
    val settings by vm.settings.collectAsState()
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Text(
                "Library",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 8.dp),
            )
        }
        item {
            LibraryEntry(
                Icons.Filled.CloudDownload, "Downloads",
                "${downloads.size} songs offline" +
                    if (settings.downloadFolderName.isNotBlank()) {
                        " • cloud: ${settings.downloadFolderName}"
                    } else {
                        " • on this phone"
                    },
            ) { vm.navigate(Screen.Downloads) }
        }
        item {
            LibraryEntry(Icons.Filled.Favorite, "Liked songs", "${liked.size} songs") {
                vm.navigate(Screen.Liked)
            }
        }
        item { SectionTitle("Playlists") }
        item {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Button(onClick = { creating = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Create playlist")
                }
            }
        }
        if (playlists.isEmpty()) {
            item {
                Text(
                    "No playlists yet. Create one, then add songs with ⋮ → Add to playlist.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
        items(playlists) { playlist ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        vm.navigate(Screen.PlaylistDetail(playlist.id, playlist.name))
                    }
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.QueueMusic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { vm.deletePlaylist(playlist.id) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete playlist")
                }
            }
        }
        item { Spacer(Modifier.height(18.dp)) }
        item { SectionTitle("More") }
        item {
            LibraryEntry(Icons.Filled.History, "History", "${history.size} recently played") {
                vm.navigate(Screen.History)
            }
        }
        item {
            LibraryEntry(Icons.Filled.Folder, "Local files", "Music stored on this phone") {
                vm.navigate(Screen.LocalFiles)
            }
        }
        item {
            LibraryEntry(Icons.Filled.AutoAwesome, "AI song finder", "Describe a mood, get songs") {
                vm.navigate(Screen.AiFinder)
            }
        }
        item {
            LibraryEntry(Icons.Filled.FileUpload, "Import playlist", "YouTube Music / Spotify link") {
                vm.navigate(Screen.Import)
            }
        }
        item {
            LibraryEntry(Icons.Filled.BarChart, "Listening stats", "Only on this phone, no tracking") {
                vm.navigate(Screen.Stats)
            }
        }
        item { Spacer(Modifier.height(110.dp)) }
    }

    if (creating) {
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("New playlist") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.createPlaylist(newName)
                    newName = ""
                    creating = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { creating = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun LibraryEntry(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(18.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SongListScreen(
    vm: AppViewModel,
    title: String,
    songs: List<Song>,
    emptyText: String,
    headerActions: (@Composable () -> Unit)? = null,
    rowTrailing: (@Composable (Song) -> Unit)? = null,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SectionTitle(title)
        if (songs.isNotEmpty()) {
            Row(modifier = Modifier.padding(horizontal = 16.dp)) {
                Button(onClick = { PlayerController.playSongs(songs, 0) }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Play all")
                }
                Spacer(Modifier.width(10.dp))
                OutlinedButton(onClick = { vm.playSmartShuffle(songs) }) {
                    Icon(Icons.Filled.Shuffle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Smart shuffle")
                }
            }
            headerActions?.invoke()
        }
        if (songs.isEmpty()) {
            EmptyState(emptyText)
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(songs) { index, song ->
                    SongRow(
                        song = song,
                        vm = vm,
                        onClick = { PlayerController.playSongs(songs, index) },
                        trailing = rowTrailing?.let { { it(song) } },
                    )
                }
                item { Spacer(Modifier.height(90.dp)) }
            }
        }
    }
}

@Composable
fun LikedScreen(vm: AppViewModel) {
    val liked by vm.liked.collectAsState()
    SongListScreen(
        vm, "Liked songs ❤", liked,
        "No liked songs yet. Tap ⋮ on any song and choose Like.",
    )
}

@Composable
fun HistoryScreen(vm: AppViewModel) {
    val history by vm.history.collectAsState()
    SongListScreen(
        vm, "History", history, "Songs you play will appear here.",
        headerActions = {
            Row(modifier = Modifier.padding(horizontal = 16.dp)) {
                TextButton(onClick = { vm.clearHistory() }) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Clear history")
                }
            }
        },
        rowTrailing = { song ->
            IconButton(onClick = { vm.removeHistory(song) }) {
                Icon(Icons.Filled.Delete, contentDescription = "Remove from history")
            }
        },
    )
}

@Composable
fun DownloadsScreen(vm: AppViewModel) {
    val downloads by vm.downloads.collectAsState()
    val entities by vm.downloadEntities.collectAsState()
    val progress by vm.downloadProgress.collectAsState()
    val settings by vm.settings.collectAsState()
    val active = progress.values.filter { !it.done && it.error == null }
    val totalMb = entities.sumOf { it.sizeBytes } / (1024.0 * 1024.0)

    Column(modifier = Modifier.fillMaxSize()) {
        SectionTitle("Downloads ⬇")
        Text(
            "Offline library • ${downloads.size} songs • %.1f MB".format(totalMb) +
                if (settings.downloadFolderName.isNotBlank()) {
                    "\n☁ Cloud folder: ${settings.downloadFolderName}"
                } else {
                    "\nStored on this phone. Pick a cloud folder in " +
                        "Settings > Download settings."
                },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        if (active.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            active.forEach { p ->
                Text(
                    "Downloading \"${p.title}\" — ${if (p.percent >= 0) "${p.percent}%" else "…"}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
            }
        }
        if (downloads.isEmpty()) {
            EmptyState("No downloads yet. Tap ⋮ on a song and choose Download.")
        } else {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Button(onClick = { PlayerController.playSongs(downloads, 0) }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Play offline")
                }
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(downloads) { index, song ->
                    SongRow(
                        song = song,
                        vm = vm,
                        onClick = { PlayerController.playSongs(downloads, index) },
                        trailing = {
                            IconButton(onClick = { vm.deleteDownload(song) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete download")
                            }
                        },
                    )
                }
                item { Spacer(Modifier.height(90.dp)) }
            }
        }
    }
}

@Composable
fun LocalFilesScreen(vm: AppViewModel) {
    val songs by vm.localSongs.collectAsState()
    var duplicatesShown by remember { mutableStateOf(false) }
    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) vm.loadLocalSongs()
        else vm.showMessage("Permission needed to see music on your phone")
    }
    LaunchedEffect(Unit) { launcher.launch(permission) }

    Column(modifier = Modifier.fillMaxSize()) {
        SectionTitle("Local files 📁")
        if (songs.isNotEmpty()) {
            Row(modifier = Modifier.padding(horizontal = 16.dp)) {
                Button(onClick = { PlayerController.playSongs(songs, 0) }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Play all")
                }
                Spacer(Modifier.width(10.dp))
                OutlinedButton(onClick = { duplicatesShown = !duplicatesShown }) {
                    Text("Duplicate cleaner")
                }
            }
        }
        if (duplicatesShown) {
            val dupes = remember(songs) { LibraryRepo.findDuplicates(songs) }
            if (dupes.isEmpty()) {
                EmptyState("No duplicates found 🎉")
            } else {
                Text(
                    "Found ${dupes.size} duplicate groups:",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp),
                )
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(dupes) { group ->
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            Text(
                                "\"${group.first().title}\" × ${group.size}",
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "Kazo only shows duplicates; delete extra copies in your " +
                                    "file manager so nothing is removed by accident.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    item { Spacer(Modifier.height(90.dp)) }
                }
            }
        } else if (songs.isEmpty()) {
            EmptyState("No music files found on this phone (or permission not given).")
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(songs) { index, song ->
                    SongRow(song, vm, onClick = {
                        PlayerController.playSongs(songs, index)
                    })
                }
                item { Spacer(Modifier.height(90.dp)) }
            }
        }
    }
}

@Composable
fun PlaylistsScreen(vm: AppViewModel) {
    val playlists by vm.playlists.collectAsState()
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        SectionTitle("Playlists")
        Row(modifier = Modifier.padding(horizontal = 16.dp)) {
            Button(onClick = { creating = true }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("New playlist")
            }
        }
        if (playlists.isEmpty()) {
            EmptyState("No playlists yet. Create one, then add songs with ⋮ → Add to playlist.")
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(playlists) { playlist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                vm.navigate(Screen.PlaylistDetail(playlist.id, playlist.name))
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(
                            playlist.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { vm.deletePlaylist(playlist.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete playlist")
                        }
                    }
                }
                item { Spacer(Modifier.height(90.dp)) }
            }
        }
    }

    if (creating) {
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("New playlist") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.createPlaylist(newName)
                    newName = ""
                    creating = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { creating = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun PlaylistDetailScreen(vm: AppViewModel, id: Long, name: String) {
    val tracks by vm.playlistTracks(id).collectAsState(initial = emptyList())
    var renaming by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf(name) }
    var title by remember { mutableStateOf(name) }

    Column(modifier = Modifier.fillMaxSize()) {
        SectionTitle(title, "Rename") { renaming = true }
        if (tracks.isNotEmpty()) {
            Row(modifier = Modifier.padding(horizontal = 16.dp)) {
                Button(onClick = { PlayerController.playSongs(tracks, 0) }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Play all")
                }
                Spacer(Modifier.width(10.dp))
                OutlinedButton(onClick = { vm.playSmartShuffle(tracks) }) {
                    Icon(Icons.Filled.Shuffle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Smart shuffle")
                }
            }
        }
        if (tracks.isEmpty()) {
            EmptyState("This playlist is empty. Add songs with ⋮ → Add to playlist.")
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(tracks) { index, song ->
                    SongRow(
                        song = song,
                        vm = vm,
                        onClick = { PlayerController.playSongs(tracks, index) },
                        trailing = {
                            IconButton(onClick = { vm.removeFromPlaylist(id, song) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove")
                            }
                        },
                    )
                }
                item { Spacer(Modifier.height(90.dp)) }
            }
        }
    }

    if (renaming) {
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Rename playlist") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.renamePlaylist(id, newName)
                    title = newName
                    renaming = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renaming = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun CollectionDetailScreen(vm: AppViewModel, item: CollectionItem) {
    val tracks by vm.collectionTracks.collectAsState()
    val error by vm.collectionError.collectAsState()
    val busy by vm.busy.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverArt(item.thumbnail, size = 84, corner = 12)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    item.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    listOf(item.kind.replaceFirstChar { it.uppercase() }, item.subtitle)
                        .filter { it.isNotBlank() }.joinToString(" • "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (tracks.isNotEmpty()) {
            Row(modifier = Modifier.padding(horizontal = 16.dp)) {
                Button(onClick = { PlayerController.playSongs(tracks, 0) }) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Play all")
                }
                Spacer(Modifier.width(10.dp))
                OutlinedButton(onClick = {
                    vm.createPlaylist(item.title) { pid ->
                        tracks.forEach { vm.addToPlaylist(pid, it) }
                        vm.showMessage("Saved as playlist \"${item.title}\"")
                    }
                }) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Save playlist")
                }
            }
        }
        when {
            busy && tracks.isEmpty() -> EmptyState("Loading songs…")
            error != null -> ErrorCard(error!!) { vm.loadCollection(item) }
            tracks.isEmpty() -> EmptyState("No songs found here.")
            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(tracks) { index, song ->
                    SongRow(song, vm, onClick = {
                        PlayerController.playSongs(tracks, index)
                    })
                }
                item { Spacer(Modifier.height(90.dp)) }
            }
        }
    }
}

@Composable
fun StatsScreen(vm: AppViewModel) {
    val top by vm.topStats.collectAsState()
    val totalPlays by vm.totalPlays.collectAsState()
    val totalMs by vm.totalListenedMs.collectAsState()
    val hours = totalMs / 3_600_000.0

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { SectionTitle("Listening stats 📊") }
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    "Total plays: $totalPlays",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "Time listened: %.1f hours".format(hours),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "These stats never leave your phone. No tracking, no analytics.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { vm.clearStats() }) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Clear stats")
                }
            }
        }
        item { SectionTitle("Most played") }
        if (top.isEmpty()) {
            item { EmptyState("Play some songs and your top tracks will appear here.") }
        }
        itemsIndexed(top) { index, stat ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${index + 1}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.width(36.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(stat.title, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stat.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("${stat.playCount} plays", style = MaterialTheme.typography.bodyMedium)
            }
        }
        item { Spacer(Modifier.height(90.dp)) }
    }
}

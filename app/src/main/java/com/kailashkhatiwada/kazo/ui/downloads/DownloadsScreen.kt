package com.kailashkhatiwada.kazo.ui.downloads

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kailashkhatiwada.kazo.data.db.DownloadEntity
import com.kailashkhatiwada.kazo.model.MusicItem
import com.kailashkhatiwada.kazo.service.CloudDownloads
import com.kailashkhatiwada.kazo.service.CloudSong
import com.kailashkhatiwada.kazo.viewmodel.MusicPlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/** One row in the unified Downloads list: phone, cloud, or both. */
private data class DownloadRow(
    val key: String,
    val entity: DownloadEntity,
    val badge: String,
    val track: MusicItem,
    val phoneFile: File?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    viewModel: MusicPlayerViewModel,
    onBack: () -> Unit,
    onNavigateToPlayer: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val activeDownloads by viewModel.dbActiveDownloads.collectAsState()
    val completedDownloads by viewModel.dbCompletedDownloads.collectAsState()
    val failedDownloads by viewModel.dbFailedDownloads.collectAsState()
    val cloudFolderUri by viewModel.settingsDataStore.cloudDownloadFolderUri.collectAsState(initial = null)
    val cloudFolderName by viewModel.settingsDataStore.cloudDownloadFolderName.collectAsState(initial = null)

    var cloudSongs by remember { mutableStateOf<List<CloudSong>>(emptyList()) }
    var backupAvailable by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(cloudFolderUri, completedDownloads.size, refreshKey) {
        val treeUri = cloudFolderUri?.let { Uri.parse(it) }
        if (treeUri == null) {
            cloudSongs = emptyList()
            backupAvailable = false
        } else {
            withContext(Dispatchers.IO) {
                cloudSongs = CloudDownloads.listCloudSongs(context, treeUri)
                backupAvailable = CloudDownloads.hasBackup(context, treeUri)
            }
        }
    }

    val cloudFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val name = runCatching {
                DocumentsContract.getTreeDocumentId(uri).substringAfterLast(':').ifBlank { "Cloud folder" }
            }.getOrDefault("Cloud folder")
            scope.launch { viewModel.settingsDataStore.setCloudDownloadFolder(uri.toString(), name) }
            Toast.makeText(context, "Downloads will save to $name — max cloud storage on", Toast.LENGTH_SHORT).show()
        }
    }

    // Unified list: completed phone downloads first (newest first), then
    // cloud-only songs. A song in both places shows once, badge "Phone + Cloud".
    val rows = remember(completedDownloads, cloudSongs) {
        val cloudByTrackId = cloudSongs.filter { it.trackId != null }.associateBy { it.trackId }
        val cloudByName = cloudSongs.associateBy { it.name }
        val matchedCloudUris = mutableSetOf<String>()
        val phoneRows = completedDownloads.map { download ->
            val phoneFile = download.filePath
                ?.takeUnless { it.startsWith("content://") }
                ?.let { File(it) }?.takeIf { it.exists() }
            val cloud = cloudByTrackId[download.trackId]
                ?: phoneFile?.let { cloudByName[it.name] }
                ?: download.filePath?.let { path -> cloudSongs.firstOrNull { it.uri == path } }
            if (cloud != null) matchedCloudUris += cloud.uri
            val badge = when {
                phoneFile != null && cloud != null -> "Phone + Cloud"
                phoneFile != null -> "Phone"
                else -> "Cloud"
            }
            val track = download.toMusicItem().let { item ->
                if (phoneFile == null && cloud != null) item.copy(localPath = cloud.uri) else item
            }
            DownloadRow("dl-${download.trackId}", download, badge, track, phoneFile)
        }
        val cloudOnlyRows = cloudSongs
            .filter { it.uri !in matchedCloudUris }
            .map { song ->
                val entity = DownloadEntity(
                    trackId = song.trackId ?: "cloud-${song.uri.hashCode()}",
                    title = song.title,
                    artist = "Cloud folder",
                    thumbnailUrl = "",
                    audioUrl = "",
                    videoUrl = song.trackId ?: "",
                    duration = 0L,
                    filePath = song.uri,
                    status = DownloadEntity.STATUS_COMPLETED,
                    fileSize = song.size
                )
                val track = MusicItem(
                    id = entity.trackId,
                    title = song.title,
                    artist = "Cloud folder",
                    duration = 0L,
                    thumbnailUrl = "",
                    audioUrl = "",
                    videoUrl = song.trackId ?: "",
                    localPath = song.uri
                )
                DownloadRow("cloud-${song.uri}", entity, "Cloud", track, null)
            }
        phoneRows + cloudOnlyRows
    }

    val phoneBytes = remember(rows) { rows.sumOf { it.phoneFile?.length() ?: 0L } }
    val cloudBytes = remember(cloudSongs) { cloudSongs.sumOf { it.size } }
    val hasPhoneCopies = rows.any { it.phoneFile != null }

    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var showFreeAllDialog by remember { mutableStateOf(false) }

    fun playFrom(index: Int) {
        if (rows.isEmpty()) return
        viewModel.playPlaylist(rows.map { it.track }, startIndex = index.coerceIn(0, rows.lastIndex))
        onNavigateToPlayer()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Downloads", fontWeight = FontWeight.Bold) },
                actions = {
                    if (completedDownloads.isNotEmpty()) {
                        IconButton(onClick = { showDeleteAllDialog = true }) {
                            Icon(Icons.Default.DeleteSweep, "Delete all")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            // Storage header: counts + phone size + cloud folder.
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CloudDone, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${rows.size} songs",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "On phone: ${Formatter.formatFileSize(context, phoneBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (cloudFolderName != null) {
                            Text(
                                "Cloud folder: $cloudFolderName · ${cloudSongs.size} songs · " +
                                    Formatter.formatFileSize(context, cloudBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Cloud storage = your Google Drive size — as big as your Drive. " +
                                    "Cloud songs play right here in the app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // One-tap cloud setup when no folder is chosen yet.
            if (cloudFolderUri == null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Max cloud storage for downloads",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Pick a Google Drive folder once. Every download saves there too, " +
                                    "so your Downloads storage is as big as your Drive — and cloud " +
                                    "songs play directly in Kazo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { cloudFolderLauncher.launch(null) }) {
                                Icon(Icons.Default.CloudUpload, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Choose cloud folder")
                            }
                        }
                    }
                }
            }

            // Restore library backup found in the cloud folder.
            if (backupAvailable) {
                item {
                    OutlinedButton(
                        onClick = {
                            if (busy) return@OutlinedButton
                            busy = true
                            scope.launch {
                                val message = withContext(Dispatchers.IO) {
                                    restoreBackup(context, viewModel, cloudFolderUri)
                                }
                                busy = false
                                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.CloudDownload, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (busy) "Restoring…" else "Restore library backup from cloud")
                    }
                }
            }

            if (activeDownloads.isNotEmpty()) {
                item { SectionTitle("Downloading", activeDownloads.size, Icons.Default.Download) }
                items(activeDownloads, key = { "active-${it.trackId}" }) { download ->
                    ActiveDownloadItem(download, onCancel = { viewModel.cancelDownload(download.trackId) })
                }
            }

            if (failedDownloads.isNotEmpty()) {
                item { SectionTitle("Failed", failedDownloads.size, Icons.Default.ErrorOutline) }
                items(failedDownloads, key = { "failed-${it.trackId}" }) { download ->
                    FailedDownloadItem(
                        download,
                        onRetry = { viewModel.retryDownload(download.trackId) },
                        onDelete = { viewModel.deleteDownloadedFile(download.trackId) }
                    )
                }
            }

            if (rows.isNotEmpty()) {
                item { SectionTitle("Downloaded", rows.size, Icons.Default.CheckCircle) }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(onClick = { playFrom(0) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.PlayArrow, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Play All")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.playPlaylist(rows.map { it.track }.shuffled(), startIndex = 0)
                                onNavigateToPlayer()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Shuffle, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Shuffle")
                        }
                    }
                    if (cloudFolderUri != null && hasPhoneCopies) {
                        OutlinedButton(
                            onClick = { showFreeAllDialog = true },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.CloudDone, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Free phone space (keep cloud)")
                        }
                    }
                }
                items(rows, key = { it.key }) { row ->
                    CompletedDownloadItem(
                        download = row.entity,
                        badge = row.badge,
                        onPlay = { playFrom(rows.indexOf(row)) },
                        onDelete = {
                            if (row.key.startsWith("dl-")) {
                                viewModel.deleteDownloadedFile(row.entity.trackId)
                            } else {
                                Toast.makeText(
                                    context,
                                    "Cloud song — delete it from your Drive folder",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onSetAsRingtone = { viewModel.downloadForRingtone(row.track) },
                        onShowMoreOptions = {
                            Toast.makeText(context, row.entity.title, Toast.LENGTH_SHORT).show()
                        },
                        onFreePhoneSpace = if (row.phoneFile != null && cloudFolderUri != null) {
                            {
                                scope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        viewModel.freePhoneSpace(row.entity.trackId)
                                    }
                                    refreshKey++
                                    Toast.makeText(
                                        context,
                                        if (ok) "Phone copy removed — song stays in cloud"
                                        else "Cloud copy not verified yet — phone copy kept",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        } else null
                    )
                }
            }

            if (activeDownloads.isEmpty() && rows.isEmpty() && failedDownloads.isEmpty()) {
                item { EmptyDownloadsState() }
            }
        }
    }

    if (showFreeAllDialog) {
        AlertDialog(
            onDismissRequest = { showFreeAllDialog = false },
            title = { Text("Free phone space?") },
            text = {
                Text(
                    "Phone copies are removed only for songs whose cloud copy is verified. " +
                        "Songs stay in your cloud folder and keep playing in Kazo."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showFreeAllDialog = false
                    scope.launch {
                        val count = withContext(Dispatchers.IO) { viewModel.freeAllPhoneSpace() }
                        refreshKey++
                        Toast.makeText(
                            context,
                            "$count songs now cloud-only — phone space freed",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }) { Text("Free space") }
            },
            dismissButton = {
                TextButton(onClick = { showFreeAllDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text("Delete All Downloads") },
            text = { Text("This deletes phone downloads. Songs in your cloud folder stay safe.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteAllDownloads()
                        showDeleteAllDialog = false
                        refreshKey++
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Restore from kazo-backup.json: liked songs are re-liked (only missing
 * ones) and downloaded songs become a "Restored Downloads" playlist.
 * Playlists in the backup only carry name/count, so they cannot be rebuilt.
 */
private fun restoreBackup(
    context: android.content.Context,
    viewModel: MusicPlayerViewModel,
    cloudFolderUri: String?
): String {
    val treeUri = cloudFolderUri?.let { Uri.parse(it) } ?: return "No cloud folder chosen"
    val json = CloudDownloads.readBackupJson(context, treeUri)
        ?: return "No backup found in cloud folder"
    return runCatching {
        val root = JSONObject(json)
        fun songs(key: String): List<MusicItem> {
            val array = root.optJSONArray(key) ?: return emptyList()
            return (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                MusicItem(
                    id = id,
                    title = obj.optString("title", "Unknown"),
                    artist = obj.optString("artist", ""),
                    duration = obj.optLong("durationMs", 0L),
                    thumbnailUrl = "",
                    audioUrl = "",
                    videoUrl = id
                )
            }
        }
        val liked = songs("likedSongs")
        val alreadyLiked = viewModel.favoriteTracks.value.map { it.id }.toSet()
        val toLike = liked.filter { it.id !in alreadyLiked }
        toLike.forEach { viewModel.toggleFavorite(it) }
        val downloaded = songs("downloadedSongs")
        if (downloaded.isNotEmpty()) {
            viewModel.createPlaylistWithTracks("Restored Downloads", downloaded)
        }
        "Restored ${toLike.size} liked songs" +
            if (downloaded.isNotEmpty()) " + ${downloaded.size} downloads as playlist" else ""
    }.getOrDefault("Backup file could not be read")
}

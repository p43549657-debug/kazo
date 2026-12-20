package com.kailashkhatiwada.kazo.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.TimeUnit

data class DownloadProgress(
    val songId: String,
    val title: String,
    val percent: Int, // -1 = unknown size
    val done: Boolean = false,
    val error: String? = null,
)

/** Downloads audio for offline playback. If the user picked a cloud
 *  folder (Settings > Download settings, e.g. a Google Drive folder via
 *  the system picker), files are written there and the document URI is
 *  stored in the DB; otherwise app-private storage is used. */
object DownloadManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val jobs = mutableMapOf<String, Job>()

    private val _progress = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val progress: StateFlow<Map<String, DownloadProgress>> = _progress

    fun isDownloading(songId: String) = jobs[songId]?.isActive == true

    fun download(context: Context, song: Song, quality: AudioQuality) {
        if (isDownloading(song.id)) return
        val appContext = context.applicationContext
        jobs[song.id] = scope.launch {
            setProgress(DownloadProgress(song.id, song.title, 0))
            try {
                val dao = KazoDatabase.get(appContext).dao()
                if (dao.downloadById(song.id) != null) {
                    setProgress(DownloadProgress(song.id, song.title, 100, done = true))
                    return@launch
                }
                val candidate = if (song.isLocal &&
                    song.localPath?.startsWith("http") == true
                ) {
                    StreamCandidate(song.localPath, "", "Direct link", verified = true)
                } else {
                    ExtractorRepo.resolveCandidates(song, quality).first()
                }
                val streamUrl = candidate.url
                val settings = SettingsStore(appContext).settings.first()
                val cloudTree = settings.downloadFolderUri.takeIf { it.isNotBlank() }
                // Send the User-Agent of the client that minted the URL;
                // googlevideo rejects mismatched agents with HTTP 403.
                val request = Request.Builder().url(streamUrl)
                    .header(
                        "User-Agent",
                        candidate.userAgent.ifBlank {
                            InnerTubeResolver.userAgentForStreamUrl(streamUrl)
                        },
                    )
                    .build()
                var storedPath = ""
                var storedSize = 0L
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("Download failed: HTTP ${resp.code}")
                    val body = resp.body ?: throw IOException("Download failed: empty response")
                    val total = body.contentLength()
                    val output: OutputStream
                    var tmpFile: File? = null
                    var outFile: File? = null
                    if (cloudTree != null) {
                        val treeUri = Uri.parse(cloudTree)
                        val hasPermission = appContext.contentResolver
                            .persistedUriPermissions.any {
                                it.uri == treeUri &&
                                    (it.isWritePermission || it.isReadPermission)
                            }
                        if (!hasPermission) {
                            throw IOException(
                                "Cloud download folder permission was lost. " +
                                    "Open Settings > Download settings and choose the " +
                                    "folder again, then retry the download.",
                            )
                        }
                        val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
                        val parentUri = DocumentsContract.buildDocumentUriUsingTree(
                            treeUri, parentDocId,
                        )
                        val displayName = (song.title + " - " + song.artist)
                            .replace(Regex("[^A-Za-z0-9 _-]"), "").trim()
                            .ifBlank { "Kazo song" } + " [" +
                            song.id.hashCode().toUInt().toString(16) + "].m4a"
                        val docUri = DocumentsContract.createDocument(
                            appContext.contentResolver, parentUri, "audio/mp4", displayName,
                        ) ?: throw IOException(
                            "Could not create the file in your cloud folder. " +
                                "Check the folder in Settings > Download settings.",
                        )
                        storedPath = docUri.toString()
                        output = appContext.contentResolver.openOutputStream(docUri)
                            ?: throw IOException("Could not open the cloud file for writing.")
                    } else {
                        val safeName = song.id.hashCode().toUInt().toString(16) + ".audio"
                        outFile = File(LibraryRepo.downloadsDir(appContext), safeName)
                        tmpFile = File(outFile.parentFile, "$safeName.part")
                        output = tmpFile.outputStream()
                    }
                    body.byteStream().use { input ->
                        output.use { out ->
                            val buffer = ByteArray(64 * 1024)
                            var readTotal = 0L
                            var lastPercent = -1
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                out.write(buffer, 0, read)
                                readTotal += read
                                val percent =
                                    if (total > 0) (readTotal * 100 / total).toInt() else -1
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    setProgress(
                                        DownloadProgress(song.id, song.title, percent),
                                    )
                                }
                            }
                            storedSize = readTotal
                        }
                    }
                    if (tmpFile != null && outFile != null) {
                        if (!tmpFile.renameTo(outFile)) {
                            tmpFile.copyTo(outFile, overwrite = true)
                            tmpFile.delete()
                        }
                        storedPath = outFile.absolutePath
                        storedSize = outFile.length()
                    }
                }
                dao.insertDownload(
                    DownloadEntity(
                        songId = song.id, title = song.title, artist = song.artist,
                        durationSec = song.durationSec, thumbnail = song.thumbnail,
                        source = song.source, filePath = storedPath,
                        sizeBytes = storedSize,
                    ),
                )
                setProgress(DownloadProgress(song.id, song.title, 100, done = true))
            } catch (e: Exception) {
                setProgress(
                    DownloadProgress(song.id, song.title, 0, error = e.message ?: e.toString()),
                )
            }
        }
    }

    fun cancel(songId: String) {
        jobs[songId]?.cancel()
        _progress.update { it - songId }
    }

    suspend fun delete(context: Context, songId: String) = withContext(Dispatchers.IO) {
        val dao = KazoDatabase.get(context).dao()
        dao.downloadById(songId)?.let { dl ->
            runCatching {
                if (dl.filePath.startsWith("content://")) {
                    DocumentsContract.deleteDocument(
                        context.contentResolver, Uri.parse(dl.filePath),
                    )
                } else {
                    File(dl.filePath).delete()
                }
            }
        }
        dao.deleteDownload(songId)
        _progress.update { it - songId }
    }

    private fun setProgress(p: DownloadProgress) {
        _progress.update { it + (p.songId to p) }
    }
}

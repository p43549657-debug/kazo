package com.kailashkhatiwada.kazo.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

data class DownloadProgress(
    val songId: String,
    val title: String,
    val percent: Int, // -1 = unknown size
    val done: Boolean = false,
    val error: String? = null,
)

/** Downloads audio files for offline playback into app-private storage. */
object DownloadManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient()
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
                val streamUrl = if (song.isLocal && song.localPath?.startsWith("http") == true) {
                    song.localPath
                } else {
                    ExtractorRepo.resolveAudioUrl(song, quality)
                }
                val safeName = song.id.hashCode().toUInt().toString(16) + ".audio"
                val outFile = File(LibraryRepo.downloadsDir(appContext), safeName)
                val tmpFile = File(outFile.parentFile, "$safeName.part")
                val request = Request.Builder().url(streamUrl)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36")
                    .build()
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("Download failed: HTTP ${resp.code}")
                    val body = resp.body ?: throw IOException("Download failed: empty response")
                    val total = body.contentLength()
                    body.byteStream().use { input ->
                        tmpFile.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var readTotal = 0L
                            var lastPercent = -1
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                readTotal += read
                                val percent = if (total > 0) (readTotal * 100 / total).toInt() else -1
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    setProgress(DownloadProgress(song.id, song.title, percent))
                                }
                            }
                        }
                    }
                }
                if (!tmpFile.renameTo(outFile)) {
                    tmpFile.copyTo(outFile, overwrite = true); tmpFile.delete()
                }
                dao.insertDownload(
                    DownloadEntity(
                        songId = song.id, title = song.title, artist = song.artist,
                        durationSec = song.durationSec, thumbnail = song.thumbnail,
                        source = song.source, filePath = outFile.absolutePath,
                        sizeBytes = outFile.length(),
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
        dao.downloadById(songId)?.let { File(it.filePath).delete() }
        dao.deleteDownload(songId)
        _progress.update { it - songId }
    }

    private fun setProgress(p: DownloadProgress) {
        _progress.update { it + (p.songId to p) }
    }
}

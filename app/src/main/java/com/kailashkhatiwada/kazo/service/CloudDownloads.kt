package com.kailashkhatiwada.kazo.service

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import com.kailashkhatiwada.kazo.data.local.SettingsDataStore
import kotlinx.coroutines.flow.first
import java.io.File

/**
 * Kazo cloud downloads (v2.4.2): the user-chosen SAF folder (usually a
 * Google Drive folder) is the big storage — as big as their Drive.
 * Songs there are listed and played directly in the app through their
 * content:// document URI; the phone copy is optional.
 */
data class CloudSong(
    val name: String,
    val title: String,
    val trackId: String?,
    val uri: String,
    val size: Long,
    val lastModified: Long
)

object CloudDownloads {
    private const val TAG = "CloudDownloads"
    private val AUDIO_EXTENSIONS = setOf("m4a", "mp3", "opus", "ogg", "flac", "webm", "aac", "wav")

    suspend fun folderUri(context: Context): Uri? =
        SettingsDataStore(context).cloudDownloadFolderUri.first()?.let { Uri.parse(it) }

    /** All audio files in the cloud folder, newest first. Empty on any failure. */
    fun listCloudSongs(context: Context, treeUri: Uri): List<CloudSong> = runCatching {
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        val songs = mutableListOf<CloudSong>()
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            ),
            null, null, null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val docId = cursor.getString(0) ?: continue
                val name = cursor.getString(1) ?: continue
                val mime = cursor.getString(2).orEmpty()
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext !in AUDIO_EXTENSIONS && !mime.startsWith("audio/")) continue
                val size = if (cursor.isNull(3)) 0L else cursor.getLong(3)
                val modified = if (cursor.isNull(4)) 0L else cursor.getLong(4)
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                val (title, trackId) = parseFileName(name)
                songs += CloudSong(name, title, trackId, docUri.toString(), size, modified)
            }
        }
        songs.sortedByDescending { it.lastModified }
    }.onFailure { Log.w(TAG, "Listing cloud folder failed", it) }.getOrDefault(emptyList())

    /** "My Song_dQw4w9WgXcQ.m4a" -> ("My Song", "dQw4w9WgXcQ"). */
    fun parseFileName(name: String): Pair<String, String?> {
        val base = name.substringBeforeLast('.')
        val suffix = base.substringAfterLast('_', "")
        val looksLikeId = suffix.length in 8..20 &&
            suffix.all { it.isLetterOrDigit() || it == '-' || it == '_' }
        return if (looksLikeId && base.contains('_')) {
            base.substringBeforeLast('_').replace('_', ' ').trim().ifBlank { base } to suffix
        } else {
            base.replace('_', ' ').trim().ifBlank { name } to null
        }
    }

    /**
     * Make sure [file] is in the cloud folder: skip if same name+size is
     * already there, otherwise copy, verify bytes written, retry once.
     * Returns the cloud document URI, or null if no folder / copy failed.
     */
    suspend fun ensureCloudCopy(context: Context, file: File): String? {
        repeat(2) { attempt ->
            val result = runCatching {
                val treeUri = folderUri(context) ?: return@runCatching null
                val existing = listCloudSongs(context, treeUri)
                    .firstOrNull { it.name == file.name && it.size == file.length() }
                if (existing != null) return@runCatching existing.uri
                val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
                val mime = when (file.extension.lowercase()) {
                    "m4a", "aac" -> "audio/mp4"
                    "mp3" -> "audio/mpeg"
                    "opus", "ogg" -> "audio/ogg"
                    "flac" -> "audio/flac"
                    "webm" -> "audio/webm"
                    "wav" -> "audio/wav"
                    else -> "audio/*"
                }
                val docUri = DocumentsContract.createDocument(
                    context.contentResolver, parentDocUri, mime, file.name
                ) ?: return@runCatching null
                var written = 0L
                context.contentResolver.openOutputStream(docUri)?.use { out ->
                    file.inputStream().use { input -> written = input.copyTo(out) }
                }
                if (written == file.length()) docUri.toString() else null
            }.onFailure { Log.w(TAG, "Cloud copy attempt ${attempt + 1} failed", it) }
                .getOrNull()
            if (result != null) return result
            if (folderUri(context) == null) return null
        }
        return null
    }

    /** Text of the newest kazo-backup.json in the cloud folder, if any. */
    fun readBackupJson(context: Context, treeUri: Uri): String? = runCatching {
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        var bestUri: Uri? = null
        var bestModified = -1L
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            ),
            null, null, null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val docId = cursor.getString(0) ?: continue
                val name = cursor.getString(1).orEmpty()
                if (!name.startsWith("kazo-backup") || !name.endsWith(".json")) continue
                val modified = if (cursor.isNull(2)) 0L else cursor.getLong(2)
                if (modified >= bestModified) {
                    bestModified = modified
                    bestUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                }
            }
        }
        bestUri?.let { uri ->
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }
    }.onFailure { Log.w(TAG, "Reading cloud backup failed", it) }.getOrNull()

    fun hasBackup(context: Context, treeUri: Uri): Boolean = readBackupJson(context, treeUri) != null
}

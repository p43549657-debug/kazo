package com.kailashkhatiwada.kazo.data

import android.content.ContentUris
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object LibraryRepo {

    /** Scan music stored on the phone via MediaStore. */
    suspend fun localSongs(context: Context): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        context.contentResolver.query(
            collection, projection, selection, null,
            "${MediaStore.Audio.Media.TITLE} ASC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(collection, id)
                val albumId = cursor.getLong(albumCol)
                songs += Song(
                    id = uri.toString(),
                    title = cursor.getString(titleCol) ?: "Unknown",
                    artist = cursor.getString(artistCol) ?: "",
                    durationSec = cursor.getLong(durCol) / 1000,
                    thumbnail = "content://media/external/audio/albumart/$albumId",
                    source = Song.SOURCE_LOCAL,
                    localPath = uri.toString(),
                )
            }
        }
        songs
    }

    fun isOnWifi(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    /** Find duplicate songs (same normalized title+artist) in a list. */
    fun findDuplicates(songs: List<Song>): List<List<Song>> {
        fun key(s: Song) = (s.title.lowercase().trim() + "|" + s.artist.lowercase().trim())
            .replace(Regex("[^a-z0-9| ]"), "")
        return songs.groupBy(::key).values.filter { it.size > 1 }
    }

    // ---- Cloud backup / restore (JSON via Storage Access Framework) ----
    // The user picks the destination in the system file picker, which can be
    // Google Drive, another cloud app, or local storage. No OAuth client or
    // account access is needed, and no secrets are included in the backup.

    suspend fun exportBackupJson(context: Context): String = withContext(Dispatchers.IO) {
        val dao = KazoDatabase.get(context).dao()
        val root = JSONObject()
        root.put("app", "Kazo")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val playlists = JSONArray()
        val tracksByPlaylist = dao.allPlaylistTracks().groupBy { it.playlistId }
        for (p in dao.allPlaylists()) {
            val po = JSONObject()
            po.put("name", p.name)
            val arr = JSONArray()
            for (t in tracksByPlaylist[p.id].orEmpty()) arr.put(JSONObject(t.toSong().toJson()))
            po.put("tracks", arr)
            playlists.put(po)
        }
        root.put("playlists", playlists)

        val liked = JSONArray()
        // liked/history read through one-shot queries below
        for (s in likedOnce(context)) liked.put(JSONObject(s.toJson()))
        root.put("liked", liked)

        val downloads = JSONArray()
        for (d in dao.allDownloads()) downloads.put(JSONObject(d.toSong().toJson()))
        root.put("downloadsIndex", downloads)
        root.toString(2)
    }

    private suspend fun likedOnce(context: Context): List<Song> {
        val db = KazoDatabase.get(context)
        return withContext(Dispatchers.IO) {
            db.openHelper.readableDatabase.query("SELECT * FROM liked").use { c ->
                val list = mutableListOf<Song>()
                while (c.moveToNext()) {
                    list += Song(
                        id = c.getString(c.getColumnIndexOrThrow("songId")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        artist = c.getString(c.getColumnIndexOrThrow("artist")),
                        durationSec = c.getLong(c.getColumnIndexOrThrow("durationSec")),
                        thumbnail = c.getString(c.getColumnIndexOrThrow("thumbnail")),
                        source = c.getString(c.getColumnIndexOrThrow("source")),
                        localPath = c.getString(c.getColumnIndexOrThrow("localPath")),
                    )
                }
                list
            }
        }
    }

    /** Import a backup JSON. Returns a human-readable summary. */
    suspend fun importBackupJson(context: Context, json: String): String =
        withContext(Dispatchers.IO) {
            val dao = KazoDatabase.get(context).dao()
            val root = JSONObject(json)
            var playlistCount = 0
            var trackCount = 0
            val playlists = root.optJSONArray("playlists") ?: JSONArray()
            for (i in 0 until playlists.length()) {
                val po = playlists.getJSONObject(i)
                val pid = dao.insertPlaylist(PlaylistEntity(name = po.optString("name", "Imported")))
                playlistCount++
                val tracks = po.optJSONArray("tracks") ?: JSONArray()
                for (j in 0 until tracks.length()) {
                    val song = Song.fromJson(tracks.getJSONObject(j).toString()) ?: continue
                    dao.insertPlaylistTrack(PlaylistTrackEntity.of(pid, song, j))
                    trackCount++
                }
            }
            var likedCount = 0
            val liked = root.optJSONArray("liked") ?: JSONArray()
            for (i in 0 until liked.length()) {
                val song = Song.fromJson(liked.getJSONObject(i).toString()) ?: continue
                dao.insertLiked(LikedEntity.of(song))
                likedCount++
            }
            "Imported $playlistCount playlists ($trackCount songs) and $likedCount liked songs."
        }

    fun downloadsDir(context: Context): File =
        File(context.filesDir, "downloads").apply { mkdirs() }
}

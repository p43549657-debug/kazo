package com.kailashkhatiwada.kazo.data

import org.json.JSONObject

/** A playable track from any source. [id] is the page URL for online tracks,
 *  or the content/file URI string for local/downloaded tracks. */
data class Song(
    val id: String,
    val title: String,
    val artist: String = "",
    val durationSec: Long = -1,
    val thumbnail: String? = null,
    val source: String = SOURCE_YOUTUBE, // youtube | soundcloud | local | download
    val localPath: String? = null,
) {
    val isLocal: Boolean get() = source == SOURCE_LOCAL || source == SOURCE_DOWNLOAD || localPath != null

    fun toJson(): String = JSONObject().apply {
        put("id", id); put("title", title); put("artist", artist)
        put("durationSec", durationSec); put("thumbnail", thumbnail ?: "")
        put("source", source); put("localPath", localPath ?: "")
    }.toString()

    companion object {
        const val SOURCE_YOUTUBE = "youtube"
        const val SOURCE_SOUNDCLOUD = "soundcloud"
        const val SOURCE_LOCAL = "local"
        const val SOURCE_DOWNLOAD = "download"

        fun fromJson(s: String?): Song? {
            if (s.isNullOrBlank()) return null
            return try {
                val o = JSONObject(s)
                Song(
                    id = o.optString("id"),
                    title = o.optString("title", "Unknown"),
                    artist = o.optString("artist"),
                    durationSec = o.optLong("durationSec", -1),
                    thumbnail = o.optString("thumbnail").ifBlank { null },
                    source = o.optString("source", SOURCE_YOUTUBE),
                    localPath = o.optString("localPath").ifBlank { null },
                )
            } catch (e: Exception) { null }
        }
    }
}

enum class SearchKind(val label: String, val youtubeFilter: String?, val soundcloudFilter: String?) {
    SONGS("Songs", "music_songs", "tracks"),
    ARTISTS("Artists", "music_artists", "users"),
    ALBUMS("Albums", "music_albums", "playlists"),
    PLAYLISTS("Playlists", "music_playlists", "playlists"),
    VIDEOS("Videos", "videos", "tracks"),
    ALL("All", "all", "all"),
}

/** A non-track search result (artist / album / playlist). */
data class CollectionItem(
    val id: String,          // page URL
    val title: String,
    val subtitle: String = "",
    val thumbnail: String? = null,
    val kind: String = "playlist", // playlist | artist | album
    val source: String = Song.SOURCE_YOUTUBE,
    val trackCount: Long = -1,
)

fun formatDuration(sec: Long): String {
    if (sec < 0) return "--:--"
    val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatMs(ms: Long): String = formatDuration(if (ms < 0) -1 else ms / 1000)

package com.kailashkhatiwada.kazo.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest

/** Optional power features that use the USER'S OWN keys, stored only on the
 *  phone (see Secrets). Nothing is hard-coded, nothing is tracked. */
object Integrations {
    private val client = OkHttpClient()

    // ---- AI song finder (user's own Gemini API key) ----
    suspend fun geminiSuggest(context: Context, prompt: String): List<String> =
        withContext(Dispatchers.IO) {
            val key = Secrets.get(context, Secrets.GEMINI_KEY)
            if (key.isBlank()) throw IOException("Add your Gemini API key in Settings first.")
            val model = Secrets.get(context, Secrets.GEMINI_MODEL).ifBlank { "gemini-2.0-flash" }
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
            val body = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().apply {
                        put(
                            "text",
                            "Suggest 12 real songs for this request: \"$prompt\". " +
                                "Reply with ONLY one song per line in the format: Song Title - Artist. " +
                                "No numbering, no extra text.",
                        )
                    }))
                }))
            }.toString().toRequestBody("application/json".toMediaType())
            val req = Request.Builder().url(url)
                .header("x-goog-api-key", key)
                .post(body)
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string() ?: ""
                if (!resp.isSuccessful) {
                    throw IOException("Gemini request failed (HTTP ${resp.code}): ${text.take(300)}")
                }
                val json = JSONObject(text)
                val reply = json.optJSONArray("candidates")?.optJSONObject(0)
                    ?.optJSONObject("content")?.optJSONArray("parts")
                    ?.optJSONObject(0)?.optString("text") ?: ""
                reply.lines().map { it.trim().trimStart('-', '*', ' ') }
                    .filter { it.length > 3 }
            }
        }

    /** Identify songs from a photo (album art, poster, setlist) with the
     *  user's own Gemini key. Returns "Title - Artist" lines. */
    suspend fun geminiIdentifyImage(
        context: Context,
        imageBytes: ByteArray,
        mimeType: String,
    ): List<String> = withContext(Dispatchers.IO) {
        val key = Secrets.get(context, Secrets.GEMINI_KEY)
        if (key.isBlank()) throw IOException("Add your Gemini API key in Settings first.")
        val model = Secrets.get(context, Secrets.GEMINI_MODEL).ifBlank { "gemini-2.0-flash" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        val base64 = android.util.Base64.encodeToString(imageBytes, android.util.Base64.NO_WRAP)
        val body = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().apply {
                put("parts", JSONArray()
                    .put(JSONObject().apply {
                        put("text",
                            "Identify the song(s) or album shown in this image. " +
                                "Reply with ONLY one song per line in the format: " +
                                "Song Title - Artist. If unsure, give your best " +
                                "guesses. No numbering, no extra text.")
                    })
                    .put(JSONObject().apply {
                        put("inlineData", JSONObject()
                            .put("mimeType", mimeType)
                            .put("data", base64))
                    }))
            }))
        }.toString().toRequestBody("application/json".toMediaType())
        val req = Request.Builder().url(url)
            .header("x-goog-api-key", key)
            .post(body)
            .build()
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string() ?: ""
            if (!resp.isSuccessful) {
                throw IOException("Gemini request failed (HTTP ${resp.code}): ${text.take(300)}")
            }
            val json = JSONObject(text)
            val reply = json.optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts")
                ?.optJSONObject(0)?.optString("text") ?: ""
            reply.lines().map { it.trim().trimStart('-', '*', ' ') }
                .filter { it.length > 3 }
        }
    }

    // ---- Last.fm scrobbling (user's own API key/secret/session) ----
    suspend fun lastFmScrobble(context: Context, song: Song) = withContext(Dispatchers.IO) {
        val apiKey = Secrets.get(context, Secrets.LASTFM_KEY)
        val secret = Secrets.get(context, Secrets.LASTFM_SECRET)
        val session = Secrets.get(context, Secrets.LASTFM_SESSION)
        if (apiKey.isBlank() || secret.isBlank() || session.isBlank()) return@withContext
        val params = sortedMapOf(
            "method" to "track.scrobble",
            "api_key" to apiKey,
            "sk" to session,
            "artist" to song.artist,
            "track" to song.title,
            "timestamp" to (System.currentTimeMillis() / 1000).toString(),
        )
        val signature = md5(
            params.entries.joinToString("") { it.key + it.value } + secret,
        )
        val form = FormBody.Builder().apply {
            params.forEach { (k, v) -> add(k, v) }
            add("api_sig", signature)
            add("format", "json")
        }.build()
        val req = Request.Builder().url("https://ws.audioscrobbler.com/2.0/").post(form).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("Last.fm scrobble failed: HTTP ${resp.code}")
            }
        }
    }

    private fun md5(s: String): String =
        MessageDigest.getInstance("MD5").digest(s.toByteArray())
            .joinToString("") { "%02x".format(it) }

    // ---- Spotify public playlist import (best effort, no login) ----
    /** Reads a public Spotify playlist page and returns "Title - Artist"
     *  lines, which the caller then searches on YouTube Music. Spotify's
     *  page format changes often, so this is explicitly best-effort. */
    suspend fun spotifyPlaylistTracks(url: String): List<String> = withContext(Dispatchers.IO) {
        val id = Regex("""playlist/([A-Za-z0-9]+)""").find(url)?.groupValues?.get(1)
            ?: throw IOException("That doesn't look like a Spotify playlist link.")
        val embedUrl = "https://open.spotify.com/embed/playlist/$id"
        val req = Request.Builder().url(embedUrl)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Spotify page failed: HTTP ${resp.code}")
            val html = resp.body?.string() ?: ""
            val tracks = linkedSetOf<String>()
            // Embedded JSON in the embed page contains track name/artist pairs.
            val nameRegex = Regex(""""name"\s*:\s*"([^"]{1,120})"""")
            val artistRegex = Regex(""""artists"\s*:\s*\[\s*\{\s*"name"\s*:\s*"([^"]{1,80})"""")
            val names = nameRegex.findAll(html).map { it.groupValues[1] }.toList()
            val artists = artistRegex.findAll(html).map { it.groupValues[1] }.toList()
            // First name is usually the playlist name; pair the rest loosely.
            val trackNames = if (names.size > 1) names.drop(1) else names
            trackNames.forEachIndexed { i, name ->
                val artist = artists.getOrNull(i) ?: ""
                tracks += if (artist.isBlank()) name else "$name - $artist"
            }
            if (tracks.isEmpty()) {
                throw IOException(
                    "Could not read tracks from that Spotify playlist. " +
                        "Make sure it is public, or import a YouTube Music playlist instead.",
                )
            }
            tracks.take(100).toList()
        }
    }
}

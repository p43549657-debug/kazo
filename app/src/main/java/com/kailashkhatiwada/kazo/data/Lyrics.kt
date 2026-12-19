package com.kailashkhatiwada.kazo.data

import android.icu.text.Transliterator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

data class LyricLine(val timeMs: Long, val text: String)

data class LyricsResult(
    val synced: List<LyricLine>,
    val plain: String,
    val instrumental: Boolean = false,
)

/** Synced lyrics from LRCLIB (free, no API key). Romanization uses Android's
 *  built-in ICU transliterator; translation is best-effort via MyMemory. */
object LyricsRepo {
    private val client = OkHttpClient()

    suspend fun fetch(song: Song): LyricsResult = withContext(Dispatchers.IO) {
        val url = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
            .addQueryParameter("artist_name", song.artist)
            .addQueryParameter("track_name", cleanTitle(song.title))
            .apply { if (song.durationSec > 0) addQueryParameter("duration", song.durationSec.toString()) }
            .build()
        val req = Request.Builder().url(url)
            .header("User-Agent", "Kazo/1.0 (open-source music app)")
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 404) throw IOException("No lyrics found for this song on LRCLIB.")
            if (!resp.isSuccessful) throw IOException("Lyrics request failed: HTTP ${resp.code}")
            val body = resp.body?.string() ?: throw IOException("Empty lyrics response")
            val json = JSONObject(body)
            val syncedRaw = json.optString("syncedLyrics")
            val plain = json.optString("plainLyrics")
            LyricsResult(
                synced = parseLrc(syncedRaw),
                plain = plain.ifBlank { parseLrc(syncedRaw).joinToString("\n") { it.text } },
                instrumental = json.optBoolean("instrumental", false),
            )
        }
    }

    private fun cleanTitle(title: String): String = title
        .replace(Regex("""\(.*?\)|\[.*?]"""), "")
        .replace(Regex("""(?i)\b(official|video|audio|lyrics?|hd|4k)\b"""), "")
        .trim().trim('-', '|').trim()

    fun parseLrc(lrc: String): List<LyricLine> {
        if (lrc.isBlank()) return emptyList()
        val regex = Regex("""\[(\d+):(\d+)(?:[.:](\d+))?]""")
        val lines = mutableListOf<LyricLine>()
        for (raw in lrc.lines()) {
            val matches = regex.findAll(raw).toList()
            if (matches.isEmpty()) continue
            val text = raw.replace(regex, "").trim()
            for (m in matches) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val fracMs = when (frac.length) {
                    0 -> 0L
                    1 -> frac.toLong() * 100
                    2 -> frac.toLong() * 10
                    else -> frac.take(3).toLong()
                }
                lines += LyricLine(min * 60_000 + sec * 1000 + fracMs, text)
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    /** Romanize (e.g. Hindi/Nepali/Urdu script -> Latin) on-device. */
    fun romanize(text: String): String = try {
        Transliterator.getInstance("Any-Latin; Latin-ASCII").transliterate(text)
    } catch (e: Exception) {
        text
    }

    /** Best-effort free translation to English via MyMemory. */
    suspend fun translateToEnglish(text: String): String = withContext(Dispatchers.IO) {
        val chunk = text.take(450)
        val url = "https://api.mymemory.translated.net/get".toHttpUrl().newBuilder()
            .addQueryParameter("q", chunk)
            .addQueryParameter("langpair", "autodetect|en")
            .build()
        client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Translation failed: HTTP ${resp.code}")
            val json = JSONObject(resp.body?.string() ?: "")
            json.optJSONObject("responseData")?.optString("translatedText")
                ?.takeIf { it.isNotBlank() }
                ?: throw IOException("Translation returned nothing")
        }
    }
}

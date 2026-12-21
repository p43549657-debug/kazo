package com.kailashkhatiwada.kazo.data.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * One song read from a screenshot (v2.4.3): not just the title — the artist
 * line shown below the title, album, cover-art description and duration are
 * all captured so matching can verify name + artist + cover, in exact order.
 */
data class ScreenshotSongEntry(
    val title: String,
    val artist: String? = null,
    val album: String? = null,
    val cover: String? = null,
    val durationSeconds: Long? = null
) {
    /** "Title — Artist" label shown in the preview ("From: …"). */
    val label: String
        get() = if (artist.isNullOrBlank()) title else "$title — $artist"

    /** Search query always includes the artist when the screenshot showed one. */
    val searchQuery: String
        get() = listOfNotNull(title, artist?.takeIf { it.isNotBlank() })
            .joinToString(" ")
}

/** One song sent to the Gemini cover-verification second pass. */
data class CoverCheckSong(
    val entry: ScreenshotSongEntry,
    val options: List<CoverCheckOption>
)

data class CoverCheckOption(
    val title: String,
    val artist: String,
    val thumbnailJpeg: ByteArray
)

/** Gemini's cover pick: 0-based option index + confidence 0..1. */
data class CoverChoice(
    val optionIndex: Int,
    val confidence: Double
)

object ScreenshotSongParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /**
     * Parse Gemini's answer into entries, preserving order. Primary format is
     * a JSON array of objects; falls back to "Title - Artist" lines so a
     * model that ignores the JSON instruction still works.
     */
    fun parse(raw: String): List<ScreenshotSongEntry> {
        val cleaned = raw
            .replace(Regex("```(?:json)?", RegexOption.IGNORE_CASE), "")
            .trim()
        parseJsonArray(cleaned)?.takeIf { it.isNotEmpty() }?.let { return it }
        // Maybe JSON wrapped in prose: slice out the outermost [ ... ].
        val start = cleaned.indexOf('[')
        val end = cleaned.lastIndexOf(']')
        if (start >= 0 && end > start) {
            parseJsonArray(cleaned.substring(start, end + 1))
                ?.takeIf { it.isNotEmpty() }?.let { return it }
        }
        return cleaned.lines().mapNotNull { parseLine(it) }
    }

    private fun parseJsonArray(text: String): List<ScreenshotSongEntry>? {
        val array = runCatching { json.parseToJsonElement(text) as? JsonArray }
            .getOrNull() ?: return null
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val title = obj.stringField("title", "song", "name")
                ?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            ScreenshotSongEntry(
                title = title,
                artist = obj.stringField("artist", "artists", "singer", "by")
                    ?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) },
                album = obj.stringField("album")
                    ?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) },
                cover = obj.stringField("cover", "cover_description", "artwork", "thumbnail")
                    ?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) },
                durationSeconds = parseDuration(obj.stringField("duration", "length", "time"))
            )
        }
    }

    private fun JsonObject.stringField(vararg keys: String): String? {
        for (key in keys) {
            val value = (this[key] as? JsonPrimitive)?.contentOrNull
            if (!value.isNullOrBlank()) return value
        }
        return null
    }

    /** "Title - Artist" / "Title — Artist" / "Title by Artist" line fallback. */
    fun parseLine(raw: String): ScreenshotSongEntry? {
        var line = raw.trim().trim('-', '•', '*', ' ')
        if (line.isBlank()) return null
        // Capture a trailing duration like "3:45" before stripping it.
        val durationMatch = Regex("(\\d{1,2}):(\\d{2})(?::(\\d{2}))?\\s*$").find(line)
        val duration = durationMatch?.let { parseDuration(it.value) }
        if (durationMatch != null) line = line.removeRange(durationMatch.range).trim(' ', '-', '–', '—', '•', '|')
        if (line.length < 2) return null
        val separators = listOf(" — ", " – ", " - ", " by ")
        for (sep in separators) {
            val idx = line.indexOf(sep, ignoreCase = true)
            if (idx > 0) {
                val title = line.substring(0, idx).trim()
                val artist = line.substring(idx + sep.length).trim()
                if (title.isNotBlank() && artist.isNotBlank()) {
                    return ScreenshotSongEntry(title, artist, durationSeconds = duration)
                }
            }
        }
        return ScreenshotSongEntry(title = line, durationSeconds = duration)
    }

    /** "3:45", "1:02:03", "225" (seconds) or "3m 45s" -> seconds. */
    fun parseDuration(raw: String?): Long? {
        val text = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        Regex("^(\\d{1,2}):(\\d{2})(?::(\\d{2}))?$").matchEntire(text)?.let { m ->
            val a = m.groupValues[1].toLong()
            val b = m.groupValues[2].toLong()
            val c = m.groupValues[3].toLongOrNull()
            return if (c != null) a * 3600 + b * 60 + c else a * 60 + b
        }
        text.toLongOrNull()?.let { if (it in 20..3600) return it }
        val minutes = Regex("(\\d+)\\s*m").find(text)?.groupValues?.get(1)?.toLongOrNull()
        val seconds = Regex("(\\d+)\\s*s").find(text)?.groupValues?.get(1)?.toLongOrNull()
        if (minutes != null || seconds != null) {
            return (minutes ?: 0) * 60 + (seconds ?: 0)
        }
        return null
    }

    /** Parse the cover-verification answer: [{"song":1,"choice":2,"confidence":0.9}] */
    fun parseCoverChoices(raw: String): Map<Int, CoverChoice> {
        val cleaned = raw.replace(Regex("```(?:json)?", RegexOption.IGNORE_CASE), "").trim()
        val start = cleaned.indexOf('[')
        val end = cleaned.lastIndexOf(']')
        if (start < 0 || end <= start) return emptyMap()
        val array = runCatching {
            json.parseToJsonElement(cleaned.substring(start, end + 1)) as? JsonArray
        }.getOrNull() ?: return emptyMap()
        val out = mutableMapOf<Int, CoverChoice>()
        for (element in array) {
            val obj = element as? JsonObject ?: continue
            val song = obj["song"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: continue
            val choice = obj["choice"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: continue
            val confidence = obj["confidence"]?.jsonPrimitive?.contentOrNull
                ?.toDoubleOrNull()?.coerceIn(0.0, 1.0) ?: 0.5
            // Prompt uses 1-based song/choice; choice 0 means "none match".
            if (song >= 1 && choice >= 1) {
                out[song - 1] = CoverChoice(choice - 1, confidence)
            }
        }
        return out
    }
}

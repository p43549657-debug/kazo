package com.kailashkhatiwada.kazo.ui.extras

import com.kailashkhatiwada.kazo.data.ai.ScreenshotSongEntry
import com.kailashkhatiwada.kazo.model.MusicContentType
import com.kailashkhatiwada.kazo.model.MusicItem
import java.text.Normalizer

/**
 * Screenshot match scoring (v2.4.3): a candidate must match the song NAME
 * and the ARTIST shown below it in the screenshot (artist carries strong
 * weight), plus album/duration when visible. Cover/remix/live/sped-up and
 * similar wrong-version uploads are penalised unless the screenshot itself
 * says so; official Topic/audio uploads get a bonus. Cover art is then
 * verified by Gemini for close calls (see ScreenshotDownloadsScreen).
 */

internal data class ScoredCandidate(
    val item: MusicItem,
    val score: Int
) {
    /** 0..100 confidence shown in the preview. */
    val confidence: Int get() = score.coerceIn(0, 100)
}

private val VERSION_PENALTIES = listOf(
    "cover" to 28,
    "karaoke" to 30,
    "instrumental" to 28,
    "sped up" to 28,
    "speed up" to 28,
    "slowed" to 28,
    "slow reverb" to 28,
    "8d audio" to 28,
    "8d" to 24,
    "nightcore" to 28,
    "bass boosted" to 24,
    "remix" to 20,
    "mashup" to 24,
    "live" to 16,
    "lyric video" to 14,
    "lyrics" to 10,
    "lofi" to 14,
    "lo fi" to 14,
    "reverb" to 16,
    "tribute" to 24,
    "ringtone" to 24,
    "1 hour" to 24,
    "loop" to 20,
    "slowed reverb" to 28
)

internal fun normalizeMatchText(text: String): String {
    val stripped = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
    return stripped
        .replace("&", " and ")
        .replace(Regex("\\b(feat|ft|featuring)\\b.*$"), "")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")
}

private fun tokens(text: String): Set<String> =
    normalizeMatchText(text).split(' ').filter { it.length > 1 }.toSet()

/** Fraction of [wanted] tokens present in [found]. */
private fun tokenOverlap(wanted: String, found: String): Double {
    val wantedTokens = tokens(wanted)
    if (wantedTokens.isEmpty()) return 0.0
    val foundTokens = tokens(found)
    if (foundTokens.isEmpty()) return 0.0
    return wantedTokens.count { it in foundTokens }.toDouble() / wantedTokens.size
}

private fun cleanCandidateArtist(artist: String): String =
    artist.replace(Regex("\\s*-\\s*Topic$", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s*VEVO$", RegexOption.IGNORE_CASE), "")
        .trim()

internal fun scoreScreenshotCandidate(
    entry: ScreenshotSongEntry,
    candidate: MusicItem
): Int {
    var score = 0
    val entryTitle = normalizeMatchText(entry.title)
    val candidateTitle = normalizeMatchText(candidate.title)
    val candidateArtistRaw = candidate.artist
    val candidateArtist = normalizeMatchText(cleanCandidateArtist(candidateArtistRaw))

    // --- Title (max ~40) ---
    score += when {
        candidateTitle == entryTitle -> 40
        candidateTitle.startsWith(entryTitle) || entryTitle.startsWith(candidateTitle) -> 34
        candidateTitle.contains(entryTitle) || entryTitle.contains(candidateTitle) -> 30
        else -> (tokenOverlap(entry.title, candidate.title) * 30).toInt()
    }

    // --- Artist: strong weight (max ~38). The name below the title in the
    // screenshot must match; a same-title song by someone else must lose. ---
    val entryArtist = entry.artist?.takeIf { it.isNotBlank() }
    if (entryArtist != null) {
        val wanted = normalizeMatchText(entryArtist)
        score += when {
            candidateArtist == wanted -> 38
            candidateArtist.contains(wanted) || wanted.contains(candidateArtist) -> 32
            else -> (tokenOverlap(entryArtist, cleanCandidateArtist(candidateArtistRaw)) * 34).toInt()
        }
        // Artist named inside the candidate title (common on uploads).
        if (candidateTitle.contains(wanted)) score += 6
        // No artist overlap at all: heavy penalty, this is "anything" matching.
        if (tokenOverlap(entryArtist, cleanCandidateArtist(candidateArtistRaw)) == 0.0 &&
            !candidateTitle.contains(wanted)
        ) {
            score -= 22
        }
    } else {
        score += 10 // neutral: screenshot showed no artist
    }

    // --- Album (max 8) ---
    val entryAlbum = entry.album?.takeIf { it.isNotBlank() }
    val candidateAlbum = candidate.albumTitle?.takeIf { it.isNotBlank() }
    if (entryAlbum != null && candidateAlbum != null) {
        score += when {
            normalizeMatchText(entryAlbum) == normalizeMatchText(candidateAlbum) -> 8
            tokenOverlap(entryAlbum, candidateAlbum) >= 0.6 -> 5
            else -> 0
        }
    }

    // --- Duration closeness (max 8, penalty when far off) ---
    val wantedSeconds = entry.durationSeconds
    val candidateSeconds = candidate.duration / 1000
    if (wantedSeconds != null && candidateSeconds > 0) {
        val diff = kotlin.math.abs(wantedSeconds - candidateSeconds)
        score += when {
            diff <= 2 -> 8
            diff <= 5 -> 6
            diff <= 10 -> 3
            diff > 45 -> -12
            diff > 25 -> -6
            else -> 0
        }
    }

    // --- Wrong-version penalties, unless the screenshot asks for it ---
    val screenshotText = normalizeMatchText(
        listOfNotNull(entry.title, entry.album).joinToString(" ")
    )
    for ((word, penalty) in VERSION_PENALTIES) {
        if (candidateTitle.contains(word) && !screenshotText.contains(word)) {
            score -= penalty
        }
    }

    // --- Official-upload bonuses ---
    if (candidateArtistRaw.contains("- Topic", ignoreCase = true)) score += 8
    if (candidateTitle.contains("official audio")) score += 5
    if (candidateTitle.contains("official video")) score += 2
    if (candidate.contentType == MusicContentType.SONG) score += 4

    return score
}

/** Rank candidates best-first, deduped by id, top [limit] kept. */
internal fun rankScreenshotCandidates(
    entry: ScreenshotSongEntry,
    candidates: List<MusicItem>,
    limit: Int = 5
): List<ScoredCandidate> =
    candidates
        .distinctBy { it.id }
        .map { ScoredCandidate(it, scoreScreenshotCandidate(entry, it)) }
        .sortedByDescending { it.score }
        .take(limit)

/**
 * A match needs the Gemini cover check when the top score is not clearly
 * ahead: low confidence, or the runner-up is close.
 */
internal fun needsCoverCheck(ranked: List<ScoredCandidate>): Boolean {
    if (ranked.size < 2) return false
    val top = ranked[0].score
    val second = ranked[1].score
    return top < 78 || (top - second) < 14
}

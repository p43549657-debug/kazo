package com.kailashkhatiwada.kazo.data

/*
 * Playback stream resolution for Kazo.
 *
 * This file is adapted from the playback resolver of Raazi
 * (https://github.com/israrxy/Raazi), which is free software licensed
 * under the GNU General Public License v3.0, and from the InnerTube
 * client definitions originating in InnerTune (also GPL-3.0). Kazo is
 * likewise GPL-3.0; see the LICENSE file in the repository root. The
 * tier order, client set, signature/throttling deciphering, probe
 * verification, bot-block circuit breaker and Piped/JioSaavn fallbacks
 * follow that implementation, consolidated into one file and adapted
 * to Kazo's types, with parallel racing of the first tiers for speed.
 */

import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Raazi-style layered stream resolution, raced in parallel for speed:
 *
 * Tier 1 (raced, first probe-verified wins): NewPipe Extractor direct,
 * InnerTube ANDROID_VR, InnerTube IOS. If none verifies, the best
 * unverified NewPipe stream is still accepted (Raazi behaviour) rather
 * than failing — ExoPlayer gets its chance immediately.
 * Tier 2 (raced): InnerTube WEB_REMIX with signature timestamp +
 * signature/`n` deciphering, Piped exact-videoId, JioSaavn direct +
 * mirror with strict title/artist matching.
 *
 * Bot-block circuit breaker: after 2 bot hits while logged out,
 * YouTube tiers are skipped for 5 minutes and resolution goes
 * straight to Piped/Saavn, so repeat failures get faster.
 */
object PlaybackResolver {

    private const val WEB_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:138.0) Gecko/20100101 Firefox/138.0"
    private const val CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/136.0.0.0 Safari/537.36"

    @Volatile private var youtubeBotBlockedUntilMs = 0L
    @Volatile private var pipedDeadUntilMs = 0L

    private val http = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val probeHttp = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private data class YtClient(
        val name: String,
        val version: String,
        val id: String,
        val userAgent: String,
        val apiBase: String,
        val origin: String? = null,
        val osName: String? = null,
        val osVersion: String? = null,
        val deviceMake: String? = null,
        val deviceModel: String? = null,
        val loginSupported: Boolean = false,
        val useSignatureTimestamp: Boolean = false,
    )

    // Client identities as in the reference implementation.
    private val ANDROID_VR = YtClient(
        "ANDROID_VR", "1.62.27", "28",
        "com.google.android.apps.youtube.vr.oculus/1.62.27 (Linux; U; Android 12; " +
            "en_US; Oculus Quest 3; Build/SQ3A.220605.009.A1; Cronet/136.0.7103.2)",
        "https://www.youtube.com/youtubei/v1/",
        osName = "Android", osVersion = "12",
        deviceMake = "Oculus", deviceModel = "Quest 3",
    )
    private val IOS = YtClient(
        "IOS", "20.22.3", "5",
        "com.google.ios.youtube/20.22.3 (iPhone16,2; U; CPU iOS 18_5 like Mac OS X;)",
        "https://www.youtube.com/youtubei/v1/",
        osName = "iOS", osVersion = "18.5.0.22F76",
        deviceMake = "Apple", deviceModel = "iPhone16,2",
    )
    private val WEB_REMIX = YtClient(
        "WEB_REMIX", "1.20260530.01.00", "67", WEB_UA,
        "https://music.youtube.com/youtubei/v1/",
        origin = "https://music.youtube.com",
        loginSupported = true, useSignatureTimestamp = true,
    )

    private class TierResult(
        val candidates: List<StreamCandidate>,
        val botBlocked: Boolean = false,
    )

    /**
     * Resolve a YouTube song to ordered candidates (verified first).
     * Throws IOException with diagnostics if every tier fails.
     */
    suspend fun resolveYouTube(
        song: Song,
        quality: AudioQuality,
        diagnostics: MutableList<String>,
    ): List<StreamCandidate> {
        val videoId = InnerTubeResolver.extractVideoId(song.id)
            ?: throw IOException("No video id in ${song.id.take(60)}")
        val ctx = ExtractorRepo.appContext
        val cookie = Secrets.get(ctx, Secrets.YOUTUBE_COOKIE)
        val loggedIn = cookie.isNotBlank()
        val botSkipped = !loggedIn &&
            System.currentTimeMillis() < youtubeBotBlockedUntilMs
        var visitor = Secrets.get(ctx, Secrets.VISITOR_DATA)
            .takeIf { it.isNotBlank() }

        var unverified: List<StreamCandidate> = emptyList()
        var botHits = 0

        if (!botSkipped) {
            // Bootstrap visitorData once (reference: sw.js_data scrape),
            // in parallel with tier 1 so it never delays playback.
            val tiers = coroutineScope {
                val jobs = listOf(
                    async(Dispatchers.IO) {
                        runTier("NewPipe", diagnostics) {
                            newPipeTier(videoId, song.id, quality)
                        }
                    },
                    async(Dispatchers.IO) {
                        runTier("ANDROID_VR", diagnostics) {
                            innerTubeTier(ANDROID_VR, videoId, quality, cookie, visitor)
                        }
                    },
                    async(Dispatchers.IO) {
                        runTier("IOS", diagnostics) {
                            innerTubeTier(IOS, videoId, quality, cookie, visitor)
                        }
                    },
                )
                if (visitor == null) {
                    async(Dispatchers.IO) {
                        fetchVisitorData()?.let {
                            Secrets.put(ctx, Secrets.VISITOR_DATA, it)
                        }
                    }
                }
                raceVerified(jobs, deadlineMs = 14_000)
            }
            botHits += tiers.count { it.botBlocked }
            tiers.firstOrNull { t -> t.candidates.any { it.verified } }
                ?.let { return it.candidates }
            unverified = tiers.flatMap { it.candidates }
                .distinctBy { it.url }
            if (unverified.isNotEmpty()) {
                // Raazi acceptance rule: play the best unverified stream
                // now instead of burning more time on later tiers.
                // Remaining candidates stay queued for auto-retry.
                return unverified
            }
        } else {
            diagnostics += "YouTube skipped (recent bot block)"
        }

        if (!loggedIn && botHits >= 2) {
            youtubeBotBlockedUntilMs = System.currentTimeMillis() + 5 * 60_000
        }

        // Tier 2 raced: WEB_REMIX (deciphered), Piped, JioSaavn.
        val tier2 = coroutineScope {
            val jobs = mutableListOf<Deferred<TierResult>>()
            if (!botSkipped && (loggedIn || botHits < 2)) {
                jobs += async(Dispatchers.IO) {
                    runTier("WEB_REMIX", diagnostics) {
                        innerTubeTier(WEB_REMIX, videoId, quality, cookie, visitor)
                    }
                }
            }
            if (System.currentTimeMillis() >= pipedDeadUntilMs) {
                jobs += async(Dispatchers.IO) {
                    runTier("Piped", diagnostics) { pipedTier(videoId, quality) }
                }
            }
            jobs += async(Dispatchers.IO) {
                runTier("Saavn", diagnostics) { saavnTier(song) }
            }
            raceVerified(jobs, deadlineMs = 14_000)
        }
        tier2.firstOrNull { t -> t.candidates.any { it.verified } }
            ?.let { return it.candidates }
        val tier2All = tier2.flatMap { it.candidates }.distinctBy { it.url }
        if (tier2All.isNotEmpty()) return tier2All

        throw IOException(
            "No playable stream found. Tried: " +
                diagnostics.distinct().joinToString(" | ")
                    .ifBlank { "unknown error" } +
                ". Tap Retry, try SoundCloud, or sign in from Settings.",
        )
    }

    private fun runTier(
        name: String,
        diagnostics: MutableList<String>,
        block: () -> TierResult,
    ): TierResult = try {
        block()
    } catch (e: Exception) {
        synchronized(diagnostics) {
            diagnostics += "$name: ${e.message?.take(110) ?: e.toString()}"
        }
        TierResult(emptyList(), botBlocked = isBotError(e))
    }

    private fun isBotError(e: Throwable): Boolean =
        e is SignInConfirmNotBotException ||
            e.message?.contains("not a bot", ignoreCase = true) == true ||
            e.message?.contains("LOGIN_REQUIRED") == true

    /**
     * Race tier jobs: return as soon as one completes with a verified
     * candidate; otherwise wait for all (or the deadline) and return
     * whatever completed. Blocking network calls cannot be interrupted,
     * but their results are simply ignored after the deadline.
     */
    private suspend fun raceVerified(
        jobs: List<Deferred<TierResult>>,
        deadlineMs: Long,
    ): List<TierResult> {
        val start = System.currentTimeMillis()
        while (true) {
            val done = jobs.filter { it.isCompleted }
                .mapNotNull { runCatching { it.getCompletionExceptionOrNull() }
                    .getOrNull()?.let { null } ?: runCatching {
                        kotlinx.coroutines.runBlocking { it.await() }
                    }.getOrNull() }
            if (done.any { t -> t.candidates.any { it.verified } }) {
                jobs.forEach { it.cancel() }
                return done
            }
            if (done.size == jobs.size) return done
            if (System.currentTimeMillis() - start > deadlineMs) {
                jobs.forEach { it.cancel() }
                return done
            }
            delay(80)
        }
    }

    // ------------------------------------------------------------------
    // Tier 1a: NewPipe Extractor direct (reference primary path)
    // ------------------------------------------------------------------
    private fun newPipeTier(
        videoId: String,
        songId: String,
        quality: AudioQuality,
    ): TierResult {
        val url = if (songId.contains("youtube.com") || songId.contains("youtu.be")) {
            songId
        } else {
            "https://www.youtube.com/watch?v=$videoId"
        }
        val info = StreamInfo.getInfo(ServiceList.YouTube, url)
        val capKbps = when (quality) {
            AudioQuality.HIGH -> Int.MAX_VALUE
            AudioQuality.NORMAL -> 192
            AudioQuality.DATA_SAVER -> 96
        }
        fun score(bitrateBps: Int, mime: String, codec: String?): Long {
            var s = (bitrateBps.takeIf { it > 0 } ?: 128_000).toLong()
            if (mime.contains("webm") || codec?.contains("opus") == true) s += 10_000
            if (s / 1000 > capKbps) s -= 1_000_000 // prefer under the cap
            return s
        }
        val audio = info.audioStreams
            .filter { it.isUrl && !it.content.isNullOrBlank() }
            .sortedByDescending {
                score(it.averageBitrate, it.format?.mimeType?.lowercase().orEmpty(), it.codec)
            }
        val candidates = audio.map { s ->
            StreamCandidate(
                url = s.content,
                userAgent = InnerTubeResolver.userAgentForStreamUrl(s.content),
                label = "NewPipe ${s.format?.suffix ?: "audio"} " +
                    "${(s.averageBitrate.takeIf { it > 0 } ?: 0) / 1000}kbps",
            )
        }.toMutableList()
        // Muxed progressive fallback (plays as audio).
        info.videoStreams
            .filter { !it.isVideoOnly && !it.content.isNullOrBlank() }
            .sortedByDescending { it.height }
            .firstOrNull()
            ?.let { v ->
                candidates += StreamCandidate(
                    url = v.content,
                    userAgent = InnerTubeResolver.userAgentForStreamUrl(v.content),
                    label = "NewPipe muxed ${v.height}p",
                )
            }
        if (candidates.isEmpty()) {
            throw IOException(
                "no audio streams" +
                    (info.errors.firstOrNull()?.message?.let { " ($it)" } ?: ""),
            )
        }
        return TierResult(probeFirst(candidates, maxProbe = 3))
    }

    /** Probe top candidates; verified first, rest after (never dropped). */
    private fun probeFirst(
        candidates: List<StreamCandidate>,
        maxProbe: Int,
    ): List<StreamCandidate> {
        val verified = mutableListOf<StreamCandidate>()
        for (cand in candidates.take(maxProbe)) {
            if (probeOk(cand.url, cand.userAgent)) {
                verified += cand.copy(verified = true)
                break // first verified is enough to start fast
            }
        }
        if (verified.isEmpty()) return candidates
        return verified + candidates.filter { it.url != verified[0].url }
    }

    private fun probeOk(url: String, userAgent: String): Boolean {
        if (url.startsWith("file://") || url.startsWith("content://")) return true
        return try {
            val req = Request.Builder().url(url).get()
                .header("User-Agent", userAgent.ifBlank { CHROME_UA })
                .header("Range", "bytes=0-1")
                .build()
            probeHttp.newCall(req).execute().use { it.code in 200..299 }
        } catch (_: Exception) {
            false
        }
    }

    // ------------------------------------------------------------------
    // Tier 1b/2: InnerTube player (reference clients + deciphering)
    // ------------------------------------------------------------------
    private fun innerTubeTier(
        client: YtClient,
        videoId: String,
        quality: AudioQuality,
        cookie: String,
        visitorData: String?,
    ): TierResult {
        val clientJson = JSONObject()
            .put("clientName", client.name)
            .put("clientVersion", client.version)
            .put("gl", "NP")
            .put("hl", "en")
        client.osName?.let { clientJson.put("osName", it) }
        client.osVersion?.let { clientJson.put("osVersion", it) }
        client.deviceMake?.let { clientJson.put("deviceMake", it) }
        client.deviceModel?.let { clientJson.put("deviceModel", it) }
        if (!visitorData.isNullOrBlank()) clientJson.put("visitorData", visitorData)
        val context = JSONObject()
            .put("client", clientJson)
            .put("user", JSONObject().put("lockedSafetyMode", false))
            .put(
                "request",
                JSONObject()
                    .put("internalExperimentFlags", org.json.JSONArray())
                    .put("useSsl", true),
            )
        val body = JSONObject()
            .put("context", context)
            .put("videoId", videoId)
            .put("contentCheckOk", true)
            .put("racyCheckOk", true)
        if (client.useSignatureTimestamp) {
            runCatching {
                YoutubeJavaScriptPlayerManager.getSignatureTimestamp(videoId)
            }.getOrNull()?.let { sts ->
                body.put(
                    "playbackContext",
                    JSONObject().put(
                        "contentPlaybackContext",
                        JSONObject().put("signatureTimestamp", sts),
                    ),
                )
            }
        }
        val builder = Request.Builder()
            .url(client.apiBase + "player?prettyPrint=false")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .header("User-Agent", client.userAgent)
            .header("X-Goog-Api-Format-Version", "1")
            .header("X-YouTube-Client-Name", client.id)
            .header("X-YouTube-Client-Version", client.version)
        client.origin?.let {
            builder.header("X-Origin", it)
            builder.header("Referer", "$it/")
        }
        if (client.loginSupported && cookie.isNotBlank()) {
            builder.header("Cookie", cookie)
            sapisidHash(cookie, client.origin ?: "https://music.youtube.com")
                ?.let { builder.header("Authorization", it) }
        }
        val resp = http.newCall(builder.build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            JSONObject(text)
        }
        // Persist fresh visitorData for next time.
        resp.optJSONObject("responseContext")?.optString("visitorData")
            ?.takeIf { it.isNotBlank() }
            ?.let { Secrets.put(ExtractorRepo.appContext, Secrets.VISITOR_DATA, it) }

        val playability = resp.optJSONObject("playabilityStatus")
        val status = playability?.optString("status").orEmpty()
        if (status != "OK") {
            val reason = playability?.optString("reason").orEmpty()
            throw IOException("$status ${reason.take(80)}".trim())
        }
        val streaming = resp.optJSONObject("streamingData")
            ?: throw IOException("no streamingData")

        data class Fmt(val mime: String, val bitrate: Int, val json: JSONObject)
        val formats = mutableListOf<Fmt>()
        fun collect(arr: org.json.JSONArray?, audioOnly: Boolean) {
            if (arr == null) return
            for (i in 0 until arr.length()) {
                val f = arr.optJSONObject(i) ?: continue
                val mime = f.optString("mimeType")
                val hasUrl = f.optString("url").isNotBlank() ||
                    f.optString("signatureCipher").isNotBlank()
                if (!hasUrl) continue
                if (audioOnly && !mime.startsWith("audio/")) continue
                if (!audioOnly && !mime.startsWith("video/")) continue
                formats += Fmt(mime, f.optInt("bitrate", 0), f)
            }
        }
        collect(streaming.optJSONArray("adaptiveFormats"), audioOnly = true)
        val audioCount = formats.size
        collect(streaming.optJSONArray("formats"), audioOnly = false)

        val capBps = when (quality) {
            AudioQuality.HIGH -> Int.MAX_VALUE
            AudioQuality.NORMAL -> 192_000
            AudioQuality.DATA_SAVER -> 96_000
        }
        val ordered = formats.withIndex().sortedByDescending { (idx, f) ->
            var s = f.bitrate.toLong()
            if (f.mime.contains("webm") || f.mime.contains("opus")) s += 10_000
            if (idx >= audioCount) s -= 500_000 // muxed last
            if (f.bitrate > capBps) s -= 1_000_000
            s
        }.map { it.value }

        val candidates = mutableListOf<StreamCandidate>()
        for (fmt in ordered.take(5)) {
            val url = decipherFormatUrl(fmt.json, videoId) ?: continue
            val kind = when {
                fmt.mime.contains("opus") -> "Opus"
                fmt.mime.contains("mp4") -> "M4A"
                fmt.mime.startsWith("video/") -> "Muxed"
                else -> "Audio"
            }
            candidates += StreamCandidate(
                url = url,
                userAgent = client.userAgent,
                label = "${client.name} $kind ${fmt.bitrate / 1000}kbps",
            )
            if (candidates.size >= 4) break
        }
        if (candidates.isEmpty()) throw IOException("no playable formats")
        val probed = probeFirst(candidates, maxProbe = 3)
        if (probed.none { it.verified }) {
            // Reference rule: InnerTube client fails if nothing verifies.
            throw IOException("formats returned but probe failed")
        }
        return TierResult(probed)
    }

    /**
     * Decipher a format URL exactly as the reference does: signature
     * cipher deobfuscation + throttling (`n`) parameter deobfuscation
     * via NewPipe's JS player manager. Kazo v1.2.0 skipped both, which
     * left WEB_REMIX unusable and direct URLs throttled/403-prone.
     */
    private fun decipherFormatUrl(format: JSONObject, videoId: String): String? {
        val direct = format.optString("url").takeIf { it.isNotBlank() }
        val cipher = format.optString("signatureCipher").takeIf { it.isNotBlank() }
        val baseUrl = when {
            direct != null -> direct
            cipher != null -> {
                val params = cipher.split("&").mapNotNull {
                    val kv = it.split("=", limit = 2)
                    if (kv.size == 2) {
                        kv[0] to Uri.decode(kv[1])
                    } else {
                        null
                    }
                }.toMap()
                val s = params["s"] ?: return null
                val sp = params["sp"] ?: return null
                val u = params["url"] ?: return null
                val sig = runCatching {
                    YoutubeJavaScriptPlayerManager.deobfuscateSignature(videoId, s)
                }.getOrNull() ?: return null
                val sep = if (u.contains("?")) "&" else "?"
                "$u$sep$sp=${Uri.encode(sig)}"
            }
            else -> return null
        }
        return runCatching {
            YoutubeJavaScriptPlayerManager
                .getUrlWithThrottlingParameterDeobfuscated(videoId, baseUrl)
        }.getOrDefault(baseUrl)
    }

    private fun sapisidHash(cookie: String, origin: String): String? {
        val sapisid = Regex("(?:^|;\\s*)SAPISID=([^;]+)")
            .find(cookie)?.groupValues?.get(1) ?: return null
        val ts = System.currentTimeMillis() / 1000
        val hash = java.security.MessageDigest.getInstance("SHA-1")
            .digest("$ts $sapisid $origin".toByteArray())
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${ts}_$hash SAPISID1PHASH ${ts}_$hash SAPISID3PHASH ${ts}_$hash"
    }

    /** Bootstrap visitorData from sw.js_data (reference method). */
    private fun fetchVisitorData(): String? = try {
        val req = Request.Builder()
            .url("https://music.youtube.com/sw.js_data")
            .header("User-Agent", WEB_UA)
            .build()
        val text = http.newCall(req).execute().use { it.body?.string().orEmpty() }
        Regex("Cg[\\w-]{20,}").find(text)?.value
    } catch (_: Exception) {
        null
    }

    // ------------------------------------------------------------------
    // Tier 2: Piped exact videoId (reference fallback)
    // ------------------------------------------------------------------
    private fun pipedTier(videoId: String, quality: AudioQuality): TierResult {
        val req = Request.Builder()
            .url("https://pipedapi.kavin.rocks/streams/$videoId")
            .header("User-Agent", CHROME_UA)
            .build()
        val body = probeHttp.newCall(req).execute().use { r ->
            if (r.isSuccessful) r.body?.string().orEmpty() else ""
        }
        if (body.isBlank()) {
            pipedDeadUntilMs = System.currentTimeMillis() + 10 * 60_000
            throw IOException("Piped unavailable")
        }
        val arr = JSONObject(body).optJSONArray("audioStreams")
            ?: throw IOException("Piped: no audioStreams")
        val capBps = when (quality) {
            AudioQuality.HIGH -> Int.MAX_VALUE
            AudioQuality.NORMAL -> 192_000
            AudioQuality.DATA_SAVER -> 96_000
        }
        val candidates = mutableListOf<StreamCandidate>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val url = item.optString("url")
            if (url.isBlank()) continue
            val bitrate = item.optInt("bitrate", 128_000)
            candidates += StreamCandidate(
                url = url,
                userAgent = CHROME_UA,
                label = "Piped ${bitrate / 1000}kbps",
            )
        }
        val ordered = candidates.sortedByDescending {
            val br = it.label.filter { c -> c.isDigit() }.toIntOrNull() ?: 0
            if (br * 1000 > capBps) br - 100_000 else br
        }
        if (ordered.isEmpty()) throw IOException("Piped: empty")
        val probed = probeFirst(ordered, maxProbe = 3)
        if (probed.none { it.verified }) throw IOException("Piped probe failed")
        return TierResult(probed)
    }

    // ------------------------------------------------------------------
    // Tier 2: JioSaavn direct + mirror, strict match (reference fallback)
    // ------------------------------------------------------------------
    private fun saavnTier(song: Song): TierResult {
        val cleanTitle = cleanTitle(song.title)
        if (cleanTitle.isBlank()) throw IOException("Saavn: no title")
        val queries = listOf(
            listOf(cleanTitle, song.artist).filter { it.isNotBlank() }
                .joinToString(" "),
            cleanTitle,
        ).distinct()

        for (query in queries) {
            saavnDirect(query, cleanTitle, song.artist)?.let { return it }
        }
        for (query in queries) {
            saavnMirror(query, cleanTitle, song.artist)?.let { return it }
        }
        throw IOException("Saavn: no verified match")
    }

    private fun saavnDirect(
        query: String,
        cleanTitle: String,
        artist: String,
    ): TierResult? {
        val url = "https://www.jiosaavn.com/api.php?p=1&q=${Uri.encode(query)}" +
            "&_format=json&_marker=0&api_version=4&ctx=web6dot0&n=10" +
            "&__call=search.getResults"
        val body = getText(url) ?: return null
        val results = JSONObject(body).optJSONArray("results") ?: return null
        data class Cand(val title: String, val artist: String, val enc: String, val score: Int)
        val cands = mutableListOf<Cand>()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val title = decodeHtml(
                item.optString("title").ifBlank { item.optString("song") },
            )
            val more = item.optJSONObject("more_info")
            val enc = (more?.optString("encrypted_media_url").orEmpty()
                .ifBlank { item.optString("encrypted_media_url") })
                .replace("\\/", "/")
            if (enc.isBlank()) continue
            val artists = mutableListOf<String>()
            val map = more?.optJSONObject("artistMap")
            val arr = map?.optJSONArray("primary_artists")
                ?: map?.optJSONArray("artists")
            if (arr != null) {
                for (j in 0 until arr.length()) {
                    arr.optJSONObject(j)?.optString("name")
                        ?.takeIf { it.isNotBlank() }?.let { artists += it }
                }
            }
            more?.optString("singers")?.takeIf { it.isNotBlank() }
                ?.let { artists += it }
            item.optString("subtitle")?.takeIf { it.isNotBlank() }
                ?.let { artists += it }
            val candArtist = decodeHtml(artists.joinToString(", "))
            cands += Cand(
                title, candArtist, enc,
                matchScore(cleanTitle, artist, title, candArtist),
            )
        }
        for (cand in cands.filter { it.score >= 55 }
            .sortedByDescending { it.score }.take(3)) {
            val base = decryptSaavnUrl(cand.enc) ?: continue
            val variants = listOf(
                base.replace("_96.mp4", "_320.mp4").replace("_160.mp4", "_320.mp4"),
                base.replace("_96.mp4", "_160.mp4"),
                base,
            ).distinct()
            val candidates = variants.map { u ->
                StreamCandidate(
                    url = u,
                    userAgent = CHROME_UA,
                    label = "Saavn ${if (u.contains("_320.")) 320 else if (u.contains("_160.")) 160 else 96}kbps",
                )
            }
            val probed = probeFirst(candidates, maxProbe = 3)
            if (probed.any { it.verified }) return TierResult(probed)
        }
        return null
    }

    private fun saavnMirror(
        query: String,
        cleanTitle: String,
        artist: String,
    ): TierResult? {
        val url = "https://saavn.sumit.co/api/search/songs" +
            "?query=${Uri.encode(query)}&limit=10"
        val body = getText(url) ?: return null
        val results = JSONObject(body).optJSONObject("data")
            ?.optJSONArray("results") ?: return null
        data class Cand(val score: Int, val urls: List<String>)
        val cands = mutableListOf<Cand>()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val title = decodeHtml(item.optString("name"))
            val artistsObj = item.optJSONObject("artists")
            val arr = artistsObj?.optJSONArray("primary")
                ?: artistsObj?.optJSONArray("all")
            val names = mutableListOf<String>()
            if (arr != null) {
                for (j in 0 until arr.length()) {
                    arr.optJSONObject(j)?.optString("name")
                        ?.takeIf { it.isNotBlank() }?.let { names += it }
                }
            }
            val score = matchScore(cleanTitle, artist, title, names.joinToString(", "))
            val dl = item.optJSONArray("downloadUrl") ?: continue
            val urls = mutableListOf<String>()
            for (j in 0 until dl.length()) {
                val u = dl.optJSONObject(j)?.optString("url").orEmpty()
                    .replace("\\/", "/")
                if (u.isNotBlank()) urls += u
            }
            val ordered = urls.filter { it.contains("_320.") } +
                urls.filter { it.contains("_160.") } + urls.reversed()
            if (ordered.isNotEmpty()) cands += Cand(score, ordered.distinct())
        }
        for (cand in cands.filter { it.score >= 55 }
            .sortedByDescending { it.score }.take(3)) {
            val candidates = cand.urls.map { u ->
                StreamCandidate(
                    url = u,
                    userAgent = CHROME_UA,
                    label = "Saavn ${if (u.contains("_320.")) 320 else 160}kbps",
                )
            }
            val probed = probeFirst(candidates, maxProbe = 3)
            if (probed.any { it.verified }) return TierResult(probed)
        }
        return null
    }

    private fun getText(url: String): String? = try {
        val req = Request.Builder().url(url)
            .header("User-Agent", CHROME_UA).build()
        probeHttp.newCall(req).execute().use { r ->
            if (r.isSuccessful) r.body?.string()?.takeIf { it.isNotBlank() }
            else null
        }
    } catch (_: Exception) {
        null
    }

    /** DES-decrypt a JioSaavn encrypted media URL (reference method). */
    private fun decryptSaavnUrl(encrypted: String): String? = try {
        val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec("38346591".toByteArray(Charsets.UTF_8), "DES"),
        )
        String(
            cipher.doFinal(Base64.decode(encrypted.trim(), Base64.DEFAULT)),
            Charsets.UTF_8,
        ).trim()
    } catch (_: Exception) {
        null
    }

    private fun cleanTitle(title: String): String = title
        .replace(Regex("\\(.*?\\)|\\[.*?]"), " ")
        .replace(
            Regex("(?i)\\b(official|video|audio|lyric|lyrics|full song|hd|4k)\\b"),
            " ",
        )
        .replace(Regex("\\s+"), " ").trim()

    private fun decodeHtml(s: String): String = s
        .replace("&quot;", "\"").replace("&#039;", "'")
        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")

    /**
     * Strict title+artist match score (0-100), adapted from the
     * reference matcher: full title containment + token overlap +
     * artist overlap. Threshold 55 to accept.
     */
    private fun matchScore(
        wantTitle: String,
        wantArtist: String,
        candTitle: String,
        candArtist: String,
    ): Int {
        fun norm(s: String) = s.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ").trim()
        fun tokens(s: String) = norm(s).split(" ")
            .filter { it.length > 1 }.toSet()
        val wt = norm(wantTitle)
        val ct = norm(candTitle)
        if (wt.isBlank() || ct.isBlank()) return 0
        var score = 0
        if (ct == wt) score += 50
        else if (ct.contains(wt) || wt.contains(ct)) score += 42
        val wTokens = tokens(wantTitle)
        val cTokens = tokens(candTitle)
        if (wTokens.isNotEmpty()) {
            score += (40.0 * wTokens.intersect(cTokens).size / wTokens.size).toInt()
        }
        val wArtist = tokens(wantArtist)
        val cArtist = tokens(candArtist) + cTokens
        if (wArtist.isNotEmpty() && wArtist.intersect(cArtist).isNotEmpty()) {
            score += 20
        }
        // Penalise obvious wrong versions unless wanted.
        for (bad in listOf("remix", "cover", "karaoke", "instrumental", "sped")) {
            if (ct.contains(bad) && !wt.contains(bad)) score -= 25
        }
        return score.coerceIn(0, 100)
    }

    /** Warm the candidate cache for a queue neighbour (background). */
    fun preload(scope: CoroutineScope, song: Song, quality: AudioQuality) {
        if (song.isLocal || song.source != Song.SOURCE_YOUTUBE) return
        scope.launch(Dispatchers.IO) {
            runCatching { ExtractorRepo.resolveCandidates(song, quality) }
        }
    }
}

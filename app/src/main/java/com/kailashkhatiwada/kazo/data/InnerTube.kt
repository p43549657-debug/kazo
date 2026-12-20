package com.kailashkhatiwada.kazo.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Compact InnerTube player client, original Kazo code.
 *
 * Why this exists: NewPipe Extractor alone returned a stream URL that
 * ExoPlayer rejected with a source error on paras's phone (v1.1.0,
 * "Sahiba"). The fix is a multi-client fallback strategy: try several
 * YouTube client identities (ANDROID_VR, IOS, VISIONOS, ANDROID,
 * TVHTML5, WEB_REMIX) until one returns direct audio formats, and
 * probe-verify each stream URL with the matching client User-Agent
 * before handing it to ExoPlayer. NewPipe remains a further fallback
 * in ExtractorRepo.
 */

/** One playable stream candidate with the User-Agent its CDN expects. */
data class StreamCandidate(
    val url: String,
    val userAgent: String,
    val label: String, // e.g. "ANDROID_VR M4A 128kbps"
    val verified: Boolean = false,
)

object InnerTubeResolver {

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
        val useWebPoToken: Boolean = false,
    )

    private const val WEB_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:138.0) Gecko/20100101 Firefox/138.0"
    private const val API_YT = "https://www.youtube.com/youtubei/v1/"
    private const val API_YTM = "https://music.youtube.com/youtubei/v1/"

    // Client identities. Order matters:
    // ANDROID_VR and IOS return direct (non-ciphered) audio URLs and are
    // the most bot-resistant without login; WEB_REMIX is last because its
    // formats are often signature-ciphered / PO-token gated.
    private val CLIENTS = listOf(
        YtClient(
            "ANDROID_VR", "1.62.27", "28",
            "com.google.android.apps.youtube.vr.oculus/1.62.27 (Linux; U; Android 12; " +
                "en_US; Oculus Quest 3; Build/SQ3A.220605.009.A1; Cronet/136.0.7103.2)",
            API_YT, osName = "Android", osVersion = "12",
            deviceMake = "Oculus", deviceModel = "Quest 3",
        ),
        YtClient(
            "IOS", "20.22.3", "5",
            "com.google.ios.youtube/20.22.3 (iPhone16,2; U; CPU iOS 18_5 like Mac OS X;)",
            API_YT, osName = "iOS", osVersion = "18.5.0.22F76",
            deviceMake = "Apple", deviceModel = "iPhone16,2",
        ),
        YtClient(
            "VISIONOS", "1.02", "101",
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 " +
                "(KHTML, like Gecko) Version/26.0 Safari/605.1.15",
            API_YT, osName = "visionOS", osVersion = "26.5.23O471",
            deviceMake = "Apple", deviceModel = "RealityDevice17,1",
        ),
        YtClient(
            "ANDROID", "20.22.38", "3",
            "com.google.android.youtube/20.22.38 (Linux; U; Android 14) gzip",
            API_YT, osName = "Android", osVersion = "14", loginSupported = true,
        ),
        YtClient(
            "TVHTML5", "7.20260530.16.00", "7",
            "Mozilla/5.0(SMART-TV; Linux; Tizen 4.0.0.2) AppleWebkit/605.1.15 " +
                "(KHTML, like Gecko) SamsungBrowser/9.2 TV Safari/605.1.15",
            API_YT, origin = "https://www.youtube.com", loginSupported = true,
        ),
        YtClient(
            "WEB_REMIX", "1.20260530.01.00", "67", WEB_UA,
            API_YTM, origin = "https://music.youtube.com",
            loginSupported = true, useWebPoToken = true,
        ),
    )

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    private val probeHttp = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /** Extract an 11-char video id from a watch/music/short URL or raw id. */
    fun extractVideoId(input: String): String? {
        val s = input.trim()
        if (s.matches(Regex("^[A-Za-z0-9_-]{11}$"))) return s
        return try {
            val uri = Uri.parse(s)
            val v = uri.getQueryParameter("v")
            when {
                !v.isNullOrBlank() -> v
                uri.host?.contains("youtu.be") == true ->
                    uri.pathSegments.firstOrNull()
                uri.pathSegments.firstOrNull() in listOf("shorts", "embed", "live") ->
                    uri.pathSegments.getOrNull(1)
                else -> Regex("^[A-Za-z0-9_-]{11}$").find(s)?.value
            }?.takeIf { it.matches(Regex("^[A-Za-z0-9_-]{11}$")) }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Probe a stream URL: ranged GET of 2 bytes with the
     * client User-Agent. Returns HTTP status, or -1 on network failure.
     * A URL that fails this probe is exactly what produced ExoPlayer's
     * "Source error" in v1.1.0, so we never hand those over unverified
     * while a verified alternative exists.
     */
    fun probeStatus(url: String, userAgent: String): Int {
        if (url.startsWith("file://") || url.startsWith("content://")) return 200
        return try {
            val req = Request.Builder().url(url).get()
                .header("User-Agent", userAgent)
                .header("Range", "bytes=0-1")
                .build()
            probeHttp.newCall(req).execute().use { it.code }
        } catch (_: Exception) {
            -1
        }
    }

    fun probeOk(url: String, userAgent: String): Boolean =
        probeStatus(url, userAgent) in listOf(200, 206)

    /** User-Agent matching the client that minted a googlevideo URL
     *  (the `c=` query parameter). */
    fun userAgentForStreamUrl(url: String): String {
        val c = try {
            Uri.parse(url).getQueryParameter("c")?.uppercase().orEmpty()
        } catch (_: Exception) {
            ""
        }
        return when {
            c == "IOS" -> CLIENTS.first { it.name == "IOS" }.userAgent
            c == "ANDROID_VR" -> CLIENTS.first { it.name == "ANDROID_VR" }.userAgent
            c == "VISIONOS" -> CLIENTS.first { it.name == "VISIONOS" }.userAgent
            c.startsWith("ANDROID") ->
                "com.google.android.youtube/19.29.37 (Linux; U; Android 14) gzip"
            else -> WEB_UA
        }
    }

    private fun contextJson(client: YtClient, visitorData: String?): JSONObject {
        val c = JSONObject()
            .put("clientName", client.name)
            .put("clientVersion", client.version)
            .put("gl", "NP")
            .put("hl", "en")
        client.osName?.let { c.put("osName", it) }
        client.osVersion?.let { c.put("osVersion", it) }
        client.deviceMake?.let { c.put("deviceMake", it) }
        client.deviceModel?.let { c.put("deviceModel", it) }
        if (!visitorData.isNullOrBlank()) c.put("visitorData", visitorData)
        return JSONObject().put("client", c)
    }

    private fun sapisidHash(cookie: String, origin: String): String? {
        val sapisid = Regex("(?:^|;\\s*)(?:SAPISID|__Secure-3PAPISID)=([^;]+)")
            .find(cookie)?.groupValues?.get(1) ?: return null
        val ts = System.currentTimeMillis() / 1000
        val hash = java.security.MessageDigest.getInstance("SHA-1")
            .digest("$ts $sapisid $origin".toByteArray())
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${ts}_$hash SAPISID1PHASH ${ts}_$hash SAPISID3PHASH ${ts}_$hash"
    }

    private fun postJson(
        client: YtClient,
        endpoint: String,
        body: JSONObject,
        cookie: String,
    ): JSONObject {
        val builder = Request.Builder()
            .url(client.apiBase + endpoint + "?prettyPrint=false")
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
        http.newCall(builder.build()).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException("${client.name} HTTP ${resp.code}")
            }
            return JSONObject(text)
        }
    }

    /** Fetch a fresh visitorData (helps avoid bot walls). Best-effort. */
    private fun fetchVisitorData(cookie: String): String? = try {
        val web = CLIENTS.first { it.name == "WEB_REMIX" }
        val body = JSONObject().put("context", contextJson(web, null))
        val resp = postJson(web, "visitor_id", body, cookie)
        resp.optJSONObject("responseContext")?.optString("visitorData")
            ?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

    private data class Format(
        val url: String,
        val mimeType: String,
        val bitrate: Int,
        val itag: Int,
    )

    private fun orderFormats(formats: List<Format>, quality: AudioQuality): List<Format> {
        fun rank(f: Format): Int = when {
            f.mimeType.contains("mp4") || f.mimeType.contains("m4a") ||
                f.mimeType.contains("aac") -> 0
            f.mimeType.contains("webm") || f.mimeType.contains("opus") -> 1
            else -> 2
        }
        val byFormat = formats.sortedWith(
            compareBy<Format> { rank(it) }.thenByDescending { it.bitrate },
        )
        return when (quality) {
            AudioQuality.HIGH -> byFormat
            AudioQuality.NORMAL ->
                byFormat.filter { it.bitrate in 1..192_000 } + byFormat
            AudioQuality.DATA_SAVER ->
                byFormat.filter { it.bitrate > 0 }.sortedBy { it.bitrate } + byFormat
        }.distinctBy { it.url }
    }

    /**
     * Try each InnerTube client until one returns probe-verified audio
     * candidates. Returns verified candidates first, then unverified ones
     * from the best client as a last resort. [diagnostics] collects a
     * per-client failure summary for the error banner. [onVisitorData]
     * persists any visitorData the server hands back.
     */
    suspend fun resolve(
        videoId: String,
        quality: AudioQuality,
        cookie: String,
        visitorData: String,
        poToken: String,
        diagnostics: MutableList<String>,
        onVisitorData: (String) -> Unit,
    ): List<StreamCandidate> = withContext(Dispatchers.IO) {
        var visitor = visitorData.takeIf { it.isNotBlank() }
        if (visitor == null) {
            visitor = fetchVisitorData(cookie)
            visitor?.let(onVisitorData)
        }
        var botBlocks = 0
        var unverifiedFallback: List<StreamCandidate> = emptyList()

        for (client in CLIENTS) {
            if (cookie.isBlank() && botBlocks >= 2 && client.name == "WEB_REMIX") {
                diagnostics += "WEB_REMIX skipped (bot-blocked)"
                continue
            }
            try {
                val body = JSONObject()
                    .put("context", contextJson(client, visitor))
                    .put("videoId", videoId)
                    .put("contentCheckOk", true)
                    .put("racyCheckOk", true)
                if (client.useWebPoToken && poToken.isNotBlank()) {
                    body.put(
                        "serviceIntegrityDimensions",
                        JSONObject().put("poToken", poToken),
                    )
                }
                val resp = postJson(client, "player", body, cookie)
                resp.optJSONObject("responseContext")
                    ?.optString("visitorData")?.takeIf { it.isNotBlank() }
                    ?.let { onVisitorData(it); visitor = it }

                val playability = resp.optJSONObject("playabilityStatus")
                val status = playability?.optString("status").orEmpty()
                if (status != "OK") {
                    val reason = playability?.optString("reason").orEmpty()
                    if (status == "LOGIN_REQUIRED" ||
                        reason.contains("not a bot", ignoreCase = true)
                    ) botBlocks++
                    diagnostics += "${client.name}: $status ${reason.take(80)}".trim()
                    continue
                }
                val streaming = resp.optJSONObject("streamingData")
                if (streaming == null) {
                    diagnostics += "${client.name}: no streamingData"
                    continue
                }
                val formats = mutableListOf<Format>()
                fun collect(arr: JSONArray?) {
                    if (arr == null) return
                    for (i in 0 until arr.length()) {
                        val f = arr.optJSONObject(i) ?: continue
                        val mime = f.optString("mimeType")
                        val url = f.optString("url")
                        // signatureCipher-only formats need deciphering;
                        // other clients return direct URLs, so skip them.
                        if (mime.startsWith("audio/") && url.isNotBlank()) {
                            formats += Format(
                                url, mime,
                                f.optInt("bitrate", 0), f.optInt("itag", 0),
                            )
                        }
                    }
                }
                collect(streaming.optJSONArray("adaptiveFormats"))
                collect(streaming.optJSONArray("formats"))
                if (formats.isEmpty()) {
                    diagnostics += "${client.name}: no direct audio formats"
                    continue
                }
                val ordered = orderFormats(formats, quality)
                val candidates = ordered.map { f ->
                    val kind = when {
                        f.mimeType.contains("opus") -> "Opus"
                        f.mimeType.contains("mp4") -> "M4A"
                        else -> "Audio"
                    }
                    StreamCandidate(
                        url = f.url,
                        userAgent = client.userAgent,
                        label = "${client.name} $kind ${f.bitrate / 1000}kbps",
                    )
                }
                // Probe-verify: only verified URLs go first.
                val verified = mutableListOf<StreamCandidate>()
                val probeNotes = mutableListOf<String>()
                for (cand in candidates.take(4)) {
                    val code = probeStatus(cand.url, cand.userAgent)
                    if (code == 200 || code == 206) {
                        verified += cand.copy(verified = true)
                        if (verified.size >= 2) break
                    } else {
                        probeNotes += "probe HTTP $code"
                    }
                }
                if (verified.isNotEmpty()) {
                    return@withContext verified +
                        candidates.filter { c -> verified.none { it.url == c.url } }
                }
                diagnostics += "${client.name}: formats returned but " +
                    probeNotes.distinct().joinToString(", ").ifBlank { "probe failed" }
                if (unverifiedFallback.isEmpty()) unverifiedFallback = candidates
            } catch (e: Exception) {
                diagnostics += "${client.name}: ${e.message?.take(100) ?: e.toString()}"
            }
        }
        unverifiedFallback
    }
}

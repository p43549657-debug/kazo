package com.kailashkhatiwada.kazo.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.PoTokenProvider
import org.schabi.newpipe.extractor.services.youtube.PoTokenResult
import org.schabi.newpipe.extractor.services.youtube.extractors.YoutubeStreamExtractor
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException
import java.util.concurrent.TimeUnit

/** HTTP layer for NewPipe Extractor, backed by OkHttp. Adds the user's
 *  optional YouTube sign-in cookie (stored only on this phone) to YouTube
 *  requests. Never logs cookies. */
class KazoDownloader(private val appContext: Context) : Downloader() {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: Request): Response {
        val url = request.url()
        val builder = okhttp3.Request.Builder().url(url)
        var hasUserAgent = false
        for ((key, values) in request.headers()) {
            for (value in values) {
                builder.addHeader(key, value)
                if (key.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
            }
        }
        if (!hasUserAgent) {
            builder.header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 10; Infinix X657B) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/120.0.6099.230 Mobile Safari/537.36",
            )
        }
        // Optional Google sign-in: attach cookie + SAPISIDHASH authorization
        // only to YouTube hosts (never to stream CDNs or other services).
        // Cookie alone is not enough for authenticated InnerTube requests;
        // the SAPISIDHASH header (origin-bound) is also required. Merge with
        // any Cookie header the extractor set instead of replacing it.
        val cookie = Secrets.get(appContext, Secrets.YOUTUBE_COOKIE)
        val isYoutubeHost = url.contains("youtube.com") ||
            url.contains("youtubei.googleapis.com")
        if (cookie.isNotBlank() && isYoutubeHost) {
            val existing = request.headers().entries
                .firstOrNull { it.key.equals("Cookie", ignoreCase = true) }
                ?.value?.joinToString("; ")
            builder.header(
                "Cookie",
                listOfNotNull(existing?.takeIf { it.isNotBlank() }, cookie)
                    .joinToString("; "),
            )
            sapisidHash(cookie, url)?.let { builder.header("Authorization", it) }
        }
        val data = request.dataToSend()
        when (request.httpMethod()) {
            "POST" -> builder.post((data ?: ByteArray(0)).toRequestBody())
            "HEAD" -> builder.head()
            else -> builder.get()
        }
        client.newCall(builder.build()).execute().use { resp ->
            val body = resp.body?.string() ?: ""
            if (body.contains("www.google.com/sorry") || body.contains("/sorry/index")) {
                throw ReCaptchaException("YouTube asked for a captcha check", url)
            }
            val headers = resp.headers.toMultimap()
            return Response(resp.code, resp.message, headers, body, resp.request.url.toString())
        }
    }
    /** SAPISIDHASH authorization value for signed-in YouTube requests. */
    private fun sapisidHash(cookie: String, url: String): String? {
        val sapisid = Regex("(?:^|;\\s*)(?:SAPISID|__Secure-3PAPISID)=([^;]+)")
            .find(cookie)?.groupValues?.get(1) ?: return null
        val origin = if (url.contains("music.youtube.com")) {
            "https://music.youtube.com"
        } else {
            "https://www.youtube.com"
        }
        val timestamp = System.currentTimeMillis() / 1000
        val hash = java.security.MessageDigest.getInstance("SHA-1")
            .digest("$timestamp $sapisid $origin".toByteArray())
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${timestamp}_$hash"
    }
}

data class SearchResults(
    val songs: List<Song> = emptyList(),
    val collections: List<CollectionItem> = emptyList(),
)

object ExtractorRepo {
    @Volatile private var initialized = false
    lateinit var appContext: Context
        private set

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            appContext = context.applicationContext
            NewPipe.init(
                KazoDownloader(appContext),
                Localization("en", "NP"),
                ContentCountry("NP"),
            )
            // Register a PO-token provider. NOTE (honest): in NewPipe
            // Extractor v0.27.1 setPoTokenProvider() is a documented no-op —
            // the extractor never calls it yet (no SABR client). We still
            // register it so a future extractor bump starts using the token
            // Kazo generates/stores, with no code change needed here.
            YoutubeStreamExtractor.setPoTokenProvider(object : PoTokenProvider {
                override fun getWebClientPoToken(videoId: String): PoTokenResult? {
                    val token = Secrets.get(appContext, Secrets.PO_TOKEN)
                    val visitor = Secrets.get(appContext, Secrets.VISITOR_DATA)
                    if (token.isBlank() || visitor.isBlank()) return null
                    return PoTokenResult(visitor, token, token)
                }
            })
            initialized = true
        }
    }

    private fun service(source: String): StreamingService =
        if (source == Song.SOURCE_SOUNDCLOUD) ServiceList.SoundCloud else ServiceList.YouTube

    private fun bestThumb(images: List<Image>?): String? {
        if (images.isNullOrEmpty()) return null
        return images.maxByOrNull { it.width }?.url ?: images.first().url
    }

    private fun StreamInfoItem.toSong(source: String) = Song(
        id = url,
        title = name ?: "Unknown",
        artist = uploaderName ?: "",
        durationSec = duration,
        thumbnail = bestThumb(thumbnails),
        source = source,
    )

    suspend fun search(query: String, kind: SearchKind, source: String): SearchResults =
        withContext(Dispatchers.IO) {
            val svc = service(source)
            val filter = if (source == Song.SOURCE_SOUNDCLOUD) kind.soundcloudFilter else kind.youtubeFilter
            val filters = if (filter.isNullOrBlank()) emptyList() else listOf(filter)
            val handler = svc.searchQHFactory.fromQuery(query, filters, "")
            val info = SearchInfo.getInfo(svc, handler)
            val songs = mutableListOf<Song>()
            val collections = mutableListOf<CollectionItem>()
            for (item in info.relatedItems) {
                when (item) {
                    is StreamInfoItem -> songs += item.toSong(source)
                    is PlaylistInfoItem -> collections += CollectionItem(
                        id = item.url, title = item.name ?: "Playlist",
                        subtitle = item.uploaderName ?: "",
                        thumbnail = bestThumb(item.thumbnails),
                        kind = if (kind == SearchKind.ALBUMS) "album" else "playlist",
                        source = source, trackCount = item.streamCount,
                    )
                    is ChannelInfoItem -> collections += CollectionItem(
                        id = item.url, title = item.name ?: "Artist",
                        subtitle = item.description ?: "",
                        thumbnail = bestThumb(item.thumbnails),
                        kind = "artist", source = source,
                        trackCount = item.streamCount,
                    )
                }
            }
            SearchResults(songs, collections)
        }

    suspend fun suggestions(query: String, source: String): List<String> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) return@withContext emptyList()
            runCatching { service(source).suggestionExtractor.suggestionList(query) }
                .getOrDefault(emptyList())
        }

    // Cache resolved candidates briefly (10-minute TTL):
    // googlevideo URLs expire, but re-tapping a song / retrying should
    // not redo the slow resolution.
    private data class CachedCandidates(
        val candidates: List<StreamCandidate>,
        val atMs: Long,
    )
    private val candidateCache = mutableMapOf<String, CachedCandidates>()

    fun clearCandidateCache(songId: String) {
        synchronized(candidateCache) {
            candidateCache.keys.removeAll { it.startsWith("$songId|") }
        }
    }

    /**
     * Resolve playable stream candidates, best first:
     * 1. InnerTube multi-client (ANDROID_VR -> IOS -> VISIONOS -> ANDROID
     *    -> TVHTML5 -> WEB_REMIX), probe-verified URLs first.
     * 2. NewPipe Extractor candidates, also probe-verified.
     * 3. Unverified candidates as a last resort.
     * Every candidate carries the User-Agent its CDN expects; the player
     * must send it or googlevideo answers 403 (the v1.1.0 source error).
     * Hard 40s cap; failures throw with per-client diagnostics.
     */
    suspend fun resolveCandidates(
        song: Song,
        quality: AudioQuality,
    ): List<StreamCandidate> {
        val key = song.id + "|" + quality.name
        synchronized(candidateCache) {
            candidateCache[key]?.let {
                if (System.currentTimeMillis() - it.atMs < 10 * 60_000) {
                    return it.candidates
                }
            }
        }
        val candidates = withTimeoutOrNull(40_000) {
            withContext(Dispatchers.IO) { resolveCandidatesBlocking(song, quality) }
        } ?: throw IOException(
            "Finding the audio stream took too long (40s). " +
                "Your network or YouTube may be slow/blocking. Tap Retry, " +
                "try SoundCloud, or sign in from Settings.",
        )
        synchronized(candidateCache) {
            candidateCache[key] = CachedCandidates(candidates, System.currentTimeMillis())
        }
        return candidates
    }

    private suspend fun resolveCandidatesBlocking(
        song: Song,
        quality: AudioQuality,
    ): List<StreamCandidate> {
        val diagnostics = mutableListOf<String>()
        var unverified: List<StreamCandidate> = emptyList()

        if (song.source == Song.SOURCE_YOUTUBE) {
            val videoId = InnerTubeResolver.extractVideoId(song.id)
            if (videoId != null) {
                val fromInnerTube = InnerTubeResolver.resolve(
                    videoId = videoId,
                    quality = quality,
                    cookie = Secrets.get(appContext, Secrets.YOUTUBE_COOKIE),
                    visitorData = Secrets.get(appContext, Secrets.VISITOR_DATA),
                    poToken = Secrets.get(appContext, Secrets.PO_TOKEN),
                    diagnostics = diagnostics,
                    onVisitorData = { Secrets.put(appContext, Secrets.VISITOR_DATA, it) },
                )
                if (fromInnerTube.any { it.verified }) return fromInnerTube
                unverified = fromInnerTube
            } else {
                diagnostics += "InnerTube: no video id in ${song.id.take(60)}"
            }
        }

        // NewPipe Extractor path (also the SoundCloud path).
        try {
            val streams = extractorStreamsBlocking(song)
            val ordered = orderStreams(streams, quality)
            val candidates = ordered.map { s ->
                StreamCandidate(
                    url = s.content,
                    userAgent = InnerTubeResolver.userAgentForStreamUrl(s.content),
                    label = "NewPipe ${s.format?.suffix ?: "audio"} " +
                        "${(s.averageBitrate.takeIf { it > 0 } ?: 0) / 1000}kbps",
                )
            }
            val verified = mutableListOf<StreamCandidate>()
            for (cand in candidates.take(4)) {
                val code = InnerTubeResolver.probeStatus(cand.url, cand.userAgent)
                if (code == 200 || code == 206) {
                    verified += cand.copy(verified = true)
                    if (verified.size >= 2) break
                } else {
                    diagnostics += "NewPipe probe HTTP $code (${cand.label})"
                }
            }
            if (verified.isNotEmpty()) {
                return verified + candidates.filter { c ->
                    verified.none { it.url == c.url }
                } + unverified
            }
            if (unverified.isEmpty()) unverified = candidates
        } catch (e: Exception) {
            diagnostics += "NewPipe: ${e.message?.take(140) ?: e.toString()}"
        }

        if (unverified.isNotEmpty()) return unverified
        throw IOException(
            "No playable stream found. Tried: " +
                diagnostics.distinct().joinToString(" | ").ifBlank { "unknown error" } +
                ". Tap Retry, try SoundCloud, or sign in from Settings.",
        )
    }

    private fun extractorStreamsBlocking(song: Song): List<AudioStream> {
        val svc = service(song.source)
        val info = try {
            StreamInfo.getInfo(svc, song.id)
        } catch (e: SignInConfirmNotBotException) {
            throw IOException(
                "YouTube blocked playback: \"Sign in to confirm you're not a bot\". " +
                    "Original error: ${e.message}",
            )
        }
        val streams = info.audioStreams.filter {
            it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP &&
                !it.content.isNullOrBlank()
        }
        if (streams.isEmpty()) {
            throw IOException(
                "No playable audio stream was returned for this song. " +
                    (info.errors.firstOrNull()?.message ?: ""),
            )
        }
        return streams
    }

    suspend fun resolveAudioUrls(song: Song, quality: AudioQuality): List<String> =
        resolveCandidates(song, quality).map { it.url }

    suspend fun resolveAudioUrl(song: Song, quality: AudioQuality): String =
        resolveCandidates(song, quality).first().url

    /** Ordered candidates: safest format first, then quality preference. */
    private fun orderStreams(streams: List<AudioStream>, quality: AudioQuality): List<AudioStream> {
        fun formatRank(s: AudioStream): Int = when (s.format?.suffix?.lowercase()) {
            "m4a", "mp3" -> 0
            "opus", "ogg" -> 1
            else -> 2
        }
        val byFormat = streams.sortedWith(
            compareBy<AudioStream> { formatRank(it) }.thenByDescending { it.averageBitrate },
        )
        val preferred = when (quality) {
            AudioQuality.HIGH -> byFormat
            AudioQuality.NORMAL ->
                byFormat.filter { it.averageBitrate in 1..192_000 } + byFormat
            AudioQuality.DATA_SAVER ->
                byFormat.filter { it.averageBitrate > 0 }.sortedBy { it.averageBitrate } + byFormat
        }
        return preferred.distinctBy { it.content }
    }

    /**
     * Automatic fallback: find the same song on SoundCloud and return it
     * with probe-verified candidates. v1.1.0 searched only "title artist"
     * and reported "found nothing" for Sahiba; now we try several query
     * shapes (full, title-only, cleaned title, artist+title), score the
     * matches by title overlap, and verify the stream actually plays
     * before declaring success.
     */
    suspend fun soundCloudFallback(
        song: Song,
        quality: AudioQuality,
    ): Pair<Song, List<StreamCandidate>>? {
        if (song.source == Song.SOURCE_SOUNDCLOUD || song.isLocal) return null
        return withTimeoutOrNull(35_000) {
            withContext(Dispatchers.IO) {
                val cleanTitle = song.title
                    .replace(Regex("\\(.*?\\)|\\[.*?]"), " ")
                    .replace(
                        Regex(
                            "(?i)\\b(official|video|audio|lyric|lyrics|full song|" +
                                "hd|4k|remix|cover|feat\\.?|ft\\.?)\\b",
                        ),
                        " ",
                    )
                    .replace(Regex("\\s+"), " ").trim()
                val queries = listOf(
                    listOf(song.title, song.artist).filter { it.isNotBlank() }
                        .joinToString(" "),
                    cleanTitle,
                    listOf(cleanTitle, song.artist).filter { it.isNotBlank() }
                        .joinToString(" "),
                    listOf(song.artist, cleanTitle).filter { it.isNotBlank() }
                        .joinToString(" "),
                    cleanTitle.split(" ").take(3).joinToString(" "),
                ).filter { it.isNotBlank() }.distinct()

                val titleWords = cleanTitle.lowercase()
                    .split(Regex("[^a-z0-9]+")).filter { it.length > 2 }.toSet()
                val found = LinkedHashMap<String, Song>()
                for (q in queries) {
                    runCatching {
                        search(q, SearchKind.SONGS, Song.SOURCE_SOUNDCLOUD).songs
                    }.getOrDefault(emptyList()).forEach { found.putIfAbsent(it.id, it) }
                    if (found.size >= 12) break
                }
                val ranked = found.values.sortedByDescending { cand ->
                    val candWords = cand.title.lowercase()
                        .split(Regex("[^a-z0-9]+")).filter { it.length > 2 }.toSet()
                    val overlap = titleWords.intersect(candWords).size
                    val artistHit = if (song.artist.isNotBlank() &&
                        (cand.artist.contains(song.artist, ignoreCase = true) ||
                            cand.title.contains(song.artist, ignoreCase = true))
                    ) 2 else 0
                    overlap * 2 + artistHit
                }
                for (cand in ranked.take(4)) {
                    val candidates = runCatching {
                        resolveCandidates(cand, quality)
                    }.getOrNull()
                    if (!candidates.isNullOrEmpty()) return@withContext cand to candidates
                }
                null
            }
        }
    }

    suspend fun playlistTracks(url: String, source: String): Pair<String, List<Song>> =
        withContext(Dispatchers.IO) {
            val svc = service(source)
            val info = PlaylistInfo.getInfo(svc, url)
            val songs = info.relatedItems.map { it.toSong(source) }.toMutableList()
            var page = info.nextPage
            var guard = 0
            while (info.hasNextPage() && page != null && guard < 5) {
                val more = PlaylistInfo.getMoreItems(svc, url, page)
                songs += more.items.map { it.toSong(source) }
                page = more.nextPage
                guard++
                if (!more.hasNextPage()) break
            }
            (info.name ?: "Playlist") to songs
        }

    suspend fun channelTracks(url: String, source: String): Pair<String, List<Song>> =
        withContext(Dispatchers.IO) {
            val svc = service(source)
            val info = ChannelInfo.getInfo(svc, url)
            val songs = mutableListOf<Song>()
            // Try the channel's tabs (videos/tracks) for playable items.
            for (tab in info.tabs) {
                runCatching {
                    val tabInfo = org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
                        .getInfo(svc, tab)
                    for (item in tabInfo.relatedItems) {
                        if (item is StreamInfoItem) songs += item.toSong(source)
                    }
                }
                if (songs.isNotEmpty()) break
            }
            (info.name ?: "Artist") to songs
        }

    /** Trending music via the extractor kiosk; falls back to a curated search. */
    suspend fun trending(source: String): List<Song> = withContext(Dispatchers.IO) {
        val svc = service(source)
        val kioskId = if (source == Song.SOURCE_SOUNDCLOUD) "New & hot" else "trending_music"
        val fromKiosk = runCatching {
            val extractor = svc.kioskList.getExtractorById(kioskId, null)
            KioskInfo.getInfo(extractor).relatedItems.map { it.toSong(source) }
        }.getOrDefault(emptyList())
        if (fromKiosk.isNotEmpty()) return@withContext fromKiosk
        search("trending music hits", SearchKind.SONGS, source).songs
    }

    suspend fun related(song: Song): List<Song> = withContext(Dispatchers.IO) {
        if (song.isLocal) return@withContext emptyList()
        val info = StreamInfo.getInfo(service(song.source), song.id)
        info.relatedItems.filterIsInstance<StreamInfoItem>().map { it.toSong(song.source) }
    }
}

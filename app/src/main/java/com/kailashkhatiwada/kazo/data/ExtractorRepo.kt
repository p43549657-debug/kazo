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

    // Cache resolved stream URLs briefly: googlevideo URLs expire, but
    // re-tapping a song / retrying should not redo the slow extraction.
    private data class CachedUrls(val urls: List<String>, val atMs: Long)
    private val urlCache = mutableMapOf<String, CachedUrls>()

    /**
     * Resolve playable audio stream URLs, best first (m4a/mp3 before
     * opus/webm, then quality). Hard 25s cap so the UI can never spin
     * forever; on timeout/failure the real error is thrown for display.
     */
    suspend fun resolveAudioUrls(song: Song, quality: AudioQuality): List<String> {
        val key = song.id + "|" + quality.name
        synchronized(urlCache) {
            urlCache[key]?.let {
                if (System.currentTimeMillis() - it.atMs < 25 * 60_000) return it.urls
            }
        }
        val urls = withTimeoutOrNull(25_000) {
            withContext(Dispatchers.IO) { resolveAudioUrlsBlocking(song, quality) }
        } ?: throw IOException(
            "Finding the audio stream took too long (25s). " +
                "Your network or YouTube may be slow/blocking. Tap Retry, " +
                "try SoundCloud, or sign in from Settings.",
        )
        synchronized(urlCache) { urlCache[key] = CachedUrls(urls, System.currentTimeMillis()) }
        return urls
    }

    suspend fun resolveAudioUrl(song: Song, quality: AudioQuality): String =
        resolveAudioUrls(song, quality).first()

    private fun resolveAudioUrlsBlocking(song: Song, quality: AudioQuality): List<String> {
        val svc = service(song.source)
        val info = try {
            StreamInfo.getInfo(svc, song.id)
        } catch (e: SignInConfirmNotBotException) {
            throw IOException(
                "YouTube blocked playback: \"Sign in to confirm you're not a bot\". " +
                    "Try: sign in from Settings, switch network, or play from SoundCloud. " +
                    "Original error: ${e.message}",
            )
        }
        val streams = info.audioStreams.filter {
            it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && !it.content.isNullOrBlank()
        }
        if (streams.isEmpty()) {
            throw IOException(
                "No playable audio stream was returned for this song. " +
                    (info.errors.firstOrNull()?.message ?: ""),
            )
        }
        return orderStreams(streams, quality).map { it.content }.distinct()
    }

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

    /** Automatic fallback: find the same song on SoundCloud. */
    suspend fun soundCloudFallback(song: Song): Song? {
        if (song.source == Song.SOURCE_SOUNDCLOUD || song.isLocal) return null
        val query = listOf(song.title, song.artist).filter { it.isNotBlank() }
            .joinToString(" ")
        return withTimeoutOrNull(20_000) {
            runCatching {
                search(query, SearchKind.SONGS, Song.SOURCE_SOUNDCLOUD).songs.firstOrNull()
            }.getOrNull()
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

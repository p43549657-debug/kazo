package com.kailashkhatiwada.kazo.player

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.kailashkhatiwada.kazo.MainActivity
import com.kailashkhatiwada.kazo.R
import com.kailashkhatiwada.kazo.data.AudioQuality
import com.kailashkhatiwada.kazo.data.ExtractorRepo
import com.kailashkhatiwada.kazo.data.HistoryEntity
import com.kailashkhatiwada.kazo.data.Integrations
import com.kailashkhatiwada.kazo.data.KazoDatabase
import com.kailashkhatiwada.kazo.data.SettingsStore
import com.kailashkhatiwada.kazo.data.Song
import com.kailashkhatiwada.kazo.data.InnerTubeResolver
import com.kailashkhatiwada.kazo.data.PlaybackResolver
import com.kailashkhatiwada.kazo.data.StreamCandidate
import com.kailashkhatiwada.kazo.data.StatEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import java.io.File

/**
 * Background playback service. Owns ExoPlayer + media session, so playback
 * continues with the screen off, with notification / lock-screen / Bluetooth
 * / headset controls, and Android Auto browsing (liked, recent, playlists,
 * downloads).
 *
 * Queue items arrive as MediaItems whose mediaId is the song page URL (or
 * local URI) and whose metadata extras carry the Song JSON. This service
 * resolves the real audio stream URL just before playback.
 */
class PlayerService : MediaLibraryService() {

    private var mediaSession: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var lastScrobbledId: String? = null
    private var playStartedAtMs: Long = 0
    private var currentSongForStats: Song? = null
    private var resolveJob: Job? = null
    private val candidateQueue = mutableMapOf<String, ArrayDeque<StreamCandidate>>()
    private val fallbackTried = mutableSetOf<String>()
    private val retryTried = mutableSetOf<String>()

    companion object {
        const val ACTION_TOGGLE = "com.kailashkhatiwada.kazo.action.TOGGLE"
        const val ACTION_NEXT = "com.kailashkhatiwada.kazo.action.NEXT"
        const val ACTION_PREV = "com.kailashkhatiwada.kazo.action.PREV"

        private val _lastError = MutableStateFlow<String?>(null)
        val lastError: StateFlow<String?> = _lastError
        fun clearError() { _lastError.value = null; _status.value = null }
        fun reportError(message: String) { _lastError.value = message }

        /** Stream URL -> User-Agent registry filled by the resolver. */
        val urlUserAgents = java.util.concurrent.ConcurrentHashMap<String, String>()

        /** Human-readable loading status ("Finding audio stream…", etc.)
         *  shown in mini player / Now Playing instead of a bare spinner. */
        private val _status = MutableStateFlow<String?>(null)
        val status: StateFlow<String?> = _status
        fun reportStatus(message: String?) { _status.value = message }
    }

    override fun onCreate() {
        super.onCreate()
        ExtractorRepo.init(this)
        val httpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        val upstreamFactory = DefaultDataSource.Factory(
            this,
            OkHttpDataSource.Factory(httpClient)
                .setUserAgent(
                    "com.google.android.apps.youtube.vr.oculus/1.62.27 (Linux; U; " +
                        "Android 12; en_US; Oculus Quest 3; Build/SQ3A.220605.009.A1; " +
                        "Cronet/136.0.7103.2)",
                ),
        )
        // Each resolved stream carries the User-Agent of the
        // client that minted it; googlevideo rejects mismatched agents
        // with 403, which ExoPlayer reports as a bare "Source error".
        val dataSourceFactory = ResolvingDataSource.Factory(upstreamFactory) { spec ->
            val url = spec.uri.toString()
            val ua = urlUserAgents[url]
                ?: if (url.contains("googlevideo.com")) {
                    InnerTubeResolver.userAgentForStreamUrl(url)
                } else {
                    null
                }
            if (ua == null) {
                spec
            } else {
                val headers = HashMap(spec.httpRequestHeaders)
                headers["User-Agent"] = ua
                spec.buildUpon().setHttpRequestHeaders(headers).build()
            }
        }
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        val sessionActivity = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        mediaSession = MediaLibrarySession.Builder(this, player, LibraryCallback())
            .setSessionActivity(sessionActivity)
            .build()

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build(),
        )

        EqManager.attach(this, player.audioSessionId)
        player.addListener(playerListener)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaSession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> if (player.isPlaying) player.pause() else player.play()
            ACTION_NEXT -> player.seekToNextMediaItem()
            ACTION_PREV -> player.seekToPreviousMediaItem()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep playing in background; stop only if paused (battery friendly).
        if (!player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        recordListeningTime()
        EqManager.release()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        scope.cancel()
        super.onDestroy()
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            recordListeningTime()
            val song = songFromItem(mediaItem)
            currentSongForStats = song
            playStartedAtMs = System.currentTimeMillis()
            if (song != null) {
                ensureResolved(player.currentMediaItemIndex)
                // Background-preload the next track so transitions are
                // instant; only the tapped song blocks playback.
                val nextIndex = player.currentMediaItemIndex + 1
                if (nextIndex < player.mediaItemCount) {
                    songFromItem(player.getMediaItemAt(nextIndex))?.let { next ->
                        scope.launch(Dispatchers.IO) {
                            val q = SettingsStore(this@PlayerService)
                                .settings.first().quality
                            PlaybackResolver.preload(scope, next, q)
                        }
                    }
                }
                KazoWidgetProvider.update(this@PlayerService, song.title, song.artist, player.isPlaying)
                scope.launch(Dispatchers.IO) {
                    val dao = KazoDatabase.get(this@PlayerService).dao()
                    dao.insertHistory(HistoryEntity.of(song))
                    val existing = dao.statById(song.id)
                    dao.upsertStat(
                        StatEntity(
                            songId = song.id, title = song.title, artist = song.artist,
                            playCount = (existing?.playCount ?: 0) + 1,
                            totalListenedMs = existing?.totalListenedMs ?: 0,
                            lastPlayedAt = System.currentTimeMillis(),
                        ),
                    )
                    // Last.fm scrobble (only if user enabled + added own keys)
                    val settings = SettingsStore(this@PlayerService).settings.first()
                    if (settings.lastFmEnabled && lastScrobbledId != song.id) {
                        lastScrobbledId = song.id
                        runCatching { Integrations.lastFmScrobble(this@PlayerService, song) }
                    }
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val song = songFromItem(player.currentMediaItem)
            if (song != null) {
                KazoWidgetProvider.update(this@PlayerService, song.title, song.artist, isPlaying)
            }
            if (!isPlaying) recordListeningTime()
            else playStartedAtMs = System.currentTimeMillis()
        }

        override fun onPlayerError(error: PlaybackException) {
            val song = songFromItem(player.currentMediaItem)
            val detail = describePlayerError(error)
            if (song != null && !song.isLocal) {
                val next = synchronized(candidateQueue) {
                    candidateQueue[song.id]?.removeFirstOrNull()
                }
                if (next != null) {
                    reportStatus("That stream failed, trying ${next.label}…")
                    replaceCurrentUri(next)
                    return
                }
                // All candidates failed: drop the cache and re-resolve
                // fresh once (reference retry behaviour), then fall back.
                ExtractorRepo.clearCandidateCache(song.id)
                if (retryTried.add(song.id)) {
                    reportStatus("Stream failed, finding a fresh one…")
                    scope.launch(Dispatchers.IO) {
                        try {
                            val q = SettingsStore(this@PlayerService)
                                .settings.first().quality
                            val cand = resolveSongCandidate(song, q)
                            launch(Dispatchers.Main) { replaceCurrentUri(cand) }
                        } catch (e: Exception) {
                            if (fallbackTried.add(song.id)) {
                                trySoundCloudFallback(song, detail)
                            } else {
                                reportStatus(null)
                                _lastError.value =
                                    "Could not play \"${song.title}\": $detail"
                            }
                        }
                    }
                    return
                }
                if (fallbackTried.add(song.id)) {
                    trySoundCloudFallback(song, detail)
                    return
                }
            }
            reportStatus(null)
            _lastError.value =
                "Could not play \"${song?.title ?: "song"}\": $detail"
        }
    }

    /** Full error detail for the banner: code name, HTTP status, cause.
     *  v1.1.0 showed only "Source error", which hid the real cause. */
    private fun describePlayerError(error: PlaybackException): String {
        val parts = mutableListOf<String>()
        parts += error.errorCodeName
        var cause: Throwable? = error.cause
        var depth = 0
        while (cause != null && depth < 4) {
            when (cause) {
                is HttpDataSource.InvalidResponseCodeException ->
                    parts += "HTTP ${cause.responseCode} from stream server"
                is HttpDataSource.HttpDataSourceException ->
                    parts += "network: ${cause.message}"
                else -> cause.message?.takeIf { it.isNotBlank() }
                    ?.let { parts += it }
            }
            cause = cause.cause
            depth++
        }
        if (parts.size == 1) error.message?.let { parts += it }
        return parts.distinct().joinToString(" — ")
    }

    private fun recordListeningTime() {
        val song = currentSongForStats ?: return
        if (playStartedAtMs <= 0) return
        val listened = System.currentTimeMillis() - playStartedAtMs
        playStartedAtMs = System.currentTimeMillis()
        if (listened < 1000) return
        scope.launch(Dispatchers.IO) {
            val dao = KazoDatabase.get(this@PlayerService).dao()
            val existing = dao.statById(song.id) ?: return@launch
            dao.upsertStat(
                existing.copy(totalListenedMs = existing.totalListenedMs + listened),
            )
        }
    }

    private fun songFromItem(item: MediaItem?): Song? {
        if (item == null) return null
        val json = item.mediaMetadata.extras?.getString("song_json")
        Song.fromJson(json)?.let { return it }
        return Song(
            id = item.mediaId,
            title = item.mediaMetadata.title?.toString() ?: "Unknown",
            artist = item.mediaMetadata.artist?.toString() ?: "",
            thumbnail = item.mediaMetadata.artworkUri?.toString(),
        )
    }

    private fun localUri(song: Song): String? {
        val path = song.localPath?.takeIf { it.isNotBlank() } ?: return null
        return when {
            path.startsWith("content://") || path.startsWith("file://") ||
                path.startsWith("http") -> path
            path.startsWith("/") -> Uri.fromFile(File(path)).toString()
            else -> null
        }
    }

    /** Resolve one song to a playable candidate. Throws with a real
     *  message. Remaining candidates queue up for automatic retry. */
    private suspend fun resolveSongCandidate(
        song: Song,
        quality: AudioQuality,
    ): StreamCandidate {
        localUri(song)?.let {
            return StreamCandidate(it, "", "Downloaded file", verified = true)
        }
        val dao = KazoDatabase.get(this).dao()
        dao.downloadById(song.id)?.let { dl ->
            val p = dl.filePath
            val uri = if (p.startsWith("content://") || p.startsWith("file://")) p
            else Uri.fromFile(File(p)).toString()
            return StreamCandidate(uri, "", "Downloaded file", verified = true)
        }
        val candidates = ExtractorRepo.resolveCandidates(song, quality)
        candidates.forEach { urlUserAgents[it.url] = it.userAgent }
        synchronized(candidateQueue) {
            candidateQueue[song.id] = ArrayDeque(candidates.drop(1))
        }
        return candidates.first()
    }

    /**
     * Resolve items being added. Only the first two are resolved now
     * (in parallel, each hard-capped) so playback starts fast even for a
     * long queue; the rest are resolved just-in-time on transition.
     * Previously every queued song was resolved one-by-one first, which
     * left the spinner running for minutes.
     */
    private fun resolveItems(items: List<MediaItem>): ListenableFuture<List<MediaItem>> {
        resolveJob?.cancel() // stale resolve from a previous tap
        val future = SettableFuture.create<List<MediaItem>>()
        resolveJob = scope.launch(Dispatchers.IO) {
            try {
                val quality = SettingsStore(this@PlayerService).settings.first().quality
                val firstSong = items.firstOrNull()?.let { songFromItem(it) }
                if (firstSong != null && !firstSong.isLocal) {
                    reportStatus("Finding audio stream for \"${firstSong.title}\"…")
                }
                val resolved = coroutineScope {
                    items.mapIndexed { index, item ->
                        async {
                            val song = songFromItem(item) ?: return@async item
                            if (index >= 1 && localUri(song) == null) {
                                return@async item.buildUpon()
                                    .setUri("kazo://pending/${Uri.encode(song.id)}")
                                    .build()
                            }
                            val uri = try {
                                resolveSongCandidate(song, quality).url
                            } catch (e: Exception) {
                                if (index == 0) {
                                    _lastError.value =
                                        "Could not play \"${song.title}\": ${e.message}"
                                    reportStatus(null)
                                }
                                "kazo://unresolved/${Uri.encode(song.id)}"
                            }
                            item.buildUpon().setUri(uri).build()
                        }
                    }.map { it.await() }
                }
                if (resolved.firstOrNull()?.localConfiguration?.uri?.scheme == "kazo") {
                    // first item failed; error already reported
                } else {
                    reportStatus("Buffering…")
                }
                future.set(resolved)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) {
                    future.set(items)
                } else {
                    _lastError.value = "Playback setup failed: ${e.message}"
                    reportStatus(null)
                    future.set(items)
                }
            }
        }
        return future
    }

    /** Resolve a pending queue item in place (current or next). */
    private fun ensureResolved(index: Int) {
        if (index < 0 || index >= player.mediaItemCount) return
        val item = player.getMediaItemAt(index)
        val uri = item.localConfiguration?.uri ?: return
        if (uri.scheme != "kazo") return
        val song = songFromItem(item) ?: return
        val isCurrent = index == player.currentMediaItemIndex
        scope.launch(Dispatchers.IO) {
            try {
                if (isCurrent) reportStatus("Finding audio stream for \"${song.title}\"…")
                val quality = SettingsStore(this@PlayerService).settings.first().quality
                val resolvedUri = resolveSongCandidate(song, quality).url
                launch(Dispatchers.Main) {
                    if (index < player.mediaItemCount &&
                        player.getMediaItemAt(index).mediaId == item.mediaId
                    ) {
                        val pos = if (isCurrent) player.currentPosition else 0
                        player.replaceMediaItem(
                            index, item.buildUpon().setUri(resolvedUri).build(),
                        )
                        if (isCurrent) {
                            player.seekTo(index, pos)
                            player.prepare()
                            player.play()
                            reportStatus("Buffering…")
                        }
                    }
                }
            } catch (e: Exception) {
                if (isCurrent) {
                    val detail = e.message ?: e.toString()
                    if (fallbackTried.add(song.id)) {
                        trySoundCloudFallback(song, detail)
                    } else {
                        reportStatus(null)
                        _lastError.value = "Could not play \"${song.title}\": $detail"
                    }
                }
            }
        }
    }

    private fun replaceCurrentUri(candidate: StreamCandidate) {
        urlUserAgents[candidate.url] = candidate.userAgent
        val index = player.currentMediaItemIndex
        val item = player.currentMediaItem ?: return
        player.replaceMediaItem(index, item.buildUpon().setUri(candidate.url).build())
        player.seekTo(index, 0)
        player.prepare()
        player.play()
    }

    /** YouTube failed: automatically try the same song on SoundCloud. */
    private fun trySoundCloudFallback(song: Song, originalError: String) {
        scope.launch(Dispatchers.IO) {
            reportStatus("YouTube failed, trying SoundCloud…")
            val quality = SettingsStore(this@PlayerService).settings.first().quality
            val found = ExtractorRepo.soundCloudFallback(song, quality)
            if (found == null) {
                reportStatus(null)
                _lastError.value = "Could not play \"${song.title}\": $originalError " +
                    "(SoundCloud fallback found no playable match either.)"
                return@launch
            }
            val (fallback, candidates) = found
            try {
                candidates.forEach { urlUserAgents[it.url] = it.userAgent }
                synchronized(candidateQueue) {
                    candidateQueue[fallback.id] = ArrayDeque(candidates.drop(1))
                }
                val uri = candidates.first().url
                launch(Dispatchers.Main) {
                    val index = player.currentMediaItemIndex
                    player.replaceMediaItem(index, songToMediaItem(fallback).buildUpon().setUri(uri).build())
                    player.seekTo(index, 0)
                    player.prepare()
                    player.play()
                    reportStatus("Playing from SoundCloud (YouTube was blocked)")
                }
            } catch (e: Exception) {
                reportStatus(null)
                _lastError.value = "Could not play \"${song.title}\": $originalError " +
                    "SoundCloud also failed: ${e.message}"
            }
        }
    }

    private inner class LibraryCallback : MediaLibrarySession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> = resolveItems(mediaItems)

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = browsableItem("root", "Kazo", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            scope.launch(Dispatchers.IO) {
                try {
                    val dao = KazoDatabase.get(this@PlayerService).dao()
                    val items: List<MediaItem> = when {
                        parentId == "root" -> listOf(
                            browsableItem("liked", "Liked songs", MediaMetadata.MEDIA_TYPE_PLAYLIST),
                            browsableItem("recent", "Recently played", MediaMetadata.MEDIA_TYPE_PLAYLIST),
                            browsableItem("downloads", "Downloads", MediaMetadata.MEDIA_TYPE_PLAYLIST),
                            browsableItem("playlists", "Playlists", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
                        )
                        parentId == "liked" ->
                            dao.likedFlow().first().map { playableItem(it.toSong()) }
                        parentId == "recent" ->
                            dao.historyFlow().first().map { playableItem(it.toSong()) }
                        parentId == "downloads" ->
                            dao.downloadsFlow().first().map { playableItem(it.toSong()) }
                        parentId == "playlists" ->
                            dao.allPlaylists().map {
                                browsableItem("playlist:${it.id}", it.name, MediaMetadata.MEDIA_TYPE_PLAYLIST)
                            }
                        parentId.startsWith("playlist:") -> {
                            val id = parentId.removePrefix("playlist:").toLongOrNull() ?: -1
                            dao.playlistTracks(id).map { playableItem(it.toSong()) }
                        }
                        else -> emptyList()
                    }
                    future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
                } catch (e: Exception) {
                    future.set(LibraryResult.ofError(SessionError.ERROR_UNKNOWN))
                }
            }
            return future
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val item = browsableItem(mediaId, mediaId, MediaMetadata.MEDIA_TYPE_MUSIC)
            return Futures.immediateFuture(LibraryResult.ofItem(item, null))
        }
    }

    private fun browsableItem(id: String, title: String, mediaType: Int): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(mediaType)
                    .build(),
            )
            .build()

    private fun playableItem(song: Song): MediaItem = songToMediaItem(song)
}

/** Build a queue MediaItem from a Song (stream URL resolved by the service). */
fun songToMediaItem(song: Song): MediaItem {
    val extras = Bundle().apply { putString("song_json", song.toJson()) }
    val metadata = MediaMetadata.Builder()
        .setTitle(song.title)
        .setArtist(song.artist)
        .setIsBrowsable(false)
        .setIsPlayable(true)
        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
        .setExtras(extras)
        .apply {
            if (!song.thumbnail.isNullOrBlank()) setArtworkUri(Uri.parse(song.thumbnail))
            if (song.durationSec > 0) setDurationMs(song.durationSec * 1000)
        }
        .build()
    return MediaItem.Builder()
        .setMediaId(song.id)
        .setMediaMetadata(metadata)
        .build()
}

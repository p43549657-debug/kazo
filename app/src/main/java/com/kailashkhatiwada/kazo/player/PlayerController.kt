package com.kailashkhatiwada.kazo.player

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.kailashkhatiwada.kazo.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

data class PlayerState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val connected: Boolean = false,
    val bufferedPercent: Int = 0,
)

/** UI-side handle to the playback service via MediaController. */
object PlayerController {
    private var controller: MediaController? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var pollJob: Job? = null
    private var sleepJob: Job? = null
    private var crossfadeSec: Int = 0
    private var fadingOut = false

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state

    private val _sleepMinutesLeft = MutableStateFlow(0)
    val sleepMinutesLeft: StateFlow<Int> = _sleepMinutesLeft

    fun init(context: Context) {
        if (controller != null) return
        val token = SessionToken(
            context.applicationContext,
            ComponentName(context.applicationContext, PlayerService::class.java),
        )
        val future = MediaController.Builder(context.applicationContext, token).buildAsync()
        future.addListener({
            runCatching {
                controller = future.get()
                controller?.addListener(listener)
                refresh()
                startPolling()
            }.onFailure {
                PlayerService.reportError("Could not connect to player: ${it.message}")
            }
        }, ContextCompat.getMainExecutor(context.applicationContext))
    }

    fun setCrossfade(seconds: Int) { crossfadeSec = seconds }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refresh()
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (true) {
                refreshPosition()
                handleCrossfade()
                delay(500)
            }
        }
    }

    private fun songFromItem(item: MediaItem?): Song? {
        if (item == null) return null
        Song.fromJson(item.mediaMetadata.extras?.getString("song_json"))?.let { return it }
        return Song(
            id = item.mediaId,
            title = item.mediaMetadata.title?.toString() ?: "Unknown",
            artist = item.mediaMetadata.artist?.toString() ?: "",
            thumbnail = item.mediaMetadata.artworkUri?.toString(),
        )
    }

    private fun refresh() {
        val c = controller ?: return
        val queue = (0 until c.mediaItemCount).mapNotNull { songFromItem(c.getMediaItemAt(it)) }
        _state.value = _state.value.copy(
            currentSong = songFromItem(c.currentMediaItem),
            isPlaying = c.isPlaying,
            isBuffering = c.playbackState == Player.STATE_BUFFERING,
            durationMs = c.duration.coerceAtLeast(0),
            queue = queue,
            currentIndex = c.currentMediaItemIndex,
            bufferedPercent = c.bufferedPercentage,
            shuffle = c.shuffleModeEnabled,
            repeatMode = c.repeatMode,
            connected = true,
        )
    }

    private fun refreshPosition() {
        val c = controller ?: return
        _state.value = _state.value.copy(
            positionMs = c.currentPosition.coerceAtLeast(0),
            durationMs = c.duration.coerceAtLeast(0),
            isPlaying = c.isPlaying,
            isBuffering = c.playbackState == Player.STATE_BUFFERING,
            bufferedPercent = c.bufferedPercentage,
        )
    }

    /** Best-effort crossfade: fade volume down near the end of a track and
     *  back up after the transition. (True overlap needs two players.) */
    private fun handleCrossfade() {
        val c = controller ?: return
        if (crossfadeSec <= 0 || !c.isPlaying) return
        val remaining = c.duration - c.currentPosition
        if (c.duration > 0 && remaining in 1..(crossfadeSec * 1000L) && c.hasNextMediaItem()) {
            fadingOut = true
            c.volume = (remaining.toFloat() / (crossfadeSec * 1000f)).coerceIn(0.05f, 1f)
        } else if (fadingOut) {
            fadingOut = false
            scope.launch {
                var v = c.volume
                while (v < 1f) {
                    v = (v + 0.1f).coerceAtMost(1f)
                    c.volume = v
                    delay(120)
                }
            }
        }
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0) {
        val c = controller ?: return
        if (songs.isEmpty()) return
        PlayerService.clearError()
        c.setMediaItems(songs.map(::songToMediaItem), startIndex.coerceIn(0, songs.lastIndex), 0)
        c.prepare()
        c.play()
        refresh()
    }

    fun playSong(song: Song) = playSongs(listOf(song), 0)

    /** Smart shuffle: shuffle favoring less-played / different-artist order. */
    fun playSmartShuffle(songs: List<Song>, playCounts: Map<String, Int>) {
        if (songs.isEmpty()) return
        val weighted = songs.map { song ->
            val plays = playCounts[song.id] ?: 0
            val weight = 1.0 / (1.0 + plays) + Random.nextDouble(0.35)
            song to weight
        }.sortedByDescending { it.second }.map { it.first }
        // Avoid same artist back-to-back where possible.
        val result = mutableListOf<Song>()
        val remaining = weighted.toMutableList()
        while (remaining.isNotEmpty()) {
            val lastArtist = result.lastOrNull()?.artist
            val idx = remaining.indexOfFirst { it.artist != lastArtist }
                .takeIf { it >= 0 } ?: 0
            result += remaining.removeAt(idx)
        }
        playSongs(result, 0)
        setShuffle(false)
    }

    fun addToQueue(song: Song) {
        controller?.addMediaItem(songToMediaItem(song))
        refresh()
    }

    fun playNext(song: Song) {
        val c = controller ?: return
        val insertAt = (c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount)
        c.addMediaItem(insertAt, songToMediaItem(song))
        refresh()
    }

    fun removeFromQueue(index: Int) {
        controller?.removeMediaItem(index)
        refresh()
    }

    fun moveInQueue(from: Int, to: Int) {
        controller?.moveMediaItem(from, to)
        refresh()
    }

    fun jumpTo(index: Int) {
        val c = controller ?: return
        c.seekTo(index, 0)
        c.play()
        refresh()
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else { c.prepare(); c.play() }
        refresh()
    }

    fun next() { controller?.seekToNextMediaItem(); refresh() }
    fun previous() { controller?.seekToPreviousMediaItem(); refresh() }
    fun seekTo(ms: Long) { controller?.seekTo(ms); refreshPosition() }

    fun setShuffle(enabled: Boolean) {
        controller?.shuffleModeEnabled = enabled
        refresh()
    }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        refresh()
    }

    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        _sleepMinutesLeft.value = minutes
        if (minutes <= 0) return
        sleepJob = scope.launch {
            var left = minutes
            while (left > 0) {
                delay(60_000)
                left--
                _sleepMinutesLeft.value = left
            }
            controller?.pause()
        }
    }
}

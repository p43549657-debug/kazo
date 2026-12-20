package com.kailashkhatiwada.kazo.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kailashkhatiwada.kazo.data.CollectionItem
import com.kailashkhatiwada.kazo.data.DownloadManager
import com.kailashkhatiwada.kazo.data.ExtractorRepo
import com.kailashkhatiwada.kazo.data.HistoryEntity
import com.kailashkhatiwada.kazo.data.Integrations
import com.kailashkhatiwada.kazo.data.KazoDatabase
import com.kailashkhatiwada.kazo.data.KazoSettings
import com.kailashkhatiwada.kazo.data.LibraryRepo
import com.kailashkhatiwada.kazo.data.LikedEntity
import com.kailashkhatiwada.kazo.data.PlaylistEntity
import com.kailashkhatiwada.kazo.data.PlaylistTrackEntity
import com.kailashkhatiwada.kazo.data.SearchKind
import com.kailashkhatiwada.kazo.data.SearchResults
import com.kailashkhatiwada.kazo.data.SettingsStore
import com.kailashkhatiwada.kazo.data.Song
import com.kailashkhatiwada.kazo.player.PlayerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Home : Screen
    data object Search : Screen
    data object Library : Screen
    data object NowPlaying : Screen
    data object Queue : Screen
    data object Settings : Screen
    data object Credits : Screen
    data object Lyrics : Screen
    data object Equalizer : Screen
    data object Stats : Screen
    data object AiFinder : Screen
    data object Import : Screen
    data object SignIn : Screen
    data object Liked : Screen
    data object History : Screen
    data object Downloads : Screen
    data object LocalFiles : Screen
    data object Playlists : Screen
    data class PlaylistDetail(val id: Long, val name: String) : Screen
    data class CollectionDetail(val item: CollectionItem) : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val context get() = getApplication<Application>()
    private val dao = KazoDatabase.get(app).dao()
    val settingsStore = SettingsStore(app)

    val settings: StateFlow<KazoSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, KazoSettings())

    private val _screen = MutableStateFlow<Screen>(Screen.Home)
    val screen: StateFlow<Screen> = _screen
    private val backStack = ArrayDeque<Screen>()

    fun navigate(to: Screen) {
        if (_screen.value == to) return
        backStack.addLast(_screen.value)
        _screen.value = to
    }

    fun goBack(): Boolean {
        val prev = backStack.removeLastOrNull() ?: return false
        _screen.value = prev
        return true
    }

    fun goTab(to: Screen) {
        backStack.clear()
        _screen.value = to
    }

    // ---- Library flows ----
    val liked = dao.likedFlow().map { list -> list.map { it.toSong() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val history = dao.historyFlow().map { list -> list.map { it.toSong() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val playlists = dao.playlistsFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val downloads = dao.downloadsFlow().map { list -> list.map { it.toSong() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val downloadEntities = dao.downloadsFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val topStats = dao.topStatsFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val totalPlays = dao.totalPlaysFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    val totalListenedMs = dao.totalListenedFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0L)
    val downloadProgress = DownloadManager.progress

    fun playlistTracks(id: Long) = dao.playlistTracksFlow(id)
        .map { list -> list.map { it.toSong() } }

    // ---- UI state ----
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message
    fun showMessage(msg: String) { _message.value = msg }
    fun clearMessage() { _message.value = null }

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    // ---- Home ----
    private val _trending = MutableStateFlow<List<Song>>(emptyList())
    val trending: StateFlow<List<Song>> = _trending
    private val _homeError = MutableStateFlow<String?>(null)
    val homeError: StateFlow<String?> = _homeError

    fun loadHome(source: String = Song.SOURCE_YOUTUBE) {
        viewModelScope.launch {
            _busy.value = true
            try {
                _trending.value = ExtractorRepo.trending(source)
                _homeError.value = null
            } catch (e: Exception) {
                _homeError.value = e.message ?: e.toString()
                // Fallback: try SoundCloud trending automatically.
                if (source == Song.SOURCE_YOUTUBE) {
                    runCatching { _trending.value = ExtractorRepo.trending(Song.SOURCE_SOUNDCLOUD) }
                }
            } finally {
                _busy.value = false
            }
        }
    }

    // ---- Mood home ----
    private val _moodName = MutableStateFlow<String?>(null)
    val moodName: StateFlow<String?> = _moodName
    private val _moodSongs = MutableStateFlow<List<Song>>(emptyList())
    val moodSongs: StateFlow<List<Song>> = _moodSongs
    private val _moodError = MutableStateFlow<String?>(null)
    val moodError: StateFlow<String?> = _moodError
    private var moodJob: Job? = null

    fun loadMood(name: String, query: String) {
        moodJob?.cancel()
        _moodName.value = name
        _moodSongs.value = emptyList()
        _moodError.value = null
        moodJob = viewModelScope.launch {
            _busy.value = true
            try {
                _moodSongs.value = ExtractorRepo.search(
                    query, SearchKind.SONGS, Song.SOURCE_YOUTUBE,
                ).songs
                if (_moodSongs.value.isEmpty()) {
                    _moodSongs.value = ExtractorRepo.search(
                        query, SearchKind.SONGS, Song.SOURCE_SOUNDCLOUD,
                    ).songs
                }
            } catch (e: Exception) {
                // YouTube blocked/slow: fall back to SoundCloud for the mood.
                val sc = runCatching {
                    ExtractorRepo.search(query, SearchKind.SONGS, Song.SOURCE_SOUNDCLOUD).songs
                }.getOrDefault(emptyList())
                if (sc.isNotEmpty()) {
                    _moodSongs.value = sc
                } else {
                    _moodError.value = e.message ?: e.toString()
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun clearMood() {
        moodJob?.cancel()
        _moodName.value = null
        _moodSongs.value = emptyList()
        _moodError.value = null
    }

    // ---- Search ----
    val searchQuery = MutableStateFlow("")
    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions
    private val _searchResults = MutableStateFlow(SearchResults())
    val searchResults: StateFlow<SearchResults> = _searchResults
    private val _searchError = MutableStateFlow<String?>(null)
    val searchError: StateFlow<String?> = _searchError
    private val _searchKind = MutableStateFlow(SearchKind.SONGS)
    val searchKind: StateFlow<SearchKind> = _searchKind
    private val _searchSource = MutableStateFlow(Song.SOURCE_YOUTUBE)
    val searchSource: StateFlow<String> = _searchSource
    private var suggestionJob: Job? = null

    fun onQueryChange(query: String) {
        searchQuery.value = query
        suggestionJob?.cancel()
        if (query.isBlank()) {
            _suggestions.value = emptyList()
            return
        }
        suggestionJob = viewModelScope.launch {
            delay(300) // debounce
            _suggestions.value = ExtractorRepo.suggestions(query, _searchSource.value)
        }
    }

    fun setSearchKind(kind: SearchKind) {
        _searchKind.value = kind
        if (searchQuery.value.isNotBlank()) runSearch()
    }

    fun setSearchSource(source: String) {
        _searchSource.value = source
        if (searchQuery.value.isNotBlank()) runSearch()
    }

    fun runSearch(query: String = searchQuery.value) {
        if (query.isBlank()) return
        searchQuery.value = query
        _suggestions.value = emptyList()
        viewModelScope.launch {
            _busy.value = true
            _searchError.value = null
            try {
                _searchResults.value = ExtractorRepo.search(
                    query, _searchKind.value, _searchSource.value,
                )
            } catch (e: Exception) {
                _searchError.value = e.message ?: e.toString()
                _searchResults.value = SearchResults()
            } finally {
                _busy.value = false
            }
        }
    }

    /** App link: kazo://search?q=... */
    fun searchFromLink(query: String) {
        goTab(Screen.Search)
        runSearch(query)
    }

    /** App link: kazo://song?url=... or a YouTube link. */
    fun playFromLink(url: String) {
        val song = Song(
            id = url,
            title = "Shared song",
            artist = "",
            source = if (url.contains("soundcloud.com")) {
                Song.SOURCE_SOUNDCLOUD
            } else {
                Song.SOURCE_YOUTUBE
            },
        )
        PlayerController.playSong(song)
        navigate(Screen.NowPlaying)
    }

    // ---- Collection (artist/album/playlist) detail ----
    private val _collectionTracks = MutableStateFlow<List<Song>>(emptyList())
    val collectionTracks: StateFlow<List<Song>> = _collectionTracks
    private val _collectionError = MutableStateFlow<String?>(null)
    val collectionError: StateFlow<String?> = _collectionError

    fun loadCollection(item: CollectionItem) {
        viewModelScope.launch {
            _busy.value = true
            _collectionError.value = null
            _collectionTracks.value = emptyList()
            try {
                val (_, tracks) = if (item.kind == "artist") {
                    ExtractorRepo.channelTracks(item.id, item.source)
                } else {
                    ExtractorRepo.playlistTracks(item.id, item.source)
                }
                _collectionTracks.value = tracks
            } catch (e: Exception) {
                _collectionError.value = e.message ?: e.toString()
            } finally {
                _busy.value = false
            }
        }
    }

    // ---- Local files ----
    private val _localSongs = MutableStateFlow<List<Song>>(emptyList())
    val localSongs: StateFlow<List<Song>> = _localSongs

    fun loadLocalSongs() {
        viewModelScope.launch {
            _busy.value = true
            try {
                _localSongs.value = LibraryRepo.localSongs(context)
            } catch (e: Exception) {
                showMessage("Could not read local music: ${e.message}")
            } finally {
                _busy.value = false
            }
        }
    }

    // ---- Actions ----
    fun toggleLike(song: Song) {
        viewModelScope.launch {
            val isLiked = liked.value.any { it.id == song.id }
            if (isLiked) {
                dao.deleteLiked(song.id)
                showMessage("Removed from Liked songs")
            } else {
                dao.insertLiked(LikedEntity.of(song))
                showMessage("Added to Liked songs ❤")
                maybeSmartDownload(song)
            }
        }
    }

    fun isLiked(songId: String): Boolean = liked.value.any { it.id == songId }

    private fun maybeSmartDownload(song: Song) {
        val s = settings.value
        if (s.smartDownloads && !song.isLocal && LibraryRepo.isOnWifi(context)) {
            DownloadManager.download(context, song, s.quality)
            showMessage("Smart download started (Wi-Fi)")
        }
    }

    fun download(song: Song) {
        if (song.isLocal) {
            showMessage("Already on your phone")
            return
        }
        DownloadManager.download(context, song, settings.value.quality)
        showMessage("Downloading \"${song.title}\"…")
    }

    fun deleteDownload(song: Song) {
        viewModelScope.launch {
            DownloadManager.delete(context, song.id)
            showMessage("Download deleted")
        }
    }

    fun createPlaylist(name: String, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = dao.insertPlaylist(PlaylistEntity(name = name.ifBlank { "My playlist" }))
            showMessage("Playlist created")
            onCreated(id)
        }
    }

    fun renamePlaylist(id: Long, name: String) {
        viewModelScope.launch { dao.renamePlaylist(id, name) }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch {
            dao.deletePlaylistTracks(id)
            dao.deletePlaylist(id)
            showMessage("Playlist deleted")
        }
    }

    fun addToPlaylist(playlistId: Long, song: Song) {
        viewModelScope.launch {
            val pos = dao.playlistTrackCount(playlistId)
            dao.insertPlaylistTrack(PlaylistTrackEntity.of(playlistId, song, pos))
            showMessage("Added to playlist")
        }
    }

    fun removeFromPlaylist(playlistId: Long, song: Song) {
        viewModelScope.launch { dao.deletePlaylistTrack(playlistId, song.id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            dao.clearHistory()
            showMessage("History cleared")
        }
    }

    fun removeHistory(song: Song) {
        viewModelScope.launch { dao.deleteHistory(song.id) }
    }

    fun clearStats() {
        viewModelScope.launch {
            dao.clearStats()
            showMessage("Listening stats cleared")
        }
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0) {
        PlayerController.playSongs(songs, startIndex)
    }

    /** Retry the current song from scratch (fresh stream resolve). */
    fun retryPlayback() {
        val song = PlayerController.state.value.currentSong ?: return
        ExtractorRepo.clearCandidateCache(song.id)
        com.kailashkhatiwada.kazo.player.PlayerService.clearError()
        PlayerController.playSong(song)
    }

    /** Manually play the SoundCloud version of the current song. */
    fun playSoundCloudVersion() {
        val song = PlayerController.state.value.currentSong ?: return
        viewModelScope.launch {
            showMessage("Searching SoundCloud for \"${song.title}\"…")
            val quality = settings.value.quality
            val found = ExtractorRepo.soundCloudFallback(song, quality)
            if (found == null) {
                showMessage("No playable SoundCloud version found for this song")
            } else {
                com.kailashkhatiwada.kazo.player.PlayerService.clearError()
                PlayerController.playSong(found.first)
                showMessage("Playing from SoundCloud")
            }
        }
    }

    fun playSmartShuffle(songs: List<Song>) {
        viewModelScope.launch {
            val counts = topStats.value.associate { it.songId to it.playCount }
            PlayerController.playSmartShuffle(songs, counts)
            showMessage("Smart shuffle on 🎲")
        }
    }

    // ---- Backup / restore (cloud via file picker: Drive etc.) ----
    suspend fun exportBackup(uri: Uri) {
        val json = LibraryRepo.exportBackupJson(context)
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray())
            } ?: throw IllegalStateException("Could not open the chosen file")
        }
    }

    suspend fun importBackup(uri: Uri): String {
        val json = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().decodeToString()
            } ?: throw IllegalStateException("Could not open the chosen file")
        }
        return LibraryRepo.importBackupJson(context, json)
    }

    // ---- Import playlist from link (YouTube Music / Spotify) ----
    private val _importState = MutableStateFlow<String?>(null)
    val importState: StateFlow<String?> = _importState

    fun importFromLink(url: String) {
        viewModelScope.launch {
            _busy.value = true
            _importState.value = "Reading playlist…"
            try {
                when {
                    url.contains("spotify.com") -> {
                        val lines = Integrations.spotifyPlaylistTracks(url)
                        _importState.value = "Found ${lines.size} songs. Searching YouTube Music…"
                        val songs = mutableListOf<Song>()
                        for (line in lines.take(50)) {
                            runCatching {
                                ExtractorRepo.search(line, SearchKind.SONGS, Song.SOURCE_YOUTUBE)
                                    .songs.firstOrNull()
                            }.getOrNull()?.let { songs += it }
                        }
                        if (songs.isEmpty()) throw IllegalStateException("No matching songs found")
                        val pid = dao.insertPlaylist(PlaylistEntity(name = "Imported from Spotify"))
                        songs.forEachIndexed { i, s ->
                            dao.insertPlaylistTrack(PlaylistTrackEntity.of(pid, s, i))
                        }
                        _importState.value = "Imported ${songs.size} songs into a new playlist ✅"
                    }
                    url.contains("youtube.com") || url.contains("youtu.be") -> {
                        val (name, tracks) = ExtractorRepo.playlistTracks(url, Song.SOURCE_YOUTUBE)
                        if (tracks.isEmpty()) throw IllegalStateException("Playlist looks empty")
                        val pid = dao.insertPlaylist(PlaylistEntity(name = name))
                        tracks.forEachIndexed { i, s ->
                            dao.insertPlaylistTrack(PlaylistTrackEntity.of(pid, s, i))
                        }
                        _importState.value = "Imported \"${name}\" (${tracks.size} songs) ✅"
                    }
                    url.contains("soundcloud.com") -> {
                        val (name, tracks) = ExtractorRepo.playlistTracks(url, Song.SOURCE_SOUNDCLOUD)
                        val pid = dao.insertPlaylist(PlaylistEntity(name = name))
                        tracks.forEachIndexed { i, s ->
                            dao.insertPlaylistTrack(PlaylistTrackEntity.of(pid, s, i))
                        }
                        _importState.value = "Imported \"${name}\" (${tracks.size} songs) ✅"
                    }
                    else -> throw IllegalStateException(
                        "Paste a YouTube Music, YouTube, SoundCloud or Spotify playlist link.",
                    )
                }
            } catch (e: Exception) {
                _importState.value = "Import failed: ${e.message}"
            } finally {
                _busy.value = false
            }
        }
    }

    // ---- AI song finder ----
    private val _aiResults = MutableStateFlow<List<Song>>(emptyList())
    val aiResults: StateFlow<List<Song>> = _aiResults
    private val _aiState = MutableStateFlow<String?>(null)
    val aiState: StateFlow<String?> = _aiState

    fun aiFind(prompt: String) {
        viewModelScope.launch {
            _busy.value = true
            _aiState.value = "Asking Gemini…"
            _aiResults.value = emptyList()
            try {
                val suggestions = Integrations.geminiSuggest(context, prompt)
                _aiState.value = "Gemini suggested ${suggestions.size} songs. Finding them…"
                val songs = mutableListOf<Song>()
                for (line in suggestions) {
                    runCatching {
                        ExtractorRepo.search(line, SearchKind.SONGS, Song.SOURCE_YOUTUBE)
                            .songs.firstOrNull()
                    }.getOrNull()?.let { songs += it }
                }
                _aiResults.value = songs
                _aiState.value = if (songs.isEmpty()) {
                    "No playable matches found. Try describing it differently."
                } else {
                    "Found ${songs.size} songs for you ✨"
                }
            } catch (e: Exception) {
                _aiState.value = "AI finder failed: ${e.message}"
            } finally {
                _busy.value = false
            }
        }
    }

    /** AI finder from a photo (album art / poster / setlist). */
    fun aiFindImage(bytes: ByteArray, mimeType: String) {
        viewModelScope.launch {
            _busy.value = true
            _aiState.value = "Asking Gemini about your photo…"
            _aiResults.value = emptyList()
            try {
                val suggestions = Integrations.geminiIdentifyImage(context, bytes, mimeType)
                _aiState.value = "Gemini suggested ${suggestions.size} songs. Finding them…"
                val songs = mutableListOf<Song>()
                for (line in suggestions) {
                    runCatching {
                        ExtractorRepo.search(line, SearchKind.SONGS, Song.SOURCE_YOUTUBE)
                            .songs.firstOrNull()
                    }.getOrNull()?.let { songs += it }
                }
                _aiResults.value = songs
                _aiState.value = if (songs.isEmpty()) {
                    "No playable matches found from that photo."
                } else {
                    "Found ${songs.size} songs for you ✨"
                }
            } catch (e: Exception) {
                _aiState.value = "AI photo finder failed: ${e.message}"
            } finally {
                _busy.value = false
            }
        }
    }

    init {
        loadHome()
        // Apply persisted crossfade setting to the player.
        viewModelScope.launch {
            settingsStore.settings.collect { s ->
                PlayerController.setCrossfade(s.crossfadeSec)
            }
        }
    }
}

package com.kailashkhatiwada.kazo.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "liked")
data class LikedEntity(
    @PrimaryKey val songId: String,
    val title: String, val artist: String, val durationSec: Long,
    val thumbnail: String?, val source: String, val localPath: String?,
    val addedAt: Long = System.currentTimeMillis(),
) {
    fun toSong() = Song(songId, title, artist, durationSec, thumbnail, source, localPath)
    companion object {
        fun of(s: Song) = LikedEntity(s.id, s.title, s.artist, s.durationSec, s.thumbnail, s.source, s.localPath)
    }
}

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val songId: String,
    val title: String, val artist: String, val durationSec: Long,
    val thumbnail: String?, val source: String, val localPath: String?,
    val playedAt: Long = System.currentTimeMillis(),
) {
    fun toSong() = Song(songId, title, artist, durationSec, thumbnail, source, localPath)
    companion object {
        fun of(s: Song) = HistoryEntity(s.id, s.title, s.artist, s.durationSec, s.thumbnail, s.source, s.localPath)
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlist_tracks", primaryKeys = ["playlistId", "songId"])
data class PlaylistTrackEntity(
    val playlistId: Long,
    val songId: String,
    val title: String, val artist: String, val durationSec: Long,
    val thumbnail: String?, val source: String, val localPath: String?,
    val position: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
) {
    fun toSong() = Song(songId, title, artist, durationSec, thumbnail, source, localPath)
    companion object {
        fun of(playlistId: Long, s: Song, position: Int) = PlaylistTrackEntity(
            playlistId, s.id, s.title, s.artist, s.durationSec, s.thumbnail, s.source, s.localPath, position,
        )
    }
}

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val songId: String,
    val title: String, val artist: String, val durationSec: Long,
    val thumbnail: String?, val source: String,
    val filePath: String,
    val sizeBytes: Long = 0,
    val downloadedAt: Long = System.currentTimeMillis(),
) {
    fun toSong() = Song(songId, title, artist, durationSec, thumbnail, Song.SOURCE_DOWNLOAD, filePath)
}

@Entity(tableName = "stats")
data class StatEntity(
    @PrimaryKey val songId: String,
    val title: String, val artist: String,
    val playCount: Int = 0,
    val totalListenedMs: Long = 0,
    val lastPlayedAt: Long = 0,
)

@Dao
interface KazoDao {
    // Liked
    @Query("SELECT * FROM liked ORDER BY addedAt DESC")
    fun likedFlow(): Flow<List<LikedEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLiked(e: LikedEntity)
    @Query("DELETE FROM liked WHERE songId = :id")
    suspend fun deleteLiked(id: String)
    @Query("SELECT EXISTS(SELECT 1 FROM liked WHERE songId = :id)")
    fun isLikedFlow(id: String): Flow<Boolean>

    // History
    @Query("SELECT * FROM history ORDER BY playedAt DESC LIMIT 200")
    fun historyFlow(): Flow<List<HistoryEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(e: HistoryEntity)
    @Query("DELETE FROM history")
    suspend fun clearHistory()
    @Query("DELETE FROM history WHERE songId = :id")
    suspend fun deleteHistory(id: String)

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun playlistsFlow(): Flow<List<PlaylistEntity>>
    @Insert
    suspend fun insertPlaylist(e: PlaylistEntity): Long
    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    suspend fun renamePlaylist(id: Long, name: String)
    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)
    @Query("DELETE FROM playlist_tracks WHERE playlistId = :id")
    suspend fun deletePlaylistTracks(id: Long)
    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :id ORDER BY position ASC, addedAt ASC")
    fun playlistTracksFlow(id: Long): Flow<List<PlaylistTrackEntity>>
    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :id ORDER BY position ASC, addedAt ASC")
    suspend fun playlistTracks(id: Long): List<PlaylistTrackEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTrack(e: PlaylistTrackEntity)
    @Query("DELETE FROM playlist_tracks WHERE playlistId = :pid AND songId = :sid")
    suspend fun deletePlaylistTrack(pid: Long, sid: String)
    @Query("SELECT COUNT(*) FROM playlist_tracks WHERE playlistId = :id")
    suspend fun playlistTrackCount(id: Long): Int
    @Query("SELECT * FROM playlist_tracks")
    suspend fun allPlaylistTracks(): List<PlaylistTrackEntity>
    @Query("SELECT * FROM playlists")
    suspend fun allPlaylists(): List<PlaylistEntity>

    // Downloads
    @Query("SELECT * FROM downloads ORDER BY downloadedAt DESC")
    fun downloadsFlow(): Flow<List<DownloadEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(e: DownloadEntity)
    @Query("DELETE FROM downloads WHERE songId = :id")
    suspend fun deleteDownload(id: String)
    @Query("SELECT * FROM downloads WHERE songId = :id")
    suspend fun downloadById(id: String): DownloadEntity?
    @Query("SELECT * FROM downloads")
    suspend fun allDownloads(): List<DownloadEntity>

    // Stats (on-device only)
    @Query("SELECT * FROM stats ORDER BY playCount DESC LIMIT 50")
    fun topStatsFlow(): Flow<List<StatEntity>>
    @Query("SELECT * FROM stats WHERE songId = :id")
    suspend fun statById(id: String): StatEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStat(e: StatEntity)
    @Query("SELECT COALESCE(SUM(playCount),0) FROM stats")
    fun totalPlaysFlow(): Flow<Int>
    @Query("SELECT COALESCE(SUM(totalListenedMs),0) FROM stats")
    fun totalListenedFlow(): Flow<Long>
    @Query("DELETE FROM stats")
    suspend fun clearStats()
}

@Database(
    entities = [
        LikedEntity::class, HistoryEntity::class, PlaylistEntity::class,
        PlaylistTrackEntity::class, DownloadEntity::class, StatEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class KazoDatabase : RoomDatabase() {
    abstract fun dao(): KazoDao

    companion object {
        @Volatile private var instance: KazoDatabase? = null
        fun get(context: Context): KazoDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, KazoDatabase::class.java, "kazo.db",
            ).fallbackToDestructiveMigration().build().also { instance = it }
        }
    }
}

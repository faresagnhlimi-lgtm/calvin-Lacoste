package com.example.data.local.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Persists audio files imported via Storage Access Framework so they stay playable across restarts
 * even when broad audio permissions are not granted.
 */
@Entity(tableName = "imported_tracks")
data class ImportedTrackEntity(
    @PrimaryKey val id: String,
    val uriString: String,
    val title: String,
    val artist: String,
    val album: String,
    val folderName: String,
    val durationMs: Long,
    val dateAddedMs: Long
)

/**
 * Tracks local playback telemetry powering Favorites, Recently Played & Most Played views.
 */
@Entity(tableName = "playback_stats")
data class PlaybackStatEntity(
    @PrimaryKey val trackId: String,
    val playCount: Int = 0,
    val lastPlayedAtMs: Long = 0L,
    val isFavorite: Boolean = false
)

/**
 * User-authored local playlists stored in Room.
 */
@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("trackId")]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

/**
 * Caches fetched online/local lyrics and user-authored custom lyrics offline in Room.
 */
@Entity(tableName = "lyrics_cache")
data class LyricsEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val plainLyrics: String,
    val syncedLrc: String,
    val source: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Caches online song suggestions fetched from iTunes Search API so limited suggestions stay visible offline.
 */
@Entity(tableName = "suggested_tracks")
data class CachedSuggestedTrackEntity(
    @PrimaryKey val id: String,
    val uriString: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val artworkUriString: String?,
    val orderIndex: Int,
    val fetchedAtMs: Long
)

/**
 * Caches online album suggestions fetched from iTunes Search API so limited albums stay visible offline.
 */
@Entity(tableName = "suggested_albums")
data class CachedSuggestedAlbumEntity(
    @PrimaryKey val collectionId: Long,
    val name: String,
    val artist: String,
    val artworkUriString: String?,
    val trackCount: Int,
    val orderIndex: Int,
    val fetchedAtMs: Long
)

@Dao
interface SpotymeDao {
    // Imported SAF tracks
    @Query("SELECT * FROM imported_tracks ORDER BY dateAddedMs DESC")
    fun observeImportedTracks(): Flow<List<ImportedTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImportedTracks(tracks: List<ImportedTrackEntity>)

    @Query("DELETE FROM imported_tracks WHERE id = :id")
    suspend fun deleteImportedTrack(id: String)

    // Playback stats & favorites
    @Query("SELECT * FROM playback_stats")
    fun observePlaybackStats(): Flow<List<PlaybackStatEntity>>

    @Query("SELECT * FROM playback_stats WHERE trackId = :trackId LIMIT 1")
    suspend fun getStat(trackId: String): PlaybackStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStat(stat: PlaybackStatEntity)

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_tracks ORDER BY addedAtMs ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackCrossRef>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTrackToPlaylist(ref: PlaylistTrackCrossRef)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId)")
    suspend fun isTrackInPlaylist(playlistId: Long, trackId: String): Boolean

    // Lyrics cache
    @Query("SELECT * FROM lyrics_cache WHERE trackId = :trackId LIMIT 1")
    suspend fun getLyrics(trackId: String): LyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(entity: LyricsEntity)

    @Query("DELETE FROM lyrics_cache WHERE trackId = :trackId")
    suspend fun deleteLyrics(trackId: String)

    // Cached online suggestions (for limited offline display)
    @Query("SELECT * FROM suggested_tracks ORDER BY orderIndex ASC")
    suspend fun getSuggestedTracks(): List<CachedSuggestedTrackEntity>

    @Query("DELETE FROM suggested_tracks")
    suspend fun clearSuggestedTracks()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSuggestedTracks(tracks: List<CachedSuggestedTrackEntity>)

    @Transaction
    suspend fun replaceSuggestedTracks(tracks: List<CachedSuggestedTrackEntity>) {
        clearSuggestedTracks()
        insertSuggestedTracks(tracks)
    }

    @Query("SELECT * FROM suggested_albums ORDER BY orderIndex ASC")
    suspend fun getSuggestedAlbums(): List<CachedSuggestedAlbumEntity>

    @Query("DELETE FROM suggested_albums")
    suspend fun clearSuggestedAlbums()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSuggestedAlbums(albums: List<CachedSuggestedAlbumEntity>)

    @Transaction
    suspend fun replaceSuggestedAlbums(albums: List<CachedSuggestedAlbumEntity>) {
        clearSuggestedAlbums()
        insertSuggestedAlbums(albums)
    }
}

@Database(
    entities = [
        ImportedTrackEntity::class,
        PlaybackStatEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        LyricsEntity::class,
        CachedSuggestedTrackEntity::class,
        CachedSuggestedAlbumEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class SpotymeDatabase : RoomDatabase() {
    abstract fun spotymeDao(): SpotymeDao

    companion object {
        @Volatile
        private var INSTANCE: SpotymeDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playlists` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playlist_tracks` (
                        `playlistId` INTEGER NOT NULL,
                        `trackId` TEXT NOT NULL,
                        `addedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`playlistId`, `trackId`),
                        FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId` ON `playlist_tracks` (`playlistId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_tracks_trackId` ON `playlist_tracks` (`trackId`)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lyrics_cache` (
                        `trackId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `plainLyrics` TEXT NOT NULL,
                        `syncedLrc` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `suggested_tracks` (
                        `id` TEXT NOT NULL,
                        `uriString` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `album` TEXT NOT NULL,
                        `albumId` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `artworkUriString` TEXT,
                        `orderIndex` INTEGER NOT NULL,
                        `fetchedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `suggested_albums` (
                        `collectionId` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `artworkUriString` TEXT,
                        `trackCount` INTEGER NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        `fetchedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`collectionId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): SpotymeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SpotymeDatabase::class.java,
                    "spotyme.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

package com.example.data.repository

import android.net.Uri
import com.example.data.local.LocalAudioScanner
import com.example.data.local.db.ImportedTrackEntity
import com.example.data.local.db.PlaybackStatEntity
import com.example.data.local.db.PlaylistEntity
import com.example.data.local.db.PlaylistTrackCrossRef
import com.example.data.local.db.SpotymeDao
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistSummary
import com.example.data.model.FolderSummary
import com.example.data.model.LibraryUiState
import com.example.data.model.PlaylistSummary
import com.example.data.model.Track
import com.example.data.model.TrackSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Clean abstraction over audio sources. Currently merges device MediaStore tracks,
 * SAF-imported local files, and Room playlists/stats; licensed streaming sources
 * can be added later without changing ViewModel or UI contracts.
 */
interface AudioLibraryRepository {
    val tracks: Flow<List<Track>>
    val libraryState: Flow<LibraryUiState>
    val isScanning: Flow<Boolean>

    suspend fun rescanMediaStore(unknownArtist: String, unknownAlbum: String)
    suspend fun importDocumentUris(uris: List<Uri>, unknownArtist: String, unknownAlbum: String): Int
    suspend fun removeImportedTrack(trackId: String)
    suspend fun recordTrackPlayed(trackId: String)

    // Favorites
    suspend fun toggleFavorite(trackId: String): Boolean

    // Playlists
    suspend fun createPlaylist(name: String): Long?
    suspend fun renamePlaylist(playlistId: Long, newName: String)
    suspend fun deletePlaylist(playlistId: Long)
    suspend fun addTrackToPlaylist(playlistId: Long, trackId: String): Boolean
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)
}

class LocalAudioLibraryRepository(
    private val scanner: LocalAudioScanner,
    private val dao: SpotymeDao
) : AudioLibraryRepository {

    private val mediaStoreTracks = MutableStateFlow<List<Track>>(emptyList())
    private val _isScanning = MutableStateFlow(false)
    override val isScanning: Flow<Boolean> = _isScanning

    private val importedTracks: Flow<List<Track>> = dao.observeImportedTracks().map { list ->
        list.map { entity ->
            Track(
                id = entity.id,
                uriString = entity.uriString,
                title = entity.title,
                artist = entity.artist,
                album = entity.album,
                folderName = entity.folderName,
                durationMs = entity.durationMs,
                source = TrackSource.PICKED_DOCUMENT,
                dateAddedSec = entity.dateAddedMs / 1000L
            )
        }
    }

    override val tracks: Flow<List<Track>> = combine(mediaStoreTracks, importedTracks) { ms, saf ->
        (saf + ms).distinctBy { it.id }
    }

    override val libraryState: Flow<LibraryUiState> = combine(
        tracks,
        dao.observePlaybackStats(),
        dao.observePlaylists(),
        dao.observeAllPlaylistTracks()
    ) { allTracks, stats, playlists, crossRefs ->
        val trackMap = allTracks.associateBy { it.id }
        val statMap = stats.associateBy { it.trackId }

        val favoriteIds = stats.filter { it.isFavorite }.map { it.trackId }.toSet()
        val favoriteTracks = stats
            .filter { it.isFavorite }
            .sortedByDescending { it.lastPlayedAtMs }
            .mapNotNull { trackMap[it.trackId] }

        val recentlyPlayed = stats
            .filter { it.lastPlayedAtMs > 0L }
            .sortedByDescending { it.lastPlayedAtMs }
            .mapNotNull { trackMap[it.trackId] }

        val mostPlayed = stats
            .filter { it.playCount > 0 }
            .sortedWith(compareByDescending<PlaybackStatEntity> { it.playCount }.thenByDescending { it.lastPlayedAtMs })
            .mapNotNull { trackMap[it.trackId] }

        val playCounts = stats.associate { it.trackId to it.playCount }

        val albums = allTracks
            .groupBy { "${it.albumId}_${it.album.lowercase()}" }
            .map { (key, list) ->
                val first = list.first()
                AlbumSummary(
                    key = key,
                    name = first.album,
                    artist = first.artist,
                    albumId = first.albumId,
                    artworkUriString = list.firstOrNull { !it.artworkUriString.isNullOrBlank() }?.artworkUriString,
                    tracks = list.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.name.lowercase() }

        val artists = allTracks
            .groupBy { it.artist }
            .map { (artistName, list) ->
                ArtistSummary(
                    name = artistName,
                    albumCount = list.map { it.album }.distinct().size,
                    artworkUriString = list.firstOrNull { !it.artworkUriString.isNullOrBlank() }?.artworkUriString,
                    tracks = list.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.name.lowercase() }

        val folders = allTracks
            .groupBy { it.folderName.ifBlank { "Device" } }
            .map { (folderName, list) ->
                FolderSummary(
                    name = folderName,
                    tracks = list.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.name.lowercase() }

        val refsByPlaylist = crossRefs.groupBy { it.playlistId }
        val playlistSummaries = playlists.map { pl ->
            val plTracks = refsByPlaylist[pl.id]
                .orEmpty()
                .mapNotNull { trackMap[it.trackId] }
            PlaylistSummary(
                id = pl.id,
                name = pl.name,
                createdAtMs = pl.createdAtMs,
                tracks = plTracks
            )
        }

        // Touch statMap to avoid unused var warning if refactored
        statMap.size

        LibraryUiState(
            allTracks = allTracks,
            favoriteIds = favoriteIds,
            favoriteTracks = favoriteTracks,
            recentlyPlayed = recentlyPlayed,
            mostPlayed = mostPlayed,
            playCounts = playCounts,
            albums = albums,
            artists = artists,
            folders = folders,
            playlists = playlistSummaries
        )
    }

    override suspend fun rescanMediaStore(unknownArtist: String, unknownAlbum: String) {
        _isScanning.value = true
        try {
            mediaStoreTracks.value = scanner.scanDeviceAudio(unknownArtist, unknownAlbum)
        } finally {
            _isScanning.value = false
        }
    }

    override suspend fun importDocumentUris(
        uris: List<Uri>,
        unknownArtist: String,
        unknownAlbum: String
    ): Int {
        val entities = uris.mapNotNull { uri ->
            scanner.readTrackFromUri(uri, unknownArtist, unknownAlbum)?.let { track ->
                ImportedTrackEntity(
                    id = track.id,
                    uriString = track.uriString,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    folderName = track.folderName,
                    durationMs = track.durationMs,
                    dateAddedMs = System.currentTimeMillis()
                )
            }
        }
        if (entities.isNotEmpty()) {
            dao.upsertImportedTracks(entities)
        }
        return entities.size
    }

    override suspend fun removeImportedTrack(trackId: String) {
        dao.deleteImportedTrack(trackId)
    }

    override suspend fun recordTrackPlayed(trackId: String) {
        val existing = dao.getStat(trackId)
        val updated = if (existing != null) {
            existing.copy(
                playCount = existing.playCount + 1,
                lastPlayedAtMs = System.currentTimeMillis()
            )
        } else {
            PlaybackStatEntity(
                trackId = trackId,
                playCount = 1,
                lastPlayedAtMs = System.currentTimeMillis(),
                isFavorite = false
            )
        }
        dao.upsertStat(updated)
    }

    override suspend fun toggleFavorite(trackId: String): Boolean {
        val existing = dao.getStat(trackId)
        val newFav = !(existing?.isFavorite ?: false)
        val updated = existing?.copy(isFavorite = newFav) ?: PlaybackStatEntity(
            trackId = trackId,
            playCount = 0,
            lastPlayedAtMs = 0L,
            isFavorite = newFav
        )
        dao.upsertStat(updated)
        return newFav
    }

    override suspend fun createPlaylist(name: String): Long? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        return dao.insertPlaylist(PlaylistEntity(name = trimmed))
    }

    override suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        dao.renamePlaylist(playlistId, trimmed)
    }

    override suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    override suspend fun addTrackToPlaylist(playlistId: Long, trackId: String): Boolean {
        if (dao.isTrackInPlaylist(playlistId, trackId)) return false
        dao.addTrackToPlaylist(PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId))
        return true
    }

    override suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        dao.removeTrackFromPlaylist(playlistId, trackId)
    }
}

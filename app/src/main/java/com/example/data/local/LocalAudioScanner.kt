package com.example.data.local

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.model.Track
import com.example.data.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalAudioScanner(private val context: Context) {

    private val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

    suspend fun scanDeviceAudio(
        unknownArtistFallback: String,
        unknownAlbumFallback: String
    ): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DATE_ADDED
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 1000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val duration = cursor.getLong(durationCol)
                    if (duration <= 0L) continue

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val albumId = cursor.getLong(albumIdCol)
                    val artworkUri = if (albumId > 0) {
                        ContentUris.withAppendedId(albumArtBaseUri, albumId).toString()
                    } else null

                    val rawTitle = cursor.getString(titleCol).orEmpty().trim()
                    val rawArtist = cursor.getString(artistCol).orEmpty().trim()
                    val rawAlbum = cursor.getString(albumCol).orEmpty().trim()
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                    val folder = extractFolderName(filePath)

                    tracks.add(
                        Track(
                            id = "ms_$id",
                            uriString = contentUri.toString(),
                            title = rawTitle.ifEmpty { unknownAlbumFallback },
                            artist = if (rawArtist.isEmpty() || rawArtist == "<unknown>") {
                                unknownArtistFallback
                            } else rawArtist,
                            album = if (rawAlbum.isEmpty() || rawAlbum == "<unknown>") {
                                unknownAlbumFallback
                            } else rawAlbum,
                            albumId = albumId,
                            folderName = folder,
                            durationMs = duration,
                            artworkUriString = artworkUri,
                            source = TrackSource.MEDIA_STORE,
                            dateAddedSec = cursor.getLong(dateCol)
                        )
                    )
                }
            }
        }
        tracks
    }

    suspend fun readTrackFromUri(
        uri: Uri,
        unknownArtistFallback: String,
        unknownAlbumFallback: String
    ): Track? = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(uri)
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var durationMs = 0L

        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(context, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim()
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.trim()
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.trim()
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        }
        runCatching { retriever.release() }

        val fallbackTitle = displayName
            ?.substringBeforeLast('.')
            ?.trim()
            ?.ifEmpty { null }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
            ?: return@withContext null

        val uriHash = uri.toString().hashCode().toUInt().toString(16)
        Track(
            id = "saf_$uriHash",
            uriString = uri.toString(),
            title = title?.ifEmpty { null } ?: fallbackTitle,
            artist = artist?.ifEmpty { null } ?: unknownArtistFallback,
            album = album?.ifEmpty { null } ?: unknownAlbumFallback,
            folderName = "Imported",
            durationMs = durationMs,
            source = TrackSource.PICKED_DOCUMENT,
            dateAddedSec = System.currentTimeMillis() / 1000L
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    private fun extractFolderName(path: String): String {
        if (path.isBlank()) return ""
        val parent = path.substringBeforeLast('/', "")
        return parent.substringAfterLast('/', "")
    }
}

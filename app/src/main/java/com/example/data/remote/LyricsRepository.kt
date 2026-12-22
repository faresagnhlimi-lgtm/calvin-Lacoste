package com.example.data.remote

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.example.data.local.db.LyricsEntity
import com.example.data.local.db.SpotymeDao
import com.example.data.model.LyricsSource
import com.example.data.model.Track
import com.example.data.model.TrackLyrics
import com.example.data.model.TrackSource
import com.example.data.model.parseLrc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Resolves synced (LRC) and plain lyrics for BOTH local device audio files and online tracks.
 *
 * Lookup priority:
 * 1. Room local cache (offline-ready, preserves user custom lyrics too)
 * 2. Local companion `.lrc` sidecar file next to the audio file (when accessible)
 * 3. LRCLIB public API (`/api/get`, falling back to `/api/search`) — no API key required
 */
class LyricsRepository(
    private val context: Context,
    private val dao: SpotymeDao
) {

    suspend fun getLyrics(
        track: Track,
        forceRefresh: Boolean = false,
        overrideTitle: String? = null,
        overrideArtist: String? = null
    ): LyricsFetchResult = withContext(Dispatchers.IO) {
        // 1. Check Room cache first unless user explicitly requested refresh or manual override.
        if (!forceRefresh && overrideTitle == null && overrideArtist == null) {
            val cached = dao.getLyrics(track.id)
            if (cached != null) {
                return@withContext LyricsFetchResult.Success(cached.toModel(fromCache = true))
            }
        }

        // 2. For local files, attempt to read a companion `.lrc` file if present on disk.
        if (overrideTitle == null && overrideArtist == null && track.source == TrackSource.MEDIA_STORE) {
            readCompanionLrc(track.uriString)?.let { rawLrc ->
                val parsed = parseLrc(rawLrc)
                val plain = if (parsed.isNotEmpty()) parsed.joinToString("\n") { it.text } else rawLrc.trim()
                val entity = LyricsEntity(
                    trackId = track.id,
                    title = track.title,
                    artist = track.artist,
                    plainLyrics = plain,
                    syncedLrc = if (parsed.isNotEmpty()) rawLrc else "",
                    source = LyricsSource.LOCAL_LRC.name,
                    updatedAtMs = System.currentTimeMillis()
                )
                dao.upsertLyrics(entity)
                return@withContext LyricsFetchResult.Success(entity.toModel(fromCache = false))
            }
        }

        // 3. Query LRCLIB online API.
        val cleanTitle = cleanMetadataForSearch(overrideTitle ?: track.title)
        val cleanArtist = cleanArtistForSearch(overrideArtist ?: track.artist)
        val durationSec = if (track.durationMs > 35_000L) {
            (track.durationMs / 1000L).toInt()
        } else {
            null
        }

        if (cleanTitle.isEmpty()) {
            return@withContext LyricsFetchResult.NotFound
        }

        val remoteResult = runCatching {
            val exact = if (cleanArtist.isNotEmpty()) {
                fetchExactLrclib(cleanTitle, cleanArtist, track.album.takeIf { overrideTitle == null }, durationSec)
            } else null
            exact ?: fetchSearchLrclib(cleanTitle, cleanArtist)
        }

        remoteResult.fold(
            onSuccess = { remote ->
                if (remote == null) {
                    LyricsFetchResult.NotFound
                } else {
                    val entity = LyricsEntity(
                        trackId = track.id,
                        title = cleanTitle,
                        artist = cleanArtist,
                        plainLyrics = remote.plainLyrics,
                        syncedLrc = remote.syncedLrc,
                        source = remote.source.name,
                        updatedAtMs = System.currentTimeMillis()
                    )
                    dao.upsertLyrics(entity)
                    LyricsFetchResult.Success(entity.toModel(fromCache = false))
                }
            },
            onFailure = { err ->
                LyricsFetchResult.Error(err.localizedMessage ?: "Network error")
            }
        )
    }

    suspend fun saveCustomLyrics(track: Track, rawText: String): TrackLyrics =
        withContext(Dispatchers.IO) {
            val trimmed = rawText.trim()
            val parsed = parseLrc(trimmed)
            val synced = if (parsed.isNotEmpty()) trimmed else ""
            val plain = if (parsed.isNotEmpty()) parsed.joinToString("\n") { it.text } else trimmed
            val entity = LyricsEntity(
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                plainLyrics = plain,
                syncedLrc = synced,
                source = LyricsSource.USER_CUSTOM.name,
                updatedAtMs = System.currentTimeMillis()
            )
            dao.upsertLyrics(entity)
            entity.toModel(fromCache = false)
        }

    suspend fun deleteCachedLyrics(trackId: String) = withContext(Dispatchers.IO) {
        dao.deleteLyrics(trackId)
    }

    private fun fetchExactLrclib(
        title: String,
        artist: String,
        album: String?,
        durationSec: Int?
    ): RemoteLyricsPayload? {
        val sb = StringBuilder("https://lrclib.net/api/get")
        sb.append("?track_name=").append(URLEncoder.encode(title, "UTF-8"))
        sb.append("&artist_name=").append(URLEncoder.encode(artist, "UTF-8"))
        if (!album.isNullOrBlank() && !album.equals("Unknown Album", ignoreCase = true)) {
            sb.append("&album_name=").append(URLEncoder.encode(album.trim(), "UTF-8"))
        }
        if (durationSec != null && durationSec > 0) {
            sb.append("&duration=").append(durationSec)
        }

        val (code, body) = httpGet(sb.toString())
        if (code == 404) return null
        if (code !in 200..299) throw IllegalStateException("HTTP $code")
        return parseLrclibObject(JSONObject(body))
    }

    private fun fetchSearchLrclib(title: String, artist: String): RemoteLyricsPayload? {
        val q = listOf(artist, title).filter { it.isNotBlank() }.joinToString(" ")
        val url = "https://lrclib.net/api/search?q=${URLEncoder.encode(q, "UTF-8")}"
        val (code, body) = httpGet(url)
        if (code == 404) return null
        if (code !in 200..299) throw IllegalStateException("HTTP $code")

        val arr = JSONArray(body)
        if (arr.length() == 0) return null

        // Prefer entries that include synced LRC lyrics.
        var fallbackPlain: RemoteLyricsPayload? = null
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val payload = parseLrclibObject(obj) ?: continue
            if (payload.syncedLrc.isNotBlank()) return payload
            if (fallbackPlain == null) fallbackPlain = payload
        }
        return fallbackPlain
    }

    private fun parseLrclibObject(obj: JSONObject): RemoteLyricsPayload? {
        if (obj.optBoolean("instrumental", false)) return null
        val synced = obj.optString("syncedLyrics").takeUnless { it == "null" }?.trim().orEmpty()
        val plainRaw = obj.optString("plainLyrics").takeUnless { it == "null" }?.trim().orEmpty()
        val plain = if (plainRaw.isNotEmpty()) {
            plainRaw
        } else {
            parseLrc(synced).joinToString("\n") { it.text }
        }
        if (synced.isEmpty() && plain.isEmpty()) return null
        return RemoteLyricsPayload(
            plainLyrics = plain,
            syncedLrc = synced,
            source = if (synced.isNotEmpty()) LyricsSource.ONLINE_SYNCED else LyricsSource.ONLINE_PLAIN
        )
    }

    private fun httpGet(urlStr: String): Pair<Int, String> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Spotyme/2.0 (Android Music Player)")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            code to body
        } finally {
            conn.disconnect()
        }
    }

    private fun readCompanionLrc(uriString: String): String? = runCatching {
        val uri = Uri.parse(uriString)
        val projection = arrayOf(MediaStore.Audio.Media.DATA)
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val path = cursor.getString(0) ?: return@runCatching null
                val audioFile = File(path)
                val lrcFile = File(audioFile.parentFile, audioFile.nameWithoutExtension + ".lrc")
                if (lrcFile.exists() && lrcFile.canRead() && lrcFile.length() in 1..500_000) {
                    return@runCatching lrcFile.readText(Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
                }
            }
        }
        null
    }.getOrNull()

    private fun cleanMetadataForSearch(raw: String): String {
        return raw
            .replace(Regex("""\.(mp3|m4a|flac|wav|ogg|aac|opus)$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\((official|lyric|audio|video|hd|hq|4k|feat\.|ft\.).*?\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[.*?]"""), "")
            .replace('_', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun cleanArtistForSearch(raw: String): String {
        val cleaned = raw.trim()
        return if (cleaned.equals("Unknown Artist", ignoreCase = true) ||
            cleaned.equals("فنان غير معروف", ignoreCase = true) ||
            cleaned.startsWith("<unknown>", ignoreCase = true)
        ) "" else cleaned
    }

    private fun LyricsEntity.toModel(fromCache: Boolean): TrackLyrics {
        val parsedLines = if (syncedLrc.isNotBlank()) parseLrc(syncedLrc) else emptyList()
        val parsedSource = runCatching { LyricsSource.valueOf(source) }
            .getOrDefault(if (parsedLines.isNotEmpty()) LyricsSource.ONLINE_SYNCED else LyricsSource.ONLINE_PLAIN)
        return TrackLyrics(
            trackId = trackId,
            plainLyrics = plainLyrics,
            syncedLrc = syncedLrc,
            syncedLines = parsedLines,
            source = parsedSource,
            fromCache = fromCache
        )
    }

    private data class RemoteLyricsPayload(
        val plainLyrics: String,
        val syncedLrc: String,
        val source: LyricsSource
    )
}

sealed interface LyricsFetchResult {
    data class Success(val lyrics: TrackLyrics) : LyricsFetchResult
    data object NotFound : LyricsFetchResult
    data class Error(val message: String) : LyricsFetchResult
}

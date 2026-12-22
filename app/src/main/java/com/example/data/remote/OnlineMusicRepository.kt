package com.example.data.remote

import com.example.data.model.Track
import com.example.data.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class OnlineArtist(
    val id: String,
    val name: String,
    val handle: String,
    val avatarUrl: String?,
    val trackCount: Int,
    val followerCount: Int,
    val isVerified: Boolean
)

data class OnlineSearchPayload(
    val tracks: List<Track>,
    val artists: List<OnlineArtist>
)

data class SuggestedAlbum(
    val collectionId: Long,
    val name: String,
    val artist: String,
    val artworkUriString: String?,
    val trackCount: Int
)

data class HomeSuggestionsPayload(
    val tracks: List<Track>,
    val albums: List<SuggestedAlbum>
)

data class HomeSuggestionsUiState(
    val isOnline: Boolean = true,
    val isLoading: Boolean = false,
    val isLimitedOffline: Boolean = false,
    val tracks: List<Track> = emptyList(),
    val albums: List<SuggestedAlbum> = emptyList(),
    val errorMessage: String? = null
)

/**
 * Online music repository (no API key required):
 * 1. Primary: Audius public v1 REST API — legal, free, full-length streaming tracks
 *    using lowercase `app_name=spotyme` and automatic discovery-host fallback.
 * 2. Supplement / Album catalog: iTunes Search API — provides full song duration
 *    metadata (`trackTimeMillis`) for exact LRCLIB lyrics matching and album discovery.
 */
class OnlineMusicRepository {

    @Volatile
    private var activeAudiusBaseUrl: String = DEFAULT_AUDIUS_BASE

    suspend fun searchSongs(query: String, limit: Int = 50): Result<List<Track>> =
        searchCatalog(query, limit).map { it.tracks }

    suspend fun searchCatalog(query: String, limit: Int = 50): Result<OnlineSearchPayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = query.trim()
                if (trimmed.isEmpty()) return@runCatching OnlineSearchPayload(emptyList(), emptyList())

                val lowerQuery = trimmed.lowercase()
                var audiusError: Throwable? = null

                val (audiusTracks, audiusArtists, itunesTracks) = coroutineScope {
                    val tracksDeferred = async {
                        runCatching { searchAudiusTracks(trimmed, limit) }
                            .onFailure { audiusError = it }
                            .getOrDefault(emptyList())
                    }
                    val artistsDeferred = async {
                        runCatching { searchAudiusArtists(trimmed, limit = 10) }
                            .getOrDefault(emptyList())
                    }
                    val itunesDeferred = async {
                        runCatching {
                            val body = httpGet(
                                "https://itunes.apple.com/search?term=${URLEncoder.encode(trimmed, "UTF-8")}&media=music&entity=song&limit=30"
                            )
                            parseItunesTracksResponse(body)
                        }.getOrDefault(emptyList())
                    }
                    Triple(tracksDeferred.await(), artistsDeferred.await(), itunesDeferred.await())
                }

                // Automatically pull full songs from the best-matching Audius artist when the query matches them
                val bestArtist = audiusArtists.firstOrNull { artist ->
                    artist.trackCount > 0 && (
                        artist.name.lowercase().contains(lowerQuery) ||
                            artist.handle.lowercase().contains(lowerQuery) ||
                            lowerQuery.contains(artist.name.lowercase())
                        )
                } ?: audiusArtists.firstOrNull { it.trackCount > 0 }

                val artistFullTracks = if (bestArtist != null) {
                    runCatching { fetchAudiusArtistTracksInternal(bestArtist.id, limit = 30) }
                        .getOrDefault(emptyList())
                } else emptyList()

                val allAudiusTracks = mergeDeduplicated(
                    primary = artistFullTracks,
                    fallback = audiusTracks,
                    maxSize = limit + 20
                )

                if (allAudiusTracks.isEmpty() && itunesTracks.isEmpty() && audiusArtists.isEmpty() && audiusError != null) {
                    throw audiusError!!
                }

                val merged = mergeDeduplicated(
                    primary = allAudiusTracks,
                    fallback = itunesTracks,
                    maxSize = limit + 30
                )

                OnlineSearchPayload(
                    tracks = merged,
                    artists = audiusArtists
                )
            }
        }

    suspend fun fetchArtistTracks(artistId: String, limit: Int = 50): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                fetchAudiusArtistTracksInternal(artistId, limit)
            }
        }

    suspend fun fetchHomeSuggestions(preferArabic: Boolean): Result<HomeSuggestionsPayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                val audiusTracks = runCatching {
                    if (preferArabic) {
                        val arabicSearch = searchAudiusTracks("arabic", 14)
                        if (arabicSearch.size >= 6) arabicSearch
                        else mergeDeduplicated(arabicSearch, fetchAudiusTrending(14), 14)
                    } else {
                        fetchAudiusTrending(14)
                    }
                }.getOrDefault(emptyList())

                val songTerm = if (preferArabic) "arabic hits" else "top pop hits"
                val albumTerm = if (preferArabic) "arabic album" else "best pop album"
                val itunesTracks = if (audiusTracks.size < 8) {
                    runCatching {
                        val songsJson = httpGet(
                            "https://itunes.apple.com/search?term=${URLEncoder.encode(songTerm, "UTF-8")}&media=music&entity=song&limit=12"
                        )
                        parseItunesTracksResponse(songsJson)
                    }.getOrDefault(emptyList())
                } else emptyList()

                val albums = runCatching {
                    val albumsJson = httpGet(
                        "https://itunes.apple.com/search?term=${URLEncoder.encode(albumTerm, "UTF-8")}&media=music&entity=album&limit=10"
                    )
                    parseAlbumsResponse(albumsJson)
                }.getOrDefault(emptyList())

                val mergedTracks = mergeDeduplicated(audiusTracks, itunesTracks, maxSize = 14)
                if (mergedTracks.isEmpty() && albums.isEmpty()) {
                    throw IllegalStateException("No online suggestions available")
                }

                HomeSuggestionsPayload(
                    tracks = mergedTracks,
                    albums = albums
                )
            }
        }

    suspend fun fetchAlbumTracks(collectionId: Long): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val json = httpGet("https://itunes.apple.com/lookup?id=$collectionId&entity=song")
                parseItunesTracksResponse(json)
            }
        }

    private fun searchAudiusTracks(query: String, limit: Int): List<Track> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val path = "/v1/tracks/search?query=$encoded&app_name=$AUDIUS_APP_NAME&limit=$limit"
        val (baseUrl, body) = fetchFromAudius(path)
        return parseAudiusTracksResponse(body, baseUrl)
    }

    private fun searchAudiusArtists(query: String, limit: Int): List<OnlineArtist> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val path = "/v1/users/search?query=$encoded&app_name=$AUDIUS_APP_NAME&limit=$limit"
        val (_, body) = fetchFromAudius(path)
        return parseAudiusArtistsResponse(body)
    }

    private fun fetchAudiusArtistTracksInternal(artistId: String, limit: Int): List<Track> {
        val encodedId = URLEncoder.encode(artistId, "UTF-8")
        val path = "/v1/users/$encodedId/tracks?app_name=$AUDIUS_APP_NAME&limit=$limit"
        val (baseUrl, body) = fetchFromAudius(path)
        return parseAudiusTracksResponse(body, baseUrl)
    }

    private fun fetchAudiusTrending(limit: Int): List<Track> {
        val path = "/v1/tracks/trending?app_name=$AUDIUS_APP_NAME&limit=$limit"
        val (baseUrl, body) = fetchFromAudius(path)
        return parseAudiusTracksResponse(body, baseUrl)
    }

    private fun fetchFromAudius(path: String): Pair<String, String> {
        val candidates = ArrayList<String>()
        candidates.add(activeAudiusBaseUrl)
        if (DEFAULT_AUDIUS_BASE !in candidates) candidates.add(DEFAULT_AUDIUS_BASE)
        if (FALLBACK_AUDIUS_BASE !in candidates) candidates.add(FALLBACK_AUDIUS_BASE)

        var lastError: Throwable? = null
        for (base in candidates) {
            val res = runCatching { httpGet("$base$path") }
            if (res.isSuccess) {
                activeAudiusBaseUrl = base
                return base to res.getOrThrow()
            }
            lastError = res.exceptionOrNull()
        }

        // Discover an alternate healthy Audius node from the root registry
        val discovered = runCatching {
            val rootJson = httpGet(DEFAULT_AUDIUS_BASE)
            val data = JSONObject(rootJson).optJSONArray("data")
            if (data != null && data.length() > 0) data.optString(0).trimEnd('/') else null
        }.getOrNull()

        if (!discovered.isNullOrBlank() && discovered.startsWith("https://")) {
            val body = httpGet("$discovered$path")
            activeAudiusBaseUrl = discovered
            return discovered to body
        }

        throw (lastError ?: IllegalStateException("Unable to reach Audius"))
    }

    private fun mergeDeduplicated(
        primary: List<Track>,
        fallback: List<Track>,
        maxSize: Int
    ): List<Track> {
        val seen = HashSet<String>()
        val result = ArrayList<Track>(maxSize)
        (primary + fallback).forEach { track ->
            val key = "${track.title.trim().lowercase()}|${track.artist.trim().lowercase()}"
            if (seen.add(key) && result.size < maxSize) {
                result.add(track)
            }
        }
        return result
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Spotyme/2.0 (Android Music Player)")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun parseAudiusTracksResponse(json: String, baseUrl: String): List<Track> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("data") ?: return emptyList()
        val list = ArrayList<Track>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val trackId = obj.optString("id").trim()
            if (trackId.isEmpty()) continue
            val isStreamable = obj.optBoolean("is_streamable", true)
            if (!isStreamable) continue

            val title = obj.optString("title").trim().ifEmpty { continue }
            val userObj = obj.optJSONObject("user")
            val artist = userObj?.optString("name")?.trim().orEmpty().ifEmpty { "Unknown Artist" }
            val durationSec = obj.optLong("duration", 0L)
            if (durationSec < 45L) continue // Skip ultra-short clips/snippets so results stay full-length

            val artworkObj = obj.optJSONObject("artwork")
            val artworkUrl = artworkObj?.optString("480x480")?.takeIf { it.isNotBlank() && it != "null" }
                ?: artworkObj?.optString("1000x1000")?.takeIf { it.isNotBlank() && it != "null" }
                ?: artworkObj?.optString("150x150")?.takeIf { it.isNotBlank() && it != "null" }

            val genre = obj.optString("genre").trim().ifEmpty { "Online Full" }

            list.add(
                Track(
                    id = "${AUDIUS_ID_PREFIX}$trackId",
                    uriString = "$baseUrl/v1/tracks/$trackId/stream?app_name=$AUDIUS_APP_NAME",
                    title = title,
                    artist = artist,
                    album = genre,
                    albumId = -1L,
                    folderName = "Online",
                    durationMs = durationSec * 1000L,
                    artworkUriString = artworkUrl,
                    source = TrackSource.REMOTE_STREAM,
                    dateAddedSec = System.currentTimeMillis() / 1000L
                )
            )
        }
        return list
    }

    private fun parseAudiusArtistsResponse(json: String): List<OnlineArtist> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("data") ?: return emptyList()
        val list = ArrayList<OnlineArtist>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isEmpty()) continue
            val name = obj.optString("name").trim().ifEmpty { continue }
            val handle = obj.optString("handle").trim()
            val trackCount = obj.optInt("track_count", 0)
            if (trackCount <= 0) continue
            val picObj = obj.optJSONObject("profile_picture")
            val avatarUrl = picObj?.optString("480x480")?.takeIf { it.isNotBlank() && it != "null" }
                ?: picObj?.optString("150x150")?.takeIf { it.isNotBlank() && it != "null" }
                ?: picObj?.optString("1000x1000")?.takeIf { it.isNotBlank() && it != "null" }
            list.add(
                OnlineArtist(
                    id = id,
                    name = name,
                    handle = handle,
                    avatarUrl = avatarUrl,
                    trackCount = trackCount,
                    followerCount = obj.optInt("follower_count", 0),
                    isVerified = obj.optBoolean("verified", false)
                )
            )
        }
        return list.sortedWith(
            compareByDescending<OnlineArtist> { it.isVerified }
                .thenByDescending { it.followerCount }
                .thenByDescending { it.trackCount }
        )
    }

    private fun parseItunesTracksResponse(json: String): List<Track> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("results") ?: return emptyList()
        val list = ArrayList<Track>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (obj.optString("wrapperType") == "collection") continue
            val previewUrl = obj.optString("previewUrl").trim()
            if (previewUrl.isEmpty()) continue
            val trackId = obj.optLong("trackId", -1L)
            if (trackId <= 0L) continue
            val title = obj.optString("trackName").trim().ifEmpty { continue }
            val artist = obj.optString("artistName").trim().ifEmpty { "Unknown Artist" }
            val album = obj.optString("collectionName").trim()
            val fullDurationMs = obj.optLong("trackTimeMillis", 0L).takeIf { it > 0L } ?: 30_000L
            val artwork100 = obj.optString("artworkUrl100").trim()
            val artwork600 = if (artwork100.isNotEmpty()) {
                artwork100.replace("100x100bb", "600x600bb")
            } else null

            list.add(
                Track(
                    id = "itunes_$trackId",
                    uriString = previewUrl,
                    title = title,
                    artist = artist,
                    album = album,
                    albumId = obj.optLong("collectionId", -1L),
                    folderName = "Online",
                    durationMs = fullDurationMs,
                    artworkUriString = artwork600,
                    source = TrackSource.REMOTE_STREAM,
                    dateAddedSec = System.currentTimeMillis() / 1000L
                )
            )
        }
        return list
    }

    private fun parseAlbumsResponse(json: String): List<SuggestedAlbum> {
        val root = JSONObject(json)
        val arr = root.optJSONArray("results") ?: return emptyList()
        val list = ArrayList<SuggestedAlbum>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val collectionId = obj.optLong("collectionId", -1L)
            if (collectionId <= 0L) continue
            val name = obj.optString("collectionName").trim().ifEmpty { continue }
            val artist = obj.optString("artistName").trim().ifEmpty { "Unknown Artist" }
            val artwork100 = obj.optString("artworkUrl100").trim()
            val artwork600 = if (artwork100.isNotEmpty()) {
                artwork100.replace("100x100bb", "600x600bb")
            } else null
            list.add(
                SuggestedAlbum(
                    collectionId = collectionId,
                    name = name,
                    artist = artist,
                    artworkUriString = artwork600,
                    trackCount = obj.optInt("trackCount", 0)
                )
            )
        }
        return list
    }

    companion object {
        const val AUDIUS_ID_PREFIX = "audius_"
        private const val AUDIUS_APP_NAME = "spotyme"
        private const val DEFAULT_AUDIUS_BASE = "https://api.audius.co"
        private const val FALLBACK_AUDIUS_BASE = "https://discoveryprovider.audius.co"

        fun isFullOnlineTrack(trackId: String): Boolean = trackId.startsWith(AUDIUS_ID_PREFIX)
    }
}

package com.example.data.model

data class AlbumSummary(
    val key: String,
    val name: String,
    val artist: String,
    val albumId: Long,
    val artworkUriString: String?,
    val tracks: List<Track>
) {
    val trackCount: Int get() = tracks.size
}

data class ArtistSummary(
    val name: String,
    val albumCount: Int,
    val artworkUriString: String?,
    val tracks: List<Track>
) {
    val trackCount: Int get() = tracks.size
}

data class FolderSummary(
    val name: String,
    val tracks: List<Track>
) {
    val trackCount: Int get() = tracks.size
}

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val tracks: List<Track>
) {
    val trackCount: Int get() = tracks.size
}

data class LibraryUiState(
    val allTracks: List<Track> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val favoriteTracks: List<Track> = emptyList(),
    val recentlyPlayed: List<Track> = emptyList(),
    val mostPlayed: List<Track> = emptyList(),
    val playCounts: Map<String, Int> = emptyMap(),
    val albums: List<AlbumSummary> = emptyList(),
    val artists: List<ArtistSummary> = emptyList(),
    val folders: List<FolderSummary> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList()
)

enum class LibraryCategory {
    SONGS,
    ARTISTS,
    ALBUMS,
    FOLDERS,
    PLAYLISTS
}

enum class SearchFilter {
    ALL,
    SONGS,
    ARTISTS,
    ALBUMS,
    PLAYLISTS
}

sealed interface CollectionDetail {
    data object Favorites : CollectionDetail
    data object RecentlyPlayed : CollectionDetail
    data object MostPlayed : CollectionDetail
    data class Artist(val name: String) : CollectionDetail
    data class Album(val key: String) : CollectionDetail
    data class Folder(val name: String) : CollectionDetail
    data class Playlist(val playlistId: Long) : CollectionDetail
}

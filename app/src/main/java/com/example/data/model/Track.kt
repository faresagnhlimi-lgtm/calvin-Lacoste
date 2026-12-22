package com.example.data.model

enum class TrackSource {
    MEDIA_STORE,
    PICKED_DOCUMENT,
    /** Reserved for future licensed streaming integrations without changing player or UI contracts. */
    REMOTE_STREAM
}

data class Track(
    val id: String,
    val uriString: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long = -1L,
    val folderName: String = "",
    val durationMs: Long = 0L,
    val artworkUriString: String? = null,
    val source: TrackSource = TrackSource.MEDIA_STORE,
    val dateAddedSec: Long = 0L
)

fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
    }
}

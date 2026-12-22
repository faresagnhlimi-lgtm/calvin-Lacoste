package com.example.data.model

import com.example.data.remote.OnlineArtist

data class LyricWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val isEstimated: Boolean = false
)

data class LyricLine(
    val timestampMs: Long,
    val text: String,
    val endTimestampMs: Long = timestampMs + 4_000L,
    val words: List<LyricWord> = emptyList(),
    val hasExactWordTimings: Boolean = false
)

enum class LyricsSource {
    LOCAL_LRC,
    ONLINE_SYNCED,
    ONLINE_PLAIN,
    USER_CUSTOM
}

data class TrackLyrics(
    val trackId: String,
    val plainLyrics: String,
    val syncedLrc: String = "",
    val syncedLines: List<LyricLine> = emptyList(),
    val source: LyricsSource = LyricsSource.ONLINE_PLAIN,
    val fromCache: Boolean = false
) {
    val isSynced: Boolean get() = syncedLines.isNotEmpty()
    val hasWordTimestamps: Boolean get() = syncedLines.any { it.hasExactWordTimings }
}

sealed interface LyricsUiState {
    data object Idle : LyricsUiState
    data object Loading : LyricsUiState
    data class Loaded(val lyrics: TrackLyrics) : LyricsUiState
    data object NotFound : LyricsUiState
    data class Error(val message: String) : LyricsUiState
}

sealed interface OnlineSearchState {
    data object Idle : OnlineSearchState
    data object Loading : OnlineSearchState
    data class Results(
        val query: String,
        val tracks: List<Track>,
        val artists: List<OnlineArtist> = emptyList()
    ) : OnlineSearchState
    data class Error(val query: String, val message: String) : OnlineSearchState
}

private val LRC_TAG_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
private val ENHANCED_WORD_TAG_REGEX = Regex("""<(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?>""")

private fun matchToMillis(m: MatchResult): Long {
    val minutes = m.groupValues[1].toLongOrNull() ?: 0L
    val seconds = m.groupValues[2].toLongOrNull() ?: 0L
    val fracRaw = m.groupValues[3]
    val millis = when (fracRaw.length) {
        0 -> 0L
        1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
        2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
        else -> (fracRaw.take(3).toLongOrNull() ?: 0L)
    }
    return minutes * 60_000L + seconds * 1_000L + millis
}

/**
 * Parses standard LRC (`[01:23.45]Line text`) AND enhanced word-synced LRC
 * (`[01:23.45]<01:23.45>Hello <01:23.80>world`) into sorted [LyricLine] entries
 * with per-word timing for karaoke-style highlighting.
 */
fun parseLrc(rawLrc: String): List<LyricLine> {
    if (rawLrc.isBlank()) return emptyList()
    data class RawEntry(
        val timestampMs: Long,
        val rawBody: String
    )

    val rawEntries = mutableListOf<RawEntry>()
    rawLrc.lineSequence().forEach { line ->
        val matches = LRC_TAG_REGEX.findAll(line).toList()
        if (matches.isEmpty()) return@forEach
        val body = line.replace(LRC_TAG_REGEX, "").trim()
        if (body.isEmpty()) return@forEach
        matches.forEach { m ->
            rawEntries.add(RawEntry(timestampMs = matchToMillis(m), rawBody = body))
        }
    }

    val sorted = rawEntries.sortedBy { it.timestampMs }
    return sorted.mapIndexed { idx, entry ->
        val nextLineTs = sorted.getOrNull(idx + 1)?.timestampMs
        val cleanText = entry.rawBody.replace(ENHANCED_WORD_TAG_REGEX, "").replace(Regex("""\s+"""), " ").trim()
        val rawDuration = if (nextLineTs != null && nextLineTs > entry.timestampMs) {
            (nextLineTs - entry.timestampMs).coerceIn(800L, 9_000L)
        } else {
            estimateLineDurationMs(cleanText)
        }
        val lineEnd = entry.timestampMs + rawDuration

        val enhancedWords = parseEnhancedWords(entry.rawBody, lineEnd)
        if (enhancedWords.isNotEmpty()) {
            LyricLine(
                timestampMs = entry.timestampMs,
                text = cleanText,
                endTimestampMs = maxOf(lineEnd, enhancedWords.last().endMs),
                words = enhancedWords,
                hasExactWordTimings = true
            )
        } else {
            LyricLine(
                timestampMs = entry.timestampMs,
                text = cleanText,
                endTimestampMs = lineEnd,
                words = distributeWordsAcrossLine(cleanText, entry.timestampMs, lineEnd),
                hasExactWordTimings = false
            )
        }
    }
}

private fun parseEnhancedWords(rawBody: String, lineEndMs: Long): List<LyricWord> {
    val tags = ENHANCED_WORD_TAG_REGEX.findAll(rawBody).toList()
    if (tags.isEmpty()) return emptyList()

    val words = mutableListOf<LyricWord>()
    tags.forEachIndexed { idx, match ->
        val startMs = matchToMillis(match)
        val segmentStart = match.range.last + 1
        val segmentEnd = tags.getOrNull(idx + 1)?.range?.first ?: rawBody.length
        val chunk = rawBody.substring(segmentStart, segmentEnd).trim()
        if (chunk.isEmpty()) return@forEachIndexed
        val nextStart = tags.getOrNull(idx + 1)?.let(::matchToMillis) ?: lineEndMs
        val endMs = maxOf(startMs + 80L, nextStart)

        val subTokens = chunk.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (subTokens.size == 1) {
            words.add(LyricWord(text = subTokens[0], startMs = startMs, endMs = endMs, isEstimated = false))
        } else {
            words.addAll(distributeWordsAcrossLine(chunk, startMs, endMs, isEstimated = false))
        }
    }
    return words
}

private fun estimateLineDurationMs(text: String): Long {
    val wordCount = text.split(Regex("""\s+""")).count { it.isNotEmpty() }.coerceAtLeast(1)
    return (wordCount * 420L + 600L).coerceIn(1_800L, 6_500L)
}

/**
 * Distributes a line's active window across its words weighted by character length so
 * word-by-word karaoke highlighting flows naturally alongside the vocal cadence.
 */
private fun distributeWordsAcrossLine(
    text: String,
    startMs: Long,
    endMs: Long,
    isEstimated: Boolean = true
): List<LyricWord> {
    val tokens = text.split(Regex("""\s+""")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return emptyList()
    val totalWindow = (endMs - startMs).coerceAtLeast(tokens.size * 120L)
    // Reserve tiny trailing breath (8%) so last word completes right before line change
    val singingWindow = (totalWindow * 0.92f).toLong().coerceAtLeast(tokens.size * 90L)
    val weights = tokens.map { it.length.coerceAtLeast(2).toFloat() + 1.2f }
    val weightSum = weights.sum().coerceAtLeast(1f)

    var cursor = startMs
    return tokens.mapIndexed { idx, word ->
        val slice = ((weights[idx] / weightSum) * singingWindow).toLong().coerceAtLeast(70L)
        val wEnd = if (idx == tokens.lastIndex) startMs + singingWindow else cursor + slice
        val item = LyricWord(text = word, startMs = cursor, endMs = wEnd, isEstimated = isEstimated)
        cursor = wEnd
        item
    }
}

/**
 * Finds the active lyric line index for [positionMs] using binary search.
 */
fun findActiveLyricIndex(lines: List<LyricLine>, positionMs: Long): Int {
    if (lines.isEmpty()) return -1
    var lo = 0
    var hi = lines.lastIndex
    var ans = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (lines[mid].timestampMs <= positionMs) {
            ans = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return ans
}

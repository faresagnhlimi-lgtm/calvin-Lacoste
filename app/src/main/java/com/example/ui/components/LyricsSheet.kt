package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.LyricsSource
import com.example.data.model.LyricsUiState
import com.example.data.model.ThemeMode
import com.example.data.model.Track
import com.example.data.model.findActiveLyricIndex
import com.example.data.model.formatDuration
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.OrchidMagenta
import com.example.ui.theme.VioletBright
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsSheet(
    track: Track?,
    lyricsState: LyricsUiState,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    playbackSpeed: Float,
    themeMode: ThemeMode,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onRefresh: () -> Unit,
    onManualSearch: (title: String, artist: String) -> Unit,
    onSaveCustomLyrics: (rawText: String) -> Unit,
    onSeekTo: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showEditDialog by remember { mutableStateOf(false) }
    var showManualSearchDialog by remember { mutableStateOf(false) }
    var syncOffsetMs by remember(track?.id) { mutableLongStateOf(0L) }

    // 60 FPS smooth clock interpolated between MediaController position ticks
    var smoothPositionMs by remember(track?.id) { mutableLongStateOf(positionMs) }
    LaunchedEffect(positionMs, isPlaying, playbackSpeed, track?.id) {
        smoothPositionMs = positionMs
        if (!isPlaying) return@LaunchedEffect
        val anchorPos = positionMs
        val anchorNanos = withFrameNanos { it }
        while (true) {
            val nowNanos = withFrameNanos { it }
            val elapsedMs = ((nowNanos - anchorNanos) / 1_000_000L)
            val predicted = anchorPos + (elapsedMs * playbackSpeed).toLong()
            smoothPositionMs = if (durationMs > 0L) predicted.coerceIn(0L, durationMs) else predicted.coerceAtLeast(0L)
        }
    }

    val effectiveLyricsPosMs = (smoothPositionMs + syncOffsetMs).coerceAtLeast(0L)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
        ) {
            SpotymeAmbientBackdrop(
                themeMode = themeMode,
                animateOrbs = isPlaying,
                intensity = if (isPlaying) 0.9f else 0.55f
            )
            FloatingMusicNotes(
                isActive = isPlaying,
                noteCount = 7,
                alphaScale = if (isPlaying) 0.35f else 0.16f,
                modifier = Modifier.fillMaxSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.lyrics_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (track != null) {
                            Text(
                                text = "${track.title} • ${track.artist}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (track != null) {
                        IconButton(
                            onClick = { showManualSearchDialog = true },
                            modifier = Modifier.testTag("lyrics_manual_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.lyrics_manual_search),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("lyrics_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.lyrics_add_custom),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("lyrics_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.lyrics_refresh),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Badges + Sync Offset Fine-Tune Bar
                if (lyricsState is LyricsUiState.Loaded) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val badgeRes = when {
                        lyricsState.lyrics.source == LyricsSource.USER_CUSTOM -> R.string.lyrics_badge_custom
                        lyricsState.lyrics.source == LyricsSource.LOCAL_LRC -> R.string.lyrics_badge_local_lrc
                        lyricsState.lyrics.isSynced -> R.string.lyrics_word_sync_badge
                        else -> R.string.lyrics_badge_plain
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = stringResource(badgeRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (lyricsState.lyrics.fromCache) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = stringResource(R.string.lyrics_badge_cached),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        if (lyricsState.lyrics.isSynced) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                TextButton(
                                    onClick = { syncOffsetMs -= 500L },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.testTag("lyrics_sync_early_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.lyrics_sync_early),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                if (syncOffsetMs != 0L) {
                                    val secText = String.format(Locale.US, "%+.1fs", syncOffsetMs / 1000f)
                                    Text(
                                        text = secText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clickable { syncOffsetMs = 0L }
                                            .padding(horizontal = 4.dp)
                                    )
                                }
                                TextButton(
                                    onClick = { syncOffsetMs += 500L },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.testTag("lyrics_sync_late_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.lyrics_sync_late),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                // Body
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        track == null -> Text(
                            text = stringResource(R.string.nothing_playing),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        lyricsState is LyricsUiState.Loading -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.lyrics_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        lyricsState is LyricsUiState.Loaded -> {
                            val lyrics = lyricsState.lyrics
                            if (lyrics.isSynced) {
                                val activeIndex = remember(lyrics.syncedLines, effectiveLyricsPosMs) {
                                    findActiveLyricIndex(lyrics.syncedLines, effectiveLyricsPosMs)
                                }
                                val listState = rememberLazyListState()
                                LaunchedEffect(activeIndex) {
                                    if (activeIndex >= 0 && !listState.isScrollInProgress) {
                                        val target = (activeIndex - 2).coerceAtLeast(0)
                                        listState.animateScrollToItem(target)
                                    }
                                }

                                val activeTextColor = MaterialTheme.colorScheme.onBackground

                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(top = 28.dp, bottom = 52.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    itemsIndexed(lyrics.syncedLines) { idx, line ->
                                        val isCurrent = idx == activeIndex
                                        val isPast = idx < activeIndex

                                        val containerBg by animateColorAsState(
                                            targetValue = if (isCurrent) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                            } else {
                                                Color.Transparent
                                            },
                                            animationSpec = tween(220),
                                            label = "lyric_row_bg"
                                        )

                                        val textColor by animateColorAsState(
                                            targetValue = when {
                                                isCurrent -> activeTextColor
                                                isPast -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.46f)
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                            },
                                            animationSpec = tween(220),
                                            label = "lyric_line_color"
                                        )

                                        Surface(
                                            color = containerBg,
                                            shape = RoundedCornerShape(18.dp),
                                            border = if (isCurrent) {
                                                BorderStroke(
                                                    1.2.dp,
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
                                                )
                                            } else null,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(18.dp))
                                                .clickable { onSeekTo((line.timestampMs - syncOffsetMs).coerceAtLeast(0L)) }
                                        ) {
                                            Text(
                                                text = line.text,
                                                style = if (isCurrent) {
                                                    MaterialTheme.typography.headlineSmall.copy(
                                                        fontWeight = FontWeight.ExtraBold,
                                                        lineHeight = 36.sp
                                                    )
                                                } else {
                                                    MaterialTheme.typography.titleMedium.copy(
                                                        lineHeight = 28.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                },
                                                color = textColor,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = if (isCurrent) 14.dp else 8.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                // Plain lyrics fallback (honest — no fake timestamps)
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(vertical = 22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = lyrics.plainLyrics,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            lineHeight = 34.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        lyricsState is LyricsUiState.NotFound -> {
                            LyricsEmptyState(
                                title = stringResource(R.string.lyrics_not_found_title),
                                body = stringResource(R.string.lyrics_not_found_body),
                                onSearchClick = { showManualSearchDialog = true },
                                onAddCustomClick = { showEditDialog = true }
                            )
                        }

                        lyricsState is LyricsUiState.Error -> {
                            LyricsEmptyState(
                                title = stringResource(R.string.lyrics_error_title),
                                body = lyricsState.message,
                                onSearchClick = onRefresh,
                                onAddCustomClick = { showEditDialog = true },
                                primaryLabelRes = R.string.action_retry
                            )
                        }

                        lyricsState is LyricsUiState.Idle -> {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                // Compact Live Playback Dock inside Lyrics tab
                if (track != null) {
                    val safeDuration = durationMs.coerceAtLeast(1L)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 18.dp, top = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(IndigoDeep, VioletBright, OrchidMagenta)))
                                    .clickable(onClick = onTogglePlayPause)
                                    .testTag("lyrics_play_pause_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Slider(
                                    value = smoothPositionMs.toFloat().coerceIn(0f, safeDuration.toFloat()),
                                    onValueChange = { onSeekTo(it.toLong()) },
                                    valueRange = 0f..safeDuration.toFloat(),
                                    enabled = durationMs > 0L,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary,
                                        inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(26.dp)
                                        .testTag("lyrics_seek_slider")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = formatDuration(smoothPositionMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatDuration(durationMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showManualSearchDialog && track != null) {
        var titleInput by remember(track.id) { mutableStateOf(track.title) }
        var artistInput by remember(track.id) { mutableStateOf(track.artist) }
        AlertDialog(
            onDismissRequest = { showManualSearchDialog = false },
            title = { Text(stringResource(R.string.lyrics_manual_search)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text(stringResource(R.string.lyrics_field_song_title)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("lyrics_search_title_input")
                    )
                    OutlinedTextField(
                        value = artistInput,
                        onValueChange = { artistInput = it },
                        label = { Text(stringResource(R.string.lyrics_field_artist)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("lyrics_search_artist_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onManualSearch(titleInput, artistInput)
                        showManualSearchDialog = false
                    },
                    enabled = titleInput.isNotBlank(),
                    modifier = Modifier.testTag("lyrics_search_confirm_button")
                ) {
                    Text(stringResource(R.string.nav_search))
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualSearchDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showEditDialog && track != null) {
        val initialText = when (lyricsState) {
            is LyricsUiState.Loaded -> lyricsState.lyrics.syncedLrc.ifBlank { lyricsState.lyrics.plainLyrics }
            else -> ""
        }
        var rawText by remember(track.id, initialText) { mutableStateOf(initialText) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(stringResource(R.string.lyrics_add_custom)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.lyrics_editor_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        minLines = 6,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth().testTag("lyrics_custom_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCustomLyrics(rawText)
                        showEditDialog = false
                    },
                    enabled = rawText.isNotBlank(),
                    modifier = Modifier.testTag("lyrics_custom_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun LyricsEmptyState(
    title: String,
    body: String,
    onSearchClick: () -> Unit,
    onAddCustomClick: () -> Unit,
    primaryLabelRes: Int = R.string.lyrics_manual_search
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Lyrics,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = onSearchClick,
            modifier = Modifier.fillMaxWidth().testTag("lyrics_empty_search_button")
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(primaryLabelRes))
        }
        OutlinedButton(
            onClick = onAddCustomClick,
            modifier = Modifier.fillMaxWidth().testTag("lyrics_empty_add_custom_button")
        ) {
            Icon(Icons.Rounded.Edit, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.lyrics_add_custom))
        }
    }
}

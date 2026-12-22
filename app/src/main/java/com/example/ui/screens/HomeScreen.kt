package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AlbumSummary
import com.example.data.model.CollectionDetail
import com.example.data.model.LibraryUiState
import com.example.data.model.PlaybackUiState
import com.example.data.model.ThemeMode
import com.example.data.model.Track
import com.example.data.remote.HomeSuggestionsUiState
import com.example.data.remote.SuggestedAlbum
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.AnimatedHeadphonesStage
import com.example.ui.components.AudioWaveIndicator
import com.example.ui.components.HomeSuggestedAlbumsSection
import com.example.ui.components.HomeSuggestedSongsSection
import com.example.ui.components.SpotymeAmbientBackdrop
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.OrchidMagenta
import com.example.ui.theme.VioletBright
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.foundation.shape.CircleShape

@Composable
fun HomeScreen(
    libraryState: LibraryUiState,
    playbackState: PlaybackUiState,
    suggestionsState: HomeSuggestionsUiState,
    isScanning: Boolean,
    hasAudioPermission: Boolean,
    permissionDeniedOnce: Boolean,
    themeMode: ThemeMode,
    bottomPadding: PaddingValues,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPickFiles: () -> Unit,
    onRescan: () -> Unit,
    onRefreshSuggestions: () -> Unit,
    onOpenSuggestedAlbum: (SuggestedAlbum) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onPlayCollection: (List<Track>, Int) -> Unit,
    onOpenCollection: (CollectionDetail) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        SpotymeAmbientBackdrop(themeMode = themeMode, animateOrbs = false, intensity = 0.85f)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = bottomPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "home_header") {
                HomeHeader(
                    songCount = libraryState.allTracks.size,
                    favoriteCount = libraryState.favoriteTracks.size,
                    playlistCount = libraryState.playlists.size,
                    isScanning = isScanning,
                    hasAudioPermission = hasAudioPermission,
                    onPickFiles = onPickFiles,
                    onRescan = onRescan
                )
            }

            if (libraryState.allTracks.isEmpty()) {
                item(key = "home_empty") {
                    HomeEmptyCard(
                        hasAudioPermission = hasAudioPermission,
                        permissionDeniedOnce = permissionDeniedOnce,
                        isScanning = isScanning,
                        onRequestPermission = onRequestPermission,
                        onOpenAppSettings = onOpenAppSettings,
                        onPickFiles = onPickFiles,
                        onRescan = onRescan
                    )
                }
            }

            // Online song & album suggestions (full when online, limited offline cache when disconnected)
            item(key = "home_suggested_songs") {
                HomeSuggestedSongsSection(
                    suggestions = suggestionsState,
                    playbackState = playbackState,
                    onRefresh = onRefreshSuggestions,
                    onPlayTrack = { track, list ->
                        val idx = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                        onPlayCollection(list, idx)
                    }
                )
            }
            if (suggestionsState.albums.isNotEmpty()) {
                item(key = "home_suggested_albums") {
                    HomeSuggestedAlbumsSection(
                        suggestions = suggestionsState,
                        onAlbumClick = onOpenSuggestedAlbum
                    )
                }
            }

            if (libraryState.allTracks.isNotEmpty()) {
                // Flagship Continue Listening Hero Card
                val heroTrack = playbackState.currentTrack ?: libraryState.recentlyPlayed.firstOrNull()
                if (heroTrack != null) {
                    item(key = "continue_listening") {
                        ContinueListeningCard(
                            track = heroTrack,
                            isCurrent = playbackState.currentTrack?.id == heroTrack.id,
                            isPlaying = playbackState.currentTrack?.id == heroTrack.id && playbackState.isPlaying,
                            progress = if (playbackState.currentTrack?.id == heroTrack.id && playbackState.durationMs > 0L) {
                                (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
                            } else 0f,
                            onClick = { onPlayTrack(heroTrack) }
                        )
                    }
                }

                // Quick Access Cards (Favorites, Recently Played, Most Played)
                item(key = "quick_access") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.home_section_quick_access),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickAccessTile(
                                icon = Icons.Rounded.Favorite,
                                title = stringResource(R.string.collection_favorites),
                                count = libraryState.favoriteTracks.size,
                                accentColors = listOf(Color(0xFFEC4899), OrchidMagenta),
                                testTag = "home_card_favorites",
                                onClick = { onOpenCollection(CollectionDetail.Favorites) },
                                modifier = Modifier.weight(1f)
                            )
                            QuickAccessTile(
                                icon = Icons.Rounded.History,
                                title = stringResource(R.string.collection_recently_played),
                                count = libraryState.recentlyPlayed.size,
                                accentColors = listOf(IndigoDeep, VioletBright),
                                testTag = "home_card_recent",
                                onClick = { onOpenCollection(CollectionDetail.RecentlyPlayed) },
                                modifier = Modifier.weight(1f)
                            )
                            QuickAccessTile(
                                icon = Icons.Rounded.TrendingUp,
                                title = stringResource(R.string.collection_most_played),
                                count = libraryState.mostPlayed.size,
                                accentColors = listOf(VioletBright, OrchidMagenta),
                                testTag = "home_card_most_played",
                                onClick = { onOpenCollection(CollectionDetail.MostPlayed) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Recently Played horizontal shelf
                if (libraryState.recentlyPlayed.isNotEmpty()) {
                    item(key = "recent_shelf") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeaderRow(
                                title = stringResource(R.string.home_section_recently_played),
                                onSeeAll = { onOpenCollection(CollectionDetail.RecentlyPlayed) }
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(libraryState.recentlyPlayed.take(10), key = { "rec_${it.id}" }) { track ->
                                    SquareTrackCard(
                                        track = track,
                                        onClick = { onPlayTrack(track) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Albums on Device shelf
                if (libraryState.albums.isNotEmpty()) {
                    item(key = "albums_shelf") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.home_section_recent_albums),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(libraryState.albums.take(10), key = { "alb_${it.key}" }) { album ->
                                    SquareAlbumCard(
                                        album = album,
                                        onClick = { onOpenCollection(CollectionDetail.Album(album.key)) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Most Played section
                if (libraryState.mostPlayed.isNotEmpty()) {
                    item(key = "most_played_header") {
                        SectionHeaderRow(
                            title = stringResource(R.string.home_section_most_played),
                            onSeeAll = { onOpenCollection(CollectionDetail.MostPlayed) }
                        )
                    }
                    items(libraryState.mostPlayed.take(5), key = { "mp_${it.id}" }) { track ->
                        val isCurrent = playbackState.currentTrack?.id == track.id
                        val count = libraryState.playCounts[track.id] ?: 0
                        TrackRowItem(
                            track = track,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && playbackState.isPlaying,
                            isFavorite = track.id in libraryState.favoriteIds,
                            subtitleOverride = "${track.artist} • ${stringResource(R.string.plays_count, count)}",
                            onClick = {
                                val idx = libraryState.mostPlayed.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                onPlayCollection(libraryState.mostPlayed, idx)
                            },
                            onToggleFavorite = { onToggleFavorite(track.id) },
                            onAddToPlaylist = { onAddToPlaylist(track) }
                        )
                    }
                } else {
                    // Fresh device with songs but no play history yet: show quick playable starter rows
                    item(key = "all_preview_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.tracks_header_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            TextButton(onClick = { onPlayCollection(libraryState.allTracks, 0) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.action_play_all))
                            }
                        }
                    }
                    items(libraryState.allTracks.take(8), key = { "all_${it.id}" }) { track ->
                        val isCurrent = playbackState.currentTrack?.id == track.id
                        TrackRowItem(
                            track = track,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && playbackState.isPlaying,
                            isFavorite = track.id in libraryState.favoriteIds,
                            onClick = { onPlayTrack(track) },
                            onToggleFavorite = { onToggleFavorite(track.id) },
                            onAddToPlaylist = { onAddToPlaylist(track) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    songCount: Int,
    favoriteCount: Int,
    playlistCount: Int,
    isScanning: Boolean,
    hasAudioPermission: Boolean,
    onPickFiles: () -> Unit,
    onRescan: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Brush.linearGradient(listOf(IndigoDeep, VioletBright, OrchidMagenta))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = stringResource(R.string.cd_logo),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.phase_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onPickFiles,
                    modifier = Modifier.testTag("home_add_files_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddCircleOutline,
                        contentDescription = stringResource(R.string.cd_add_files),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                if (hasAudioPermission) {
                    IconButton(
                        onClick = onRescan,
                        enabled = !isScanning,
                        modifier = Modifier.testTag("home_rescan_button")
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_rescan),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.home_greeting),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.home_subtitle, songCount, favoriteCount, playlistCount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QuickAccessTile(
    icon: ImageVector,
    title: String,
    count: Int,
    accentColors: List<Color>,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.9f),
        tonalElevation = 2.dp,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(accentColors)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SectionHeaderRow(title: String, onSeeAll: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        TextButton(onClick = onSeeAll) {
            Text(stringResource(R.string.home_see_all))
        }
    }
}

@Composable
private fun SquareTrackCard(track: Track, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(126.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(2.dp)
    ) {
        AlbumArtwork(
            artworkUri = track.artworkUriString,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SquareAlbumCard(album: AlbumSummary, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(2.dp)
    ) {
        AlbumArtwork(
            artworkUri = album.artworkUriString,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = album.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ContinueListeningCard(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    progress: Float,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    VioletBright.copy(alpha = 0.5f),
                    OrchidMagenta.copy(alpha = 0.3f),
                    Color.Transparent
                )
            )
        ),
        tonalElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("home_continue_listening_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AlbumArtwork(
                        artworkUri = track.artworkUriString,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.size(66.dp)
                    )
                    if (isCurrent && isPlaying) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center
                        ) {
                            AudioWaveIndicator(isPlaying = true, modifier = Modifier.size(22.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_continue_listening),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(IndigoDeep, VioletBright, OrchidMagenta))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            if (isCurrent && progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(3.dp)
                            .background(Brush.horizontalGradient(listOf(IndigoDeep, VioletBright, OrchidMagenta)))
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeEmptyCard(
    hasAudioPermission: Boolean,
    permissionDeniedOnce: Boolean,
    isScanning: Boolean,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPickFiles: () -> Unit,
    onRescan: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
        shape = RoundedCornerShape(26.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedHeadphonesStage(
                isPlaying = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(
                    if (hasAudioPermission) R.string.tracks_empty_granted_title
                    else R.string.tracks_empty_title
                ),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(
                    if (hasAudioPermission) R.string.tracks_empty_granted_subtitle
                    else R.string.tracks_empty_subtitle
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            if (!hasAudioPermission) {
                Button(
                    onClick = if (permissionDeniedOnce) onOpenAppSettings else onRequestPermission,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.horizontalGradient(listOf(IndigoDeep, VioletBright, OrchidMagenta)))
                        .testTag("grant_audio_permission_button")
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        stringResource(
                            if (permissionDeniedOnce) R.string.action_open_settings
                            else R.string.action_grant_permission
                        )
                    )
                }
            } else {
                Button(
                    onClick = onRescan,
                    enabled = !isScanning,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("empty_rescan_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_rescan))
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onPickFiles,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("pick_audio_files_button")
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_pick_files))
            }
        }
    }
}

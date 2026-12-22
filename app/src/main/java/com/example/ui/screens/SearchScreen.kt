package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CollectionDetail
import com.example.data.model.LibraryUiState
import com.example.data.model.OnlineSearchState
import com.example.data.model.PlaybackUiState
import com.example.data.model.SearchFilter
import com.example.data.model.ThemeMode
import com.example.data.model.Track
import com.example.data.model.formatDuration
import com.example.data.remote.OnlineArtist
import com.example.data.remote.OnlineMusicRepository
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.AudioWaveIndicator
import com.example.ui.components.SpotymeAmbientBackdrop
import com.example.ui.components.TrackRowItem

@Composable
fun SearchScreen(
    query: String,
    filter: SearchFilter,
    isOnlineMode: Boolean,
    onlineSearchState: OnlineSearchState,
    libraryState: LibraryUiState,
    playbackState: PlaybackUiState,
    themeMode: ThemeMode,
    bottomPadding: PaddingValues,
    onQueryChange: (String) -> Unit,
    onFilterChange: (SearchFilter) -> Unit,
    onToggleOnlineMode: (Boolean) -> Unit,
    onTriggerOnlineSearch: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onOpenCollection: (CollectionDetail) -> Unit,
    onOpenOnlineArtist: (OnlineArtist) -> Unit = {},
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    val trimmed = query.trim().lowercase()
    var fullTracksOnly by rememberSaveable { mutableStateOf(true) }
    val visibleOnlineTracks = remember(onlineSearchState, fullTracksOnly) {
        val raw = (onlineSearchState as? OnlineSearchState.Results)?.tracks.orEmpty()
        if (fullTracksOnly) raw.filter { OnlineMusicRepository.isFullOnlineTrack(it.id) }
        else raw
    }

    val matchingTracks = remember(trimmed, filter, libraryState.allTracks) {
        if (trimmed.isEmpty() || (filter != SearchFilter.ALL && filter != SearchFilter.SONGS)) {
            emptyList()
        } else {
            libraryState.allTracks.filter {
                it.title.lowercase().contains(trimmed) ||
                    it.artist.lowercase().contains(trimmed) ||
                    it.album.lowercase().contains(trimmed) ||
                    it.folderName.lowercase().contains(trimmed)
            }
        }
    }

    val matchingArtists = remember(trimmed, filter, libraryState.artists) {
        if (trimmed.isEmpty() || (filter != SearchFilter.ALL && filter != SearchFilter.ARTISTS)) {
            emptyList()
        } else {
            libraryState.artists.filter { it.name.lowercase().contains(trimmed) }
        }
    }

    val matchingAlbums = remember(trimmed, filter, libraryState.albums) {
        if (trimmed.isEmpty() || (filter != SearchFilter.ALL && filter != SearchFilter.ALBUMS)) {
            emptyList()
        } else {
            libraryState.albums.filter {
                it.name.lowercase().contains(trimmed) || it.artist.lowercase().contains(trimmed)
            }
        }
    }

    val matchingPlaylists = remember(trimmed, filter, libraryState.playlists) {
        if (trimmed.isEmpty() || (filter != SearchFilter.ALL && filter != SearchFilter.PLAYLISTS)) {
            emptyList()
        } else {
            libraryState.playlists.filter { it.name.lowercase().contains(trimmed) }
        }
    }

    val hasAnyLocalResult = matchingTracks.isNotEmpty() || matchingArtists.isNotEmpty() ||
        matchingAlbums.isNotEmpty() || matchingPlaylists.isNotEmpty()

    Box(modifier = modifier.fillMaxSize()) {
        SpotymeAmbientBackdrop(themeMode = themeMode, animateOrbs = false, intensity = 0.7f)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 18.dp,
                bottom = bottomPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "search_header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.search_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    // Source switch: On Device vs Online
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = !isOnlineMode,
                            onClick = { onToggleOnlineMode(false) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.PhoneAndroid,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = { Text(stringResource(R.string.search_mode_device)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_mode_device_chip")
                        )
                        FilterChip(
                            selected = isOnlineMode,
                            onClick = { onToggleOnlineMode(true) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = { Text(stringResource(R.string.search_mode_online)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_mode_online_chip")
                        )
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        placeholder = {
                            Text(
                                stringResource(
                                    if (isOnlineMode) R.string.search_online_placeholder
                                    else R.string.search_placeholder
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(
                                    onClick = { onQueryChange("") },
                                    modifier = Modifier.testTag("search_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search)
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (isOnlineMode) onTriggerOnlineSearch()
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_input")
                    )

                    if (!isOnlineMode) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SearchFilter.entries) { item ->
                                val labelRes = when (item) {
                                    SearchFilter.ALL -> R.string.search_filter_all
                                    SearchFilter.SONGS -> R.string.search_filter_songs
                                    SearchFilter.ARTISTS -> R.string.search_filter_artists
                                    SearchFilter.ALBUMS -> R.string.search_filter_albums
                                    SearchFilter.PLAYLISTS -> R.string.search_filter_playlists
                                }
                                FilterChip(
                                    selected = filter == item,
                                    onClick = { onFilterChange(item) },
                                    label = { Text(stringResource(labelRes)) },
                                    modifier = Modifier.testTag("search_filter_${item.name.lowercase()}")
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = fullTracksOnly,
                                onClick = { fullTracksOnly = true },
                                label = { Text(stringResource(R.string.online_filter_full_only), maxLines = 1) },
                                modifier = Modifier.testTag("online_filter_full_chip")
                            )
                            FilterChip(
                                selected = !fullTracksOnly,
                                onClick = { fullTracksOnly = false },
                                label = { Text(stringResource(R.string.online_filter_include_previews), maxLines = 1) },
                                modifier = Modifier.testTag("online_filter_all_chip")
                            )
                        }
                    }
                }
            }

            if (isOnlineMode) {
                when (onlineSearchState) {
                    OnlineSearchState.Idle -> item(key = "online_idle") {
                        SearchStateCard(
                            icon = Icons.Rounded.CloudQueue,
                            title = stringResource(R.string.search_online_prompt_title),
                            body = stringResource(R.string.search_online_prompt_body)
                        )
                    }

                    OnlineSearchState.Loading -> item(key = "online_loading") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 18.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.search_online_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is OnlineSearchState.Error -> item(key = "online_error") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 18.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudQueue,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = stringResource(R.string.search_online_error_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = onlineSearchState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onTriggerOnlineSearch,
                                    modifier = Modifier.testTag("online_search_retry_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_retry))
                                }
                            }
                        }
                    }

                    is OnlineSearchState.Results -> {
                        if (onlineSearchState.artists.isNotEmpty()) {
                            item(key = "online_artists_shelf") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.online_artists_section),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.testTag("online_artists_row")
                                    ) {
                                        items(
                                            items = onlineSearchState.artists,
                                            key = { "oa_${it.id}" }
                                        ) { artist ->
                                            OnlineArtistCard(
                                                artist = artist,
                                                onClick = { onOpenOnlineArtist(artist) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (onlineSearchState.tracks.isEmpty() && onlineSearchState.artists.isEmpty()) {
                            item(key = "online_empty") {
                                SearchStateCard(
                                    icon = Icons.Rounded.Search,
                                    title = stringResource(R.string.search_no_results_title),
                                    body = stringResource(R.string.search_no_results_body)
                                )
                            }
                        } else if (visibleOnlineTracks.isEmpty() && fullTracksOnly && onlineSearchState.tracks.isNotEmpty()) {
                            item(key = "online_full_empty") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f),
                                    shape = RoundedCornerShape(22.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 14.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudQueue,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(38.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.online_full_empty_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = stringResource(R.string.online_full_empty_body),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                        Button(
                                            onClick = { fullTracksOnly = false },
                                            modifier = Modifier.testTag("online_show_all_results_button")
                                        ) {
                                            Text(stringResource(R.string.action_show_all_results))
                                        }
                                    }
                                }
                            }
                        } else if (visibleOnlineTracks.isNotEmpty()) {
                            items(visibleOnlineTracks, key = { "on_${it.id}" }) { track ->
                                val isCurrent = playbackState.currentTrack?.id == track.id
                                OnlineTrackRowItem(
                                    track = track,
                                    isCurrent = isCurrent,
                                    isPlaying = isCurrent && playbackState.isPlaying,
                                    onClick = { onPlayTrack(track) }
                                )
                            }
                        }
                    }
                }
            } else {
                // On-device search
                if (trimmed.isEmpty()) {
                    item(key = "search_prompt") {
                        SearchStateCard(
                            icon = Icons.Rounded.Search,
                            title = stringResource(R.string.search_empty_prompt_title),
                            body = stringResource(R.string.search_empty_prompt_body)
                        )
                    }
                } else if (!hasAnyLocalResult) {
                    item(key = "search_no_results") {
                        SearchStateCard(
                            icon = Icons.Rounded.Search,
                            title = stringResource(R.string.search_no_results_title),
                            body = stringResource(R.string.search_no_results_body)
                        )
                    }
                } else {
                    if (matchingTracks.isNotEmpty()) {
                        item(key = "res_songs_h") {
                            Text(
                                text = stringResource(R.string.search_filter_songs),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(matchingTracks, key = { "st_${it.id}" }) { track ->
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

                    if (matchingArtists.isNotEmpty()) {
                        item(key = "res_artists_h") {
                            Text(
                                text = stringResource(R.string.search_filter_artists),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(matchingArtists, key = { "sa_${it.name}" }) { artist ->
                            SimpleResultRow(
                                icon = Icons.Rounded.Person,
                                title = artist.name,
                                subtitle = stringResource(R.string.collection_songs_count, artist.trackCount),
                                onClick = { onOpenCollection(CollectionDetail.Artist(artist.name)) }
                            )
                        }
                    }

                    if (matchingAlbums.isNotEmpty()) {
                        item(key = "res_albums_h") {
                            Text(
                                text = stringResource(R.string.search_filter_albums),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(matchingAlbums, key = { "salb_${it.key}" }) { album ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onOpenCollection(CollectionDetail.Album(album.key)) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AlbumArtwork(
                                        artworkUri = album.artworkUriString,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(46.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = album.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${album.artist} • ${stringResource(R.string.collection_songs_count, album.trackCount)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(Icons.Rounded.Album, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    if (matchingPlaylists.isNotEmpty()) {
                        item(key = "res_playlists_h") {
                            Text(
                                text = stringResource(R.string.search_filter_playlists),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(matchingPlaylists, key = { "sp_${it.id}" }) { playlist ->
                            SimpleResultRow(
                                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                title = playlist.name,
                                subtitle = stringResource(R.string.collection_songs_count, playlist.trackCount),
                                onClick = { onOpenCollection(CollectionDetail.Playlist(playlist.id)) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineTrackRowItem(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (isCurrent) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f)
        },
        shape = RoundedCornerShape(18.dp),
        border = if (isCurrent) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        } else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("online_track_${track.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AlbumArtwork(
                artworkUri = track.artworkUriString,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(54.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(track.artist, track.album).filter { it.isNotBlank() }.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                val isFullTrack = OnlineMusicRepository.isFullOnlineTrack(track.id)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isFullTrack) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        }
                    ) {
                        Text(
                            text = stringResource(
                                if (isFullTrack) R.string.search_online_full_badge
                                else R.string.search_online_preview_badge
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isFullTrack) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (track.durationMs > 0L) {
                        Text(
                            text = formatDuration(track.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (isCurrent && isPlaying) {
                AudioWaveIndicator(isPlaying = true, modifier = Modifier.size(22.dp))
            } else {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun SimpleResultRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SearchStateCard(icon: ImageVector, title: String, body: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun OnlineArtistCard(
    artist: OnlineArtist,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier
            .width(116.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("online_artist_${artist.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AlbumArtwork(
                artworkUri = artist.avatarUrl,
                shape = CircleShape,
                modifier = Modifier.size(62.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (artist.isVerified) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.online_artist_tracks_count, artist.trackCount),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

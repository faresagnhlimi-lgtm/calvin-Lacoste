package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.AppPreferences
import com.example.data.model.AppThemePack
import com.example.data.model.BillingUiState
import com.example.data.model.EqualizerUiState
import com.example.data.model.LibraryUiState
import com.example.data.model.LyricsUiState
import com.example.data.model.OnlineSearchState
import com.example.data.model.PlaybackUiState
import com.example.data.model.SearchFilter
import com.example.data.model.ThemeMode
import com.example.data.model.Track
import com.example.data.local.db.CachedSuggestedAlbumEntity
import com.example.data.local.db.CachedSuggestedTrackEntity
import com.example.data.model.TrackSource
import com.example.data.remote.HomeSuggestionsUiState
import com.example.data.remote.LyricsFetchResult
import com.example.data.remote.NetworkMonitor
import com.example.data.remote.OnlineArtist
import com.example.data.remote.SuggestedAlbum
import android.app.Activity
import com.example.playback.PlaybackController
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SpotymeViewModel(
    private val app: Application,
    private val container: AppContainer
) : AndroidViewModel(app) {

    private val libraryRepository = container.libraryRepository
    private val settingsRepository = container.settingsRepository
    private val onlineMusicRepository = container.onlineMusicRepository
    private val lyricsRepository = container.lyricsRepository
    private val spotymeDao = container.database.spotymeDao()
    private val audioEffectController = container.audioEffectController
    private val billingManager = container.billingManager

    private val playbackController = PlaybackController(
        context = app,
        scope = viewModelScope,
        audioEffectController = audioEffectController,
        onTrackStarted = { trackId ->
            viewModelScope.launch {
                libraryRepository.recordTrackPlayed(trackId)
            }
        }
    )

    val preferences: StateFlow<AppPreferences> = settingsRepository.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPreferences())

    val tracks: StateFlow<List<Track>> = libraryRepository.tracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val libraryState: StateFlow<LibraryUiState> = libraryRepository.libraryState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    val isScanning: StateFlow<Boolean> = libraryRepository.isScanning
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val playbackState: StateFlow<PlaybackUiState> = playbackController.state
    val equalizerState: StateFlow<EqualizerUiState> = audioEffectController.state
    val billingState: StateFlow<BillingUiState> = billingManager.state

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchFilter = MutableStateFlow(SearchFilter.ALL)
    val searchFilter: StateFlow<SearchFilter> = _searchFilter.asStateFlow()

    private val _isOnlineSearch = MutableStateFlow(false)
    val isOnlineSearch: StateFlow<Boolean> = _isOnlineSearch.asStateFlow()

    private val _onlineSearchState = MutableStateFlow<OnlineSearchState>(OnlineSearchState.Idle)
    val onlineSearchState: StateFlow<OnlineSearchState> = _onlineSearchState.asStateFlow()

    private val _lyricsState = MutableStateFlow<LyricsUiState>(LyricsUiState.Idle)
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

    private val _homeSuggestionsState = MutableStateFlow(HomeSuggestionsUiState())
    val homeSuggestionsState: StateFlow<HomeSuggestionsUiState> = _homeSuggestionsState.asStateFlow()

    private var onlineSearchJob: Job? = null
    private var lyricsJob: Job? = null
    private var suggestionsJob: Job? = null
    private var lastLyricsTrackId: String? = null

    private val _hasAudioPermission = MutableStateFlow(false)
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    private val _hasNotificationPermission = MutableStateFlow(true)
    val hasNotificationPermission: StateFlow<Boolean> = _hasNotificationPermission.asStateFlow()

    private val _permissionDeniedOnce = MutableStateFlow(false)
    val permissionDeniedOnce: StateFlow<Boolean> = _permissionDeniedOnce.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>()
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    init {
        billingManager.startConnection()
        viewModelScope.launch {
            val prefs = settingsRepository.preferences.first()
            playbackController.connect(
                initialSpeed = prefs.lastSpeed,
                initialShuffle = prefs.lastShuffle,
                initialRepeat = prefs.lastRepeat
            )
        }
        viewModelScope.launch {
            NetworkMonitor.observeIsOnline(app).collect { isOnline ->
                refreshHomeSuggestions(isOnline = isOnline, forceNetwork = false)
            }
        }
    }

    fun refreshHomeSuggestionsNow() {
        val online = NetworkMonitor.isCurrentlyOnline(app)
        refreshHomeSuggestions(isOnline = online, forceNetwork = true)
    }

    private fun refreshHomeSuggestions(isOnline: Boolean, forceNetwork: Boolean) {
        suggestionsJob?.cancel()
        suggestionsJob = viewModelScope.launch {
            val cachedTracks = spotymeDao.getSuggestedTracks().map { it.toTrack() }
            val cachedAlbums = spotymeDao.getSuggestedAlbums().map { it.toAlbum() }

            if (!isOnline) {
                _homeSuggestionsState.value = HomeSuggestionsUiState(
                    isOnline = false,
                    isLoading = false,
                    isLimitedOffline = true,
                    tracks = cachedTracks.take(OFFLINE_SUGGESTED_SONGS_LIMIT),
                    albums = cachedAlbums.take(OFFLINE_SUGGESTED_ALBUMS_LIMIT),
                    errorMessage = null
                )
                return@launch
            }

            // Show cached items immediately while refreshing live suggestions
            _homeSuggestionsState.value = HomeSuggestionsUiState(
                isOnline = true,
                isLoading = forceNetwork || (cachedTracks.isEmpty() && cachedAlbums.isEmpty()),
                isLimitedOffline = false,
                tracks = cachedTracks,
                albums = cachedAlbums
            )

            val lang = preferences.value.language
            val preferArabic = when (lang) {
                AppLanguage.ARABIC -> true
                AppLanguage.ENGLISH -> false
                AppLanguage.SYSTEM -> Locale.getDefault().language.startsWith("ar")
            }

            onlineMusicRepository.fetchHomeSuggestions(preferArabic).fold(
                onSuccess = { payload ->
                    val now = System.currentTimeMillis()
                    if (payload.tracks.isNotEmpty()) {
                        spotymeDao.replaceSuggestedTracks(
                            payload.tracks.mapIndexed { idx, t -> t.toCachedEntity(idx, now) }
                        )
                    }
                    if (payload.albums.isNotEmpty()) {
                        spotymeDao.replaceSuggestedAlbums(
                            payload.albums.mapIndexed { idx, a -> a.toCachedEntity(idx, now) }
                        )
                    }
                    _homeSuggestionsState.value = HomeSuggestionsUiState(
                        isOnline = true,
                        isLoading = false,
                        isLimitedOffline = false,
                        tracks = payload.tracks,
                        albums = payload.albums
                    )
                },
                onFailure = { err ->
                    _homeSuggestionsState.value = HomeSuggestionsUiState(
                        isOnline = true,
                        isLoading = false,
                        isLimitedOffline = cachedTracks.isNotEmpty() || cachedAlbums.isNotEmpty(),
                        tracks = cachedTracks.take(OFFLINE_SUGGESTED_SONGS_LIMIT),
                        albums = cachedAlbums.take(OFFLINE_SUGGESTED_ALBUMS_LIMIT),
                        errorMessage = err.localizedMessage
                    )
                }
            )
        }
    }

    suspend fun loadSuggestedAlbumTracks(album: SuggestedAlbum): Result<List<Track>> {
        if (!NetworkMonitor.isCurrentlyOnline(app)) {
            return Result.failure(IllegalStateException(app.getString(R.string.suggested_album_offline_note)))
        }
        return onlineMusicRepository.fetchAlbumTracks(album.collectionId)
    }

    suspend fun loadOnlineArtistTracks(artist: OnlineArtist): Result<List<Track>> {
        if (!NetworkMonitor.isCurrentlyOnline(app)) {
            return Result.failure(IllegalStateException(app.getString(R.string.online_artist_offline_note)))
        }
        return onlineMusicRepository.fetchArtistTracks(artist.id, limit = 50)
    }

    fun onPermissionStatusChanged(audioGranted: Boolean, notificationGranted: Boolean, userDeniedAudio: Boolean = false) {
        val wasGranted = _hasAudioPermission.value
        _hasAudioPermission.value = audioGranted
        _hasNotificationPermission.value = notificationGranted
        if (userDeniedAudio && !audioGranted) {
            _permissionDeniedOnce.value = true
        }
        if (audioGranted && !wasGranted) {
            _permissionDeniedOnce.value = false
            rescanLibrary()
        }
    }

    fun rescanLibrary() {
        viewModelScope.launch {
            libraryRepository.rescanMediaStore(
                unknownArtist = app.getString(R.string.unknown_artist),
                unknownAlbum = app.getString(R.string.unknown_album)
            )
        }
    }

    fun importAudioUris(uris: List<Uri>, autoPlayFirst: Boolean = true) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val count = libraryRepository.importDocumentUris(
                uris = uris,
                unknownArtist = app.getString(R.string.unknown_artist),
                unknownAlbum = app.getString(R.string.unknown_album)
            )
            if (count > 0) {
                _toastEvents.emit(app.getString(R.string.added_files_count, count))
                if (autoPlayFirst) {
                    val latest = libraryRepository.tracks.first()
                    if (latest.isNotEmpty()) {
                        val firstUri = uris.first().toString()
                        val idx = latest.indexOfFirst { it.uriString == firstUri }.coerceAtLeast(0)
                        playbackController.playTracks(latest, idx)
                    }
                }
            } else {
                _toastEvents.emit(app.getString(R.string.error_no_playable_files))
            }
        }
    }

    fun handleIncomingAudioUri(uri: Uri) {
        importAudioUris(listOf(uri), autoPlayFirst = true)
    }

    // Search (local & online)
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        if (_isOnlineSearch.value) {
            scheduleOnlineSearch(query, debounceMs = 450L)
        }
    }

    fun setSearchFilter(filter: SearchFilter) {
        _searchFilter.value = filter
    }

    fun setOnlineSearchMode(online: Boolean) {
        if (_isOnlineSearch.value == online) return
        _isOnlineSearch.value = online
        if (online && _searchQuery.value.trim().length >= 2) {
            scheduleOnlineSearch(_searchQuery.value, debounceMs = 150L)
        } else if (!online) {
            onlineSearchJob?.cancel()
        }
    }

    fun triggerOnlineSearchNow() {
        val q = _searchQuery.value.trim()
        if (q.isEmpty()) return
        scheduleOnlineSearch(q, debounceMs = 0L)
    }

    private fun scheduleOnlineSearch(query: String, debounceMs: Long) {
        onlineSearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _onlineSearchState.value = OnlineSearchState.Idle
            return
        }
        onlineSearchJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _onlineSearchState.value = OnlineSearchState.Loading
            onlineMusicRepository.searchCatalog(trimmed, limit = 50).fold(
                onSuccess = { payload ->
                    _onlineSearchState.value = OnlineSearchState.Results(
                        query = trimmed,
                        tracks = payload.tracks,
                        artists = payload.artists
                    )
                },
                onFailure = { err ->
                    _onlineSearchState.value = OnlineSearchState.Error(
                        trimmed,
                        err.localizedMessage ?: "Network error"
                    )
                }
            )
        }
    }

    // Lyrics (local & online)
    fun loadLyricsForCurrentTrack(
        forceRefresh: Boolean = false,
        overrideTitle: String? = null,
        overrideArtist: String? = null
    ) {
        val track = playbackState.value.currentTrack ?: run {
            _lyricsState.value = LyricsUiState.Idle
            lastLyricsTrackId = null
            return
        }
        if (!forceRefresh &&
            overrideTitle == null &&
            overrideArtist == null &&
            lastLyricsTrackId == track.id &&
            _lyricsState.value is LyricsUiState.Loaded
        ) {
            return
        }
        lastLyricsTrackId = track.id
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _lyricsState.value = LyricsUiState.Loading
            when (
                val result = lyricsRepository.getLyrics(
                    track = track,
                    forceRefresh = forceRefresh,
                    overrideTitle = overrideTitle,
                    overrideArtist = overrideArtist
                )
            ) {
                is LyricsFetchResult.Success -> _lyricsState.value = LyricsUiState.Loaded(result.lyrics)
                LyricsFetchResult.NotFound -> _lyricsState.value = LyricsUiState.NotFound
                is LyricsFetchResult.Error -> _lyricsState.value = LyricsUiState.Error(result.message)
            }
        }
    }

    fun saveCustomLyricsForCurrentTrack(rawText: String) {
        val track = playbackState.value.currentTrack ?: return
        if (rawText.isBlank()) return
        viewModelScope.launch {
            val saved = lyricsRepository.saveCustomLyrics(track, rawText)
            lastLyricsTrackId = track.id
            _lyricsState.value = LyricsUiState.Loaded(saved)
            _toastEvents.emit(app.getString(R.string.lyrics_saved_toast))
        }
    }

    // Favorites
    fun toggleFavorite(trackId: String) {
        viewModelScope.launch {
            val nowFav = libraryRepository.toggleFavorite(trackId)
            _toastEvents.emit(
                app.getString(
                    if (nowFav) R.string.toast_added_favorite
                    else R.string.toast_removed_favorite
                )
            )
        }
    }

    // Playlists
    fun createPlaylist(name: String, initialTrackId: String? = null) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = libraryRepository.createPlaylist(trimmed)
            if (id != null) {
                if (initialTrackId != null) {
                    libraryRepository.addTrackToPlaylist(id, initialTrackId)
                }
                _toastEvents.emit(app.getString(R.string.toast_playlist_created, trimmed))
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            libraryRepository.renamePlaylist(playlistId, newName)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            libraryRepository.deletePlaylist(playlistId)
            _toastEvents.emit(app.getString(R.string.toast_playlist_deleted))
        }
    }

    fun addTrackToPlaylist(playlistId: Long, playlistName: String, trackId: String) {
        viewModelScope.launch {
            val added = libraryRepository.addTrackToPlaylist(playlistId, trackId)
            _toastEvents.emit(
                app.getString(
                    if (added) R.string.toast_added_to_playlist
                    else R.string.toast_already_in_playlist,
                    playlistName
                )
            )
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch {
            libraryRepository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    // Playback
    fun playTrack(track: Track) {
        if (track.source == TrackSource.REMOTE_STREAM) {
            val onlineList = (onlineSearchState.value as? OnlineSearchState.Results)?.tracks.orEmpty()
                .ifEmpty { homeSuggestionsState.value.tracks }
            val idx = onlineList.indexOfFirst { it.id == track.id }
            if (idx >= 0) {
                playbackController.playTracks(onlineList, idx)
            } else {
                playbackController.playTracks(listOf(track), 0)
            }
            return
        }
        val list = libraryState.value.allTracks.ifEmpty { tracks.value }
        val index = list.indexOfFirst { it.id == track.id }
        if (index >= 0) {
            playbackController.playTracks(list, index)
        } else {
            playbackController.playTracks(listOf(track), 0)
        }
    }

    fun playCollection(list: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (list.isEmpty()) return
        val idx = if (shuffle) list.indices.random() else startIndex.coerceIn(list.indices)
        playbackController.playTracks(list, idx, shuffle = shuffle)
        viewModelScope.launch { settingsRepository.setLastShuffle(shuffle) }
    }

    fun playAll(shuffle: Boolean = false) {
        playCollection(libraryState.value.allTracks.ifEmpty { tracks.value }, shuffle = shuffle)
    }

    fun togglePlayPause() = playbackController.togglePlayPause()
    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)
    fun skipNext() = playbackController.skipNext()
    fun skipPrevious() = playbackController.skipPrevious()

    fun toggleShuffle() {
        val enabled = playbackController.toggleShuffle()
        viewModelScope.launch { settingsRepository.setLastShuffle(enabled) }
    }

    fun cycleRepeatMode() {
        val mode = playbackController.cycleRepeatMode()
        viewModelScope.launch { settingsRepository.setLastRepeat(mode) }
    }

    fun setPlaybackSpeed(speed: Float) {
        playbackController.setPlaybackSpeed(speed)
        viewModelScope.launch { settingsRepository.setLastSpeed(speed) }
    }

    fun jumpToQueueIndex(index: Int) = playbackController.jumpToQueueIndex(index)
    fun removeFromQueue(index: Int) = playbackController.removeFromQueue(index)
    fun moveQueueItem(from: Int, to: Int) = playbackController.moveQueueItem(from, to)
    fun clearQueue() = playbackController.clearQueue()

    fun startSleepTimerMinutes(minutes: Int) = playbackController.startSleepTimerMinutes(minutes)
    fun setSleepTimerEndOfTrack() = playbackController.setSleepTimerEndOfTrack()
    fun cancelSleepTimer() = playbackController.cancelSleepTimer()

    // Equalizer
    fun prepareEqualizer() = audioEffectController.ensureAttached()
    fun setEqualizerEnabled(enabled: Boolean) = audioEffectController.setEnabled(enabled)
    fun setEqualizerBandLevel(bandIndex: Short, levelMb: Short) =
        audioEffectController.setBandLevel(bandIndex, levelMb)
    fun applyEqualizerPreset(index: Int) = audioEffectController.applyPreset(index)
    fun resetEqualizerFlat() = audioEffectController.resetFlat()
    fun setBassBoost(strength: Int) = audioEffectController.setBassBoost(strength)
    fun setVirtualizer(strength: Int) = audioEffectController.setVirtualizer(strength)

    // Settings
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setThemePack(pack: AppThemePack): Boolean {
        if (pack.isPremium && !billingState.value.isPremium) {
            viewModelScope.launch {
                _toastEvents.emit(app.getString(R.string.premium_theme_locked_toast))
            }
            return false
        }
        viewModelScope.launch { settingsRepository.setThemePack(pack) }
        return true
    }

    fun purchaseSubscription(activity: Activity, productId: String) {
        billingManager.launchSubscriptionFlow(activity, productId)
    }

    fun restorePurchases() {
        billingManager.startConnection()
        billingManager.queryExistingPurchases()
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }

    fun clearPlaybackError() = playbackController.clearError()

    override fun onCleared() {
        playbackController.release()
        audioEffectController.release()
        billingManager.release()
        super.onCleared()
    }

    class Factory(
        private val application: Application,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SpotymeViewModel(application, container) as T
        }
    }

    companion object {
        private const val OFFLINE_SUGGESTED_SONGS_LIMIT = 4
        private const val OFFLINE_SUGGESTED_ALBUMS_LIMIT = 3
    }
}

private fun Track.toCachedEntity(index: Int, fetchedAtMs: Long) = CachedSuggestedTrackEntity(
    id = id,
    uriString = uriString,
    title = title,
    artist = artist,
    album = album,
    albumId = albumId,
    durationMs = durationMs,
    artworkUriString = artworkUriString,
    orderIndex = index,
    fetchedAtMs = fetchedAtMs
)

private fun CachedSuggestedTrackEntity.toTrack() = Track(
    id = id,
    uriString = uriString,
    title = title,
    artist = artist,
    album = album,
    albumId = albumId,
    folderName = "Online",
    durationMs = durationMs,
    artworkUriString = artworkUriString,
    source = TrackSource.REMOTE_STREAM,
    dateAddedSec = fetchedAtMs / 1000L
)

private fun SuggestedAlbum.toCachedEntity(index: Int, fetchedAtMs: Long) = CachedSuggestedAlbumEntity(
    collectionId = collectionId,
    name = name,
    artist = artist,
    artworkUriString = artworkUriString,
    trackCount = trackCount,
    orderIndex = index,
    fetchedAtMs = fetchedAtMs
)

private fun CachedSuggestedAlbumEntity.toAlbum() = SuggestedAlbum(
    collectionId = collectionId,
    name = name,
    artist = artist,
    artworkUriString = artworkUriString,
    trackCount = trackCount
)

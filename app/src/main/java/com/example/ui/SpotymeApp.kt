package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.width
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.CollectionDetail
import com.example.data.model.PlaylistSummary
import com.example.data.model.Track
import com.example.data.remote.OnlineArtist
import com.example.data.remote.SuggestedAlbum
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.DeletePlaylistDialog
import com.example.ui.components.EqualizerSheet
import com.example.ui.components.FloatingMovablePlayer
import com.example.ui.components.LyricsSheet
import com.example.ui.components.MiniPlayer
import com.example.ui.components.OnlineArtistSheet
import com.example.ui.components.PlaylistNameDialog
import com.example.ui.components.QueueSheet
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.SpeedSheet
import com.example.ui.components.SuggestedAlbumSheet
import com.example.ui.screens.CollectionDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.PremiumScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpotymeSplashScreen
import com.example.ui.theme.SpotymeTheme
import java.util.Locale

private enum class SpotymeTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    SEARCH(R.string.nav_search, Icons.Rounded.Search, Icons.Outlined.Search, "nav_search"),
    LIBRARY(R.string.nav_library, Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_library"),
    PLAYER(R.string.nav_player, Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle, "nav_player"),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
}

private fun requiredAudioPermission(): String {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
}

private fun checkAudioPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(context, requiredAudioPermission()) ==
        PackageManager.PERMISSION_GRANTED
}

private fun checkNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    } else true
}

@Composable
fun SpotymeApp(viewModel: SpotymeViewModel) {
    val context = LocalContext.current
    val baseConfig = LocalConfiguration.current

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchFilter by viewModel.searchFilter.collectAsStateWithLifecycle()
    val isOnlineSearch by viewModel.isOnlineSearch.collectAsStateWithLifecycle()
    val onlineSearchState by viewModel.onlineSearchState.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val homeSuggestionsState by viewModel.homeSuggestionsState.collectAsStateWithLifecycle()
    val hasAudioPermission by viewModel.hasAudioPermission.collectAsStateWithLifecycle()
    val hasNotificationPermission by viewModel.hasNotificationPermission.collectAsStateWithLifecycle()
    val permissionDeniedOnce by viewModel.permissionDeniedOnce.collectAsStateWithLifecycle()

    // Live locale & RTL override without recreating Activity or interrupting playback
    val effectiveLocale = remember(preferences.language, baseConfig) {
        when (preferences.language) {
            AppLanguage.ENGLISH -> Locale("en")
            AppLanguage.ARABIC -> Locale("ar")
            AppLanguage.SYSTEM -> baseConfig.locales[0] ?: Locale.getDefault()
        }
    }
    val isArabic = effectiveLocale.language.startsWith("ar")
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    val localizedConfig = remember(baseConfig, effectiveLocale) {
        Configuration(baseConfig).apply {
            setLocale(effectiveLocale)
            setLayoutDirection(effectiveLocale)
        }
    }
    val localizedContext = remember(context, localizedConfig) {
        context.createConfigurationContext(localizedConfig)
    }

    var currentTab by rememberSaveable { mutableStateOf(SpotymeTab.HOME) }
    var activeCollection by remember { mutableStateOf<CollectionDetail?>(null) }
    var isPlayerExpanded by rememberSaveable { mutableStateOf(false) }
    var showFloatingPlayer by rememberSaveable { mutableStateOf(false) }
    var showPremiumScreen by rememberSaveable { mutableStateOf(false) }
    var showSplash by rememberSaveable { mutableStateOf(true) }

    // Playback sheets
    var showQueueSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }

    // Playlist dialogs & sheets
    var trackToAddToPlaylist by remember { mutableStateOf<Track?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var pendingTrackForNewPlaylist by remember { mutableStateOf<String?>(null) }
    var playlistToRename by remember { mutableStateOf<PlaylistSummary?>(null) }
    var playlistToDelete by remember { mutableStateOf<PlaylistSummary?>(null) }
    var selectedSuggestedAlbum by remember { mutableStateOf<SuggestedAlbum?>(null) }
    var selectedOnlineArtist by remember { mutableStateOf<OnlineArtist?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionStatusChanged(
            audioGranted = granted,
            notificationGranted = checkNotificationPermission(context),
            userDeniedAudio = !granted
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionStatusChanged(
            audioGranted = checkAudioPermission(context),
            notificationGranted = granted
        )
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            viewModel.importAudioUris(uris, autoPlayFirst = true)
        }
    }

    // Re-check permissions when returning from system Settings
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onPermissionStatusChanged(
                    audioGranted = checkAudioPermission(context),
                    notificationGranted = checkNotificationPermission(context)
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(playbackState.errorMessage) {
        playbackState.errorMessage?.let { err ->
            snackbarHostState.showSnackbar(localizedContext.getString(R.string.playback_error, err))
            viewModel.clearPlaybackError()
        }
    }

    LaunchedEffect(showLyricsSheet, playbackState.currentTrack?.id) {
        if (showLyricsSheet && playbackState.currentTrack != null) {
            viewModel.loadLyricsForCurrentTrack(forceRefresh = false)
        }
    }

    LaunchedEffect(showEqualizerSheet) {
        if (showEqualizerSheet) {
            viewModel.prepareEqualizer()
        }
    }

    val openAppSettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        runCatching { context.startActivity(intent) }
    }

    val requestAudioPermission: () -> Unit = {
        audioPermissionLauncher.launch(requiredAudioPermission())
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val pickFiles: () -> Unit = {
        filePickerLauncher.launch(arrayOf("audio/*"))
    }

    val currentTrackIsFavorite = playbackState.currentTrack?.id?.let { it in libraryState.favoriteIds } ?: false

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalLayoutDirection provides layoutDirection
    ) {
        SpotymeTheme(
            themeMode = preferences.themeMode,
            themePack = preferences.themePack,
            isArabic = isArabic
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp
                val useDualPane = maxWidth >= 840.dp

                Box(modifier = Modifier.fillMaxSize()) {
                    if (!showSplash) {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail) {
                                Column {
                                    AnimatedVisibility(
                                        visible = currentTab != SpotymeTab.PLAYER &&
                                            playbackState.currentTrack != null &&
                                            !showFloatingPlayer,
                                        enter = expandVertically() + fadeIn(tween(220)),
                                        exit = shrinkVertically() + fadeOut(tween(180))
                                    ) {
                                        MiniPlayer(
                                            state = playbackState,
                                            onExpand = { isPlayerExpanded = true },
                                            onTogglePlayPause = viewModel::togglePlayPause,
                                            onSkipNext = viewModel::skipNext
                                        )
                                    }
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                    ) {
                                        SpotymeTab.entries.forEach { tab ->
                                            val selected = currentTab == tab && activeCollection == null
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = {
                                                    activeCollection = null
                                                    currentTab = tab
                                                },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = stringResource(tab.labelRes)
                                                    )
                                                },
                                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                                modifier = Modifier.testTag(tab.testTag)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(modifier = Modifier.fillMaxSize()) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    SpotymeTab.entries.forEach { tab ->
                                        val selected = currentTab == tab && activeCollection == null
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = {
                                                activeCollection = null
                                                currentTab = tab
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(tab.labelRes)
                                                )
                                            },
                                            label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            ) {
                                val contentBottomPadding = PaddingValues(
                                    bottom = innerPadding.calculateBottomPadding()
                                )

                                val detail = activeCollection
                                val targetDetail = detail
                                val targetTab = currentTab
                                run {
                                    if (targetDetail != null) {
                                        val (detailTitle, detailTracks, emptyMsg, removeHandler) =
                                            resolveCollectionDetail(
                                                detail = targetDetail,
                                                libraryState = libraryState,
                                                localizedContext = localizedContext,
                                                onRemoveTrack = { plId, trackId ->
                                                    viewModel.removeTrackFromPlaylist(plId, trackId)
                                                }
                                            )

                                        CollectionDetailScreen(
                                            title = detailTitle,
                                            tracks = detailTracks,
                                            emptyMessage = emptyMsg,
                                            playbackState = playbackState,
                                            favoriteIds = libraryState.favoriteIds,
                                            themeMode = preferences.themeMode,
                                            bottomPadding = contentBottomPadding,
                                            onBack = { activeCollection = null },
                                            onPlayCollection = viewModel::playCollection,
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onAddToPlaylist = { trackToAddToPlaylist = it },
                                            onRemoveFromPlaylist = removeHandler,
                                            modifier = Modifier.statusBarsPadding()
                                        )
                                    } else {
                                        when (targetTab) {
                                        SpotymeTab.HOME -> HomeScreen(
                                            libraryState = libraryState,
                                            playbackState = playbackState,
                                            suggestionsState = homeSuggestionsState,
                                            isScanning = isScanning,
                                            hasAudioPermission = hasAudioPermission,
                                            permissionDeniedOnce = permissionDeniedOnce,
                                            themeMode = preferences.themeMode,
                                            bottomPadding = contentBottomPadding,
                                            onRequestPermission = requestAudioPermission,
                                            onOpenAppSettings = openAppSettings,
                                            onPickFiles = pickFiles,
                                            onRescan = viewModel::rescanLibrary,
                                            onRefreshSuggestions = viewModel::refreshHomeSuggestionsNow,
                                            onOpenSuggestedAlbum = { selectedSuggestedAlbum = it },
                                            onPlayTrack = viewModel::playTrack,
                                            onPlayCollection = { list, idx ->
                                                viewModel.playCollection(list, idx, shuffle = false)
                                            },
                                            onOpenCollection = { activeCollection = it },
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onAddToPlaylist = { trackToAddToPlaylist = it },
                                            modifier = Modifier.statusBarsPadding()
                                        )

                                        SpotymeTab.SEARCH -> SearchScreen(
                                            query = searchQuery,
                                            filter = searchFilter,
                                            isOnlineMode = isOnlineSearch,
                                            onlineSearchState = onlineSearchState,
                                            libraryState = libraryState,
                                            playbackState = playbackState,
                                            themeMode = preferences.themeMode,
                                            bottomPadding = contentBottomPadding,
                                            onQueryChange = viewModel::setSearchQuery,
                                            onFilterChange = viewModel::setSearchFilter,
                                            onToggleOnlineMode = viewModel::setOnlineSearchMode,
                                            onTriggerOnlineSearch = viewModel::triggerOnlineSearchNow,
                                            onPlayTrack = viewModel::playTrack,
                                            onOpenCollection = { activeCollection = it },
                                            onOpenOnlineArtist = { selectedOnlineArtist = it },
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onAddToPlaylist = { trackToAddToPlaylist = it },
                                            modifier = Modifier.statusBarsPadding()
                                        )

                                        SpotymeTab.LIBRARY -> LibraryScreen(
                                            libraryState = libraryState,
                                            playbackState = playbackState,
                                            themeMode = preferences.themeMode,
                                            bottomPadding = contentBottomPadding,
                                            onPickFiles = pickFiles,
                                            onCreatePlaylist = {
                                                pendingTrackForNewPlaylist = null
                                                showCreatePlaylistDialog = true
                                            },
                                            onRenamePlaylist = { playlistToRename = it },
                                            onDeletePlaylist = { playlistToDelete = it },
                                            onOpenCollection = { activeCollection = it },
                                            onPlayCollection = viewModel::playCollection,
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onAddToPlaylist = { trackToAddToPlaylist = it },
                                            modifier = Modifier.statusBarsPadding()
                                        )

                                        SpotymeTab.PLAYER -> PlayerScreen(
                                            state = playbackState,
                                            themeMode = preferences.themeMode,
                                            eqEnabled = equalizerState.isEnabled,
                                            isFavorite = currentTrackIsFavorite,
                                            showCollapseButton = false,
                                            onCollapse = {},
                                            onToggleFavorite = {
                                                playbackState.currentTrack?.id?.let(viewModel::toggleFavorite)
                                            },
                                            onTogglePlayPause = viewModel::togglePlayPause,
                                            onSeekTo = viewModel::seekTo,
                                            onSkipNext = viewModel::skipNext,
                                            onSkipPrevious = viewModel::skipPrevious,
                                            onToggleShuffle = viewModel::toggleShuffle,
                                            onCycleRepeat = viewModel::cycleRepeatMode,
                                            onOpenSpeed = { showSpeedSheet = true },
                                            onOpenSleepTimer = { showSleepTimerSheet = true },
                                            onOpenEqualizer = { showEqualizerSheet = true },
                                            onOpenLyrics = { showLyricsSheet = true },
                                            onOpenQueue = { showQueueSheet = true },
                                            localTracks = libraryState.allTracks,
                                            favoriteIds = libraryState.favoriteIds,
                                            hasAudioPermission = hasAudioPermission,
                                            showLocalLibrary = true,
                                            isFloatingPlayerVisible = showFloatingPlayer,
                                            onToggleFloatingPlayer = {
                                                if (playbackState.currentTrack != null) {
                                                    val nextVisible = !showFloatingPlayer
                                                    showFloatingPlayer = nextVisible
                                                    if (nextVisible) {
                                                        currentTab = SpotymeTab.HOME
                                                    }
                                                }
                                            },
                                            onPickFiles = pickFiles,
                                            onRequestPermission = requestAudioPermission,
                                            onSelectLocalTrack = { selected, list ->
                                                val idx = list.indexOfFirst { it.id == selected.id }.coerceAtLeast(0)
                                                viewModel.playCollection(list, idx, shuffle = false)
                                            },
                                            onPlayAllLocal = {
                                                if (libraryState.allTracks.isNotEmpty()) {
                                                    viewModel.playCollection(libraryState.allTracks, 0, shuffle = false)
                                                }
                                            },
                                            onShuffleLocal = {
                                                if (libraryState.allTracks.isNotEmpty()) {
                                                    viewModel.playCollection(libraryState.allTracks, 0, shuffle = true)
                                                }
                                            },
                                            onToggleTrackFavorite = viewModel::toggleFavorite,
                                            onAddTrackToPlaylist = { trackToAddToPlaylist = it },
                                            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                                        )

                                        SpotymeTab.SETTINGS -> SettingsScreen(
                                            preferences = preferences,
                                            isPremium = billingState.isPremium,
                                            hasAudioPermission = hasAudioPermission,
                                            hasNotificationPermission = hasNotificationPermission,
                                            bottomPadding = contentBottomPadding,
                                            onSelectTheme = viewModel::setThemeMode,
                                            onSelectThemePack = { pack ->
                                                if (!viewModel.setThemePack(pack)) {
                                                    showPremiumScreen = true
                                                }
                                            },
                                            onSelectLanguage = viewModel::setLanguage,
                                            onOpenPremium = { showPremiumScreen = true },
                                            onRequestAudioPermission = requestAudioPermission,
                                            onRequestNotificationPermission = requestNotificationPermission,
                                            modifier = Modifier.statusBarsPadding()
                                        )
                                    }
                                    }
                                }
                            }

                            // Adaptive dual-pane docked player on wide tablets / foldables
                            if (useDualPane && currentTab != SpotymeTab.PLAYER) {
                                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                Box(modifier = Modifier.width(390.dp).fillMaxSize()) {
                                    PlayerScreen(
                                        state = playbackState,
                                        themeMode = preferences.themeMode,
                                        eqEnabled = equalizerState.isEnabled,
                                        isFavorite = currentTrackIsFavorite,
                                        showCollapseButton = false,
                                        onCollapse = {},
                                        onToggleFavorite = {
                                            playbackState.currentTrack?.id?.let(viewModel::toggleFavorite)
                                        },
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onSeekTo = viewModel::seekTo,
                                        onSkipNext = viewModel::skipNext,
                                        onSkipPrevious = viewModel::skipPrevious,
                                        onToggleShuffle = viewModel::toggleShuffle,
                                        onCycleRepeat = viewModel::cycleRepeatMode,
                                        onOpenSpeed = { showSpeedSheet = true },
                                        onOpenSleepTimer = { showSleepTimerSheet = true },
                                        onOpenEqualizer = { showEqualizerSheet = true },
                                        onOpenLyrics = { showLyricsSheet = true },
                                        onOpenQueue = { showQueueSheet = true },
                                        localTracks = libraryState.allTracks,
                                        favoriteIds = libraryState.favoriteIds,
                                        hasAudioPermission = hasAudioPermission,
                                        showLocalLibrary = true,
                                        isFloatingPlayerVisible = showFloatingPlayer,
                                        onToggleFloatingPlayer = {
                                            if (playbackState.currentTrack != null) {
                                                showFloatingPlayer = !showFloatingPlayer
                                            }
                                        },
                                        onPickFiles = pickFiles,
                                        onRequestPermission = requestAudioPermission,
                                        onSelectLocalTrack = { selected, list ->
                                            val idx = list.indexOfFirst { it.id == selected.id }.coerceAtLeast(0)
                                            viewModel.playCollection(list, idx, shuffle = false)
                                        },
                                        onPlayAllLocal = {
                                            if (libraryState.allTracks.isNotEmpty()) {
                                                viewModel.playCollection(libraryState.allTracks, 0, shuffle = false)
                                            }
                                        },
                                        onShuffleLocal = {
                                            if (libraryState.allTracks.isNotEmpty()) {
                                                viewModel.playCollection(libraryState.allTracks, 0, shuffle = true)
                                            }
                                        },
                                        onToggleTrackFavorite = viewModel::toggleFavorite,
                                        onAddTrackToPlaylist = { trackToAddToPlaylist = it }
                                    )
                                }
                            }
                        }
                    }

                    // Expandable Full Player overlay from MiniPlayer
                    AnimatedVisibility(
                        visible = isPlayerExpanded,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                    ) {
                        PlayerScreen(
                            state = playbackState,
                            themeMode = preferences.themeMode,
                            eqEnabled = equalizerState.isEnabled,
                            isFavorite = currentTrackIsFavorite,
                            showCollapseButton = true,
                            onCollapse = { isPlayerExpanded = false },
                            onToggleFavorite = {
                                playbackState.currentTrack?.id?.let(viewModel::toggleFavorite)
                            },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSeekTo = viewModel::seekTo,
                            onSkipNext = viewModel::skipNext,
                            onSkipPrevious = viewModel::skipPrevious,
                            onToggleShuffle = viewModel::toggleShuffle,
                            onCycleRepeat = viewModel::cycleRepeatMode,
                            onOpenSpeed = { showSpeedSheet = true },
                            onOpenSleepTimer = { showSleepTimerSheet = true },
                            onOpenEqualizer = { showEqualizerSheet = true },
                            onOpenLyrics = { showLyricsSheet = true },
                            onOpenQueue = { showQueueSheet = true },
                            hasAudioPermission = hasAudioPermission,
                            showLocalLibrary = false,
                            isFloatingPlayerVisible = showFloatingPlayer,
                            onToggleFloatingPlayer = {
                                if (playbackState.currentTrack != null) {
                                    showFloatingPlayer = true
                                    isPlayerExpanded = false
                                }
                            },
                            onPickFiles = pickFiles,
                            onRequestPermission = requestAudioPermission,
                            onAddTrackToPlaylist = { trackToAddToPlaylist = it }
                        )
                    }

                    // Draggable, edge-snapping in-app Floating Player
                    if (showFloatingPlayer &&
                        playbackState.currentTrack != null &&
                        !isPlayerExpanded &&
                        !showPremiumScreen &&
                        currentTab != SpotymeTab.PLAYER
                    ) {
                        FloatingMovablePlayer(
                            state = playbackState,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipPrevious = viewModel::skipPrevious,
                            onSkipNext = viewModel::skipNext,
                            onExpandFullPlayer = {
                                showFloatingPlayer = false
                                isPlayerExpanded = true
                            },
                            onClose = { showFloatingPlayer = false }
                        )
                    }

                    // Premium Subscription overlay
                    AnimatedVisibility(
                        visible = showPremiumScreen,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                    ) {
                        PremiumScreen(
                            billingState = billingState,
                            themeMode = preferences.themeMode,
                            currentThemePack = preferences.themePack,
                            bottomPadding = PaddingValues(bottom = 16.dp),
                            onBack = { showPremiumScreen = false },
                            onPurchase = viewModel::purchaseSubscription,
                            onRestorePurchases = viewModel::restorePurchases,
                            onSelectThemePack = { pack -> viewModel.setThemePack(pack) },
                            modifier = Modifier.statusBarsPadding()
                        )
                    }

                    // Playback Bottom Sheets
                    if (showQueueSheet) {
                        QueueSheet(
                            queue = playbackState.queue,
                            currentIndex = playbackState.currentQueueIndex,
                            isPlaying = playbackState.isPlaying,
                            onDismiss = { showQueueSheet = false },
                            onSelectIndex = viewModel::jumpToQueueIndex,
                            onMoveItem = viewModel::moveQueueItem,
                            onRemoveIndex = viewModel::removeFromQueue,
                            onClearQueue = viewModel::clearQueue
                        )
                    }

                    if (showEqualizerSheet) {
                        EqualizerSheet(
                            state = equalizerState,
                            isPremium = billingState.isPremium,
                            onDismiss = { showEqualizerSheet = false },
                            onOpenPremium = {
                                showEqualizerSheet = false
                                showPremiumScreen = true
                            },
                            onToggleEnabled = viewModel::setEqualizerEnabled,
                            onSelectPreset = viewModel::applyEqualizerPreset,
                            onBandLevelChange = viewModel::setEqualizerBandLevel,
                            onBassBoostChange = viewModel::setBassBoost,
                            onVirtualizerChange = viewModel::setVirtualizer,
                            onResetFlat = viewModel::resetEqualizerFlat
                        )
                    }

                    if (showLyricsSheet) {
                        LyricsSheet(
                            track = playbackState.currentTrack,
                            lyricsState = lyricsState,
                            positionMs = playbackState.positionMs,
                            durationMs = playbackState.durationMs,
                            isPlaying = playbackState.isPlaying,
                            playbackSpeed = playbackState.playbackSpeed,
                            themeMode = preferences.themeMode,
                            onDismiss = { showLyricsSheet = false },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onRefresh = { viewModel.loadLyricsForCurrentTrack(forceRefresh = true) },
                            onManualSearch = { title, artist ->
                                viewModel.loadLyricsForCurrentTrack(
                                    forceRefresh = true,
                                    overrideTitle = title,
                                    overrideArtist = artist
                                )
                            },
                            onSaveCustomLyrics = viewModel::saveCustomLyricsForCurrentTrack,
                            onSeekTo = viewModel::seekTo
                        )
                    }

                    if (showSleepTimerSheet) {
                        SleepTimerSheet(
                            currentMode = playbackState.sleepTimer,
                            onDismiss = { showSleepTimerSheet = false },
                            onSelectMinutes = viewModel::startSleepTimerMinutes,
                            onSelectEndOfTrack = viewModel::setSleepTimerEndOfTrack,
                            onCancel = viewModel::cancelSleepTimer
                        )
                    }

                    if (showSpeedSheet) {
                        SpeedSheet(
                            currentSpeed = playbackState.playbackSpeed,
                            onDismiss = { showSpeedSheet = false },
                            onSpeedChange = viewModel::setPlaybackSpeed
                        )
                    }

                    // Playlist Sheets & Dialogs
                    trackToAddToPlaylist?.let { track ->
                        AddToPlaylistSheet(
                            track = track,
                            playlists = libraryState.playlists,
                            onDismiss = { trackToAddToPlaylist = null },
                            onCreateNewPlaylist = {
                                pendingTrackForNewPlaylist = track.id
                                trackToAddToPlaylist = null
                                showCreatePlaylistDialog = true
                            },
                            onSelectPlaylist = { playlist ->
                                viewModel.addTrackToPlaylist(playlist.id, playlist.name, track.id)
                            }
                        )
                    }

                    if (showCreatePlaylistDialog) {
                        PlaylistNameDialog(
                            title = stringResource(R.string.dialog_create_playlist_title),
                            confirmLabel = stringResource(R.string.action_create),
                            onDismiss = {
                                showCreatePlaylistDialog = false
                                pendingTrackForNewPlaylist = null
                            },
                            onConfirm = { name ->
                                viewModel.createPlaylist(name, pendingTrackForNewPlaylist)
                                pendingTrackForNewPlaylist = null
                            }
                        )
                    }

                    playlistToRename?.let { playlist ->
                        PlaylistNameDialog(
                            title = stringResource(R.string.dialog_rename_playlist_title),
                            confirmLabel = stringResource(R.string.action_save),
                            initialName = playlist.name,
                            onDismiss = { playlistToRename = null },
                            onConfirm = { newName ->
                                viewModel.renamePlaylist(playlist.id, newName)
                            }
                        )
                    }

                    playlistToDelete?.let { playlist ->
                        DeletePlaylistDialog(
                            playlistName = playlist.name,
                            onDismiss = { playlistToDelete = null },
                            onConfirm = {
                                if (activeCollection is CollectionDetail.Playlist &&
                                    (activeCollection as CollectionDetail.Playlist).playlistId == playlist.id
                                ) {
                                    activeCollection = null
                                }
                                viewModel.deletePlaylist(playlist.id)
                            }
                        )
                    }

                    selectedSuggestedAlbum?.let { album ->
                        SuggestedAlbumSheet(
                            album = album,
                            playbackState = playbackState,
                            loadTracks = viewModel::loadSuggestedAlbumTracks,
                            onDismiss = { selectedSuggestedAlbum = null },
                            onPlayTrack = { tracks, index ->
                                viewModel.playCollection(tracks, index, shuffle = false)
                                selectedSuggestedAlbum = null
                            }
                        )
                    }

                    selectedOnlineArtist?.let { artist ->
                        OnlineArtistSheet(
                            artist = artist,
                            playbackState = playbackState,
                            loadTracks = viewModel::loadOnlineArtistTracks,
                            onDismiss = { selectedOnlineArtist = null },
                            onPlayTrack = { tracks, index ->
                                viewModel.playCollection(tracks, index, shuffle = false)
                                selectedOnlineArtist = null
                            }
                        )
                    }
                    }

                    // Launch Splash Screen Overlay (replaces main content while visible to keep startup light)
                    AnimatedVisibility(
                        visible = showSplash,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(520)) + scaleOut(targetScale = 1.06f, animationSpec = tween(520))
                    ) {
                        SpotymeSplashScreen(
                            themeMode = preferences.themeMode,
                            onFinished = { showSplash = false }
                        )
                    }
                }
            }
        }
    }
}

private data class ResolvedCollection(
    val title: String,
    val tracks: List<Track>,
    val emptyMessage: String,
    val onRemoveTrack: ((String) -> Unit)? = null
)

private fun resolveCollectionDetail(
    detail: CollectionDetail,
    libraryState: com.example.data.model.LibraryUiState,
    localizedContext: Context,
    onRemoveTrack: (Long, String) -> Unit
): ResolvedCollection {
    return when (detail) {
        CollectionDetail.Favorites -> ResolvedCollection(
            title = localizedContext.getString(R.string.collection_favorites),
            tracks = libraryState.favoriteTracks,
            emptyMessage = localizedContext.getString(R.string.collection_empty_favorites)
        )
        CollectionDetail.RecentlyPlayed -> ResolvedCollection(
            title = localizedContext.getString(R.string.collection_recently_played),
            tracks = libraryState.recentlyPlayed,
            emptyMessage = localizedContext.getString(R.string.collection_empty_history)
        )
        CollectionDetail.MostPlayed -> ResolvedCollection(
            title = localizedContext.getString(R.string.collection_most_played),
            tracks = libraryState.mostPlayed,
            emptyMessage = localizedContext.getString(R.string.collection_empty_history)
        )
        is CollectionDetail.Artist -> {
            val tracks = libraryState.artists.firstOrNull { it.name == detail.name }?.tracks.orEmpty()
            ResolvedCollection(
                title = detail.name,
                tracks = tracks,
                emptyMessage = localizedContext.getString(R.string.tracks_empty_granted_title)
            )
        }
        is CollectionDetail.Album -> {
            val album = libraryState.albums.firstOrNull { it.key == detail.key }
            ResolvedCollection(
                title = album?.name ?: localizedContext.getString(R.string.unknown_album),
                tracks = album?.tracks.orEmpty(),
                emptyMessage = localizedContext.getString(R.string.tracks_empty_granted_title)
            )
        }
        is CollectionDetail.Folder -> {
            val tracks = libraryState.folders.firstOrNull { it.name == detail.name }?.tracks.orEmpty()
            ResolvedCollection(
                title = detail.name,
                tracks = tracks,
                emptyMessage = localizedContext.getString(R.string.tracks_empty_granted_title)
            )
        }
        is CollectionDetail.Playlist -> {
            val pl = libraryState.playlists.firstOrNull { it.id == detail.playlistId }
            ResolvedCollection(
                title = pl?.name.orEmpty(),
                tracks = pl?.tracks.orEmpty(),
                emptyMessage = localizedContext.getString(R.string.collection_empty_playlist),
                onRemoveTrack = { trackId -> onRemoveTrack(detail.playlistId, trackId) }
            )
        }
    }
}

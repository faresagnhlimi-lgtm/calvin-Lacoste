package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.example.data.model.PlaybackUiState
import com.example.data.model.RepeatMode
import com.example.data.model.SleepTimerMode
import com.example.data.model.Track
import com.example.data.model.TrackSource
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Connects UI/ViewModel to [SpotymePlaybackService] via Media3 [MediaController], managing
 * playback state, queue mutations, shuffle/repeat, speed, audio session ID queries, and
 * a real Sleep Timer with smooth fade-out before pausing.
 */
class PlaybackController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val audioEffectController: AudioEffectController,
    private val onTrackStarted: (String) -> Unit
) {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lastReportedTrackId: String? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncFromPlayer(player)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val controller = mediaController ?: return
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                _state.value.sleepTimer is SleepTimerMode.EndOfTrack
            ) {
                controller.pause()
                controller.volume = 1f
                cancelSleepTimer()
            }
            syncFromPlayer(controller)
            requestAudioSessionId()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                startPositionTicker()
                requestAudioSessionId()
            } else {
                stopPositionTicker()
            }
            mediaController?.let { syncFromPlayer(it) }
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update { it.copy(errorMessage = error.localizedMessage ?: error.errorCodeName) }
        }
    }

    fun connect(initialSpeed: Float, initialShuffle: Boolean, initialRepeat: RepeatMode) {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(
            context,
            ComponentName(context, SpotymePlaybackService::class.java)
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { future.get() }.onSuccess { controller ->
                mediaController = controller
                controller.addListener(playerListener)
                if (controller.mediaItemCount == 0) {
                    controller.shuffleModeEnabled = initialShuffle
                    controller.repeatMode = initialRepeat.toPlayerRepeatMode()
                    controller.playbackParameters = PlaybackParameters(initialSpeed)
                }
                _state.update { it.copy(isConnected = true) }
                syncFromPlayer(controller)
                if (controller.isPlaying) {
                    startPositionTicker()
                }
                requestAudioSessionId()
            }.onFailure { err ->
                _state.update { it.copy(errorMessage = err.localizedMessage) }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean? = null) {
        val controller = mediaController ?: return
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(tracks.indices)
        val mediaItems = tracks.map { it.toMediaItem() }
        controller.volume = 1f
        shuffle?.let { controller.shuffleModeEnabled = it }
        controller.setMediaItems(mediaItems, safeIndex, 0L)
        controller.prepare()
        controller.play()
        _state.update { it.copy(errorMessage = null) }
        syncFromPlayer(controller)
        requestAudioSessionId()
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0L)
            }
            controller.volume = 1f
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val clamped = positionMs.coerceIn(0L, controller.duration.coerceAtLeast(0L))
        controller.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekTo(0, 0L)
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekTo(0L)
        }
    }

    fun toggleShuffle(): Boolean {
        val controller = mediaController ?: return _state.value.shuffleEnabled
        val next = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = next
        syncFromPlayer(controller)
        return next
    }

    fun cycleRepeatMode(): RepeatMode {
        val controller = mediaController ?: return _state.value.repeatMode
        val next = when (controller.repeatMode.toAppRepeatMode()) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        controller.repeatMode = next.toPlayerRepeatMode()
        syncFromPlayer(controller)
        return next
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.playbackParameters = PlaybackParameters(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun jumpToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.seekTo(index, 0L)
            controller.prepare()
            controller.play()
        }
    }

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.removeMediaItem(index)
            syncFromPlayer(controller)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val controller = mediaController ?: return
        if (fromIndex in 0 until controller.mediaItemCount &&
            toIndex in 0 until controller.mediaItemCount &&
            fromIndex != toIndex
        ) {
            controller.moveMediaItem(fromIndex, toIndex)
            syncFromPlayer(controller)
        }
    }

    fun clearQueue() {
        val controller = mediaController ?: return
        controller.stop()
        controller.clearMediaItems()
        cancelSleepTimer()
        syncFromPlayer(controller)
    }

    fun startSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        val totalSeconds = (minutes * 60L).coerceAtLeast(10L)
        _state.update { it.copy(sleepTimer = SleepTimerMode.Countdown(totalSeconds)) }
        sleepTimerJob = scope.launch {
            var remaining = totalSeconds
            while (isActive && remaining > 0) {
                delay(1000L)
                remaining -= 1
                if (remaining in 1..5) {
                    mediaController?.volume = (remaining / 5f).coerceIn(0.05f, 1f)
                }
                _state.update { it.copy(sleepTimer = SleepTimerMode.Countdown(remaining)) }
            }
            if (isActive) {
                mediaController?.pause()
                mediaController?.volume = 1f
                _state.update { it.copy(sleepTimer = SleepTimerMode.Off) }
            }
        }
    }

    fun setSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        mediaController?.volume = 1f
        _state.update { it.copy(sleepTimer = SleepTimerMode.EndOfTrack) }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        mediaController?.volume = 1f
        _state.update { it.copy(sleepTimer = SleepTimerMode.Off) }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = scope.launch {
            while (isActive) {
                val controller = mediaController ?: break
                if (controller.isPlaying) {
                    _state.update {
                        it.copy(
                            positionMs = controller.currentPosition.coerceAtLeast(0L),
                            durationMs = controller.duration.coerceAtLeast(
                                it.currentTrack?.durationMs ?: 0L
                            )
                        )
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun requestAudioSessionId() {
        val controller = mediaController ?: return
        val future = controller.sendCustomCommand(
            SpotymePlaybackService.GET_AUDIO_SESSION_ID_COMMAND,
            Bundle.EMPTY
        )
        future.addListener({
            runCatching { future.get() }.onSuccess { result: SessionResult ->
                val sessionId = result.extras.getInt(SpotymePlaybackService.KEY_AUDIO_SESSION_ID, 0)
                if (sessionId > 0) {
                    _state.update { it.copy(audioSessionId = sessionId) }
                    audioEffectController.attachToSession(sessionId)
                }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun syncFromPlayer(player: Player) {
        val queue = (0 until player.mediaItemCount).map { idx ->
            player.getMediaItemAt(idx).toTrack()
        }
        val currentIdx = player.currentMediaItemIndex.takeIf { it in queue.indices } ?: -1
        val currentTrack = queue.getOrNull(currentIdx)
        val duration = player.duration.takeIf { it > 0L } ?: currentTrack?.durationMs ?: 0L

        if (currentTrack != null && currentTrack.id != lastReportedTrackId && player.isPlaying) {
            lastReportedTrackId = currentTrack.id
            onTrackStarted(currentTrack.id)
        }

        _state.update {
            it.copy(
                isConnected = true,
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                currentTrack = currentTrack,
                queue = queue,
                currentQueueIndex = currentIdx,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = duration.coerceAtLeast(0L),
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = player.repeatMode.toAppRepeatMode(),
                playbackSpeed = player.playbackParameters.speed
            )
        }
    }

    fun release() {
        stopPositionTicker()
        sleepTimerJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    private fun Track.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putString(EXTRA_TRACK_ID, id)
            putString(EXTRA_FOLDER, folderName)
            putLong(EXTRA_DURATION_MS, durationMs)
            putLong(EXTRA_ALBUM_ID, albumId)
            putString(EXTRA_SOURCE, source.name)
            artworkUriString?.let { putString(EXTRA_ARTWORK_URI, it) }
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUriString?.let(Uri::parse))
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(uriString))
            .setMediaMetadata(metadata)
            .build()
    }

    private fun MediaItem.toTrack(): Track {
        val meta = mediaMetadata
        val extras = meta.extras
        return Track(
            id = extras?.getString(EXTRA_TRACK_ID) ?: mediaId,
            uriString = localConfiguration?.uri?.toString().orEmpty(),
            title = meta.title?.toString().orEmpty(),
            artist = meta.artist?.toString().orEmpty(),
            album = meta.albumTitle?.toString().orEmpty(),
            albumId = extras?.getLong(EXTRA_ALBUM_ID, -1L) ?: -1L,
            folderName = extras?.getString(EXTRA_FOLDER).orEmpty(),
            durationMs = extras?.getLong(EXTRA_DURATION_MS, 0L) ?: 0L,
            artworkUriString = meta.artworkUri?.toString() ?: extras?.getString(EXTRA_ARTWORK_URI),
            source = extras?.getString(EXTRA_SOURCE)?.let { name ->
                TrackSource.entries.firstOrNull { it.name == name }
            } ?: TrackSource.MEDIA_STORE
        )
    }

    private fun RepeatMode.toPlayerRepeatMode(): Int = when (this) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }

    private fun Int.toAppRepeatMode(): RepeatMode = when (this) {
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        else -> RepeatMode.OFF
    }

    companion object {
        private const val EXTRA_TRACK_ID = "spotyme_track_id"
        private const val EXTRA_FOLDER = "spotyme_folder"
        private const val EXTRA_DURATION_MS = "spotyme_duration_ms"
        private const val EXTRA_ALBUM_ID = "spotyme_album_id"
        private const val EXTRA_ARTWORK_URI = "spotyme_artwork_uri"
        private const val EXTRA_SOURCE = "spotyme_source"
    }
}

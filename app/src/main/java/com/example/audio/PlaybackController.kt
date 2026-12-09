package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.domain.model.AudioTrack
import com.example.domain.model.RepeatModeState
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentTrack: AudioTrack? = null,
    val queue: List<AudioTrack> = emptyList(),
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val sleepTimerRemainingSec: Int? = null,
    val isFadingOut: Boolean = false,
)

class PlaybackController(
    private val context: Context,
    private val onTrackStarted: (AudioTrack) -> Unit = {},
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private var pendingQueue: Pair<List<AudioTrack>, Int>? = null

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, WavuPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val mediaController = future.get()
                    controller = mediaController
                    attachPlayerListener(mediaController)
                    pendingQueue?.let { (tracks, index) ->
                        pendingQueue = null
                        playQueue(tracks, index)
                    }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    private fun attachPlayerListener(player: MediaController) {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) startPositionTicker() else positionTickerJob?.cancel()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val idx = player.currentMediaItemIndex
                val queue = _state.value.queue
                val track = queue.getOrNull(idx)
                val dur = player.duration.takeIf { it > 0 } ?: track?.durationMs ?: 0L
                _state.update {
                    it.copy(
                        currentTrack = track,
                        queueIndex = idx,
                        positionMs = 0L,
                        durationMs = dur,
                    )
                }
                if (track != null) onTrackStarted(track)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = player.duration.takeIf { it > 0 } ?: _state.value.currentTrack?.durationMs ?: 0L
                _state.update {
                    it.copy(
                        durationMs = dur,
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                    )
                }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                val mapped = when (repeatMode) {
                    Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                    Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                    else -> RepeatModeState.OFF
                }
                _state.update { it.copy(repeatMode = mapped) }
            }
        })
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            while (isActive) {
                val player = controller
                if (player != null && player.isPlaying) {
                    val dur = player.duration.takeIf { it > 0 } ?: _state.value.currentTrack?.durationMs ?: 0L
                    _state.update {
                        it.copy(
                            positionMs = player.currentPosition.coerceIn(0L, dur.coerceAtLeast(1L)),
                            durationMs = dur,
                        )
                    }
                }
                delay(48L)
            }
        }
    }

    fun playQueue(tracks: List<AudioTrack>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val player = controller
        if (player == null) {
            pendingQueue = tracks to safeIndex
            connect()
            val target = tracks[safeIndex]
            _state.update {
                it.copy(
                    currentTrack = target,
                    queue = tracks,
                    queueIndex = safeIndex,
                    durationMs = target.durationMs,
                )
            }
            return
        }

        val mediaItems = tracks.map { track ->
            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .apply {
                    track.albumArtUri?.let { setArtworkUri(Uri.parse(it)) }
                }
                .build()

            MediaItem.Builder()
                .setMediaId(track.id.toString())
                .setUri(track.contentUri)
                .setMediaMetadata(metadata)
                .build()
        }

        player.volume = 1.0f
        player.setMediaItems(mediaItems, safeIndex, 0L)
        player.prepare()
        player.play()

        val selected = tracks[safeIndex]
        _state.update {
            it.copy(
                currentTrack = selected,
                queue = tracks,
                queueIndex = safeIndex,
                positionMs = 0L,
                durationMs = selected.durationMs,
                isPlaying = true,
            )
        }
        onTrackStarted(selected)
    }

    fun togglePlayPause() {
        val player = controller ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            player.volume = 1.0f
            player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val player = controller ?: return
        val dur = _state.value.durationMs.coerceAtLeast(1L)
        val clamped = positionMs.coerceIn(0L, dur)
        player.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun skipBy(deltaMs: Long) {
        val current = controller?.currentPosition ?: _state.value.positionMs
        seekTo(current + deltaMs)
    }

    fun skipNext() {
        val player = controller ?: return
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        val player = controller ?: return
        if (player.currentPosition > 3500L) {
            player.seekTo(0L)
        } else if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
        } else {
            player.seekTo(0L)
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val player = controller ?: return
        if (index in _state.value.queue.indices) {
            player.seekTo(index, 0L)
            player.play()
        }
    }

    fun removeFromQueue(index: Int) {
        val player = controller ?: return
        val currentQueue = _state.value.queue
        if (index !in currentQueue.indices || currentQueue.size <= 1) return
        player.removeMediaItem(index)
        val updated = currentQueue.toMutableList().apply { removeAt(index) }
        val newIndex = player.currentMediaItemIndex.coerceIn(0, updated.lastIndex)
        _state.update {
            it.copy(
                queue = updated,
                queueIndex = newIndex,
                currentTrack = updated.getOrNull(newIndex),
            )
        }
    }

    fun toggleShuffle() {
        val player = controller ?: return
        player.shuffleModeEnabled = !player.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val player = controller ?: return
        val nextMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        player.repeatMode = nextMode
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            controller?.volume = 1.0f
            _state.update { it.copy(sleepTimerRemainingSec = null, isFadingOut = false) }
            return
        }

        val totalSeconds = minutes * 60
        _state.update { it.copy(sleepTimerRemainingSec = totalSeconds, isFadingOut = false) }

        sleepTimerJob = scope.launch {
            var remaining = totalSeconds
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                val fading = remaining <= 10
                if (fading) {
                    val vol = (remaining / 10f).coerceIn(0.05f, 1f)
                    controller?.volume = vol
                }
                _state.update {
                    it.copy(
                        sleepTimerRemainingSec = remaining,
                        isFadingOut = fading,
                    )
                }
            }
            if (isActive) {
                controller?.pause()
                controller?.volume = 1.0f
                _state.update { it.copy(sleepTimerRemainingSec = null, isFadingOut = false) }
            }
        }
    }

    fun release() {
        positionTickerJob?.cancel()
        sleepTimerJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }
}

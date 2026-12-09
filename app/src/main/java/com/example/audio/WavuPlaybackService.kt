package com.example.audio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.widget.WavuWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class WavuPlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var spectrumSink: PcmSpectrumSink? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var widgetTickerJob: Job? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val sink = PcmSpectrumSink()
        spectrumSink = sink

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(sink.createProcessor()))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                AudioSpectrumBridge.widgetIsPlaying = isPlaying
                if (!isPlaying) {
                    sink.resetIdle()
                    AudioSpectrumBridge.updateSpectrum(sink.spectrum.value)
                }
                syncWidgetSnapshot(exoPlayer)
                if (isPlaying) {
                    startWidgetTicker(exoPlayer)
                } else {
                    widgetTickerJob?.cancel()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                syncWidgetSnapshot(exoPlayer)
            }
        })

        serviceScope.launch {
            sink.spectrum.collect { snapshot ->
                AudioSpectrumBridge.updateSpectrum(snapshot)
            }
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        player = exoPlayer
        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_WIDGET_PLAY_PAUSE -> {
                player?.let { if (it.isPlaying) it.pause() else it.play() }
            }
            ACTION_WIDGET_NEXT -> {
                player?.let { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
            }
            ACTION_WIDGET_PREV -> {
                player?.let { if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem() else it.seekTo(0L) }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun startWidgetTicker(exoPlayer: ExoPlayer) {
        widgetTickerJob?.cancel()
        widgetTickerJob = serviceScope.launch {
            while (isActive && exoPlayer.isPlaying) {
                syncWidgetSnapshot(exoPlayer)
                delay(2000L)
            }
        }
    }

    private fun syncWidgetSnapshot(exoPlayer: ExoPlayer) {
        val meta = exoPlayer.currentMediaItem?.mediaMetadata
        val title = meta?.title?.toString()?.takeIf { it.isNotBlank() } ?: AudioSpectrumBridge.widgetTitle
        val artist = meta?.artist?.toString()?.takeIf { it.isNotBlank() } ?: AudioSpectrumBridge.widgetArtist
        val dur = exoPlayer.duration.coerceAtLeast(1L)
        val pos = exoPlayer.currentPosition.coerceIn(0L, dur)

        AudioSpectrumBridge.widgetTitle = title
        AudioSpectrumBridge.widgetArtist = artist
        AudioSpectrumBridge.widgetIsPlaying = exoPlayer.isPlaying
        AudioSpectrumBridge.widgetProgress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        WavuWidgetProvider.requestUpdate(this)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val exo = mediaSession?.player
        if (exo == null || !exo.playWhenReady || exo.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        widgetTickerJob?.cancel()
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_WIDGET_PLAY_PAUSE = "com.example.wavu.SERVICE_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.example.wavu.SERVICE_NEXT"
        const val ACTION_WIDGET_PREV = "com.example.wavu.SERVICE_PREV"
    }
}

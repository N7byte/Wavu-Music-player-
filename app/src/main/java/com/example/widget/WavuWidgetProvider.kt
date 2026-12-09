package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.audio.AudioSpectrumBridge
import com.example.audio.WavuPlaybackService
import com.example.domain.model.ProgressBarSkin

class WavuWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { widgetId ->
            val views = buildRemoteViews(context)
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val serviceAction = when (intent.action) {
            ACTION_PLAY_PAUSE -> WavuPlaybackService.ACTION_WIDGET_PLAY_PAUSE
            ACTION_NEXT -> WavuPlaybackService.ACTION_WIDGET_NEXT
            ACTION_PREV -> WavuPlaybackService.ACTION_WIDGET_PREV
            else -> null
        }
        if (serviceAction != null) {
            val serviceIntent = Intent(context, WavuPlaybackService::class.java).apply {
                action = serviceAction
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.startForegroundService(serviceIntent) }
                    .onFailure { context.startService(serviceIntent) }
            } else {
                context.startService(serviceIntent)
            }
        }
    }

    companion object {
        private const val ACTION_PLAY_PAUSE = "com.example.wavu.WIDGET_PLAY_PAUSE"
        private const val ACTION_NEXT = "com.example.wavu.WIDGET_NEXT"
        private const val ACTION_PREV = "com.example.wavu.WIDGET_PREV"

        fun requestUpdate(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, WavuWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            val views = buildRemoteViews(context)
            manager.updateAppWidget(ids, views)
        }

        private fun buildRemoteViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_wavu_player)
            views.setTextViewText(R.id.widget_title, AudioSpectrumBridge.widgetTitle)
            views.setTextViewText(R.id.widget_artist, AudioSpectrumBridge.widgetArtist)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (AudioSpectrumBridge.widgetIsPlaying) {
                    android.R.drawable.ic_media_pause
                } else {
                    android.R.drawable.ic_media_play
                },
            )

            val barBitmap = renderAnimeWidgetBar(
                progress = AudioSpectrumBridge.widgetProgress,
                skin = AudioSpectrumBridge.widgetSkin,
                isPlaying = AudioSpectrumBridge.widgetIsPlaying,
            )
            views.setImageViewBitmap(R.id.widget_anime_bar, barBitmap)

            val openAppIntent = Intent(context, MainActivity::class.java)
            val openPending = PendingIntent.getActivity(
                context,
                10,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)
            views.setOnClickPendingIntent(R.id.widget_play_pause, broadcastPending(context, ACTION_PLAY_PAUSE, 11))
            views.setOnClickPendingIntent(R.id.widget_next, broadcastPending(context, ACTION_NEXT, 12))
            views.setOnClickPendingIntent(R.id.widget_prev, broadcastPending(context, ACTION_PREV, 13))

            return views
        }

        private fun broadcastPending(context: Context, action: String, code: Int): PendingIntent {
            val intent = Intent(context, WavuWidgetProvider::class.java).apply { this.action = action }
            return PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun renderAnimeWidgetBar(
            progress: Float,
            skin: ProgressBarSkin,
            isPlaying: Boolean,
        ): Bitmap {
            val width = 640
            val height = 96
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            val trackY = 72f
            val leftPad = 24f
            val rightPad = width - 24f
            val trackW = rightPad - leftPad
            val activeX = leftPad + trackW * progress.coerceIn(0f, 1f)

            // Base track
            paint.color = 0x33FFFFFF
            canvas.drawRoundRect(RectF(leftPad, trackY - 5f, rightPad, trackY + 5f), 5f, 5f, paint)

            // Dotted markers on remaining track
            paint.color = 0x55FFFFFF
            var dotX = activeX + 24f
            while (dotX < rightPad - 8f) {
                canvas.drawCircle(dotX, trackY, 2.2f, paint)
                dotX += 22f
            }

            // Active gradient track
            val startColor = (0xFF000000L or (skin.startHex and 0xFFFFFFL)).toInt()
            val endColor = (0xFF000000L or (skin.endHex and 0xFFFFFFL)).toInt()
            val glowColor = (0x88000000L or (skin.glowHex and 0xFFFFFFL)).toInt()

            paint.shader = LinearGradient(leftPad, trackY, activeX.coerceAtLeast(leftPad + 1f), trackY, startColor, endColor, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(RectF(leftPad, trackY - 5f, activeX.coerceAtLeast(leftPad + 8f), trackY + 5f), 5f, 5f, paint)
            paint.shader = null

            // Sakura / Spark trail behind runner
            for (i in 1..5) {
                val px = activeX - i * 24f
                if (px > leftPad + 6f) {
                    paint.color = glowColor
                    paint.alpha = (210 - i * 34).coerceAtLeast(40)
                    val py = trackY - 22f - (i % 2) * 12f
                    canvas.save()
                    canvas.translate(px, py)
                    canvas.rotate(if (i % 2 == 0) 25f else -22f)
                    canvas.drawOval(RectF(-6f, -3.5f, 6f, 3.5f), paint)
                    canvas.restore()
                }
            }
            paint.alpha = 255

            // Glowing thumb orb
            paint.color = glowColor
            canvas.drawCircle(activeX, trackY, 13f, paint)
            paint.color = 0xFFFFFFFF.toInt()
            canvas.drawCircle(activeX, trackY, 7f, paint)

            // Mini chibi runner badge above thumb
            val chibiY = if (isPlaying) 32f else 36f
            paint.color = (0xFF000000L or (skin.hairPrimaryHex and 0xFFFFFFL)).toInt()
            canvas.drawCircle(activeX, chibiY, 13f, paint) // hair back
            paint.color = 0xFFFFE6D5.toInt()
            canvas.drawCircle(activeX, chibiY + 2f, 10f, paint) // face
            paint.color = endColor
            canvas.drawCircle(activeX - 10f, chibiY + 2f, 4f, paint) // left headphone
            canvas.drawCircle(activeX + 10f, chibiY + 2f, 4f, paint) // right headphone
            paint.color = 0xFF1B2540.toInt()
            canvas.drawCircle(activeX - 3.5f, chibiY + 2f, 1.8f, paint)
            canvas.drawCircle(activeX + 3.5f, chibiY + 2f, 1.8f, paint)

            return bmp
        }
    }
}

package com.example.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.ArtworkCacheManager
import com.example.domain.model.AudioTrack
import com.example.domain.model.LrcParser
import com.example.domain.model.ProgressBarSkin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object PosterCardGenerator {

    suspend fun generateStoryPoster(
        context: Context,
        track: AudioTrack,
        artworkBitmap: Bitmap?,
        skin: ProgressBarSkin,
        positionMs: Long,
    ): Pair<Bitmap, Uri> = withContext(Dispatchers.Default) {
        val w = 1080
        val h = 1920
        val poster = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(poster)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val startColor = (0xFF000000L or (skin.startHex and 0xFFFFFFL)).toInt()
        val endColor = (0xFF000000L or (skin.endHex and 0xFFFFFFL)).toInt()

        // Background anime gradient
        paint.shader = LinearGradient(
            0f,
            0f,
            w.toFloat(),
            h.toFloat(),
            startColor,
            endColor,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null

        // Decorative glowing sun/moon orbs
        paint.color = 0x33FFFFFF
        canvas.drawCircle(860f, 240f, 180f, paint)
        paint.color = 0x22FFFFFF
        canvas.drawCircle(200f, 1620f, 240f, paint)

        // Frosted glass poster card
        paint.color = 0xD8141B2E.toInt()
        canvas.drawRoundRect(RectF(84f, 180f, w - 84f, h - 180f), 64f, 64f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = 0x44FFFFFF
        canvas.drawRoundRect(RectF(84f, 180f, w - 84f, h - 180f), 64f, 64f, paint)
        paint.style = Paint.Style.FILL

        // Header tag
        paint.color = 0xFF9BB0D4.toInt()
        paint.textSize = 32f
        paint.letterSpacing = 0.18f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("WAVU · NOW PLAYING", 150f, 275f, paint)
        paint.letterSpacing = 0f

        // Album artwork or generated title gradient card
        val artRect = RectF(150f, 330f, w - 150f, 330f + (w - 300f))
        val clipPath = Path().apply {
            addRoundRect(artRect, 48f, 48f, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)
        if (artworkBitmap != null) {
            canvas.drawBitmap(artworkBitmap, null, artRect, paint)
        } else {
            val titleGrad = ArtworkCacheManager.titleGradientColors(track.title)
            paint.shader = LinearGradient(
                artRect.left,
                artRect.top,
                artRect.right,
                artRect.bottom,
                titleGrad.start.toArgb(),
                titleGrad.end.toArgb(),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(artRect, paint)
            paint.shader = null
            paint.color = 0xEEFFFFFF.toInt()
            paint.textSize = 240f
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(
                track.title.firstOrNull()?.uppercaseChar()?.toString() ?: "W",
                artRect.centerX(),
                artRect.centerY() + 80f,
                paint,
            )
            paint.textAlign = Paint.Align.LEFT
        }
        canvas.restore()

        // Track metadata
        paint.color = 0xFFFFFFFF.toInt()
        paint.textSize = 54f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val clippedTitle = if (track.title.length > 24) track.title.take(23) + "…" else track.title
        canvas.drawText(clippedTitle, 150f, 1210f, paint)

        paint.color = 0xFF9BB0D4.toInt()
        paint.textSize = 36f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("${track.artist} · ${track.mood.label}", 150f, 1272f, paint)

        // Lyric quote
        val lyrics = track.lrcLyrics
        val lyricQuote = if (lyrics.isNotEmpty()) {
            val idx = LrcParser.activeLineIndex(lyrics, positionMs).coerceAtLeast(0)
            "“${lyrics[idx].text}”"
        } else {
            "“${track.bpmEstimate} BPM · ${skin.displayName}”"
        }
        paint.color = 0xFFFFD9D2.toInt()
        paint.textSize = 38f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        val clippedLyric = if (lyricQuote.length > 36) lyricQuote.take(35) + "…”" else lyricQuote
        canvas.drawText(clippedLyric, 150f, 1380f, paint)

        // Anime waveform & progress bar motif
        val barLeft = 150f
        val barRight = w - 150f
        val barY = 1520f
        val frac = (positionMs.toFloat() / track.durationMs.coerceAtLeast(1L)).coerceIn(0.15f, 0.9f)
        val activeX = barLeft + (barRight - barLeft) * frac

        paint.color = 0x33FFFFFF
        canvas.drawRoundRect(RectF(barLeft, barY - 10f, barRight, barY + 10f), 10f, 10f, paint)

        paint.shader = LinearGradient(barLeft, barY, activeX, barY, startColor, endColor, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(barLeft, barY - 10f, activeX, barY + 10f), 10f, 10f, paint)
        paint.shader = null

        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(activeX, barY, 18f, paint)

        // Footer badge
        paint.color = 0xFF9BB0D4.toInt()
        paint.textSize = 28f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Made with Wavu · ${skin.displayName}", 150f, 1660f, paint)

        val dir = File(context.cacheDir, "posters").apply { mkdirs() }
        val outFile = File(dir, "wavu_story_${track.id}.png")
        FileOutputStream(outFile).use { out ->
            poster.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile,
        )
        poster to uri
    }

    fun launchShareIntent(context: Context, uri: Uri, trackTitle: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Listening to $trackTitle on Wavu")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Now Playing Card"))
    }
}

@Composable
fun SharePosterDialog(
    posterBitmap: Bitmap,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Now Playing Story Card") },
        text = {
            Column {
                Image(
                    bitmap = posterBitmap.asImageBitmap(),
                    contentDescription = "Anime story poster preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(20.dp)),
                )
            }
        },
        confirmButton = {
            Button(onClick = onShare) {
                Icon(Icons.Rounded.Share, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share Story")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

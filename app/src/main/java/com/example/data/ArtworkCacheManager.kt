package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import com.example.domain.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

data class TitlePaletteColors(
    val start: Color,
    val end: Color,
    val accent: Color,
)

class ArtworkCacheManager(private val context: Context) {

    private val diskCacheDir = File(context.cacheDir, "artwork").apply { mkdirs() }

    private val memoryCache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private val paletteCache = object : LruCache<String, Color>(128) {}

    suspend fun loadArtworkBitmap(track: AudioTrack): Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "${track.id}_${track.albumId}"
        memoryCache.get(cacheKey)?.let { return@withContext it }

        val diskFile = File(diskCacheDir, "$cacheKey.jpg")
        if (diskFile.exists()) {
            BitmapFactory.decodeFile(diskFile.absolutePath)?.let { bmp ->
                memoryCache.put(cacheKey, bmp)
                return@withContext bmp
            }
        }

        val loaded: Bitmap? = loadFromMediaStore(track.albumArtUri)
            ?: loadEmbeddedArt(track.contentUri)

        if (loaded != null) {
            val scaled = scaleDownIfNeeded(loaded, 512)
            memoryCache.put(cacheKey, scaled)
            runCatching {
                FileOutputStream(diskFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
            }
            return@withContext scaled
        }
        null
    }

    suspend fun extractDynamicAccent(track: AudioTrack): Color = withContext(Dispatchers.Default) {
        val key = "${track.id}_${track.albumId}"
        paletteCache.get(key)?.let { return@withContext it }

        val bitmap = loadArtworkBitmap(track)
        val color = if (bitmap != null) {
            val palette = Palette.from(bitmap).generate()
            val rgb = palette.getVibrantColor(
                palette.getLightVibrantColor(
                    palette.getMutedColor(0xFFFF7A66.toInt()),
                ),
            )
            Color(rgb)
        } else {
            titleGradientColors(track.title).accent
        }
        paletteCache.put(key, color)
        color
    }

    fun clearCache(): Long {
        memoryCache.evictAll()
        paletteCache.evictAll()
        var freedBytes = 0L
        diskCacheDir.listFiles()?.forEach { file ->
            freedBytes += file.length()
            file.delete()
        }
        return freedBytes
    }

    fun cacheSizeKb(): Long {
        val total = diskCacheDir.listFiles()?.sumOf { it.length() } ?: 0L
        return total / 1024L
    }

    private fun loadFromMediaStore(artUri: String?): Bitmap? {
        if (artUri.isNullOrBlank()) return null
        return runCatching {
            context.contentResolver.openInputStream(Uri.parse(artUri))?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }

    private fun loadEmbeddedArt(contentUri: String): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return runCatching {
            retriever.setDataSource(context, Uri.parse(contentUri))
            val bytes = retriever.embeddedPicture ?: return null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull().also {
            runCatching { retriever.release() }
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxSize: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxSize && h <= maxSize) return bitmap
        val ratio = maxSize.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    companion object {
        private val curatedGradients = listOf(
            TitlePaletteColors(Color(0xFFFF7A66), Color(0xFF4C8DFF), Color(0xFFFFA99B)),
            TitlePaletteColors(Color(0xFF00C2FF), Color(0xFF3B63D6), Color(0xFF00E5FF)),
            TitlePaletteColors(Color(0xFFFFB86B), Color(0xFFFF6B8B), Color(0xFFFFD180)),
            TitlePaletteColors(Color(0xFF8E7CFF), Color(0xFF4C8DFF), Color(0xFFB39DDB)),
            TitlePaletteColors(Color(0xFF38EF7D), Color(0xFF11998E), Color(0xFF69F0AE)),
            TitlePaletteColors(Color(0xFFFF85A2), Color(0xFF7B61FF), Color(0xFFFFB3C6)),
        )

        fun titleGradientColors(title: String): TitlePaletteColors {
            val idx = abs(title.hashCode()) % curatedGradients.size
            return curatedGradients[idx]
        }
    }
}

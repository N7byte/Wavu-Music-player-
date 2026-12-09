package com.example.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.domain.model.AudioTrack
import com.example.domain.model.LrcParser
import com.example.domain.model.MoodClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class AudioScannerRepository(private val context: Context) {

    private val supportedExtensions = setOf("mp3", "m4a", "flac", "wav", "aac", "ogg")

    private val demoDir: File
        get() = File(context.filesDir, "wavu_demo").apply { mkdirs() }

    private val importedDir: File
        get() = File(context.filesDir, "wavu_imported").apply { mkdirs() }

    suspend fun scanAllAudio(): List<AudioTrack> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<AudioTrack>()
        tracks += scanMediaStore()
        tracks += scanAppFolder(importedDir, idOffset = 900_000L, folderLabel = "Imported")
        tracks += scanAppFolder(demoDir, idOffset = 800_000L, folderLabel = "Wavu Synth")
        tracks.distinctBy { it.contentUri }
    }

    private fun scanMediaStore(): List<AudioTrack> {
        val result = mutableListOf<AudioTrack>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATA,
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 2000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(displayNameCol) ?: ""
                    val ext = displayName.substringAfterLast('.', "").lowercase()
                    if (ext.isNotEmpty() && ext !in supportedExtensions) continue

                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.').ifBlank { "Untitled Track" }
                    val artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Unknown Artist"
                    val album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        ?: "Singles"
                    val albumId = cursor.getLong(albumIdCol)
                    val durationMs = cursor.getLong(durationCol).coerceAtLeast(1000L)
                    val dateAddedSec = cursor.getLong(dateCol)

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id,
                    ).toString()
                    val albumArtUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            albumId,
                        ).toString()
                    } else {
                        null
                    }

                    val rawPath = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val folderName = rawPath?.let { File(it).parentFile?.name } ?: "Music"
                    val lrcLines = rawPath?.let { path ->
                        val lrcFile = File(path.substringBeforeLast('.') + ".lrc")
                        if (lrcFile.exists() && lrcFile.canRead()) {
                            runCatching { LrcParser.parse(lrcFile.readText()) }.getOrDefault(emptyList())
                        } else {
                            emptyList()
                        }
                    } ?: emptyList()

                    val (bpm, energy, mood) = MoodClassifier.classify(
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = durationMs,
                        extension = ext.ifBlank { "mp3" },
                    )

                    result += AudioTrack(
                        id = id,
                        title = title,
                        artist = artist,
                        album = album,
                        albumId = albumId,
                        durationMs = durationMs,
                        contentUri = contentUri,
                        albumArtUri = albumArtUri,
                        folderName = folderName,
                        extension = ext.ifBlank { "mp3" },
                        dateAddedSec = dateAddedSec,
                        bpmEstimate = bpm,
                        energyScore = energy,
                        mood = mood,
                        lrcLyrics = lrcLines,
                    )
                }
            }
        }
        return result
    }

    private fun scanAppFolder(
        folder: File,
        idOffset: Long,
        folderLabel: String,
    ): List<AudioTrack> {
        val files = folder.listFiles { file ->
            file.isFile && file.extension.lowercase() in supportedExtensions
        }?.sortedByDescending { it.lastModified() } ?: return emptyList()

        return files.mapIndexed { idx, file ->
            val baseName = file.nameWithoutExtension
            val metaFile = File(folder, "$baseName.meta")
            val metaLines = if (metaFile.exists()) metaFile.readLines() else emptyList()
            val title = metaLines.getOrNull(0)?.takeIf { it.isNotBlank() } ?: baseName
            val artist = metaLines.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "Wavu Studio"
            val album = metaLines.getOrNull(2)?.takeIf { it.isNotBlank() } ?: folderLabel
            val durationMs = metaLines.getOrNull(3)?.toLongOrNull() ?: estimateWavDurationMs(file)

            val lrcFile = File(folder, "$baseName.lrc")
            val lrcLines = if (lrcFile.exists()) {
                LrcParser.parse(lrcFile.readText())
            } else {
                emptyList()
            }

            val (bpm, energy, mood) = MoodClassifier.classify(
                title = title,
                artist = artist,
                album = album,
                durationMs = durationMs,
                extension = file.extension,
            )

            AudioTrack(
                id = idOffset + idx + file.name.hashCode().toLong(),
                title = title,
                artist = artist,
                album = album,
                albumId = -1L,
                durationMs = durationMs,
                contentUri = Uri.fromFile(file).toString(),
                albumArtUri = null,
                folderName = folderLabel,
                extension = file.extension.lowercase(),
                dateAddedSec = file.lastModified() / 1000L,
                bpmEstimate = bpm,
                energyScore = energy,
                mood = mood,
                lrcLyrics = lrcLines,
            )
        }
    }

    suspend fun importAudioUris(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        var importedCount = 0
        uris.forEach { uri ->
            runCatching {
                val fileName = queryFileName(uri) ?: "track_${System.currentTimeMillis()}.mp3"
                val safeName = fileName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
                val dest = File(importedDir, safeName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output ->
                        input.copyTo(output)
                    }
                }
                importedCount++
            }
        }
        importedCount
    }

    private fun queryFileName(uri: Uri): String? {
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIdx >= 0) cursor.getString(nameIdx) else null
        } ?: uri.lastPathSegment
    }

    private fun estimateWavDurationMs(file: File): Long {
        if (file.extension.equals("wav", ignoreCase = true) && file.length() > 44L) {
            val dataBytes = file.length() - 44L
            return ((dataBytes * 1000L) / (22050L * 2L)).coerceAtLeast(1000L)
        }
        return 30_000L
    }

    /**
     * Generates 4 real playable multi-chord WAV synth tracks with matching .lrc synced lyrics
     * inside app storage so the player, visualizer, moods, and Anime Mode work out-of-the-box
     * even on an emulator with zero local music files.
     */
    suspend fun createSynthDemoPack(): Int = withContext(Dispatchers.IO) {
        data class DemoSpec(
            val fileSlug: String,
            val title: String,
            val artist: String,
            val album: String,
            val chordFreqs: DoubleArray,
            val tempoBpm: Int,
            val durationSec: Int,
            val lrc: String,
        )

        val demos = listOf(
            DemoSpec(
                fileSlug = "sakura_breeze_lofi",
                title = "Sakura Breeze (Chill)",
                artist = "Haruka & Sora",
                album = "Spring Reverie",
                chordFreqs = doubleArrayOf(261.63, 329.63, 392.00, 493.88),
                tempoBpm = 84,
                durationSec = 28,
                lrc = """
                    [00:00.50]Soft pink blossoms drift across the evening sky
                    [00:05.00]When the petals fall tonight
                    [00:10.00]Hold my hand, I will not leave
                    [00:15.50]Under the silver moon we breathe
                    [00:21.00]Tracing melodies in warm starlight
                """.trimIndent(),
            ),
            DemoSpec(
                fileSlug = "neon_cyber_rush",
                title = "Neon Cyber Rush (Hype)",
                artist = "Kitsune Pulse",
                album = "Tokyo Overdrive",
                chordFreqs = doubleArrayOf(293.66, 369.99, 440.00, 587.33),
                tempoBpm = 148,
                durationSec = 26,
                lrc = """
                    [00:00.40]City lights ignite along the midnight rail
                    [00:04.80]Running faster than the neon cyber trail
                    [00:09.60]Bassline kicking through the skyline haze
                    [00:14.40]Turn the volume up and set the dark ablaze
                    [00:19.20]Electric spirit never fades away
                """.trimIndent(),
            ),
            DemoSpec(
                fileSlug = "silver_rain_tears",
                title = "Silver Moon Rain (Sad)",
                artist = "Aoi Nocturne",
                album = "Midnight Ending",
                chordFreqs = doubleArrayOf(220.00, 261.63, 329.63, 415.30),
                tempoBpm = 70,
                durationSec = 28,
                lrc = """
                    [00:00.60]Raindrops tap softly on the station glass
                    [00:06.00]Every fading echo from the days that passed
                    [00:12.00]Still I keep your melody inside my coat
                    [00:18.00]Singing quietly along the final note
                    [00:23.00]Waiting for the morning glow
                """.trimIndent(),
            ),
            DemoSpec(
                fileSlug = "spirit_fox_focus",
                title = "Spirit Fox Shrine (Focus)",
                artist = "Inari Synth",
                album = "Ambient Study",
                chordFreqs = doubleArrayOf(246.94, 311.13, 369.99, 493.88),
                tempoBpm = 110,
                durationSec = 28,
                lrc = """
                    [00:00.50]Lanterns flicker down the cedar mountain trail
                    [00:06.00]Golden spirit wisps drift gently through the veil
                    [00:12.00]Steady rhythm keeping every thought aligned
                    [00:18.00]Quiet focus glowing deep within the mind
                    [00:23.50]Breathe in calm and let the music flow
                """.trimIndent(),
            ),
        )

        demos.forEach { spec ->
            val wavFile = File(demoDir, "${spec.fileSlug}.wav")
            if (!wavFile.exists()) {
                writeSynthesizedWav(
                    file = wavFile,
                    chordFreqs = spec.chordFreqs,
                    tempoBpm = spec.tempoBpm,
                    durationSec = spec.durationSec,
                )
            }
            File(demoDir, "${spec.fileSlug}.meta").writeText(
                "${spec.title}\n${spec.artist}\n${spec.album}\n${spec.durationSec * 1000L}",
            )
            File(demoDir, "${spec.fileSlug}.lrc").writeText(spec.lrc)
        }
        demos.size
    }

    private fun writeSynthesizedWav(
        file: File,
        chordFreqs: DoubleArray,
        tempoBpm: Int,
        durationSec: Int,
    ) {
        val sampleRate = 22050
        val totalSamples = sampleRate * durationSec
        val dataSize = totalSamples * 2
        val beatDurationSec = 60.0 / tempoBpm.toDouble()

        FileOutputStream(file).use { out ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray())
                putInt(36 + dataSize)
                put("WAVE".toByteArray())
                put("fmt ".toByteArray())
                putInt(16)
                putShort(1.toShort()) // PCM
                putShort(1.toShort()) // Mono
                putInt(sampleRate)
                putInt(sampleRate * 2)
                putShort(2.toShort())
                putShort(16.toShort())
                put("data".toByteArray())
                putInt(dataSize)
            }
            out.write(header.array())

            val chunkSamples = 2048
            val pcmBuffer = ByteBuffer.allocate(chunkSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
            var idx = 0
            while (idx < totalSamples) {
                pcmBuffer.clear()
                val count = minOf(chunkSamples, totalSamples - idx)
                for (j in 0 until count) {
                    val samplePos = idx + j
                    val t = samplePos.toDouble() / sampleRate.toDouble()
                    val beatIndex = (t / beatDurationSec).toInt()
                    val beatPhase = (t % beatDurationSec) / beatDurationSec
                    val envelope = kotlin.math.exp(-beatPhase * 3.4) * 0.72 + 0.28

                    val rootFreq = chordFreqs[beatIndex % chordFreqs.size]
                    val fifthFreq = rootFreq * 1.498
                    val octaveFreq = rootFreq * 2.0

                    val tone = 0.50 * sin(2.0 * PI * rootFreq * t) +
                        0.28 * sin(2.0 * PI * fifthFreq * t) +
                        0.16 * sin(2.0 * PI * octaveFreq * t) +
                        0.12 * sin(2.0 * PI * (rootFreq * 0.5) * t) * kotlin.math.exp(-beatPhase * 8.0)

                    // Gentle fade in/out at track edges
                    val edgeFade = when {
                        t < 0.4 -> t / 0.4
                        t > durationSec - 0.6 -> ((durationSec - t) / 0.6).coerceAtLeast(0.0)
                        else -> 1.0
                    }

                    val pcmValue = (tone * envelope * edgeFade * 16_500.0)
                        .toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                    pcmBuffer.putShort(pcmValue)
                }
                out.write(pcmBuffer.array(), 0, count * 2)
                idx += count
            }
        }
    }
}

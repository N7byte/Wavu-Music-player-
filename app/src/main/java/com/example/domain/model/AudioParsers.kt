package com.example.domain.model

import java.util.Locale
import kotlin.math.abs

object LrcParser {
    private val lineRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?](.*)""")

    fun parse(rawLrc: String): List<LrcLine> {
        if (rawLrc.isBlank()) return emptyList()
        val result = mutableListOf<LrcLine>()
        rawLrc.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            val matches = lineRegex.findAll(trimmed).toList()
            if (matches.isEmpty()) return@forEach
            val lyricText = trimmed.replace(Regex("""\[\d{1,3}:\d{2}(?:[.:]\d{1,3})?]"""), "").trim()
            if (lyricText.isEmpty()) return@forEach
            matches.forEach { match ->
                val min = match.groupValues[1].toLongOrNull() ?: 0L
                val sec = match.groupValues[2].toLongOrNull() ?: 0L
                val fracStr = match.groupValues[3]
                val millis = when (fracStr.length) {
                    0 -> 0L
                    1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                    else -> fracStr.take(3).toLongOrNull() ?: 0L
                }
                val ts = (min * 60_000L) + (sec * 1_000L) + millis
                result.add(LrcLine(timestampMs = ts, text = lyricText))
            }
        }
        return result.sortedBy { it.timestampMs }
    }

    fun activeLineIndex(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var active = 0
        for (i in lines.indices) {
            if (lines[i].timestampMs <= positionMs) {
                active = i
            } else {
                break
            }
        }
        return active
    }
}

object MoodClassifier {
    private val hypeKeywords = listOf("nightcore", "remix", "phonk", "dance", "run", "beat", "rush", "cyber", "neon", "rock", "pop", "up", "op", "opening", "spark", "fire")
    private val chillKeywords = listOf("lofi", "lo-fi", "chill", "breeze", "sakura", "sunset", "cafe", "warm", "acoustic", "jazz", "sleep", "dream", "wave", "sky")
    private val sadKeywords = listOf("sad", "rain", "tears", "alone", "blue", "moon", "ending", "ed", "memory", "goodbye", "piano", "ballad", "winter", "night")
    private val focusKeywords = listOf("study", "focus", "ambient", "instrumental", "synth", "ost", "theme", "code", "deep", "drift", "pulse", "minimal")

    fun classify(
        title: String,
        artist: String,
        album: String,
        durationMs: Long,
        extension: String,
    ): Triple<Int, Float, MoodCategory> {
        val text = "$title $artist $album".lowercase(Locale.US)
        val hash = abs(text.hashCode())

        var hypeScore = 0f
        var chillScore = 0f
        var sadScore = 0f
        var focusScore = 0f

        hypeKeywords.forEach { if (text.contains(it)) hypeScore += 1.6f }
        chillKeywords.forEach { if (text.contains(it)) chillScore += 1.6f }
        sadKeywords.forEach { if (text.contains(it)) sadScore += 1.6f }
        focusKeywords.forEach { if (text.contains(it)) focusScore += 1.6f }

        // Duration and format priors
        when {
            durationMs in 90_000..210_000 -> hypeScore += 0.45f
            durationMs > 270_000 -> {
                focusScore += 0.6f
                chillScore += 0.35f
            }
        }
        if (extension.equals("flac", ignoreCase = true) || extension.equals("wav", ignoreCase = true)) {
            focusScore += 0.3f
        }

        // Deterministic tie-breaker so unlabelled tracks distribute naturally across moods
        val tie = hash % 4
        when (tie) {
            0 -> chillScore += 0.5f
            1 -> hypeScore += 0.5f
            2 -> sadScore += 0.5f
            else -> focusScore += 0.5f
        }

        val mood = listOf(
            MoodCategory.CHILL to chillScore,
            MoodCategory.HYPE to hypeScore,
            MoodCategory.SAD to sadScore,
            MoodCategory.FOCUS to focusScore,
        ).maxBy { it.second }.first

        val baseBpm = when (mood) {
            MoodCategory.HYPE -> 128 + (hash % 36)
            MoodCategory.FOCUS -> 102 + (hash % 22)
            MoodCategory.CHILL -> 78 + (hash % 20)
            MoodCategory.SAD -> 64 + (hash % 18)
            MoodCategory.ALL -> 100
        }
        val energy = when (mood) {
            MoodCategory.HYPE -> 0.78f + ((hash % 20) / 100f)
            MoodCategory.FOCUS -> 0.52f + ((hash % 18) / 100f)
            MoodCategory.CHILL -> 0.36f + ((hash % 18) / 100f)
            MoodCategory.SAD -> 0.22f + ((hash % 16) / 100f)
            MoodCategory.ALL -> 0.5f
        }.coerceIn(0.15f, 0.98f)

        return Triple(baseBpm, energy, mood)
    }
}

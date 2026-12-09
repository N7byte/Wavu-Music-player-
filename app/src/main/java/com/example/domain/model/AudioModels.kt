package com.example.domain.model

import androidx.compose.runtime.Immutable

enum class MoodCategory(
    val label: String,
    val subtitle: String,
    val accentHex: Long,
    val secondaryHex: Long,
) {
    ALL("All", "Complete library", 0xFF4C8DFF, 0xFFFF7A66),
    CHILL("Chill", "Warm & laid-back", 0xFF56CCF2, 0xFF6FCF97),
    HYPE("Hype", "High BPM & energy", 0xFFFF7A66, 0xFFFFB86B),
    SAD("Sad", "Midnight feels", 0xFF9B8CFF, 0xFF5A6785),
    FOCUS("Focus", "Steady flow state", 0xFF00C2FF, 0xFF3B63D6),
}

enum class ProgressBarSkin(
    val id: String,
    val displayName: String,
    val startHex: Long,
    val endHex: Long,
    val glowHex: Long,
    val hairPrimaryHex: Long,
    val hairSecondaryHex: Long,
    val outfitHex: Long,
) {
    SAKURA_RUN(
        id = "sakura_run",
        displayName = "Sakura Run",
        startHex = 0xFF4C8DFF,
        endHex = 0xFFFF7A66,
        glowHex = 0xFFFFA99B,
        hairPrimaryHex = 0xFF3B63D6,
        hairSecondaryHex = 0xFF24357A,
        outfitHex = 0xFFFF7A66,
    ),
    NEON_CYBER(
        id = "neon_cyber",
        displayName = "Neon Cyber",
        startHex = 0xFF00C2FF,
        endHex = 0xFF7C4DFF,
        glowHex = 0xFF00E5FF,
        hairPrimaryHex = 0xFF00C2FF,
        hairSecondaryHex = 0xFF1A237E,
        outfitHex = 0xFF7C4DFF,
    ),
    SPIRIT_FOX(
        id = "spirit_fox",
        displayName = "Spirit Fox",
        startHex = 0xFFFFB86B,
        endHex = 0xFFFF7A66,
        glowHex = 0xFFFFD180,
        hairPrimaryHex = 0xFFFF7A66,
        hairSecondaryHex = 0xFFB71C1C,
        outfitHex = 0xFFFFB86B,
    );

    companion object {
        fun fromId(id: String?): ProgressBarSkin =
            entries.firstOrNull { it.id == id } ?: SAKURA_RUN
    }
}

enum class RepeatModeState {
    OFF,
    ALL,
    ONE,
}

enum class LibraryFilterTab(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
}

enum class SortOption(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    DURATION("Duration"),
    RECENT("Recently Added"),
}

@Immutable
data class LrcLine(
    val timestampMs: Long,
    val text: String,
)

@Immutable
data class AudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: String,
    val albumArtUri: String?,
    val folderName: String,
    val extension: String,
    val dateAddedSec: Long,
    val bpmEstimate: Int,
    val energyScore: Float,
    val mood: MoodCategory,
    val lrcLyrics: List<LrcLine> = emptyList(),
)

@Immutable
data class SpectrumSnapshot(
    val bands: List<Float> = List(18) { 0.12f },
    val beatPulse: Float = 0f,
)

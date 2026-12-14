package com.horizon.ytmusic.data

import androidx.compose.ui.graphics.Color

data class PlaybackInfo(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkUrl: String = "",
    val isPlaying: Boolean = false,
    val positionSec: Double = 0.0,
    val durationSec: Double = 0.0,
) {
    val cleanArtist: String
        get() = artist
            .split(Regex("\\s*[•·]\\s*"))
            .firstOrNull()
            ?.replace(Regex("\\s*-\\s*Topic$", RegexOption.IGNORE_CASE), "")
            ?.trim()
            .orEmpty()
            .ifEmpty { "Unknown Artist" }

    val trackKey: String
        get() = if (title.isBlank()) "" else "$title::$cleanArtist"
}

enum class ThemePreset(
    val id: String,
    val displayName: String,
    val description: String,
    val swatches: List<Color>,
    val accentHex: String,
) {
    HORIZON_AURORA(
        id = "horizon-aurora",
        displayName = "Horizon Aurora",
        description = "Deep indigo-to-teal sky with teal, sky-blue, and violet aurora accents.",
        swatches = listOf(Color(0xFF1E1B4B), Color(0xFF38BDF8), Color(0xFF2DD4BF)),
        accentHex = "#38BDF8",
    ),
    DYNAMIC_GLASS(
        id = "dynamic-glass",
        displayName = "Dynamic Album-Art",
        description = "Adapts ambient glow and accents to the playing track's cover art.",
        swatches = listOf(Color(0xFF12101C), Color(0xFF8A4FFF), Color(0xFFC4B5FD)),
        accentHex = "#8A4FFF",
    ),
    OLED_BLACK(
        id = "oled",
        displayName = "OLED Black",
        description = "True pitch-black surfaces with crisp contrast and zero clutter.",
        swatches = listOf(Color(0xFF000000), Color(0xFF161616), Color(0xFFFFFFFF)),
        accentHex = "#FFFFFF",
    ),
    CATPPUCCIN_MOCHA(
        id = "catppuccin",
        displayName = "Catppuccin Mocha",
        description = "Soothing pastel dark palette matching Horizon Desktop.",
        swatches = listOf(Color(0xFF1E1E2E), Color(0xFFCBA6F7), Color(0xFFF5C2E7)),
        accentHex = "#CBA6F7",
    ),
    EMERALD_DARK(
        id = "spotify",
        displayName = "Emerald Dark",
        description = "Charcoal surfaces with vivid emerald accents and pill controls.",
        swatches = listOf(Color(0xFF121212), Color(0xFF1DB954), Color(0xFF282828)),
        accentHex = "#1DB954",
    ),
    DEFAULT(
        id = "default",
        displayName = "Default",
        description = "Original YouTube Music dark styling.",
        swatches = listOf(Color(0xFF030303), Color(0xFFFF0033), Color(0xFF212121)),
        accentHex = "#FF0033",
    );

    companion object {
        fun fromId(id: String?): ThemePreset =
            entries.firstOrNull { it.id == id } ?: HORIZON_AURORA
    }
}

enum class ProgressBarPreset(
    val id: String,
    val displayName: String,
    val previewColor: Color,
) {
    AURORA("aurora", "Aurora", Color(0xFF38BDF8)),
    EMERALD("emerald", "Emerald", Color(0xFF10B981)),
    VIOLET("violet", "Violet", Color(0xFFA855F7)),
    ROSE("rose", "Rose", Color(0xFFF43F5E)),
    AMBER("amber", "Amber", Color(0xFFF59E0B)),
    ACCENT("accent", "Theme", Color(0xFF94A3B8)),
    CUSTOM("custom", "Custom", Color(0xFF2DD4BF));

    companion object {
        fun fromId(id: String?): ProgressBarPreset =
            entries.firstOrNull { it.id == id } ?: AURORA
    }
}

enum class ArtistLogoMode(val id: String, val label: String) {
    LOGO("logo", "Logo Only"),
    LOGO_TEXT("logo-text", "Logo + Name"),
    TEXT("text", "Text Only");

    companion object {
        fun fromId(id: String?): ArtistLogoMode =
            entries.firstOrNull { it.id == id } ?: LOGO
    }
}

enum class EqPreset(
    val id: String,
    val displayName: String,
    val gainsDb: List<Float>, // 5 bands: 60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz
) {
    FLAT("flat", "Flat", listOf(0f, 0f, 0f, 0f, 0f)),
    BASS_BOOST("bass", "Bass Boost", listOf(7f, 4.5f, 0f, 1f, 2f)),
    VOCAL_CLARITY("vocal", "Vocal Clarity", listOf(-2f, 1.5f, 4.5f, 3.5f, 1f)),
    ROCK("rock", "Rock", listOf(5f, 2f, -1f, 3.5f, 5f)),
    ELECTRONIC("electronic", "Electronic", listOf(6f, 3f, -1.5f, 2.5f, 5.5f)),
    ACOUSTIC("acoustic", "Acoustic", listOf(3f, 2f, 1f, 2.5f, 3f)),
    CUSTOM("custom", "Custom", listOf(0f, 0f, 0f, 0f, 0f));

    companion object {
        fun fromId(id: String?): EqPreset =
            entries.firstOrNull { it.id == id } ?: FLAT
    }
}

data class LyricLine(
    val timeSec: Double,
    val text: String,
)

data class LyricsResult(
    val trackKey: String,
    val syncedLines: List<LyricLine> = emptyList(),
    val plainLyrics: String = "",
    val instrumental: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
)

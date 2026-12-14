package com.horizon.ytmusic.data

import org.junit.Assert.assertEquals
import org.junit.Test

class StatsAndLyricsTest {

    @Test
    fun mergeStatsCombinesPhoneAndDesktopHistories() {
        val phone = ListeningStats(
            totalSeconds = 300,
            totalPlays = 2,
            since = "2026-12-10",
            tracks = mapOf(
                "Midnight City::M83" to TrackStat(
                    title = "Midnight City",
                    artist = "M83",
                    plays = 2,
                    seconds = 300,
                    artworkUrl = "https://img/a.jpg",
                    lastPlayed = 1000L,
                )
            ),
            artists = mapOf(
                "M83" to ArtistStat(name = "M83", plays = 2, seconds = 300, artworkUrl = "https://img/a.jpg")
            ),
        )
        val pc = ListeningStats(
            totalSeconds = 500,
            totalPlays = 3,
            since = "2026-12-01",
            tracks = mapOf(
                "Midnight City::M83" to TrackStat(
                    title = "Midnight City",
                    artist = "M83",
                    plays = 1,
                    seconds = 200,
                    artworkUrl = "",
                    lastPlayed = 2000L,
                ),
                "Resonance::HOME" to TrackStat(
                    title = "Resonance",
                    artist = "HOME",
                    plays = 2,
                    seconds = 300,
                    artworkUrl = "https://img/b.jpg",
                    lastPlayed = 1500L,
                ),
            ),
            artists = mapOf(
                "M83" to ArtistStat(name = "M83", plays = 1, seconds = 200),
                "HOME" to ArtistStat(name = "HOME", plays = 2, seconds = 300, artworkUrl = "https://img/b.jpg"),
            ),
        )

        val merged = StatsRepository.mergeStats(phone, pc)
        assertEquals(800L, merged.totalSeconds)
        assertEquals(5, merged.totalPlays)
        assertEquals("2026-12-01", merged.since)
        assertEquals(3, merged.tracks["Midnight City::M83"]?.plays)
        assertEquals(500L, merged.tracks["Midnight City::M83"]?.seconds)
        assertEquals("https://img/a.jpg", merged.tracks["Midnight City::M83"]?.artworkUrl)
        assertEquals(2000L, merged.tracks["Midnight City::M83"]?.lastPlayed)
        assertEquals(2, merged.artists.size)
    }

    @Test
    fun parseLrcExtractsSortedTimestamps() {
        val raw = """
            [00:12.50]First line
            [01:05.00]Third line
            [00:25.10]Second line
        """.trimIndent()
        val lines = LyricsRepository.parseLrc(raw)
        assertEquals(3, lines.size)
        assertEquals(12.5, lines[0].timeSec, 0.01)
        assertEquals("First line", lines[0].text)
        assertEquals(25.1, lines[1].timeSec, 0.01)
        assertEquals(65.0, lines[2].timeSec, 0.01)
    }
}

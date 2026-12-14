package com.horizon.ytmusic.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

class LyricsRepository {

    private val cache = ConcurrentHashMap<String, LyricsResult>()

    suspend fun fetchLyrics(info: PlaybackInfo): LyricsResult {
        val key = info.trackKey
        if (key.isBlank()) {
            return LyricsResult(trackKey = "", error = "No track playing")
        }
        cache[key]?.let { return it }

        return withContext(Dispatchers.IO) {
            val cleanArtist = info.cleanArtist
            val cleanTitle = info.title
                .replace(
                    Regex(
                        """\s*[\(\[](?:official\s*(?:music\s*)?video|official\s*audio|lyric\s*video|lyrics|hd|4k|remastered.*?)[\)\]]""",
                        RegexOption.IGNORE_CASE,
                    ),
                    "",
                )
                .trim()
                .ifBlank { info.title }

            try {
                // 1. Exact match via LRCLIB /api/get
                var fallbackPlain: LyricsResult? = null
                val params = buildString {
                    append("track_name=").append(URLEncoder.encode(cleanTitle, "UTF-8"))
                    append("&artist_name=").append(URLEncoder.encode(cleanArtist, "UTF-8"))
                    if (info.durationSec > 10.0) {
                        append("&duration=").append(info.durationSec.roundToInt())
                    }
                }
                val direct = httpGet("https://lrclib.net/api/get?$params")
                if (direct != null) {
                    val parsed = parseItem(key, JSONObject(direct))
                    if (parsed.syncedLines.isNotEmpty() || parsed.instrumental) {
                        cache[key] = parsed
                        return@withContext parsed
                    }
                    if (parsed.plainLyrics.isNotBlank()) {
                        fallbackPlain = parsed
                    }
                }

                // 2. Search LRCLIB and prefer synced lyrics closest to track duration
                val q = URLEncoder.encode("$cleanTitle $cleanArtist".trim(), "UTF-8")
                val searchRaw = httpGet("https://lrclib.net/api/search?q=$q")
                if (searchRaw != null) {
                    val arr = JSONArray(searchRaw)
                    if (arr.length() > 0) {
                        val syncedCandidates = mutableListOf<JSONObject>()
                        for (i in 0 until arr.length()) {
                            val item = arr.getJSONObject(i)
                            if (item.optString("syncedLyrics", "").isNotBlank()) {
                                syncedCandidates.add(item)
                            }
                        }
                        val best = if (syncedCandidates.isNotEmpty()) {
                            if (info.durationSec > 10.0) {
                                syncedCandidates.minByOrNull { item ->
                                    kotlin.math.abs(item.optDouble("duration", info.durationSec) - info.durationSec)
                                } ?: syncedCandidates.first()
                            } else {
                                syncedCandidates.first()
                            }
                        } else {
                            arr.getJSONObject(0)
                        }
                        val parsed = parseItem(key, best)
                        if (parsed.syncedLines.isNotEmpty() || parsed.instrumental) {
                            cache[key] = parsed
                            return@withContext parsed
                        }
                        if (fallbackPlain == null && parsed.plainLyrics.isNotBlank()) {
                            fallbackPlain = parsed
                        }
                    }
                }

                if (fallbackPlain != null) {
                    cache[key] = fallbackPlain
                    return@withContext fallbackPlain
                }

                LyricsResult(trackKey = key, error = "No lyrics found on LRCLIB")
            } catch (t: Throwable) {
                LyricsResult(trackKey = key, error = t.message ?: "Failed to load lyrics")
            }
        }
    }

    private fun parseItem(key: String, obj: JSONObject): LyricsResult {
        val syncedRaw = obj.optString("syncedLyrics", "")
        val plainRaw = obj.optString("plainLyrics", "")
        val instrumental = obj.optBoolean("instrumental", false)
        return LyricsResult(
            trackKey = key,
            syncedLines = parseLrc(syncedRaw),
            plainLyrics = plainRaw,
            instrumental = instrumental,
        )
    }

    private fun httpGet(urlStr: String): String? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("User-Agent", "HorizonYTMusic-Android/1.0 (https://github.com/darkside281/HorizonYTMusic)")
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private val TIMESTAMP_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]""")

        fun parseLrc(lrc: String): List<LyricLine> {
            if (lrc.isBlank()) return emptyList()
            val lines = mutableListOf<LyricLine>()
            for (rawLine in lrc.lineSequence()) {
                val trimmed = rawLine.trim()
                val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
                if (matches.isEmpty()) continue
                val text = TIMESTAMP_REGEX.replace(trimmed, "").trim()
                if (text.isEmpty()) continue
                for (match in matches) {
                    val min = match.groupValues[1].toIntOrNull() ?: continue
                    val sec = match.groupValues[2].toIntOrNull() ?: continue
                    val fracStr = match.groupValues[3]
                    val frac = when (fracStr.length) {
                        1 -> (fracStr.toDoubleOrNull() ?: 0.0) / 10.0
                        2 -> (fracStr.toDoubleOrNull() ?: 0.0) / 100.0
                        3 -> (fracStr.toDoubleOrNull() ?: 0.0) / 1000.0
                        else -> 0.0
                    }
                    lines.add(LyricLine(timeSec = min * 60.0 + sec + frac, text = text))
                }
            }
            return lines.sortedBy { it.timeSec }
        }
    }
}

package com.horizon.ytmusic.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Fetches stylized band/artist PNG logos from TheAudioDB free API (key 123),
 * matching the Horizon YT Music desktop app.
 */
class ArtistLogoRepository {

    private val cache = ConcurrentHashMap<String, String>()

    suspend fun fetchArtistLogo(artistName: String): String? {
        val clean = artistName
            .split(Regex("\\s*[•·]\\s*"))
            .firstOrNull()
            ?.replace(Regex("\\s*-\\s*Topic$", RegexOption.IGNORE_CASE), "")
            ?.trim()
            .orEmpty()
        if (clean.isBlank() || clean.equals("Unknown Artist", ignoreCase = true)) return null

        val key = clean.lowercase()
        cache[key]?.let { return it.ifBlank { null } }

        return withContext(Dispatchers.IO) {
            try {
                val encoded = URLEncoder.encode(clean, "UTF-8")
                val url = URL("https://www.theaudiodb.com/api/v1/json/123/search.php?s=$encoded")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 7000
                    readTimeout = 7000
                    setRequestProperty("User-Agent", "HorizonYTMusic-Android/1.0")
                }
                val body = try {
                    if (conn.responseCode in 200..299) {
                        conn.inputStream.bufferedReader().use { it.readText() }
                    } else {
                        null
                    }
                } finally {
                    conn.disconnect()
                }

                if (body != null) {
                    val root = JSONObject(body)
                    val artists = root.optJSONArray("artists")
                    if (artists != null && artists.length() > 0) {
                        val first = artists.getJSONObject(0)
                        val logoUrl = first.optString("strArtistLogo", "")
                            .takeIf { it.startsWith("http") }
                            .orEmpty()
                        cache[key] = logoUrl
                        return@withContext logoUrl.ifBlank { null }
                    }
                }
                cache[key] = ""
                null
            } catch (_: Throwable) {
                null
            }
        }
    }
}

package com.horizon.ytmusic.webview

import android.webkit.JavascriptInterface
import com.horizon.ytmusic.data.PlaybackInfo
import org.json.JSONObject

class HorizonJsBridge(
    private val onPlaybackUpdate: (PlaybackInfo) -> Unit,
    private val onListeningTick: (PlaybackInfo) -> Unit,
    private val onOpenStudio: () -> Unit,
) {
    @JavascriptInterface
    fun openStudio() {
        onOpenStudio()
    }
    @JavascriptInterface
    fun onStateChanged(jsonPayload: String) {
        try {
            val obj = JSONObject(jsonPayload)
            val info = PlaybackInfo(
                title = obj.optString("title", "").trim(),
                artist = obj.optString("artist", "").trim(),
                album = obj.optString("album", "").trim(),
                artworkUrl = obj.optString("artworkUrl", "").trim(),
                isPlaying = obj.optBoolean("isPlaying", false),
                positionSec = obj.optDouble("positionSec", 0.0).coerceAtLeast(0.0),
                durationSec = obj.optDouble("durationSec", 0.0).coerceAtLeast(0.0),
            )
            onPlaybackUpdate(info)
        } catch (_: Throwable) {
            // Ignore malformed transient DOM payloads
        }
    }

    @JavascriptInterface
    fun onTick(jsonPayload: String) {
        try {
            val obj = JSONObject(jsonPayload)
            val info = PlaybackInfo(
                title = obj.optString("title", "").trim(),
                artist = obj.optString("artist", "").trim(),
                album = obj.optString("album", "").trim(),
                artworkUrl = obj.optString("artworkUrl", "").trim(),
                isPlaying = obj.optBoolean("isPlaying", false),
                positionSec = obj.optDouble("positionSec", 0.0).coerceAtLeast(0.0),
                durationSec = obj.optDouble("durationSec", 0.0).coerceAtLeast(0.0),
            )
            if (info.isPlaying && info.title.isNotBlank()) {
                onListeningTick(info)
            }
        } catch (_: Throwable) {
            // Ignore malformed transient DOM payloads
        }
    }
}

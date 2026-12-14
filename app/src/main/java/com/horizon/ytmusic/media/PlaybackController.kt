package com.horizon.ytmusic.media

import com.horizon.ytmusic.data.PlaybackInfo
import com.horizon.ytmusic.webview.HorizonInjector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import android.webkit.WebView

/**
 * Shared coordinator bridging the WebView JS engine, HorizonPlaybackService (MediaSession),
 * and the Compose Horizon Studio UI.
 */
class PlaybackController {

    private val _playbackInfo = MutableStateFlow(PlaybackInfo())
    val playbackInfo: StateFlow<PlaybackInfo> = _playbackInfo.asStateFlow()

    private val _albumColorRgb = MutableStateFlow(Triple(56, 189, 248))
    val albumColorRgb: StateFlow<Triple<Int, Int, Int>> = _albumColorRgb.asStateFlow()

    private var webViewRef: WeakReference<WebView>? = null

    fun attachWebView(webView: WebView?) {
        webViewRef = if (webView != null) WeakReference(webView) else null
    }

    fun updatePlaybackInfo(info: PlaybackInfo) {
        _playbackInfo.value = info
    }

    fun updateAlbumColor(rgb: Triple<Int, Int, Int>) {
        _albumColorRgb.value = rgb
    }

    fun play() = HorizonInjector.sendMediaControl(webViewRef?.get(), "play")
    fun pause() = HorizonInjector.sendMediaControl(webViewRef?.get(), "pause")
    fun togglePlayPause() = HorizonInjector.sendMediaControl(webViewRef?.get(), "toggle")
    fun next() = HorizonInjector.sendMediaControl(webViewRef?.get(), "next")
    fun previous() = HorizonInjector.sendMediaControl(webViewRef?.get(), "previous")
    fun seekTo(seconds: Double) = HorizonInjector.sendMediaControl(webViewRef?.get(), "seek", seconds)
}

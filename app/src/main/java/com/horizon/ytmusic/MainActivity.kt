package com.horizon.ytmusic

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.horizon.ytmusic.data.AppUpdater
import com.horizon.ytmusic.data.EqPreset
import com.horizon.ytmusic.data.LyricsResult
import com.horizon.ytmusic.data.PlaybackInfo
import com.horizon.ytmusic.data.ThemeCssGenerator
import com.horizon.ytmusic.data.UpdateState
import com.horizon.ytmusic.media.HorizonPlaybackService
import com.horizon.ytmusic.ui.HorizonBottomNavBar
import com.horizon.ytmusic.ui.HorizonRemoteMiniBar
import com.horizon.ytmusic.ui.HorizonStudioSheet
import com.horizon.ytmusic.ui.theme.HorizonSlate
import com.horizon.ytmusic.ui.theme.HorizonTheme
import com.horizon.ytmusic.webview.BackgroundWebView
import com.horizon.ytmusic.webview.HorizonInjector
import com.horizon.ytmusic.webview.HorizonJsBridge
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    private var webView: BackgroundWebView? = null
    private var isStudioOpen by mutableStateOf(false)
    private var currentPageUrl by mutableStateOf("https://music.youtube.com")
    private var pendingStatsImportMode: String = "merge"
    private var pendingHandoffTitle: String? = null
    private var pendingHandoffResumeSec: Double = 0.0

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private val exportStatsLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val payload = HorizonApp.instance.statsRepository.exportJson()
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(this, "Exported Private Wrapped stats (.json)", Toast.LENGTH_SHORT).show()
            } catch (t: Throwable) {
                Toast.makeText(this, "Export failed: ${t.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private val importStatsLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val raw = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Unable to read file")
                val repo = HorizonApp.instance.statsRepository
                val result = if (pendingStatsImportMode == "merge") {
                    repo.mergeFromJson(raw)
                } else {
                    repo.replaceFromJson(raw)
                }
                result.onSuccess {
                    val msg = if (pendingStatsImportMode == "merge") {
                        "Stats merged! Combined ${it.totalPlays} plays."
                    } else {
                        "Listening stats replaced!"
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(this, "Import failed: ${err.message}", Toast.LENGTH_LONG).show()
                }
            } catch (t: Throwable) {
                Toast.makeText(this, "Import failed: ${t.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )

        requestNotificationPermissionIfNeeded()

        val app = HorizonApp.instance

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    isStudioOpen -> isStudioOpen = false
                    webView?.canGoBack() == true -> webView?.goBack()
                    app.playbackController.playbackInfo.value.isPlaying -> moveTaskToBack(true)
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })

        val initialUrl = intent?.dataString
            ?.takeIf { it.startsWith("https://music.youtube.com") }
            ?: "https://music.youtube.com"

        setContent {
            HorizonTheme {
                val settings by app.prefsStore.settings.collectAsStateWithLifecycle()
                val playbackInfo by app.playbackController.playbackInfo.collectAsStateWithLifecycle()
                val albumRgb by app.playbackController.albumColorRgb.collectAsStateWithLifecycle()
                val stats by app.statsRepository.stats.collectAsStateWithLifecycle()
                val peerBuckets by app.statsRepository.peerBuckets.collectAsStateWithLifecycle()
                val connectLocalIp by app.connectManager.localIp.collectAsStateWithLifecycle()
                val connectPort by app.connectManager.serverPort.collectAsStateWithLifecycle()
                val discoveredPeers by app.connectManager.peers.collectAsStateWithLifecycle()
                val peerStatuses by app.connectManager.peerStatuses.collectAsStateWithLifecycle()
                val uiScope = rememberCoroutineScope()

                var lyricsState by remember { mutableStateOf(LyricsResult(trackKey = "")) }
                var lyricsRefreshNonce by remember { mutableStateOf(0) }
                var artistLogoUrl by remember { mutableStateOf<String?>(null) }
                var remoteBarCollapsed by remember { mutableStateOf(false) }
                var remoteBarDismissed by remember { mutableStateOf(false) }
                var lyricsUseRemotePref by remember { mutableStateOf<Boolean?>(null) }
                var updateState by remember { mutableStateOf(UpdateState()) }

                // Silently check GitHub Releases on startup only when Automatic updates are enabled
                LaunchedEffect(settings.autoCheckUpdates) {
                    if (settings.autoCheckUpdates) {
                        updateState = AppUpdater.checkForUpdate()
                    }
                }

                // Pick the active paired PC (preferring one currently playing) for remote bar & remote lyrics
                val activeRemotePeerAndStatus = remember(discoveredPeers, peerStatuses, settings.pairedPins) {
                    val paired = discoveredPeers.filter { settings.pairedPins.containsKey(it.deviceId) }
                    val withTrack = paired.mapNotNull { p ->
                        val st = peerStatuses[p.deviceId]
                        if (st != null && st.title.isNotBlank()) p to st else null
                    }
                    withTrack.firstOrNull { it.second.playing } ?: withTrack.firstOrNull()
                }

                // Re-show the remote bar automatically if the PC starts playing a track
                LaunchedEffect(activeRemotePeerAndStatus?.second?.playing, activeRemotePeerAndStatus?.second?.title) {
                    if (activeRemotePeerAndStatus?.second?.playing == true) {
                        remoteBarDismissed = false
                    }
                }

                // Auto-follow PC lyrics if phone isn't playing, unless user explicitly chose a source
                val lyricsUseRemote = when {
                    activeRemotePeerAndStatus == null -> false
                    lyricsUseRemotePref != null -> lyricsUseRemotePref == true
                    playbackInfo.isPlaying -> false
                    activeRemotePeerAndStatus.second.playing -> true
                    playbackInfo.title.isBlank() -> true
                    else -> false
                }

                val activeLyricsPlaybackInfo = remember(lyricsUseRemote, playbackInfo, activeRemotePeerAndStatus) {
                    val remote = activeRemotePeerAndStatus?.second
                    if (lyricsUseRemote && remote != null) {
                        PlaybackInfo(
                            title = remote.title,
                            artist = remote.artist,
                            artworkUrl = remote.artUrl,
                            isPlaying = remote.playing,
                            positionSec = remote.position,
                            durationSec = remote.duration,
                        )
                    } else {
                        playbackInfo
                    }
                }

                // Start Foreground Media Service only when audio is actively playing
                LaunchedEffect(playbackInfo.isPlaying, settings.backgroundPlayback) {
                    webView?.keepAliveInBackground = settings.backgroundPlayback && playbackInfo.isPlaying
                    if (playbackInfo.isPlaying && settings.backgroundPlayback) {
                        HorizonPlaybackService.start(this@MainActivity)
                    }
                }

                // Only enable 250ms lyric-sync JS polling while Horizon Studio is open
                LaunchedEffect(isStudioOpen) {
                    HorizonInjector.setRuntimeFlags(webView, foreground = true, studioOpen = isStudioOpen)
                }

                // Apply theme & progress bar CSS whenever settings or album art color change
                LaunchedEffect(
                    settings.themePreset,
                    settings.progressBarPreset,
                    settings.progressBarCustomHex,
                    settings.autoDismissStillListening,
                    settings.backgroundPlayback,
                    settings.mobileAppLayout,
                    albumRgb,
                ) {
                    webView?.let { wv ->
                        wv.keepAliveInBackground = settings.backgroundPlayback && playbackInfo.isPlaying
                        applyThemeAndBridge(wv, settings, albumRgb)
                    }
                }

                // Apply native Android Equalizer settings
                LaunchedEffect(settings.eqEnabled, settings.eqBandGainsDb, playbackInfo.isPlaying) {
                    app.equalizer.apply(settings.eqEnabled, settings.eqBandGainsDb)
                }

                // Fetch synced lyrics & band logo when active lyrics track (phone or remote PC) changes
                LaunchedEffect(activeLyricsPlaybackInfo.trackKey, lyricsRefreshNonce) {
                    val key = activeLyricsPlaybackInfo.trackKey
                    if (key.isBlank()) {
                        lyricsState = LyricsResult(trackKey = "")
                        artistLogoUrl = null
                    } else {
                        lyricsState = LyricsResult(trackKey = key, loading = true)
                        lyricsState = app.lyricsRepository.fetchLyrics(activeLyricsPlaybackInfo)
                        artistLogoUrl = app.artistLogoRepository.fetchArtistLogo(activeLyricsPlaybackInfo.cleanArtist)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(HorizonSlate)
                        .systemBarsPadding()
                        .imePadding(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                createConfiguredWebView(ctx, initialUrl).also { wv ->
                                    webView = wv
                                    app.playbackController.attachWebView(wv)
                                }
                            },
                        )
                    }

                    // Docked Horizon Connect Remote Bar cleanly BELOW the WebView (never overlaps player controls)
                    if (activeRemotePeerAndStatus != null && !remoteBarDismissed) {
                        val (remotePeer, remoteStatus) = activeRemotePeerAndStatus
                        HorizonRemoteMiniBar(
                            peer = remotePeer,
                            status = remoteStatus,
                            phoneIsPlaying = playbackInfo.isPlaying,
                            collapsed = remoteBarCollapsed,
                            onToggleCollapse = { remoteBarCollapsed = !remoteBarCollapsed },
                            onDismiss = { remoteBarDismissed = true },
                            onOpenConnect = { isStudioOpen = true },
                            onHandoffToPhone = {
                                uiScope.launch {
                                    handoffFromPeerToPhone(remotePeer, remoteStatus)
                                }
                            },
                            onHandoffToPc = {
                                uiScope.launch {
                                    handoffFromPhoneToPeer(remotePeer, remoteStatus)
                                }
                            },
                            onControl = { action, pos ->
                                uiScope.launch {
                                    app.connectManager.sendRemoteControl(remotePeer, action, pos)
                                        .onFailure { err ->
                                            Toast.makeText(this@MainActivity, err.message ?: "Control failed", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }

                    // Native Bottom Navigation Bar (Home / Search / Library) when Mobile App Layout is enabled
                    if (settings.mobileAppLayout) {
                        HorizonBottomNavBar(
                            currentUrl = currentPageUrl,
                            onNavigateHome = {
                                webView?.loadUrl("https://music.youtube.com/")
                            },
                            onNavigateSearch = {
                                HorizonInjector.openSearch(webView)
                            },
                            onNavigateLibrary = {
                                webView?.loadUrl("https://music.youtube.com/library")
                            },
                        )
                    }
                }

                if (isStudioOpen) {
                        HorizonStudioSheet(
                            playbackInfo = playbackInfo,
                            remotePeer = activeRemotePeerAndStatus?.first,
                            remoteStatus = activeRemotePeerAndStatus?.second,
                            lyricsUseRemote = lyricsUseRemote,
                            settings = settings,
                            lyrics = lyricsState,
                            artistLogoUrl = artistLogoUrl,
                            stats = stats,
                            syncedPeerCount = peerBuckets.size,
                            eqAvailable = app.equalizer.isAvailable || app.equalizer.initIfNeeded(),
                            eqBandLabels = app.equalizer.getBandLabels(),
                            connectLocalIp = connectLocalIp,
                            connectPort = connectPort,
                            discoveredPeers = discoveredPeers,
                            peerStatuses = peerStatuses,
                            updateState = updateState,
                            onDismiss = { isStudioOpen = false },
                            onCheckForUpdate = {
                                uiScope.launch {
                                    updateState = updateState.copy(checking = true, statusMessage = "Checking GitHub Releases...")
                                    updateState = AppUpdater.checkForUpdate()
                                }
                            },
                            onDownloadAndInstallUpdate = {
                                val url = updateState.downloadUrl
                                if (url.isNotBlank() && !updateState.downloading) {
                                    uiScope.launch {
                                        updateState = updateState.copy(
                                            downloading = true,
                                            downloadProgress = 0f,
                                            statusMessage = "Downloading v${updateState.latestVersion}...",
                                        )
                                        AppUpdater.downloadApk(this@MainActivity, url) { prog ->
                                            updateState = updateState.copy(downloadProgress = prog)
                                        }.onSuccess { apkFile ->
                                            updateState = updateState.copy(
                                                downloading = false,
                                                downloadProgress = 1f,
                                                statusMessage = "Ready to install v${updateState.latestVersion}",
                                            )
                                            val launched = AppUpdater.launchInstaller(this@MainActivity, apkFile)
                                            if (!launched) {
                                                Toast.makeText(
                                                    this@MainActivity,
                                                    "Allow Horizon YT Music to install updates, then tap Download & Install again.",
                                                    Toast.LENGTH_LONG,
                                                ).show()
                                            }
                                        }.onFailure { err ->
                                            updateState = updateState.copy(
                                                downloading = false,
                                                statusMessage = "Download failed: ${err.message}",
                                            )
                                            Toast.makeText(this@MainActivity, "Update failed: ${err.message}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            },
                            onSelectLyricsSource = { useRemote -> lyricsUseRemotePref = useRemote },
                            onSeekTo = { sec ->
                                val remotePeer = activeRemotePeerAndStatus?.first
                                if (lyricsUseRemote && remotePeer != null) {
                                    uiScope.launch {
                                        app.connectManager.sendRemoteControl(remotePeer, "Seek", sec)
                                    }
                                } else {
                                    app.playbackController.seekTo(sec)
                                }
                            },
                            onRefreshLyrics = { lyricsRefreshNonce += 1 },
                            onSelectTheme = { preset ->
                                app.prefsStore.update { it.copy(themePreset = preset) }
                            },
                            onSelectProgressBar = { prog ->
                                app.prefsStore.update { it.copy(progressBarPreset = prog) }
                            },
                            onCustomProgressHex = { hex ->
                                val clean = ThemeCssGenerator.sanitizeHex(hex)
                                app.prefsStore.update { it.copy(progressBarCustomHex = clean) }
                            },
                            onSelectLogoMode = { mode ->
                                app.prefsStore.update { it.copy(artistLogoMode = mode) }
                            },
                            onToggleBackgroundPlayback = { enabled ->
                                app.prefsStore.update { it.copy(backgroundPlayback = enabled) }
                                if (enabled) {
                                    HorizonPlaybackService.start(this@MainActivity)
                                } else {
                                    HorizonPlaybackService.stop(this@MainActivity)
                                }
                            },
                            onToggleAutoDismiss = { enabled ->
                                app.prefsStore.update { it.copy(autoDismissStillListening = enabled) }
                            },
                            onToggleMobileAppLayout = { enabled ->
                                app.prefsStore.update { it.copy(mobileAppLayout = enabled) }
                            },
                            onToggleAutoCheckUpdates = { enabled ->
                                app.prefsStore.update { it.copy(autoCheckUpdates = enabled) }
                            },
                            onOpenGitHub = {
                                try {
                                    startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://github.com/darkside281/HorizonYTMusic-Android"),
                                        )
                                    )
                                } catch (_: Throwable) {
                                }
                            },
                            onToggleEq = { enabled ->
                                app.prefsStore.update { it.copy(eqEnabled = enabled) }
                            },
                            onSelectEqPreset = { preset ->
                                app.prefsStore.update {
                                    it.copy(
                                        eqEnabled = true,
                                        eqPreset = preset,
                                        eqBandGainsDb = if (preset == EqPreset.CUSTOM) it.eqBandGainsDb else preset.gainsDb,
                                    )
                                }
                            },
                            onChangeEqBand = { idx, gainDb ->
                                app.prefsStore.update { cur ->
                                    val nextBands = cur.eqBandGainsDb.toMutableList()
                                    if (idx in nextBands.indices) nextBands[idx] = gainDb
                                    cur.copy(eqPreset = EqPreset.CUSTOM, eqBandGainsDb = nextBands)
                                }
                            },
                            onExportStats = {
                                val fileName = "horizon-yt-music-stats-${LocalDate.now()}.json"
                                exportStatsLauncher.launch(fileName)
                            },
                            onMergeStats = {
                                pendingStatsImportMode = "merge"
                                importStatsLauncher.launch(arrayOf("application/json", "*/*"))
                            },
                            onReplaceStats = {
                                pendingStatsImportMode = "replace"
                                importStatsLauncher.launch(arrayOf("application/json", "*/*"))
                            },
                            onResetStats = {
                                app.statsRepository.resetStats()
                                Toast.makeText(this@MainActivity, "Listening stats cleared", Toast.LENGTH_SHORT).show()
                            },
                            onToggleConnect = { enabled ->
                                app.prefsStore.update { it.copy(connectEnabled = enabled) }
                                if (enabled) app.connectManager.start() else app.connectManager.stop()
                            },
                            onRegeneratePin = {
                                val nextPin = app.prefsStore.regeneratePin()
                                Toast.makeText(this@MainActivity, "New Horizon Connect PIN: $nextPin", Toast.LENGTH_SHORT).show()
                            },
                            onPairPeer = { peer, pin ->
                                uiScope.launch {
                                    app.connectManager.pairPeer(peer, pin)
                                        .onSuccess {
                                            Toast.makeText(this@MainActivity, "Paired with ${peer.deviceName}!", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure { err ->
                                            Toast.makeText(this@MainActivity, err.message ?: "Pairing failed", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                            onUnpairPeer = { deviceId ->
                                app.connectManager.unpairPeer(deviceId)
                                Toast.makeText(this@MainActivity, "Device unpaired", Toast.LENGTH_SHORT).show()
                            },
                            onRemoteControl = { peer, action, pos ->
                                uiScope.launch {
                                    app.connectManager.sendRemoteControl(peer, action, pos)
                                        .onFailure { err ->
                                            Toast.makeText(this@MainActivity, err.message ?: "Control failed", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                            onHandoffToPhone = { peer, status ->
                                isStudioOpen = false
                                uiScope.launch {
                                    handoffFromPeerToPhone(peer, status)
                                }
                            },
                            onHandoffToPc = { peer, status ->
                                isStudioOpen = false
                                uiScope.launch {
                                    handoffFromPhoneToPeer(peer, status)
                                }
                            },
                            onSyncPeerStats = { peer ->
                                uiScope.launch {
                                    app.connectManager.syncStatsWithPeer(peer)
                                        .onSuccess { msg ->
                                            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure { err ->
                                            Toast.makeText(this@MainActivity, err.message ?: "Sync failed", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                        )
                    }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createConfiguredWebView(context: android.content.Context, initialUrl: String): BackgroundWebView {
        val app = HorizonApp.instance
        return BackgroundWebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(AndroidColor.parseColor("#0F172A"))
            isFocusable = true
            isFocusableInTouchMode = true
            keepAliveInBackground = app.prefsStore.settings.value.backgroundPlayback

            setOnTouchListener { v, event ->
                if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_UP) {
                    if (!v.hasFocus()) {
                        v.requestFocus(View.FOCUS_DOWN)
                    }
                }
                false
            }

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                mediaPlaybackRequiresUserGesture = false
                userAgentString = HorizonInjector.MOBILE_CHROME_USER_AGENT
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                allowContentAccess = true
                setSupportMultipleWindows(false)
                javaScriptCanOpenWindowsAutomatically = true
                useWideViewPort = true
                loadWithOverviewMode = true
            }

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            addJavascriptInterface(
                HorizonJsBridge(
                    onPlaybackUpdate = { info ->
                        app.playbackController.updatePlaybackInfo(info)
                    },
                    onListeningTick = { info ->
                        app.statsRepository.recordListeningTick(info)
                    },
                    onOpenStudio = {
                        runOnUiThread { isStudioOpen = true }
                    },
                ),
                "HorizonBridge",
            )

            webChromeClient = object : WebChromeClient() {
                override fun onPermissionRequest(request: PermissionRequest?) {
                    val req = request ?: return
                    val originHost = req.origin?.host?.lowercase().orEmpty()
                    val isTrustedMusicOrigin = originHost.endsWith("youtube.com") ||
                        originHost.endsWith("google.com")
                    val protectedMedia = req.resources.filter {
                        it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                    }.toTypedArray()
                    if (isTrustedMusicOrigin && protectedMedia.isNotEmpty()) {
                        req.grant(protectedMedia)
                    } else {
                        req.deny()
                    }
                }
            }

            webViewClient = object : WebViewClient() {
                private var inSignInFlow = false

                private fun hasYouTubeAuthCookie(): Boolean {
                    val cookies = CookieManager.getInstance().getCookie("https://music.youtube.com").orEmpty()
                    return cookies.contains("SAPISID=") ||
                        cookies.contains("__Secure-3PAPISID=") ||
                        cookies.contains("LOGIN_INFO=")
                }

                private fun isAllowedAuthOrMusicHost(host: String): Boolean {
                    return host.endsWith("youtube.com") ||
                        host.endsWith("youtu.be") ||
                        host.endsWith("googleusercontent.com") ||
                        host.endsWith("gstatic.com") ||
                        host.endsWith("googleapis.com") ||
                        host == "google.com" ||
                        host.endsWith(".google.com") ||
                        host.matches(Regex("""^(?:[a-z0-9-]+\.)*google\.[a-z]{2,3}(?:\.[a-z]{2})?$"""))
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val uri = request?.url ?: return false
                    val scheme = uri.scheme?.lowercase().orEmpty()
                    val host = uri.host?.lowercase().orEmpty()

                    // Handle Android intent:// or vnd.youtube:// deep links triggered during sign-in
                    // instead of letting WebView throw ERR_UNKNOWN_URL_SCHEME
                    if (scheme != "http" && scheme != "https") {
                        CookieManager.getInstance().flush()
                        if (scheme == "intent") {
                            try {
                                val parsed = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                                val fallback = parsed.getStringExtra("browser_fallback_url")
                                if (!fallback.isNullOrBlank() && fallback.startsWith("https://")) {
                                    view?.loadUrl(fallback)
                                    return true
                                }
                            } catch (_: Throwable) {
                            }
                        }
                        if (host.endsWith("youtube.com") || uri.toString().contains("youtube", ignoreCase = true)) {
                            inSignInFlow = false
                            view?.loadUrl("https://music.youtube.com")
                            return true
                        }
                        try {
                            startActivity(Intent(Intent.ACTION_VIEW, uri))
                        } catch (_: Throwable) {
                        }
                        return true
                    }

                    if (host.startsWith("accounts.google.") || host == "accounts.youtube.com") {
                        inSignInFlow = true
                    }

                    if (isAllowedAuthOrMusicHost(host)) {
                        return false
                    }

                    // Open unrelated external links in default browser
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                    } catch (_: Throwable) {
                    }
                    return true
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    super.onReceivedError(view, request, error)
                    if (request?.isForMainFrame != true) return
                    val failedUrl = request.url?.toString().orEmpty()
                    val host = request.url?.host?.lowercase().orEmpty()
                    val isAuthOrYoutube = host.endsWith("youtube.com") || host.startsWith("accounts.google.")
                    if (isAuthOrYoutube && (inSignInFlow || hasYouTubeAuthCookie())) {
                        CookieManager.getInstance().flush()
                        inSignInFlow = false
                        if (!failedUrl.startsWith("https://music.youtube.com")) {
                            view?.post { view.loadUrl("https://music.youtube.com") }
                        }
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    CookieManager.getInstance().flush()
                    if (url != null) currentPageUrl = url

                    val uri = url?.let { Uri.parse(it) }
                    val host = uri?.host?.lowercase().orEmpty()
                    val path = uri?.path.orEmpty()

                    // If Google Sign-In bounced onto www.youtube.com or m.youtube.com instead of music.youtube.com,
                    // seamlessly return to Horizon YT Music with the fresh session cookies
                    if (inSignInFlow && (host == "www.youtube.com" || host == "m.youtube.com") &&
                        (path == "/" || path.isEmpty() || path.startsWith("/signin") || hasYouTubeAuthCookie())
                    ) {
                        inSignInFlow = false
                        view?.post { view.loadUrl("https://music.youtube.com") }
                        return
                    }

                    if (view != null && host == "music.youtube.com") {
                        inSignInFlow = false
                        applyThemeAndBridge(
                            view,
                            app.prefsStore.settings.value,
                            app.playbackController.albumColorRgb.value,
                        )
                        val handoffTitle = pendingHandoffTitle
                        if (handoffTitle != null && url?.contains("/search") == true) {
                            val resumeAt = pendingHandoffResumeSec
                            pendingHandoffTitle = null
                            pendingHandoffResumeSec = 0.0
                            HorizonInjector.triggerHandoffAutoPlay(view, handoffTitle, resumeAt)
                        }
                    }
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    super.doUpdateVisitedHistory(view, url, isReload)
                    if (url != null) currentPageUrl = url
                    if (view != null && url?.contains("music.youtube.com") == true) {
                        applyThemeAndBridge(
                            view,
                            app.prefsStore.settings.value,
                            app.playbackController.albumColorRgb.value,
                        )
                    }
                }
            }

            loadUrl(initialUrl)
        }
    }

    private suspend fun handoffFromPeerToPhone(
        peer: com.horizon.ytmusic.connect.DiscoveredPeer,
        status: com.horizon.ytmusic.connect.RemoteNowPlaying,
    ) {
        if (status.title.isBlank()) return
        val app = HorizonApp.instance

        // 1. Pause the remote PC if it's currently playing
        if (status.playing) {
            app.connectManager.sendRemoteControl(peer, "PlayPause", null)
        }

        // 2. Navigate this phone's WebView to the track and resume at the exact timestamp
        val query = "${status.title} ${status.artist}".trim()
        val encoded = URLEncoder.encode(query, "UTF-8")
        pendingHandoffTitle = status.title
        pendingHandoffResumeSec = status.position

        val mins = (status.position.toInt().coerceAtLeast(0)) / 60
        val secs = (status.position.toInt().coerceAtLeast(0)) % 60
        Toast.makeText(
            this,
            "Continuing \"${status.title}\" here at %d:%02d".format(mins, secs),
            Toast.LENGTH_SHORT,
        ).show()

        webView?.post {
            webView?.loadUrl("https://music.youtube.com/search?q=$encoded")
        }
    }

    private suspend fun handoffFromPhoneToPeer(
        peer: com.horizon.ytmusic.connect.DiscoveredPeer,
        remoteStatus: com.horizon.ytmusic.connect.RemoteNowPlaying,
    ) {
        val app = HorizonApp.instance
        val phoneInfo = app.playbackController.playbackInfo.value

        // 1. Pause playback on this phone
        if (phoneInfo.isPlaying) {
            app.playbackController.pause()
        }

        // 2. If phone has a valid playback position, sync the PC's timestamp before resuming
        val syncPos = if (phoneInfo.positionSec > 1.0) phoneInfo.positionSec else remoteStatus.position
        if (syncPos > 1.0) {
            app.connectManager.sendRemoteControl(peer, "Seek", syncPos)
        }

        // 3. Resume playback on the PC if it's currently paused
        if (!remoteStatus.playing) {
            app.connectManager.sendRemoteControl(peer, "PlayPause", null)
        }

        val mins = (syncPos.toInt().coerceAtLeast(0)) / 60
        val secs = (syncPos.toInt().coerceAtLeast(0)) % 60
        Toast.makeText(
            this,
            "Continuing on ${peer.deviceName} at %d:%02d".format(mins, secs),
            Toast.LENGTH_SHORT,
        ).show()
    }

    private fun applyThemeAndBridge(
        wv: WebView,
        settings: com.horizon.ytmusic.data.HorizonSettings,
        albumRgb: Triple<Int, Int, Int>,
    ) {
        HorizonInjector.injectBridgeScript(
            wv,
            settings.autoDismissStillListening,
            settings.mobileAppLayout,
        )
        val themeCss = ThemeCssGenerator.buildThemeCss(settings.themePreset, albumRgb)
        val mobileCss = ThemeCssGenerator.buildMobileAppLayoutCss(settings.mobileAppLayout)
        val progSpec = ThemeCssGenerator.resolveProgressBarColors(
            progressPreset = settings.progressBarPreset,
            customHex = settings.progressBarCustomHex,
            themePreset = settings.themePreset,
            albumRgb = albumRgb,
        )
        val progCss = ThemeCssGenerator.buildProgressBarCss(
            progressPreset = settings.progressBarPreset,
            customHex = settings.progressBarCustomHex,
            themePreset = settings.themePreset,
            albumRgb = albumRgb,
        )
        HorizonInjector.injectCss(wv, "horizon-theme-css", themeCss)
        HorizonInjector.injectCss(wv, "horizon-mobile-layout-css", mobileCss)
        HorizonInjector.injectCss(wv, "horizon-progress-css", progCss)
        HorizonInjector.applyProgressBarJs(wv, progSpec.bg, progSpec.knob, progSpec.stops)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val url = intent.dataString
        if (url != null && url.startsWith("https://music.youtube.com")) {
            webView?.loadUrl(url)
        }
    }

    override fun onStart() {
        super.onStart()
        val app = HorizonApp.instance
        if (app.prefsStore.settings.value.connectEnabled) {
            app.connectManager.start()
        }
        webView?.let { wv ->
            wv.onResume()
            wv.resumeTimers()
            HorizonInjector.setRuntimeFlags(wv, foreground = true, studioOpen = isStudioOpen)
        }
    }

    override fun onStop() {
        super.onStop()
        val app = HorizonApp.instance
        // Release MulticastLock + stop UDP/HTTP LAN timers whenever app is backgrounded
        app.connectManager.stop()
        HorizonInjector.setRuntimeFlags(webView, foreground = false, studioOpen = false)

        val isActivelyPlaying = app.playbackController.playbackInfo.value.isPlaying
        val allowBgAudio = app.prefsStore.settings.value.backgroundPlayback
        if (!isActivelyPlaying || !allowBgAudio) {
            // Pause Chromium renderer & timers completely when idle so Android Doze sleeps cleanly
            webView?.keepAliveInBackground = false
            webView?.onPause()
            webView?.pauseTimers()
            HorizonPlaybackService.stop(this)
        } else {
            webView?.keepAliveInBackground = true
            HorizonPlaybackService.start(this)
        }
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    override fun onResume() {
        super.onResume()
        webView?.onResume()
        webView?.resumeTimers()
    }

    override fun onDestroy() {
        CookieManager.getInstance().flush()
        if (isFinishing) {
            HorizonApp.instance.playbackController.attachWebView(null)
            HorizonApp.instance.equalizer.release()
            HorizonPlaybackService.stop(this)
            webView?.destroy()
            webView = null
        }
        super.onDestroy()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

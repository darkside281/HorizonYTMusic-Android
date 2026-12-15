package com.horizon.ytmusic.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Merge
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.horizon.ytmusic.BuildConfig
import com.horizon.ytmusic.connect.DiscoveredPeer
import com.horizon.ytmusic.connect.RemoteNowPlaying
import com.horizon.ytmusic.data.ArtistLogoMode
import com.horizon.ytmusic.data.EqPreset
import com.horizon.ytmusic.data.HorizonSettings
import com.horizon.ytmusic.data.ListeningStats
import com.horizon.ytmusic.data.LyricsResult
import com.horizon.ytmusic.data.PlaybackInfo
import com.horizon.ytmusic.data.ProgressBarPreset
import com.horizon.ytmusic.data.ThemePreset
import com.horizon.ytmusic.data.UpdateState
import com.horizon.ytmusic.ui.theme.AuroraSky
import com.horizon.ytmusic.ui.theme.AuroraTeal
import com.horizon.ytmusic.ui.theme.AuroraViolet
import com.horizon.ytmusic.ui.theme.HorizonBorder
import com.horizon.ytmusic.ui.theme.HorizonCard
import com.horizon.ytmusic.ui.theme.HorizonIndigo
import com.horizon.ytmusic.ui.theme.HorizonNight
import com.horizon.ytmusic.ui.theme.HorizonSlate
import com.horizon.ytmusic.ui.theme.HorizonTealDeep
import com.horizon.ytmusic.ui.theme.TextMuted
import com.horizon.ytmusic.ui.theme.TextPrimary
import kotlinx.coroutines.delay

private enum class StudioTab(val label: String, val icon: ImageVector) {
    LYRICS("Lyrics", Icons.Rounded.Lyrics),
    CONNECT("Connect", Icons.Rounded.Devices),
    THEMES("Themes", Icons.Rounded.Palette),
    AUDIO("EQ", Icons.Rounded.Equalizer),
    WRAPPED("Wrapped", Icons.Rounded.BarChart),
    ABOUT("About", Icons.Rounded.Info),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HorizonStudioSheet(
    playbackInfo: PlaybackInfo,
    remotePeer: DiscoveredPeer?,
    remoteStatus: RemoteNowPlaying?,
    lyricsUseRemote: Boolean,
    settings: HorizonSettings,
    lyrics: LyricsResult,
    artistLogoUrl: String?,
    stats: ListeningStats,
    syncedPeerCount: Int,
    eqAvailable: Boolean,
    eqBandLabels: List<String>,
    connectLocalIp: String,
    connectPort: Int,
    discoveredPeers: List<DiscoveredPeer>,
    peerStatuses: Map<String, RemoteNowPlaying>,
    updateState: UpdateState,
    onDismiss: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onDownloadAndInstallUpdate: () -> Unit,
    onSelectLyricsSource: (Boolean) -> Unit,
    onSeekTo: (Double) -> Unit,
    onRefreshLyrics: () -> Unit,
    onSelectTheme: (ThemePreset) -> Unit,
    onSelectProgressBar: (ProgressBarPreset) -> Unit,
    onCustomProgressHex: (String) -> Unit,
    onSelectLogoMode: (ArtistLogoMode) -> Unit,
    onToggleBackgroundPlayback: (Boolean) -> Unit,
    onToggleAutoDismiss: (Boolean) -> Unit,
    onToggleMobileAppLayout: (Boolean) -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onOpenGitHub: () -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onSelectEqPreset: (EqPreset) -> Unit,
    onChangeEqBand: (Int, Float) -> Unit,
    onExportStats: () -> Unit,
    onMergeStats: () -> Unit,
    onReplaceStats: () -> Unit,
    onResetStats: () -> Unit,
    onToggleConnect: (Boolean) -> Unit,
    onRegeneratePin: () -> Unit,
    onPairPeer: (DiscoveredPeer, String) -> Unit,
    onUnpairPeer: (String) -> Unit,
    onRemoteControl: (DiscoveredPeer, String, Double?) -> Unit,
    onHandoffToPhone: (DiscoveredPeer, RemoteNowPlaying) -> Unit,
    onHandoffToPc: (DiscoveredPeer, RemoteNowPlaying) -> Unit,
    onSyncPeerStats: (DiscoveredPeer) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HorizonNight,
        contentColor = TextPrimary,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .background(
                    Brush.verticalGradient(
                        listOf(HorizonIndigo.copy(alpha = 0.85f), HorizonNight, HorizonTealDeep.copy(alpha = 0.45f))
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(AuroraTeal, AuroraSky, AuroraViolet)))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Horizon Studio",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} · Android Companion",
                            fontSize = 11.sp,
                            color = TextMuted,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (updateState.hasUpdate && updateState.downloadUrl.isNotBlank()) {
                        Surface(
                            onClick = onDownloadAndInstallUpdate,
                            shape = RoundedCornerShape(999.dp),
                            color = AuroraTeal.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, AuroraTeal),
                        ) {
                            Text(
                                text = if (updateState.downloading) {
                                    "${(updateState.downloadProgress * 100).toInt()}%"
                                } else {
                                    "Update v${updateState.latestVersion}"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AuroraTeal,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextPrimary)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Scrollable Tab bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x55000000))
                    .border(1.dp, HorizonBorder, RoundedCornerShape(14.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                StudioTab.entries.forEachIndexed { index, tab ->
                    val active = selectedTab == index
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (active) {
                                    Brush.horizontalGradient(listOf(AuroraTeal, AuroraSky))
                                } else {
                                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                }
                            )
                            .clickable { selectedTab = index }
                            .padding(horizontal = 11.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (active) HorizonNight else TextMuted,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = tab.label,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) HorizonNight else TextMuted,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Content
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (StudioTab.entries[selectedTab]) {
                    StudioTab.LYRICS -> LyricsTabContent(
                        playbackInfo = playbackInfo,
                        remotePeer = remotePeer,
                        remoteStatus = remoteStatus,
                        useRemote = lyricsUseRemote,
                        lyrics = lyrics,
                        artistLogoUrl = artistLogoUrl,
                        logoMode = settings.artistLogoMode,
                        onSelectSource = onSelectLyricsSource,
                        onSelectLogoMode = onSelectLogoMode,
                        onSeekTo = onSeekTo,
                        onRefresh = onRefreshLyrics,
                    )
                    StudioTab.CONNECT -> ConnectTabContent(
                        settings = settings,
                        localIp = connectLocalIp,
                        serverPort = connectPort,
                        peers = discoveredPeers,
                        peerStatuses = peerStatuses,
                        onToggleConnect = onToggleConnect,
                        onRegeneratePin = onRegeneratePin,
                        onPairPeer = onPairPeer,
                        onUnpairPeer = onUnpairPeer,
                        onRemoteControl = onRemoteControl,
                        onHandoffToPhone = onHandoffToPhone,
                        onHandoffToPc = onHandoffToPc,
                        onSyncPeerStats = onSyncPeerStats,
                    )
                    StudioTab.THEMES -> ThemesTabContent(
                        settings = settings,
                        onSelectTheme = onSelectTheme,
                        onSelectProgressBar = onSelectProgressBar,
                        onCustomProgressHex = onCustomProgressHex,
                        onToggleBackgroundPlayback = onToggleBackgroundPlayback,
                        onToggleAutoDismiss = onToggleAutoDismiss,
                        onToggleMobileAppLayout = onToggleMobileAppLayout,
                    )
                    StudioTab.AUDIO -> EqualizerTabContent(
                        settings = settings,
                        eqAvailable = eqAvailable,
                        bandLabels = eqBandLabels,
                        onToggleEq = onToggleEq,
                        onSelectPreset = onSelectEqPreset,
                        onChangeBand = onChangeEqBand,
                    )
                    StudioTab.WRAPPED -> WrappedTabContent(
                        stats = stats,
                        syncedPeerCount = syncedPeerCount,
                        onExport = onExportStats,
                        onMerge = onMergeStats,
                        onReplace = onReplaceStats,
                        onReset = onResetStats,
                    )
                    StudioTab.ABOUT -> AboutTabContent(
                        settings = settings,
                        updateState = updateState,
                        onToggleAutoCheckUpdates = onToggleAutoCheckUpdates,
                        onCheckForUpdate = onCheckForUpdate,
                        onDownloadAndInstallUpdate = onDownloadAndInstallUpdate,
                        onOpenGitHub = onOpenGitHub,
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricsTabContent(
    playbackInfo: PlaybackInfo,
    remotePeer: DiscoveredPeer?,
    remoteStatus: RemoteNowPlaying?,
    useRemote: Boolean,
    lyrics: LyricsResult,
    artistLogoUrl: String?,
    logoMode: ArtistLogoMode,
    onSelectSource: (Boolean) -> Unit,
    onSelectLogoMode: (ArtistLogoMode) -> Unit,
    onSeekTo: (Double) -> Unit,
    onRefresh: () -> Unit,
) {
    val activeRemote = useRemote && remotePeer != null && remoteStatus != null
    val remoteLivePos = if (remoteStatus != null) rememberInterpolatedPosition(remoteStatus, stepMs = 250L) else 0.0
    val displayInfo = if (activeRemote && remoteStatus != null) {
        PlaybackInfo(
            title = remoteStatus.title,
            artist = remoteStatus.artist,
            artworkUrl = remoteStatus.artUrl,
            isPlaying = remoteStatus.playing,
            positionSec = remoteLivePos,
            durationSec = remoteStatus.duration,
        )
    } else {
        playbackInfo
    }
    var syncOffsetSec by remember(displayInfo.trackKey) { mutableStateOf(0.0) }

    Column(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
        // Lyrics source switcher (This Phone vs Connected PC)
        if (remotePeer != null && remoteStatus != null && remoteStatus.title.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = !activeRemote,
                    onClick = { onSelectSource(false) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Smartphone, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = { Text("This Phone", fontSize = 11.5.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AuroraSky.copy(alpha = 0.24f),
                        selectedLabelColor = AuroraTeal,
                        selectedLeadingIconColor = AuroraTeal,
                    ),
                )
                FilterChip(
                    selected = activeRemote,
                    onClick = { onSelectSource(true) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Computer, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = {
                        Text(
                            text = if (remoteStatus.playing) "${remotePeer.deviceName} · Live" else remotePeer.deviceName,
                            fontSize = 11.5.sp,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AuroraTeal.copy(alpha = 0.24f),
                        selectedLabelColor = AuroraTeal,
                        selectedLeadingIconColor = AuroraTeal,
                    ),
                )
            }
        }

        // Now Playing + Stylized Artist Logo Header
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = HorizonCard,
            border = BorderStroke(1.dp, HorizonBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (displayInfo.artworkUrl.isNotBlank()) {
                    AsyncImage(
                        model = displayInfo.artworkUrl,
                        contentDescription = "Album art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayInfo.title.ifBlank { "Nothing playing yet" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    val showLogo = artistLogoUrl != null && logoMode != ArtistLogoMode.TEXT
                    if (showLogo) {
                        AsyncImage(
                            model = artistLogoUrl,
                            contentDescription = displayInfo.cleanArtist,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            modifier = Modifier.height(26.dp).fillMaxWidth(0.75f),
                        )
                        if (logoMode == ArtistLogoMode.LOGO_TEXT) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = displayInfo.cleanArtist,
                                fontSize = 11.sp,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Text(
                            text = displayInfo.cleanArtist.ifBlank { "Start a track in YouTube Music" },
                            fontSize = 13.sp,
                            color = AuroraSky,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh lyrics", tint = AuroraTeal)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Artist logo display mode & sync status row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Band Logo:", fontSize = 11.sp, color = TextMuted, fontWeight = FontWeight.SemiBold)
            ArtistLogoMode.entries.forEach { mode ->
                FilterChip(
                    selected = logoMode == mode,
                    onClick = { onSelectLogoMode(mode) },
                    label = { Text(mode.label, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AuroraSky.copy(alpha = 0.24f),
                        selectedLabelColor = AuroraTeal,
                    ),
                )
            }
        }

        if (lyrics.syncedLines.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = (if (activeRemote && remotePeer != null) "${remotePeer.deviceName.uppercase()} SYNC · " else "LRCLIB SYNCED · ") +
                        formatClock(displayInfo.positionSec),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AuroraTeal,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        onClick = { syncOffsetSec -= 0.5 },
                        shape = RoundedCornerShape(8.dp),
                        color = HorizonCard,
                    ) {
                        Text("-0.5s", fontSize = 11.sp, color = TextPrimary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                    Text(
                        text = String.format("%+.1fs", syncOffsetSec),
                        fontSize = 11.sp,
                        color = TextMuted,
                        modifier = Modifier.clickable { syncOffsetSec = 0.0 }.padding(horizontal = 4.dp),
                    )
                    Surface(
                        onClick = { syncOffsetSec += 0.5 },
                        shape = RoundedCornerShape(8.dp),
                        color = HorizonCard,
                    ) {
                        Text("+0.5s", fontSize = 11.sp, color = TextPrimary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Synced lyrics list
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x44000000))
                .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                displayInfo.title.isBlank() -> {
                    Text(
                        text = "Play any song on your phone or paired PC to load live synced lyrics from LRCLIB and band logos from TheAudioDB.",
                        color = TextMuted,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                }
                lyrics.loading -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = AuroraSky, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Searching LRCLIB...", color = TextMuted, fontSize = 13.sp)
                    }
                }
                lyrics.instrumental -> {
                    Text("Instrumental Track", color = AuroraTeal, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
                lyrics.syncedLines.isNotEmpty() -> {
                    val effectivePos = displayInfo.positionSec + syncOffsetSec
                    val activeIndex = remember(lyrics.syncedLines, effectivePos) {
                        var idx = -1
                        for (i in lyrics.syncedLines.indices) {
                            if (lyrics.syncedLines[i].timeSec <= effectivePos + 0.35) {
                                idx = i
                            } else {
                                break
                            }
                        }
                        idx
                    }
                    val listState = rememberLazyListState()
                    LaunchedEffect(activeIndex) {
                        if (activeIndex >= 0) {
                            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
                        }
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(lyrics.syncedLines) { idx, line ->
                            val isActive = idx == activeIndex
                            val isPast = idx < activeIndex
                            Text(
                                text = line.text,
                                fontSize = if (isActive) 19.sp else 15.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isActive -> AuroraTeal
                                    isPast -> TextMuted.copy(alpha = 0.55f)
                                    else -> TextPrimary.copy(alpha = 0.80f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSeekTo(line.timeSec) }
                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                            )
                        }
                    }
                }
                lyrics.plainLyrics.isNotBlank() -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().fillMaxHeight().verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = lyrics.plainLyrics,
                            color = TextPrimary.copy(alpha = 0.9f),
                            fontSize = 15.sp,
                            lineHeight = 24.sp,
                        )
                    }
                }
                else -> {
                    Text(
                        text = lyrics.error ?: "No lyrics found for this track.",
                        color = TextMuted,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemesTabContent(
    settings: HorizonSettings,
    onSelectTheme: (ThemePreset) -> Unit,
    onSelectProgressBar: (ProgressBarPreset) -> Unit,
    onCustomProgressHex: (String) -> Unit,
    onToggleBackgroundPlayback: (Boolean) -> Unit,
    onToggleAutoDismiss: (Boolean) -> Unit,
    onToggleMobileAppLayout: (Boolean) -> Unit,
) {
    var hexInput by remember(settings.progressBarCustomHex) { mutableStateOf(settings.progressBarCustomHex) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionLabel("THEME PRESETS")

        ThemePreset.entries.forEach { preset ->
            val selected = settings.themePreset == preset
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) AuroraSky.copy(alpha = 0.16f) else HorizonCard,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) AuroraTeal else Color(0x1EFFFFFF),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectTheme(preset) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preset.displayName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = preset.description,
                            fontSize = 11.5.sp,
                            color = TextMuted,
                            lineHeight = 15.sp,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        preset.swatches.forEach { swatch ->
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(1.dp, Color(0x44FFFFFF), CircleShape)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        SectionLabel("PROGRESS BAR COLOR")

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ProgressBarPreset.entries.forEach { p ->
                val selected = settings.progressBarPreset == p
                FilterChip(
                    selected = selected,
                    onClick = { onSelectProgressBar(p) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(p.previewColor)
                        )
                    },
                    label = { Text(p.displayName, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AuroraSky.copy(alpha = 0.22f),
                        selectedLabelColor = TextPrimary,
                    ),
                )
            }
        }

        if (settings.progressBarPreset == ProgressBarPreset.CUSTOM) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { hexInput = it },
                    label = { Text("Custom Hex (e.g. #2DD4BF)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { onCustomProgressHex(hexInput) },
                    colors = ButtonDefaults.buttonColors(containerColor = AuroraSky, contentColor = HorizonNight),
                ) {
                    Text("Apply")
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        SectionLabel("LAYOUT & PLAYBACK")

        SettingToggleRow(
            title = "Mobile App Layout (Speed Dial)",
            subtitle = "3×3 home tile grid, compact ✦ Studio header icon, and native Home / Search / Library bottom bar",
            checked = settings.mobileAppLayout,
            onCheckedChange = onToggleMobileAppLayout,
        )
        SettingToggleRow(
            title = "Background Audio Playback",
            subtitle = "Keep audio running with lock-screen & Bluetooth controls when screen is off",
            checked = settings.backgroundPlayback,
            onCheckedChange = onToggleBackgroundPlayback,
        )
        SettingToggleRow(
            title = "Auto-Dismiss \"Still Listening?\"",
            subtitle = "Automatically confirm idle prompts during long listening sessions",
            checked = settings.autoDismissStillListening,
            onCheckedChange = onToggleAutoDismiss,
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun AboutTabContent(
    settings: HorizonSettings,
    updateState: UpdateState,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onCheckForUpdate: () -> Unit,
    onDownloadAndInstallUpdate: () -> Unit,
    onOpenGitHub: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Brand Hero Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = HorizonCard,
            border = BorderStroke(1.dp, HorizonBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(listOf(HorizonIndigo, HorizonSlate, HorizonTealDeep))
                        )
                        .border(
                            1.dp,
                            Brush.horizontalGradient(listOf(AuroraTeal, AuroraSky, AuroraViolet)),
                            RoundedCornerShape(14.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = AuroraTeal,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Horizon YT Music",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(AuroraSky.copy(alpha = 0.2f))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "v${updateState.currentVersion} · Android Companion",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AuroraTeal,
                        )
                    }
                }
            }
        }

        // About Brief
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = HorizonCard,
            border = BorderStroke(1.dp, Color(0x18FFFFFF)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "A lightweight Android companion to Horizon YT Music for Linux & Windows — featuring Aurora themes, background playback with lock-screen & Bluetooth controls, LRCLIB live synced lyrics, TheAudioDB artist logos, a native 5-band equalizer, 100% local Private Wrapped stats, and zero-cloud Horizon Connect LAN remote control & sync.",
                    fontSize = 12.5.sp,
                    color = TextPrimary.copy(alpha = 0.9f),
                    lineHeight = 18.sp,
                )
                OutlinedButton(
                    onClick = onOpenGitHub,
                    border = BorderStroke(1.dp, HorizonBorder),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text("View on GitHub", fontSize = 12.sp, color = AuroraSky, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        SectionLabel("APP UPDATES")

        // Manual (default) vs Automatic update check mode
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = HorizonCard,
            border = BorderStroke(
                width = 1.dp,
                color = if (updateState.hasUpdate) AuroraTeal else HorizonBorder,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Update Check Mode",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !settings.autoCheckUpdates,
                        onClick = { onToggleAutoCheckUpdates(false) },
                        label = { Text("Manual (Default)", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AuroraSky.copy(alpha = 0.24f),
                            selectedLabelColor = AuroraTeal,
                        ),
                    )
                    FilterChip(
                        selected = settings.autoCheckUpdates,
                        onClick = { onToggleAutoCheckUpdates(true) },
                        label = { Text("Automatic", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AuroraTeal.copy(alpha = 0.24f),
                            selectedLabelColor = AuroraTeal,
                        ),
                    )
                }
                Text(
                    text = if (settings.autoCheckUpdates) {
                        "Automatically checks GitHub Releases on startup and notifies you when a newer APK is ready."
                    } else {
                        "Only checks GitHub Releases when you tap Check for Updates below."
                    },
                    fontSize = 11.sp,
                    color = TextMuted,
                    lineHeight = 15.sp,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = updateState.statusMessage.ifBlank { "Installed: v${updateState.currentVersion}" },
                        fontSize = 11.5.sp,
                        color = if (updateState.hasUpdate) AuroraTeal else TextMuted,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onCheckForUpdate,
                        enabled = !updateState.checking && !updateState.downloading,
                        border = BorderStroke(1.dp, HorizonBorder),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = if (updateState.checking) "Checking..." else "Check for Updates",
                            fontSize = 11.5.sp,
                            color = TextPrimary,
                        )
                    }
                }

                if (updateState.downloading) {
                    LinearProgressIndicator(
                        progress = { updateState.downloadProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)),
                        color = AuroraTeal,
                        trackColor = Color(0x33FFFFFF),
                    )
                }

                if (updateState.hasUpdate && updateState.downloadUrl.isNotBlank()) {
                    Button(
                        onClick = onDownloadAndInstallUpdate,
                        enabled = !updateState.downloading,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = AuroraTeal, contentColor = HorizonNight),
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (updateState.downloading) {
                                "Downloading v${updateState.latestVersion}... ${(updateState.downloadProgress * 100).toInt()}%"
                            } else {
                                "Download & Install v${updateState.latestVersion}"
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun EqualizerTabContent(
    settings: HorizonSettings,
    eqAvailable: Boolean,
    bandLabels: List<String>,
    onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onChangeBand: (Int, Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingToggleRow(
            title = "Native Android Equalizer",
            subtitle = if (eqAvailable) "Shapes system audio output in real time" else "Start playback to initialize audio session",
            checked = settings.eqEnabled,
            onCheckedChange = onToggleEq,
        )

        SectionLabel("PRESETS")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EqPreset.entries.forEach { preset ->
                FilterChip(
                    selected = settings.eqPreset == preset,
                    onClick = { onSelectPreset(preset) },
                    label = { Text(preset.displayName, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AuroraTeal.copy(alpha = 0.24f),
                        selectedLabelColor = AuroraTeal,
                    ),
                )
            }
        }

        SectionLabel("5-BAND EQUALIZER (-12 dB to +12 dB)")
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = HorizonCard,
            border = BorderStroke(1.dp, HorizonBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (i in 0 until 5) {
                    val gain = settings.eqBandGainsDb.getOrElse(i) { 0f }
                    val label = bandLabels.getOrElse(i) { "Band ${i + 1}" }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextMuted,
                            modifier = Modifier.width(52.dp),
                        )
                        Slider(
                            value = gain,
                            onValueChange = { onChangeBand(i, it) },
                            valueRange = -12f..12f,
                            enabled = settings.eqEnabled,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = AuroraTeal,
                                activeTrackColor = AuroraSky,
                                inactiveTrackColor = Color(0x33FFFFFF),
                            ),
                        )
                        Text(
                            text = String.format("%+.1f", gain),
                            fontSize = 11.5.sp,
                            color = if (settings.eqEnabled) AuroraTeal else TextMuted,
                            modifier = Modifier.width(42.dp),
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WrappedTabContent(
    stats: ListeningStats,
    syncedPeerCount: Int,
    onExport: () -> Unit,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
    onReset: () -> Unit,
) {
    var resetArmed by remember { mutableStateOf(false) }
    LaunchedEffect(resetArmed) {
        if (resetArmed) {
            delay(3500)
            resetArmed = false
        }
    }

    val topArtists = remember(stats) {
        stats.artists.values.sortedByDescending { it.seconds }.take(5)
    }
    val topTracks = remember(stats) {
        stats.tracks.values.sortedByDescending { it.seconds }.take(8)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel(
                if (syncedPeerCount > 0) "PRIVATE WRAPPED · ALL DEVICES (${syncedPeerCount + 1})"
                else "PRIVATE WRAPPED (LOCAL ONLY)"
            )
            Text("Since ${stats.since}", fontSize = 11.sp, color = AuroraTeal)
        }

        // Summary cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatCard(
                label = "Time",
                value = formatDurationHours(stats.totalSeconds),
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = "Plays",
                value = stats.totalPlays.toString(),
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = "Tracks",
                value = stats.tracks.size.toString(),
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = "Artists",
                value = stats.artists.size.toString(),
                modifier = Modifier.weight(1f),
            )
        }

        // Multi-PC Sync & Backup (matches Linux & Windows desktop schema)
        SectionLabel("SYNC & MULTI-DEVICE MERGE (.JSON)")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onExport,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = AuroraSky, contentColor = HorizonNight),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Export", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = onMerge,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = AuroraTeal, contentColor = HorizonNight),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Rounded.Merge, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Merge", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onReplace,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, HorizonBorder),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp), tint = TextPrimary)
                Spacer(Modifier.width(4.dp))
                Text("Replace", fontSize = 12.sp, color = TextPrimary)
            }
        }
        Text(
            text = "100% private & stored locally. Uses the exact same JSON schema as Horizon YT Music on Linux & Windows — tap Merge to combine phone + PC listening history.",
            fontSize = 11.sp,
            color = TextMuted,
            lineHeight = 15.sp,
        )

        if (topArtists.isNotEmpty()) {
            SectionLabel("TOP ARTISTS")
            topArtists.forEachIndexed { index, artist ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HorizonCard,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "#${index + 1}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AuroraTeal,
                            modifier = Modifier.width(28.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = artist.name,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${artist.plays} plays · ${formatDurationHours(artist.seconds)}",
                                fontSize = 11.sp,
                                color = TextMuted,
                            )
                        }
                    }
                }
            }
        }

        if (topTracks.isNotEmpty()) {
            SectionLabel("TOP TRACKS")
            topTracks.forEachIndexed { index, track ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HorizonCard,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "#${index + 1}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AuroraSky,
                            modifier = Modifier.width(28.dp),
                        )
                        if (track.artworkUrl.isNotBlank()) {
                            AsyncImage(
                                model = track.artworkUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)),
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${track.artist} · ${track.plays} plays · ${formatDurationHours(track.seconds)}",
                                fontSize = 11.sp,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = {
                if (!resetArmed) {
                    resetArmed = true
                } else {
                    resetArmed = false
                    onReset()
                }
            },
            border = BorderStroke(1.dp, if (resetArmed) Color(0xFFF43F5E) else HorizonBorder),
        ) {
            Text(
                text = if (resetArmed) "Tap again to clear all local stats" else "Reset Listening Stats",
                color = if (resetArmed) Color(0xFFFB7185) else TextMuted,
                fontSize = 12.sp,
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ConnectTabContent(
    settings: HorizonSettings,
    localIp: String,
    serverPort: Int,
    peers: List<DiscoveredPeer>,
    peerStatuses: Map<String, RemoteNowPlaying>,
    onToggleConnect: (Boolean) -> Unit,
    onRegeneratePin: () -> Unit,
    onPairPeer: (DiscoveredPeer, String) -> Unit,
    onUnpairPeer: (String) -> Unit,
    onRemoteControl: (DiscoveredPeer, String, Double?) -> Unit,
    onHandoffToPhone: (DiscoveredPeer, RemoteNowPlaying) -> Unit,
    onHandoffToPc: (DiscoveredPeer, RemoteNowPlaying) -> Unit,
    onSyncPeerStats: (DiscoveredPeer) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingToggleRow(
            title = "Horizon Connect (Wi-Fi LAN)",
            subtitle = "Zero-cloud discovery, remote control & idempotent stats sync with Linux/Windows PCs",
            checked = settings.connectEnabled,
            onCheckedChange = onToggleConnect,
        )

        // This Phone's Pairing Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = HorizonCard,
            border = BorderStroke(1.dp, HorizonBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = settings.deviceName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (settings.connectEnabled) {
                            val host = localIp.ifBlank { "Wi-Fi" }
                            "Listening on $host:$serverPort · UDP 45871"
                        } else {
                            "Horizon Connect is paused"
                        },
                        fontSize = 11.sp,
                        color = TextMuted,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text("THIS PHONE PIN", fontSize = 9.5.sp, color = TextMuted, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(AuroraSky.copy(alpha = 0.2f))
                                .border(1.dp, AuroraTeal.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = settings.connectPin.toCharArray().joinToString(" "),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AuroraTeal,
                            )
                        }
                        IconButton(onClick = onRegeneratePin, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "New PIN", tint = TextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        SectionLabel("DISCOVERED HORIZON DEVICES (${peers.size})")

        if (!settings.connectEnabled) {
            Text(
                text = "Turn on Horizon Connect above to discover Horizon YT Music on your Wi-Fi network.",
                fontSize = 12.5.sp,
                color = TextMuted,
            )
        } else if (peers.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = HorizonCard,
                border = BorderStroke(1.dp, Color(0x18FFFFFF)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        color = AuroraSky,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "Scanning local Wi-Fi (UDP 45871)...",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Open Horizon YT Music on your Linux or Windows PC on the same Wi-Fi network.",
                            fontSize = 11.sp,
                            color = TextMuted,
                        )
                    }
                }
            }
        } else {
            peers.forEach { peer ->
                val isPaired = settings.pairedPins.containsKey(peer.deviceId)
                val remoteStatus = peerStatuses[peer.deviceId]
                var pinInput by remember(peer.deviceId) { mutableStateOf("") }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isPaired) AuroraSky.copy(alpha = 0.12f) else HorizonCard,
                    border = BorderStroke(
                        width = if (isPaired) 1.5.dp else 1.dp,
                        color = if (isPaired) AuroraTeal else HorizonBorder,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = peer.deviceName,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(AuroraViolet.copy(alpha = 0.25f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = peer.platform.uppercase(),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AuroraSky,
                                        )
                                    }
                                }
                                Text(
                                    text = "${peer.ip}:${peer.port}" + if (isPaired) " · Paired" else " · Tap Pair with PC's PIN",
                                    fontSize = 11.sp,
                                    color = if (isPaired) AuroraTeal else TextMuted,
                                )
                            }
                            if (isPaired) {
                                IconButton(onClick = { onUnpairPeer(peer.deviceId) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.LinkOff, contentDescription = "Unpair", tint = TextMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        if (!isPaired) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = pinInput,
                                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                                    label = { Text("4-digit PC PIN", fontSize = 12.sp) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = { onPairPeer(peer, pinInput) },
                                    enabled = pinInput.length == 4,
                                    colors = ButtonDefaults.buttonColors(containerColor = AuroraTeal, contentColor = HorizonNight),
                                ) {
                                    Text("Pair", fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            // Live Now Playing of Paired PC
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x44000000),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (!remoteStatus?.artUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = remoteStatus?.artUrl,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                                            )
                                            Spacer(Modifier.width(10.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = remoteStatus?.title?.ifBlank { "Idle on ${peer.deviceName}" }
                                                    ?: "Fetching status...",
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = remoteStatus?.artist?.ifBlank { "Ready for remote control" }
                                                    ?: "",
                                                fontSize = 11.5.sp,
                                                color = TextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    if (remoteStatus != null && remoteStatus.duration > 0.0) {
                                        val livePos = rememberInterpolatedPosition(remoteStatus)
                                        var draggingPos by remember(peer.deviceId) { mutableStateOf<Float?>(null) }
                                        val displayPos = draggingPos?.toDouble() ?: livePos
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Slider(
                                                value = displayPos.toFloat().coerceIn(0f, remoteStatus.duration.toFloat()),
                                                onValueChange = { draggingPos = it },
                                                onValueChangeFinished = {
                                                    val target = draggingPos?.toDouble()
                                                    draggingPos = null
                                                    if (target != null) {
                                                        onRemoteControl(peer, "Seek", target)
                                                    }
                                                },
                                                valueRange = 0f..remoteStatus.duration.toFloat().coerceAtLeast(1f),
                                                modifier = Modifier.fillMaxWidth().height(26.dp),
                                                colors = SliderDefaults.colors(
                                                    thumbColor = AuroraTeal,
                                                    activeTrackColor = AuroraSky,
                                                    inactiveTrackColor = Color(0x33FFFFFF),
                                                ),
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(formatClock(displayPos), fontSize = 10.5.sp, color = AuroraTeal)
                                                Text(formatClock(remoteStatus.duration), fontSize = 10.5.sp, color = TextMuted)
                                            }
                                        }
                                    }

                                    // Remote Controls (Prev / Play-Pause / Next) + Sync Stats
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            IconButton(onClick = { onRemoteControl(peer, "Previous", null) }) {
                                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = TextPrimary)
                                            }
                                            IconButton(
                                                onClick = { onRemoteControl(peer, "PlayPause", null) },
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(AuroraSky.copy(alpha = 0.25f)),
                                            ) {
                                                Icon(
                                                    imageVector = if (remoteStatus?.playing == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = "Play/Pause",
                                                    tint = AuroraTeal,
                                                )
                                            }
                                            IconButton(onClick = { onRemoteControl(peer, "Next", null) }) {
                                                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = TextPrimary)
                                            }
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (remoteStatus != null && remoteStatus.title.isNotBlank()) {
                                                if (remoteStatus.playing) {
                                                    OutlinedButton(
                                                        onClick = { onHandoffToPhone(peer, remoteStatus) },
                                                        border = BorderStroke(1.dp, AuroraTeal),
                                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                    ) {
                                                        Icon(Icons.Rounded.Smartphone, contentDescription = null, tint = AuroraTeal, modifier = Modifier.size(15.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Play Here", fontSize = 11.5.sp, color = AuroraTeal, fontWeight = FontWeight.SemiBold)
                                                    }
                                                } else {
                                                    OutlinedButton(
                                                        onClick = { onHandoffToPc(peer, remoteStatus) },
                                                        border = BorderStroke(1.dp, AuroraSky),
                                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                    ) {
                                                        Icon(Icons.Rounded.Computer, contentDescription = null, tint = AuroraSky, modifier = Modifier.size(15.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Play on PC", fontSize = 11.5.sp, color = AuroraSky, fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                            Button(
                                                onClick = { onSyncPeerStats(peer) },
                                                colors = ButtonDefaults.buttonColors(containerColor = AuroraSky, contentColor = HorizonNight),
                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            ) {
                                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Sync", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = TextMuted,
    )
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = HorizonCard,
        border = BorderStroke(1.dp, HorizonBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(label, fontSize = 10.5.sp, color = TextMuted)
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = HorizonCard,
        border = BorderStroke(1.dp, Color(0x18FFFFFF)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 11.sp, color = TextMuted, lineHeight = 14.sp)
            }
            Spacer(Modifier.width(10.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = HorizonNight,
                    checkedTrackColor = AuroraTeal,
                ),
            )
        }
    }
}

@Composable
fun rememberInterpolatedPosition(status: RemoteNowPlaying, stepMs: Long = 1000L): Double {
    var displayPos by remember(status.title, status.position, status.playing, status.receivedAtMs) {
        mutableStateOf(status.currentPositionSec())
    }
    LaunchedEffect(status.title, status.position, status.playing, status.receivedAtMs, stepMs) {
        displayPos = status.currentPositionSec()
        while (status.playing && status.duration > 0.0) {
            delay(stepMs)
            displayPos = status.currentPositionSec()
        }
    }
    return displayPos
}

@Composable
fun HorizonRemoteMiniBar(
    peer: DiscoveredPeer,
    status: RemoteNowPlaying,
    phoneIsPlaying: Boolean,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onDismiss: () -> Unit,
    onOpenConnect: () -> Unit,
    onHandoffToPhone: () -> Unit,
    onHandoffToPc: () -> Unit,
    onControl: (String, Double?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val livePos = rememberInterpolatedPosition(status)
    var draggingPos by remember(peer.deviceId, status.title) { mutableStateOf<Float?>(null) }
    val displayPos = draggingPos?.toDouble() ?: livePos

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = HorizonNight.copy(alpha = 0.94f),
        border = BorderStroke(
            width = 1.2.dp,
            brush = Brush.horizontalGradient(listOf(AuroraTeal, AuroraSky, AuroraViolet)),
        ),
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        if (collapsed) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleCollapse() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (status.playing) AuroraTeal else TextMuted)
                    )
                    Text(
                        text = "${peer.deviceName}: ${status.title}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${formatClock(displayPos)}/${formatClock(status.duration)}",
                        fontSize = 11.sp,
                        color = AuroraTeal,
                    )
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = { onControl("PlayPause", null) },
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            imageVector = if (status.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = AuroraSky,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Expand",
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.clickable { onOpenConnect() },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (status.playing) AuroraTeal else TextMuted)
                        )
                        Text(
                            text = if (status.playing) "PLAYING ON ${peer.deviceName.uppercase()}" else "PAUSED ON ${peer.deviceName.uppercase()}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = AuroraTeal,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val showSendToPc = !status.playing || phoneIsPlaying
                        if (showSendToPc && !status.playing) {
                            Surface(
                                onClick = onHandoffToPc,
                                shape = RoundedCornerShape(999.dp),
                                color = AuroraSky.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, AuroraSky.copy(alpha = 0.75f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Computer,
                                        contentDescription = "Continue on PC",
                                        tint = AuroraSky,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "Play on ${peer.deviceName}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AuroraSky,
                                    )
                                }
                            }
                        } else {
                            Surface(
                                onClick = onHandoffToPhone,
                                shape = RoundedCornerShape(999.dp),
                                color = AuroraTeal.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, AuroraTeal.copy(alpha = 0.7f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Smartphone,
                                        contentDescription = "Play on this phone",
                                        tint = AuroraTeal,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "Play Here",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AuroraTeal,
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = onToggleCollapse,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Minimize remote bar",
                                tint = TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hide remote bar",
                                tint = TextMuted,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (status.artUrl.isNotBlank()) {
                        AsyncImage(
                            model = status.artUrl,
                            contentDescription = "PC album art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenConnect() },
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenConnect() },
                    ) {
                        Text(
                            text = status.title,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = status.artist.ifBlank { peer.deviceName },
                            fontSize = 11.5.sp,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onControl("Previous", null) },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = TextPrimary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = { onControl("PlayPause", null) },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(AuroraSky.copy(alpha = 0.24f)),
                        ) {
                            Icon(
                                imageVector = if (status.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = AuroraTeal,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        IconButton(
                            onClick = { onControl("Next", null) },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = TextPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                if (status.duration > 0.0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = formatClock(displayPos),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AuroraTeal,
                        )
                        Slider(
                            value = displayPos.toFloat().coerceIn(0f, status.duration.toFloat()),
                            onValueChange = { draggingPos = it },
                            onValueChangeFinished = {
                                val target = draggingPos?.toDouble()
                                draggingPos = null
                                if (target != null) {
                                    onControl("Seek", target)
                                }
                            },
                            valueRange = 0f..status.duration.toFloat().coerceAtLeast(1f),
                            modifier = Modifier.weight(1f).height(22.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = AuroraTeal,
                                activeTrackColor = AuroraSky,
                                inactiveTrackColor = Color(0x33FFFFFF),
                            ),
                        )
                        Text(
                            text = formatClock(status.duration),
                            fontSize = 10.5.sp,
                            color = TextMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HorizonBottomNavBar(
    currentUrl: String,
    onNavigateHome: () -> Unit,
    onNavigateSearch: () -> Unit,
    onNavigateLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeTab = when {
        currentUrl.contains("/library") -> "library"
        currentUrl.contains("/search") -> "search"
        else -> "home"
    }

    Surface(
        color = Color(0xFF0A0D14),
        border = BorderStroke(0.5.dp, Color(0x1FFFFFFF)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomNavItem(
                icon = Icons.Rounded.Home,
                label = "Home",
                selected = activeTab == "home",
                onClick = onNavigateHome,
                modifier = Modifier.weight(1f),
            )
            BottomNavItem(
                icon = Icons.Rounded.Search,
                label = "Search",
                selected = activeTab == "search",
                onClick = onNavigateSearch,
                modifier = Modifier.weight(1f),
            )
            BottomNavItem(
                icon = Icons.Rounded.LibraryMusic,
                label = "Library",
                selected = activeTab == "library",
                onClick = onNavigateLibrary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) TextPrimary else TextMuted,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) TextPrimary else TextMuted,
        )
    }
}

@Composable
fun HorizonStudioPill(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = HorizonNight.copy(alpha = 0.84f),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(listOf(AuroraTeal, AuroraSky, AuroraViolet)),
        ),
        shadowElevation = 4.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.AutoAwesome,
                contentDescription = "Open Horizon Studio",
                tint = AuroraTeal,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "Studio",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
            )
        }
    }
}

private fun formatClock(seconds: Double): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val mins = total / 60
    val secs = total % 60
    return String.format("%d:%02d", mins, secs)
}

private fun formatDurationHours(totalSeconds: Long): String {
    val hrs = totalSeconds / 3600
    val mins = (totalSeconds % 3600) / 60
    return when {
        hrs > 0 -> "${hrs}h ${mins}m"
        mins > 0 -> "${mins}m"
        else -> "${totalSeconds}s"
    }
}

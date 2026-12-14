package com.horizon.ytmusic.data

import android.content.Context
import com.horizon.ytmusic.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.File
import java.time.Instant
import java.time.LocalDate

@Serializable
data class TrackStat(
    val title: String = "",
    val artist: String = "",
    val plays: Int = 0,
    val seconds: Long = 0,
    val artworkUrl: String = "",
    val lastPlayed: Long = 0L,
)

@Serializable
data class ArtistStat(
    val name: String = "",
    val plays: Int = 0,
    val seconds: Long = 0,
    val artworkUrl: String = "",
    val avatarUrl: String = "",
)

@Serializable
data class ListeningStats(
    val totalSeconds: Long = 0L,
    val totalPlays: Int = 0,
    val since: String = LocalDate.now().toString(),
    val tracks: Map<String, TrackStat> = emptyMap(),
    val artists: Map<String, ArtistStat> = emptyMap(),
)

@Serializable
data class StatsExportEnvelope(
    val app: String = "Horizon YT Music",
    val type: String = "stats",
    val version: String = BuildConfig.VERSION_NAME,
    val exportedAt: String = Instant.now().toString(),
    val stats: ListeningStats,
)

@Serializable
data class PeerStatsBucket(
    val deviceId: String = "",
    val deviceName: String = "",
    val syncedAt: Long = 0L,
    val stats: ListeningStats = ListeningStats(),
)

/**
 * Local "Private Wrapped" listening statistics repository using the exact same JSON schema
 * as Horizon YT Music for Linux & Windows so phone & PC stats can be exported, replaced,
 * merged manually, or synced idempotently over Horizon Connect (local + peers[deviceId]).
 */
class StatsRepository(context: Context) {

    private val statsFile = File(context.filesDir, "horizon_wrapped_stats.json")
    private val peersFile = File(context.filesDir, "horizon_peer_stats.json")
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private val _localStats = MutableStateFlow(loadFromDisk())
    val localStats: StateFlow<ListeningStats> = _localStats.asStateFlow()

    private val _peerBuckets = MutableStateFlow(loadPeersFromDisk())
    val peerBuckets: StateFlow<Map<String, PeerStatsBucket>> = _peerBuckets.asStateFlow()

    private val _stats = MutableStateFlow(computeCombined(_localStats.value, _peerBuckets.value))
    val stats: StateFlow<ListeningStats> = _stats.asStateFlow()

    private var currentKey: String = ""
    private var currentTrackSecs: Int = 0
    private var currentCounted: Boolean = false
    private var dirtyTicks: Int = 0

    private fun loadFromDisk(): ListeningStats {
        return try {
            if (statsFile.exists()) {
                val raw = statsFile.readText()
                parseStatsFromJson(raw)
            } else {
                ListeningStats()
            }
        } catch (_: Throwable) {
            ListeningStats()
        }
    }

    private fun loadPeersFromDisk(): Map<String, PeerStatsBucket> {
        return try {
            if (peersFile.exists()) {
                json.decodeFromString<Map<String, PeerStatsBucket>>(peersFile.readText())
            } else {
                emptyMap()
            }
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    private fun computeCombined(
        local: ListeningStats,
        peers: Map<String, PeerStatsBucket>,
    ): ListeningStats {
        var acc = local
        for (bucket in peers.values) {
            acc = mergeStats(acc, bucket.stats)
        }
        return acc
    }

    @Synchronized
    private fun persist(snapshot: ListeningStats) {
        try {
            statsFile.writeText(json.encodeToString(snapshot))
        } catch (_: Throwable) {
            // Non-fatal I/O error
        }
    }

    @Synchronized
    private fun persistPeers(peers: Map<String, PeerStatsBucket>) {
        try {
            peersFile.writeText(json.encodeToString(peers))
        } catch (_: Throwable) {
            // Non-fatal I/O error
        }
    }

    @Synchronized
    fun upsertPeerBucket(deviceId: String, deviceName: String, remoteStats: ListeningStats) {
        if (deviceId.isBlank()) return
        val bucket = PeerStatsBucket(
            deviceId = deviceId,
            deviceName = deviceName.ifBlank { deviceId },
            syncedAt = System.currentTimeMillis(),
            stats = remoteStats,
        )
        val nextPeers = _peerBuckets.value + (deviceId to bucket)
        _peerBuckets.value = nextPeers
        _stats.value = computeCombined(_localStats.value, nextPeers)
        persistPeers(nextPeers)
    }

    fun getLocalStatsSnapshot(): ListeningStats = _localStats.value

    fun encodeStatsJson(stats: ListeningStats): String = json.encodeToString(stats)

    fun decodeStatsJson(rawJson: String): ListeningStats = parseStatsFromJson(rawJson)

    @Synchronized
    fun recordListeningTick(info: PlaybackInfo) {
        if (!info.isPlaying || info.title.isBlank()) return
        val cleanArtist = info.cleanArtist
        val key = "${info.title}::$cleanArtist"

        if (key != currentKey) {
            if (dirtyTicks > 0) {
                persist(_localStats.value)
                dirtyTicks = 0
            }
            currentKey = key
            currentTrackSecs = 0
            currentCounted = false
        }

        currentTrackSecs += 1
        val cur = _localStats.value
        val now = System.currentTimeMillis()

        val existingTrack = cur.tracks[key] ?: TrackStat(
            title = info.title,
            artist = cleanArtist,
            plays = 0,
            seconds = 0,
            artworkUrl = info.artworkUrl,
            lastPlayed = now,
        )
        val existingArtist = cur.artists[cleanArtist] ?: ArtistStat(
            name = cleanArtist,
            plays = 0,
            seconds = 0,
            artworkUrl = info.artworkUrl,
            avatarUrl = "",
        )

        val shouldCountPlay = !currentCounted && currentTrackSecs >= 10
        if (shouldCountPlay) {
            currentCounted = true
        }

        val updatedTrack = existingTrack.copy(
            seconds = existingTrack.seconds + 1,
            plays = existingTrack.plays + if (shouldCountPlay) 1 else 0,
            lastPlayed = now,
            artworkUrl = info.artworkUrl.ifBlank { existingTrack.artworkUrl },
        )
        val updatedArtist = existingArtist.copy(
            seconds = existingArtist.seconds + 1,
            plays = existingArtist.plays + if (shouldCountPlay) 1 else 0,
            artworkUrl = existingArtist.artworkUrl.ifBlank { info.artworkUrl },
        )

        val next = cur.copy(
            totalSeconds = cur.totalSeconds + 1,
            totalPlays = cur.totalPlays + if (shouldCountPlay) 1 else 0,
            tracks = cur.tracks + (key to updatedTrack),
            artists = cur.artists + (cleanArtist to updatedArtist),
        )
        _localStats.value = next
        _stats.value = computeCombined(next, _peerBuckets.value)

        if (shouldCountPlay) {
            persist(next)
            dirtyTicks = 0
            return
        }

        dirtyTicks += 1
        if (dirtyTicks >= 15) {
            persist(next)
            dirtyTicks = 0
        }
    }

    fun exportJson(): String {
        val envelope = StatsExportEnvelope(
            app = "Horizon YT Music",
            type = "stats",
            version = BuildConfig.VERSION_NAME,
            exportedAt = Instant.now().toString(),
            stats = _stats.value,
        )
        return json.encodeToString(envelope)
    }

    @Synchronized
    fun replaceFromJson(rawJson: String): Result<ListeningStats> = runCatching {
        val incoming = parseStatsFromJson(rawJson)
        _localStats.value = incoming
        _stats.value = computeCombined(incoming, _peerBuckets.value)
        persist(incoming)
        _stats.value
    }

    @Synchronized
    fun mergeFromJson(rawJson: String): Result<ListeningStats> = runCatching {
        val incoming = parseStatsFromJson(rawJson)
        val merged = mergeStats(_localStats.value, incoming)
        _localStats.value = merged
        _stats.value = computeCombined(merged, _peerBuckets.value)
        persist(merged)
        _stats.value
    }

    @Synchronized
    fun resetStats() {
        val fresh = ListeningStats(since = LocalDate.now().toString())
        currentKey = ""
        currentTrackSecs = 0
        currentCounted = false
        dirtyTicks = 0
        _localStats.value = fresh
        _peerBuckets.value = emptyMap()
        _stats.value = fresh
        persist(fresh)
        persistPeers(emptyMap())
    }

    fun parseStatsFromJson(rawJson: String): ListeningStats {
        val root = json.parseToJsonElement(rawJson)
        require(root is JsonObject) { "Not a valid JSON object" }
        val statsNode = root["stats"]
        val targetElement = if (statsNode is JsonObject) statsNode else root
        require(
            targetElement.containsKey("totalSeconds") || targetElement.containsKey("tracks")
        ) { "Not a valid Horizon stats backup" }
        return json.decodeFromJsonElement(targetElement)
    }

    companion object {
        fun mergeStats(base: ListeningStats, incoming: ListeningStats): ListeningStats {
            val earliestSince = when {
                base.since.isNotBlank() && incoming.since.isNotBlank() ->
                    if (base.since < incoming.since) base.since else incoming.since
                base.since.isNotBlank() -> base.since
                incoming.since.isNotBlank() -> incoming.since
                else -> LocalDate.now().toString()
            }

            val mergedTracks = base.tracks.toMutableMap()
            for ((key, tr) in incoming.tracks) {
                val cur = mergedTracks[key]
                mergedTracks[key] = if (cur == null) {
                    tr
                } else {
                    cur.copy(
                        plays = cur.plays + tr.plays,
                        seconds = cur.seconds + tr.seconds,
                        artworkUrl = cur.artworkUrl.ifBlank { tr.artworkUrl },
                        lastPlayed = maxOf(cur.lastPlayed, tr.lastPlayed),
                    )
                }
            }

            val mergedArtists = base.artists.toMutableMap()
            for ((key, ar) in incoming.artists) {
                val cur = mergedArtists[key]
                mergedArtists[key] = if (cur == null) {
                    ar
                } else {
                    cur.copy(
                        plays = cur.plays + ar.plays,
                        seconds = cur.seconds + ar.seconds,
                        artworkUrl = cur.artworkUrl.ifBlank { ar.artworkUrl },
                        avatarUrl = cur.avatarUrl.ifBlank { ar.avatarUrl },
                    )
                }
            }

            return ListeningStats(
                totalSeconds = base.totalSeconds + incoming.totalSeconds,
                totalPlays = base.totalPlays + incoming.totalPlays,
                since = earliestSince,
                tracks = mergedTracks,
                artists = mergedArtists,
            )
        }
    }
}

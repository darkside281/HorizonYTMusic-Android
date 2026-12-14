package com.horizon.ytmusic.connect

import android.content.Context
import android.net.wifi.WifiManager
import android.os.SystemClock
import com.horizon.ytmusic.data.PrefsStore
import com.horizon.ytmusic.data.StatsRepository
import com.horizon.ytmusic.media.PlaybackController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URL

data class DiscoveredPeer(
    val deviceId: String,
    val deviceName: String,
    val platform: String,
    val ip: String,
    val port: Int,
    val lastSeenMs: Long,
)

data class RemoteNowPlaying(
    val title: String = "",
    val artist: String = "",
    val artUrl: String = "",
    val playing: Boolean = false,
    val position: Double = 0.0,
    val duration: Double = 0.0,
    val updatedAt: Double = 0.0,
    val receivedAtMs: Long = SystemClock.elapsedRealtime(),
) {
    /**
     * Real-time playback position compensated for PC snapshot age (`updated_at`)
     * plus monotonic elapsed time since the HTTP response arrived.
     */
    fun currentPositionSec(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Double {
        if (!playing) return position.coerceAtLeast(0.0)
        val elapsedSec = ((nowElapsedMs - receivedAtMs).coerceAtLeast(0L)) / 1000.0
        val projected = position + elapsedSec
        return if (duration > 0.0) projected.coerceIn(0.0, duration) else projected.coerceAtLeast(0.0)
    }
}

/**
 * Horizon Connect (LAN Discovery, Remote Control & Stats Sync Protocol v1).
 * Implements LAN_SYNC_PROTOCOL.md verbatim:
 *  - UDP broadcast discovery on port 45871 (3s beacon, 14s offline expiry)
 *  - Local HTTP JSON server on port 45872 (ephemeral fallback) with X-Horizon-Pin auth
 *  - Endpoints: GET /api/info, GET /api/status, POST /api/control, POST /api/stats/sync
 */
class HorizonConnectManager(
    private val context: Context,
    private val prefsStore: PrefsStore,
    private val playbackController: PlaybackController,
    private val statsRepository: StatsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var serverSocket: ServerSocket? = null
    private var udpListenSocket: DatagramSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    private var httpJob: Job? = null
    private var udpListenJob: Job? = null
    private var udpBroadcastJob: Job? = null
    private var pollJob: Job? = null

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _serverPort = MutableStateFlow(DEFAULT_HTTP_PORT)
    val serverPort: StateFlow<Int> = _serverPort.asStateFlow()

    private val _localIp = MutableStateFlow("")
    val localIp: StateFlow<String> = _localIp.asStateFlow()

    private val _peers = MutableStateFlow<List<DiscoveredPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredPeer>> = _peers.asStateFlow()

    private val _peerStatuses = MutableStateFlow<Map<String, RemoteNowPlaying>>(emptyMap())
    val peerStatuses: StateFlow<Map<String, RemoteNowPlaying>> = _peerStatuses.asStateFlow()

    private val peersMap = LinkedHashMap<String, DiscoveredPeer>()

    @Synchronized
    fun start() {
        if (_isRunning.value) return
        _isRunning.value = true
        _localIp.value = findLocalWifiIpv4()

        acquireMulticastLock()
        startHttpServer()
        startUdpListener()
        startUdpBroadcaster()
        startPairedPeerPoller()
    }

    @Synchronized
    fun stop() {
        if (!_isRunning.value) return
        _isRunning.value = false

        httpJob?.cancel()
        udpListenJob?.cancel()
        udpBroadcastJob?.cancel()
        pollJob?.cancel()

        try {
            serverSocket?.close()
        } catch (_: Throwable) {
        }
        serverSocket = null

        try {
            udpListenSocket?.close()
        } catch (_: Throwable) {
        }
        udpListenSocket = null

        releaseMulticastLock()
        synchronized(peersMap) {
            peersMap.clear()
            _peers.value = emptyList()
        }
    }

    private fun acquireMulticastLock() {
        try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (multicastLock == null && wm != null) {
                multicastLock = wm.createMulticastLock("HorizonConnectMulticastLock").apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        } catch (_: Throwable) {
        }
    }

    private fun releaseMulticastLock() {
        try {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        } catch (_: Throwable) {
        }
    }

    // -------------------------------------------------------------------------
    // 1. Local HTTP JSON Server (Default Port 45872, Ephemeral Fallback)
    // -------------------------------------------------------------------------

    private fun startHttpServer() {
        httpJob = scope.launch {
            val ss = try {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress("0.0.0.0", DEFAULT_HTTP_PORT))
                }
            } catch (_: Throwable) {
                ServerSocket(0).apply { reuseAddress = true }
            }
            serverSocket = ss
            _serverPort.value = ss.localPort

            while (isActive && !ss.isClosed) {
                val client = try {
                    ss.accept()
                } catch (_: Throwable) {
                    break
                }
                launch {
                    handleHttpClient(client)
                }
            }
        }
    }

    private fun handleHttpClient(socket: Socket) {
        socket.use { sock ->
            try {
                sock.soTimeout = 5000
                val input = BufferedInputStream(sock.getInputStream())
                val requestLine = readAsciiLine(input) ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0].uppercase()
                val rawPath = parts[1].substringBefore("?")

                val headers = HashMap<String, String>()
                while (true) {
                    val line = readAsciiLine(input) ?: break
                    if (line.isEmpty()) break
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        val key = line.substring(0, idx).trim().lowercase()
                        val value = line.substring(idx + 1).trim()
                        headers[key] = value
                    }
                }

                if (method == "OPTIONS") {
                    writeHttpResponse(sock, 204, "No Content", "")
                    return
                }

                val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 8 * 1024 * 1024) ?: 0
                val bodyBytes = if (contentLength > 0) readExactBytes(input, contentLength) else ByteArray(0)
                val bodyStr = bodyBytes.toString(Charsets.UTF_8)

                val cfg = prefsStore.settings.value

                // GET /api/info (Unauthenticated)
                if (method == "GET" && rawPath == "/api/info") {
                    val resp = JSONObject().apply {
                        put("ok", true)
                        put("app", APP_ID)
                        put("proto", PROTO_VERSION)
                        put("deviceId", cfg.deviceId)
                        put("deviceName", cfg.deviceName)
                        put("platform", PLATFORM_ANDROID)
                        put("port", _serverPort.value)
                    }
                    writeHttpResponse(sock, 200, "OK", resp.toString())
                    return
                }

                // All other endpoints require X-Horizon-Pin
                val suppliedPin = headers["x-horizon-pin"]?.trim().orEmpty()
                if (suppliedPin != cfg.connectPin) {
                    val err = JSONObject().apply {
                        put("ok", false)
                        put("error", "Unauthorized")
                    }
                    writeHttpResponse(sock, 401, "Unauthorized", err.toString())
                    return
                }

                when {
                    method == "GET" && rawPath == "/api/status" -> {
                        val info = playbackController.playbackInfo.value
                        val nowPlaying = JSONObject().apply {
                            put("title", info.title)
                            put("artist", info.cleanArtist.takeIf { info.title.isNotBlank() } ?: "")
                            put("art_url", info.artworkUrl)
                            put("playing", info.isPlaying)
                            put("position", info.positionSec)
                            put("duration", info.durationSec)
                            put("updated_at", System.currentTimeMillis() / 1000.0)
                        }
                        val resp = JSONObject().apply {
                            put("ok", true)
                            put("deviceId", cfg.deviceId)
                            put("deviceName", cfg.deviceName)
                            put("platform", PLATFORM_ANDROID)
                            put("nowPlaying", nowPlaying)
                        }
                        writeHttpResponse(sock, 200, "OK", resp.toString())
                    }

                    method == "POST" && rawPath == "/api/control" -> {
                        val req = if (bodyStr.isNotBlank()) JSONObject(bodyStr) else JSONObject()
                        val action = req.optString("action", "")
                        when (action) {
                            "PlayPause" -> playbackController.togglePlayPause()
                            "Play" -> playbackController.play()
                            "Pause" -> playbackController.pause()
                            "Next" -> playbackController.next()
                            "Previous" -> playbackController.previous()
                            "Seek" -> {
                                val pos = req.optDouble("position", -1.0)
                                if (pos >= 0.0) playbackController.seekTo(pos)
                            }
                            else -> {
                                writeHttpResponse(
                                    sock,
                                    400,
                                    "Bad Request",
                                    JSONObject().put("ok", false).put("error", "Unknown action").toString(),
                                )
                                return
                            }
                        }
                        writeHttpResponse(sock, 200, "OK", JSONObject().put("ok", true).toString())
                    }

                    method == "POST" && rawPath == "/api/stats/sync" -> {
                        val req = JSONObject(bodyStr)
                        val peerId = req.optString("deviceId", "").trim()
                        val peerName = req.optString("deviceName", "").trim()
                        val statsObj = req.optJSONObject("stats")
                        if (peerId.isNotBlank() && statsObj != null) {
                            val remoteStats = statsRepository.decodeStatsJson(statsObj.toString())
                            statsRepository.upsertPeerBucket(peerId, peerName.ifBlank { peerId }, remoteStats)
                        }

                        val localJson = JSONObject(statsRepository.encodeStatsJson(statsRepository.getLocalStatsSnapshot()))
                        val resp = JSONObject().apply {
                            put("ok", true)
                            put("deviceId", cfg.deviceId)
                            put("deviceName", cfg.deviceName)
                            put("stats", localJson)
                        }
                        writeHttpResponse(sock, 200, "OK", resp.toString())
                    }

                    else -> {
                        writeHttpResponse(
                            sock,
                            404,
                            "Not Found",
                            JSONObject().put("ok", false).put("error", "Not Found").toString(),
                        )
                    }
                }
            } catch (t: Throwable) {
                try {
                    writeHttpResponse(
                        sock,
                        500,
                        "Internal Server Error",
                        JSONObject().put("ok", false).put("error", t.message ?: "Server error").toString(),
                    )
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun readAsciiLine(input: BufferedInputStream): String? {
        val out = ByteArrayOutputStream()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (out.size() == 0) null else out.toString(Charsets.UTF_8.name())
            }
            if (b == '\n'.code) {
                val bytes = out.toByteArray()
                val len = if (prev == '\r'.code && bytes.isNotEmpty()) bytes.size - 1 else bytes.size
                return String(bytes, 0, len, Charsets.UTF_8)
            }
            out.write(b)
            prev = b
        }
    }

    private fun readExactBytes(input: BufferedInputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buf, offset, count - offset)
            if (read == -1) break
            offset += read
        }
        return if (offset == count) buf else buf.copyOf(offset)
    }

    private fun writeHttpResponse(socket: Socket, code: Int, reason: String, jsonBody: String) {
        val bodyBytes = jsonBody.toByteArray(Charsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Headers: Content-Type, X-Horizon-Pin\r\n")
            append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
            append("Connection: close\r\n\r\n")
        }
        val out = socket.getOutputStream()
        out.write(header.toByteArray(Charsets.UTF_8))
        if (bodyBytes.isNotEmpty()) {
            out.write(bodyBytes)
        }
        out.flush()
    }

    // -------------------------------------------------------------------------
    // 2. UDP Auto-Discovery (Port 45871, 3s Broadcast, 14s Offline Timeout)
    // -------------------------------------------------------------------------

    private fun startUdpListener() {
        udpListenJob = scope.launch {
            while (isActive) {
                var sock: DatagramSocket? = null
                try {
                    sock = DatagramSocket(null).apply {
                        reuseAddress = true
                        broadcast = true
                        bind(InetSocketAddress("0.0.0.0", UDP_DISCOVERY_PORT))
                        soTimeout = 2000
                    }
                    udpListenSocket = sock
                    val buffer = ByteArray(4096)
                    val packet = DatagramPacket(buffer, buffer.size)

                    while (isActive && !sock.isClosed) {
                        try {
                            sock.receive(packet)
                            val payload = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                            val ip = packet.address?.hostAddress?.removePrefix("::ffff:").orEmpty()
                            handleBeaconPacket(payload, ip)
                        } catch (_: java.net.SocketTimeoutException) {
                            pruneOfflinePeers()
                        }
                    }
                } catch (_: Throwable) {
                    delay(2500)
                } finally {
                    try {
                        sock?.close()
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }

    private fun handleBeaconPacket(raw: String, senderIp: String) {
        if (senderIp.isBlank()) return
        try {
            val obj = JSONObject(raw)
            if (obj.optString("app") != APP_ID) return
            if (obj.optInt("proto", -1) != PROTO_VERSION) return
            val deviceId = obj.optString("deviceId", "").trim()
            if (deviceId.isBlank() || deviceId == prefsStore.settings.value.deviceId) return
            val port = obj.optInt("port", DEFAULT_HTTP_PORT)
            if (port !in 1..65535) return

            val peer = DiscoveredPeer(
                deviceId = deviceId,
                deviceName = obj.optString("deviceName", deviceId).ifBlank { deviceId },
                platform = obj.optString("platform", "unknown"),
                ip = senderIp,
                port = port,
                lastSeenMs = System.currentTimeMillis(),
            )
            synchronized(peersMap) {
                peersMap[deviceId] = peer
                _peers.value = peersMap.values.sortedBy { it.deviceName.lowercase() }
            }
        } catch (_: Throwable) {
        }
    }

    private fun pruneOfflinePeers() {
        val now = System.currentTimeMillis()
        synchronized(peersMap) {
            val before = peersMap.size
            val iter = peersMap.entries.iterator()
            while (iter.hasNext()) {
                if (now - iter.next().value.lastSeenMs > PEER_OFFLINE_TIMEOUT_MS) {
                    iter.remove()
                }
            }
            if (peersMap.size != before) {
                _peers.value = peersMap.values.sortedBy { it.deviceName.lowercase() }
            }
        }
    }

    private fun startUdpBroadcaster() {
        udpBroadcastJob = scope.launch {
            while (isActive) {
                try {
                    _localIp.value = findLocalWifiIpv4()
                    val cfg = prefsStore.settings.value
                    val beacon = JSONObject().apply {
                        put("app", APP_ID)
                        put("proto", PROTO_VERSION)
                        put("deviceId", cfg.deviceId)
                        put("deviceName", cfg.deviceName)
                        put("platform", PLATFORM_ANDROID)
                        put("port", _serverPort.value)
                    }.toString().toByteArray(Charsets.UTF_8)

                    val targets = LinkedHashSet<InetAddress>().apply {
                        add(InetAddress.getByName("255.255.255.255"))
                        addAll(findBroadcastAddresses())
                    }

                    DatagramSocket().use { sock ->
                        sock.broadcast = true
                        for (addr in targets) {
                            try {
                                val pkt = DatagramPacket(beacon, beacon.size, addr, UDP_DISCOVERY_PORT)
                                sock.send(pkt)
                            } catch (_: Throwable) {
                            }
                        }
                    }
                    pruneOfflinePeers()
                } catch (_: Throwable) {
                }
                delay(UDP_BROADCAST_INTERVAL_MS)
            }
        }
    }

    // -------------------------------------------------------------------------
    // 3. Client Operations: Pair, Live Status Poll, Remote Control & Stats Sync
    // -------------------------------------------------------------------------

    private fun startPairedPeerPoller() {
        pollJob = scope.launch {
            while (isActive) {
                val pairedPins = prefsStore.settings.value.pairedPins
                val onlinePeers = _peers.value
                for (peer in onlinePeers) {
                    val pin = pairedPins[peer.deviceId] ?: continue
                    fetchPeerStatus(peer, pin)
                }
                delay(1000)
            }
        }
    }

    suspend fun pairPeer(peer: DiscoveredPeer, pin: String): Result<RemoteNowPlaying> = withContext(Dispatchers.IO) {
        val cleanPin = pin.trim()
        if (cleanPin.length != 4) {
            return@withContext Result.failure(IllegalArgumentException("Enter a 4-digit PIN"))
        }
        val statusResult = requestPeerStatus(peer, cleanPin)
        statusResult.onSuccess { np ->
            prefsStore.update { cur ->
                cur.copy(pairedPins = cur.pairedPins + (peer.deviceId to cleanPin))
            }
            _peerStatuses.value = _peerStatuses.value + (peer.deviceId to np)
        }
    }

    fun unpairPeer(deviceId: String) {
        prefsStore.update { cur ->
            cur.copy(pairedPins = cur.pairedPins - deviceId)
        }
        _peerStatuses.value = _peerStatuses.value - deviceId
    }

    suspend fun sendRemoteControl(peer: DiscoveredPeer, action: String, position: Double? = null): Result<Unit> =
        withContext(Dispatchers.IO) {
            val pin = prefsStore.settings.value.pairedPins[peer.deviceId]
                ?: return@withContext Result.failure(IllegalStateException("Device not paired"))
            runCatching {
                val payload = JSONObject().apply {
                    put("action", action)
                    if (position != null) put("position", position)
                }.toString()
                val (code, _) = httpRequest(
                    method = "POST",
                    urlStr = "http://${peer.ip}:${peer.port}/api/control",
                    pin = pin,
                    jsonBody = payload,
                )
                if (code == 401) throw SecurityException("PIN rejected (401)")
                if (code !in 200..299) throw IllegalStateException("HTTP $code")
                delay(220)
                fetchPeerStatus(peer, pin)
            }
        }

    suspend fun syncStatsWithPeer(peer: DiscoveredPeer): Result<String> = withContext(Dispatchers.IO) {
        val pin = prefsStore.settings.value.pairedPins[peer.deviceId]
            ?: return@withContext Result.failure(IllegalStateException("Device not paired"))
        runCatching {
            val cfg = prefsStore.settings.value
            val localStatsJson = JSONObject(statsRepository.encodeStatsJson(statsRepository.getLocalStatsSnapshot()))
            val reqBody = JSONObject().apply {
                put("deviceId", cfg.deviceId)
                put("deviceName", cfg.deviceName)
                put("stats", localStatsJson)
            }.toString()

            val (code, body) = httpRequest(
                method = "POST",
                urlStr = "http://${peer.ip}:${peer.port}/api/stats/sync",
                pin = pin,
                jsonBody = reqBody,
            )
            if (code == 401) throw SecurityException("PIN rejected (401)")
            if (code !in 200..299) throw IllegalStateException("Sync failed (HTTP $code)")

            val resp = JSONObject(body)
            val remoteId = resp.optString("deviceId", peer.deviceId).ifBlank { peer.deviceId }
            val remoteName = resp.optString("deviceName", peer.deviceName).ifBlank { peer.deviceName }
            val remoteStatsObj = resp.optJSONObject("stats")
                ?: throw IllegalStateException("Missing stats in peer response")
            val remoteStats = statsRepository.decodeStatsJson(remoteStatsObj.toString())
            statsRepository.upsertPeerBucket(remoteId, remoteName, remoteStats)
            "Synced with $remoteName (${remoteStats.totalPlays} plays)"
        }
    }

    private suspend fun fetchPeerStatus(peer: DiscoveredPeer, pin: String) {
        requestPeerStatus(peer, pin).onSuccess { np ->
            _peerStatuses.value = _peerStatuses.value + (peer.deviceId to np)
        }
    }

    private fun requestPeerStatus(peer: DiscoveredPeer, pin: String): Result<RemoteNowPlaying> = runCatching {
        val (code, body) = httpRequest(
            method = "GET",
            urlStr = "http://${peer.ip}:${peer.port}/api/status",
            pin = pin,
        )
        if (code == 401) throw SecurityException("Wrong PIN (401 Unauthorized)")
        if (code !in 200..299) throw IllegalStateException("HTTP $code")
        val root = JSONObject(body)
        val np = root.optJSONObject("nowPlaying") ?: JSONObject()
        val rawPos = np.optDouble("position", 0.0).coerceAtLeast(0.0)
        val dur = np.optDouble("duration", 0.0).coerceAtLeast(0.0)
        val playing = np.optBoolean("playing", false)
        val updatedAt = np.optDouble("updated_at", 0.0)
        val nowWallSec = System.currentTimeMillis() / 1000.0
        val nowElapsedMs = SystemClock.elapsedRealtime()

        // Compensate for age of PC's now-playing.json snapshot (when clocks are NTP-synced within 15s)
        val ageSec = if (playing && updatedAt > 1_000_000_000.0) {
            val diff = nowWallSec - updatedAt
            if (diff in 0.0..15.0) diff else 0.0
        } else {
            0.0
        }
        val compensatedPos = if (dur > 0.0) (rawPos + ageSec).coerceIn(0.0, dur) else (rawPos + ageSec)

        RemoteNowPlaying(
            title = np.optString("title", ""),
            artist = np.optString("artist", ""),
            artUrl = np.optString("art_url", ""),
            playing = playing,
            position = compensatedPos,
            duration = dur,
            updatedAt = updatedAt,
            receivedAtMs = nowElapsedMs,
        )
    }

    private fun httpRequest(
        method: String,
        urlStr: String,
        pin: String? = null,
        jsonBody: String? = null,
    ): Pair<Int, String> {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 4000
            readTimeout = 5000
            if (!pin.isNullOrBlank()) {
                setRequestProperty("X-Horizon-Pin", pin)
            }
            if (jsonBody != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        return try {
            if (jsonBody != null) {
                conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to body
        } finally {
            conn.disconnect()
        }
    }

    private fun findBroadcastAddresses(): List<InetAddress> {
        val list = mutableListOf<InetAddress>()
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return list
            for (iface in ifaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (ifAddr in iface.interfaceAddresses) {
                    val bc = ifAddr.broadcast
                    if (bc is Inet4Address) list.add(bc)
                }
            }
        } catch (_: Throwable) {
        }
        return list
    }

    private fun findLocalWifiIpv4(): String {
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return ""
            for (iface in ifaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        return addr.hostAddress.orEmpty()
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return ""
    }

    companion object {
        const val APP_ID = "HorizonYTMusic"
        const val PROTO_VERSION = 1
        const val PLATFORM_ANDROID = "android"
        const val UDP_DISCOVERY_PORT = 45871
        const val DEFAULT_HTTP_PORT = 45872
        const val UDP_BROADCAST_INTERVAL_MS = 3_000L
        const val PEER_OFFLINE_TIMEOUT_MS = 14_000L
    }
}

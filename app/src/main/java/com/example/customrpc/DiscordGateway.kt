package com.example.customrpc

import android.util.Log
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

interface GatewayStateListener {
    fun onStateChange(status: ConnectionStatus)
}

class DiscordGateway(
    private val token: String,
    private var currentStatus: String = "online",
    private val listener: GatewayStateListener
) : WebSocketListener() {

    private val client = HttpClient.shared.newBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val assetExecutor = Executors.newSingleThreadExecutor()
    private val externalAssetCache = ConcurrentHashMap<String, String>()

    @Volatile private var webSocket: WebSocket? = null
    @Volatile private var isConnected = false
    @Volatile private var isReady = false
    @Volatile private var heartbeatAckReceived = true
    @Volatile private var heartbeatThread: Thread? = null

    private var heartbeatInterval: Long = 41_250L
    private var sequence: Int? = null
    private var lastHeartbeatTime: Long = 0L

    fun connect() {
        if (isConnected) {
            listener.onStateChange(ConnectionStatus(if (isReady) ConnectionState.READY else ConnectionState.IDENTIFYING))
            return
        }
        isReady = false
        sequence = null
        Log.i(TAG, "Connecting to Discord Gateway")
        val request = Request.Builder()
            .url(GATEWAY_URL)
            .header("User-Agent", HttpClient.BROWSER_USER_AGENT)
            .build()
        webSocket = client.newWebSocket(request, this)
    }

    override fun onOpen(webSocket: WebSocket, response: Response) {
        if (this.webSocket !== webSocket) {
            webSocket.close(1000, "Stale connection")
            webSocket.cancel()
            return
        }
        isConnected = true
        isReady = false
        sequence = null
        Log.i(TAG, "WebSocket opened")
        listener.onStateChange(ConnectionStatus(ConnectionState.OPENING))
    }

    override fun onMessage(webSocket: WebSocket, text: String) {
        if (this.webSocket !== webSocket) return

        try {
            val json = JSONObject(text)
            val op = json.getInt("op")

            if (!json.isNull("s")) {
                sequence = json.getInt("s")
            }

            when (op) {
                10 -> {
                    val data = json.optJSONObject("d")
                    if (data != null) {
                        heartbeatInterval = data.getLong("heartbeat_interval")
                        startHeartbeat()
                        sendIdentify()
                        listener.onStateChange(ConnectionStatus(ConnectionState.IDENTIFYING))
                    } else {
                        Log.e(TAG, "Invalid HELLO payload")
                        listener.onStateChange(ConnectionStatus(ConnectionState.ERROR, errorDetail = "HELLO"))
                        close(1002, "Invalid HELLO")
                    }
                }
                0 -> {
                    if (json.optString("t") == "READY") {
                        isReady = true
                        Log.i(TAG, "Gateway session READY")
                        listener.onStateChange(ConnectionStatus(ConnectionState.READY))
                        scheduleInitialPing()
                    }
                }
                1 -> sendHeartbeat()
                7 -> {
                    Log.w(TAG, "Gateway requested reconnect")
                    listener.onStateChange(ConnectionStatus(ConnectionState.RECONNECTING))
                    close(1012, "Reconnect requested")
                    connect()
                }
                9 -> {
                    isConnected = false
                    isReady = false
                    sequence = null
                    Log.w(TAG, "Session invalidated by Discord (opcode 9); will reconnect cleanly")
                    close(1000, "Session invalidated")
                    listener.onStateChange(ConnectionStatus(ConnectionState.RECONNECTING))
                }
                11 -> {
                    heartbeatAckReceived = true
                    if (!isReady) return
                    val now = System.currentTimeMillis()
                    val latency = (now - lastHeartbeatTime).coerceAtLeast(1L)
                    Log.d(TAG, "Heartbeat ACK: ${latency}ms")
                    listener.onStateChange(
                        ConnectionStatus(
                            state = ConnectionState.CONNECTED_PING,
                            latencyMs = latency,
                            lastHeartbeatAt = now
                        )
                    )
                }
                else -> Log.w(TAG, "Unhandled opcode: $op")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse gateway message", e)
            listener.onStateChange(
                ConnectionStatus(ConnectionState.ERROR, errorDetail = e.message.orEmpty())
            )
            close(1008, "Message parsing error")
        }
    }

    private fun scheduleInitialPing() {
        assetExecutor.execute {
            try {
                Thread.sleep(1_500L)
                if (isConnected && isReady) {
                    heartbeatAckReceived = false
                    sendHeartbeat()
                }
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    }

    private fun startHeartbeat() {
        stopHeartbeat()
        heartbeatAckReceived = true
        heartbeatThread = Thread {
            try {
                while (isConnected && !Thread.currentThread().isInterrupted) {
                    Thread.sleep(heartbeatInterval)
                    if (!isConnected) break
                    if (!heartbeatAckReceived) {
                        Log.e(TAG, "Heartbeat ACK missed")
                        close(1008, "Heartbeat timeout")
                        listener.onStateChange(ConnectionStatus(ConnectionState.HEARTBEAT_TIMEOUT))
                        break
                    }
                    heartbeatAckReceived = false
                    sendHeartbeat()
                }
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    private fun stopHeartbeat() {
        heartbeatThread?.interrupt()
        heartbeatThread = null
    }

    private fun sendHeartbeat() {
        val socket = webSocket
        if (!isConnected || socket == null) return
        lastHeartbeatTime = System.currentTimeMillis()
        val heartbeat = JSONObject().apply {
            put("op", 1)
            put("d", sequence ?: JSONObject.NULL)
        }
        socket.send(heartbeat.toString())
    }

    private fun sendIdentify() {
        val identify = JSONObject().apply {
            put("op", 2)
            put("d", JSONObject().apply {
                put("token", token.trim())
                put("capabilities", 0)
                put("properties", JSONObject().apply {
                    put("os", "Windows")
                    put("browser", "Chrome")
                    put("device", "")
                })
                put("presence", JSONObject().apply {
                    put("status", currentStatus)
                    put("since", if (currentStatus == "idle") System.currentTimeMillis() else JSONObject.NULL)
                    put("activities", JSONArray())
                    put("afk", currentStatus == "idle")
                })
            })
        }
        webSocket?.send(identify.toString())
    }

    fun updatePresence(presence: PresenceData) {
        if (!isConnected || !isReady) {
            return
        }

        val needsExternalResolve = presence.appId.isNotBlank() && (
            isExternalUrl(presence.largeImageKey) || isExternalUrl(presence.smallImageKey)
            )
        if (needsExternalResolve) {
            assetExecutor.execute {
                val resolved = presence.copy(
                    largeImageKey = resolveImageKey(presence.appId, presence.largeImageKey),
                    smallImageKey = resolveImageKey(presence.appId, presence.smallImageKey)
                )
                sendPresencePayload(resolved)
            }
        } else {
            sendPresencePayload(presence)
        }
    }

    private fun isExternalUrl(key: String): Boolean =
        key.startsWith("http://", ignoreCase = true) || key.startsWith("https://", ignoreCase = true)

    private fun resolveImageKey(appId: String, rawKey: String): String {
        val trimmed = rawKey.trim()
        if (!isExternalUrl(trimmed)) return trimmed
        val cacheKey = "$appId|$trimmed"
        externalAssetCache[cacheKey]?.let { return it }

        return runCatching {
            val payload = JSONObject().put("urls", JSONArray().put(trimmed)).toString()
            val request = Request.Builder()
                .url("https://discord.com/api/v9/applications/$appId/external-assets")
                .addHeader("Authorization", token)
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            HttpClient.shared.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "External asset HTTP ${response.code} for $trimmed")
                    return@use ""
                }
                val body = response.body?.string().orEmpty()
                val arr = JSONArray(body)
                val path = arr.optJSONObject(0)?.optString("external_asset_path").orEmpty()
                if (path.isNotBlank()) {
                    val mpKey = if (path.startsWith("mp:")) path else "mp:$path"
                    externalAssetCache[cacheKey] = mpKey
                    mpKey
                } else {
                    ""
                }
            }
        }.onFailure { e ->
            Log.w(TAG, "External asset resolution failed: ${e.message}")
        }.getOrDefault("")
    }

    private fun sendPresencePayload(presence: PresenceData) {
        if (!isConnected || !isReady) return

        val activity = JSONObject().apply {
            val activityName = if (presence.activityType == 4) {
                "Custom Status"
            } else {
                presence.name.ifBlank { "Custom App" }
            }
            put("name", activityName)
            put("type", presence.activityType)

            if (presence.appId.isNotBlank()) put("application_id", presence.appId)
            if (presence.activityType == 1 && !presence.streamingUrl.isNullOrBlank()) {
                put("url", presence.streamingUrl)
            }
            if (presence.details.isNotBlank() && presence.activityType != 4) {
                put("details", presence.details)
            }
            if (presence.state.isNotBlank()) put("state", presence.state)

            val assets = JSONObject().apply {
                if (presence.largeImageKey.isNotBlank()) {
                    put("large_image", presence.largeImageKey)
                    if (presence.largeImageText.isNotBlank()) put("large_text", presence.largeImageText)
                }
                if (presence.smallImageKey.isNotBlank()) {
                    put("small_image", presence.smallImageKey)
                    if (presence.smallImageText.isNotBlank()) put("small_text", presence.smallImageText)
                }
            }
            if (assets.length() > 0) put("assets", assets)

            if (presence.timestampStart != null || presence.timestampEnd != null) {
                put("timestamps", JSONObject().apply {
                    presence.timestampStart?.let { put("start", it) }
                    presence.timestampEnd?.let { put("end", it) }
                })
            }

            val hasPartySize = presence.partySize != null && presence.partyMax != null && presence.partyMax > 0
            if (hasPartySize || !presence.partyId.isNullOrBlank()) {
                put("party", JSONObject().apply {
                    if (hasPartySize) {
                        put("size", JSONArray().apply {
                            put(presence.partySize)
                            put(presence.partyMax)
                        })
                    }
                    put("id", presence.partyId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString())
                })
            }

            if (!presence.joinSecret.isNullOrBlank()) {
                put("secrets", JSONObject().apply {
                    put("join", presence.joinSecret)
                })
            }

            val buttonLabels = JSONArray()
            val buttonUrls = JSONArray()
            if (presence.button1Label.isNotBlank() && presence.button1Url.isNotBlank()) {
                buttonLabels.put(presence.button1Label)
                buttonUrls.put(presence.button1Url)
            }
            if (presence.button2Label.isNotBlank() && presence.button2Url.isNotBlank()) {
                buttonLabels.put(presence.button2Label)
                buttonUrls.put(presence.button2Url)
            }
            if (buttonLabels.length() > 0 && presence.activityType != 4) {
                put("buttons", buttonLabels)
                put("metadata", JSONObject().put("button_urls", buttonUrls))
            }

            put("instance", false)
        }

        val presenceUpdate = JSONObject().apply {
            put("op", 3)
            put("d", JSONObject().apply {
                val status = presence.userStatus.ifBlank { "online" }
                currentStatus = status
                val isIdle = status == "idle"
                put("since", if (isIdle) System.currentTimeMillis() else JSONObject.NULL)
                put("activities", JSONArray().put(activity))
                put("status", status)
                put("afk", isIdle)
            })
        }
        webSocket?.send(presenceUpdate.toString())
    }

    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
        if (this.webSocket !== webSocket) return
        isConnected = false
        isReady = false
        stopHeartbeat()
        this.webSocket = null
        Log.i(TAG, "WebSocket closing: code=$code reason=$reason")
        val status = if (code == 4004) {
            ConnectionStatus(ConnectionState.AUTH_FAILED)
        } else {
            ConnectionStatus(ConnectionState.CLOSED, closeCode = code)
        }
        listener.onStateChange(status)
    }

    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
        if (this.webSocket !== webSocket) return
        isConnected = false
        isReady = false
        stopHeartbeat()
        this.webSocket = null
        Log.e(TAG, "WebSocket failure", t)
        val errMsg = t.message.orEmpty()
        val isNetworkDrop = errMsg.contains("Software caused connection abort", ignoreCase = true) ||
            errMsg.contains("Socket closed", ignoreCase = true) ||
            errMsg.contains("Socket is closed", ignoreCase = true) ||
            errMsg.contains("Connection reset", ignoreCase = true)
        val status = if (isNetworkDrop) {
            ConnectionStatus(ConnectionState.NETWORK_DROPPED)
        } else {
            ConnectionStatus(ConnectionState.ERROR, errorDetail = errMsg)
        }
        listener.onStateChange(status)
    }

    fun close(code: Int = 1000, reason: String = "Closed", shutdownClient: Boolean = false) {
        val oldSocket = webSocket
        webSocket = null
        isConnected = false
        isReady = false
        stopHeartbeat()

        oldSocket?.let {
            it.close(code, reason)
            it.cancel()
        }

        if (shutdownClient) {
            assetExecutor.shutdownNow()
        }
    }

    companion object {
        private const val TAG = "DiscordGateway"
        private const val GATEWAY_URL = "wss://gateway.discord.gg/?v=10&encoding=json"
    }
}

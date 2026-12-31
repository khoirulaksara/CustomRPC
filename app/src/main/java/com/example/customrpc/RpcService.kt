package com.example.customrpc

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.service.quicksettings.TileService
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import com.example.customrpc.ui.screens.hasUsageStatsPermission
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.Calendar

class RpcService : Service(), GatewayStateListener {

    private var gateway: DiscordGateway? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var connectionTimeoutRunnable: Runnable? = null
    private var reconnectRunnable: Runnable? = null
    private var reconnectAttempts = 0
    private var lastPackage: String? = null
    private val gson = Gson()
    private val overrideListType = object : TypeToken<List<AppOverride>>() {}.type

    @Volatile private var isIntentionalStop = false
    private var lastStatus = ConnectionStatus(ConnectionState.DISCONNECTED)
    private var activeActivityName: String = ""

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    private val appMonitorRunnable = object : Runnable {
        override fun run() {
            if (gateway != null && lastStatus.isConnected) {
                checkForegroundApp()
            }
            mainHandler.postDelayed(this, APP_POLL_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        val sharedPref = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        activeActivityName = sharedPref.getString("appName", null)
            ?.ifBlank { getString(R.string.app_name) }
            ?: getString(R.string.app_name)
        startPersistentNotification(
            title = getString(R.string.app_name),
            text = getString(R.string.conn_opening)
        )
        startAppMonitor()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val sharedPref = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val action = intent?.action

        // Handle START_STICKY restart after OS killed the process (intent is null)
        if (action == null) {
            val wasActive = sharedPref.getBoolean("serviceActive", false)
            if (wasActive && gateway == null) {
                startConnectionFromPrefs(sharedPref, null, null)
            }
            return if (wasActive) START_STICKY else START_NOT_STICKY
        }

        when (action) {
            ACTION_PROBE -> sendStatusBroadcast(lastStatus)

            ACTION_START -> {
                startConnectionFromPrefs(
                    sharedPref = sharedPref,
                    overrideToken = intent.getStringExtra(EXTRA_TOKEN),
                    overrideAppName = intent.getStringExtra(EXTRA_APP_NAME)
                )
            }

            ACTION_UPDATE_PRESENCE -> {
                val presenceData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getSerializableExtra(EXTRA_PRESENCE_DATA, PresenceData::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getSerializableExtra(EXTRA_PRESENCE_DATA) as? PresenceData
                }
                presenceData?.let {
                    activeActivityName = it.name.ifBlank { getString(R.string.app_name) }
                    gateway?.updatePresence(it)
                    if (lastStatus.isConnected) {
                        updateNotificationForStatus(lastStatus)
                    }
                }
            }

            ACTION_REFRESH_OVERRIDES -> {
                lastPackage = null
                if (gateway != null && lastStatus.isConnected) {
                    checkForegroundApp()
                }
            }

            ACTION_STOP -> {
                stopServiceCleanly()
            }
        }

        val wasActive = sharedPref.getBoolean("serviceActive", false)
        return if (isIntentionalStop || !wasActive) START_NOT_STICKY else START_STICKY
    }

    private fun startConnectionFromPrefs(
        sharedPref: android.content.SharedPreferences,
        overrideToken: String?,
        overrideAppName: String?
    ) {
        isIntentionalStop = false
        val token = overrideToken ?: sharedPref.getString("token", "").orEmpty()
        val appId = sharedPref.getString("appId", "").orEmpty()
        val appName = overrideAppName
            ?: sharedPref.getString("appName", null)?.ifBlank { getString(R.string.app_name) }
            ?: getString(R.string.app_name)

        if (!RpcValidation.hasValidToken(token) || !RpcValidation.isValidDiscordAppId(appId)) {
            Log.e(TAG, "Cannot start: token or valid Application ID is missing")
            stopServiceCleanly()
            return
        }

        // If already connected or actively connecting, keep the live session intact.
        if (gateway != null && (lastStatus.isConnected || lastStatus.isConnecting)) {
            updateNotificationForStatus(lastStatus)
            return
        }

        activeActivityName = appName
        cancelPendingReconnect()
        gateway?.close()

        val statusStr = when (sharedPref.getInt("userStatus", 0)) {
            1 -> "idle"
            2 -> "dnd"
            3 -> "invisible"
            else -> "online"
        }
        gateway = DiscordGateway(token, statusStr, this).also { it.connect() }

        updateNotification(
            title = getString(R.string.app_name),
            text = getString(R.string.conn_opening)
        )
        resetReconnection()
        startConnectionTimeout()

        sharedPref.edit { putBoolean("serviceActive", true) }
        refreshQuickSettingsTile()
    }

    private fun stopServiceCleanly(finalStatus: ConnectionStatus = ConnectionStatus(ConnectionState.DISCONNECTED)) {
        isIntentionalStop = true
        gateway?.close(shutdownClient = true)
        gateway = null
        resetReconnection()
        clearConnectionTimeout()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }

        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit { putBoolean("serviceActive", false) }
        refreshQuickSettingsTile()
        broadcastStatus(finalStatus)
        stopSelf()
    }

    private fun broadcastStatus(status: ConnectionStatus) {
        lastStatus = status
        currentStatus = status
        sendStatusBroadcast(status)

        if (isRunning && !isIntentionalStop) {
            updateNotificationForStatus(status)
        }
    }

    private fun updateNotificationForStatus(status: ConnectionStatus) {
        val appLabel = activeActivityName.ifBlank { getString(R.string.app_name) }
        when {
            status.state == ConnectionState.CONNECTED_PING && status.latencyMs >= 0L -> {
                updateNotification(
                    title = getString(R.string.notif_title_active),
                    text = "$appLabel • ${status.latencyMs} ms"
                )
            }
            status.isConnected -> {
                updateNotification(
                    title = getString(R.string.notif_title_active),
                    text = getString(R.string.notif_desc_background, appLabel)
                )
            }
            else -> {
                updateNotification(
                    title = getString(R.string.app_name),
                    text = status.formatMessage(this)
                )
            }
        }
    }

    private fun sendStatusBroadcast(status: ConnectionStatus) {
        val intent = Intent(ACTION_STATUS_UPDATE).apply {
            putExtra(EXTRA_IS_CONNECTED, status.isConnected)
            putExtra(EXTRA_STATE, status.state.name)
            putExtra(EXTRA_LATENCY_MS, status.latencyMs)
            putExtra(EXTRA_LAST_HEARTBEAT_AT, status.lastHeartbeatAt)
            putExtra(EXTRA_RETRY_SECONDS, status.retrySeconds)
            putExtra(EXTRA_CLOSE_CODE, status.closeCode)
            putExtra(EXTRA_ERROR_DETAIL, status.errorDetail)
            setPackage(packageName)
        }
        sendBroadcast(intent)
    }

    private fun startConnectionTimeout() {
        clearConnectionTimeout()
        val runnable = Runnable {
            Log.w(TAG, "Connection timed out")
            gateway?.close(shutdownClient = false)
            onStateChange(ConnectionStatus(ConnectionState.TIMEOUT))
        }
        connectionTimeoutRunnable = runnable
        mainHandler.postDelayed(runnable, CONNECTION_TIMEOUT_MS)
    }

    private fun clearConnectionTimeout() {
        connectionTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        connectionTimeoutRunnable = null
    }

    override fun onDestroy() {
        isRunning = false
        isIntentionalStop = true
        cancelPendingReconnect()
        clearConnectionTimeout()
        stopAppMonitor()

        try {
            gateway?.close(shutdownClient = true)
        } catch (e: Exception) {
            Log.e(TAG, "Error closing gateway", e)
        }
        gateway = null

        if (wakeLock?.isHeld == true) wakeLock?.release()
        if (wifiLock?.isHeld == true) wifiLock?.release()

        super.onDestroy()
        if (lastStatus.state != ConnectionState.AUTH_FAILED) {
            val disconnected = ConnectionStatus(ConnectionState.DISCONNECTED)
            lastStatus = disconnected
            currentStatus = disconnected
            sendStatusBroadcast(disconnected)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val sharedPref = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val shouldStayAlive = !isIntentionalStop && sharedPref.getBoolean("serviceActive", false)
        if (shouldStayAlive) {
            Log.i(TAG, "Task removed while connected; scheduling revival safeguard")
            val restartIntent = Intent(applicationContext, RestartReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                applicationContext,
                1,
                restartIntent,
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarmManager = getSystemService(AlarmManager::class.java)
            val triggerAt = System.currentTimeMillis() + 1_500L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager?.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onStateChange(status: ConnectionStatus) {
        if (status.isConnected) {
            clearConnectionTimeout()
            resetReconnection()
            if (status.state == ConnectionState.READY) {
                lastPackage = null
                restoreLastPresence()
            }
        } else if (status.state == ConnectionState.AUTH_FAILED) {
            stopServiceCleanly(finalStatus = status)
            return
        } else if (!isIntentionalStop) {
            attemptReconnect()
        }

        broadcastStatus(status)
    }

    private fun resetReconnection() {
        reconnectAttempts = 0
        cancelPendingReconnect()
    }

    private fun cancelPendingReconnect() {
        reconnectRunnable?.let { mainHandler.removeCallbacks(it) }
        reconnectRunnable = null
    }

    private fun attemptReconnect() {
        if (isIntentionalStop) return
        cancelPendingReconnect()

        reconnectAttempts++
        val secondsLeft = 5L shl (reconnectAttempts - 1).coerceAtMost(4)
        val delayMs = secondsLeft * 1000L

        Log.w(TAG, "Reconnect attempt #$reconnectAttempts in ${secondsLeft}s")
        broadcastStatus(ConnectionStatus(ConnectionState.RECONNECTING_IN, retrySeconds = secondsLeft))

        val runnable = Runnable {
            startConnectionTimeout()
            gateway?.connect()
        }
        reconnectRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun updateNotification(title: String, text: String) {
        val largeIconBitmap = BitmapFactory.decodeResource(resources, R.drawable.ic_app_logo_new)
        val contentIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, RpcService::class.java).apply { action = ACTION_STOP }
        val stopPendingIntent = PendingIntent.getService(this, 2, stopIntent, PendingIntent.FLAG_IMMUTABLE)

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_app_logo_new)
            .setLargeIcon(largeIconBitmap)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(R.drawable.ic_stop, getString(R.string.btn_stop), stopPendingIntent)
            .build()

        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification)
    }

    private fun restoreLastPresence() {
        val sharedPref = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val appId = sharedPref.getString("appId", "").orEmpty()
        if (appId.isEmpty()) return

        try {
            val timestampMode = sharedPref.getInt("timestampMode", 2)
            val presence = PresenceData(
                appId = appId,
                name = sharedPref.getString("appName", null)?.ifBlank { getString(R.string.app_name) }
                    ?: getString(R.string.app_name),
                details = sharedPref.getString("details", "").orEmpty(),
                state = sharedPref.getString("state", "").orEmpty(),
                largeImageKey = sharedPref.getString("largeImageKey", "").orEmpty(),
                largeImageText = sharedPref.getString("largeImageText", "").orEmpty(),
                smallImageKey = sharedPref.getString("smallImageKey", "").orEmpty(),
                smallImageText = sharedPref.getString("smallImageText", "").orEmpty(),
                activityType = sharedPref.getInt("activityType", 0),
                partySize = sharedPref.getString("partySize", "")?.toIntOrNull(),
                partyMax = sharedPref.getString("partyMax", "")?.toIntOrNull(),
                button1Label = sharedPref.getString("btn1Text", "").orEmpty(),
                button1Url = sharedPref.getString("btn1Url", "").orEmpty(),
                button2Label = sharedPref.getString("btn2Text", "").orEmpty(),
                button2Url = sharedPref.getString("btn2Url", "").orEmpty(),
                streamingUrl = sharedPref.getString("streamingUrl", "").orEmpty(),
                userStatus = when (runCatching { sharedPref.getInt("userStatus", 0) }.getOrDefault(0)) {
                    1 -> "idle"
                    2 -> "dnd"
                    3 -> "invisible"
                    else -> "online"
                },
                timestampStart = when (timestampMode) {
                    1 -> System.currentTimeMillis()
                    2 -> Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                    }.timeInMillis
                    3 -> sharedPref.getLong("customStartTime", 0L).takeIf { it != 0L }
                    else -> null
                },
                timestampEnd = if (timestampMode == 3) {
                    sharedPref.getLong("customEndTime", 0L).takeIf { it != 0L }
                } else {
                    null
                }
            )
            gateway?.updatePresence(presence)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to restore presence", e)
        }
    }

    private fun startPersistentNotification(title: String, text: String) {
        if (wakeLock?.isHeld != true) {
            val powerManager = getSystemService(PowerManager::class.java)
            wakeLock = powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CustomRPC::WakeLock")
            wakeLock?.acquire(WAKELOCK_TIMEOUT_MS)
        }

        if (wifiLock?.isHeld != true) {
            val wifiManager = getSystemService(WifiManager::class.java)
            val lockMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wifiManager?.createWifiLock(lockMode, "CustomRPC::WifiLock")
            wifiLock?.acquire()
        }

        createNotificationChannel()

        val largeIconBitmap = BitmapFactory.decodeResource(resources, R.drawable.ic_app_logo_new)
        val contentIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stopPendingIntent = PendingIntent.getService(
            this, 2, Intent(this, RpcService::class.java).apply { action = ACTION_STOP }, PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_app_logo_new)
            .setLargeIcon(largeIconBitmap)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(R.drawable.ic_stop, getString(R.string.btn_stop), stopPendingIntent)
            .build()
        startForeground(NOTIFICATION_ID, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(serviceChannel)
        }
    }

    private fun startAppMonitor() {
        mainHandler.removeCallbacks(appMonitorRunnable)
        mainHandler.postDelayed(appMonitorRunnable, 2_000L)
    }

    private fun stopAppMonitor() {
        mainHandler.removeCallbacks(appMonitorRunnable)
    }

    private fun refreshQuickSettingsTile() {
        runCatching {
            TileService.requestListeningState(this, ComponentName(this, RpcTileService::class.java))
        }
    }

    private fun checkForegroundApp() {
        if (!hasUsageStatsPermission(this)) return
        val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
        val endTime = System.currentTimeMillis()
        val startTime = endTime - 300_000L

        var topPackage: String? = null
        var isTopPaused = false
        val usageEvents = usageStatsManager.queryEvents(startTime, endTime)
        if (usageEvents != null) {
            val event = UsageEvents.Event()
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                val pkg = event.packageName
                if (pkg.isNullOrBlank() || isTransientOverlay(pkg)) continue

                @Suppress("DEPRECATION")
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED,
                    UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                        topPackage = pkg
                        isTopPaused = false
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.MOVE_TO_BACKGROUND,
                    UsageEvents.Event.ACTIVITY_STOPPED -> {
                        if (pkg == topPackage) {
                            isTopPaused = true
                        }
                    }
                }
            }
        }

        val currentPackage = when {
            topPackage != null && !isTopPaused -> topPackage
            topPackage != null && isTopPaused -> "" // App was closed/backgrounded -> revert to default
            else -> {
                // No transition in the last 5 minutes: keep current active app if still in foreground.
                val stats = usageStatsManager.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    endTime - 120_000L,
                    endTime
                )
                stats
                    ?.filter { it.lastTimeUsed > 0L && !isTransientOverlay(it.packageName) }
                    ?.maxByOrNull { it.lastTimeUsed }
                    ?.packageName
                    ?: return
            }
        }

        if (currentPackage != lastPackage) {
            Log.d(TAG, "Foreground app changed: '$lastPackage' -> '$currentPackage'")
            lastPackage = currentPackage
            handleAppChange(currentPackage)
        }
    }

    private fun isTransientOverlay(pkg: String): Boolean {
        if (pkg == "android" || pkg == "com.android.systemui") return true
        if (pkg.contains("inputmethod", ignoreCase = true) || pkg.contains("keyboard", ignoreCase = true)) {
            return true
        }
        return false
    }

    private fun handleAppChange(pkg: String) {
        val sharedPref = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val overridesJson = sharedPref.getString("app_overrides", "[]") ?: "[]"
        val overrides: List<AppOverride> = runCatching {
            gson.fromJson<List<AppOverride>>(overridesJson, overrideListType)
        }.getOrNull().orEmpty()

        val override = overrides.find { it.packageName == pkg }
        if (override != null) {
            val defaultAppId = sharedPref.getString("appId", "").orEmpty()
            val effectiveAppId = override.rpcData.appId.ifBlank { defaultAppId }
            val userStatus = when (runCatching { sharedPref.getInt("userStatus", 0) }.getOrDefault(0)) {
                1 -> "idle"
                2 -> "dnd"
                3 -> "invisible"
                else -> "online"
            }
            val premidIcon = "https://pd.premid.app/icons/${override.appName.lowercase().replace(" ", "")}.png"

            fun String.applyVars(): String =
                replace("{app_name}", override.appName).replace("{app_pkg}", pkg)

            fun String.applyImageVars(): String {
                val replaced = replace("{app_pkg}", pkg)
                    .replace("{app_icon}", "")
                    .replace("{premid_icon}", premidIcon)
                    .trim()
                return replaced
            }

            val resolvedLargeKey = override.rpcData.largeImageKey.applyImageVars()
                .ifBlank { sharedPref.getString("largeImageKey", "").orEmpty() }

            val dynamicPresence = override.rpcData.copy(
                appId = effectiveAppId,
                name = override.rpcData.name.applyVars().ifBlank { override.appName },
                details = override.rpcData.details.applyVars(),
                state = override.rpcData.state.applyVars(),
                largeImageKey = resolvedLargeKey,
                smallImageKey = override.rpcData.smallImageKey.applyImageVars(),
                largeImageText = override.rpcData.largeImageText.applyVars(),
                smallImageText = override.rpcData.smallImageText.applyVars(),
                button1Label = override.rpcData.button1Label.applyVars(),
                button1Url = override.rpcData.button1Url.applyVars(),
                button2Label = override.rpcData.button2Label.applyVars(),
                button2Url = override.rpcData.button2Url.applyVars(),
                timestampStart = System.currentTimeMillis(),
                timestampEnd = null,
                userStatus = userStatus
            )
            Log.i(TAG, "Applying App Override for ${override.appName} ($pkg)")
            activeActivityName = dynamicPresence.name
            gateway?.updatePresence(dynamicPresence)
            updateNotificationForStatus(lastStatus)
        } else {
            activeActivityName = sharedPref.getString("appName", null)
                ?.ifBlank { getString(R.string.app_name) }
                ?: getString(R.string.app_name)
            restoreLastPresence()
            updateNotificationForStatus(lastStatus)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        @Volatile var isRunning: Boolean = false
            private set

        @Volatile var currentStatus: ConnectionStatus = ConnectionStatus(ConnectionState.DISCONNECTED)
            private set

        private const val TAG = "RpcService"
        private const val PREFS_NAME = "RpcSettings"
        private const val CHANNEL_ID = "RPC_CHANNEL_V5"
        private const val NOTIFICATION_ID = 1
        private const val CONNECTION_TIMEOUT_MS = 15_000L
        private const val APP_POLL_INTERVAL_MS = 3_000L
        private const val WAKELOCK_TIMEOUT_MS = 10L * 60L * 60L * 1000L

        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
        const val ACTION_UPDATE_PRESENCE = "ACTION_UPDATE_PRESENCE"
        const val ACTION_REFRESH_OVERRIDES = "ACTION_REFRESH_OVERRIDES"
        const val ACTION_PROBE = "ACTION_PROBE"
        const val ACTION_STATUS_UPDATE = "com.example.customrpc.STATUS_UPDATE"

        const val EXTRA_TOKEN = "TOKEN"
        const val EXTRA_APP_NAME = "APP_NAME"
        const val EXTRA_PRESENCE_DATA = "PRESENCE_DATA"
        const val EXTRA_IS_CONNECTED = "IS_CONNECTED"
        const val EXTRA_STATE = "STATE"
        const val EXTRA_LATENCY_MS = "LATENCY_MS"
        const val EXTRA_LAST_HEARTBEAT_AT = "LAST_HEARTBEAT_AT"
        const val EXTRA_RETRY_SECONDS = "RETRY_SECONDS"
        const val EXTRA_CLOSE_CODE = "CLOSE_CODE"
        const val EXTRA_ERROR_DETAIL = "ERROR_DETAIL"
    }
}

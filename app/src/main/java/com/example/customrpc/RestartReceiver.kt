package com.example.customrpc

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

class RestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val sharedPref = context.getSharedPreferences("RpcSettings", Context.MODE_PRIVATE)
        val wasActive = sharedPref.getBoolean("serviceActive", false)
        val token = sharedPref.getString("token", "").orEmpty()
        val appId = sharedPref.getString("appId", "").orEmpty()
        val appName = sharedPref.getString("appName", null)
            ?.ifBlank { context.getString(R.string.app_name) }
            ?: context.getString(R.string.app_name)

        if (!wasActive || !RpcValidation.hasValidToken(token) || !RpcValidation.isValidDiscordAppId(appId)) {
            return
        }

        // Already alive in memory — no need to restart.
        if (RpcService.isRunning && (RpcService.currentStatus.isConnected || RpcService.currentStatus.isConnecting)) {
            return
        }

        Log.i("RestartReceiver", "Reviving RpcService in background")
        val serviceIntent = Intent(context, RpcService::class.java).apply {
            action = RpcService.ACTION_START
            putExtra(RpcService.EXTRA_TOKEN, token)
            putExtra(RpcService.EXTRA_APP_NAME, appName)
        }

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        }.onFailure { e ->
            Log.w("RestartReceiver", "Background restart blocked by OS: ${e.message}")
        }
    }
}

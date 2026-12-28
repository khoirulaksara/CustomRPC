package com.example.customrpc

import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log

class RpcTileService : TileService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    private fun updateTile() {
        val sharedPref = getSharedPreferences("RpcSettings", MODE_PRIVATE)
        val isActive = sharedPref.getBoolean("serviceActive", false)

        val tile = qsTile ?: return
        tile.state = if (isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(if (isActive) R.string.tile_rpc_on else R.string.tile_rpc_off)
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        val sharedPref = getSharedPreferences("RpcSettings", MODE_PRIVATE)
        val isActive = sharedPref.getBoolean("serviceActive", false)
        val token = sharedPref.getString("token", "").orEmpty()
        val appId = sharedPref.getString("appId", "").orEmpty()

        val intent = if (isActive) {
            Intent(this, RpcService::class.java).apply { action = RpcService.ACTION_STOP }
        } else {
            if (!RpcValidation.hasValidToken(token) || !RpcValidation.isValidDiscordAppId(appId)) {
                Log.w("RpcTileService", "Cannot start RPC without both token and valid Application ID")
                return
            }
            Intent(this, RpcService::class.java).apply {
                action = RpcService.ACTION_START
                putExtra(RpcService.EXTRA_TOKEN, token)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }

        mainHandler.postDelayed({ updateTile() }, 500L)
    }
}

package com.example.customrpc

import android.content.Context

enum class ConnectionState {
    DISCONNECTED,
    OPENING,
    IDENTIFYING,
    READY,
    CONNECTED_PING,
    RECONNECTING,
    RECONNECTING_IN,
    TIMEOUT,
    AUTH_FAILED,
    NETWORK_DROPPED,
    HEARTBEAT_TIMEOUT,
    CLOSED,
    ERROR;

    val isConnected: Boolean
        get() = this == READY || this == CONNECTED_PING

    val isConnecting: Boolean
        get() = this == OPENING || this == IDENTIFYING || this == RECONNECTING || this == RECONNECTING_IN

    companion object {
        fun fromName(name: String?): ConnectionState =
            entries.firstOrNull { it.name == name } ?: DISCONNECTED
    }
}

data class ConnectionStatus(
    val state: ConnectionState = ConnectionState.DISCONNECTED,
    val latencyMs: Long = -1L,
    val lastHeartbeatAt: Long = 0L,
    val retrySeconds: Long = 0L,
    val closeCode: Int = 0,
    val errorDetail: String = ""
) {
    val isConnected: Boolean get() = state.isConnected
    val isConnecting: Boolean get() = state.isConnecting

    fun formatMessage(context: Context): String = when (state) {
        ConnectionState.DISCONNECTED -> context.getString(R.string.conn_disconnected)
        ConnectionState.OPENING -> context.getString(R.string.conn_opening)
        ConnectionState.IDENTIFYING -> context.getString(R.string.conn_identifying)
        ConnectionState.READY -> context.getString(R.string.conn_ready)
        ConnectionState.CONNECTED_PING -> context.getString(R.string.conn_ping, latencyMs)
        ConnectionState.RECONNECTING -> context.getString(R.string.conn_reconnecting)
        ConnectionState.RECONNECTING_IN -> context.getString(R.string.conn_reconnecting_in, retrySeconds)
        ConnectionState.TIMEOUT -> context.getString(R.string.conn_timeout)
        ConnectionState.AUTH_FAILED -> context.getString(R.string.conn_auth_failed)
        ConnectionState.NETWORK_DROPPED -> context.getString(R.string.conn_network_dropped)
        ConnectionState.HEARTBEAT_TIMEOUT -> context.getString(R.string.conn_heartbeat_timeout)
        ConnectionState.CLOSED -> context.getString(R.string.conn_closed, closeCode)
        ConnectionState.ERROR -> context.getString(R.string.conn_failed, errorDetail.ifBlank { "?" })
    }
}

package com.example.customrpc

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

sealed interface AppIdCheckResult {
    data class Valid(val appName: String) : AppIdCheckResult
    data object NotFound : AppIdCheckResult
    data object NetworkError : AppIdCheckResult
}

object RpcValidation {
    const val DISCORD_DEV_PORTAL_URL = "https://discord.com/developers/applications"

    private val discordUserTokenRegex =
        Regex("^[A-Za-z0-9_-]{20,}\\.[A-Za-z0-9_-]{4,}\\.[A-Za-z0-9_-]{20,}$")

    fun isValidDiscordAppId(rawAppId: String?): Boolean {
        val trimmed = rawAppId?.trim().orEmpty()
        return trimmed.length in 17..22 && trimmed.all(Char::isDigit)
    }

    suspend fun verifyDiscordAppId(rawAppId: String): AppIdCheckResult = withContext(Dispatchers.IO) {
        val cleanId = rawAppId.trim()
        if (!isValidDiscordAppId(cleanId)) return@withContext AppIdCheckResult.NotFound

        runCatching {
            // Public RPC metadata endpoint — no user Authorization header needed.
            val request = Request.Builder()
                .url("https://discord.com/api/v10/applications/$cleanId/rpc")
                .build()
            HttpClient.shared.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> {
                        val body = response.body?.string().orEmpty()
                        val name = runCatching { JSONObject(body).optString("name") }.getOrDefault("")
                        AppIdCheckResult.Valid(name.ifBlank { cleanId })
                    }
                    response.code == 404 || response.code == 400 -> AppIdCheckResult.NotFound
                    else -> AppIdCheckResult.NetworkError
                }
            }
        }.getOrDefault(AppIdCheckResult.NetworkError)
    }

    fun isPlausibleDiscordToken(rawToken: String?): Boolean {
        val trimmed = rawToken?.trim().orEmpty()
        if (trimmed.startsWith("Bearer ", ignoreCase = true) || trimmed.startsWith("Bot ", ignoreCase = true)) {
            return false
        }
        return discordUserTokenRegex.matches(trimmed)
    }

    fun hasValidToken(rawToken: String?): Boolean = !rawToken.isNullOrBlank()

    fun resolveStartScreen(token: String?, appId: String?): Screen = when {
        !hasValidToken(token) -> Screen.Login
        !isValidDiscordAppId(appId) -> Screen.AppSetup
        else -> Screen.Dashboard
    }
}

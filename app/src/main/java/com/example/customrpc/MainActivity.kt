package com.example.customrpc

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.example.customrpc.ui.screens.AboutScreen
import com.example.customrpc.ui.screens.AppOverridesScreen
import com.example.customrpc.ui.screens.AppSetupScreen
import com.example.customrpc.ui.screens.DashboardScreen
import com.example.customrpc.ui.screens.LoginScreen
import com.example.customrpc.ui.screens.SettingsScreen
import com.example.customrpc.ui.theme.CustomRPCTheme

enum class Screen { Login, AppSetup, Dashboard, Settings, About, AppOverrides }

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasNotifPerm = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasNotifPerm) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        val sharedPref = getSharedPreferences("RpcSettings", MODE_PRIVATE)
        setContent {
            CustomRPCTheme {
                MainApp(sharedPref)
            }
        }

        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        if (uri.scheme == "customrpc" && uri.host == "token") {
            val token = uri.getQueryParameter("value")
            if (!token.isNullOrEmpty()) {
                val sharedPref = getSharedPreferences("RpcSettings", MODE_PRIVATE)
                sharedPref.edit { putString("token", token) }
                Toast.makeText(this, getString(R.string.msg_token_saved), Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }
}

@Composable
fun MainApp(sharedPref: SharedPreferences) {
    var currentScreen by remember {
        mutableStateOf(
            RpcValidation.resolveStartScreen(
                token = sharedPref.getString("token", ""),
                appId = sharedPref.getString("appId", "")
            )
        )
    }
    val context = LocalContext.current

    DisposableEffect(sharedPref) {
        val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            if (key == "token" && currentScreen == Screen.Login) {
                currentScreen = RpcValidation.resolveStartScreen(
                    token = prefs.getString("token", ""),
                    appId = prefs.getString("appId", "")
                )
            }
        }
        sharedPref.registerOnSharedPreferenceChangeListener(prefListener)
        onDispose {
            sharedPref.unregisterOnSharedPreferenceChangeListener(prefListener)
        }
    }

    var connectionStatus by remember {
        mutableStateOf(
            if (RpcService.isRunning) RpcService.currentStatus else ConnectionStatus(ConnectionState.DISCONNECTED)
        )
    }
    var isNetworkAvailable by remember { mutableStateOf(true) }

    DisposableEffect(context) {
        val connectivityManager = context.getSystemService(ConnectivityManager::class.java)

        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isNetworkAvailable = true
            }

            override fun onLost(network: Network) {
                val currentCaps = connectivityManager?.getNetworkCapabilities(connectivityManager.activeNetwork)
                isNetworkAvailable = currentCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                isNetworkAvailable = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        try {
            val caps = connectivityManager?.getNetworkCapabilities(connectivityManager.activeNetwork)
            isNetworkAvailable = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            connectivityManager?.registerNetworkCallback(request, networkCallback)
        } catch (e: Exception) {
            Log.e("MainActivity", "Failed to register network callback", e)
            isNetworkAvailable = true
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent?.action != RpcService.ACTION_STATUS_UPDATE) return
                connectionStatus = ConnectionStatus(
                    state = ConnectionState.fromName(intent.getStringExtra(RpcService.EXTRA_STATE)),
                    latencyMs = intent.getLongExtra(RpcService.EXTRA_LATENCY_MS, -1L),
                    lastHeartbeatAt = intent.getLongExtra(RpcService.EXTRA_LAST_HEARTBEAT_AT, 0L),
                    retrySeconds = intent.getLongExtra(RpcService.EXTRA_RETRY_SECONDS, 0L),
                    closeCode = intent.getIntExtra(RpcService.EXTRA_CLOSE_CODE, 0),
                    errorDetail = intent.getStringExtra(RpcService.EXTRA_ERROR_DETAIL).orEmpty()
                )
            }
        }

        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(RpcService.ACTION_STATUS_UPDATE),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        connectionStatus = if (RpcService.isRunning) {
            RpcService.currentStatus
        } else {
            ConnectionStatus(ConnectionState.DISCONNECTED)
        }

        onDispose {
            context.unregisterReceiver(receiver)
            runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
        }
    }

    BackHandler(enabled = currentScreen != Screen.Dashboard) {
        when (currentScreen) {
            Screen.About, Screen.Settings, Screen.AppOverrides -> currentScreen = Screen.Dashboard
            Screen.Login, Screen.AppSetup -> (context as? Activity)?.finish()
            Screen.Dashboard -> Unit
        }
    }

    fun handleLogout() {
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        }
        connectionStatus = ConnectionStatus(ConnectionState.DISCONNECTED)
        currentScreen = Screen.Login
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        when (currentScreen) {
            Screen.Login -> LoginScreen(
                sharedPref = sharedPref,
                onLoginSuccess = {
                    connectionStatus = ConnectionStatus(ConnectionState.DISCONNECTED)
                    currentScreen = RpcValidation.resolveStartScreen(
                        token = sharedPref.getString("token", ""),
                        appId = sharedPref.getString("appId", "")
                    )
                }
            )
            Screen.AppSetup -> AppSetupScreen(
                sharedPref = sharedPref,
                onSetupComplete = { currentScreen = Screen.Dashboard },
                onLogout = { handleLogout() }
            )
            Screen.Dashboard -> DashboardScreen(
                sharedPref = sharedPref,
                status = connectionStatus,
                isNetworkAvailable = isNetworkAvailable,
                onNavigateSettings = { currentScreen = Screen.Settings },
                onNavigateAbout = { currentScreen = Screen.About },
                onNavigateOverrides = { currentScreen = Screen.AppOverrides },
                onNavigateAppSetup = { currentScreen = Screen.AppSetup }
            )
            Screen.Settings -> SettingsScreen(
                sharedPref = sharedPref,
                onBack = { currentScreen = Screen.Dashboard },
                isConnected = connectionStatus.isConnected || connectionStatus.isConnecting,
                onLogout = { handleLogout() }
            )
            Screen.About -> AboutScreen(
                onBack = { currentScreen = Screen.Dashboard }
            )
            Screen.AppOverrides -> AppOverridesScreen(
                sharedPref = sharedPref,
                onBack = { currentScreen = Screen.Dashboard }
            )
        }
    }
}

package com.example.customrpc.ui.screens

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.customrpc.AppOverride
import com.example.customrpc.HttpClient
import com.example.customrpc.PresenceData
import com.example.customrpc.R
import com.example.customrpc.RpcService
import com.example.customrpc.RpcValidation
import com.example.customrpc.ui.components.AsyncDiscordImage
import com.example.customrpc.ui.theme.DiscordDarkBackground
import com.example.customrpc.ui.theme.DiscordDarkBorder
import com.example.customrpc.ui.theme.DiscordDarkPrimary
import com.example.customrpc.ui.theme.DiscordDarkSecondary
import com.example.customrpc.ui.theme.DiscordDarkSurface
import com.example.customrpc.ui.theme.DiscordDarkText
import com.example.customrpc.ui.theme.DiscordDarkTextMuted
import com.example.customrpc.ui.theme.DiscordRed
import com.example.customrpc.ui.theme.DiscordWarningBorder
import com.example.customrpc.ui.theme.DiscordWarningSurface
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import java.io.IOException

data class AppInfo(
    val name: String,
    val packageName: String,
    val icon: Drawable
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppOverridesScreen(
    sharedPref: SharedPreferences,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val gson = remember { Gson() }
    val overrideListType = remember { object : TypeToken<List<AppOverride>>() {}.type }

    var appList by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var hasPermission by remember { mutableStateOf(hasUsageStatsPermission(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = hasUsageStatsPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        val apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }

            resolveInfos.map { info ->
                val appInfo = info.activityInfo.applicationInfo
                AppInfo(
                    name = info.loadLabel(pm).toString(),
                    packageName = appInfo.packageName,
                    icon = info.loadIcon(pm)
                )
            }.distinctBy { it.packageName }.sortedBy { it.name.lowercase() }
        }
        appList = apps
        isLoading = false
    }

    var selectedApp by remember { mutableStateOf<AppInfo?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    var overrideAppId by remember { mutableStateOf("") }
    var customAppName by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("") }
    var largeKey by remember { mutableStateOf("") }
    var largeText by remember { mutableStateOf("") }
    var smallKey by remember { mutableStateOf("") }
    var smallText by remember { mutableStateOf("") }
    var type by remember { mutableIntStateOf(0) }
    var typeExpanded by remember { mutableStateOf(false) }
    var button1Label by remember { mutableStateOf("") }
    var button1Url by remember { mutableStateOf("") }
    var button2Label by remember { mutableStateOf("") }
    var button2Url by remember { mutableStateOf("") }

    var isLoadingAssets by remember { mutableStateOf(false) }
    var assetMap by remember { mutableStateOf<Map<String, String>?>(null) }
    var showAssetSelectorFor by remember { mutableStateOf<String?>(null) }
    val noneOptionLabel = stringResource(R.string.option_none)

    fun activeAppId(): String =
        overrideAppId.trim().ifBlank { sharedPref.getString("appId", "").orEmpty().trim() }

    fun fetchAssets(target: String) {
        val currentAppId = activeAppId()
        if (!RpcValidation.isValidDiscordAppId(currentAppId)) {
            Toast.makeText(context, context.getString(R.string.err_invalid_app_id), Toast.LENGTH_SHORT).show()
            return
        }
        if (assetMap != null) {
            showAssetSelectorFor = target
            return
        }
        isLoadingAssets = true
        val request = Request.Builder()
            .url("https://discord.com/api/v9/oauth2/applications/$currentAppId/assets")
            .build()
        HttpClient.shared.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                (context as? Activity)?.runOnUiThread {
                    isLoadingAssets = false
                    Toast.makeText(context, context.getString(R.string.msg_network_error), Toast.LENGTH_SHORT).show()
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.use { it.body?.string().orEmpty() }
                val isSuccessful = response.isSuccessful
                (context as? Activity)?.runOnUiThread {
                    isLoadingAssets = false
                    if (isSuccessful && body.isNotEmpty()) {
                        runCatching {
                            val array = JSONArray(body)
                            val map = linkedMapOf(noneOptionLabel to "")
                            for (i in 0 until array.length()) {
                                val obj = array.getJSONObject(i)
                                val name = obj.optString("name")
                                val id = obj.optString("id")
                                if (name.isNotEmpty() && id.isNotEmpty()) map[name] = id
                            }
                            assetMap = map
                            showAssetSelectorFor = target
                        }.onFailure {
                            Toast.makeText(context, context.getString(R.string.msg_no_assets), Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(context, context.getString(R.string.msg_failed_api), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        })
    }

    val activityItems = listOf(
        stringResource(R.string.activity_playing),
        stringResource(R.string.activity_streaming),
        stringResource(R.string.activity_listening),
        stringResource(R.string.activity_watching),
        stringResource(R.string.activity_custom),
        stringResource(R.string.activity_competing)
    )

    var overrides by remember {
        val raw = sharedPref.getString("app_overrides", "[]") ?: "[]"
        val parsed: List<AppOverride> = runCatching {
            gson.fromJson<List<AppOverride>>(raw, overrideListType)
        }.getOrNull().orEmpty()
        mutableStateOf(parsed)
    }

    val defaultDetails = stringResource(R.string.default_override_details)
    val defaultState = stringResource(R.string.default_override_state)

    fun openEditor(app: AppInfo) {
        val existing = overrides.find { it.packageName == app.packageName }?.rpcData
        selectedApp = app
        overrideAppId = existing?.appId.orEmpty()
        customAppName = existing?.name ?: app.name
        details = existing?.details ?: defaultDetails
        state = existing?.state ?: defaultState
        largeKey = existing?.largeImageKey?.takeUnless { it == "{app_icon}" }.orEmpty()
        largeText = existing?.largeImageText.orEmpty()
        smallKey = existing?.smallImageKey.orEmpty()
        smallText = existing?.smallImageText.orEmpty()
        type = (existing?.activityType ?: 0).coerceIn(activityItems.indices)
        typeExpanded = false
        button1Label = existing?.button1Label.orEmpty()
        button1Url = existing?.button1Url.orEmpty()
        button2Label = existing?.button2Label.orEmpty()
        button2Url = existing?.button2Url.orEmpty()
        assetMap = null
        showAssetSelectorFor = null
        showDialog = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DiscordDarkBackground)
    ) {
        TopAppBar(
            title = { Text(stringResource(R.string.title_app_overrides), color = DiscordDarkText, fontWeight = FontWeight.SemiBold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = DiscordDarkText
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = DiscordDarkBackground)
        )

        if (!hasPermission) {
            PermissionWarning {
                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        }

        if (overrides.isNotEmpty()) {
            Text(
                text = stringResource(R.string.label_active_overrides),
                color = DiscordDarkPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(16.dp)
            )
            LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                items(overrides, key = { it.packageName }) { override ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val matchedApp = appList.find { it.packageName == override.packageName }
                                if (matchedApp != null) {
                                    openEditor(matchedApp)
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(override.appName, color = Color.White, fontWeight = FontWeight.Medium)
                            Text(override.rpcData.details.ifBlank { override.packageName }, color = DiscordDarkTextMuted, fontSize = 12.sp)
                        }
                        IconButton(
                            onClick = {
                                val updated = overrides.filter { it.packageName != override.packageName }
                                overrides = updated
                                sharedPref.edit { putString("app_overrides", gson.toJson(updated)) }
                                if (RpcService.isRunning) {
                                    context.startService(
                                        Intent(context, RpcService::class.java).apply {
                                            action = RpcService.ACTION_REFRESH_OVERRIDES
                                        }
                                    )
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.cd_delete),
                                tint = DiscordRed
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = DiscordDarkSecondary, thickness = 1.dp)
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            placeholder = { Text(stringResource(R.string.hint_search_apps), color = DiscordDarkTextMuted) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = DiscordDarkTextMuted) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = DiscordDarkPrimary,
                unfocusedBorderColor = DiscordDarkSecondary
            ),
            shape = RoundedCornerShape(12.dp)
        )

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = DiscordDarkPrimary)
            }
        } else {
            val filteredApps = remember(appList, searchQuery) {
                if (searchQuery.isBlank()) {
                    appList
                } else {
                    appList.filter {
                        it.name.contains(searchQuery, ignoreCase = true) ||
                            it.packageName.contains(searchQuery, ignoreCase = true)
                    }
                }
            }

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(filteredApps, key = { it.packageName }) { app ->
                    AppItem(app) { openEditor(app) }
                }
            }
        }
    }

    val editingApp = selectedApp
    if (showDialog && editingApp != null) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = DiscordDarkSecondary,
            title = {
                Text(
                    text = stringResource(R.string.dialog_configure_override, editingApp.name),
                    color = Color.White
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.hint_override_vars),
                        color = DiscordDarkTextMuted,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = overrideAppId,
                        onValueChange = {
                            overrideAppId = it.filter(Char::isDigit)
                            assetMap = null
                        },
                        label = { Text(stringResource(R.string.hint_override_app_id)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExposedDropdownMenuBox(
                        expanded = typeExpanded,
                        onExpandedChange = { typeExpanded = !typeExpanded }
                    ) {
                        OutlinedTextField(
                            readOnly = true,
                            value = activityItems[type],
                            onValueChange = {},
                            label = { Text(stringResource(R.string.label_activity_type)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = typeExpanded,
                            onDismissRequest = { typeExpanded = false }
                        ) {
                            activityItems.forEachIndexed { index, option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        type = index
                                        typeExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customAppName,
                        onValueChange = { customAppName = it },
                        label = { Text(stringResource(R.string.hint_rpc_name)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text(stringResource(R.string.hint_override_details)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = state,
                        onValueChange = { state = it },
                        label = { Text(stringResource(R.string.hint_override_state)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = largeKey,
                        onValueChange = { largeKey = it },
                        label = { Text(stringResource(R.string.hint_override_large_key)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            val id = largeKey.trim()
                            val appIdForImg = activeAppId()
                            if (id.isNotEmpty() && !id.contains("{")) {
                                val url = if (id.startsWith("http")) id else "https://cdn.discordapp.com/app-assets/$appIdForImg/$id.png"
                                AsyncDiscordImage(
                                    url = url,
                                    contentDescription = largeText.ifBlank { null },
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                )
                            }
                        },
                        trailingIcon = {
                            IconButton(onClick = { fetchAssets("large") }) {
                                if (isLoadingAssets && showAssetSelectorFor == null) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = DiscordDarkPrimary)
                                } else {
                                    Icon(Icons.Default.Search, contentDescription = stringResource(R.string.cd_fetch_assets))
                                }
                            }
                        }
                    )
                    OutlinedTextField(
                        value = largeText,
                        onValueChange = { largeText = it },
                        label = { Text(stringResource(R.string.hint_override_large_text)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = smallKey,
                        onValueChange = { smallKey = it },
                        label = { Text(stringResource(R.string.hint_override_small_key)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            val id = smallKey.trim()
                            val appIdForImg = activeAppId()
                            if (id.isNotEmpty() && !id.contains("{")) {
                                val url = if (id.startsWith("http")) id else "https://cdn.discordapp.com/app-assets/$appIdForImg/$id.png"
                                AsyncDiscordImage(
                                    url = url,
                                    contentDescription = smallText.ifBlank { null },
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                )
                            }
                        },
                        trailingIcon = {
                            IconButton(onClick = { fetchAssets("small") }) {
                                if (isLoadingAssets && showAssetSelectorFor == null) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = DiscordDarkPrimary)
                                } else {
                                    Icon(Icons.Default.Search, contentDescription = stringResource(R.string.cd_fetch_assets))
                                }
                            }
                        }
                    )
                    OutlinedTextField(
                        value = smallText,
                        onValueChange = { smallText = it },
                        label = { Text(stringResource(R.string.hint_override_small_text)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.section_buttons),
                        color = DiscordDarkPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = button1Label,
                            onValueChange = { button1Label = it },
                            label = { Text(stringResource(R.string.hint_btn1_label)) },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = button1Url,
                            onValueChange = { button1Url = it },
                            label = { Text(stringResource(R.string.hint_btn1_url)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = button2Label,
                            onValueChange = { button2Label = it },
                            label = { Text(stringResource(R.string.hint_btn2_label)) },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = button2Url,
                            onValueChange = { button2Url = it },
                            label = { Text(stringResource(R.string.hint_btn2_url)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val effectiveAppId = overrideAppId.ifBlank {
                            sharedPref.getString("appId", "").orEmpty()
                        }
                        val newPresence = PresenceData(
                            appId = effectiveAppId,
                            name = customAppName,
                            details = details,
                            state = state,
                            largeImageKey = largeKey,
                            largeImageText = largeText,
                            smallImageKey = smallKey,
                            smallImageText = smallText,
                            activityType = type,
                            partySize = null,
                            partyMax = null,
                            button1Label = button1Label,
                            button1Url = button1Url,
                            button2Label = button2Label,
                            button2Url = button2Url,
                            timestampStart = System.currentTimeMillis(),
                            timestampEnd = null
                        )
                        val newOverride = AppOverride(editingApp.packageName, editingApp.name, newPresence)
                        val updated = overrides.filter { it.packageName != editingApp.packageName } + newOverride
                        overrides = updated
                        sharedPref.edit { putString("app_overrides", gson.toJson(updated)) }
                        if (RpcService.isRunning) {
                            context.startService(
                                Intent(context, RpcService::class.java).apply {
                                    action = RpcService.ACTION_REFRESH_OVERRIDES
                                }
                            )
                        }
                        showDialog = false
                    }
                ) {
                    Text(stringResource(R.string.btn_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }

    val currentAssets = assetMap
    val selectorTarget = showAssetSelectorFor
    if (selectorTarget != null && currentAssets != null) {
        val currentAppId = activeAppId()
        AlertDialog(
            onDismissRequest = { showAssetSelectorFor = null },
            title = { Text(stringResource(R.string.title_select_asset), color = DiscordDarkText) },
            containerColor = DiscordDarkSurface,
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    currentAssets.forEach { (name, id) ->
                        Surface(
                            onClick = {
                                if (selectorTarget == "large") {
                                    largeKey = id
                                } else {
                                    smallKey = id
                                }
                                showAssetSelectorFor = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = DiscordDarkSecondary
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (id.isNotEmpty()) {
                                    AsyncDiscordImage(
                                        url = "https://cdn.discordapp.com/app-assets/$currentAppId/$id.png",
                                        contentDescription = name,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black.copy(alpha = 0.2f))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(DiscordDarkBorder),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = stringResource(R.string.ts_none),
                                            fontSize = 10.sp,
                                            color = DiscordDarkTextMuted
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Text(
                                    text = name,
                                    color = DiscordDarkText,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
private fun AppItem(app: AppInfo, onClick: () -> Unit) {
    val iconBitmap = remember(app.packageName) { app.icon.toBitmap().asImageBitmap() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            bitmap = iconBitmap,
            contentDescription = null,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
        )
        Spacer(Modifier.width(16.dp))
        Column {
            Text(app.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(app.packageName, color = DiscordDarkTextMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun PermissionWarning(onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = DiscordWarningSurface),
        border = BorderStroke(1.dp, DiscordWarningBorder),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.title_usage_permission),
                color = DiscordDarkText,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.desc_usage_permission),
                color = DiscordDarkTextMuted,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onClick,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DiscordRed),
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(stringResource(R.string.btn_grant_permission))
            }
        }
    }
}

fun hasUsageStatsPermission(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        @Suppress("DEPRECATION")
        appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    }
    return if (mode == AppOpsManager.MODE_DEFAULT) {
        context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
    } else {
        mode == AppOpsManager.MODE_ALLOWED
    }
}

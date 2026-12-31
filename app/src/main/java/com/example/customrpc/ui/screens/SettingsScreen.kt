package com.example.customrpc.ui.screens

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.SharedPreferences
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.customrpc.AppIdCheckResult
import com.example.customrpc.BackgroundPermissionHelper
import com.example.customrpc.ui.theme.DiscordGreen
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.os.LocaleListCompat
import com.example.customrpc.HttpClient
import com.example.customrpc.PresenceData
import com.example.customrpc.R
import com.example.customrpc.RpcService
import com.example.customrpc.RpcValidation
import com.example.customrpc.ui.components.AsyncDiscordImage
import com.example.customrpc.ui.components.PresencePreview
import com.example.customrpc.ui.theme.DiscordDarkBackground
import com.example.customrpc.ui.theme.DiscordDarkBorder
import com.example.customrpc.ui.theme.DiscordDarkPrimary
import com.example.customrpc.ui.theme.DiscordDarkSecondary
import com.example.customrpc.ui.theme.DiscordDarkSurface
import com.example.customrpc.ui.theme.DiscordDarkText
import com.example.customrpc.ui.theme.DiscordDarkTextMuted
import com.example.customrpc.ui.theme.DiscordRed
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    sharedPref: SharedPreferences,
    onBack: () -> Unit,
    isConnected: Boolean,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val defaultAppName = stringResource(R.string.app_name)

    var appId by remember { mutableStateOf(sharedPref.getString("appId", "").orEmpty()) }
    var showAppIdError by remember { mutableStateOf(false) }
    var isVerifyingAppId by remember { mutableStateOf(false) }
    var appIdCheckResult by remember { mutableStateOf<AppIdCheckResult?>(null) }
    var isAppIdLocked by remember { mutableStateOf(RpcValidation.isValidDiscordAppId(appId)) }
    val coroutineScope = rememberCoroutineScope()
    var appName by remember {
        mutableStateOf(sharedPref.getString("appName", null)?.ifBlank { defaultAppName } ?: defaultAppName)
    }

    val languageOptions = listOf(
        "" to stringResource(R.string.lang_system),
        "en" to stringResource(R.string.lang_english),
        "id" to stringResource(R.string.lang_indonesian)
    )
    val currentLocaleTag = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore("-")
    var langExpanded by remember { mutableStateOf(false) }
    val selectedLangLabel = languageOptions.firstOrNull { (tag, _) ->
        tag == currentLocaleTag || (tag == "id" && currentLocaleTag == "in")
    }?.second ?: languageOptions.first().second

    var autoStartOnBoot by remember { mutableStateOf(sharedPref.getBoolean("autoStartOnBoot", true)) }
    var isBatteryUnrestricted by remember { mutableStateOf(BackgroundPermissionHelper.isBatteryOptimizationIgnored(context)) }
    var isNotifAllowed by remember { mutableStateOf(BackgroundPermissionHelper.isNotificationGranted(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isBatteryUnrestricted = BackgroundPermissionHelper.isBatteryOptimizationIgnored(context)
                isNotifAllowed = BackgroundPermissionHelper.isNotificationGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val statusItems = listOf(
        stringResource(R.string.status_choice_online),
        stringResource(R.string.status_choice_idle),
        stringResource(R.string.status_choice_dnd),
        stringResource(R.string.status_choice_invisible)
    )
    var statusExpanded by remember { mutableStateOf(false) }
    var statusSelection by remember {
        mutableIntStateOf(
            runCatching { sharedPref.getInt("userStatus", 0) }.getOrDefault(0).coerceIn(statusItems.indices)
        )
    }

    val activityItems = listOf(
        stringResource(R.string.activity_playing),
        stringResource(R.string.activity_streaming),
        stringResource(R.string.activity_listening),
        stringResource(R.string.activity_watching),
        stringResource(R.string.activity_custom),
        stringResource(R.string.activity_competing)
    )
    var typeExpanded by remember { mutableStateOf(false) }
    var typeSelection by remember {
        mutableIntStateOf(sharedPref.getInt("activityType", 0).coerceIn(activityItems.indices))
    }

    var details by remember { mutableStateOf(sharedPref.getString("details", "").orEmpty()) }
    var state by remember { mutableStateOf(sharedPref.getString("state", "").orEmpty()) }
    var partySize by remember { mutableStateOf(sharedPref.getString("partySize", "").orEmpty()) }
    var partyMax by remember { mutableStateOf(sharedPref.getString("partyMax", "").orEmpty()) }

    var largeImageKey by remember { mutableStateOf(sharedPref.getString("largeImageKey", "").orEmpty()) }
    var largeImageName by remember { mutableStateOf(sharedPref.getString("largeImageName", "").orEmpty()) }
    var largeImageText by remember { mutableStateOf(sharedPref.getString("largeImageText", "").orEmpty()) }

    var smallImageKey by remember { mutableStateOf(sharedPref.getString("smallImageKey", "").orEmpty()) }
    var smallImageName by remember { mutableStateOf(sharedPref.getString("smallImageName", "").orEmpty()) }
    var smallImageText by remember { mutableStateOf(sharedPref.getString("smallImageText", "").orEmpty()) }

    var btn1Text by remember { mutableStateOf(sharedPref.getString("btn1Text", "").orEmpty()) }
    var btn1Url by remember { mutableStateOf(sharedPref.getString("btn1Url", "").orEmpty()) }
    var btn2Text by remember { mutableStateOf(sharedPref.getString("btn2Text", "").orEmpty()) }
    var btn2Url by remember { mutableStateOf(sharedPref.getString("btn2Url", "").orEmpty()) }
    var streamingUrl by remember { mutableStateOf(sharedPref.getString("streamingUrl", "").orEmpty()) }

    val tsItems = listOf(
        stringResource(R.string.ts_none),
        stringResource(R.string.ts_elapsed),
        stringResource(R.string.ts_local),
        stringResource(R.string.ts_custom)
    )
    var tsExpanded by remember { mutableStateOf(false) }
    var tsSelection by remember {
        mutableIntStateOf(sharedPref.getInt("timestampMode", 2).coerceIn(tsItems.indices))
    }

    var customStartTime by remember { mutableStateOf(sharedPref.getLong("customStartTime", 0L).takeIf { it != 0L }) }
    var customEndTime by remember { mutableStateOf(sharedPref.getLong("customEndTime", 0L).takeIf { it != 0L }) }

    var isLoadingAssets by remember { mutableStateOf(false) }
    var assetMap by remember { mutableStateOf<Map<String, String>?>(null) }
    var showAssetSelectorFor by remember { mutableStateOf<String?>(null) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    val recentAppIds = remember {
        sharedPref.getStringSet("recentAppIds", emptySet())?.toList().orEmpty()
    }
    var recentAppLabels by remember {
        val parsed = runCatching {
            val json = JSONObject(sharedPref.getString("recentAppLabels", "{}") ?: "{}")
            buildMap {
                json.keys().forEach { key -> put(key, json.optString(key)) }
            }
        }.getOrDefault(emptyMap())
        mutableStateOf(parsed)
    }
    val noneOptionLabel = stringResource(R.string.option_none)

    fun fetchAssets(target: String) {
        val currentAppId = appId.trim()
        if (!RpcValidation.isValidDiscordAppId(currentAppId)) {
            Toast.makeText(context, context.getString(R.string.err_invalid_app_id), Toast.LENGTH_SHORT).show()
            return
        }
        if (assetMap != null) {
            showAssetSelectorFor = target
            return
        }
        isLoadingAssets = true
        // Public endpoint — no user Authorization header required.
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_configuration), fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = DiscordDarkText
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DiscordDarkBackground,
                    titleContentColor = DiscordDarkText
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            BottomAppBar(containerColor = DiscordDarkSurface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.btn_cancel), color = DiscordDarkTextMuted)
                    }
                    Button(
                        onClick = {
                            if (!RpcValidation.isValidDiscordAppId(appId) || appIdCheckResult is AppIdCheckResult.NotFound) {
                                showAppIdError = true
                                val msgRes = if (appIdCheckResult is AppIdCheckResult.NotFound) {
                                    R.string.err_app_id_not_found
                                } else {
                                    R.string.err_invalid_app_id
                                }
                                Toast.makeText(context, context.getString(msgRes), Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            sharedPref.edit {
                                putString("appId", appId.trim())
                                putString("appName", appName)
                                putInt("userStatus", statusSelection)
                                putInt("activityType", typeSelection)
                                putString("details", details)
                                putString("state", state)
                                putString("partySize", partySize)
                                putString("partyMax", partyMax)
                                putString("largeImageKey", largeImageKey)
                                putString("largeImageName", largeImageName)
                                putString("largeImageText", largeImageText)
                                putString("smallImageKey", smallImageKey)
                                putString("smallImageName", smallImageName)
                                putString("smallImageText", smallImageText)
                                putString("btn1Text", btn1Text)
                                putString("btn1Url", btn1Url)
                                putString("btn2Text", btn2Text)
                                putString("btn2Url", btn2Url)
                                putLong("customStartTime", customStartTime ?: 0L)
                                putLong("customEndTime", customEndTime ?: 0L)
                                putInt("timestampMode", tsSelection)
                                putString("streamingUrl", streamingUrl)
                                putBoolean("autoStartOnBoot", autoStartOnBoot)

                                if (appId.isNotBlank()) {
                                    val cleanId = appId.trim()
                                    val label = appName.trim().ifBlank { defaultAppName }
                                    val updatedLabels = recentAppLabels + (cleanId to label)
                                    val labelsJson = JSONObject().apply {
                                        updatedLabels.forEach { (k, v) -> put(k, v) }
                                    }
                                    putStringSet("recentAppIds", recentAppIds.toMutableSet().apply { add(cleanId) })
                                    putString("recentAppLabels", labelsJson.toString())
                                }
                            }

                            if (isConnected) {
                                val statusStr = when (statusSelection) {
                                    1 -> "idle"
                                    2 -> "dnd"
                                    3 -> "invisible"
                                    else -> "online"
                                }
                                val start = when (tsSelection) {
                                    1 -> System.currentTimeMillis()
                                    2 -> Calendar.getInstance().apply {
                                        set(Calendar.HOUR_OF_DAY, 0)
                                        set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0)
                                    }.timeInMillis
                                    3 -> customStartTime
                                    else -> null
                                }
                                val end = if (tsSelection == 3) customEndTime else null

                                val presenceData = PresenceData(
                                    appId = appId.trim(),
                                    name = appName,
                                    details = details,
                                    state = state,
                                    largeImageKey = largeImageKey,
                                    largeImageText = largeImageText,
                                    smallImageKey = smallImageKey,
                                    smallImageText = smallImageText,
                                    activityType = typeSelection,
                                    partySize = partySize.toIntOrNull(),
                                    partyMax = partyMax.toIntOrNull(),
                                    button1Label = btn1Text,
                                    button1Url = btn1Url,
                                    button2Label = btn2Text,
                                    button2Url = btn2Url,
                                    timestampStart = start,
                                    timestampEnd = end,
                                    userStatus = statusStr,
                                    streamingUrl = streamingUrl
                                )
                                val intent = Intent(context, RpcService::class.java).apply {
                                    action = RpcService.ACTION_UPDATE_PRESENCE
                                    putExtra(RpcService.EXTRA_PRESENCE_DATA, presenceData)
                                }
                                context.startService(intent)
                                Toast.makeText(context, context.getString(R.string.msg_rpc_updated), Toast.LENGTH_SHORT).show()
                            }
                            onBack()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DiscordDarkPrimary)
                    ) {
                        Text(stringResource(R.string.btn_save_apply), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.label_live_preview),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DiscordDarkTextMuted
                )
                PresencePreview(
                    appId = appId.trim(),
                    appName = appName,
                    type = typeSelection,
                    details = details,
                    state = state,
                    largeImageKey = largeImageKey,
                    largeImageText = largeImageText,
                    smallImageKey = smallImageKey,
                    smallImageText = smallImageText,
                    timestampMode = tsSelection,
                    startTime = customStartTime,
                    endTime = customEndTime
                )
            }

            SettingsSectionCard(title = stringResource(R.string.section_general)) {
                ExposedDropdownMenuBox(
                    expanded = langExpanded,
                    onExpandedChange = { langExpanded = !langExpanded }
                ) {
                    OutlinedTextField(
                        readOnly = true,
                        value = selectedLangLabel,
                        onValueChange = {},
                        label = { Text(stringResource(R.string.label_language)) },
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = langExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = langExpanded,
                        onDismissRequest = { langExpanded = false }
                    ) {
                        languageOptions.forEach { (tag, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    langExpanded = false
                                    val locales = if (tag.isEmpty()) {
                                        LocaleListCompat.getEmptyLocaleList()
                                    } else {
                                        LocaleListCompat.forLanguageTags(tag)
                                    }
                                    AppCompatDelegate.setApplicationLocales(locales)
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.label_auto_start_boot),
                            color = DiscordDarkText,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp
                        )
                        Text(
                            text = stringResource(R.string.desc_auto_start_boot),
                            color = DiscordDarkTextMuted,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = autoStartOnBoot,
                        onCheckedChange = { autoStartOnBoot = it }
                    )
                }
            }

            SettingsSectionCard(title = stringResource(R.string.section_background_access)) {
                PermissionRow(
                    title = stringResource(R.string.perm_battery_title),
                    subtitle = stringResource(
                        if (isBatteryUnrestricted) R.string.perm_battery_ok else R.string.perm_battery_needed
                    ),
                    isGranted = isBatteryUnrestricted,
                    actionLabel = stringResource(R.string.btn_allow),
                    onAction = {
                        if (!BackgroundPermissionHelper.requestIgnoreBatteryOptimizations(context)) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.msg_disable_opt_manually),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                )
                PermissionRow(
                    title = stringResource(R.string.perm_notif_title),
                    subtitle = stringResource(
                        if (isNotifAllowed) R.string.perm_notif_ok else R.string.perm_notif_needed
                    ),
                    isGranted = isNotifAllowed,
                    actionLabel = stringResource(R.string.btn_allow),
                    onAction = { BackgroundPermissionHelper.openNotificationSettings(context) }
                )
                PermissionRow(
                    title = stringResource(R.string.perm_autostart_title),
                    subtitle = stringResource(R.string.perm_autostart_desc),
                    isGranted = false,
                    actionLabel = stringResource(R.string.btn_open),
                    onAction = { BackgroundPermissionHelper.openOemAutostartOrAppSettings(context) }
                )
            }

            SettingsSectionCard(title = stringResource(R.string.section_discord_app)) {
                if (recentAppIds.isNotEmpty() && !isAppIdLocked) {
                    Column {
                        Text(
                            text = stringResource(R.string.label_recent_app_ids),
                            fontSize = 12.sp,
                            color = DiscordDarkTextMuted
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            recentAppIds.takeLast(3).reversed().forEach { id ->
                                val chipLabel = recentAppLabels[id]?.takeIf { it.isNotBlank() } ?: "${id.take(8)}…"
                                SuggestionChip(
                                    onClick = {
                                        appId = id
                                        recentAppLabels[id]?.takeIf { it.isNotBlank() }?.let { appName = it }
                                        isAppIdLocked = RpcValidation.isValidDiscordAppId(id)
                                        assetMap = null
                                        appIdCheckResult = null
                                        showAppIdError = false
                                    },
                                    label = { Text(chipLabel, maxLines = 1) },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = DiscordDarkSecondary,
                                        labelColor = DiscordDarkText
                                    )
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = appId,
                    onValueChange = {
                        if (!isAppIdLocked && !isConnected) {
                            appId = it.filter(Char::isDigit)
                            assetMap = null
                            appIdCheckResult = null
                            if (showAppIdError) showAppIdError = false
                        }
                    },
                    readOnly = isAppIdLocked || isConnected,
                    label = { Text(stringResource(R.string.hint_app_id)) },
                    isError = (showAppIdError && !RpcValidation.isValidDiscordAppId(appId)) ||
                        appIdCheckResult is AppIdCheckResult.NotFound,
                    trailingIcon = {
                        when {
                            isVerifyingAppId -> {
                                CircularProgressIndicator(
                                    modifier = Modifier
                                        .padding(end = 12.dp)
                                        .size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = DiscordDarkPrimary
                                )
                            }
                            isAppIdLocked -> {
                                TextButton(
                                    onClick = {
                                        isAppIdLocked = false
                                        appId = ""
                                        assetMap = null
                                        appIdCheckResult = null
                                        showAppIdError = false
                                    },
                                    enabled = !isConnected
                                ) {
                                    Text(
                                        text = stringResource(R.string.btn_reset),
                                        color = if (isConnected) DiscordDarkTextMuted else DiscordRed,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            RpcValidation.isValidDiscordAppId(appId) -> {
                                TextButton(
                                    onClick = {
                                        isVerifyingAppId = true
                                        appIdCheckResult = null
                                        coroutineScope.launch {
                                            val result = RpcValidation.verifyDiscordAppId(appId)
                                            appIdCheckResult = result
                                            isVerifyingAppId = false
                                            if (result is AppIdCheckResult.Valid) {
                                                isAppIdLocked = true
                                                recentAppLabels = recentAppLabels + (appId.trim() to result.appName)
                                                if (appName.isBlank() || appName == defaultAppName) {
                                                    appName = result.appName
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Text(
                                        text = stringResource(R.string.btn_verify_app_id),
                                        color = DiscordDarkPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    },
                    supportingText = {
                        when {
                            showAppIdError && !RpcValidation.isValidDiscordAppId(appId) ->
                                Text(stringResource(R.string.err_invalid_app_id), color = DiscordRed)
                            isVerifyingAppId ->
                                Text(stringResource(R.string.msg_verifying_app_id), color = DiscordDarkTextMuted)
                            appIdCheckResult is AppIdCheckResult.Valid ->
                                Text(
                                    text = stringResource(
                                        R.string.msg_app_id_verified,
                                        (appIdCheckResult as AppIdCheckResult.Valid).appName
                                    ),
                                    color = DiscordGreen
                                )
                            appIdCheckResult is AppIdCheckResult.NotFound ->
                                Text(stringResource(R.string.err_app_id_not_found), color = DiscordRed)
                            appIdCheckResult is AppIdCheckResult.NetworkError ->
                                Text(stringResource(R.string.err_app_id_check_network), color = DiscordDarkTextMuted)
                            isConnected ->
                                Text(stringResource(R.string.desc_app_id_locked_connected), color = DiscordDarkTextMuted)
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                TextButton(
                    onClick = {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, RpcValidation.DISCORD_DEV_PORTAL_URL.toUri())
                        )
                    }
                ) {
                    Text(stringResource(R.string.btn_open_dev_portal), color = DiscordDarkPrimary)
                }

                OutlinedTextField(
                    value = appName,
                    onValueChange = { appName = it },
                    label = { Text(stringResource(R.string.hint_app_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                ExposedDropdownMenuBox(
                    expanded = statusExpanded,
                    onExpandedChange = { statusExpanded = !statusExpanded }
                ) {
                    OutlinedTextField(
                        readOnly = true,
                        value = statusItems[statusSelection],
                        onValueChange = {},
                        label = { Text(stringResource(R.string.label_appearance_status)) },
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = statusExpanded,
                        onDismissRequest = { statusExpanded = false }
                    ) {
                        statusItems.forEachIndexed { index, option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    statusSelection = index
                                    statusExpanded = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = typeExpanded,
                    onExpandedChange = { typeExpanded = !typeExpanded }
                ) {
                    OutlinedTextField(
                        readOnly = true,
                        value = activityItems[typeSelection],
                        onValueChange = {},
                        label = { Text(stringResource(R.string.label_activity_type)) },
                        shape = RoundedCornerShape(12.dp),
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
                                    typeSelection = index
                                    typeExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            SettingsSectionCard(title = stringResource(R.string.section_details_timing)) {
                if (typeSelection != 4) {
                    val detailsLabel = if (typeSelection == 2) {
                        stringResource(R.string.hint_song_name)
                    } else {
                        stringResource(R.string.hint_details)
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text(detailsLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                val stateLabel = when (typeSelection) {
                    2 -> stringResource(R.string.hint_artist_name)
                    4 -> stringResource(R.string.hint_custom_status)
                    else -> stringResource(R.string.hint_state)
                }
                OutlinedTextField(
                    value = state,
                    onValueChange = { state = it },
                    label = { Text(stateLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (typeSelection == 1) {
                    OutlinedTextField(
                        value = streamingUrl,
                        onValueChange = { streamingUrl = it },
                        label = { Text(stringResource(R.string.hint_streaming_url)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (typeSelection != 4) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = partySize,
                            onValueChange = { partySize = it.filter(Char::isDigit) },
                            label = { Text(stringResource(R.string.hint_party_size)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = partyMax,
                            onValueChange = { partyMax = it.filter(Char::isDigit) },
                            label = { Text(stringResource(R.string.hint_party_max)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = tsExpanded,
                    onExpandedChange = { tsExpanded = !tsExpanded }
                ) {
                    OutlinedTextField(
                        readOnly = true,
                        value = tsItems[tsSelection],
                        onValueChange = {},
                        label = { Text(stringResource(R.string.label_timestamps)) },
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tsExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = tsExpanded,
                        onDismissRequest = { tsExpanded = false }
                    ) {
                        tsItems.forEachIndexed { index, option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    tsSelection = index
                                    tsExpanded = false
                                }
                            )
                        }
                    }
                }

                if (tsSelection == 3) {
                    val dateFormatter = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val cal = Calendar.getInstance()
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            TimePickerDialog(
                                                context,
                                                { _, h, min ->
                                                    customStartTime = Calendar.getInstance().apply {
                                                        set(y, m, d, h, min)
                                                    }.timeInMillis
                                                },
                                                cal.get(Calendar.HOUR_OF_DAY),
                                                cal.get(Calendar.MINUTE),
                                                true
                                            ).show()
                                        },
                                        cal.get(Calendar.YEAR),
                                        cal.get(Calendar.MONTH),
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    ).show()
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(stringResource(R.string.btn_pick_start))
                            }
                            if (customStartTime != null) {
                                IconButton(onClick = { customStartTime = null }) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = stringResource(R.string.cd_clear),
                                        tint = DiscordDarkTextMuted
                                    )
                                }
                            }
                        }
                        customStartTime?.let {
                            Text(dateFormatter.format(Date(it)), color = DiscordDarkTextMuted, fontSize = 12.sp)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val cal = Calendar.getInstance()
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            TimePickerDialog(
                                                context,
                                                { _, h, min ->
                                                    customEndTime = Calendar.getInstance().apply {
                                                        set(y, m, d, h, min)
                                                    }.timeInMillis
                                                },
                                                cal.get(Calendar.HOUR_OF_DAY),
                                                cal.get(Calendar.MINUTE),
                                                true
                                            ).show()
                                        },
                                        cal.get(Calendar.YEAR),
                                        cal.get(Calendar.MONTH),
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    ).show()
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(stringResource(R.string.btn_pick_end))
                            }
                            if (customEndTime != null) {
                                IconButton(onClick = { customEndTime = null }) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = stringResource(R.string.cd_clear),
                                        tint = DiscordDarkTextMuted
                                    )
                                }
                            }
                        }
                        customEndTime?.let {
                            Text(dateFormatter.format(Date(it)), color = DiscordDarkTextMuted, fontSize = 12.sp)
                        }
                    }
                }
            }

            SettingsSectionCard(title = stringResource(R.string.section_assets)) {
                OutlinedTextField(
                    value = largeImageName.ifBlank { largeImageKey },
                    onValueChange = {
                        largeImageKey = it
                        largeImageName = it
                    },
                    label = { Text(stringResource(R.string.hint_large_image_key)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        val id = largeImageKey.trim()
                        if (id.isNotEmpty()) {
                            val url = if (id.startsWith("http")) id else "https://cdn.discordapp.com/app-assets/${appId.trim()}/$id.png"
                            AsyncDiscordImage(
                                url = url,
                                contentDescription = largeImageText.ifBlank { null },
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                        }
                    },
                    trailingIcon = {
                        IconButton(onClick = { fetchAssets("large") }) {
                            if (isLoadingAssets && showAssetSelectorFor == null) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = DiscordDarkPrimary)
                            } else {
                                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.cd_fetch_assets))
                            }
                        }
                    }
                )
                OutlinedTextField(
                    value = largeImageText,
                    onValueChange = { largeImageText = it },
                    label = { Text(stringResource(R.string.hint_large_image_text)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = smallImageName.ifBlank { smallImageKey },
                    onValueChange = {
                        smallImageKey = it
                        smallImageName = it
                    },
                    label = { Text(stringResource(R.string.hint_small_image_key)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        val id = smallImageKey.trim()
                        if (id.isNotEmpty()) {
                            val url = if (id.startsWith("http")) id else "https://cdn.discordapp.com/app-assets/${appId.trim()}/$id.png"
                            AsyncDiscordImage(
                                url = url,
                                contentDescription = smallImageText.ifBlank { null },
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                        }
                    },
                    trailingIcon = {
                        IconButton(onClick = { fetchAssets("small") }) {
                            if (isLoadingAssets && showAssetSelectorFor == null) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = DiscordDarkPrimary)
                            } else {
                                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.cd_fetch_assets))
                            }
                        }
                    }
                )
                OutlinedTextField(
                    value = smallImageText,
                    onValueChange = { smallImageText = it },
                    label = { Text(stringResource(R.string.hint_small_image_text)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (typeSelection != 4) {
                SettingsSectionCard(title = stringResource(R.string.section_buttons)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = btn1Text,
                            onValueChange = { btn1Text = it },
                            label = { Text(stringResource(R.string.hint_btn1_label)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = btn1Url,
                            onValueChange = { btn1Url = it },
                            label = { Text(stringResource(R.string.hint_btn1_url)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = btn2Text,
                            onValueChange = { btn2Text = it },
                            label = { Text(stringResource(R.string.hint_btn2_label)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = btn2Url,
                            onValueChange = { btn2Url = it },
                            label = { Text(stringResource(R.string.hint_btn2_url)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            SettingsSectionCard(title = stringResource(R.string.section_account)) {
                OutlinedButton(
                    onClick = { showLogoutConfirm = true },
                    enabled = !isConnected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isConnected) DiscordDarkBorder else DiscordRed.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = stringResource(R.string.btn_logout),
                        color = if (isConnected) DiscordDarkTextMuted else DiscordRed,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (isConnected) {
                    Text(
                        text = stringResource(R.string.desc_logout_disconnect_first),
                        fontSize = 12.sp,
                        color = DiscordDarkTextMuted
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = DiscordDarkSurface,
            title = { Text(stringResource(R.string.dialog_logout_title), color = DiscordDarkText) },
            text = { Text(stringResource(R.string.dialog_logout_msg), color = DiscordDarkTextMuted) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        sharedPref.edit { putString("token", "") }
                        if (RpcService.isRunning) {
                            context.startService(
                                Intent(context, RpcService::class.java).apply { action = RpcService.ACTION_STOP }
                            )
                        }
                        onLogout()
                    }
                ) {
                    Text(stringResource(R.string.btn_logout), color = DiscordRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text(stringResource(R.string.btn_cancel), color = DiscordDarkTextMuted)
                }
            }
        )
    }

    val currentAssets = assetMap
    val selectorTarget = showAssetSelectorFor
    if (selectorTarget != null && currentAssets != null) {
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
                                    largeImageName = if (id.isEmpty()) "" else name
                                    largeImageKey = id
                                } else {
                                    smallImageName = if (id.isEmpty()) "" else name
                                    smallImageKey = id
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
                                        url = "https://cdn.discordapp.com/app-assets/${appId.trim()}/$id.png",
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
private fun PermissionRow(
    title: String,
    subtitle: String,
    isGranted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                color = DiscordDarkText,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp
            )
            Text(
                text = subtitle,
                color = DiscordDarkTextMuted,
                fontSize = 12.sp
            )
        }
        if (isGranted) {
            Surface(
                color = DiscordGreen.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = stringResource(R.string.status_ok),
                    color = DiscordGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        } else {
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    color = DiscordDarkPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = DiscordDarkSurface),
        border = BorderStroke(1.dp, DiscordDarkBorder),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = DiscordDarkPrimary
            )
            content()
        }
    }
}

package com.example.customrpc.ui.screens

import android.content.Intent
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Brush
import com.example.customrpc.ui.theme.DiscordDarkBackground
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.customrpc.AppIdCheckResult
import com.example.customrpc.ui.theme.DiscordGreen
import kotlinx.coroutines.launch
import org.json.JSONObject
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.core.net.toUri
import com.example.customrpc.R
import com.example.customrpc.RpcService
import com.example.customrpc.RpcValidation
import com.example.customrpc.ui.theme.DiscordDarkBorder
import com.example.customrpc.ui.theme.DiscordDarkPrimary
import com.example.customrpc.ui.theme.DiscordDarkSurface
import com.example.customrpc.ui.theme.DiscordDarkText
import com.example.customrpc.ui.theme.DiscordDarkTextMuted
import com.example.customrpc.ui.theme.DiscordRed

@Composable
fun AppSetupScreen(
    sharedPref: SharedPreferences,
    onSetupComplete: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val defaultAppName = stringResource(R.string.app_name)

    var appId by remember { mutableStateOf(sharedPref.getString("appId", "").orEmpty()) }
    var appName by remember {
        mutableStateOf(sharedPref.getString("appName", null)?.ifBlank { defaultAppName } ?: defaultAppName)
    }
    var showError by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<AppIdCheckResult?>(null) }
    var isAppIdLocked by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    val isAppIdValid = RpcValidation.isValidDiscordAppId(appId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to DiscordDarkPrimary.copy(alpha = 0.18f),
                        0.36f to DiscordDarkBackground,
                        1.0f to DiscordDarkBackground
                    )
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = DiscordDarkPrimary.copy(alpha = 0.18f),
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(
                text = stringResource(R.string.step_indicator, 2),
                color = DiscordDarkPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.title_app_setup),
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.desc_app_setup),
            fontSize = 14.sp,
            color = DiscordDarkTextMuted,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = DiscordDarkSurface),
            border = BorderStroke(1.dp, DiscordDarkBorder),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.title_app_setup_steps),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DiscordDarkText
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.desc_app_setup_steps),
                    fontSize = 13.sp,
                    color = DiscordDarkTextMuted,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, RpcValidation.DISCORD_DEV_PORTAL_URL.toUri())
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, DiscordDarkBorder)
                ) {
                    Text(stringResource(R.string.btn_open_dev_portal), color = DiscordDarkText)
                }
            }
        }

        Spacer(Modifier.height(20.dp))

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
                OutlinedTextField(
                    value = appId,
                    onValueChange = {
                        if (!isAppIdLocked) {
                            appId = it.filter(Char::isDigit)
                            checkResult = null
                            if (showError) showError = false
                        }
                    },
                    readOnly = isAppIdLocked,
                    label = { Text(stringResource(R.string.hint_app_id)) },
                    isError = (showError && !isAppIdValid) || checkResult is AppIdCheckResult.NotFound,
                    trailingIcon = {
                        when {
                            isVerifying -> {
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
                                        checkResult = null
                                        showError = false
                                    }
                                ) {
                                    Text(
                                        text = stringResource(R.string.btn_reset),
                                        color = DiscordRed,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            isAppIdValid -> {
                                TextButton(
                                    onClick = {
                                        isVerifying = true
                                        checkResult = null
                                        coroutineScope.launch {
                                            val result = RpcValidation.verifyDiscordAppId(appId)
                                            checkResult = result
                                            isVerifying = false
                                            if (result is AppIdCheckResult.Valid) {
                                                isAppIdLocked = true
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
                            showError && !isAppIdValid -> Text(stringResource(R.string.err_invalid_app_id), color = DiscordRed)
                            isVerifying -> Text(stringResource(R.string.msg_verifying_app_id), color = DiscordDarkTextMuted)
                            checkResult is AppIdCheckResult.Valid -> Text(
                                text = stringResource(R.string.msg_app_id_verified, (checkResult as AppIdCheckResult.Valid).appName),
                                color = DiscordGreen
                            )
                            checkResult is AppIdCheckResult.NotFound -> Text(
                                text = stringResource(R.string.err_app_id_not_found),
                                color = DiscordRed
                            )
                            checkResult is AppIdCheckResult.NetworkError -> Text(
                                text = stringResource(R.string.err_app_id_check_network),
                                color = DiscordDarkTextMuted
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DiscordDarkPrimary,
                        unfocusedBorderColor = DiscordDarkBorder
                    )
                )

                OutlinedTextField(
                    value = appName,
                    onValueChange = { appName = it },
                    label = { Text(stringResource(R.string.hint_app_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DiscordDarkPrimary,
                        unfocusedBorderColor = DiscordDarkBorder
                    )
                )

                Button(
                    onClick = {
                        if (!isAppIdValid || checkResult is AppIdCheckResult.NotFound) {
                            showError = true
                            return@Button
                        }
                        val cleanAppId = appId.trim()
                        val finalAppName = appName.trim().ifBlank { defaultAppName }
                        val recent = sharedPref.getStringSet("recentAppIds", emptySet())?.toMutableSet() ?: mutableSetOf()
                        recent.add(cleanAppId)
                        val labelsJson = runCatching {
                            JSONObject(sharedPref.getString("recentAppLabels", "{}") ?: "{}")
                        }.getOrDefault(JSONObject())
                        labelsJson.put(cleanAppId, finalAppName)
                        sharedPref.edit {
                            putString("appId", cleanAppId)
                            putString("appName", finalAppName)
                            putStringSet("recentAppIds", recent)
                            putString("recentAppLabels", labelsJson.toString())
                        }
                        onSetupComplete()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DiscordDarkPrimary)
                ) {
                    Text(
                        text = stringResource(R.string.btn_continue_dashboard),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        TextButton(
            onClick = {
                sharedPref.edit { putString("token", "") }
                if (RpcService.isRunning) {
                    val stopIntent = Intent(context, RpcService::class.java).apply {
                        action = RpcService.ACTION_STOP
                    }
                    context.startService(stopIntent)
                }
                onLogout()
            }
        ) {
            Text(stringResource(R.string.btn_logout), color = DiscordDarkTextMuted)
        }
    }
}

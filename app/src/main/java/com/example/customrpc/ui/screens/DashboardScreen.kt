package com.example.customrpc.ui.screens

import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.customrpc.ui.theme.DiscordAccentViolet
import com.example.customrpc.ui.theme.DiscordDarkBackground
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.customrpc.ConnectionStatus
import com.example.customrpc.R
import com.example.customrpc.RpcService
import com.example.customrpc.RpcValidation
import com.example.customrpc.ui.components.PresencePreview
import com.example.customrpc.ui.theme.DiscordDarkBorder
import com.example.customrpc.ui.theme.DiscordDarkPrimary
import com.example.customrpc.ui.theme.DiscordDarkSecondary
import com.example.customrpc.ui.theme.DiscordDarkSurface
import com.example.customrpc.ui.theme.DiscordDarkText
import com.example.customrpc.ui.theme.DiscordDarkTextMuted
import com.example.customrpc.ui.theme.DiscordGreen
import com.example.customrpc.ui.theme.DiscordRed
import com.example.customrpc.ui.theme.DiscordWarningBorder
import com.example.customrpc.ui.theme.DiscordWarningSurface
import com.example.customrpc.ui.theme.DiscordYellow
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class StatusParticle(
    val angle: Float,
    val radiusOffset: Float,
    val size: Float,
    val speed: Float,
    val alpha: Float,
    val randomSeed: Float
)

@Composable
fun DashboardScreen(
    sharedPref: SharedPreferences,
    status: ConnectionStatus,
    isNetworkAvailable: Boolean,
    onNavigateSettings: () -> Unit,
    onNavigateAbout: () -> Unit,
    onNavigateOverrides: () -> Unit,
    onNavigateAppSetup: () -> Unit
) {
    val context = LocalContext.current
    val powerManager = remember(context) { context.getSystemService(PowerManager::class.java) }

    fun checkBatteryOptimized(): Boolean =
        powerManager != null && !powerManager.isIgnoringBatteryOptimizations(context.packageName)

    var isBatteryOptimized by remember { mutableStateOf(checkBatteryOptimized()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isBatteryOptimized = checkBatteryOptimized()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isConnected = status.isConnected
    val isConnecting = status.isConnecting
    val statusDetail = status.formatMessage(context)

    val statusColor by animateColorAsState(
        targetValue = when {
            isConnected -> DiscordGreen
            isConnecting -> DiscordYellow
            else -> DiscordDarkPrimary
        },
        animationSpec = tween(450),
        label = "statusColor"
    )

    val ambientGlowColor by animateColorAsState(
        targetValue = when {
            isConnected -> DiscordGreen.copy(alpha = 0.22f)
            isConnecting -> DiscordYellow.copy(alpha = 0.18f)
            !isNetworkAvailable -> DiscordRed.copy(alpha = 0.16f)
            else -> DiscordDarkPrimary.copy(alpha = 0.16f)
        },
        animationSpec = tween(600),
        label = "ambientGlow"
    )

    fun toggleConnection() {
        if (isConnected || isConnecting) {
            val intent = Intent(context, RpcService::class.java).apply {
                action = RpcService.ACTION_STOP
            }
            context.startService(intent)
        } else {
            if (!isNetworkAvailable) {
                Toast.makeText(
                    context,
                    context.getString(R.string.msg_action_requires_internet),
                    Toast.LENGTH_SHORT
                ).show()
                return
            }
            val token = sharedPref.getString("token", "").orEmpty()
            val currentAppId = sharedPref.getString("appId", "").orEmpty()
            if (!RpcValidation.isValidDiscordAppId(currentAppId)) {
                Toast.makeText(
                    context,
                    context.getString(R.string.msg_no_app_id),
                    Toast.LENGTH_SHORT
                ).show()
                onNavigateAppSetup()
                return
            }
            if (token.isNotBlank()) {
                val intent = Intent(context, RpcService::class.java).apply {
                    action = RpcService.ACTION_START
                    putExtra(RpcService.EXTRA_TOKEN, token)
                    putExtra(
                        RpcService.EXTRA_APP_NAME,
                        sharedPref.getString("appName", "")?.ifBlank { context.getString(R.string.app_name) }
                    )
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }

    val defaultAppName = stringResource(R.string.app_name)
    val appId = sharedPref.getString("appId", "").orEmpty()
    val hasValidAppId = RpcValidation.isValidDiscordAppId(appId)
    val appName = sharedPref.getString("appName", null)?.ifBlank { defaultAppName } ?: defaultAppName
    val type = sharedPref.getInt("activityType", 0)
    val details = sharedPref.getString("details", "").orEmpty()
    val state = sharedPref.getString("state", "").orEmpty()
    val largeKey = sharedPref.getString("largeImageKey", "").orEmpty()
    val largeImageText = sharedPref.getString("largeImageText", "").orEmpty()
    val smallKey = sharedPref.getString("smallImageKey", "").orEmpty()
    val smallImageText = sharedPref.getString("smallImageText", "").orEmpty()
    val tsMode = sharedPref.getInt("timestampMode", 2)
    val startTime = sharedPref.getLong("customStartTime", 0L).takeIf { it != 0L }
    val endTime = sharedPref.getLong("customEndTime", 0L).takeIf { it != 0L }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to ambientGlowColor,
                        0.38f to DiscordDarkBackground,
                        1.0f to DiscordDarkBackground
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.ic_app_logo_new),
                    contentDescription = stringResource(R.string.cd_app_logo),
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = DiscordDarkText
                    )
                    Text(
                        text = stringResource(R.string.title_dashboard),
                        fontSize = 12.sp,
                        color = DiscordDarkTextMuted
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(
                    onClick = onNavigateSettings,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = DiscordDarkSurface,
                        contentColor = DiscordDarkText
                    )
                ) {
                    Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.cd_settings))
                }
                FilledTonalIconButton(
                    onClick = onNavigateAbout,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = DiscordDarkSurface,
                        contentColor = DiscordDarkText
                    )
                ) {
                    Icon(Icons.Default.Info, contentDescription = stringResource(R.string.cd_about))
                }
            }
        }

        if (!hasValidAppId) {
            WarningBanner(
                title = stringResource(R.string.title_app_id_required),
                subtitle = stringResource(R.string.desc_app_id_required),
                onClick = onNavigateAppSetup
            )
        }

        if (isBatteryOptimized) {
            WarningBanner(
                title = stringResource(R.string.desc_battery_opt),
                subtitle = stringResource(R.string.desc_battery_opt_fix),
                onClick = {
                    runCatching {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = "package:${context.packageName}".toUri()
                        }
                        context.startActivity(intent)
                    }.onFailure {
                        Toast.makeText(
                            context,
                            context.getString(R.string.msg_disable_opt_manually),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            )
        }

        if (!isNetworkAvailable) {
            WarningBanner(
                title = stringResource(R.string.status_no_internet),
                subtitle = stringResource(R.string.msg_no_internet_warning),
                onClick = null
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            val particles = remember {
                List(72) {
                    StatusParticle(
                        angle = Random.nextFloat() * 360f,
                        radiusOffset = (Random.nextFloat() - 0.5f) * 32f,
                        size = Random.nextFloat() * 2.2f + 1f,
                        speed = Random.nextFloat() * 0.7f + 0.4f,
                        alpha = Random.nextFloat() * 0.55f + 0.2f,
                        randomSeed = Random.nextFloat() * 1000f
                    )
                }
            }

            var time by remember { mutableFloatStateOf(0f) }
            var orbitAngle by remember { mutableFloatStateOf(0f) }
            var animationIntensity by remember { mutableFloatStateOf(0f) }

            val pulseProgress: Float
            val breatheAlpha: Float
            val connectingSweep: Float
            if (isConnected || isConnecting) {
                val infiniteTransition = rememberInfiniteTransition(label = "statusPulse")
                pulseProgress = infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 2400, easing = LinearOutSlowInEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "pulseProgress"
                ).value
                breatheAlpha = infiniteTransition.animateFloat(
                    initialValue = 0.35f,
                    targetValue = 0.85f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "breatheAlpha"
                ).value
                connectingSweep = infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1400, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "connectingSweep"
                ).value
            } else {
                pulseProgress = 0f
                breatheAlpha = 0.25f
                connectingSweep = 0f
            }

            LaunchedEffect(isConnected, isConnecting) {
                val targetIntensity = when {
                    isConnecting -> 1f
                    isConnected -> 0.6f
                    else -> 0f
                }
                animate(
                    initialValue = animationIntensity,
                    targetValue = targetIntensity,
                    animationSpec = tween(600, easing = FastOutSlowInEasing)
                ) { value, _ ->
                    animationIntensity = value
                }
            }

            LaunchedEffect(isConnected, isConnecting) {
                if (!isConnected && !isConnecting) return@LaunchedEffect
                var lastFrameTime = withFrameMillis { it }
                while (true) {
                    val nextFrameTime = withFrameMillis { it }
                    val dt = ((nextFrameTime - lastFrameTime) / 1000f).coerceAtMost(0.1f)
                    lastFrameTime = nextFrameTime
                    time += dt
                    val angularSpeed = if (isConnecting) 32f else 9f
                    orbitAngle = (orbitAngle + dt * angularSpeed) % 360f
                }
            }

            Canvas(
                modifier = Modifier
                    .size(236.dp)
                    .clip(CircleShape)
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val center = Offset(cx, cy)
                val radius = (size.minDimension / 2f) - 28.dp.toPx()

                if (isConnected) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(statusColor.copy(alpha = 0.22f), Color.Transparent),
                            center = center,
                            radius = radius + 28.dp.toPx()
                        ),
                        radius = radius + 28.dp.toPx(),
                        center = center
                    )

                    val pulseRadius = radius + (26.dp.toPx() * pulseProgress)
                    val pulseAlpha = (1f - pulseProgress) * 0.48f
                    drawCircle(
                        color = statusColor.copy(alpha = pulseAlpha),
                        radius = pulseRadius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }

                // Subtle outer bezel ring (VPN shield style)
                drawCircle(
                    color = statusColor.copy(alpha = if (isConnected) 0.18f else 0.08f),
                    radius = radius + 8.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(DiscordDarkSecondary, DiscordDarkSurface),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )

                val ringAlpha = when {
                    isConnected -> breatheAlpha
                    isConnecting -> 0.45f
                    else -> 0.30f
                }
                drawCircle(
                    color = statusColor.copy(alpha = ringAlpha),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 2.5.dp.toPx())
                )

                if (isConnecting) {
                    drawArc(
                        color = statusColor,
                        startAngle = connectingSweep,
                        sweepAngle = 95f,
                        useCenter = false,
                        topLeft = Offset(cx - radius, cy - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                particles.forEach { p ->
                    val movementX = sin(time * p.speed + p.randomSeed) * 8.dp.toPx() * animationIntensity
                    val movementY = cos(time * p.speed * 0.8f + p.randomSeed * 0.5f) * 8.dp.toPx() * animationIntensity

                    val currentAngle = p.angle + (orbitAngle * p.speed)
                    val rad = Math.toRadians(currentAngle.toDouble())
                    val r = radius + p.radiusOffset.dp.toPx()
                    val px = cx + (r * cos(rad)).toFloat() + movementX
                    val py = cy + (r * sin(rad)).toFloat() + movementY

                    val particleAlpha = if (isConnected) {
                        (p.alpha * (0.65f + 0.35f * sin(time * 2f + p.randomSeed))).coerceIn(0.15f, 0.9f)
                    } else {
                        p.alpha
                    }

                    drawCircle(
                        color = statusColor,
                        radius = p.size.dp.toPx(),
                        center = Offset(px, py),
                        alpha = particleAlpha
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 36.dp)
            ) {
                val headline = when {
                    isConnected -> stringResource(R.string.status_online)
                    isConnecting -> stringResource(R.string.status_connecting)
                    !isNetworkAvailable -> stringResource(R.string.status_no_internet)
                    else -> stringResource(R.string.status_offline)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (isConnected) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(statusColor.copy(alpha = breatheAlpha))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = headline,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = DiscordDarkText
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (isConnected) {
                    var heartbeatScale by remember { mutableFloatStateOf(1f) }
                    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

                    LaunchedEffect(status.lastHeartbeatAt) {
                        if (status.lastHeartbeatAt > 0L) {
                            animate(1f, 1.3f, animationSpec = tween(140)) { v, _ -> heartbeatScale = v }
                            animate(1.3f, 1f, animationSpec = tween(220)) { v, _ -> heartbeatScale = v }
                        }
                    }

                    LaunchedEffect(isConnected, status.lastHeartbeatAt) {
                        while (true) {
                            nowMillis = System.currentTimeMillis()
                            delay(1000L)
                        }
                    }

                    val pingColor = when {
                        status.latencyMs < 0L -> DiscordDarkTextMuted
                        status.latencyMs < 150L -> DiscordGreen
                        status.latencyMs < 350L -> DiscordYellow
                        else -> DiscordRed
                    }
                    val pingLabel = if (status.latencyMs >= 0L) {
                        stringResource(R.string.ping_value, status.latencyMs)
                    } else {
                        stringResource(R.string.ping_measuring)
                    }

                    Surface(
                        color = DiscordDarkSecondary,
                        border = BorderStroke(1.dp, DiscordDarkBorder),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = pingColor,
                                modifier = Modifier
                                    .size(12.dp)
                                    .scale(heartbeatScale)
                            )
                            Text(
                                text = pingLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DiscordDarkText
                            )
                        }
                    }

                    if (status.lastHeartbeatAt > 0L) {
                        val elapsedSec = ((nowMillis - status.lastHeartbeatAt) / 1000L).coerceAtLeast(0L)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (elapsedSec < 3L) {
                                stringResource(R.string.heartbeat_just_now)
                            } else {
                                stringResource(R.string.heartbeat_seconds_ago, elapsedSec)
                            },
                            fontSize = 11.sp,
                            color = DiscordDarkTextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Text(
                        text = statusDetail,
                        fontSize = 13.sp,
                        color = DiscordDarkTextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.label_active_preview),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DiscordDarkTextMuted
                )
                TextButton(onClick = onNavigateSettings) {
                    Text(
                        text = stringResource(R.string.btn_edit),
                        fontSize = 13.sp,
                        color = DiscordDarkPrimary
                    )
                }
            }
            if (hasValidAppId) {
                PresencePreview(
                    appId = appId,
                    appName = appName,
                    type = type,
                    details = details,
                    state = state,
                    largeImageKey = largeKey,
                    largeImageText = largeImageText,
                    smallImageKey = smallKey,
                    smallImageText = smallImageText,
                    timestampMode = tsMode,
                    startTime = startTime,
                    endTime = endTime
                )
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = DiscordDarkSurface),
                    border = BorderStroke(1.dp, DiscordDarkBorder),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.title_app_id_required),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DiscordDarkText
                        )
                        Text(
                            text = stringResource(R.string.desc_preview_need_app_id),
                            fontSize = 13.sp,
                            color = DiscordDarkTextMuted
                        )
                        TextButton(
                            onClick = onNavigateSettings,
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text(
                                text = stringResource(R.string.btn_go_to_settings),
                                color = DiscordDarkPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = DiscordDarkSurface),
            border = BorderStroke(1.dp, DiscordDarkBorder),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val ctaEnabled = hasValidAppId || isConnected || isConnecting
                val ctaBrush = when {
                    !ctaEnabled -> Brush.horizontalGradient(
                        listOf(DiscordDarkSecondary, DiscordDarkSecondary)
                    )
                    isConnected || isConnecting -> Brush.horizontalGradient(
                        listOf(DiscordRed, Color(0xFFB91C1C))
                    )
                    else -> Brush.horizontalGradient(
                        listOf(DiscordDarkPrimary, DiscordAccentViolet)
                    )
                }
                Button(
                    onClick = { toggleConnection() },
                    enabled = ctaEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = if (ctaEnabled) BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)) else BorderStroke(1.dp, DiscordDarkBorder),
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ctaBrush, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isConnected || isConnecting) Icons.Default.Close else Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = if (ctaEnabled) Color.White else DiscordDarkTextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isConnected || isConnecting) {
                                    stringResource(R.string.btn_stop_connection)
                                } else {
                                    stringResource(R.string.btn_start_connection)
                                },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (ctaEnabled) Color.White else DiscordDarkTextMuted
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onNavigateOverrides,
                    enabled = hasValidAppId,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = DiscordDarkSecondary.copy(alpha = if (hasValidAppId) 0.9f else 0.45f),
                        disabledContainerColor = DiscordDarkSecondary.copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (hasValidAppId) DiscordDarkPrimary.copy(alpha = 0.45f) else DiscordDarkBorder
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.List,
                        contentDescription = null,
                        tint = if (hasValidAppId) DiscordDarkPrimary else DiscordDarkTextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.btn_app_overrides),
                        color = if (hasValidAppId) DiscordDarkText else DiscordDarkTextMuted,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun WarningBanner(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = DiscordRed)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DiscordDarkText
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = DiscordDarkTextMuted
                )
            }
        }
    }

    if (onClick != null) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = DiscordWarningSurface),
            border = BorderStroke(1.dp, DiscordWarningBorder),
            shape = RoundedCornerShape(14.dp),
            onClick = onClick
        ) {
            content()
        }
    } else {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = DiscordWarningSurface),
            border = BorderStroke(1.dp, DiscordWarningBorder),
            shape = RoundedCornerShape(14.dp)
        ) {
            content()
        }
    }
}

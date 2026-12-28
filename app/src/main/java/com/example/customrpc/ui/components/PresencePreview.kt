package com.example.customrpc.ui.components

import android.graphics.BitmapFactory
import android.util.Log
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.customrpc.HttpClient
import com.example.customrpc.R
import com.example.customrpc.ui.theme.DiscordDarkBorder
import com.example.customrpc.ui.theme.DiscordDarkSurface
import com.example.customrpc.ui.theme.DiscordDarkText
import com.example.customrpc.ui.theme.DiscordDarkTextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val discordImageCache = LruCache<String, ImageBitmap>(24)

@Composable
fun AsyncDiscordImage(url: String, contentDescription: String?, modifier: Modifier) {
    var bitmap by remember(url) { mutableStateOf(discordImageCache.get(url)) }

    LaunchedEffect(url) {
        if (url.isBlank()) {
            bitmap = null
            return@LaunchedEffect
        }
        discordImageCache.get(url)?.let {
            bitmap = it
            return@LaunchedEffect
        }
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(url).build()
                HttpClient.shared.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val bytes = response.body?.bytes() ?: return@use null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()?.also {
                        discordImageCache.put(url, it)
                    }
                }
            }.onFailure { e ->
                Log.e("AsyncDiscordImage", "Failed to load image: ${e.message}")
            }.getOrNull()
        }
    }

    val loadedBitmap = bitmap
    if (loadedBitmap != null) {
        Image(
            bitmap = loadedBitmap,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier.background(Color.White.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center
        ) {
            if (url.isNotBlank()) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 1.5.dp,
                    color = DiscordDarkTextMuted
                )
            }
        }
    }
}

@Composable
fun PresencePreview(
    appId: String,
    appName: String,
    type: Int,
    details: String,
    state: String,
    largeImageKey: String,
    smallImageKey: String,
    largeImageText: String = "",
    smallImageText: String = "",
    timestampMode: Int = 0,
    startTime: Long? = null,
    endTime: Long? = null
) {
    val activityTypes = listOf(
        stringResource(R.string.preview_playing),
        stringResource(R.string.preview_streaming),
        stringResource(R.string.preview_listening),
        stringResource(R.string.preview_watching),
        stringResource(R.string.preview_custom),
        stringResource(R.string.preview_competing)
    )
    val typeText = activityTypes.getOrElse(type) { activityTypes.first() }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = DiscordDarkSurface),
        border = BorderStroke(1.dp, DiscordDarkBorder),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = typeText.uppercase(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = DiscordDarkTextMuted
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    val fallbackUrl = "https://cdn.discordapp.com/app-icons/1450458624806752470/bdd3cad40808a39d3e614fcbfceebf00.png"
                    val isLargeNone = largeImageKey.isBlank() || largeImageKey.equals("(none)", ignoreCase = true)
                    val largeUrl = when {
                        largeImageKey.startsWith("http") -> largeImageKey
                        !isLargeNone -> "https://cdn.discordapp.com/app-assets/$appId/$largeImageKey.png"
                        else -> fallbackUrl
                    }

                    AsyncDiscordImage(
                        url = largeUrl,
                        contentDescription = largeImageText.ifBlank { null },
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.2f))
                    )

                    val isSmallNone = smallImageKey.isBlank() || smallImageKey.equals("(none)", ignoreCase = true)
                    if (!isSmallNone) {
                        val smallUrl = if (smallImageKey.startsWith("http")) {
                            smallImageKey
                        } else {
                            "https://cdn.discordapp.com/app-assets/$appId/$smallImageKey.png"
                        }

                        AsyncDiscordImage(
                            url = smallUrl,
                            contentDescription = smallImageText.ifBlank { null },
                            modifier = Modifier
                                .size(24.dp)
                                .offset(x = 4.dp, y = 4.dp)
                                .clip(CircleShape)
                                .background(DiscordDarkSurface)
                                .padding(2.dp)
                                .clip(CircleShape)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = appName.ifBlank { stringResource(R.string.default_app_name) },
                        color = DiscordDarkText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (details.isNotBlank() && type != 4) {
                        Text(
                            text = details,
                            color = DiscordDarkText.copy(alpha = 0.82f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (state.isNotBlank()) {
                        Text(
                            text = state,
                            color = DiscordDarkText.copy(alpha = 0.82f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (type != 4) {
                        var nowMillis by remember(timestampMode) { mutableLongStateOf(System.currentTimeMillis()) }
                        val previewStartMillis = remember(timestampMode) { System.currentTimeMillis() }

                        LaunchedEffect(timestampMode, startTime, endTime) {
                            if (timestampMode !in 1..3) return@LaunchedEffect
                            while (true) {
                                nowMillis = System.currentTimeMillis()
                                delay(1000L)
                            }
                        }

                        val timeText = when (timestampMode) {
                            1 -> {
                                val elapsedSec = ((nowMillis - previewStartMillis) / 1000L).coerceAtLeast(0L)
                                val mins = elapsedSec / 60L
                                val secs = elapsedSec % 60L
                                stringResource(R.string.preview_elapsed)
                                    .replace("00:00", String.format(Locale.getDefault(), "%02d:%02d", mins, secs))
                            }
                            2 -> remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }.format(Date(nowMillis))
                            3 -> when {
                                endTime != null -> {
                                    val base = startTime?.coerceAtLeast(nowMillis) ?: nowMillis
                                    val diff = (endTime - base).coerceAtLeast(0L)
                                    val hours = diff / (1000L * 60L * 60L)
                                    val mins = (diff / (1000L * 60L)) % 60L
                                    stringResource(R.string.preview_time_left, hours, mins)
                                }
                                startTime != null -> {
                                    val elapsedSec = ((nowMillis - startTime) / 1000L).coerceAtLeast(0L)
                                    val mins = elapsedSec / 60L
                                    val secs = elapsedSec % 60L
                                    stringResource(R.string.preview_elapsed)
                                        .replace("00:00", String.format(Locale.getDefault(), "%02d:%02d", mins, secs))
                                }
                                else -> ""
                            }
                            else -> ""
                        }
                        if (timeText.isNotEmpty()) {
                            Text(
                                text = timeText,
                                color = DiscordDarkTextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

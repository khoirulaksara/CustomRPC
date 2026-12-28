package com.example.customrpc.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val DiscordDarkBackground = Color(0xFF12141A)
val DiscordDarkSurface = Color(0xFF1B1E27)
val DiscordDarkSecondary = Color(0xFF232734)
val DiscordDarkBorder = Color(0xFF2C3142)
val DiscordDarkPrimary = Color(0xFF5865F2)
val DiscordAccentViolet = Color(0xFF7C5CFC)
val DiscordDarkText = Color(0xFFF3F5F9)
val DiscordDarkTextMuted = Color(0xFF8E96AA)
val DiscordGreen = Color(0xFF10B981)
val DiscordYellow = Color(0xFFF59E0B)
val DiscordRed = Color(0xFFEF4444)
val DiscordWarningSurface = Color(0xFF2D1B22)
val DiscordWarningBorder = Color(0xFF5C2833)

private val DarkColorScheme = darkColorScheme(
    primary = DiscordDarkPrimary,
    onPrimary = Color.White,
    secondary = DiscordDarkSecondary,
    onSecondary = DiscordDarkText,
    tertiary = DiscordAccentViolet,
    onTertiary = Color.White,
    background = DiscordDarkBackground,
    onBackground = DiscordDarkText,
    surface = DiscordDarkSurface,
    onSurface = DiscordDarkText,
    surfaceVariant = DiscordDarkSecondary,
    onSurfaceVariant = DiscordDarkTextMuted,
    outline = DiscordDarkBorder,
    error = DiscordRed,
    onError = Color.White
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun CustomRPCTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = DarkColorScheme,
        shapes = AppShapes,
        content = content
    )
}

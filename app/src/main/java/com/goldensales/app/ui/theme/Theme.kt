package com.goldensales.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Gold = Color(0xFFC69A36)
val DarkGreen = Color(0xFF153C32)
val Background = Color(0xFFF7F7F2)
val MutedText = Color(0xFF7A857F)
val DangerRed = Color(0xFFD32F2F)
val OkGreen = Color(0xFF2E7D32)

private val LightColors = lightColorScheme(
    primary = DarkGreen,
    onPrimary = Color.White,
    secondary = Gold,
    onSecondary = Color.Black,
    background = Background,
    surface = Color.White,
    error = DangerRed,
)

private val DarkColors = darkColorScheme(
    primary = Gold,
    onPrimary = Color.Black,
    secondary = Color(0xFF8FBFAE),
    onSecondary = Color.Black,
    background = Color(0xFF0F1A16),
    surface = Color(0xFF17241F),
    error = Color(0xFFFF6B6B),
)

/** Follows the phone's light/dark setting. */
@Composable
fun GoldenSalesTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}

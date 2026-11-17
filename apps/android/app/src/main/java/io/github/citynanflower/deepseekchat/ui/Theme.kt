package io.github.citynanflower.deepseekchat.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF4D6BFE),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5EAFF),
    onPrimaryContainer = Color(0xFF10245C),
    secondary = Color(0xFF5F6B85),
    background = Color(0xFFF7F9FF),
    onBackground = Color(0xFF10131A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF10131A),
    surfaceVariant = Color(0xFFF0F3FA),
    onSurfaceVariant = Color(0xFF5B6478),
    outline = Color(0xFFD8DFEC),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8CA5FF),
    onPrimary = Color(0xFF0A1636),
    primaryContainer = Color(0xFF22366B),
    onPrimaryContainer = Color(0xFFDCE5FF),
    secondary = Color(0xFFB6C1DA),
    background = Color(0xFF0F1117),
    onBackground = Color(0xFFE8EBF2),
    surface = Color(0xFF171A21),
    onSurface = Color(0xFFE8EBF2),
    surfaceVariant = Color(0xFF20242D),
    onSurfaceVariant = Color(0xFFB6BECC),
    outline = Color(0xFF343B48),
    error = Color(0xFFFFB4AB),
)

@Composable
fun DeepSeekTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}

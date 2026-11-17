package io.github.citynanflower.deepseekchat.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** 对齐 Web 设计变量的颜色令牌。 */
@Immutable
data class DeepSeekColors(
    val brand: Color,
    val brandSoft: Color,
    val brandSoftBorder: Color,
    val background: Color,
    val surface: Color,
    val composerBackground: Color,
    val composerBorder: Color,
    val sidebar: Color,
    val sidebarItemActive: Color,
    val sidebarItemActiveText: Color,
    val bubbleUser: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textCaption: Color,
    val border: Color,
    val borderStrong: Color,
    val hover: Color,
    val active: Color,
    val codeBackground: Color,
    val codeBanner: Color,
    val inlineCode: Color,
    val danger: Color,
    val success: Color,
    val overlay: Color,
    val toast: Color,
    val onToast: Color,
    val shadow: Color,
)

val LightDeepSeekColors = DeepSeekColors(
    brand = Color(0xFF4D6BFE),
    brandSoft = Color(0xFFEDF3FE),
    brandSoftBorder = Color(0xFFB7C8FE),
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    composerBackground = Color(0xFFFFFFFF),
    composerBorder = Color(0x1F000000),
    sidebar = Color(0xFFF9FAFB),
    sidebarItemActive = Color(0xFFE4EDFD),
    sidebarItemActiveText = Color(0xFF3964FE),
    bubbleUser = Color(0xFFEDF3FE),
    textPrimary = Color(0xFF0F1115),
    textSecondary = Color(0xFF61666B),
    textTertiary = Color(0xFF81858C),
    textCaption = Color(0xFFADB2B8),
    border = Color(0x1A000000),
    borderStrong = Color(0x1F000000),
    hover = Color(0x0F263148),
    active = Color(0x1A263148),
    codeBackground = Color(0xFFF9FAFB),
    codeBanner = Color(0xFFF9FAFB),
    inlineCode = Color(0xFFEBEEF2),
    danger = Color(0xFFEC1313),
    success = Color(0xFF22C55E),
    overlay = Color(0x66000000),
    toast = Color(0xFF353638),
    onToast = Color.White,
    shadow = Color(0x14000000),
)

val DarkDeepSeekColors = DeepSeekColors(
    brand = Color(0xFF8CA5FF),
    brandSoft = Color(0xFF283248),
    brandSoftBorder = Color(0xFF485A86),
    background = Color(0xFF151517),
    surface = Color(0xFF1B1B1C),
    composerBackground = Color(0xFF2C2C2E),
    composerBorder = Color(0x3DFFFFFF),
    sidebar = Color(0xFF1B1B1C),
    sidebarItemActive = Color(0xFF353638),
    sidebarItemActiveText = Color(0xFFF9FAFB),
    bubbleUser = Color(0xFF2C2C2E),
    textPrimary = Color(0xFFF9FAFB),
    textSecondary = Color(0xFFCFD3D6),
    textTertiary = Color(0xFFADB2B8),
    textCaption = Color(0xFF81858C),
    border = Color(0x1FFFFFFF),
    borderStrong = Color(0x29FFFFFF),
    hover = Color(0x14FFFFFF),
    active = Color(0x24FFFFFF),
    codeBackground = Color(0xFF1B1B1C),
    codeBanner = Color(0xFF212123),
    inlineCode = Color(0xFF2C2C2E),
    danger = Color(0xFFF25A5A),
    success = Color(0xFF4ED17E),
    overlay = Color(0x99000000),
    toast = Color(0xFF43454A),
    onToast = Color.White,
    shadow = Color(0x66000000),
)

val LocalDeepSeekColors = staticCompositionLocalOf { LightDeepSeekColors }
val LocalFontScale = staticCompositionLocalOf { 1f }

@Composable
fun DeepSeekTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkDeepSeekColors else LightDeepSeekColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.brand,
            onPrimary = Color(0xFF0A1636),
            background = colors.background,
            surface = colors.surface,
            onBackground = colors.textPrimary,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.codeBackground,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.borderStrong,
            error = colors.danger,
        )
    } else {
        lightColorScheme(
            primary = colors.brand,
            onPrimary = Color.White,
            background = colors.background,
            surface = colors.surface,
            onBackground = colors.textPrimary,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.codeBackground,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.borderStrong,
            error = colors.danger,
        )
    }
    CompositionLocalProvider(LocalDeepSeekColors provides colors, LocalFontScale provides fontScale) {
        MaterialTheme(
            colorScheme = scheme,
            typography = deepSeekTypography(fontScale),
            content = content,
        )
    }
}

private fun deepSeekTypography(scale: Float): Typography {
    fun style(size: Int, weight: FontWeight = FontWeight.Normal, lineHeight: Int = size + 8) =
        TextStyle(
            fontSize = (size * scale).sp,
            lineHeight = (lineHeight * scale).sp,
            fontWeight = weight,
            fontFamily = FontFamily.Default,
        )
    return Typography(
        displayLarge = style(28, FontWeight.Bold, 38),
        headlineMedium = style(24, FontWeight.SemiBold, 32),
        titleLarge = style(20, FontWeight.SemiBold, 28),
        titleMedium = style(17, FontWeight.Medium, 24),
        bodyLarge = style(16, FontWeight.Normal, 28),
        bodyMedium = style(14, FontWeight.Normal, 22),
        bodySmall = style(13, FontWeight.Normal, 20),
        labelLarge = style(14, FontWeight.Medium, 22),
        labelMedium = style(12, FontWeight.Medium, 18),
        labelSmall = style(11, FontWeight.Normal, 16),
    )
}

/** 供非 Composable 的排版计算使用。 */
fun scaledSp(value: Int, scale: Float) = (value * scale).sp

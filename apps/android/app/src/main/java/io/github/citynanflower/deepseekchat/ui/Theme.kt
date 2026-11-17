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
    val whale: Color,
    val modeSelectedText: Color,
    val modeSelectedBorder: Color,
    val modeSelectedTop: Color,
    val modeSelectedBottom: Color,
    val modeCardBg: Color,
    val modeShadow: Color,
)

val LightDeepSeekColors = DeepSeekColors(
    brand = DsTokens.Light.aliasBrandPrimary,
    brandSoft = DsTokens.Light.aliasButtonGhostActiveFill,
    brandSoftBorder = DsTokens.Light.aliasButtonGhostActiveBorder,
    background = DsTokens.Light.aliasBgBase,
    surface = DsTokens.Light.specificInputMajor,
    composerBackground = DsTokens.Light.specificInputMajor,
    composerBorder = DsTokens.Light.composerBorder,
    sidebar = DsTokens.Light.specificSidebarFill,
    sidebarItemActive = DsTokens.Light.specificSidebarNavItemActiveAccent,
    sidebarItemActiveText = DsTokens.Light.aliasBrandPrimaryInvert,
    bubbleUser = DsTokens.Light.specificBubble,
    textPrimary = DsTokens.Light.aliasLabelPrimary,
    textSecondary = DsTokens.Light.aliasLabelSecondary,
    textTertiary = DsTokens.Light.aliasLabelTertiary,
    textCaption = DsTokens.Light.aliasLabelCaption,
    border = DsTokens.Light.aliasBorderL2,
    borderStrong = DsTokens.Light.aliasBorderL3,
    hover = DsTokens.Light.aliasInteractiveBgHover,
    active = DsTokens.Light.aliasInteractiveBgActive,
    codeBackground = DsTokens.Light.aliasMarkdownCodeBlock,
    codeBanner = DsTokens.Light.aliasMarkdownCodeBlockBanner,
    inlineCode = DsTokens.Light.aliasMarkdownInlineCode,
    danger = DsTokens.Light.aliasStateErrorPrimary,
    success = DsTokens.Light.staticGreen500,
    overlay = DsTokens.Light.overlay,
    toast = DsTokens.Light.aliasToastBg,
    onToast = DsTokens.Light.aliasLabelPrimaryForeground,
    shadow = DsTokens.shadowLv3[2].color,
    whale = DsTokens.Light.whaleMark,
    modeSelectedText = DsTokens.Light.modeSelectedText,
    modeSelectedBorder = DsTokens.Light.modeSelectedBorder,
    modeSelectedTop = DsTokens.Light.modeSelectedTop,
    modeSelectedBottom = DsTokens.Light.modeSelectedBottom,
    modeCardBg = DsTokens.Light.modeCardBg,
    modeShadow = DsTokens.Light.modeSelectedShadow[0].color,
)

val DarkDeepSeekColors = DeepSeekColors(
    brand = DsTokens.Dark.aliasBrandPrimary,
    brandSoft = DsTokens.Dark.aliasButtonGhostActiveFill,
    brandSoftBorder = DsTokens.Dark.aliasButtonGhostActiveBorder,
    background = DsTokens.Dark.aliasBgBase,
    surface = DsTokens.Dark.specificInputMajor,
    composerBackground = DsTokens.Dark.specificInputMajor,
    composerBorder = DsTokens.Dark.composerBorder,
    sidebar = DsTokens.Dark.specificSidebarFill,
    sidebarItemActive = DsTokens.Dark.specificSidebarNavItemActiveAccent,
    sidebarItemActiveText = DsTokens.Dark.aliasBrandPrimaryInvert,
    bubbleUser = DsTokens.Dark.specificBubble,
    textPrimary = DsTokens.Dark.aliasLabelPrimary,
    textSecondary = DsTokens.Dark.aliasLabelSecondary,
    textTertiary = DsTokens.Dark.aliasLabelTertiary,
    textCaption = DsTokens.Dark.aliasLabelCaption,
    border = DsTokens.Dark.aliasBorderL2,
    borderStrong = DsTokens.Dark.aliasBorderL3,
    hover = DsTokens.Dark.aliasInteractiveBgHover,
    active = DsTokens.Dark.aliasInteractiveBgActive,
    codeBackground = DsTokens.Dark.aliasMarkdownCodeBlock,
    codeBanner = DsTokens.Dark.aliasMarkdownCodeBlockBanner,
    inlineCode = DsTokens.Dark.aliasMarkdownInlineCode,
    danger = DsTokens.Dark.aliasStateErrorPrimary,
    success = DsTokens.Dark.staticGreen400,
    overlay = DsTokens.Dark.overlay,
    toast = DsTokens.Dark.aliasToastBg,
    onToast = DsTokens.Dark.aliasLabelPrimaryForeground,
    shadow = DsTokens.shadowLv3[2].color,
    whale = DsTokens.Dark.whaleMark,
    modeSelectedText = DsTokens.Dark.modeSelectedText,
    modeSelectedBorder = DsTokens.Dark.modeSelectedBorder,
    modeSelectedTop = DsTokens.Dark.modeSelectedTop,
    modeSelectedBottom = DsTokens.Dark.modeSelectedBottom,
    modeCardBg = DsTokens.Dark.modeCardBg,
    modeShadow = DsTokens.Dark.modeSelectedShadow[0].color,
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

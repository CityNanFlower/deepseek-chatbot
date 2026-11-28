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
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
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
    /** 搜索框灰底 / 滚轮选中带（neutral-150，比 sidebar 深一档） */
    val neutralBluish150: Color,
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
    /** Markdown 次要色：官方 #7D7F85（深 #B9BABB），思考/搜索/角标用 */
    val mdSecondary: Color,
    /** 引用块左侧竖线：官方 #E5E5E5（深 #545557） */
    val mdQuoteBar: Color,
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
    neutralBluish150 = DsTokens.Light.staticNeutralBluish150,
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
    mdSecondary = Color(0xFF7D7F85),
    mdQuoteBar = Color(0xFFE5E5E5),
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
    neutralBluish150 = DsTokens.Dark.staticNeutralBluish150,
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
    mdSecondary = Color(0xFFB9BABB),
    mdQuoteBar = Color(0xFF545557),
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
/** 文字比例（官方密度比 × 档位 fontScale） */
val LocalFontScale = staticCompositionLocalOf { 1f }
/** 图标/dp 比例（官方纯密度比，level 2 封顶）：图标随字号长但有上限 */
val LocalIconScale = staticCompositionLocalOf { 1f }
val LocalIsDark = staticCompositionLocalOf { false }
/** 震动反馈开关（设置 → 应用 → 震动反馈）：组件统一读它决定点击是否震动 */
val LocalHaptics = staticCompositionLocalOf { true }

/**
 * 语音通话全屏层的配色（对齐 Web voiceCall/VoiceCallOverlay.module.css）：
 * 深色 = 深海蓝；浅色 = 白中透蓝。
 */
@Immutable
data class VoiceCallColors(
    val bg: Color,
    val fg: Color,
    val muted: Color,
    val subtle: Color,
    val panel: Color,
    val panelStrong: Color,
    val border: Color,
    val iconBg: Color,
    val iconFg: Color,
    val activeBg: Color,
    val activeFg: Color,
    val activeBorder: Color,
    val sheetBg: Color,
    val sheetOption: Color,
    val sheetOptionActive: Color,
    val optionOnBorder: Color,
    val transcriptBg: Color,
    val transcriptBorder: Color,
    val turnUserBg: Color,
) {
    companion object {
        fun of(light: Boolean): VoiceCallColors =
            if (light) {
                VoiceCallColors(
                    bg = Color(0xFFF2F7FF),
                    fg = Color(0xFF10203A),
                    muted = Color(0x94163058),
                    subtle = Color(0x66163058),
                    panel = Color(0xA8FFFFFF),
                    panelStrong = Color(0xE0FFFFFF),
                    border = Color(0x293664B4),
                    iconBg = Color(0xC7FFFFFF),
                    iconFg = Color(0xFF24497E),
                    activeBg = Color.White,
                    activeFg = Color(0xFF2A5BD7),
                    activeBorder = Color(0x333664B4),
                    sheetBg = Color(0xFFFBFDFF),
                    sheetOption = Color(0x0F3664B4),
                    sheetOptionActive = Color(0x21568CFF),
                    optionOnBorder = Color(0x8C7EB4FF),
                    transcriptBg = Color(0x9EFFFFFF),
                    transcriptBorder = Color(0x1F3664B4),
                    turnUserBg = Color(0x38548AFF),
                )
            } else {
                VoiceCallColors(
                    bg = Color(0xFF061A33),
                    fg = Color(0xFFEEF4FF),
                    muted = Color(0x99D6E4F8),
                    subtle = Color(0x6BBED2F0),
                    panel = Color(0x14FFFFFF),
                    panelStrong = Color(0x1FFFFFFF),
                    border = Color(0x21FFFFFF),
                    iconBg = Color(0x12FFFFFF),
                    iconFg = Color(0xE0EBF2FF),
                    activeBg = Color(0xFFF4F7FF),
                    activeFg = Color(0xFF0A1424),
                    activeBorder = Color(0x8C7EB4FF),
                    sheetBg = Color(0xFF0B2038),
                    sheetOption = Color(0x0DFFFFFF),
                    sheetOptionActive = Color(0x296096FF),
                    optionOnBorder = Color(0x8C7EB4FF),
                    transcriptBg = Color(0x6B041020),
                    transcriptBorder = Color(0x1CFFFFFF),
                    turnUserBg = Color(0x38548AFF),
                )
            }
    }
}

@Composable
fun DeepSeekTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    fontScale: Float = 1f,
    iconScale: Float = 1f,
    /** 震动反馈总开关；离屏渲染（分享卡片）传 false */
    hapticsEnabled: Boolean = true,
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
    CompositionLocalProvider(
        LocalDeepSeekColors provides colors,
        LocalFontScale provides fontScale,
        LocalIconScale provides iconScale,
        LocalIsDark provides darkTheme,
        LocalHaptics provides hapticsEnabled,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = deepSeekTypography(fontScale),
        ) {
            // Material3 的 MaterialTheme 会在内部重新提供 ripple Indication，
            // 外层 provider 会被覆盖 —— 必须在 MaterialTheme 内部再覆盖一次，
            // 否则所有未显式写 indication = null 的 clickable 仍会显示按压灰底。
            CompositionLocalProvider(
                androidx.compose.foundation.LocalIndication provides
                    io.github.citynanflower.deepseekchat.ui.components.NoIndication,
            ) {
                content()
            }
        }
    }
}

private fun deepSeekTypography(scale: Float): Typography {
    // 官方 Markdown 行高样式：居中、不裁剪首末行；断行 HighQuality+Strict。
    val mdLineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    )
    val mdLineBreak = LineBreak(
        strategy = LineBreak.Strategy.HighQuality,
        strictness = LineBreak.Strictness.Strict,
        wordBreak = LineBreak.WordBreak.Default,
    )
    fun style(
        size: Int,
        weight: FontWeight = FontWeight.Normal,
        lineHeight: Int = size + 8,
    ) = TextStyle(
        fontSize = (size * scale).sp,
        lineHeight = (lineHeight * scale).sp,
        fontWeight = weight,
        letterSpacing = 0.sp,
        fontFamily = FontFamily.Default,
    )
    return Typography(
        displayLarge = style(28, FontWeight.Bold, 38),
        headlineMedium = style(24, FontWeight.SemiBold, 32),
        titleLarge = style(20, FontWeight.SemiBold, 28),
        titleMedium = style(17, FontWeight.Medium, 24),
        // 官方正文 17sp/26sp（V1，optimize_markdown 关；真机 o5 实测行距 26dp）
        bodyLarge = style(17, FontWeight.Normal, 28).copy(
            lineHeightStyle = mdLineHeightStyle,
            lineBreak = mdLineBreak,
        ),
        bodyMedium = style(14, FontWeight.Normal, 22),
        // 官方 bodySmall = 15/24（思考正文、搜索状态行等）
        bodySmall = style(15, FontWeight.Normal, 24),
        labelLarge = style(14, FontWeight.Medium, 22),
        labelMedium = style(12, FontWeight.Medium, 18),
        labelSmall = style(11, FontWeight.Normal, 16),
    )
}

/** 供非 Composable 的排版计算使用。 */
fun scaledSp(value: Int, scale: Float) = (value * scale).sp

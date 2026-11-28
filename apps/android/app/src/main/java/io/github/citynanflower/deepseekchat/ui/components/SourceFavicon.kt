package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import io.github.citynanflower.deepseekchat.chat.Source
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors

/**
 * 来源站点图标：
 * - 官方 `site_icon` 存在 → 只画图标本身（透明底、无首字母、无品牌色块）；
 * - 本身没有图标（或图标加载失败）→ 纯色底 + 站点首字母，作为兜底。
 *
 * 不再无条件给每个站点铺彩色底：用户反馈「有图标就不该再加底色/首字母」。
 */
@Composable
fun SourceFavicon(source: Source, size: Dp = 16.dp) {
    val icon = source.siteIcon?.takeIf { it.isNotBlank() }
    var failed by remember(icon) { mutableStateOf(false) }
    if (icon != null && !failed) {
        AsyncImage(
            model = icon,
            contentDescription = null,
            modifier = Modifier.size(size).clip(CircleShape),
            onState = { state ->
                if (state is AsyncImagePainter.State.Error) failed = true
            },
        )
    } else {
        LetterBadge(source, size)
    }
}

/** 无图标兜底：站点首字母 + 由站名哈希取的品牌色底（16dp 圆内居中、不受字体缩放影响）。 */
@Composable
private fun LetterBadge(source: Source, size: Dp) {
    val colors = LocalDeepSeekColors.current
    val host = remember(source.url) {
        runCatching { android.net.Uri.parse(source.url).host?.removePrefix("www.") }.getOrNull()
    }
    val name = source.siteName.ifBlank { host.orEmpty() }
    val letter = name.firstOrNull()?.uppercase() ?: "?"
    val palette = remember {
        listOf(
            Color(0xFF4D6BFE),
            Color(0xFFE57373),
            Color(0xFF4DB6AC),
            Color(0xFFFFB74D),
            Color(0xFF9575CD),
        )
    }
    val background = remember(name) { palette[kotlin.math.abs(name.hashCode()) % palette.size] }
    // 字号用 dp 换算成 sp（抵消系统字体缩放），否则字体放大后会超出圆形被裁切
    val density = androidx.compose.ui.platform.LocalDensity.current
    val letterSize = with(density) { (size * 0.56f).toSp() }
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .border(1.dp, colors.border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            letter,
            fontSize = letterSize,
            lineHeight = letterSize,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            // includeFontPadding 会给字形上下各加空白，小圆内视觉偏下
            style = androidx.compose.ui.text.TextStyle(
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(
                    includeFontPadding = false,
                ),
            ),
        )
    }
}

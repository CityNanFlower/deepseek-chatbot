package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.citynanflower.deepseekchat.chat.Source
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors

/**
 * 来源站点图标：优先官方 `site_icon`，退 Google favicon 服务；
 * 都取不到时显示站点首字母色块（官方来源 pill/面板同款「网页图标」）。
 */
@Composable
fun SourceFavicon(source: Source, size: Dp = 16.dp) {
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
            fontSize = (size.value * 0.5f).sp,
            fontWeight = FontWeight.Medium,
            color = Color.White,
        )
        val model = source.siteIcon?.takeIf { it.isNotBlank() }
            ?: "https://www.google.com/s2/favicons?domain=$host&sz=32"
        AsyncImage(
            model = model,
            contentDescription = null,
            modifier = Modifier.size(size).clip(CircleShape),
        )
    }
}

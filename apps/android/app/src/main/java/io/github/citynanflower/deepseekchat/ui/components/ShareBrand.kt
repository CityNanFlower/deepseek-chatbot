package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.citynanflower.deepseekchat.R

/**
 * 分享卡片统一品牌标（蓝底渐变圆 + 白色鲸，与应用启动图标一致）。
 * 分享长图与摘录卡必须共用同一个，避免两处 logo 不一致。
 */
@Composable
internal fun ShareBrandMark(size: Dp = 22.dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(listOf(Color(0xFF2C54FB), Color(0xFF6E95FC))),
            ),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_whale),
            contentDescription = null,
            colorFilter = ColorFilter.tint(Color.White),
            modifier = Modifier.fillMaxSize().padding(size * 0.12f),
        )
    }
}
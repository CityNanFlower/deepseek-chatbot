package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.citynanflower.deepseekchat.R
import io.github.citynanflower.deepseekchat.ui.DsTokens
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors

/**
 * 鲸鱼标记：与 Web `WhaleMark` 一致。
 * - 默认上下浮动 3.4s 循环（still 关闭）；
 * - 触屏点按摆尾（-9° → 7° → 0°，0.7s）；
 * - 尾鳍绕底部 90% 处旋转，波浪保持静止。
 */
@Composable
fun WhaleMark(
    modifier: Modifier = Modifier,
    size: Dp = DsTokens.whaleSize.dp,
    still: Boolean = false,
    tint: Color? = null,
) {
    val colors = LocalDeepSeekColors.current
    val color = tint ?: colors.whale
    var wagKey by remember { mutableIntStateOf(0) }
    val wag = remember { Animatable(0f) }
    LaunchedEffect(wagKey) {
        if (wagKey == 0) return@LaunchedEffect
        wag.animateTo(DsTokens.whaleWagDeg1, androidx.compose.animation.core.tween((DsTokens.whaleWagMs * 0.3f).toInt()))
        wag.animateTo(DsTokens.whaleWagDeg2, androidx.compose.animation.core.tween((DsTokens.whaleWagMs * 0.3f).toInt()))
        wag.animateTo(0f, androidx.compose.animation.core.tween((DsTokens.whaleWagMs * 0.4f).toInt()))
    }
    val bob = if (still) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "whale-bob")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = DsTokens.whaleBobMs
                    0f at 0 using LinearEasing
                    -1f at DsTokens.whaleBobMs / 2 using FastOutSlowInEasing
                    0f at DsTokens.whaleBobMs using FastOutSlowInEasing
                }
            ),
            label = "whale-offset",
        )
        value
    }
    Box(
        modifier
            .size(size)
            .offset(y = (size.value * 0.08f * bob).dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { wagKey++ }
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_whale_tail),
            contentDescription = null,
            tint = color,
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    rotationZ = wag.value
                    transformOrigin = TransformOrigin(0.5f, 0.9f)
                },
        )
        Icon(
            painter = painterResource(R.drawable.ic_whale_wave),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(size),
        )
    }
}

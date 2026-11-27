package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * 鲸鱼标记（轮廓与应用图标同源：`ic_whale_tail` + `ic_whale_wave`）。
 *
 * 动效：
 * - 默认上下浮动：余弦相位驱动（无折返点的速度突变），3.4s 循环；
 * - 触屏点按摆尾：阻尼摆 `A·e^(-λt)·sin(ωt)` 逐帧求解 → 首摆、回摆、余摆自然衰减，
 *   同时带轻微挤压（scaleX/scaleY），比三段固定角度更接近真实尾鳍甩动；
 * - 尾鳍绕尾茎根部（图标 0.5/0.70）旋转，波浪静止。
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
    // 摆尾：0..1 时间轴，逐帧求阻尼摆角度
    var wagKey by remember { mutableIntStateOf(0) }
    val wagPhase = remember { Animatable(0f) }
    LaunchedEffect(wagKey) {
        if (wagKey == 0) return@LaunchedEffect
        wagPhase.snapTo(0f)
        wagPhase.animateTo(1f, tween(1400, easing = LinearEasing))
    }
    val wagAngle = if (wagKey == 0) {
        0f
    } else {
        dampedWag(wagPhase.value)
    }
    // 上下浮动：余弦相位（0 → 2π），graphicsLayer 内读取 → 只更新层，不重组
    val bobPhase = if (still) {
        null
    } else {
        val transition = rememberInfiniteTransition(label = "whale-bob")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(DsTokens.whaleBobMs, easing = LinearEasing),
            ),
            label = "whale-phase",
        )
    }
    Box(
        modifier
            .size(size)
            .graphicsLayer {
                val phase = bobPhase?.value
                if (phase != null) {
                    // cos 缓动：两端速度为零，循环无缝
                    translationY = -size.toPx() * 0.055f * (1f - cos(phase)) / 2f
                }
            }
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
                    rotationZ = wagAngle
                    // 轻微挤压：摆动幅度越大，横向略拉伸、纵向略压缩
                    val k = (abs(wagAngle) / 9f).coerceIn(0f, 1f)
                    scaleX = 1f + 0.035f * k
                    scaleY = 1f - 0.025f * k
                    transformOrigin = TransformOrigin(0.5f, 0.70f)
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

/**
 * 阻尼摆：θ(t) = A·e^(-λt)·sin(ωt)，末尾乘以 (1-t) 收敛到 0。
 * A=20°、λ=0.75、ω=2π·1.1：1.4s 内明显甩两下（第二摆约为第一摆的一半），
 * 末端用 (1-t⁴) 收窗归零；比旧版 13°/单摆更大更明显。
 */
private fun dampedWag(t: Float): Float {
    if (t <= 0f) return 0f
    val amplitude = 20f
    val decay = exp(-0.75f * t)
    val angle = amplitude * decay * sin(2f * PI.toFloat() * 1.1f * t)
    return angle * (1f - t * t * t * t)
}

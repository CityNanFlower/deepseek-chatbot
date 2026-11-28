package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.drawscope.scale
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
 * - 尾鳍摆动：轮廓控制点按「离尾根越远摆幅越大」逐帧位移（参考 dsh-status-rotator），
 *   尾根与波浪完全静止，不会出现整只鲸尾旋转/根部抬起的观感；
 * - 触屏点按：摆幅在 1.4s 内按阻尼摆衰减放大，模拟甩尾。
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
        // 逐帧变形尾鳍轮廓（dsh-status-rotator 思路）：容器固定、尾根不动，只有尾瓣在摆。
        // 常驻 ±4° 轻摇，点按叠加到 ±14°（明显甩尾）并在 1.4s 内衰减。
        val pressBoost = if (wagKey == 0) 0f else (abs(dampedWag(wagPhase.value)) / 8f).coerceIn(0f, 1f)
        Canvas(Modifier.size(size)) {
            val phase = bobPhase?.value ?: 0f
            // 角度制：常驻 ±4° 轻摇，点按叠加到 ±14°，仍绕尾根交界点旋转
            val amplitude = if (still) 0f else 4f + 10f * pressBoost
            val factor = this.size.minDimension / WhaleTailPath.SIZE
            // 必须绕左上角缩放：DrawScope.scale 默认以画布中心为轴，
            // 会把 0..64 的路径放大并整体上移，尾鳍与海浪就「分家」了。
            scale(factor, factor, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                drawPath(WhaleTailPath.build(phase, amplitude), color)
            }
        }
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
 * A=8°（只摆动尾瓣，尾根不抬）、λ=0.75、ω=2π·1.1：1.4s 内明显甩两下；
 * 末端用 (1-t⁴) 收窗归零；比旧版 13°/单摆更大更明显。
 */
private fun dampedWag(t: Float): Float {
    if (t <= 0f) return 0f
    val amplitude = 8f
    val decay = exp(-0.75f * t)
    val angle = amplitude * decay * sin(2f * PI.toFloat() * 1.1f * t)
    return angle * (1f - t * t * t * t)
}

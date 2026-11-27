package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.citynanflower.deepseekchat.ui.DsTokens

/**
 * 朗读按钮 loading / playing 两态的动画竖条（对齐 Web messages/ReadingBars）：
 * 4 根 2px 条，playing 波形 14→4→14（1.6s ease-in-out，相位从左往右错峰 0.4s）；
 * loading 静态 4px + 逐条高斯扫光蒙层（1.5s 循环，峰从左往右扫）。
 */
@Composable
fun ReadingBars(mode: String, dark: Boolean) {
    val density = LocalDensity.current
    val barMin = with(density) { 4.dp.toPx() }
    val barMax = with(density) { 14.dp.toPx() }
    val radius = with(density) { 1.dp.toPx() }
    val playing = mode == "playing"
    val barColor = if (playing) {
        DsTokens.Light.aliasBrandPrimary
    } else if (dark) {
        DsTokens.Light.staticNeutral550
    } else {
        DsTokens.Light.staticNeutral300
    }

    val transition = rememberInfiniteTransition(label = "reading")
    // 波形周期 1.6s：t 0→1，条 i 相位提前 i*0.25（begin 0/-1.2/-0.8/-0.4）
    val wave by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "wave",
    )
    // 扫光周期 1.5s
    val sweep by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep",
    )

    Canvas(Modifier.size(width = 16.dp, height = 16.dp)) {
        val unit = size.width / 16f
        val barXs = listOf(1f, 5f, 9f, 13f)
        val phases = listOf(0f, 0.75f, 0.5f, 0.25f)
        for (i in 0 until 4) {
            val px = barXs[i] * unit
            if (playing) {
                val p = (wave + phases[i]) % 1f
                // 14;4;14 keyTimes 0;0.5;1，ease-in-out
                val t = if (p < 0.5f) p / 0.5f else (1f - p) / 0.5f
                val eased = 0.5f - 0.5f * kotlin.math.cos(Math.PI * t.toDouble()).toFloat()
                val h = barMin + (barMax - barMin) * eased
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(px, (size.height - h) / 2f),
                    size = Size(2f * unit, h),
                    cornerRadius = CornerRadius(radius),
                )
            } else {
                val h = barMin
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(px, (size.height - h) / 2f),
                    size = Size(2f * unit, h),
                    cornerRadius = CornerRadius(radius),
                )
                // 扫光蒙层：黑色 rect，透明度按高斯 keyframes
                val opacity = sweepOpacity(i, sweep)
                if (opacity > 0.001f) {
                    drawRoundRect(
                        color = Color.Black.copy(alpha = opacity),
                        topLeft = Offset(px, (size.height - h) / 2f),
                        size = Size(2f * unit, h),
                        cornerRadius = CornerRadius(radius),
                    )
                }
            }
        }
    }
}

/** 逐条高斯扫光（对齐 Web tts-sweep-1..4 的 keyframes，线性插值） */
private val SWEEP_CURVES: List<List<Pair<Float, Float>>> = listOf(
    listOf(
        0f to 0.4f, 0.0417f to 0.38f, 0.0833f to 0.325f, 0.125f to 0.25f,
        0.1667f to 0.174f, 0.2083f to 0.109f, 0.25f to 0.061f, 0.2917f to 0.031f,
        0.3333f to 0.014f, 0.375f to 0.006f, 0.4167f to 0.002f, 0.4583f to 0f,
        1f to 0f,
    ),
    listOf(
        0f to 0.014f, 0.0417f to 0.031f, 0.0833f to 0.061f, 0.125f to 0.109f,
        0.1667f to 0.174f, 0.2083f to 0.25f, 0.25f to 0.325f, 0.2917f to 0.38f,
        0.3333f to 0.4f, 0.375f to 0.38f, 0.4167f to 0.325f, 0.4583f to 0.25f,
        0.5f to 0.174f, 0.5417f to 0.109f, 0.5833f to 0.061f, 0.625f to 0.031f,
        0.6667f to 0.014f, 0.7083f to 0.006f, 0.75f to 0.002f, 0.7917f to 0f,
        1f to 0f,
    ),
    listOf(
        0f to 0f, 0.2083f to 0f, 0.25f to 0.002f, 0.2917f to 0.006f,
        0.3333f to 0.014f, 0.375f to 0.031f, 0.4167f to 0.061f, 0.4583f to 0.109f,
        0.5f to 0.174f, 0.5417f to 0.25f, 0.5833f to 0.325f, 0.625f to 0.38f,
        0.6667f to 0.4f, 0.7083f to 0.38f, 0.75f to 0.325f, 0.7917f to 0.25f,
        0.8333f to 0.174f, 0.875f to 0.109f, 0.9167f to 0.061f, 0.9583f to 0.031f,
        1f to 0.014f,
    ),
    listOf(
        0f to 0f, 0.5417f to 0f, 0.5833f to 0.002f, 0.625f to 0.006f,
        0.6667f to 0.014f, 0.7083f to 0.031f, 0.75f to 0.061f, 0.7917f to 0.109f,
        0.8333f to 0.174f, 0.875f to 0.25f, 0.9167f to 0.325f, 0.9583f to 0.38f,
        1f to 0.4f,
    ),
)

private fun sweepOpacity(bar: Int, t: Float): Float {
    val curve = SWEEP_CURVES[bar]
    val time = t.coerceIn(0f, 1f)
    for (i in 0 until curve.size - 1) {
        val (t0, v0) = curve[i]
        val (t1, v1) = curve[i + 1]
        if (time >= t0 && time <= t1) {
            val f = if (t1 > t0) (time - t0) / (t1 - t0) else 0f
            return v0 + (v1 - v0) * f
        }
    }
    return curve.last().second
}

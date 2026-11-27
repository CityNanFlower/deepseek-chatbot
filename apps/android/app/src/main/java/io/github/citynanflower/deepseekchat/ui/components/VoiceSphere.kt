package io.github.citynanflower.deepseekchat.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.citynanflower.deepseekchat.voice.VoiceCallPhase

/** 音色配色（对齐 Web global.css 的 --ds-voice-* 变量） */
private data class VoicePalette(val a: Color, val b: Color, val c: Color, val glow: Color)

private val STELLA = VoicePalette(
    a = Color(0xFFFDF3D4),
    b = Color(0xFFEFD28C),
    c = Color(0xFFCF9D1E),
    glow = Color(0x8CE9B83A),
)
private val TIDE = VoicePalette(
    a = Color(0xFFA9C6D3),
    b = Color(0xFF5F8EA4),
    c = Color(0xFF24505F),
    glow = Color(0x80335D6E),
)

private fun argb(color: Color, alpha: Float): Int {
    // 保留原色的透明度再乘以系数（compose Color 无公开 alpha 属性，从 ARGB 提取）
    val existing = (color.toArgb() ushr 24) / 255f
    return color.copy(alpha = existing * alpha).toArgb()
}

/**
 * 语音通话的流体球（对齐 Web VoiceSphere.module.css）：
 * - 外层光晕随状态呼吸/旋转，内部三层模糊墨团持续流动（screen 混合）；
 * - 音色映射两套配色（stella 黄 / tide 青蓝），与 TTS 音色一致；
 * - level 驱动轻微缩放（0.16s ease-out），不依赖纹理。
 */
@Composable
fun VoiceSphere(
    phase: VoiceCallPhase,
    voice: String,
    level: Float,
    modifier: Modifier = Modifier,
    light: Boolean = false,
) {
    val palette = if (voice == "tide") TIDE else STELLA
    val orbBorder = if (light) Color(0x524678DC) else Color(0x8CFFFFFF)
    val insetDark = Color(0x5708123A)
    val insetLight = Color(0x52FFFFFF)
    val rimGlow = Color(0x2996C8FF)

    // ---------- 动画 ----------
    val haloDuration = when (phase) {
        VoiceCallPhase.Speaking -> 1300
        VoiceCallPhase.Listening -> 2200
        VoiceCallPhase.Transcribing -> 1400
        else -> 6000
    }
    val haloTransition = rememberInfiniteTransition(label = "halo")
    val haloBreath by haloTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(haloDuration, easing = EaseInOut), RepeatMode.Reverse),
        label = "halo-breath",
    )
    val haloSpin by haloTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing)),
        label = "halo-spin",
    )

    // 三层墨团时长随状态变化（对齐 CSS 各 phase 的 animation-duration）
    val (dA, dB, dC) = when (phase) {
        VoiceCallPhase.Speaking -> Triple(2600, 2200, 1900)
        VoiceCallPhase.Listening -> Triple(7000, 6000, 5000)
        VoiceCallPhase.Thinking, VoiceCallPhase.Transcribing -> Triple(8000, 8000, 8000)
        else -> Triple(14000, 12000, 10000)
    }
    val flowTransition = rememberInfiniteTransition(label = "flow")
    val flowA by flowTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(dA, easing = EaseInOut), RepeatMode.Reverse),
        label = "flow-a",
    )
    val flowB by flowTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(dB, easing = EaseInOut), RepeatMode.Reverse),
        label = "flow-b",
    )
    val flowC by flowTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(dC, easing = EaseInOut), RepeatMode.Reverse),
        label = "flow-c",
    )
    // mist：rotate -8→10、scale 1→1.08、opacity .7→.95（13s）
    val mist by flowTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(13000, easing = EaseInOut), RepeatMode.Reverse),
        label = "mist",
    )
    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val speakPulse by pulseTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = EaseInOut), RepeatMode.Reverse),
        label = "speak-pulse",
    )
    val transcribePulse by pulseTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1700, easing = EaseInOut), RepeatMode.Reverse),
        label = "transcribe-pulse",
    )
    // level 平滑（0.16s ease-out）
    val smoothLevel by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = tween(160),
        label = "level",
    )

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val blurPx = with(LocalDensity.current) { 22.dp.toPx() }
    val haloBlurPx = with(LocalDensity.current) { 20.dp.toPx() }
    val thinkingHaloBlurPx = with(LocalDensity.current) { 12.dp.toPx() }

    Box(modifier.onSizeChanged { canvasSize = it }) {
        Canvas(Modifier.matchParentSize()) {
            val side = minOf(canvasSize.width, canvasSize.height).toFloat()
            if (side <= 0f) return@Canvas
            val cx = side / 2f
            val cy = side / 2f
            // 留出边缘羽化空间：球体不再贴边
            val radius = side * 0.42f
            val blobRadius = radius * 0.78f
            // 边界羽化（流体感的关键：轮廓像墨水在水中化开，而不是硬圆）
            val edgeBlurPx = 24.dp.toPx()
            val paint = Paint().apply { isAntiAlias = true }
            val native = drawContext.canvas.nativeCanvas

            // ---------- 光晕（球体后方） ----------
            if (phase == VoiceCallPhase.Thinking) {
                native.save()
                native.translate(cx, cy)
                native.rotate(haloSpin)
                paint.reset()
                paint.isAntiAlias = true
                paint.maskFilter = BlurMaskFilter(thinkingHaloBlurPx, BlurMaskFilter.Blur.NORMAL)
                paint.shader = SweepGradient(
                    0f, 0f,
                    intArrayOf(
                        argb(palette.glow, 0f),
                        argb(palette.glow, 1f),
                        argb(palette.glow, 0f),
                        argb(palette.glow, 0f),
                    ),
                    floatArrayOf(0f, 0.18f, 0.38f, 1f),
                )
                native.drawCircle(0f, 0f, radius * 1.32f, paint)
                native.restore()
            } else {
                val glowAlpha = 0.45f + haloBreath * 0.35f
                paint.reset()
                paint.isAntiAlias = true
                paint.maskFilter = BlurMaskFilter(haloBlurPx, BlurMaskFilter.Blur.NORMAL)
                paint.shader = RadialGradient(
                    cx, cy, radius * 0.66f,
                    argb(palette.glow, glowAlpha),
                    argb(palette.glow, 0f),
                    Shader.TileMode.CLAMP,
                )
                val haloScale = 0.96f + haloBreath * 0.09f
                native.save()
                native.scale(haloScale, haloScale, cx, cy)
                native.drawCircle(cx, cy, radius * 0.66f, paint)
                native.restore()
            }

            // ---------- 球体 ----------
            val baseScale = 1f + smoothLevel * 0.035f
            val scale = when (phase) {
                VoiceCallPhase.Speaking -> baseScale + speakPulse * (0.03f + smoothLevel * 0.015f)
                else -> baseScale
            }
            native.save()
            native.scale(scale, scale, cx, cy)

            // 有机轮廓：三个错位的椭圆叠加（随流体相位轻移），再整体羽化
            val wobbleA = (flowA - 0.5f) * radius * 0.11f
            val wobbleB = (flowB - 0.5f) * radius * 0.11f
            val wobbleC = (flowC - 0.5f) * radius * 0.09f
            val silhouette = android.graphics.Path().apply {
                addOval(RectF(cx - radius, cy - radius, cx + radius, cy + radius), android.graphics.Path.Direction.CW)
                addOval(
                    RectF(
                        cx - radius * 0.82f + wobbleA,
                        cy - radius * 0.96f - wobbleA,
                        cx + radius * 0.98f + wobbleA,
                        cy + radius * 0.72f - wobbleA,
                    ),
                    android.graphics.Path.Direction.CW,
                )
                addOval(
                    RectF(
                        cx - radius * 0.96f + wobbleB,
                        cy - radius * 0.72f + wobbleB,
                        cx + radius * 0.80f + wobbleB,
                        cy + radius * 0.98f - wobbleB,
                    ),
                    android.graphics.Path.Direction.CW,
                )
                addOval(
                    RectF(
                        cx - radius * 0.74f + wobbleC,
                        cy - radius * 0.74f - wobbleC,
                        cx + radius * 0.99f + wobbleC,
                        cy + radius * 0.86f - wobbleC,
                    ),
                    android.graphics.Path.Direction.CW,
                )
            }

            // 整层（含内部渐变）一次性羽化 → 边缘自然虚化
            native.saveLayer(null, Paint().apply {
                isAntiAlias = true
                maskFilter = BlurMaskFilter(edgeBlurPx, BlurMaskFilter.Blur.NORMAL)
            })
            native.clipPath(silhouette)

            // 底层：145deg 线性渐变 a → b(46%) → c
            paint.reset()
            paint.isAntiAlias = true
            val angle = Math.toRadians(145.0)
            val vx = Math.sin(angle).toFloat()
            val vy = -Math.cos(angle).toFloat() // CSS 0deg 朝上
            paint.shader = LinearGradient(
                cx - vx * radius * 0.6f, cy - vy * radius * 0.6f,
                cx + vx * radius * 0.6f, cy + vy * radius * 0.6f,
                intArrayOf(argb(palette.a, 1f), argb(palette.b, 1f), argb(palette.c, 1f)),
                floatArrayOf(0f, 0.46f, 1f),
                Shader.TileMode.CLAMP,
            )
            native.drawCircle(cx, cy, radius * 1.02f, paint)

            // 第二层：fluid-c 径向（68% 78% → 透明 64%）
            paint.shader = RadialGradient(
                cx + radius * 0.36f, cy + radius * 0.56f, radius * 0.65f,
                argb(palette.c, 1f), argb(palette.c, 0f),
                Shader.TileMode.CLAMP,
            )
            native.drawCircle(cx + radius * 0.36f, cy + radius * 0.56f, radius * 0.65f, paint)

            // 顶层高光：白 0.95（32% 24%，18% 处淡出）
            paint.shader = RadialGradient(
                cx - radius * 0.36f, cy - radius * 0.52f, radius * 0.18f,
                argb(Color.White, 0.95f), argb(Color.White, 0f),
                Shader.TileMode.CLAMP,
            )
            native.drawCircle(cx - radius * 0.36f, cy - radius * 0.52f, radius * 0.18f, paint)

            // ---------- 三层模糊墨团（screen 混合，模拟流体） ----------
            paint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SCREEN)
            paint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)

            // fluidA：中心 (19%,21%)；translate(-6%,-4%)*0.78 → (16%,12%)*0.78，rotate -12→24，scale 1→1.14
            run {
                val t = flowA
                val bx = cx + radius * (-0.62f)
                val by = cy + radius * (-0.58f)
                native.save()
                native.translate(bx + blobRadius * (-0.06f + t * 0.22f), by + blobRadius * (-0.04f + t * 0.16f))
                native.rotate(-12f + t * 36f)
                val sc = 1f + t * 0.14f
                native.scale(sc, sc)
                paint.shader = RadialGradient(
                    0f, 0f, blobRadius,
                    argb(palette.a, 0.85f), argb(palette.a, 0f),
                    Shader.TileMode.CLAMP,
                )
                native.drawCircle(0f, 0f, blobRadius, paint)
                native.restore()
            }
            // fluidB：中心 (89%,85%)；translate(8%,10%)*0.78 → (-14%,-12%)*0.78，rotate 18→-22，scale 1.08→0.96
            run {
                val t = flowB
                val bx = cx + radius * 0.78f
                val by = cy + radius * 0.70f
                native.save()
                native.translate(bx + blobRadius * (0.08f - t * 0.22f), by + blobRadius * (0.10f - t * 0.22f))
                native.rotate(18f - t * 40f)
                val sc = 1.08f - t * 0.12f
                native.scale(sc, sc)
                paint.shader = RadialGradient(
                    0f, 0f, blobRadius,
                    argb(palette.b, 0.9f), argb(palette.b, 0f),
                    Shader.TileMode.CLAMP,
                )
                native.drawCircle(0f, 0f, blobRadius, paint)
                native.restore()
            }
            // fluidC：中心 (53%,57%)；translate(-10%,8%)*0.78 → (12%,-10%)*0.78，scale 0.92→1.18
            run {
                val t = flowC
                val bx = cx + radius * 0.06f
                val by = cy + radius * 0.14f
                native.save()
                native.translate(bx + blobRadius * (-0.10f + t * 0.22f), by + blobRadius * (0.08f - t * 0.18f))
                val sc = 0.92f + t * 0.26f
                native.scale(sc, sc)
                paint.shader = RadialGradient(
                    0f, 0f, blobRadius,
                    argb(palette.c, 0.55f), argb(palette.c, 0f),
                    Shader.TileMode.CLAMP,
                )
                native.drawCircle(0f, 0f, blobRadius, paint)
                native.restore()
            }
            paint.xfermode = null

            // ---------- mist（soft-light 近似：低透明白色叠加，rotate -8→10） ----------
            run {
                val t = mist
                val rot = -8f + t * 18f
                val sc = 1f + t * 0.08f
                val op = 0.7f + t * 0.25f
                native.save()
                native.translate(cx, cy)
                native.rotate(rot)
                native.scale(sc, sc)
                native.translate(-cx, -cy)
                paint.maskFilter = null
                paint.shader = RadialGradient(
                    cx, cy - radius * 0.16f, radius * 0.9f,
                    argb(Color.White, 0.34f * op), argb(Color.White, 0f),
                    Shader.TileMode.CLAMP,
                )
                native.drawCircle(cx, cy - radius * 0.16f, radius * 0.9f, paint)
                paint.shader = SweepGradient(
                    cx + radius * 0.1f, cy + radius * 0.2f,
                    intArrayOf(
                        argb(Color.White, 0f),
                        argb(Color.White, 0.12f * op),
                        argb(Color.White, 0f),
                    ),
                    floatArrayOf(0f, 0.22f, 0.45f),
                )
                native.drawCircle(cx + radius * 0.1f, cy + radius * 0.2f, radius, paint)
                native.restore()
            }

            // ---------- inset 阴影近似：底部深 / 顶部亮 ----------
            paint.maskFilter = null
            paint.shader = RadialGradient(
                cx, cy + radius * 1.15f, radius * 0.75f,
                argb(insetDark, 1f), argb(insetDark, 0f),
                Shader.TileMode.CLAMP,
            )
            native.drawCircle(cx, cy + radius * 1.15f, radius * 0.75f, paint)
            paint.shader = RadialGradient(
                cx, cy - radius * 0.4f, radius * 0.6f,
                argb(insetLight, 1f), argb(insetLight, 0f),
                Shader.TileMode.CLAMP,
            )
            native.drawCircle(cx, cy - radius * 0.4f, radius * 0.6f, paint)

            // transcribing：亮度/饱和脉动（近似为白色薄纱呼吸）
            if (phase == VoiceCallPhase.Transcribing) {
                val a = 0.08f * transcribePulse
                paint.shader = RadialGradient(
                    cx, cy, radius,
                    argb(Color.White, a), argb(Color.White, a),
                    Shader.TileMode.CLAMP,
                )
                native.drawCircle(cx, cy, radius, paint)
            }
            // ---------- 边缘光：柔和的内部高光（替代硬描边） ----------
            paint.reset()
            paint.isAntiAlias = true
            paint.shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(
                    argb(Color.White, 0f),
                    argb(Color.White, 0f),
                    argb(Color.White, 0.22f),
                    argb(rimGlow, 0.20f),
                ),
                floatArrayOf(0f, 0.74f, 0.93f, 1f),
                Shader.TileMode.CLAMP,
            )
            native.drawCircle(cx, cy, radius, paint)

            native.restore() // saveLayer（羽化层）
            native.restore() // sphere scale
        }
    }
}

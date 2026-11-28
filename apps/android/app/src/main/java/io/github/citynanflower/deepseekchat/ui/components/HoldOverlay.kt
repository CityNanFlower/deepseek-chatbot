package io.github.citynanflower.deepseekchat.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import android.content.Context
import android.view.WindowManager
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/**
 * 按住说话录音遮罩。
 *
 * 渲染模型来自对官方 2.9.0 的逐像素测量 + AGSL 资源逆向分析（学参数/学算法，代码自写）：
 * - 穹顶 = 圆弧 + 纵向 alpha wash：可见"渐变"其实是单一纯色在白底上的 alpha 合成，
 *   蓝态 = #0066FF、武装态 = #FF6565（官方色值常量），alpha = wash·0.42 + 焦散细节·0.5，封顶 0.88；
 * - 圆弧半径 arcRadius = hypot(w/2, (w/2)²/(2·min(0.06h, w/4)))（w=1260/h=2800 时 ≈ 382.5dp，
 *   与实测轮廓 中心 68.6% → 边缘 73.9%、落差 42dp 吻合）；wash = smoothstep(0.605, 0.97, arcY)；
 * - 水波焦散纹理（13dp 单元、3 层域扭曲迭代）经圆柱绕流保角映射绕手指流动，
 *   flowOffset 按触点高度映射的速度（120→280px/s）累积，说话时叠加语音焦散层并抬升圆弧；
 * - 指尖高斯光晕（σ = 0.32·minDim，glow 进 18/s 出 6/s）把局部 alpha 推向 0.82；
 * - armed 交叉淡化 = cancelMix 指数趋近（速率 10/s ≈ 250ms），武装 alpha ×0.7；
 * - 入场 = 弹簧(0.8→1.0, damping 0.2 / stiffness 1000，过冲后换 0.8/300) 的倒数作为
 *   entranceScale，穹顶带弹性上滑入场；文字白 #EAF3FF / 武装红 #FF6565，声纹 26 条居中。
 *
 * 所有 API 统一走半分辨率位图（arc+wash，自写 CPU 路径，不依赖 AGSL）。
 */

/** 官方色值常量：focusColor 恒为品牌蓝 #0066FF；武装态 #FF6565（深色 #FF4D4D）。 */
private val FLUID_FOCUS = Color(0xFF0066FF)
private val FLUID_CANCEL_LIGHT = Color(0xFFFF6565)
private val FLUID_CANCEL_DARK = Color(0xFFFF4D4D)

/**
 * 每帧状态 —— 速率/弹簧常数按官方 s0c 逆向结论：
 * audioLevel 平滑(进24/s 出8/s)、breathLevel=电平弹簧(spring 0.8/300)、
 * glow(进18/s 出6/s)、cancelMix(10/s)、flowOffset=电平速度档(120→280dp/s，上快下慢 30/3.5)
 * × (1 - cancelMix·0.8)、entrance 弹簧(0.8→1.0，ζ0.2/k1000，过冲后 ζ1.0/k130)。
 */
private class FluidState {
    var time = 0f
    var glow = 0f
    var cancelMix = 0f
    var audioLevel = 0f
    var breathLevel = 0f
    var flowK = 0f            // 累积漂移(dp)，uniform 时 ×density → px
    var entranceScale = 1.25f // = 1/弹簧值
    private var entranceX = 0.8f
    private var entranceV = 0f
    private var entranceSettled = false
    private var breathV = 0f
    private var flowSpeed = 0f

    fun step(dt: Float, armed: Boolean, level: Float) {
        time += dt
        val mixTarget = if (armed) 1f else 0f
        cancelMix += (1f - exp(-dt * 10f)) * (mixTarget - cancelMix)
        if (armed) {
            // 官方：武装时 audio/breath/glow 全部清零（flow 停止）
            audioLevel += (0f - audioLevel) * (1f - exp(-dt * 24f))
            breathLevel += (0f - breathLevel) * (1f - exp(-dt * 24f))
            glow += (0f - glow) * (1f - exp(-dt * 6f))
        } else {
            val audioTarget = level.coerceIn(0f, 1f)
            val audioRate = if (audioTarget > audioLevel) 24f else 8f
            audioLevel += (1f - exp(-dt * audioRate)) * (audioTarget - audioLevel)
            val bp = spring(breathLevel, breathV, audioLevel.coerceIn(0f, 1f), 300f, 0.8f, dt)
            breathLevel = bp.first; breathV = bp.second
            // 官方实拍触点光晕有效贡献 ≈0.32，对应 glow 目标 0.5
            glow += (1f - exp(-dt * 18f)) * (0.5f - glow)
            // 速度档：按电平 120→280dp/s，平滑 上30/s 下3.5/s
            val y = audioLevel.coerceIn(0f, 1f)
            val target = when {
                y < 0.1f -> 120f * y / 0.1f
                y < 0.25f -> 120f + 80f * (y - 0.1f) / 0.15f
                else -> 200f + 160f * (y - 0.25f) / 0.75f
            }
            val rate = if (target > flowSpeed) 30f else 3.5f
            flowSpeed += (1f - exp(-dt * rate)) * (target - flowSpeed)
            flowK += dt * flowSpeed * (1f - cancelMix * 0.8f)
        }
        // 入场弹簧 0.8→1.0：先 (ζ0.2, k1000)，过冲回落时换 (ζ1.0, k130)
        if (!entranceSettled) {
            val r = spring(entranceX, entranceV, 1f, 1000f, 0.2f, dt)
            entranceX = r.first; entranceV = r.second
            if (entranceX > 1f && entranceV <= 0f) entranceSettled = true
        } else {
            val r = spring(entranceX, entranceV, 1f, 130f, 1.0f, dt)
            entranceX = r.first; entranceV = r.second
        }
        entranceScale = 1f / max(entranceX, 0.01f)
    }

    /** 半隐式欧拉弹簧（子步进 ≤8ms 保数值稳定），阻尼比 ζ → 阻尼系数 2ζ√k。 */
    private fun spring(
        x: Float,
        v: Float,
        target: Float,
        stiffness: Float,
        dampingRatio: Float,
        dt: Float,
    ): Pair<Float, Float> {
        val c = 2f * dampingRatio * sqrt(stiffness)
        val steps = (dt / 0.008f).toInt().coerceIn(1, 16)
        val h = dt / steps
        var xv = x
        var vv = v
        repeat(steps) {
            val acc = (target - xv) * stiffness - vv * c
            vv += acc * h
            xv += vv * h
        }
        return xv to vv
    }
}

@Composable
fun HoldOverlay(
    armed: Boolean,
    dark: Boolean,
    getSpectrum: () -> FloatArray,
    modifier: Modifier = Modifier,
    /** 输入区上沿在根坐标系中的 y（px）：该线以下要挡住统计卡/输入卡等宿主内容。 */
    coverTopRootPx: Float? = null,
) {
    val density = LocalDensity.current
    val state = remember { FluidState() }
    // armed 交叉淡化系数（官方 cancelMix 速率 10/s ≈ 250ms 等效）
    val armedF by animateFloatAsState(
        targetValue = if (armed) 1f else 0f,
        animationSpec = tween(250),
        label = "armed",
    )

    // 入场（Web hold-in .16s：opacity 0→1 + 上浮 24dp）
    AnimatedVisibility(
        visible = true,
        enter = fadeIn(tween(160, easing = LinearOutSlowInEasing)) +
            slideInVertically(tween(160, easing = LinearOutSlowInEasing)) {
                with(density) { 24.dp.toPx() }.toInt()
            },
        modifier = modifier,
    ) {
        var windowTop by remember { mutableStateOf(0f) }
        var overlayTopRoot by remember { mutableStateOf(0f) }
        var screenH by remember { mutableStateOf(0f) }
        val context = LocalContext.current
        LaunchedEffect(Unit) {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            screenH = wm.maximumWindowMetrics.bounds.height().toFloat()
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                // 不铺全屏底色：着色器在 arcY<=0.605 处输出全透明，上方正文原样透出；
                // 输入区上沿以下另铺一层页面底（见下方 backdrop），把统计卡等挡住。
                .onGloballyPositioned { coords ->
                    windowTop = coords.positionOnScreen().y.toFloat()
                    overlayTopRoot = coords.boundsInRoot().top
                    if (screenH < windowTop + coords.size.height) {
                        screenH = (windowTop + coords.size.height).toFloat()
                    }
                },
        ) {
            val hPx = with(density) { maxHeight.toPx() }
            val wPx = with(density) { maxWidth.toPx() }

            // 圆弧半径：hypot(w/2, (w/2)²/(2·min(0.06h, w/4)))（官方公式，实机 382.5dp）
            val arcRadius = remember(wPx, hPx) {
                val halfW = max(wPx / 2f, 1f)
                val minR = min(hPx * 0.06f, halfW * 0.5f).coerceAtLeast(1f)
                hypot(halfW, halfW * halfW / (minR * 2f))
            }
            // 触点：按住说话按钮中心（composer 底部区域）
            val touchX = wPx / 2f
            val touchY = hPx * 0.8625f

            // 帧循环：驱动状态 + 重绘（armed 用 rememberUpdatedState 避免闭包过期）
            var frame by remember { mutableStateOf(0L) }
            val armedNow by androidx.compose.runtime.rememberUpdatedState(armed)
            val spectrumNow by androidx.compose.runtime.rememberUpdatedState(getSpectrum)
            LaunchedEffect(Unit) {
                var last = 0L
                while (true) {
                    withFrameNanos { now ->
                        if (last != 0L) {
                            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                            val levels = spectrumNow()
                            var peak = 0f
                            for (l in levels) if (l > peak) peak = l
                            state.step(dt, armedNow, peak)
                        }
                        last = now
                        frame++
                    }
                }
            }

            // 半分辨率 arc+wash alpha 位图（自写 CPU 路径，不依赖 AGSL），尺寸变化时重建
            val legacyMask = remember(wPx, hPx, arcRadius) {
                buildLegacyMask(wPx, hPx, arcRadius)
            }

            // 输入区上沿以下的遮挡底：页面底色短渐变，避免统计卡/输入卡从半透明遮罩里透出来；
            // 上沿以上保持完全透明，正文继续透出。
            val colors = LocalDeepSeekColors.current
            val coverTopLocal = coverTopRootPx?.let { (it - overlayTopRoot).coerceIn(0f, hPx) }
            if (coverTopLocal != null && coverTopLocal < hPx) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(with(density) { (hPx - coverTopLocal).toDp() })
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.16f to colors.background.copy(alpha = 0.94f),
                                1f to colors.background,
                            ),
                        ),
                )
            }

            Canvas(modifier = Modifier.matchParentSize()) {
                frame
                val cancel = if (dark) FLUID_CANCEL_DARK else FLUID_CANCEL_LIGHT
                // 纯色 × 位图 alpha，armed 用 armedF 交叉淡化（自写 CPU 遮罩）
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val paint = Paint().apply { isAntiAlias = true; isFilterBitmap = true }
                    val save = native.saveLayer(0f, 0f, wPx, hPx, null)
                    paint.color = FLUID_FOCUS.copy(alpha = (1f - armedF)).toArgb()
                    native.drawRect(0f, 0f, wPx, hPx, paint)
                    if (armedF > 0.01f) {
                        paint.color = cancel.copy(alpha = cancel.alpha * armedF).toArgb()
                        native.drawRect(0f, 0f, wPx, hPx, paint)
                    }
                    paint.xfermode = android.graphics.PorterDuffXfermode(
                        android.graphics.PorterDuff.Mode.DST_IN,
                    )
                    native.drawBitmap(
                        legacyMask, null,
                        android.graphics.RectF(0f, 0f, wPx, hPx), paint,
                    )
                    paint.xfermode = null
                    native.restoreToCount(save)
                }
            }

            // ---------- 提示文字（中心 79.5% 屏高；蓝 #EAF3FF / 武装 #FF6565） ----------
            val restingText = if (dark) Color(0xFFD8E6FF) else Color(0xFFEAF3FF)
            val armedText = if (dark) Color(0xFFFFB4B4) else Color(0xFFFF6565)
            Text(
                text = if (armed) tr("松手取消") else tr("松手发送，上滑取消"),
                color = lerp(restingText, armedText, armedF),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                style = TextStyle(
                    shadow = Shadow(
                        color = Color(0x401C60DC),
                        offset = Offset(0f, 1f),
                        blurRadius = 10f,
                    ),
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(
                        top = with(density) {
                            (hPx * 0.795f - 18.sp.toPx() / 2f).toDp()
                        },
                    ),
            )

            // ---------- 声纹（26 条，宽 2dp 距 4.3dp，中心 87.6% 屏高，两端渐隐） ----------
            SpectrumBars(
                getSpectrum = getSpectrum,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        bottom = with(density) {
                            (hPx * 0.124f - 5.5.dp.toPx()).toDp()
                        },
                    )
                    .height(11.dp),
                barColor = lerp(
                    if (dark) Color(0xFFDCE8FF) else Color(0xFFF0F6FF),
                    if (dark) Color(0xFFFF8A8A) else Color(0xFFFF5A5A),
                    armedF,
                ),
                opacity = 1f,
                barCount = 26,
                barWidthDp = 2f,
                gapDp = 4.3f,
                minDp = 5f,
                maxDp = 11f,
                edgeFadeBars = 5,
            )
        }
    }
}

/**
 * API<33 回退蒙版：圆弧 + wash 的 alpha 位图（半分辨率）。
 * alpha = smoothstep(0.605, 0.97, arcY)·0.60 —— 无焦散（低版本性能权衡）。
 */
private fun buildLegacyMask(wPx: Float, hPx: Float, arcRadius: Float): Bitmap {
    val bw = (wPx / 2).toInt().coerceIn(1, 1024)
    val bh = (hPx / 2).toInt().coerceIn(1, 1024)
    val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
    val px = IntArray(bw * bh)
    val halfW = wPx / 2f
    for (j in 0 until bh) {
        val y = j * hPx / (bh - 1).coerceAtLeast(1)
        for (i in 0 until bw) {
            val x = i * wPx / (bw - 1).coerceAtLeast(1)
            val ax = (x - halfW).coerceIn(-halfW, halfW)
            val root = sqrt(max(arcRadius * arcRadius - ax * ax, 0f))
            val drop = ax * ax / (arcRadius + root)
            val arcY = (y - drop) / hPx
            val a = if (arcY <= 0.605f) 0f
            else {
                val t = ((arcY - 0.605f) / 0.365f).coerceIn(0f, 1f)
                val wash = t * t * (3f - 2f * t)
                wash * 0.60f
            }
            px[j * bw + i] = ((a * 255f).toInt() shl 24)
        }
    }
    bmp.setPixels(px, 0, bw, 0, 0, bw, bh)
    return bmp
}

/**
 * 实时声纹（对齐 Web chatInput/Spectrum.tsx 骨架 + 官方 26 条几何）：
 * 每帧直接取最新电平，不触发重组；edgeFadeBars > 0 时两端条渐隐（官方两态都有端部淡化）。
 */
@Composable
fun SpectrumBars(
    getSpectrum: () -> FloatArray,
    modifier: Modifier = Modifier,
    barColor: Color = Color(0xFF679EFE),
    opacity: Float = 0.7f,
    barCount: Int = 60,
    barWidthDp: Float = 2f,
    gapDp: Float = 3f,
    minDp: Float = 5f,
    maxDp: Float = 36f,
    edgeFadeBars: Int = 0,
) {
    val density = LocalDensity.current
    val bwPx = with(density) { barWidthDp.dp.toPx() }
    val gapPx = with(density) { gapDp.dp.toPx() }
    val minPx = with(density) { minDp.dp.toPx() }
    val maxPx = with(density) { maxDp.dp.toPx() }
    val radiusPx = with(density) { (barWidthDp / 2).dp.toPx() }
    var frame by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { }
            frame++
        }
    }
    Canvas(
        modifier.alpha(opacity),
    ) {
        frame
        val w = size.width
        val count = barCount.coerceAtLeast(1)
        val totalWidth = count * bwPx + (count - 1) * gapPx
        var x = (w - totalWidth) / 2f
        val levels = getSpectrum()
        val centerY = size.height / 2f
        for (index in 0 until count) {
            val src = if (levels.isEmpty()) 0f
            else levels.getOrElse(index * (levels.size - 1) / (count - 1).coerceAtLeast(1)) { 0f }
            val barHeight = minPx + (maxPx - minPx) * src
            val alpha = if (edgeFadeBars <= 0) 1f else run {
                val fromEdge = minOf(index, count - 1 - index)
                if (fromEdge >= edgeFadeBars) 1f
                else {
                    val t = (fromEdge + 1f) / (edgeFadeBars + 1f)
                    0.15f + 0.85f * t * t * (3f - 2f * t)
                }
            }
            drawRoundRect(
                color = barColor.copy(alpha = barColor.alpha * alpha),
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(bwPx, barHeight),
                cornerRadius = CornerRadius(radiusPx),
            )
            x += bwPx + gapPx
        }
    }
}

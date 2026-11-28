package io.github.citynanflower.deepseekchat.ui.components

import android.graphics.Paint
import android.graphics.RuntimeShader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.citynanflower.deepseekchat.R
import io.github.citynanflower.deepseekchat.voice.VoiceCallPhase
import kotlin.math.roundToInt

/**
 * 音色配色（用户拍板）：
 * - 海星（女声）= 黄色系；暗潮（男声）= 深蓝色系。
 * core 亮核 / mid 主体 / deep 暗部 / accent 流动彩墨 / halo 外光晕。
 */
private data class VoicePalette(
    val core: Color,
    val mid: Color,
    val deep: Color,
    val accent: Color,
    val halo: Color,
)

private val STELLA = VoicePalette(
    core = Color(0xFFFFF3C4),
    mid = Color(0xFFFFC94D),
    deep = Color(0xFF8A5408),
    accent = Color(0xFFFF9F45),
    halo = Color(0xFFFFC94D),
)

private val TIDE = VoicePalette(
    core = Color(0xFFDCE8FF),
    mid = Color(0xFF3355C2),
    deep = Color(0xFF04101F),
    accent = Color(0xFF6FA8FF),
    halo = Color(0xFF4D6BFE),
)

/**
 * 墨染流体球 AGSL（2D 水彩/墨染质感，与语音遮罩同一套做法：RuntimeShader + 预乘 alpha 输出）：
 * - 轮廓：双尺度角度噪声（大起伏 + 湿边细渗丝），边缘 0.30r 羽化 + 极轻颗粒 → 模糊边界、形状清楚；
 * - 内部：两层 domain-warp fbm 做墨色流动，压缩对比后只走「主色 → 亮核」两阶干净色阶；
 *   暗部仅边缘收边、彩墨极少量点缀 → 填充清晰、色相干净；
 *   `swirl` 让噪声域整体旋转（Thinking 涡流），`time` 由 CPU 按相位速度积分，切换相位不跳变；
 * - 无高光、无 3D  shading：中心仅极弱提亮，保持平面墨染感（避免「塑料球」）；
 * - 音量：level 放大半径（+18%）与轮廓扰动（说话时变大、边界更翻涌）；
 * - energy：相位能量（0=Idle … 1=Speaking），驱动光晕/彩墨强度；
 * - 输出预乘颜色（非预乘会导致整块白色，这是之前失败的关键）。
 */
private val FLUID_SPHERE_AGSL = """
uniform float2 resolution;
uniform float2 center;
uniform float radius;
uniform float time;
uniform float level;
uniform float energy;
uniform float swirl;
uniform float3 colCore;
uniform float3 colMid;
uniform float3 colDeep;
uniform float3 colAccent;
uniform float3 colHalo;

float hash(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453);
}

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i), hash(i + float2(1.0, 0.0)), u.x),
        mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), u.x),
        u.y
    );
}

float fbm(float2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p = p * 2.03 + float2(1.7, 9.2);
        a *= 0.5;
    }
    return v;
}

half4 main(float2 frag) {
    float2 res = max(resolution, float2(1.0));
    float r = max(radius, 1.0);
    float2 uv = (frag - center) / r;
    float d = length(uv);
    float ang = atan(uv.y, uv.x);
    float t = time;

    // 有机轮廓：大尺度起伏 + 细尺度湿边渗丝（音量越大越翻涌）；
    // 幅度受限：edgeR + 羽化 + 光晕窗必须 ≤ 1.0（画布安全半径）
    float wob = fbm(float2(cos(ang) * 1.5 + t * 0.10, sin(ang) * 1.5 - t * 0.07)) - 0.5;
    float fringe = noise(float2(cos(ang) * 4.5 - t * 0.16, sin(ang) * 4.5 + t * 0.12)) - 0.5;
    float edgeR = 0.80 + wob * (0.10 + level * 0.06) + fringe * (0.02 + level * 0.02);
    // 远处直接丢弃。注意：画布半宽 = 1.25r/scale（scale 最大 1.21 → 1.03r），
    // 所有输出必须在 d ≤ 1.0 内归零，否则会被画布裁出方形硬边
    if (d > 1.02) return float4(0.0);
    // 模糊边界：0.16r 羽化（墨在水中晕开），无硬边但形状清楚
    float body = smoothstep(edgeR + 0.10, edgeR - 0.06, d);
    // 边缘极轻颗粒：保留一点渗化感，不破坏干净填充
    body *= 0.96 + 0.04 * noise(uv * 9.0 + float2(t * 0.20, -t * 0.15));

    // 内部流动：低频大块墨团，两层缓慢交错；
    // swirl 旋转噪声域 → Thinking 时整团墨色缓慢涡旋
    float2 q = uv * 1.15;
    float cs = cos(swirl);
    float sn = sin(swirl);
    q = float2(q.x * cs - q.y * sn, q.x * sn + q.y * cs);
    float n1 = fbm(q + float2(t * 0.34, -t * 0.26));
    float n2 = fbm(q * 1.25 + float2(-t * 0.28, t * 0.32) + n1 * 0.85);
    // 压缩对比：墨场只留大尺度明暗起伏，避免碎斑显脏
    float ink = clamp(0.5 + (n1 * 0.7 + n2 * 0.3 - 0.5) * 0.62, 0.0, 1.0);

    // 干净两阶墨染：主色 → 亮核 wash（大色块平滑过渡，不混第三色）
    float3 col = mix(colMid, colCore, smoothstep(0.30, 0.80, ink));
    // 暗部只作边缘收边：让填充「立得住」，内部保持纯净
    col = mix(col, colDeep, smoothstep(0.58, 0.88, d) * 0.50);
    // 彩墨仅极少量渗染（保持色相干净）
    col = mix(col, colAccent, smoothstep(0.84, 1.0, n2) * 0.10);

    // 2D 哑光：中心弱提亮（无高光、无立体 shading，避免塑料球感）
    col = mix(col, colCore, (1.0 - smoothstep(0.0, 0.95, d)) * 0.16);

    // 外光晕：颜料晕入水中的弥散圈，随能量与音量呼吸；
    // 乘 smoothstep 窗 → 在截断半径处严格归零（否则 alpha 硬跳变会被画布裁成方形残留）
    float halo = exp(-max(d - edgeR, 0.0) * 4.5) * (0.10 + level * 0.14 + energy * 0.06);
    halo *= 1.0 - smoothstep(0.86, 1.00, d);
    col = mix(col, colHalo, halo * 0.55);

    float alpha = body + halo * 0.55;
    alpha = clamp(alpha, 0.0, 1.0);
    // 预乘 alpha（Skia RuntimeShader 语义）
    return half4(col * alpha, alpha);
}
"""

/** 相位 → 内部流速倍率（设计文档 §2.1：Idle 慢、Listening 中、Speaking 快） */
private fun flowSpeedOf(phase: VoiceCallPhase): Float = when (phase) {
    VoiceCallPhase.Speaking -> 2.6f
    VoiceCallPhase.Listening -> 1.15f
    VoiceCallPhase.Transcribing -> 1.7f
    VoiceCallPhase.Thinking -> 1.5f
    VoiceCallPhase.Idle -> 0.55f
}

/** 相位 → 能量（驱动光晕/高光/彩墨强度与背景联动） */
private fun energyOf(phase: VoiceCallPhase): Float = when (phase) {
    VoiceCallPhase.Speaking -> 1f
    VoiceCallPhase.Thinking -> 0.55f
    VoiceCallPhase.Transcribing -> 0.45f
    VoiceCallPhase.Listening -> 0.3f
    VoiceCallPhase.Idle -> 0f
}

@Composable
fun VoiceSphere(
    phase: VoiceCallPhase,
    voice: String,
    level: Float,
    modifier: Modifier = Modifier,
    light: Boolean = false,
) {
    val palette = if (voice == "tide") TIDE else STELLA

    // ---- 相位参数平滑过渡（设计文档 §2.5：速度 600ms 插值，不瞬切） ----
    val flowSpeed by animateFloatAsState(
        targetValue = flowSpeedOf(phase),
        animationSpec = tween(600, easing = EaseInOut),
        label = "flow-speed",
    )
    val energy by animateFloatAsState(
        targetValue = energyOf(phase),
        animationSpec = tween(600, easing = EaseInOut),
        label = "energy",
    )
    val swirlSpeed by animateFloatAsState(
        targetValue = if (phase == VoiceCallPhase.Thinking) 0.55f else 0f,
        animationSpec = tween(900, easing = EaseInOut),
        label = "swirl-speed",
    )

    val haloDuration = when (phase) {
        VoiceCallPhase.Speaking -> 1300
        VoiceCallPhase.Listening -> 2200
        VoiceCallPhase.Transcribing -> 1400
        else -> 6000
    }
    val transition = rememberInfiniteTransition(label = "voice")
    val breath by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(haloDuration, easing = EaseInOut), RepeatMode.Reverse),
        label = "breath",
    )
    val flowA by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(if (phase == VoiceCallPhase.Speaking) 5200 else 11000, easing = EaseInOut),
            RepeatMode.Reverse,
        ),
        label = "flow-a",
    )
    val flowB by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(if (phase == VoiceCallPhase.Speaking) 4200 else 14000, easing = EaseInOut),
            RepeatMode.Reverse,
        ),
        label = "flow-b",
    )
    val spin by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing)),
        label = "spin",
    )
    val pulse by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = EaseInOut), RepeatMode.Reverse),
        label = "pulse",
    )
    // 音量包络：起音快（90ms）、衰减慢（320ms）→ 说话脉动跟手、停顿回落柔和
    val smoothLevel = remember { Animatable(0f) }
    LaunchedEffect(level) {
        val target = level.coerceIn(0f, 1f)
        val rising = target > smoothLevel.value
        smoothLevel.animateTo(
            targetValue = target,
            animationSpec = tween(if (rising) 90 else 320, easing = EaseOut),
        )
    }

    // ---- 入场：scale 0.86→1.0（spring ζ≈0.8）+ 淡入 240ms（设计文档 §2.5） ----
    val entranceScale = remember { Animatable(0.86f) }
    val entranceAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entranceAlpha.animateTo(1f, tween(240, easing = EaseOut))
    }
    LaunchedEffect(Unit) {
        entranceScale.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 260f))
    }

    val density = LocalDensity.current
    val sphereShader = remember {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            runCatching { RuntimeShader(FLUID_SPHERE_AGSL) }.getOrNull()
        } else {
            null
        }
    }
    val paint = remember { Paint().apply { isAntiAlias = true } }
    // 着色器时间积分器：time += dt * flowSpeed，swirl += dt * swirlSpeed。
    // 相位切换只改速度、不改时间 → 流动连续无跳变。
    val lastNanos = remember { longArrayOf(0L) }
    val clock = remember { floatArrayOf(0f, 0f) } // [flowTime, swirlAngle]

    // 低版本回退：彩色墨染贴图
    val context = LocalContext.current
    val tideVoice = voice == "tide"
    val inkMain = remember(tideVoice) {
        android.graphics.BitmapFactory.decodeResource(
            context.resources,
            if (tideVoice) R.drawable.voice_ink_tide_main else R.drawable.voice_ink_stella_main,
        ).asImageBitmap()
    }
    val inkFlow = remember(tideVoice) {
        android.graphics.BitmapFactory.decodeResource(
            context.resources,
            if (tideVoice) R.drawable.voice_ink_tide_flow else R.drawable.voice_ink_stella_flow,
        ).asImageBitmap()
    }
    val inkDeep = remember(tideVoice) {
        android.graphics.BitmapFactory.decodeResource(
            context.resources,
            if (tideVoice) R.drawable.voice_ink_tide_deep else R.drawable.voice_ink_stella_deep,
        ).asImageBitmap()
    }
    val inkEdge = remember(tideVoice) {
        android.graphics.BitmapFactory.decodeResource(
            context.resources,
            if (tideVoice) R.drawable.voice_ink_tide_edge else R.drawable.voice_ink_stella_edge,
        ).asImageBitmap()
    }
    val blurPx = with(density) { 2.dp.toPx() }
    val blurSupported = android.os.Build.VERSION.SDK_INT >= 31

    Box(
        modifier
            .graphicsLayer {
                scaleX = entranceScale.value
                scaleY = entranceScale.value
                alpha = entranceAlpha.value
            },
    ) {
        val idle = 0.95f + breath * 0.05f
        // 音量驱动半径 +18%：说话时明显变大、停顿回落（2D 墨染球的「呼吸」）
        val gain = smoothLevel.value * 0.18f
        val speakGain = if (phase == VoiceCallPhase.Speaking) pulse * 0.03f else 0f
        val scale = idle + gain + speakGain

        if (sphereShader != null) {
            // ---------- AGSL 流体球 ----------
            Canvas(Modifier.matchParentSize()) {
                val side = minOf(size.width, size.height).toFloat()
                if (side <= 0f) return@Canvas
                val cx = size.width / 2f
                val cy = size.height / 2f
                // 0.34：着色器安全半径 1.0r + 画布余量，任何 scale 下都不会被裁出方边
                val radius = side * 0.34f * scale
                // 按相位速度积分时间（首帧 dt=0）
                val now = System.nanoTime()
                val last = lastNanos[0]
                val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                lastNanos[0] = now
                clock[0] += dt * flowSpeed
                clock[1] += dt * swirlSpeed
                sphereShader.setFloatUniform("resolution", size.width, size.height)
                sphereShader.setFloatUniform("center", cx, cy)
                sphereShader.setFloatUniform("radius", radius)
                sphereShader.setFloatUniform("time", clock[0])
                sphereShader.setFloatUniform("level", smoothLevel.value)
                sphereShader.setFloatUniform("energy", energy)
                sphereShader.setFloatUniform("swirl", clock[1])
                sphereShader.setFloatUniform(
                    "colCore", palette.core.red, palette.core.green, palette.core.blue,
                )
                sphereShader.setFloatUniform(
                    "colMid", palette.mid.red, palette.mid.green, palette.mid.blue,
                )
                sphereShader.setFloatUniform(
                    "colDeep", palette.deep.red, palette.deep.green, palette.deep.blue,
                )
                sphereShader.setFloatUniform(
                    "colAccent", palette.accent.red, palette.accent.green, palette.accent.blue,
                )
                sphereShader.setFloatUniform(
                    "colHalo", palette.halo.red, palette.halo.green, palette.halo.blue,
                )
                paint.reset()
                paint.isAntiAlias = true
                paint.shader = sphereShader
                drawContext.canvas.nativeCanvas.drawRect(
                    0f, 0f, size.width, size.height, paint,
                )
                paint.shader = null
            }
        } else {
            // ---------- 回退：实心底 + 彩色墨染贴图 ----------
            Canvas(
                Modifier.matchParentSize().let { base ->
                    if (blurSupported) {
                        base.graphicsLayer {
                            renderEffect = BlurEffect(blurPx, blurPx, TileMode.Decal)
                        }
                    } else base
                },
            ) {
                val side = minOf(size.width, size.height).toFloat()
                if (side <= 0f) return@Canvas
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = side * 0.34f * scale
                drawCircle(
                    color = palette.halo.copy(alpha = 0.10f + breath * 0.05f + smoothLevel.value * 0.05f),
                    radius = r * 1.30f,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.core.copy(alpha = if (light) 0.72f else 0.86f),
                            palette.mid.copy(alpha = if (light) 0.84f else 0.90f),
                            palette.deep.copy(alpha = if (light) 0.52f else 0.62f),
                            palette.deep.copy(alpha = 0f),
                        ),
                        center = Offset(cx - r * 0.08f, cy - r * 0.10f),
                        radius = r * 1.05f,
                    ),
                    radius = r * 1.05f,
                    center = Offset(cx, cy),
                )
                fun layer(
                    bmp: ImageBitmap,
                    alpha: Float,
                    rotDeg: Float,
                    sc: Float,
                    dx: Float,
                    dy: Float,
                    blend: BlendMode,
                ) {
                    val half = r * sc
                    val c = Offset(cx + r * dx, cy + r * dy)
                    rotate(rotDeg, pivot = c) {
                        drawImage(
                            image = bmp,
                            dstOffset = IntOffset(
                                (c.x - half).roundToInt(),
                                (c.y - half).roundToInt(),
                            ),
                            dstSize = IntSize(
                                (half * 2f).roundToInt(),
                                (half * 2f).roundToInt(),
                            ),
                            alpha = alpha,
                            blendMode = blend,
                        )
                    }
                }
                val fa = flowA - 0.5f
                val fb = flowB - 0.5f
                layer(inkMain, 0.95f, spin * 0.15f + fa * 12f, 1.02f, fa * 0.04f, fb * 0.03f, BlendMode.SrcOver)
                layer(inkFlow, 0.80f, -spin * 0.22f + fb * 18f, 0.84f, -0.06f + fa * 0.06f, -0.07f + fb * 0.05f, BlendMode.Screen)
                layer(inkEdge, 0.55f, spin * 0.30f + fb * 22f, 0.72f, 0.07f + fb * 0.08f, 0.05f + fa * 0.07f, BlendMode.Screen)
                layer(inkDeep, 0.55f, -spin * 0.12f - fb * 14f, 1.04f, 0.05f + fb * 0.05f, 0.08f + fb * 0.05f, BlendMode.SrcOver)
                layer(inkEdge, 0.42f, spin * 0.08f + fb * 10f, 1.14f, fb * 0.05f, fa * 0.05f, BlendMode.Screen)
            }
        }

        // ---- 状态化光效：全部柔边，无硬描边（设计文档 §2.1） ----
        Canvas(Modifier.matchParentSize()) {
            val side = minOf(size.width, size.height).toFloat()
            if (side <= 0f) return@Canvas
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = side * 0.34f * scale
            when (phase) {
                VoiceCallPhase.Thinking -> {
                    // 思考彗星：sweep 渐变柔弧（尾迹渐隐），替代旧版硬边圆环；
                    // 内部墨色同时由 shader swirl 涡旋
                    val arcR = r * 0.94f
                    val sweep = Brush.sweepGradient(
                        0f to Color.Transparent,
                        0.42f to Color.Transparent,
                        0.72f to palette.halo.copy(alpha = 0.04f),
                        0.90f to palette.halo.copy(alpha = 0.20f + breath * 0.08f),
                        0.97f to palette.core.copy(alpha = 0.38f),
                        1f to Color.Transparent,
                        center = Offset(cx, cy),
                    )
                    rotate(spin * 6f, pivot = Offset(cx, cy)) {
                        drawCircle(
                            brush = sweep,
                            radius = arcR,
                            center = Offset(cx, cy),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 7.dp.toPx(),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            ),
                        )
                    }
                }
                VoiceCallPhase.Speaking -> {
                    // 外扩涟漪 ×3：错峰发射、渐扩渐隐；音量越大越明显
                    val strength = 0.35f + smoothLevel.value * 0.65f
                    for (i in 0..2) {
                        val p = (pulse + i / 3f) % 1f
                        val fade = (1f - p) * (1f - p)
                        drawCircle(
                            color = palette.halo.copy(alpha = 0.20f * fade * strength),
                            radius = r * (0.86f + p * 0.12f),
                            center = Offset(cx, cy),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = (1.2f + 2.2f * (1f - p)).dp.toPx(),
                            ),
                        )
                    }
                }
                VoiceCallPhase.Listening -> {
                    // 聆听呼吸光环：随音量与呼吸明暗（柔边径向渐变，无硬圈）
                    val glow = 0.05f + smoothLevel.value * 0.10f + breath * 0.03f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                palette.halo.copy(alpha = glow),
                                Color.Transparent,
                            ),
                            center = Offset(cx, cy),
                            radius = r * 1.0f,
                        ),
                        radius = r * 1.0f,
                        center = Offset(cx, cy),
                    )
                }
                else -> Unit
            }
        }
    }
}
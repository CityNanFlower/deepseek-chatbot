package io.github.citynanflower.deepseekchat.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import io.github.citynanflower.deepseekchat.ui.VoiceCallColors
import io.github.citynanflower.deepseekchat.ui.components.DSSwitch
import io.github.citynanflower.deepseekchat.ui.components.DsIcons
import io.github.citynanflower.deepseekchat.ui.components.VoiceSphere
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import io.github.citynanflower.deepseekchat.voice.VoiceCallPhase
import io.github.citynanflower.deepseekchat.voice.VoiceCallState
import io.github.citynanflower.deepseekchat.voice.VoiceScenario
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/** 语言切换后重新取值：每次按当前语言翻译。 */
private fun phaseStatus(phase: VoiceCallPhase): String = when (phase) {
    VoiceCallPhase.Idle -> tr("点击麦克风开始")
    VoiceCallPhase.Listening -> tr("正在聆听")
    VoiceCallPhase.Transcribing -> tr("正在识别")
    VoiceCallPhase.Thinking -> tr("正在思考")
    VoiceCallPhase.Speaking -> tr("正在说话")
    else -> ""
}

/** 文字转录面板的一轮对话 */
data class VoiceTranscriptTurn(val isUser: Boolean, val text: String, val isStreaming: Boolean = false)

/**
 * 语音通话全屏层（对齐 Web voiceCall/VoiceCallOverlay.module.css，双端同一版式）：
 * 流体球 + 实时字幕 + 麦克风/挂断/文字转录三键；顶部情景与设置。
 * 文字模式：页面以转录为主，语音球退到底部作为半透明背景。
 */
@Composable
fun VoiceCallScreen(
    state: VoiceCallState,
    sessionTitle: String,
    light: Boolean,
    transcriptTurns: List<VoiceTranscriptTurn>,
    onClose: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleTextMode: () -> Unit,
    onScenarioOpen: () -> Unit,
    onSettingsOpen: () -> Unit,
) {
    val colors = VoiceCallColors.of(light)
    val scale = LocalFontScale.current
    // 通话时长：进入页面即开始计时（关闭/退出即重置）
    var elapsedSec by remember { androidx.compose.runtime.mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        while (true) {
            elapsedSec = (System.currentTimeMillis() - start) / 1000
            kotlinx.coroutines.delay(1000)
        }
    }
    val elapsedText = if (elapsedSec >= 3600) {
        "%d:%02d:%02d".format(elapsedSec / 3600, (elapsedSec % 3600) / 60, elapsedSec % 60)
    } else {
        "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60)
    }

    Box(Modifier.fillMaxSize()) {
        // 呼吸氛围背景：铺满全屏（含状态栏/导航栏区域），音色弥散光 + 无缝流动光带
        CallAmbient(light = light, phase = state.phase, voice = state.voice, modifier = Modifier.matchParentSize())
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            // ---------- 顶栏：通话时长 + 场景选择 + 设置 ----------
            // 场景选择固定在屏幕中线，不随时长文字宽度变化而漂移
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    elapsedText,
                    fontSize = (22 * scale).sp,
                    lineHeight = (30 * scale).sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.fg,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                ScenarioPill(
                    colors,
                    state.scenario,
                    onScenarioOpen,
                    modifier = Modifier.align(Alignment.Center),
                )
                CallIconButton(
                    colors,
                    icon = DsIcons.sliders,
                    contentDescription = tr("通话设置"),
                    modifier = Modifier.align(Alignment.CenterEnd),
                    size = 44.dp,
                    iconSize = 18.dp,
                ) { onSettingsOpen() }
            }

            // ---------- 舞台 ----------
            Box(Modifier.fillMaxWidth().weight(1f)) {
                SphereAnchor(state, light)
                if (state.textMode) {
                    TranscriptPane(colors, transcriptTurns)
                } else {
                    LiveLayer(colors, state, Modifier.align(Alignment.BottomCenter))
                }
            }

            // ---------- 底部三键（玻璃条：深色 12% 白 / 浅色 80% 白） ----------
            Box(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp)
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (light) Color(0xCCFFFFFF) else Color(0x1FFFFFFF))
                    .border(1.dp, colors.border, RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MicCircleButton(colors, micOn = state.micEnabled, light = light, onToggleMic)
                    HangupButton(onClose)
                    TextModeButton(colors, on = state.textMode, light = light, onToggleTextMode)
                }
            }

            Text(
                tr("轻点麦克风开始，回答自动朗读"),
                fontSize = 12.sp * scale,
                lineHeight = 18.sp * scale,
                color = colors.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 8.dp),
            )
        }
    }
}

/**
 * 通话页呼吸背景：底色 + 音色弥散光 + 两条无缝循环的斜向光带。
 * - 色调跟随音色（海星暖金 / 暗潮深蓝），与品牌蓝混合，球体与背景同呼吸；
 * - 光带循环区间按「带宽 + 旋转倾斜余量」计算，端点完全离屏 → 重置零闪跳；
 * - 能量随相位变化（Speaking 最亮、Idle 最弱），600ms 平滑过渡；
 * - 与球体分层：背景只提供「空气感」，不加任何硬边/几何图形。
 */
@Composable
private fun CallAmbient(light: Boolean, phase: VoiceCallPhase, voice: String, modifier: Modifier = Modifier) {
    val brand = io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors.current.brand
    // 音色氛围色：stella 暖金 / tide 深蓝，与品牌蓝各占一半，保持页面底色不跑偏
    val voiceTint = if (voice == "tide") Color(0xFF4D6BFE) else Color(0xFFFFC94D)
    val tint = androidx.compose.ui.graphics.lerp(brand, voiceTint, 0.5f)
    val active = phase == VoiceCallPhase.Speaking || phase == VoiceCallPhase.Listening
    val energy by animateFloatAsState(
        targetValue = when (phase) {
            VoiceCallPhase.Speaking -> 1f
            VoiceCallPhase.Listening -> 0.55f
            VoiceCallPhase.Transcribing -> 0.5f
            VoiceCallPhase.Thinking -> 0.4f
            VoiceCallPhase.Idle -> 0f
        },
        animationSpec = tween(600, easing = EaseInOut),
        label = "ambient-energy",
    )
    val transition = rememberInfiniteTransition(label = "ambient")
    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 2800 else 6400, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ambient-breath",
    )
    // 竖向持续流动（单向循环，区间含离屏余量 → 无缝）
    val flowY by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                if (active) 6500 else 11000,
                easing = androidx.compose.animation.core.LinearEasing,
            ),
        ),
        label = "ambient-flow-y",
    )
    // 横向持续流动（与竖向叠加 → 两个方向都在动）
    val flowX by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                if (active) 8000 else 13500,
                easing = androidx.compose.animation.core.LinearEasing,
            ),
        ),
        label = "ambient-flow-x",
    )
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        // 1) 斜向底色渐变（参考实拍：深色 = 深海军蓝 → 近黑；浅色 = 白蓝 → 淡蓝灰）
        drawRect(
            Brush.linearGradient(
                colors = if (light) {
                    listOf(Color(0xFFFBFDFF), Color(0xFFEDF3FF), Color(0xFFDCE7FA))
                } else {
                    listOf(Color(0xFF0E1B3E), Color(0xFF060B19), Color(0xFF02040A))
                },
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )
        // 2) 竖向双光带：自下而上持续循环（活跃时加速）。
        //    倾斜 -18°、横向跨度 2.2w → 旋转后竖向投影余量 ≈ 1.1w·sin18° ≈ 0.34w；
        //    循环区间 = 屏高 + 带宽 + 2×余量，端点整条离屏 → 重置无闪跳。
        rotate(degrees = -18f, pivot = Offset(w * 0.5f, h * 0.45f)) {
            val margin = w * 0.40f
            val bandH = h * 0.55f
            val travel = h + bandH + margin * 2f
            val a1 = (if (light) 0.07f else 0.09f) + breath * 0.03f + energy * 0.045f
            val yA = h + margin - travel * flowY
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        tint.copy(alpha = a1 * 0.55f),
                        tint.copy(alpha = a1),
                        tint.copy(alpha = a1 * 0.45f),
                        Color.Transparent,
                    ),
                    start = Offset(0f, yA),
                    end = Offset(0f, yA + bandH),
                ),
                topLeft = Offset(-w * 0.6f, yA),
                size = Size(w * 2.2f, bandH),
            )
            // 反向的第二条（更淡、更窄）
            val bandHB = h * 0.34f
            val travelB = h + bandHB + margin * 2f
            val a2 = (if (light) 0.045f else 0.055f) + breath * 0.02f + energy * 0.03f
            val yB = -margin - bandHB + travelB * (1f - flowY)
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        tint.copy(alpha = a2 * 0.5f),
                        tint.copy(alpha = a2),
                        Color.Transparent,
                    ),
                    start = Offset(0f, yB),
                    end = Offset(0f, yB + bandHB),
                ),
                topLeft = Offset(-w * 0.6f, yB),
                size = Size(w * 2.2f, bandHB),
            )
        }
        // 3) 横向穿行的柔光带：与竖向叠加，背景从两个方向持续流动。
        //    倾斜 14°、竖向跨度 1.5h → 横向投影余量 ≈ 0.75h·sin14° ≈ 0.18h，取 0.25h 保险。
        rotate(degrees = 14f, pivot = Offset(w * 0.5f, h * 0.5f)) {
            val marginX = h * 0.25f
            val bandW = w * 0.42f
            val travelX = w + bandW + marginX * 2f
            val xC = -marginX - bandW + travelX * flowX
            val aC = (if (light) 0.045f else 0.055f) + breath * 0.02f + energy * 0.035f
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        tint.copy(alpha = aC),
                        Color.Transparent,
                    ),
                    startX = xC,
                    endX = xC + bandW,
                ),
                topLeft = Offset(xC, -h * 0.25f),
                size = Size(bandW, h * 1.5f),
            )
        }
        // 4) 球体后方的呼吸光（音色混合色，与球体同色系）
        val top = Offset(w * 0.5f, h * 0.38f)
        val topAlpha = (if (light) 0.07f else 0.09f) + breath * 0.03f + energy * 0.06f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tint.copy(alpha = topAlpha), Color.Transparent),
                center = top,
                radius = w * 1.0f,
            ),
            radius = w * 1.0f,
            center = top,
        )
        // 5) 左下副光：拉开层次
        val low = Offset(w * 0.14f, h * 0.86f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    tint.copy(alpha = (if (light) 0.035f else 0.03f) + breath * 0.02f + energy * 0.02f),
                    Color.Transparent,
                ),
                center = low,
                radius = w * 0.7f,
            ),
            radius = w * 0.7f,
            center = low,
        )
    }
}

/** 语音球固定锚点：通话/文字转录两种模式共用同一个居中锚点 */
@Composable
private fun SphereAnchor(state: VoiceCallState, light: Boolean) {
    BoxWithConstraints(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        // 球体画布：clamp(220dp, 38vh, 280dp)；墨染球本体约占画布 68%（其余留给羽化/光晕）
        val orbSize = with(density) {
            val vh = maxHeight * 0.38f
            val min = 220.dp
            val max = 280.dp
            if (vh < min) min else if (vh > max) max else vh
        }
        val bottomPad = with(density) {
            val clamp = maxHeight * 0.10f
            if (clamp < 48.dp) 48.dp else if (clamp > 96.dp) 96.dp else clamp
        }
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = bottomPad)
                // 球心略高于舞台中心（约 42%），给下方状态/字幕留出空间
                .offset(y = -(maxHeight * 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            val orbModifier = if (state.textMode) {
                // 文字模式：球体退到毛玻璃后面
                Modifier
                    .size(orbSize)
                    .blur(26.dp)
                    .alpha(0.7f)
            } else {
                Modifier.size(orbSize)
            }
            VoiceSphere(
                phase = state.phase,
                voice = state.voice,
                level = state.level,
                light = light,
                modifier = orbModifier,
            )
        }
    }
}

/** 通话模式：状态点 + 实时字幕 */
@Composable
private fun LiveLayer(colors: VoiceCallColors, state: VoiceCallState, modifier: Modifier = Modifier) {
    val scale = LocalFontScale.current
    Column(
        modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ThinkingDots(color = colors.fg)
            Text(
                phaseStatus(state.phase),
                fontSize = 14.sp * scale,
                lineHeight = 22.sp * scale,
                color = colors.fg,
            )
        }
        // 字幕区固定高度（用户 1 行 + 助手 2 行 + 间距）：
        // 逐字换行不会改变布局高度，球体不会上下跳（设计文档 §2.4）。
        Column(
            Modifier
                .widthIn(max = 400.dp)
                .height(78.dp)
                .padding(horizontal = 12.dp),
        ) {
            if (state.userText.isNotBlank()) {
                androidx.compose.material3.Text(
                    text = state.userText,
                    fontSize = 15.sp * scale,
                    lineHeight = 24.sp * scale,
                    color = colors.fg,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (state.assistantText.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = state.assistantText,
                    fontSize = 15.sp * scale,
                    lineHeight = 24.sp * scale,
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (state.userText.isBlank() && state.assistantText.isBlank()) {
                Text(
                    tr("直接说话即可。"),
                    fontSize = 13.sp * scale,
                    lineHeight = 20.sp * scale,
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** 文字转录模式：毛玻璃转录列表（用户右/助手左，气泡对齐 Web） */
@Composable
private fun TranscriptPane(colors: VoiceCallColors, turns: List<VoiceTranscriptTurn>) {
    val scale = LocalFontScale.current
    val listState = rememberLazyListState()
    LaunchedEffect(turns.size, turns.lastOrNull()?.text?.length) {
        if (turns.isNotEmpty()) {
            listState.animateScrollToItem(turns.lastIndex)
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .padding(top = 18.dp, bottom = 28.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(colors.transcriptBg)
            .border(1.dp, colors.transcriptBorder, RoundedCornerShape(22.dp)),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (turns.isNotEmpty()) {
            items(turns) { turn ->
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = if (turn.isUser) Alignment.End else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        if (turn.isUser) tr("你", en = "You") else "DeepSeek",
                        fontSize = 11.sp * scale,
                        lineHeight = 16.sp * scale,
                        color = colors.muted,
                    )
                    Box(
                        Modifier
                            .widthIn(max = 320.dp)
                            .clip(
                                RoundedCornerShape(
                                    topStart = 16.dp,
                                    topEnd = 16.dp,
                                    bottomStart = if (turn.isUser) 16.dp else 5.dp,
                                    bottomEnd = if (turn.isUser) 5.dp else 16.dp,
                                )
                            )
                            .background(if (turn.isUser) colors.turnUserBg else colors.panel)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        if (turn.isUser) {
                            Text(
                                turn.text,
                                fontSize = 14.sp * scale,
                                lineHeight = 23.sp * scale,
                                color = colors.fg,
                            )
                        } else {
                            // 助手回答是 markdown：粗体/列表/代码按富文本渲染（用户提问保持纯文本）；
                            // 流式中的最后一轮启用预闭合，避免闪出单独的 **
                            io.github.citynanflower.deepseekchat.ui.components.MarkdownText(
                                markdown = turn.text,
                                streaming = turn.isStreaming,
                                contentColor = colors.fg,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 部件
// ---------------------------------------------------------------------------

@Composable
private fun CallIconButton(
    colors: VoiceCallColors,
    icon: androidx.compose.ui.graphics.painter.Painter? = null,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 36.dp,
    iconSize: androidx.compose.ui.unit.Dp = 16.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.iconBg)
            .border(1.dp, colors.border, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(
                painter = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize),
                tint = colors.iconFg,
            )
        } else {
            // 关闭键：自绘 X（对齐 IconCloseOutline16）
            Box(
                Modifier
                    .size(13.dp, 1.6.dp)
                    .graphicsLayer { rotationZ = 45f }
                    .background(colors.iconFg, RoundedCornerShape(1.dp)),
            )
            Box(
                Modifier
                    .size(13.dp, 1.6.dp)
                    .graphicsLayer { rotationZ = -45f }
                    .background(colors.iconFg, RoundedCornerShape(1.dp)),
            )
        }
    }
}

@Composable
private fun ScenarioPill(
    colors: VoiceCallColors,
    scenario: VoiceScenario,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale = LocalFontScale.current
    Row(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(colors.panel)
            .border(1.dp, colors.border, RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 2x2 圆点
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.size(3.dp).background(colors.fg, RoundedCornerShape(1.dp)))
                Box(Modifier.size(3.dp).background(colors.fg, RoundedCornerShape(1.dp)))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.size(3.dp).background(colors.fg, RoundedCornerShape(1.dp)))
                Box(Modifier.size(3.dp).background(colors.fg, RoundedCornerShape(1.dp)))
            }
        }
        Text(
            scenario.label,
            fontSize = 14.sp * scale,
            lineHeight = 20.sp * scale,
            color = colors.fg,
            maxLines = 1,
        )
    }
}

/** 状态行的三个跳动圆点（dot 1.3s 关键帧，错峰 0.16s/0.32s） */
@Composable
fun ThinkingDots(color: Color) {
    val transition = rememberInfiniteTransition(label = "dots")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing)),
        label = "dot-cycle",
    )
    val tyPx = with(androidx.compose.ui.platform.LocalDensity.current) { 2.dp.toPx() }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(0f, 0.16f, 0.32f).forEach { phase ->
            val p = (t + phase) % 1f
            // 0-40% 上升（0.25→0.95，-2px），40%-100% 回落
            val rise = if (p < 0.4f) p / 0.4f else 1f - (p - 0.4f) / 0.6f
            val eased = 0.5f - 0.5f * kotlin.math.cos(Math.PI * rise.toDouble()).toFloat()
            Box(
                Modifier
                    .size(5.dp)
                    .graphicsLayer { translationY = -tyPx * eased }
                    .alpha(0.25f + 0.7f * eased)
                    .background(color, CircleShape),
            )
        }
    }
}

/** 麦克风圆钮（64dp）：白圆 + 黑实心麦克风（深色模式相反），静音时斜线划入。 */
/**
 * 底部悬浮圆钮：统一 64dp、投影 + 1dp 边框线（用户要求三个按钮样式一致）。
 */
@Composable
private fun CallCircleButton(
    background: Color,
    borderColor: Color,
    spotColor: Color = Color(0x33000000),
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .size(64.dp)
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                ambientColor = Color(0x1F000000),
                spotColor = spotColor,
            )
            .clip(CircleShape)
            .background(background)
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun MicCircleButton(
    colors: VoiceCallColors,
    micOn: Boolean,
    light: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (light) Color.White else Color(0xFF1C1C1E)
    val border = if (light) Color(0x1A000000) else Color(0x24FFFFFF)
    val fg = if (micOn) {
        if (light) Color(0xFF111114) else Color.White
    } else {
        if (light) Color(0xFF111114).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.45f)
    }
    CallCircleButton(background = bg, borderColor = border, onClick = onClick) {
        MicGlyph(
            color = fg,
            muted = !micOn,
            modifier = Modifier.size(32.dp),
        )
    }
}

/**
 * 自绘麦克风（设计文档 §2.3）：胶囊 + 弧形托架 + 短杆，1.8dp 圆头描边；
 * 静音不是换图标，而是一条斜线从右下向左上「划入」（progress 0→1，220ms）。
 */
@Composable
private fun MicGlyph(color: Color, muted: Boolean, modifier: Modifier = Modifier) {
    val slash by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (muted) 1f else 0f,
        animationSpec = tween(220),
        label = "mic-slash",
    )
    Canvas(modifier) {
        val w = size.width
        val cx = w / 2f
        val stroke = (w * 0.075f).coerceAtLeast(1.dp.toPx())
        val round = androidx.compose.ui.graphics.StrokeCap.Round
        // 上半：高瘦的实心胶囊（拉高但不变瘦）
        val capW = w * 0.34f
        val capH = w * 0.54f
        val capTop = w * 0.13f
        drawRoundRect(
            color = color,
            topLeft = Offset(cx - capW / 2f, capTop),
            size = Size(capW, capH),
            cornerRadius = CornerRadius(capW / 2f, capW / 2f),
            style = androidx.compose.ui.graphics.drawscope.Fill,
        )
        // 下半：浅 U 弧托架（椭圆压扁 → 两端翘起、中间下沉，宽度大于胶囊「括住」它）
        val cradleW = w * 0.62f
        val cradleH = w * 0.26f
        val cradleTop = capTop + capH * 0.74f
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - cradleW / 2f, cradleTop),
            size = Size(cradleW, cradleH),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke, cap = round),
        )
        // 静音斜线：左上 → 右下划入
        if (slash > 0f) {
            val start = Offset(w * 0.12f, w * 0.12f)
            val end = Offset(w * 0.88f, w * 0.88f)
            val dx = end.x - start.x
            val dy = end.y - start.y
            drawLine(
                color = color,
                start = start,
                end = Offset(start.x + dx * slash, start.y + dy * slash),
                strokeWidth = w * 0.07f,
                cap = round,
            )
        }
    }
}

/** 挂断钮（68dp 红色，电话图标旋转 135°） */
@Composable
private fun HangupButton(onClose: () -> Unit) {
    CallCircleButton(
        background = Color(0xFFE5484D),
        borderColor = Color(0x40FFFFFF),
        spotColor = Color(0x40B32227),
        onClick = onClose,
    ) {
        Icon(
            painter = DsIcons.phone,
            contentDescription = tr("结束通话"),
            modifier = Modifier
                .size(26.dp)
                .graphicsLayer { rotationZ = 135f },
            tint = Color.White,
        )
    }
}

/** 文字模式钮（60dp，「字」） */
@Composable
private fun TextModeButton(colors: VoiceCallColors, on: Boolean, light: Boolean, onClick: () -> Unit) {
    val scale = LocalFontScale.current
    val bg = when {
        on && light -> Color(0xFFE8F0FF)
        on -> Color(0xFF243B6B)
        light -> Color.White
        else -> Color(0xFF1C1C1E)
    }
    val border = when {
        on -> colors.activeBorder
        light -> Color(0x1A000000)
        else -> Color(0x24FFFFFF)
    }
    CallCircleButton(background = bg, borderColor = border, onClick = onClick) {
        Text(
            tr("字", en = "CC"),
            fontSize = 19.sp * scale,
            fontWeight = FontWeight.SemiBold,
            color = if (on) colors.activeFg else colors.fg,
        )
    }
}

// ---------------------------------------------------------------------------
// 底部面板（情景 / 设置）
// ---------------------------------------------------------------------------

@Composable
fun VoiceCallSheetBackdrop(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x80040C18))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            AnimatedVisibility(
                visible = true,
                enter = slideInVertically(tween(220, easing = EaseInOut)) { it / 3 } + fadeIn(tween(220)),
                exit = fadeOut(tween(160)),
            ) {
                content()
            }
        }
    }
}

@Composable
fun VoiceScenarioSheet(
    colors: VoiceCallColors,
    selected: VoiceScenario,
    onSelect: (VoiceScenario) -> Unit,
) {
    val scale = LocalFontScale.current
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(colors.sheetBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Text(
            tr("选择情景"),
            fontSize = 16.sp * scale,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 24.sp * scale,
            color = colors.fg,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        )
        VoiceScenario.entries.forEach { scenario ->
            val on = scenario == selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (on) colors.sheetOptionActive else colors.sheetOption)
                    .border(
                        1.dp,
                        if (on) colors.optionOnBorder else Color.Transparent,
                        RoundedCornerShape(14.dp),
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSelect(scenario) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        scenario.label,
                        fontSize = 14.sp * scale,
                        lineHeight = 22.sp * scale,
                        color = colors.fg,
                    )
                    Text(
                        scenario.desc,
                        fontSize = 12.sp * scale,
                        lineHeight = 18.sp * scale,
                        color = colors.muted,
                    )
                }
                if (on) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .background(Color(0xFF7DB4FF), CircleShape)
                            .border(4.dp, Color(0x297DB4FF), CircleShape),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
fun VoiceSettingsSheet(
    colors: VoiceCallColors,
    voice: String,
    searchEnabled: Boolean,
    searchAvailable: Boolean,
    onVoiceChange: (String) -> Unit,
    onSearchChange: (Boolean) -> Unit,
) {
    val scale = LocalFontScale.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(colors.sheetBg)
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Text(
            tr("通话设置"),
            fontSize = 16.sp * scale,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 24.sp * scale,
            color = colors.fg,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        )
        // 朗读音色
        Text(
            tr("朗读音色"),
            fontSize = 12.sp * scale,
            lineHeight = 18.sp * scale,
            color = colors.muted,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            VoiceOptionCard(
                colors = colors,
                name = tr("海星（女声）"),
                stella = true,
                selected = voice == "stella",
                onClick = { onVoiceChange("stella") },
                modifier = Modifier.weight(1f),
            )
            VoiceOptionCard(
                colors = colors,
                name = tr("暗潮（男声）"),
                stella = false,
                selected = voice == "tide",
                onClick = { onVoiceChange("tide") },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(18.dp))
        // 智能搜索
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                tr("智能搜索"),
                fontSize = 12.sp * scale,
                lineHeight = 18.sp * scale,
                color = colors.muted,
            )
            DSSwitch(on = searchEnabled && searchAvailable, onChange = { if (searchAvailable) onSearchChange(it) })
        }
        Text(
            if (searchAvailable) tr("通话中按需联网（仅极速模式）") else tr("当前模式不支持联网搜索"),
            fontSize = 12.sp * scale,
            lineHeight = 18.sp * scale,
            color = colors.muted,
            modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.border),
        )
        Text(
            tr("语音通话不启用深度思考，以降低延迟"),
            fontSize = 12.sp * scale,
            lineHeight = 18.sp * scale,
            color = colors.muted,
            modifier = Modifier.padding(top = 14.dp),
        )
    }
}

@Composable
private fun VoiceOptionCard(
    colors: VoiceCallColors,
    name: String,
    stella: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale = LocalFontScale.current
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.sheetOptionActive else colors.sheetOption)
            .border(
                1.dp,
                if (selected) colors.optionOnBorder else Color.Transparent,
                RoundedCornerShape(16.dp),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        VoiceCapsule(
            stella = stella,
            modifier = Modifier.size(width = 68.dp, height = 34.dp),
        )
        Text(
            name,
            fontSize = 14.sp * scale,
            lineHeight = 22.sp * scale,
            color = colors.fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 音色预览胶囊：渐变底 + 两个漂移的光斑（对齐 Web voiceCapsule） */
@Composable
private fun VoiceCapsule(stella: Boolean, modifier: Modifier = Modifier) {
    val palette = if (stella) {
        listOf(Color(0xFFFDF3D4), Color(0xFFEFD28C), Color(0xFFCF9D1E))
    } else {
        listOf(Color(0xFFA9C6D3), Color(0xFF5F8EA4), Color(0xFF24505F))
    }
    val transition = rememberInfiniteTransition(label = "capsule")
    val t by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(6000, easing = EaseInOut), RepeatMode.Reverse),
        label = "capsule-a",
    )
    val t2 by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4600, easing = EaseInOut), RepeatMode.Reverse),
        label = "capsule-b",
    )
    Box(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                Brush.linearGradient(
                    listOf(palette[0], palette[1], palette[2]),
                ),
            )
            .border(1.dp, Color(0x73FFFFFF), RoundedCornerShape(999.dp)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawIntoCanvas { composeCanvas ->
                val canvas = composeCanvas.nativeCanvas
                val paint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    maskFilter = android.graphics.BlurMaskFilter(
                        8.dp.toPx(),
                        android.graphics.BlurMaskFilter.Blur.NORMAL,
                    )
                    xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SCREEN)
                }
                fun argb(color: Color, alpha: Float) = color.copy(alpha = color.alpha * alpha).toArgb()
                val w = size.width
                val h = size.height
                // 斑 1：左上漂移
                canvas.save()
                canvas.translate(w * (0.08f + t * 0.2f), h * (0.1f - t * 0.3f))
                paint.shader = android.graphics.RadialGradient(
                    0f, 0f, w * 0.36f,
                    argb(palette[0], 1f), argb(palette[0], 0f),
                    android.graphics.Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(0f, 0f, w * 0.36f, paint)
                canvas.restore()
                // 斑 2：右下反向
                canvas.save()
                canvas.translate(w * (0.92f - t2 * 0.2f), h * (0.95f + t2 * 0.2f))
                paint.shader = android.graphics.RadialGradient(
                    0f, 0f, w * 0.36f,
                    argb(palette[1], 1f), argb(palette[1], 0f),
                    android.graphics.Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(0f, 0f, w * 0.36f, paint)
                canvas.restore()
            }
        }
    }
}

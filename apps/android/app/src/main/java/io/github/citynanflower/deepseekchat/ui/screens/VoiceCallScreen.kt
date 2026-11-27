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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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

private val PHASE_STATUS = mapOf(
    VoiceCallPhase.Idle to "点击麦克风开始",
    VoiceCallPhase.Listening to "正在聆听",
    VoiceCallPhase.Transcribing to "正在识别",
    VoiceCallPhase.Thinking to "正在思考",
    VoiceCallPhase.Speaking to "正在说话",
)

/** 文字转录面板的一轮对话 */
data class VoiceTranscriptTurn(val isUser: Boolean, val text: String)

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

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.bg)
            .navigationBarsPadding()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Column(Modifier.fillMaxSize()) {
            // ---------- 顶栏 ----------
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CallIconButton(colors, contentDescription = "关闭") { onClose() }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Text(
                        "语音通话",
                        fontSize = 16.sp * scale,
                        lineHeight = 24.sp * scale,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (sessionTitle.isNotBlank()) {
                        Text(
                            sessionTitle,
                            fontSize = 12.sp * scale,
                            lineHeight = 17.sp * scale,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                ScenarioPill(colors, state.scenario, onScenarioOpen)
                CallIconButton(colors, icon = DsIcons.sliders, contentDescription = "通话设置") {
                    onSettingsOpen()
                }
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

            // ---------- 底部三键 ----------
            Row(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MicCircleButton(colors, micOn = state.micEnabled, onToggleMic)
                HangupButton(onClose)
                TextModeButton(colors, on = state.textMode, onToggleTextMode)
            }

            Text(
                "轻点麦克风开始，回答自动朗读",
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

/** 语音球固定锚点：通话/文字转录两种模式共用同一个居中锚点 */
@Composable
private fun SphereAnchor(state: VoiceCallState, light: Boolean) {
    BoxWithConstraints(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        // 移动端球体：clamp(170px, 30vh, 230px)
        val orbSize = with(density) {
            val vh = maxHeight * 0.30f
            val min = 170.dp
            val max = 230.dp
            if (vh < min) min else if (vh > max) max else vh
        }
        val bottomPad = with(density) {
            val clamp = maxHeight * 0.10f
            if (clamp < 48.dp) 48.dp else if (clamp > 96.dp) 96.dp else clamp
        }
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = bottomPad),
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
                PHASE_STATUS[state.phase].orEmpty(),
                fontSize = 14.sp * scale,
                lineHeight = 22.sp * scale,
                color = colors.fg,
            )
        }
        Column(
            Modifier
                .widthIn(max = 400.dp)
                .heightIn(max = 138.dp)
                .padding(horizontal = 12.dp),
        ) {
            if (state.userText.isNotBlank()) {
                androidx.compose.material3.Text(
                    text = state.userText,
                    fontSize = 15.sp * scale,
                    lineHeight = 24.sp * scale,
                    color = colors.fg,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (state.assistantText.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = state.assistantText,
                    fontSize = 15.sp * scale,
                    lineHeight = 24.sp * scale,
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (state.userText.isBlank() && state.assistantText.isBlank()) {
                Text(
                    "直接说话即可。",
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
                        if (turn.isUser) "你" else "DeepSeek",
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
                        Text(
                            turn.text,
                            fontSize = 14.sp * scale,
                            lineHeight = 23.sp * scale,
                            color = colors.fg,
                        )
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
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(36.dp)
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
                modifier = Modifier.size(16.dp),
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
private fun ScenarioPill(colors: VoiceCallColors, scenario: VoiceScenario, onClick: () -> Unit) {
    val scale = LocalFontScale.current
    Row(
        Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(colors.panel)
            .border(1.dp, colors.border, RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp),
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
            fontSize = 12.sp * scale,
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

/** 麦克风圆钮（60dp）：Material Rounded Mic / MicOff，开/关淡入淡出切换。 */
@Composable
private fun MicCircleButton(colors: VoiceCallColors, micOn: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(60.dp)
            .clip(CircleShape)
            .background(if (micOn) colors.activeBg else colors.panel)
            .border(1.dp, if (micOn) colors.activeBorder else colors.border, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.animation.Crossfade(
            targetState = micOn,
            animationSpec = tween(200),
            label = "mic-icon",
        ) { on ->
            androidx.compose.material3.Icon(
                imageVector = if (on) {
                    androidx.compose.material.icons.Icons.Rounded.Mic
                } else {
                    androidx.compose.material.icons.Icons.Rounded.MicOff
                },
                contentDescription = if (on) "关闭麦克风" else "打开麦克风",
                tint = if (on) colors.activeFg else colors.iconFg,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

/** 挂断钮（68dp 红色，电话图标旋转 135°） */
@Composable
private fun HangupButton(onClose: () -> Unit) {
    Box(
        Modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(Color(0xFFE5484D))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = DsIcons.phone,
            contentDescription = "结束通话",
            modifier = Modifier
                .size(26.dp)
                .graphicsLayer { rotationZ = 135f },
            tint = Color.White,
        )
    }
}

/** 文字模式钮（60dp，「字」） */
@Composable
private fun TextModeButton(colors: VoiceCallColors, on: Boolean, onClick: () -> Unit) {
    val scale = LocalFontScale.current
    Box(
        Modifier
            .size(60.dp)
            .clip(CircleShape)
            .background(if (on) colors.activeBg else colors.panel)
            .border(1.dp, if (on) colors.activeBorder else colors.border, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "字",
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
            "选择情景",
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
            "通话设置",
            fontSize = 16.sp * scale,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 24.sp * scale,
            color = colors.fg,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        )
        // 朗读音色
        Text(
            "朗读音色",
            fontSize = 12.sp * scale,
            lineHeight = 18.sp * scale,
            color = colors.muted,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            VoiceOptionCard(
                colors = colors,
                name = "海星（女声）",
                selected = voice == "stella",
                onClick = { onVoiceChange("stella") },
                modifier = Modifier.weight(1f),
            )
            VoiceOptionCard(
                colors = colors,
                name = "暗潮（男声）",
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
                "智能搜索",
                fontSize = 12.sp * scale,
                lineHeight = 18.sp * scale,
                color = colors.muted,
            )
            DSSwitch(on = searchEnabled && searchAvailable, onChange = { if (searchAvailable) onSearchChange(it) })
        }
        Text(
            if (searchAvailable) "通话中按需联网（仅极速模式）" else "当前模式不支持联网搜索",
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
            "语音通话不启用深度思考，以降低延迟",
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
            stella = name.startsWith("海星"),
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

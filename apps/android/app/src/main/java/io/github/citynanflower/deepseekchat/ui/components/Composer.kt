package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.citynanflower.deepseekchat.chat.CreateTier
import io.github.citynanflower.deepseekchat.chat.MODE_PROFILES
import io.github.citynanflower.deepseekchat.chat.ModeId
import io.github.citynanflower.deepseekchat.chat.ThinkingMode
import io.github.citynanflower.deepseekchat.chat.ToolMode
import io.github.citynanflower.deepseekchat.context.ContextUsage
import io.github.citynanflower.deepseekchat.ui.DraftAttachment
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import java.io.File

@Composable
fun Composer(
    input: String,
    placeholder: String,
    attachments: List<DraftAttachment>,
    modeId: ModeId,
    createTier: CreateTier,
    thinking: Boolean,
    search: Boolean,
    streaming: Boolean,
    enabled: Boolean,
    allowImages: Boolean,
    presetName: String?,
    genreLabel: String,
    temperature: Double,
    context: ContextUsage?,
    home: Boolean,
    holdBar: Boolean,
    recording: Boolean,
    attachOpen: Boolean,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onAttach: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onThinking: (Boolean) -> Unit,
    onSearch: (Boolean) -> Unit,
    onCreateTier: (CreateTier) -> Unit,
    onPreset: () -> Unit,
    onGenre: () -> Unit,
    onTemperature: (Double) -> Unit,
    onContext: () -> Unit,
    onVoice: () -> Unit,
    onKeyboard: () -> Unit,
    onHoldStart: () -> Unit,
    onHoldEnd: (cancelled: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    attachPanel: @Composable () -> Unit = {},
    caveat: String = "内容由 AI 生成，请仔细甄别",
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val profile = MODE_PROFILES.getValue(modeId)
    Column(modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        if (context != null) {
            ContextStatusBar(context, onContext)
            Spacer(Modifier.height(6.dp))
        }
        if (modeId == ModeId.Create) {
            CreateToolbar(
                presetName = presetName,
                genreLabel = genreLabel,
                temperature = temperature,
                onPreset = onPreset,
                onGenre = onGenre,
                onTemperature = onTemperature,
            )
            Spacer(Modifier.height(6.dp))
        }
        Column(
            Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (home) 4.dp else 2.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = Color(0x0A4868B2),
                    spotColor = Color(0x0A4868B2),
                )
                .clip(RoundedCornerShape(24.dp))
                .background(colors.composerBackground)
                .border(
                    width = 1.dp,
                    color = colors.composerBorder,
                    shape = RoundedCornerShape(24.dp),
                )
        ) {
            if (attachments.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    attachments.forEach { item -> AttachmentTile(item, onRemoveAttachment) }
                }
            }
            if (holdBar) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    onHoldStart()
                                    val released = tryAwaitRelease()
                                    onHoldEnd(!released)
                                }
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "按住说话",
                        fontSize = 16.sp * scale,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                    )
                }
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp, max = 200.dp)
                        .padding(start = 16.dp, end = 12.dp, top = 12.dp)
                ) {
                    if (input.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 16.sp * scale,
                            lineHeight = 24.sp * scale,
                            color = colors.textTertiary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = input,
                        onValueChange = onInput,
                        enabled = enabled,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 16.sp * scale,
                            lineHeight = 24.sp * scale,
                            color = colors.textPrimary,
                        ),
                        cursorBrush = SolidColor(colors.brand),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (modeId == ModeId.Create) {
                        CreateTierGroup(createTier, onCreateTier, enabled = !streaming)
                    } else {
                        if (profile.thinking == ThinkingMode.Toggle) {
                            ComposerToggle(
                                icon = DsIcons.think,
                                text = "深度思考",
                                selected = thinking,
                                onClick = { onThinking(!thinking) },
                                enabled = !streaming,
                            )
                        }
                        if (profile.tools == ToolMode.UrlAndSearch) {
                            ComposerToggle(
                                icon = DsIcons.globe,
                                text = "智能搜索",
                                selected = search,
                                onClick = { onSearch(!search) },
                                enabled = !streaming,
                            )
                        }
                    }
                }
                Row(
                    Modifier.padding(start = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CircleToolButton(
                        icon = DsIcons.plusCircle,
                        contentDescription = "上传文件",
                        onClick = onAttach,
                        rotation = if (attachOpen) 45f else 0f,
                        enabled = enabled && !streaming && !recording,
                    )
                    when {
                        streaming -> SendStopButton(stop = true, enabled = true, onClick = onStop)
                        holdBar && attachments.isEmpty() -> CircleToolButton(
                            icon = DsIcons.keyboardCircle,
                            contentDescription = "键盘输入",
                            onClick = onKeyboard,
                            enabled = !recording,
                        )
                        input.isNotBlank() || attachments.isNotEmpty() -> SendStopButton(
                            stop = false,
                            enabled = enabled,
                            onClick = onSend,
                        )
                        else -> CircleToolButton(
                            icon = DsIcons.voiceCircle,
                            contentDescription = "语音输入",
                            onClick = onVoice,
                            enabled = enabled && !streaming,
                        )
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = attachOpen,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Box(Modifier.padding(top = 12.dp)) { attachPanel() }
        }
        Text(
            text = caveat,
            fontSize = 11.sp * scale,
            lineHeight = 16.sp * scale,
            color = colors.textTertiary.copy(alpha = 0.6f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 4.dp),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ComposerToggle(
    icon: Painter,
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean,
) {
    val colors = LocalDeepSeekColors.current
    Row(
        Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(18.dp))
            .then(
                if (selected) {
                    Modifier
                        .background(colors.brandSoft)
                        .border(1.dp, colors.brandSoftBorder, RoundedCornerShape(18.dp))
                } else {
                    Modifier.border(1.dp, colors.border, RoundedCornerShape(18.dp))
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = if (selected) colors.brand else colors.textPrimary,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text,
            fontSize = 13.sp * LocalFontScale.current,
            lineHeight = 20.sp * LocalFontScale.current,
            fontWeight = FontWeight.Medium,
            color = if (selected) colors.brand else colors.textPrimary,
        )
    }
}

@Composable
private fun CreateTierGroup(
    selected: CreateTier,
    onSelect: (CreateTier) -> Unit,
    enabled: Boolean,
) {
    val colors = LocalDeepSeekColors.current
    Row(
        Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CreateTier.entries.forEach { tier ->
            val active = tier == selected
            Box(
                Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .then(if (active) Modifier.background(colors.brandSoft) else Modifier)
                    .clickable(enabled = enabled) { onSelect(tier) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    tier.label,
                    fontSize = 13.sp * LocalFontScale.current,
                    lineHeight = 20.sp * LocalFontScale.current,
                    fontWeight = FontWeight.Medium,
                    color = if (active) colors.brand else colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun CircleToolButton(
    icon: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    rotation: Float = 0f,
) {
    val colors = LocalDeepSeekColors.current
    Box(
        Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = icon,
            contentDescription = contentDescription,
            modifier = Modifier
                .size(24.dp)
                .rotate(rotation),
            tint = colors.textPrimary.copy(alpha = if (enabled) 1f else 0.4f),
        )
    }
}

@Composable
private fun SendStopButton(stop: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalDeepSeekColors.current
    Box(
        Modifier
            .padding(start = 2.dp)
            .size(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(colors.brand.copy(alpha = if (enabled) 1f else 0.4f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = if (stop) DsIcons.stop else DsIcons.send,
            contentDescription = if (stop) "停止生成" else "发送",
            modifier = Modifier.size(16.dp),
            tint = Color.White,
        )
    }
}

@Composable
private fun AttachmentTile(item: DraftAttachment, onRemove: (String) -> Unit) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val context = LocalContext.current
    Box(
        Modifier
            .size(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.codeBackground)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
    ) {
        if (item.file.isImage && item.file.localPath != null) {
            AsyncImage(
                model = File(context.filesDir, "attachments/${item.file.localPath}"),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(64.dp),
            )
        } else {
            Column(
                Modifier.fillMaxWidth().padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    painter = DsIcons.browse,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    item.file.name,
                    fontSize = 10.sp * scale,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (item.error != null) {
            Box(
                Modifier
                    .size(64.dp)
                    .background(Color(0x7A000000)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    item.error,
                    fontSize = 11.sp * scale,
                    lineHeight = 14.sp * scale,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(4.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(18.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(colors.toast)
                .clickable { onRemove(item.file.id) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = DsIcons.closeFill,
                contentDescription = "移除",
                tint = Color.White,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}

@Composable
private fun CreateToolbar(
    presetName: String?,
    genreLabel: String,
    temperature: Double,
    onPreset: () -> Unit,
    onGenre: () -> Unit,
    onTemperature: (Double) -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolChip("预设", presetName ?: "不预设", onPreset)
        ToolChip("体裁", genreLabel, onGenre)
        Row(
            Modifier
                .height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.codeBackground)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("温度", fontSize = 12.sp * LocalFontScale.current, color = colors.textSecondary)
            Slider(
                value = temperature.toFloat(),
                onValueChange = { onTemperature(it.toDouble()) },
                valueRange = 0.85f..1f,
                modifier = Modifier.width(96.dp),
                colors = SliderDefaults.colors(
                    thumbColor = colors.brand,
                    activeTrackColor = colors.brand,
                ),
            )
            Text(
                String.format("%.2f", temperature),
                fontSize = 12.sp * LocalFontScale.current,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun ToolChip(label: String, value: String, onClick: () -> Unit) {
    val colors = LocalDeepSeekColors.current
    Row(
        Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.codeBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 12.sp * LocalFontScale.current, color = colors.textTertiary)
        Spacer(Modifier.width(6.dp))
        Text(
            value,
            fontSize = 13.sp * LocalFontScale.current,
            color = colors.textPrimary,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun ContextStatusBar(usage: ContextUsage, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ContextCard(
            "轮次",
            "${usage.plan.includedRounds}/${usage.plan.totalRounds} · ${usage.budgetId.label}",
            Modifier.weight(1f),
            onOpen,
        )
        ContextCard(
            "上下文",
            "${usage.contentTokens} / ${usage.limits.softLimit} tok",
            Modifier.weight(1f),
            onOpen,
        )
        ContextCard(
            "缓存",
            usage.lastUsage?.let { "命中 ${it.cacheHitPercent}%" } ?: "占用 ${usage.percent}%",
            Modifier.weight(1f),
            onOpen,
        )
    }
}

@Composable
private fun ContextCard(title: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    val colors = LocalDeepSeekColors.current
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.codeBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(title, fontSize = 11.sp * LocalFontScale.current, lineHeight = 17.sp * LocalFontScale.current, color = colors.textTertiary)
        Text(
            value,
            fontSize = 11.sp * LocalFontScale.current,
            lineHeight = 17.sp * LocalFontScale.current,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 输入框下方的附件面板（对齐 Web 窄屏）：三张入口卡片。 */
@Composable
fun AttachPanel(
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onFiles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeepSeekColors.current
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AttachEntry("拍照", DsIcons.camera, onCamera, Modifier.weight(1f))
        AttachEntry("相册", DsIcons.album, onGallery, Modifier.weight(1f))
        AttachEntry("文件", DsIcons.browse, onFiles, Modifier.weight(1f))
    }
}

@Composable
private fun AttachEntry(
    label: String,
    icon: Painter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeepSeekColors.current
    Column(
        modifier
            .height(82.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.codeBackground)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 14.sp * LocalFontScale.current, color = colors.textSecondary)
    }
}

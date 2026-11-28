package io.github.citynanflower.deepseekchat.ui.components

import kotlinx.coroutines.launch
import io.github.citynanflower.deepseekchat.R
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.citynanflower.deepseekchat.api.ChatModel
import io.github.citynanflower.deepseekchat.chat.CreateTier
import io.github.citynanflower.deepseekchat.chat.GENRES
import io.github.citynanflower.deepseekchat.chat.GenreProfile
import io.github.citynanflower.deepseekchat.chat.MODE_PROFILES
import io.github.citynanflower.deepseekchat.chat.ModeId
import io.github.citynanflower.deepseekchat.chat.ThinkingMode
import io.github.citynanflower.deepseekchat.chat.ToolMode
import io.github.citynanflower.deepseekchat.chat.supportsSearch
import io.github.citynanflower.deepseekchat.context.ContextUsage
import io.github.citynanflower.deepseekchat.local.LocalPreset
import io.github.citynanflower.deepseekchat.ui.DraftAttachment
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import java.io.File
import io.github.citynanflower.deepseekchat.ui.i18n.tr

@Composable
fun Composer(
    input: String,
    placeholder: String,
    attachments: List<DraftAttachment>,
    modeId: ModeId,
    createTier: CreateTier,
    thinking: Boolean,
    search: Boolean,
    /** 未成年人模式：智能搜索芯片禁用（只屏蔽入口，请求侧另有兜底） */
    minorMode: Boolean = false,
    streaming: Boolean,
    enabled: Boolean,
    allowImages: Boolean,
    presets: List<LocalPreset>,
    selectedPresetId: String?,
    selectedGenreId: String?,
    temperature: Double,
    context: ContextUsage?,
    /** 当前对话累计费用（按每轮发生时的峰/闲价估算） */
    cumulativeCost: io.github.citynanflower.deepseekchat.data.UsagePricing.CumulativeCost? = null,
    home: Boolean,
    holdBar: Boolean,
    recording: Boolean,
    holdArmed: Boolean,
    attachOpen: Boolean,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onAttach: () -> Unit,
    /** 键盘弹出时收起面板（官方面板与 IME 互斥） */
    onAttachClose: () -> Unit = {},
    onRemoveAttachment: (String) -> Unit,
    onRetryAttachment: (String) -> Unit,
    onThinking: (Boolean) -> Unit,
    onSearch: (Boolean) -> Unit,
    onCreateTier: (CreateTier) -> Unit,
    onSelectPreset: (LocalPreset?) -> Unit,
    onSelectGenre: (GenreProfile) -> Unit,
    onTemperature: (Double) -> Unit,
    onContext: () -> Unit,
    onVoice: () -> Unit,
    onKeyboard: () -> Unit,
    /** 按下按住说话条：返回 false 表示没开始（无 Key 等），不进入录音 */
    onHoldStart: () -> Boolean,
    /** 上滑超过阈值时回调 */
    onHoldMove: (armed: Boolean) -> Unit,
    /** 松手：cancelled = 上滑取消 */
    onHoldEnd: (cancelled: Boolean, holdMs: Long) -> Unit,
    /** 手势被系统打断（来点/滚动冲突） */
    onHoldCancel: () -> Unit,
    modifier: Modifier = Modifier,
    attachPanel: @Composable () -> Unit = {},
    caveat: String = tr("内容由 AI 生成，请仔细甄别"),
    /** 欢迎页：创作工具条悬浮在输入卡上方，不占布局（切模式不顶起欢迎语） */
    floatingToolbar: Boolean = false,
    /** 修改输入：卡片顶部显示「修改输入」条与关闭键（官方同构） */
    editing: Boolean = false,
    onCancelEdit: () -> Unit = {},
    /** 供根手势判定「起点是否落在输入区」：上报 composer（含展开面板）在根坐标系中的边界 */
    onBoundsChanged: (androidx.compose.ui.geometry.Rect) -> Unit = {},
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val appContext = LocalContext.current
    // 附件图片预览（点击缩略图打开）
    var previewImage by remember { mutableStateOf<File?>(null) }
    val profile = MODE_PROFILES.getValue(modeId)
    // 创作模式选「强化」时按 pro 计费，其余按对应模式模型
    val pricingModel = if (modeId == ModeId.Create && createTier == CreateTier.Pro) {
        ChatModel.Pro
    } else {
        profile.model
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    // 下半部分（提示/面板）整宽不透明遮罩；卡片上半部圆角外保持透字（官方行为）
    val imeVisible = androidx.compose.foundation.layout.WindowInsets.ime
        .getBottom(density) > 0
    // 键盘由可见→隐藏时立即退出键入态（光标/选区消失），避免延迟半拍
    var wasImeVisible by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (wasImeVisible && !imeVisible) focusManager.clearFocus()
        wasImeVisible = imeVisible
    }
    val composerAlpha by animateFloatAsState(
        targetValue = if (recording) 0f else 1f,
        animationSpec = tween(150),
        label = "composerFade",
    )
    // 官方：面板与键盘互斥——输入框获得焦点拉起键盘时收起更多面板
    LaunchedEffect(imeVisible) {
        if (imeVisible && attachOpen) onAttachClose()
    }
    // 语音输入（按住说话）开始：无论从哪个入口进入，都自动收起更多面板
    LaunchedEffect(recording) {
        if (recording && attachOpen) onAttachClose()
    }
    // 修改输入：切回文字模式后自动聚焦并拉起键盘
    val editFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(editing, holdBar) {
        if (editing && !holdBar) {
            runCatching { editFocus.requestFocus() }
            keyboard?.show()
        }
    }
    // 根容器不再统一加水平内边距：卡片单独 12dp；提示行/更多面板铺满全宽（左右对称、不偏移，
    // 面板展开时不会在某一侧漏出对话文字）。
    Box(
        modifier
            .fillMaxWidth()
    ) {
    Column(
        Modifier
            .fillMaxWidth()
            // 输入区整块用页面底色铺底：消息滚到底部留白区时不会从工具条/卡片的缝隙里透出来
            .background(io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors.current.background)
            .onGloballyPositioned {
                onBoundsChanged(it.boundsInRoot())
            }
    ) {
        // 会话内创作工具条：轻量条贴在输入卡上方（对齐 Web SessionView inputContainer）
        if (modeId == ModeId.Create && !floatingToolbar) {
            CreateToolbar(
                presets = presets,
                selectedPresetId = selectedPresetId,
                selectedGenreId = selectedGenreId,
                temperature = temperature,
                enabled = enabled && !streaming,
                onSelectPreset = onSelectPreset,
                onSelectGenre = onSelectGenre,
                onTemperature = onTemperature,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
        // Web 同款多层柔和阴影（home 三层含 30/60 蓝调大阴影；session 两层小阴影；深色无阴影）
        val isDark = io.github.citynanflower.deepseekchat.ui.LocalIsDark.current
        val shadowSpecs = if (isDark) {
            emptyList()
        } else if (home) {
            listOf(
                Triple(4.dp, 12.dp, Color(0x05000000)),
                Triple(2.dp, 2.dp, Color(0x034868B2)),
                Triple(30.dp, 60.dp, Color(0x084868B2)),
            )
        } else {
            listOf(
                Triple(4.dp, 10.dp, Color(0x05000000)),
                Triple(2.dp, 4.dp, Color(0x0A000000)),
            )
        }
        // 录音时 composer 完全淡出（0.08 残影仍可读"按住说话"，用户要求看不到；
        // 卡片整体被流体遮罩"吸收"，官方观感同款）
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).graphicsLayer { alpha = composerAlpha }) {
            if (shadowSpecs.isNotEmpty()) {
                CssSoftShadow(
                    specs = shadowSpecs,
                    radius = 28.dp,
                    modifier = Modifier.matchParentSize(),
                )
            }
            // 创作工具条悬浮在输入卡上方（欢迎页）：贴卡片顶边、间距 6dp（对齐 Web createToolbarSlot
            // bottom: calc(100% + 6px)）；按实测高度偏移，换行成两行时也始终贴顶
            if (floatingToolbar && modeId == ModeId.Create) {
                val toolbarDensity = androidx.compose.ui.platform.LocalDensity.current
                var toolbarHeightPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset {
                            androidx.compose.ui.unit.IntOffset(
                                0,
                                -(toolbarHeightPx + with(toolbarDensity) { 6.dp.toPx() }).toInt(),
                            )
                        },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = true,
                        enter = fadeIn() + slideInVertically { it / 2 },
                    ) {
                        Box(
                            Modifier.onSizeChanged {
                                toolbarHeightPx = it.height.toFloat()
                            },
                        ) {
                            CreateToolbar(
                                presets = presets,
                                selectedPresetId = selectedPresetId,
                                selectedGenreId = selectedGenreId,
                                temperature = temperature,
                                enabled = enabled && !streaming,
                                onSelectPreset = onSelectPreset,
                                onSelectGenre = onSelectGenre,
                                onTemperature = onTemperature,
                            )
                        }
                    }
                }
            }
            // 卡下半部（含左右下圆角）铺不透明底：卡片 28dp 圆角外的缝隙不再透出对话文字；
            // 上半部不铺（左上/右上圆角外仍可看到消息，官方同款层次）。
            val cornerRadius = 28.dp
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        val r = cornerRadius.toPx()
                        drawRect(
                            color = colors.background,
                            topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - r),
                            size = androidx.compose.ui.geometry.Size(size.width, r),
                        )
                    },
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    // 官方卡片质感 = 1dp 浅描边(#E9EBEF, 4x 放大实测边缘渐变) + 多层柔投影
                    // 官方输入卡：28dp 圆角 + 1dp #F0F0F0 描边
                    .clip(RoundedCornerShape(28.dp))
                    .background(colors.composerBackground)
                    .border(
                        1.dp,
                        if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) {
                            colors.composerBorder
                        } else {
                            Color(0xFFF0F0F0)
                        },
                        RoundedCornerShape(28.dp),
                    )
            ) {
            if (editing) {
                // 官方「修改输入」条：灰底、标题 16sp W500、右侧 32dp 关闭键，底部分割线
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(
                            if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) {
                                Color(0xFF2C2C2E)
                            } else {
                                Color(0xFFF7F8FA)
                            },
                        )
                        .padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        io.github.citynanflower.deepseekchat.ui.i18n.tr("修改输入"),
                        fontSize = (16 * scale).sp,
                        lineHeight = (24 * scale).sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.hover)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onCancelEdit,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = DsIcons.close,
                            contentDescription = tr("取消修改"),
                            tint = colors.textPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.composerBorder),
                )
            }
            if (attachments.isNotEmpty()) {
                // 官方排列：文件卡在前、图片卡随后；增删时位移动画（animateItem）
                val ordered = remember(attachments) {
                    attachments.filterNot { it.file.isImage } + attachments.filter { it.file.isImage }
                }
                androidx.compose.foundation.lazy.LazyRow(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(ordered, key = { it.file.id }) { item ->
                        Box(
                            Modifier.animateItem(
                                fadeInSpec = tween(180),
                                fadeOutSpec = tween(160),
                                placementSpec = spring(stiffness = 650f, dampingRatio = 0.9f),
                            ),
                        ) {
                            if (item.file.isImage) {
                                AttachmentImageCard(
                                    item = item,
                                    onRemove = { onRemoveAttachment(item.file.id) },
                                    onRetry = { onRetryAttachment(item.file.id) },
                                    onPreview = {
                                        localFileOf(appContext, item.file)?.let { previewImage = it }
                                    },
                                )
                            } else {
                                AttachmentFileCard(
                                    item = item,
                                    onRemove = { onRemoveAttachment(item.file.id) },
                                    onRetry = { onRetryAttachment(item.file.id) },
                                )
                            }
                        }
                    }
                }
            }
            if (holdBar) {
                // 按住说话条：按下开始录音，上滑超过阈值取消，松手转写并直接发送
                val density = androidx.compose.ui.platform.LocalDensity.current
                val armPx = with(density) { 80.dp.toPx() }
                Box(
                    Modifier
                        .fillMaxWidth()
                        // 与文字模式输入区同高：文字模式 min 50；这里 49 + 下方 1dp 分割线 = 50，
                        // 键盘/语音切换时卡片高度不变，欢迎页 logo 与模式选择不会被顶起
                        .heightIn(min = 49.dp)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                val startY = down.position.y
                                val startAt = System.currentTimeMillis()
                                if (!onHoldStart()) {
                                    return@awaitEachGesture
                                }
                                var armed = false
                                var cancelled = false
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull() ?: break
                                        if (!change.pressed) {
                                            break
                                        }
                                        if (change.isConsumed) {
                                            cancelled = true
                                            break
                                        }
                                        val dy = startY - change.position.y
                                        val nowArmed = dy > armPx
                                        if (nowArmed != armed) {
                                            armed = nowArmed
                                            onHoldMove(armed)
                                        }
                                        change.consume()
                                    }
                                } finally {
                                    if (cancelled) {
                                        onHoldCancel()
                                    } else {
                                        onHoldEnd(armed, System.currentTimeMillis() - startAt)
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        io.github.citynanflower.deepseekchat.ui.i18n.tr("按住说话"),
                        fontSize = 17.sp * scale,
                        lineHeight = 26.sp * scale,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                    )
                }
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        // 官方实测输入区约 39dp（上 12 + 行 24 + 下 3）；48 = 上12+行24+对称12
                        // 官方输入区最小高度 50dp
                        .heightIn(min = 50.dp, max = 220.dp)
                        .padding(start = 16.dp, end = 12.dp, top = 12.dp)
                ) {
                    if (input.isEmpty()) {
                        Text(
                            text = placeholder,
                            // 官方 placeholder：正文同款 17/26，色 #B9BABB（深色 #7D7F85）
                            fontSize = 17.sp * scale,
                            lineHeight = 26.sp * scale,
                            color = if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) {
                                Color(0xFF7D7F85)
                            } else {
                                Color(0xFFB9BABB)
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = input,
                        onValueChange = onInput,
                        enabled = enabled,
                        // 官方输入文字：17sp/26sp（maxLines 6）
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 17.sp * scale,
                            lineHeight = 26.sp * scale,
                            color = colors.textPrimary,
                        ),
                        cursorBrush = SolidColor(colors.brand),
                        minLines = 1,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (editing) Modifier.focusRequester(editFocus) else Modifier),
                    )
                }
            }
            if (holdBar) {
                // 按住说话条与功能行之间的分割线（对齐 Web functionRowDivided::before）
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .height(1.dp)
                        .background(
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    colors.composerBorder,
                                    colors.composerBorder,
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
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
                                icon = DsIcons.offThink,
                                text = io.github.citynanflower.deepseekchat.ui.i18n.tr("深度思考"),
                                selected = thinking,
                                onClick = { onThinking(!thinking) },
                                enabled = !streaming,
                                motion = ToggleMotion.Think,
                            )
                        }
                        if (profile.tools.supportsSearch) {
                            ComposerToggle(
                                icon = DsIcons.offGlobe16,
                                text = io.github.citynanflower.deepseekchat.ui.i18n.tr("智能搜索"),
                                selected = search,
                                onClick = { onSearch(!search) },
                                enabled = !streaming && !minorMode,
                                motion = ToggleMotion.Globe,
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
                        contentDescription = tr("上传文件"),
                        // 官方：展开面板收起键盘（面板与 IME 互斥）
                        onClick = {
                            if (!attachOpen) keyboard?.hide()
                            onAttach()
                        },
                        rotation = if (attachOpen) 45f else 0f,
                        enabled = enabled && !streaming && !recording,
                    )
                    val uploadsReady = attachments.none { it.uploading || it.error != null }
                    // 语音/键盘键常驻；发送/停止按状态追加在后面，输出结束即消失
                    if (holdBar && attachments.isEmpty()) {
                        CircleToolButton(
                            icon = DsIcons.keyboardCircle,
                            contentDescription = tr("键盘输入"),
                            onClick = {
                                onAttachClose()
                                onKeyboard()
                            },
                            enabled = !recording,
                        )
                    } else {
                        val voiceScope = androidx.compose.runtime.rememberCoroutineScope()
                        CircleToolButton(
                            icon = DsIcons.voiceCircle,
                            contentDescription = tr("语音输入"),
                            onClick = {
                                if (attachOpen) {
                                    // 先收起更多面板，等收起动画结束再上按住说话遮罩
                                    onAttachClose()
                                    voiceScope.launch {
                                        kotlinx.coroutines.delay(220)
                                        onVoice()
                                    }
                                } else {
                                    onVoice()
                                }
                            },
                            enabled = enabled && !streaming,
                        )
                    }
                    if (streaming) {
                        SendStopButton(stop = true, enabled = true, onClick = onStop)
                    } else if (input.isNotBlank() || attachments.isNotEmpty()) {
                        SendStopButton(
                            stop = false,
                            enabled = enabled && !recording && uploadsReady,
                            onClick = onSend,
                        )
                    }
                }
            }
        }
        }
        // 上下文与记忆三卡：输入卡下方、AI 生成提示上方（两种用量模式都保留，不展开明细）
        if (context != null) {
            Column(Modifier.fillMaxWidth().background(colors.background)) {
                Spacer(Modifier.height(6.dp))
                ContextStatusBar(context, pricingModel, cumulativeCost, onContext, Modifier.padding(horizontal = 12.dp))
                Spacer(Modifier.height(2.dp))
            }
        }
    Box(Modifier.fillMaxWidth()) {
        // AI 生成提示：欢迎页不显示（用户口径）；键盘/面板/按住说话时淡出但保留占位，
        // 保证切换输入模式时 composer 总高度恒定（欢迎页 logo 与模式选择不会被顶起）。
        val caveatAlpha by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (!home && !imeVisible && !attachOpen) 1f else 0f,
            animationSpec = tween(180),
            label = "caveatAlpha",
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(18.dp)
                .background(colors.background),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = io.github.citynanflower.deepseekchat.ui.i18n.tr(caveat),
                // 官方 caveat：12sp / 12sp，#E5E5E5（深色 #43454A）
                fontSize = 12.sp * scale,
                lineHeight = 12.sp * scale,
                color = if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) {
                    Color(0xFF43454A)
                } else {
                    Color(0xFFE5E5E5)
                },
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = caveatAlpha * composerAlpha },
            )
        }
    }
        // 官方更多面板：composer 纵向流的一部分（卡片下方），展开时压缩内容区，
        // 不覆盖正文——与官方 2.9.0 实拍一致（面板打开时欢迎内容整体上移约 115dp）。
        androidx.compose.animation.AnimatedVisibility(
            visible = attachOpen,
            enter = fadeIn(tween(200)) + expandVertically(spring(dampingRatio = 1f, stiffness = 700f)),
            exit = fadeOut(tween(200)) + shrinkVertically(spring(dampingRatio = 1f, stiffness = 700f)),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(colors.background),
            ) {
                attachPanel()
            }
        }
    }
    }
    previewImage?.let { file ->
        ImagePreviewDialog(file, onDismiss = { previewImage = null })
    }
}

@Composable
private fun ComposerToggle(
    icon: Painter,
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean,
    motion: ToggleMotion = ToggleMotion.Think,
) {
    val colors = LocalDeepSeekColors.current
    // 点按动效：按压缩放 + 选中瞬间图标弹跳 + 颜色过渡（官方点芯片的图标变化手感）
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = 600f, dampingRatio = 0.7f),
        label = "chipPress",
    )
    val bg by animateColorAsState(
        if (selected) colors.brandSoft else Color.Transparent,
        tween(180),
        label = "chipBg",
    )
    val border by animateColorAsState(
        if (selected) colors.brandSoftBorder else colors.border,
        tween(180),
        label = "chipBorder",
    )
    val tint by animateColorAsState(
        if (selected) colors.brand else colors.textPrimary,
        tween(180),
        label = "chipTint",
    )
    Row(
        Modifier
            // 官方芯片：高 32dp、圆角 16dp、padding start 12 / end 8
            .height(32.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToggleIcon(
            painter = icon,
            selected = selected,
            tint = tint,
            motion = motion,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text,
            // 官方芯片文字 14sp W500
            fontSize = 14.sp * LocalFontScale.current,
            lineHeight = 20.sp * LocalFontScale.current,
            fontWeight = FontWeight.Medium,
            color = tint,
        )
    }
}

private enum class ToggleMotion { Think, Globe }

/**
 * 芯片图标切换动效（自写，不使用官方 Lottie）：
 * - Think：两个交叉椭圆按「先 ring2、再 ring1」自转（与官方顺序相反，方向一正一反）+ 中心点呼吸；
 * - Globe：选中时经线转一圈再转回来（不是持续旋转）。
 * 入场不播，仅真实切换时播；结束后回到静态图标。
 */
@Composable
private fun ToggleIcon(
    painter: Painter,
    selected: Boolean,
    tint: Color,
    motion: ToggleMotion,
    modifier: Modifier = Modifier,
) {
    when (motion) {
        ToggleMotion.Think -> ThinkGlyph(painter, selected, tint, modifier)
        ToggleMotion.Globe -> GlobeGlyph(painter, selected, tint, modifier)
    }
}

@Composable
private fun ThinkGlyph(
    painter: Painter,
    selected: Boolean,
    tint: Color,
    modifier: Modifier,
) {
    val ring1 = remember { Animatable(0f) }
    val ring2 = remember { Animatable(0f) }
    var animating by remember { mutableStateOf(false) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(selected) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        animating = true
        ring1.snapTo(0f)
        ring2.snapTo(0f)
        // 与官方相反：先 ring2（逆时针），再 ring1（顺时针）；转满一圈回原位，全程大小不变
        ring2.animateTo(-360f, tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        ring1.animateTo(360f, tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        animating = false
    }
    Box(modifier) {
        // 动画层与静态图标 120ms 交叉淡化，避免硬切
        Crossfade(targetState = animating, animationSpec = tween(120), label = "thinkBlend") { active ->
            if (active) {
                Canvas(Modifier.fillMaxSize()) {
                    val c = center
                    val stroke = 1.4.dp.toPx()
                    // 与 MIT 图标同外框的椭圆
                    val ovalW = size.width * 0.96f
                    val ovalH = size.height * 0.31f
                    val topLeft = Offset(c.x - ovalW / 2f, c.y - ovalH / 2f)
                    val ovalSize = Size(ovalW, ovalH)
                    // 每个椭圆画成两个半圆（各 174°，只留 6° 缺口），转动时不会丢掉半圈线条
                    for (start in listOf(0f, 180f)) {
                        rotate(45f + ring1.value, c) {
                            drawArc(
                                color = tint,
                                startAngle = start,
                                sweepAngle = 174f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = ovalSize,
                                style = Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                            )
                        }
                        rotate(-45f + ring2.value, c) {
                            drawArc(
                                color = tint,
                                startAngle = start,
                                sweepAngle = 174f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = ovalSize,
                                style = Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                            )
                        }
                    }
                    drawCircle(color = tint, radius = 1.23.dp.toPx(), center = c)
                }
            } else {
                Icon(
                    painter = painter,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    tint = tint,
                )
            }
        }
    }
}

@Composable
private fun GlobeGlyph(
    painter: Painter,
    selected: Boolean,
    tint: Color,
    modifier: Modifier,
) {
    val phase = remember { Animatable(0f) }
    var animating by remember { mutableStateOf(false) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(selected) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        animating = true
        // 每次点半圈（π），只让经线绕中轴转；外圆/赤道固定
        phase.animateTo(
            targetValue = phase.value + kotlin.math.PI.toFloat(),
            animationSpec = tween(600, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        )
        animating = false
    }
    Box(modifier) {
        Crossfade(targetState = animating, animationSpec = tween(120), label = "globeBlend") { active ->
            if (active) {
                Canvas(Modifier.fillMaxSize()) {
                    val c = center
                    val radius = size.minDimension * 0.44f
                    val stroke = 1.3.dp.toPx()
                    val cap = androidx.compose.ui.graphics.StrokeCap.Round
                    drawCircle(color = tint, radius = radius, center = c, style = Stroke(width = stroke))
                    drawLine(
                        color = tint,
                        start = Offset(c.x - radius, c.y),
                        end = Offset(c.x + radius, c.y),
                        strokeWidth = stroke,
                        cap = cap,
                    )
                    // 三条经线：从北极到南极的纵向曲线，横向鼓度 = R·sin(phase+offset)
                    val top = c.y - radius
                    val bottom = c.y + radius
                    val h = bottom - top
                    val maxW = radius * 0.95f
                    val offsets = listOf(
                        -kotlin.math.PI.toFloat() / 2f,
                        0f,
                        kotlin.math.PI.toFloat() / 2f,
                    )
                    for (off in offsets) {
                        val w = maxW * kotlin.math.sin(phase.value + off)
                        val meridian = Path().apply {
                            moveTo(c.x, top)
                            cubicTo(c.x + w, top + h * 0.30f, c.x + w, top + h * 0.70f, c.x, bottom)
                        }
                        drawPath(
                            path = meridian,
                            color = tint,
                            style = Stroke(width = stroke, cap = cap),
                        )
                    }
                }
            } else {
                Icon(
                    painter = painter,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    tint = tint,
                )
            }
        }
    }
}

@Composable
private fun CreateTierGroup(
    selected: CreateTier,
    onSelect: (CreateTier) -> Unit,
    enabled: Boolean,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    // 与「深度思考」芯片同高同字号（32dp / 14sp W500），轨道外形 + 同款 1dp 边框
    // 段宽按文案实测（中英文长度差很大），避免 English「Enhanced」被固定宽度挤压。
    val labels = CreateTier.entries.map { io.github.citynanflower.deepseekchat.ui.i18n.tr(it.label) }
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val textStyle = androidx.compose.ui.text.TextStyle(
        fontSize = (14 * scale).sp,
        lineHeight = (20 * scale).sp,
        fontWeight = FontWeight.Medium,
    )
    val segWidths = labels.map { label ->
        val w = measurer.measure(
            androidx.compose.ui.text.AnnotatedString(label),
            textStyle,
        ).size.width
        with(density) { (w + 28.dp.toPx()).toDp() }
    }
    val selectedIndex = CreateTier.entries.indexOf(selected).coerceAtLeast(0)
    val thumbX by androidx.compose.animation.core.animateDpAsState(
        targetValue = segWidths.take(selectedIndex).fold(0.dp) { acc, w -> acc + w },
        animationSpec = tween(
            220,
            easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 0.9f, 0.3f, 1f),
        ),
        label = "tier-thumb-x",
    )
    val thumbW by androidx.compose.animation.core.animateDpAsState(
        targetValue = segWidths[selectedIndex],
        animationSpec = tween(220),
        label = "tier-thumb-w",
    )
    Box(
        Modifier
            .width(segWidths.fold(0.dp) { acc, w -> acc + w })
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.codeBackground)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .padding(2.dp),
    ) {
        Box(
            Modifier
                .offset(x = thumbX)
                .width(thumbW)
                .height(28.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.brandSoft)
                .border(1.dp, colors.brandSoftBorder, RoundedCornerShape(14.dp)),
        )
        Row(Modifier.matchParentSize()) {
            CreateTier.entries.forEachIndexed { index, tier ->
                val active = tier == selected
                val fg by androidx.compose.animation.animateColorAsState(
                    if (active) colors.brand else colors.textPrimary,
                    tween(180),
                    label = "tier-fg",
                )
                Box(
                    Modifier
                        .width(segWidths[index])
                        .height(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = enabled) { if (!active) onSelect(tier) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        labels[index],
                        fontSize = (14 * scale).sp,
                        lineHeight = (20 * scale).sp,
                        fontWeight = FontWeight.Medium,
                        color = fg,
                    )
                }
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
            contentDescription = if (stop) tr("停止生成") else tr("发送"),
            modifier = Modifier.size(16.dp),
            tint = Color.White,
        )
    }
}

@Composable
private fun AttachmentTile(
    item: DraftAttachment,
    onRemove: (String) -> Unit,
    onRetryAttachment: (String) -> Unit,
) {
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
        if (item.uploading) {
            // 上传中：半透明遮罩 + 小菊花（对齐 Web attachment uploading 遮罩）
            Box(
                Modifier
                    .size(64.dp)
                    .background(Color(0x4D000000)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = Color.White,
                )
            }
        } else if (item.error != null) {
            // 上传失败：遮罩 + 重试图标（点击重试）
            Box(
                Modifier
                    .size(64.dp)
                    .background(Color(0x7A000000))
                    .clickable { onRetryAttachment(item.file.id) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = DsIcons.refresh,
                    contentDescription = tr("上传失败，点击重试"),
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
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
                contentDescription = tr("移除"),
                tint = Color.White,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}

/**
 * 创作模式工具条（对齐 Web chatInput/CreateToolbar）：
 * 标签(fs12 tertiary) + 胶囊选择器(30dp/radius 15/白底描边) 三组：
 * 预设、体裁、温度(96px 迷你滑杆 + tabular 数值)。
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CreateToolbar(
    presets: List<LocalPreset>,
    selectedPresetId: String?,
    selectedGenreId: String?,
    temperature: Double,
    enabled: Boolean,
    onSelectPreset: (LocalPreset?) -> Unit,
    onSelectGenre: (GenreProfile) -> Unit,
    onTemperature: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    var presetMenu by remember { mutableStateOf(false) }
    var genreMenu by remember { mutableStateOf(false) }
    var presetAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var genreAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val selectedPreset = presets.firstOrNull { it.id == selectedPresetId }
    val selectedGenre = GENRES.firstOrNull { it.id == selectedGenreId } ?: GENRES.first()

    // Web .toolbar 在窄屏自然换行（预设+体裁一行、温度另起一行）
    androidx.compose.foundation.layout.FlowRow(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // 预设
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                io.github.citynanflower.deepseekchat.ui.i18n.tr("预设"),
                fontSize = 12.sp * scale,
                lineHeight = 18.sp * scale,
                color = colors.textTertiary,
            )
            Box(Modifier.onGloballyPositioned { presetAnchor = it.boundsInWindow() }) {
                SelectPill(
                    value = selectedPreset?.name
                        ?: io.github.citynanflower.deepseekchat.ui.i18n.tr("不预设"),
                    enabled = enabled,
                    onClick = { presetMenu = true },
                )
                DsMenu(
                    expanded = presetMenu,
                    onDismiss = { presetMenu = false },
                    anchor = presetAnchor,
                ) {
                    DsMenuItem(
                        io.github.citynanflower.deepseekchat.ui.i18n.tr("不预设"),
                        onClick = {
                            onSelectPreset(null)
                            presetMenu = false
                        },
                        selected = selectedPresetId == null,
                    )
                    presets.forEach { preset ->
                        DsMenuItem(
                            preset.name,
                            onClick = {
                                onSelectPreset(preset)
                                presetMenu = false
                            },
                            selected = preset.id == selectedPresetId,
                        )
                    }
                }
            }
        }
        // 体裁
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                io.github.citynanflower.deepseekchat.ui.i18n.tr("体裁"),
                fontSize = 12.sp * scale,
                lineHeight = 18.sp * scale,
                color = colors.textTertiary,
            )
            Box(Modifier.onGloballyPositioned { genreAnchor = it.boundsInWindow() }) {
                SelectPill(
                    value = io.github.citynanflower.deepseekchat.ui.i18n.tr(selectedGenre.label),
                    enabled = enabled,
                    onClick = { genreMenu = true },
                )
                DsMenu(
                    expanded = genreMenu,
                    onDismiss = { genreMenu = false },
                    anchor = genreAnchor,
                ) {
                    GENRES.forEach { genre ->
                        DsMenuItem(
                            io.github.citynanflower.deepseekchat.ui.i18n.tr(genre.label),
                            onClick = {
                                onSelectGenre(genre)
                                genreMenu = false
                            },
                            selected = genre.id == selectedGenreId,
                        )
                    }
                }
            }
        }
    }
}

/** 胶囊选择器触发器（对齐 Web Select + CreateToolbar.select）：30dp、radius 15、白底描边、右侧下拉箭头 */
@Composable
private fun SelectPill(value: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Row(
        Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(15.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            value,
            fontSize = 13.sp * scale,
            lineHeight = 18.sp * scale,
            color = colors.textPrimary,
            maxLines = 1,
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            painter = DsIcons.chevronDown,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun ContextStatusBar(
    usage: ContextUsage,
    model: ChatModel,
    cumulativeCost: io.github.citynanflower.deepseekchat.data.UsagePricing.CumulativeCost?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cum = usage.cumulativeUsage
    val speed = usage.averageTokensPerSecond
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ContextCard(
            title = io.github.citynanflower.deepseekchat.ui.i18n.tr("会话统计"),
            value = "${usage.plan.totalRounds}${io.github.citynanflower.deepseekchat.ui.i18n.tr("轮")} · " +
                (speed?.let { "${it}tps" } ?: "—"),
            modifier = Modifier.weight(1f),
            onClick = onOpen,
            leading = { CardIcon(DsIcons.fuel) },
        )
        ContextCard(
            title = io.github.citynanflower.deepseekchat.ui.i18n.tr("token用量"),
            value = "${formatTokens(cum.total)} · ${cum.cacheHitPercent}%",
            modifier = Modifier.weight(1f),
            onClick = onOpen,
            leading = { CardIcon(DsIcons.quota) },
        )
        ContextCard(
            title = io.github.citynanflower.deepseekchat.ui.i18n.tr("上下文"),
            value = "${usage.percent}% · ${if (usage.measured) "" else "≈"}${formatTokens(usage.contentTokens)}",
            modifier = Modifier.weight(1f),
            onClick = onOpen,
            leading = { ContextRingIcon(usage.percent) },
        )
        ContextCard(
            title = io.github.citynanflower.deepseekchat.ui.i18n.tr("费用"),
            value = cumulativeCost?.let {
                "¥${io.github.citynanflower.deepseekchat.data.UsagePricing.money(it.total)}"
            } ?: "—",
            modifier = Modifier.weight(1f),
            onClick = onOpen,
            leading = { CardIcon(DsIcons.cost) },
        )
    }
}

@Composable
private fun CardIcon(painter: androidx.compose.ui.graphics.painter.Painter) {
    Icon(
        painter = painter,
        contentDescription = null,
        tint = LocalDeepSeekColors.current.textTertiary,
        modifier = Modifier.size(12.dp),
    )
}

@Composable
private fun ContextRingIcon(percent: Int) {
    val colors = LocalDeepSeekColors.current
    androidx.compose.foundation.Canvas(Modifier.size(12.dp)) {
        val stroke = 1.6.dp.toPx()
        drawCircle(
            color = colors.border,
            radius = (size.minDimension - stroke) / 2f,
            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke),
        )
        drawArc(
            color = colors.brand,
            startAngle = -90f,
            sweepAngle = 360f * (percent.coerceIn(0, 100) / 100f),
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(stroke / 2f, stroke / 2f),
            size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                stroke,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            ),
        )
    }
}

@Composable
private fun ContextCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    leading: (@Composable () -> Unit)? = null,
) {
    val colors = LocalDeepSeekColors.current
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.codeBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(3.dp))
            }
            Text(
                title,
                fontSize = 10.sp * LocalFontScale.current,
                lineHeight = 15.sp * LocalFontScale.current,
                color = colors.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            value,
            fontSize = 11.sp * LocalFontScale.current,
            lineHeight = 16.sp * LocalFontScale.current,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}


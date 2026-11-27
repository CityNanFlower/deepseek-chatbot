package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.window.Popup
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.citynanflower.deepseekchat.chat.buildReplyView
import io.github.citynanflower.deepseekchat.chat.canContinueReply
import io.github.citynanflower.deepseekchat.chat.getReplyText
import io.github.citynanflower.deepseekchat.local.LocalFile
import io.github.citynanflower.deepseekchat.local.LocalMessage
import io.github.citynanflower.deepseekchat.local.LocalSession
import io.github.citynanflower.deepseekchat.local.bool
import io.github.citynanflower.deepseekchat.local.long
import io.github.citynanflower.deepseekchat.local.str
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import io.github.citynanflower.deepseekchat.ui.LocalIsDark

/** 思考折叠条上报：位置、文案、展开态与展开内容底边（窗口坐标），用于「已思考」常驻条。 */
data class ReasoningAnchorInfo(
    val headerY: Float,
    val text: String,
    val expanded: Boolean,
    val contentBottomY: Float,
)

@Composable
fun MessageItem(
    message: LocalMessage,
    session: LocalSession,
    streaming: Boolean,
    contextEnabled: Boolean,
    thinkingAutoCollapse: Boolean,
    onRegenerate: (String) -> Unit,
    onContinue: (String) -> Unit,
    onSwitchVersion: (String) -> Unit,
    readAloudMessageId: String?,
    readAloudPlaying: Boolean,
    onReadAloud: (String, String) -> Unit,
    onShare: (LocalMessage) -> Unit,
    onCitation: (Int) -> Unit,
    onToast: (String) -> Unit = {},
    /** 用户消息长按「修改」：把内容回填输入框 */
    onEditUser: (LocalMessage) -> Unit = {},
    /** 选择文本模式开关（宿主用于临时禁用侧栏横滑，避免抢走手柄拖动） */
    onSelectingChanged: (Boolean) -> Unit = {},
    /** 宿主点击空白处：递增即要求退出选择（点消息外任何位置都取消） */
    clearSelectionSignal: Int = 0,
    /** 思考折叠条位置/文案/展开态上报，用于长思考时的吸顶条 */
    onReasoningAnchor: (ReasoningAnchorInfo?) -> Unit = {},
    /** 宿主点击常驻「已思考」条：递增即要求收起思考过程 */
    collapseReasoningSignal: Int = 0,
    modifier: Modifier = Modifier,
    /** 搜索命中定位后的短暂高亮（官方：命中消息定位 + 高亮） */
    highlighted: Boolean = false,
    /** 该回答已记录的反馈（like / dislike），用于重进页面时恢复状态 */
    initialFeedback: String? = null,
    /** 反馈落库（仅本机）：value = like / dislike / null（取消） */
    onFeedback: (String?, String?) -> Unit = { _, _ -> },
    /** 分享选择模式：显示左侧勾选圈，点击内容整组切换 */
    shareMode: Boolean = false,
    shareSelected: Boolean = false,
    onToggleShare: () -> Unit = {},
    onUsage: (LocalMessage) -> Unit = {},
    /** 回答正文首行在窗口中的 y（自动跟随到「输出第一行贴顶」用） */
    onAnswerAnchor: (Float?) -> Unit = {},
) {
    val colors = LocalDeepSeekColors.current
    val highlightAlpha = remember { Animatable(0f) }
    LaunchedEffect(highlighted) {
        if (highlighted) {
            highlightAlpha.snapTo(0.14f)
            highlightAlpha.animateTo(0f, tween(1200))
        }
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        if (shareMode) {
            Box(
                Modifier
                    .width(40.dp)
                    .padding(top = 14.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                ShareCheck(shareSelected, onToggleShare)
            }
        }
        Box(
            Modifier
                .weight(1f)
                .background(
                    colors.brand.copy(alpha = highlightAlpha.value),
                    RoundedCornerShape(12.dp),
                )
        ) {
        if (message.role == "user") {
            UserMessageItem(
                message = message,
                userSiblings = session.messages.filter { it.parentId == message.parentId && it.role == "user" },
                onSwitchVersion = onSwitchVersion,
                onToast = onToast,
                onShare = onShare,
                onEditUser = onEditUser,
                onSelectingChanged = onSelectingChanged,
                clearSelectionSignal = clearSelectionSignal,
                shareMode = shareMode,
                modifier = Modifier,
            )
        } else {
            AssistantMessageItem(
                message = message,
                session = session,
                streaming = streaming,
                contextEnabled = contextEnabled,
                thinkingAutoCollapse = thinkingAutoCollapse,
                onRegenerate = onRegenerate,
                onContinue = onContinue,
                onSwitchVersion = onSwitchVersion,
                readAloudMessageId = readAloudMessageId,
                readAloudPlaying = readAloudPlaying,
                onReadAloud = onReadAloud,
                onShare = onShare,
                onCitation = onCitation,
                onToast = onToast,
                onSelectingChanged = onSelectingChanged,
                clearSelectionSignal = clearSelectionSignal,
                onReasoningAnchor = onReasoningAnchor,
                collapseReasoningSignal = collapseReasoningSignal,
                initialFeedback = initialFeedback,
                onFeedback = onFeedback,
                shareMode = shareMode,
                onUsage = onUsage,
                onAnswerAnchor = onAnswerAnchor,
                modifier = Modifier,
            )
        }
        // 选择模式：点击内容区整组切换（覆盖子按钮/链接，避免误触）
        if (shareMode) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(Color.Transparent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleShare,
                    ),
            )
        }
        }
    }
}

/** 分享选择圈：22dp，选中品牌蓝 + 白勾。 */
@Composable
internal fun ShareCheck(
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeepSeekColors.current
    Box(
        modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) colors.brand else Color.Transparent)
            .border(
                1.5.dp,
                if (selected) colors.brand else colors.borderStrong,
                CircleShape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                painter = DsIcons.check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

/** 官方长消息展开/收起键：白色圆形 + 灰 chevron（展开时朝上）。 */
@Composable
private fun CollapseToggle(up: Boolean, onClick: () -> Unit) {
    val dark = LocalIsDark.current
    Box(
        Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (dark) Color(0xFF3C3C3D) else Color.White)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = DsIcons.chevronDown,
            contentDescription = if (up) "收起" else "展开",
            tint = if (dark) Color(0xFFCFD3D6) else Color(0xFF545557),
            modifier = Modifier
                .size(14.dp)
                .rotate(if (up) 180f else 0f),
        )
    }
}

@Composable
private fun UserMessageItem(
    message: LocalMessage,
    userSiblings: List<LocalMessage> = listOf(message),
    onSwitchVersion: (String) -> Unit = {},
    onToast: (String) -> Unit,
    onShare: (LocalMessage) -> Unit,
    onEditUser: (LocalMessage) -> Unit,
    onSelectingChanged: (Boolean) -> Unit = {},
    clearSelectionSignal: Int = 0,
    shareMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val clipboard = LocalClipboardManager.current
    var expanded by remember(message.id) { mutableStateOf(false) }
    var showExpand by remember(message.id) { mutableStateOf(false) }
    // 官方长消息折叠：超过 8 行才折叠（不是固定高度）
    val density = androidx.compose.ui.platform.LocalDensity.current
    val linePx = with(density) { (26f * scale).sp.toPx() }
    val collapsedMaxHeight = with(density) { (linePx * 8f).toDp() }
    // 官方用户消息长按菜单：复制 / 选择文本 / 修改 / 分享（4 项，与助手消息不同）
    var menuOpen by remember(message.id) { mutableStateOf(false) }
    var selecting by remember(message.id) { mutableStateOf(false) }
    // 按压反馈只作用于气泡本身（不整行铺灰）
    var pressed by remember(message.id) { mutableStateOf(false) }
    val bubbleColor by androidx.compose.animation.animateColorAsState(
        targetValue = when {
            pressed || menuOpen -> if (LocalIsDark.current) Color(0xFF3B3B3C) else Color(0xFFE1EAFB)
            else -> colors.bubbleUser
        },
        animationSpec = androidx.compose.animation.core.tween(120),
        label = "bubblePress",
    )
    var pressOffset by remember(message.id) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var rootWinPos by remember(message.id) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var bubbleWinTop by remember(message.id) { mutableStateOf(0f) }
    var bubbleWinBottom by remember(message.id) { mutableStateOf(0f) }
    var bubbleWinLeft by remember(message.id) { mutableStateOf(0f) }
    var bubbleWinRight by remember(message.id) { mutableStateOf(0f) }
    var userSelStart by remember(message.id) { mutableStateOf(0) }
    var userSelEnd by remember(message.id) { mutableStateOf(message.content.length) }
    LaunchedEffect(selecting) {
        if (selecting) {
            userSelStart = 0
            userSelEnd = message.content.length
        }
    }
    // 宿主点击空白：退出选择
    LaunchedEffect(clearSelectionSignal) {
        if (clearSelectionSignal > 0 && selecting) selecting = false
    }
    var reportedSelecting by remember(message.id) { mutableStateOf(false) }
    LaunchedEffect(selecting) {
        if (selecting) {
            onSelectingChanged(true)
            reportedSelecting = true
        } else if (reportedSelecting) {
            onSelectingChanged(false)
            reportedSelecting = false
        }
    }
    LaunchedEffect(menuOpen) { if (menuOpen) pressed = false }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { if (reportedSelecting) onSelectingChanged(false) }
    }
    Box(
        modifier
            .fillMaxWidth()
            .onGloballyPositioned { rootWinPos = it.positionInWindow() }
            .pointerInput(message.id, selecting) {
                detectTapGestures(
                    onPress = {
                        // 按压反馈：只让气泡轻微加深（整行不变的灰底已移除）
                        if (!selecting) pressed = true
                        try {
                            awaitRelease()
                        } finally {
                            pressed = false
                        }
                    },
                    onTap = { tap ->
                        // 点击选中区域（气泡内）保持选中；点击外部取消框选
                        if (selecting) {
                            val windowY = rootWinPos.y + tap.y
                            if (windowY < bubbleWinTop || windowY > bubbleWinBottom) {
                                selecting = false
                            }
                        }
                    },
                    onLongPress = { off ->
                        if (!selecting) {
                            pressOffset = off
                            menuOpen = true
                        }
                    },
                )
            },
    ) {
    Column(Modifier.fillMaxWidth()) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Column(
            Modifier
                .widthIn(max = 400.dp)
                .onGloballyPositioned {
                    val pos = it.positionInWindow()
                    bubbleWinTop = pos.y
                    bubbleWinBottom = bubbleWinTop + it.size.height
                    bubbleWinLeft = pos.x
                    bubbleWinRight = bubbleWinLeft + it.size.width
                }
                // 不用 clip：选择模式的水平/垂直手柄需要画到气泡边缘之外
                .background(
                    bubbleColor,
                    RoundedCornerShape(topStart = 22.dp, topEnd = 20.dp, bottomEnd = 5.dp, bottomStart = 22.dp),
                )
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            if (message.files.isNotEmpty()) {
                val images = message.files.filter { it.isImage }
                val docs = message.files.filterNot { it.isImage }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (message.content.isNotBlank()) 8.dp else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (images.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            images.take(3).forEach { file -> MessageImageThumb(file) }
                            if (images.size > 3) {
                                Box(
                                    Modifier
                                        .size(96.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.surface.copy(alpha = 0.6f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "+${images.size - 3}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                    if (docs.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            docs.take(3).forEach { file -> MessageFileCard(file) }
                            if (docs.size > 3) {
                                Text(
                                    "+${docs.size - 3}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textTertiary,
                                )
                            }
                        }
                    }
                }
            }
            if (message.content.isNotBlank()) {
                val bubble = @Composable {
                    Box(
                        Modifier
                            .then(
                                // 折叠态才裁切；选择态不能裁，否则水滴手柄会被气泡上下边界切掉
                                if (expanded || selecting) Modifier
                                else Modifier.heightIn(max = collapsedMaxHeight).clipToBounds()
                            )
                    ) {
                        androidx.compose.material3.Text(
                            text = message.content,
                            // 官方用户气泡 17sp/26sp（不随正文 V2 行高变化）
                            fontSize = (17f * scale).sp,
                            lineHeight = (26f * scale).sp,
                            color = colors.textPrimary,
                            onTextLayout = { result ->
                                if (!expanded && !selecting && result.didOverflowHeight) showExpand = true
                            },
                        )
                        // 折叠态：展开键只占第 8 行右端，左侧用气泡底色渐隐把文字压暗（官方同构）
                        if (!expanded && !selecting && showExpand) {
                            Row(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .height(with(density) { linePx.toDp() }),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .width(56.dp)
                                        .height(with(density) { linePx.toDp() })
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color.Transparent, bubbleColor),
                                            ),
                                        ),
                                )
                                CollapseToggle(up = false) { expanded = true }
                            }
                        }
                    }
                }
                if (selecting) {
                    // 字符级选择：整条立即选中，可拖手柄微调（点击选中区域保持，点外部取消）
                    CharSelectableText(
                        text = AnnotatedString(message.content),
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = (17f * scale).sp,
                            lineHeight = (26f * scale).sp,
                        ),
                        color = colors.textPrimary,
                        start = userSelStart,
                        end = userSelEnd,
                        onSelectionChange = { start, end ->
                            userSelStart = start
                            userSelEnd = end
                        },
                        fillWidth = false,
                    )
                } else {
                    bubble()
                }
                if (showExpand && !selecting && expanded) {
                    // 展开后：收起键另起一行，右下角（官方同构）
                    Row(
                        Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        CollapseToggle(up = expanded) { expanded = !expanded }
                    }
                }
            }
        }
    }
        // 编辑提问后同一父节点可能有多个提问版本：气泡下方显示 ‹ 1/2 ›（对齐 Web BranchSwitcher）
        if (userSiblings.size > 1 && !selecting && !shareMode) {
            val branchIndex = userSiblings.indexOfFirst { it.id == message.id }
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.codeBackground)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DSIconButton(
                        icon = DsIcons.chevronRight,
                        contentDescription = "上一个提问版本",
                        onClick = {
                            userSiblings.getOrNull(branchIndex - 1)?.let { onSwitchVersion(it.id) }
                        },
                        size = 26.dp,
                        iconSize = 15.dp,
                        tint = colors.textTertiary,
                        enabled = branchIndex > 0,
                        rotation = 180f,
                    )
                    Text(
                        "${branchIndex + 1}/${userSiblings.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                    )
                    DSIconButton(
                        icon = DsIcons.chevronRight,
                        contentDescription = "下一个提问版本",
                        onClick = {
                            userSiblings.getOrNull(branchIndex + 1)?.let { onSwitchVersion(it.id) }
                        },
                        size = 26.dp,
                        iconSize = 15.dp,
                        tint = colors.textTertiary,
                        enabled = branchIndex < userSiblings.lastIndex,
                    )
                }
            }
        }
    }
        if (selecting) {
            SelectionToolbarPopup(
                anchor = SelectionAnchor(
                    top = bubbleWinTop,
                    bottom = bubbleWinBottom,
                    centerX = (bubbleWinLeft + bubbleWinRight) / 2f,
                    selectionBottom = bubbleWinBottom,
                ),
                showSelectAll = userSelStart > 0 || userSelEnd < message.content.length,
                onCopy = {
                    val text = message.content.substring(
                        userSelStart.coerceIn(0, message.content.length),
                        userSelEnd.coerceIn(0, message.content.length),
                    )
                    if (text.isNotBlank()) {
                        clipboard.setText(AnnotatedString(text))
                        onToast("已复制")
                    }
                    selecting = false
                },
                onSelectAll = {
                    userSelStart = 0
                    userSelEnd = message.content.length
                },
                onShare = {
                    selecting = false
                    onShare(message)
                },
                forceBelow = true,
            )
        }
        DsActionMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            anchorPoint = androidx.compose.ui.geometry.Offset(
                rootWinPos.x + pressOffset.x,
                rootWinPos.y + pressOffset.y,
            ),
        ) {
            DsActionMenuItem(
                io.github.citynanflower.deepseekchat.ui.i18n.tr("复制"),
                icon = DsIcons.copy,
                onClick = {
                    clipboard.setText(AnnotatedString(message.content))
                    onToast("已复制")
                    menuOpen = false
                },
            )
            DsActionMenuItem(
                io.github.citynanflower.deepseekchat.ui.i18n.tr("选择文本"),
                icon = DsIcons.textSelect,
                divider = true,
                onClick = {
                    selecting = true
                    menuOpen = false
                },
            )
            DsActionMenuItem(
                io.github.citynanflower.deepseekchat.ui.i18n.tr("修改"),
                icon = DsIcons.pen,
                divider = true,
                onClick = {
                    menuOpen = false
                    onEditUser(message)
                },
            )
            DsActionMenuItem(
                io.github.citynanflower.deepseekchat.ui.i18n.tr("分享"),
                icon = DsIcons.share,
                divider = true,
                onClick = {
                    menuOpen = false
                    onShare(message)
                },
            )
        }
    }
}

@Composable
private fun AssistantMessageItem(
    message: LocalMessage,
    session: LocalSession,
    streaming: Boolean,
    contextEnabled: Boolean,
    thinkingAutoCollapse: Boolean,
    onRegenerate: (String) -> Unit,
    onContinue: (String) -> Unit,
    onSwitchVersion: (String) -> Unit,
    readAloudMessageId: String?,
    readAloudPlaying: Boolean,
    onReadAloud: (String, String) -> Unit,
    onShare: (LocalMessage) -> Unit,
    onCitation: (Int) -> Unit,
    modifier: Modifier,
    onToast: (String) -> Unit = {},
    onSelectingChanged: (Boolean) -> Unit = {},
    clearSelectionSignal: Int = 0,
    onReasoningAnchor: (ReasoningAnchorInfo?) -> Unit = {},
    collapseReasoningSignal: Int = 0,
    initialFeedback: String? = null,
    onFeedback: (String?, String?) -> Unit = { _, _ -> },
    shareMode: Boolean = false,
    onUsage: (LocalMessage) -> Unit = {},
    onAnswerAnchor: (Float?) -> Unit = {},
) {
    val colors = LocalDeepSeekColors.current
    val view = remember(message.blocks, streaming) { buildReplyView(message.blocks, streaming) }
    val parsedBlocks = remember(view.answerMarkdown) {
        view.answerMarkdown?.let { parseMarkdown(it) } ?: emptyList()
    }
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    // 官方「搜索结果」来源面板：点「N 个网页」或正文角标都会打开，角标定位到对应条目
    var sourcesOpen by remember(message.id) { mutableStateOf(false) }
    var sourcesIndex by remember(message.id) { mutableStateOf(0) }
    // 思考链「已浏览 N 个页面」抽屉
    var browseOpen by remember(message.id) { mutableStateOf(false) }
    var browseSources by remember(message.id) {
        mutableStateOf<List<io.github.citynanflower.deepseekchat.chat.Source>>(emptyList())
    }
    val openSources: (Int) -> Unit = { index ->
        sourcesIndex = index
        sourcesOpen = true
    }
    val citationClick: (Int) -> Unit = { number ->
        if (view.sources.isNotEmpty()) {
            openSources(number - 1)
        } else {
            onCitation(number)
        }
    }
    var liked by remember(message.id) {
        mutableStateOf(
            when (initialFeedback) {
                "like" -> true
                "dislike" -> false
                else -> null
            },
        )
    }
    var copied by remember(message.id) { mutableStateOf(false) }
    var feedbackOpen by remember(message.id) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(1200)
            copied = false
        }
    }
    val doCopy: () -> Unit = {
        clipboard.setText(AnnotatedString(getReplyText(message.blocks)))
        copied = true
        onToast("已复制")
    }
    val doLike: () -> Unit = {
        val next = if (liked == true) null else true
        liked = next
        onFeedback(if (next == true) "like" else null, null)
    }
    val doDislike: () -> Unit = {
        if (liked == false) {
            liked = null
            onFeedback(null, null)
        } else {
            feedbackOpen = true
        }
    }
    // 长按整条消息 → 官方操作菜单；「选择文本」后进入整段选择模式
    var menuOpen by remember(message.id) { mutableStateOf(false) }
    var briefPress by remember(message.id) { mutableStateOf(false) }
    LaunchedEffect(briefPress) {
        if (briefPress) {
            kotlinx.coroutines.delay(140)
            briefPress = false
        }
    }
    var selecting by remember(message.id) { mutableStateOf(false) }
    var wholeSel by remember(message.id) { mutableStateOf<WholeSelection?>(null) }
    var selAnchor by remember(message.id) { mutableStateOf<SelectionAnchor?>(null) }
    // 助手消息按压反馈：只在长按菜单打开后覆盖消息内容区（轻触/滑动不再变灰）。
    // 起始色用页面底色而不是 Color.Transparent：透明黑到浅灰的插值会先“深”后“浅”。
    val pressBg by androidx.compose.animation.animateColorAsState(
        targetValue = if (briefPress) {
            if (LocalIsDark.current) Color(0xFF262628) else Color(0xFFF4F5F7)
        } else {
            LocalDeepSeekColors.current.background
        },
        animationSpec = androidx.compose.animation.core.tween(120),
        label = "assistantPress",
    )
    val segments = remember(parsedBlocks) { selectionSegments(parsedBlocks) }
    val wholeText = remember(segments) { segments.joinToString("\n") { it.text } }
    var longPressY by remember(message.id) { mutableStateOf(0f) }
    var longPressX by remember(message.id) { mutableStateOf(0f) }
    var rootWinPos by remember(message.id) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val segBounds = remember(message.id) { androidx.compose.runtime.mutableStateMapOf<Int, Pair<Float, Float>>() }
    val context = androidx.compose.ui.platform.LocalContext.current
    fun exitSelection() {
        selecting = false
        wholeSel = null
        selAnchor = null
    }
    var reportedSelecting by remember(message.id) { mutableStateOf(false) }
    LaunchedEffect(selecting) {
        if (selecting) {
            onSelectingChanged(true)
            reportedSelecting = true
        } else if (reportedSelecting) {
            onSelectingChanged(false)
            reportedSelecting = false
        }
    }
    // 宿主点击空白/其他消息：退出选择（点工具条是独立 Popup，不会触发）
    LaunchedEffect(clearSelectionSignal) {
        if (clearSelectionSignal > 0 && selecting) exitSelection()
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { if (reportedSelecting) onSelectingChanged(false) }
    }
    // 进入选择：立即选中长按位置所在段（窗口坐标命中段级 bounds）
    LaunchedEffect(selecting, segBounds.size) {
        if (selecting && wholeSel == null && segBounds.isNotEmpty() && segments.isNotEmpty()) {
            val y = rootWinPos.y + longPressY
            val hit = segments.firstOrNull { seg ->
                val b = segBounds[seg.key] ?: return@firstOrNull false
                y >= b.first && y <= b.second
            } ?: segments.minByOrNull { seg ->
                val b = segBounds[seg.key] ?: return@minByOrNull Float.MAX_VALUE
                minOf(kotlin.math.abs(y - b.first), kotlin.math.abs(y - b.second))
            }
            hit?.let { wholeSel = WholeSelection(it.globalStart, it.globalStart + it.text.length) }
        }
    }
    val template = message.blocks.filter { it.str("type") == "text" && it.bool("isTemplate") == true }
        .joinToString("\n") { it.str("text").orEmpty() }
    val siblings = session.messages.filter { it.parentId == message.parentId && it.role == "assistant" }
    val siblingIndex = siblings.indexOfFirst { it.id == message.id }

    Column(
        modifier
            .fillMaxWidth()
            .background(pressBg, RoundedCornerShape(12.dp))
            .onGloballyPositioned { rootWinPos = it.positionInWindow() }
            .pointerInput(message.id, selecting) {
                detectTapGestures(
                    onTap = { tap ->
                        if (selecting) {
                            // 点选区内部保持；点其他段落/空白取消选择
                            val sel0 = wholeSel
                            if (sel0 != null) {
                                val windowY = rootWinPos.y + tap.y
                                val inSelection = segments.any { seg ->
                                    val overlaps = seg.globalStart < sel0.end &&
                                        seg.globalStart + seg.text.length > sel0.start
                                    val b = segBounds[seg.key]
                                    overlaps && b != null && windowY >= b.first && windowY <= b.second
                                }
                                if (!inSelection) exitSelection()
                            } else {
                                exitSelection()
                            }
                        }
                    },
                    onLongPress = { off ->
                        if (selecting) {
                            // 选择态长按：重新选中长按所在段（官方语义：长按另一段即改选区）
                            val y = rootWinPos.y + off.y
                            val hit = segments.firstOrNull { seg ->
                                val b = segBounds[seg.key] ?: return@firstOrNull false
                                y >= b.first && y <= b.second
                            } ?: segments.minByOrNull { seg ->
                                val b = segBounds[seg.key] ?: return@minByOrNull Float.MAX_VALUE
                                minOf(kotlin.math.abs(y - b.first), kotlin.math.abs(y - b.second))
                            }
                            hit?.let { wholeSel = WholeSelection(it.globalStart, it.globalStart + it.text.length) }
                        } else {
                            longPressY = off.y
                            longPressX = off.x
                            briefPress = true
                            menuOpen = true
                        }
                    },
                )
            }
    ) {
        if (view.steps.isNotEmpty()) {
            ReasoningCard(
                steps = view.steps,
                streaming = streaming && message.status == "streaming",
                autoCollapse = thinkingAutoCollapse,
                lineColor = if (LocalIsDark.current) colors.border else Color(0xFFE5E5E5),
                dotColor = if (LocalIsDark.current) Color(0xFF8E9094) else Color(0xFFA2A4A6),
                onOpenSearchSources = { openSources(0) },
                onOpenBrowseSources = { sources ->
                    browseSources = sources
                    browseOpen = true
                },
                onHeaderAnchor = onReasoningAnchor,
                collapseSignal = collapseReasoningSignal,
            )
            Spacer(Modifier.height(14.dp))
        }
        val answer = view.answerMarkdown
        if (template.isNotBlank() && answer == null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.danger.copy(alpha = 0.06f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(DsIcons.warning, contentDescription = null, tint = colors.danger, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(template, style = MaterialTheme.typography.bodyMedium, color = colors.danger)
            }
        } else if (answer != null) {
            // 单一 MarkdownText 实例：选择模式只切参数，避免切换调用点导致列表高度抖动而改变滚动位置
            val selectedText = wholeSel?.let { selection ->
                wholeText.substring(
                    selection.start.coerceIn(0, wholeText.length),
                    selection.end.coerceIn(0, wholeText.length),
                )
            }.orEmpty()
            Box(
                Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { onAnswerAnchor(it.positionInWindow().y) },
            ) {
                MarkdownText(
                    markdown = answer,
                    streaming = if (selecting) false else streaming,
                    onCitationClick = citationClick,
                    selectionMode = selecting,
                    wholeSelection = if (selecting) wholeSel else null,
                    onWholeSelectionChange = { wholeSel = it },
                    onSegmentBounds = { key, top, bottom -> segBounds[key] = top to bottom },
                    onSelectionAnchor = { selAnchor = it },
                )
                if (selecting) {
                    selAnchor?.let { anchor ->
                        SelectionToolbarPopup(
                            anchor = anchor,
                            showSelectAll = wholeSel?.let {
                                it.start > 0 || it.end < wholeText.length
                            } ?: true,
                            onCopy = {
                                if (selectedText.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(selectedText))
                                    onToast("已复制")
                                }
                                exitSelection()
                            },
                            onSelectAll = {
                                if (wholeText.isNotEmpty()) {
                                    wholeSel = WholeSelection(0, wholeText.length)
                                }
                            },
                            onShare = {
                                if (selectedText.isNotBlank()) {
                                    ExcerptShare.share(
                                        context,
                                        ExcerptShare.build(context, session.title, listOf(selectedText)),
                                    )
                                }
                                exitSelection()
                            },
                        )
                    }
                }
            }
        } else if (streaming) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = colors.brand,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (view.steps.any { it is io.github.citynanflower.deepseekchat.chat.ReplyStep.SearchStep }) {
                        io.github.citynanflower.deepseekchat.ui.i18n.tr("正在搜索…")
                    } else {
                        io.github.citynanflower.deepseekchat.ui.i18n.tr("正在思考…")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textTertiary,
                )
            }
        }

        if (view.sources.isNotEmpty() && view.answerMarkdown != null) {
            Spacer(Modifier.height(16.dp))
            SourcesRow(view.sources, onClick = { openSources(0) })
        }

        if (!shareMode && !streaming &&
            (view.answerMarkdown != null || message.status == "error" || message.status == "stopped")
        ) {
            Spacer(Modifier.height(8.dp))
            // 官方操作行（真机 o5）：图标 16dp、键距 37dp；重新生成独占右端；色 #8E9094
            val actionTint = if (LocalIsDark.current) colors.textTertiary else Color(0xFF8E9094)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = doCopy,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.animation.Crossfade(targetState = copied, animationSpec = androidx.compose.animation.core.tween(180)) { done ->
                        Icon(
                            if (done) DsIcons.check else DsIcons.copy,
                            contentDescription = "复制",
                            tint = if (done) colors.brand else actionTint,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                DSIconButton(
                    icon = if (liked == true) DsIcons.likeFill else DsIcons.like,
                    contentDescription = "喜欢",
                    onClick = doLike,
                    size = 30.dp,
                    iconSize = 16.dp,
                    tint = if (liked == true) colors.brand else colors.textTertiary,
                )
                DSIconButton(
                    icon = if (liked == false) DsIcons.dislikeFill else DsIcons.dislike,
                    contentDescription = "不喜欢",
                    onClick = doDislike,
                    size = 30.dp,
                    iconSize = 16.dp,
                    tint = if (liked == false) colors.brand else colors.textTertiary,
                )
                // 朗读：未朗读时点击开始，加载中或朗读中点击停止
                if (readAloudMessageId == message.id) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .clickable { onReadAloud(message.id, getReplyText(message.blocks)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        ReadingBars(
                            mode = if (readAloudPlaying) "playing" else "loading",
                            dark = false,
                        )
                    }
                } else {
                    DSIconButton(
                        icon = DsIcons.playMedia,
                        contentDescription = "朗读",
                        onClick = { onReadAloud(message.id, getReplyText(message.blocks)) },
                        size = 30.dp,
                        iconSize = 16.dp,
                        tint = actionTint,
                    )
                }
                DSIconButton(
                    icon = DsIcons.share,
                    contentDescription = "分享",
                    onClick = { onShare(message) },
                    size = 30.dp,
                    iconSize = 16.dp,
                    tint = actionTint,
                )
                // 官方 2.10.0：回答操作行的额度入口（叠放圆盘），打开本轮用量明细
                if (message.usage != null) {
                    DSIconButton(
                        icon = DsIcons.quota,
                        contentDescription = "本轮用量",
                        onClick = { onUsage(message) },
                        size = 30.dp,
                        iconSize = 16.dp,
                        tint = actionTint,
                    )
                }
                }
                Spacer(Modifier.weight(1f))
                DSIconButton(
                    icon = DsIcons.refresh,
                    contentDescription = "重新生成",
                    onClick = { onRegenerate(message.id) },
                    size = 30.dp,
                    iconSize = 16.dp,
                    tint = actionTint,
                )
            }
            // 官方口径：被截断/手动停止时，在回答下方右侧给一个「继续生成」文字 tab
            if (canContinueReply(message)) {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (LocalIsDark.current) Color(0xFF2E2E30) else Color(0xFFF2F3F5))
                            .clickable { onContinue(message.id) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            io.github.citynanflower.deepseekchat.ui.i18n.tr("继续生成"),
                            fontSize = (13f * LocalFontScale.current).sp,
                            lineHeight = (18f * LocalFontScale.current).sp,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
            if (feedbackOpen) {
                FeedbackSheet(
                    onDismiss = { feedbackOpen = false },
                    onSubmit = { reason, note ->
                        liked = false
                        val combined = listOfNotNull(
                            reason.takeIf { it.isNotBlank() },
                            note.takeIf { it.isNotBlank() },
                        ).joinToString("；")
                        onFeedback("dislike", combined)
                        feedbackOpen = false
                    },
                )
            }
            DsActionMenu(
                expanded = menuOpen,
                onDismiss = { menuOpen = false },
                anchorPoint = androidx.compose.ui.geometry.Offset(
                    rootWinPos.x + longPressX,
                    rootWinPos.y + longPressY,
                ),
            ) {
                // 官方操作项：复制 / 选择文本 / 重新生成 / 喜欢 / 不喜欢 / 朗读 / 分享
                DsActionMenuItem(
                    io.github.citynanflower.deepseekchat.ui.i18n.tr("复制"),
                    icon = DsIcons.copy,
                    onClick = {
                        doCopy()
                        menuOpen = false
                    },
                )
                DsActionMenuItem(
                    io.github.citynanflower.deepseekchat.ui.i18n.tr("选择文本"),
                    icon = DsIcons.textSelect,
                    divider = true,
                    onClick = {
                        selecting = true
                        menuOpen = false
                    },
                )
                DsActionMenuItem(
                    io.github.citynanflower.deepseekchat.ui.i18n.tr("重新生成"),
                    icon = DsIcons.refresh,
                    divider = true,
                    onClick = {
                        menuOpen = false
                        onRegenerate(message.id)
                    },
                )
                DsActionMenuItem(
                    if (liked == true) io.github.citynanflower.deepseekchat.ui.i18n.tr("取消喜欢") else io.github.citynanflower.deepseekchat.ui.i18n.tr("喜欢"),
                    icon = if (liked == true) DsIcons.likeFill else DsIcons.like,
                    divider = true,
                    tint = if (liked == true) colors.brand else null,
                    onClick = {
                        doLike()
                        menuOpen = false
                    },
                )
                DsActionMenuItem(
                    if (liked == false) io.github.citynanflower.deepseekchat.ui.i18n.tr("取消不喜欢") else io.github.citynanflower.deepseekchat.ui.i18n.tr("不喜欢"),
                    icon = if (liked == false) DsIcons.dislikeFill else DsIcons.dislike,
                    divider = true,
                    tint = if (liked == false) colors.brand else null,
                    onClick = {
                        doDislike()
                        menuOpen = false
                    },
                )
                DsActionMenuItem(
                    io.github.citynanflower.deepseekchat.ui.i18n.tr("朗读"),
                    icon = DsIcons.playMedia,
                    divider = true,
                    onClick = {
                        onReadAloud(message.id, getReplyText(message.blocks))
                        menuOpen = false
                    },
                )
                DsActionMenuItem(
                    io.github.citynanflower.deepseekchat.ui.i18n.tr("分享"),
                    icon = DsIcons.share,
                    divider = true,
                    onClick = {
                        onShare(message)
                        menuOpen = false
                    },
                )
                if (message.usage != null) {
                    DsActionMenuItem(
                        io.github.citynanflower.deepseekchat.ui.i18n.tr("本轮用量"),
                        icon = DsIcons.quota,
                        divider = true,
                        onClick = {
                            menuOpen = false
                            onUsage(message)
                        },
                    )
                }
            }
            // 版本切换 + token 统计：回答下方常驻（§19.4）。放在操作行之外，
            // 重新生成新增分支时不会把回答正文顶出去。
            val showUsage = contextEnabled && message.usage != null
            if (siblings.size > 1 || showUsage) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    if (siblings.size > 1) {
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.codeBackground)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DSIconButton(
                                icon = DsIcons.chevronRight,
                                contentDescription = "上一个版本",
                                onClick = {
                                    siblings.getOrNull(siblingIndex - 1)?.let { onSwitchVersion(it.id) }
                                },
                                size = 26.dp,
                                iconSize = 15.dp,
                                tint = actionTint,
                                enabled = siblingIndex > 0,
                                rotation = 180f,
                            )
                            Text(
                                "${siblingIndex + 1}/${siblings.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textTertiary,
                            )
                            DSIconButton(
                                icon = DsIcons.chevronRight,
                                contentDescription = "下一个版本",
                                onClick = {
                                    siblings.getOrNull(siblingIndex + 1)?.let { onSwitchVersion(it.id) }
                                },
                                size = 26.dp,
                                iconSize = 15.dp,
                                tint = actionTint,
                                enabled = siblingIndex < siblings.lastIndex,
                            )
                        }
                        if (showUsage) Spacer(Modifier.width(8.dp))
                    }
                    message.usage?.let { usage ->
                        if (showUsage) {
                            Text(
                                "↑${usage.inputTotal} ↓${usage.outputTokens} · ${usage.total} tok",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textCaption,
                            )
                        }
                    }
                }
            }
        }
        // 来源/浏览页面抽屉在生成中也应可用（点击搜索行/浏览行时立即打开）
        if (sourcesOpen && view.sources.isNotEmpty()) {
            SourcesSheet(
                sources = view.sources,
                initialIndex = sourcesIndex,
                onOpen = { url -> runCatching { uriHandler.openUri(url) } },
                onDismiss = { sourcesOpen = false },
            )
        }
        if (browseOpen && browseSources.isNotEmpty()) {
            SourcesSheet(
                sources = browseSources,
                initialIndex = 0,
                title = "浏览的网页",
                onOpen = { url -> runCatching { uriHandler.openUri(url) } },
                onDismiss = { browseOpen = false },
            )
        }
    }
}

/**
 * 官方思考链：思考 / 搜索 / 浏览共用一个折叠卡片与一根竖线；
 * 搜索与打开网页都合并成一行（点击打开来源抽屉）；
 * 步骤之间统一段距；仅流式期间限高滚动。
 */
@Composable
private fun ReasoningCard(
    steps: List<io.github.citynanflower.deepseekchat.chat.ReplyStep>,
    streaming: Boolean,
    autoCollapse: Boolean,
    lineColor: Color,
    dotColor: Color,
    onOpenSearchSources: () -> Unit,
    onOpenBrowseSources: (List<io.github.citynanflower.deepseekchat.chat.Source>) -> Unit = {},
    onHeaderAnchor: (ReasoningAnchorInfo?) -> Unit = {},
    collapseSignal: Int = 0,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val english = io.github.citynanflower.deepseekchat.ui.i18n.LocalEnglish.current
    val thinkingTint = if (LocalIsDark.current) colors.textTertiary else Color(0xFF7D7F85)
    val thinkingSteps = steps.filterIsInstance<io.github.citynanflower.deepseekchat.chat.ReplyStep.ThinkingStep>()
    val thinkingActive = streaming && thinkingSteps.lastOrNull()
        ?.blocks?.lastOrNull()?.long("endedAt") == null
    // 整个思考过程的总用时：首个 thinking 块开始 → 最后一个 thinking 块结束（含中间的搜索/浏览时间）
    val totalThinkSeconds = remember(thinkingSteps) {
        val blocks = thinkingSteps.flatMap { it.blocks }
        val starts = blocks.mapNotNull { it.long("startedAt") }
        val ends = blocks.mapNotNull { it.long("endedAt") }
        if (starts.isNotEmpty() && ends.isNotEmpty() && ends.max() >= starts.min()) {
            maxOf(1, ((ends.max() - starts.min()) / 1000).toInt())
        } else {
            thinkingSteps.mapNotNull { it.seconds }.takeIf { it.isNotEmpty() }?.sum()
        }
    }
    val cardKey = steps.firstOrNull()?.let { step ->
        when (step) {
            is io.github.citynanflower.deepseekchat.chat.ReplyStep.ThinkingStep -> step.key
            is io.github.citynanflower.deepseekchat.chat.ReplyStep.SearchStep -> step.key
            is io.github.citynanflower.deepseekchat.chat.ReplyStep.ToolStep -> step.key
        }
    }
    // 整个思考过程只折叠一次：生成中保持展开，回答结束（streaming=false）且开启自动折叠时才收起。
    // 中间步骤切换（思考→搜索→浏览…）不再触发折叠/展开。
    var expanded by remember(cardKey) { mutableStateOf(streaming || !autoCollapse) }
    var userToggled by remember(cardKey) { mutableStateOf(false) }
    LaunchedEffect(streaming, autoCollapse) {
        if (!streaming && autoCollapse && !userToggled) expanded = false
    }
    // 宿主点击顶部常驻「已思考」条：立即收起整个思考过程
    LaunchedEffect(collapseSignal) {
        if (collapseSignal > 0 && expanded) {
            expanded = false
            userToggled = true
        }
    }
    val scroll = androidx.compose.foundation.rememberScrollState()
    // 流式思考窗口：内容持续增长时自动跟随到窗口最底部（不打断用户查看最新思考）
    val thinkScrollMax = scroll.maxValue
    LaunchedEffect(streaming, expanded, thinkScrollMax) {
        if (streaming && expanded && thinkScrollMax > 0) {
            scroll.scrollTo(thinkScrollMax)
        }
    }
    val scrolledTop by remember { androidx.compose.runtime.derivedStateOf { scroll.value > 2 } }
    val scrolledBottom by remember {
        androidx.compose.runtime.derivedStateOf { scroll.value < scroll.maxValue - 2 }
    }
    val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "thinkPulse")
    val pulseAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(700),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "thinkPulseAlpha",
    )
    // 打开网页：所有 open_page 合并成一行「已浏览 N 个页面」，点击打开页面抽屉
    val browseSteps = steps.filterIsInstance<io.github.citynanflower.deepseekchat.chat.ReplyStep.ToolStep>()
        .filter { it.action == "open_page" }
    val searchSteps = steps.filterIsInstance<io.github.citynanflower.deepseekchat.chat.ReplyStep.SearchStep>()
    // 思考过程中只显示阶段文案，不显示计时；回答完全结束后才显示整段思考总用时
    val streamingStatus = when {
        !streaming -> null
        thinkingActive -> io.github.citynanflower.deepseekchat.ui.i18n.tr("正在思考")
        searchSteps.any { it.status == "wip" } ->
            io.github.citynanflower.deepseekchat.ui.i18n.tr("正在搜索网页")
        browseSteps.any { it.status == "wip" } ->
            io.github.citynanflower.deepseekchat.ui.i18n.tr("正在浏览网页")
        else -> io.github.citynanflower.deepseekchat.ui.i18n.tr("已思考")
    }
    val headerText = streamingStatus ?: if (totalThinkSeconds != null) {
        if (english) "Thought for ${totalThinkSeconds}s" else "已思考（用时 ${totalThinkSeconds} 秒）"
    } else {
        io.github.citynanflower.deepseekchat.ui.i18n.tr("已思考")
    }
    val browseFirstIndex = steps.indexOfFirst {
        it is io.github.citynanflower.deepseekchat.chat.ReplyStep.ToolStep && it.action == "open_page"
    }
    val browseSources = remember(browseSteps) {
        browseSteps.mapIndexedNotNull { index, step ->
            if (step.url.isBlank()) return@mapIndexedNotNull null
            val host = runCatching {
                java.net.URI(step.url).host?.removePrefix("www.")
            }.getOrNull().orEmpty()
            io.github.citynanflower.deepseekchat.chat.Source(
                url = step.url,
                title = step.title.ifBlank { step.url },
                siteName = host,
                snippet = null,
                index = index + 1,
            )
        }
    }
    // 渲染列表：把第一次 open_page 之后的所有 open_page 跳过（已并入合并行）
    val renderedIndices = remember(steps) {
        steps.mapIndexedNotNull { index, step ->
            when {
                step is io.github.citynanflower.deepseekchat.chat.ReplyStep.ToolStep &&
                    step.action == "open_page" && index != browseFirstIndex -> null
                else -> index
            }
        }
    }
    var headerY by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var contentBottomY by remember { androidx.compose.runtime.mutableFloatStateOf(-1f) }
    LaunchedEffect(headerY, expanded, contentBottomY, headerText) {
        onHeaderAnchor(
            ReasoningAnchorInfo(
                headerY = headerY,
                text = headerText,
                expanded = expanded,
                contentBottomY = if (expanded) contentBottomY else -1f,
            ),
        )
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onHeaderAnchor(null) }
    }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 34.dp)
                .onGloballyPositioned { headerY = it.positionInWindow().y }
                .clickable {
                    userToggled = true
                    expanded = !expanded
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 官方 demo：折叠条左侧思考图标；流式思考中图标呼吸提示进行中
            Icon(
                painter = DsIcons.think16,
                contentDescription = null,
                tint = thinkingTint,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { alpha = if (thinkingActive) pulseAlpha else 1f },
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = headerText,
                fontSize = (16.75f * scale).sp,
                lineHeight = (26f * scale).sp,
                color = thinkingTint,
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                painter = DsIcons.chevronRight,
                contentDescription = null,
                tint = thinkingTint,
                modifier = Modifier
                    .size(14.dp)
                    .rotate(if (expanded) 90f else 0f),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(180)) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)),
            exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(180)) + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180)),
        ) {
            // 仅流式（思考中/输出中）限高滚动；完整输出后展开为全量内容
            // 自动折叠关闭时不再给思考过程设固定窗口：让它完整展开，跟随规则与正文一致
            val windowed = streaming && autoCollapse
            val browseLabel = when {
                browseSteps.any { it.status == "wip" } -> io.github.citynanflower.deepseekchat.ui.i18n.tr("正在浏览网页…")
                browseSteps.isNotEmpty() && browseSteps.all { it.status == "failed" } -> io.github.citynanflower.deepseekchat.ui.i18n.tr("浏览网页失败")
                else -> if (english) "Browsed ${browseSteps.size} pages" else "已浏览 ${browseSteps.size} 个页面"
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned {
                        contentBottomY = it.positionInWindow().y + it.size.height
                    }
                    // 窗口比上一版更紧凑（用户：窗口再窄一点）
                    .then(if (windowed) Modifier.heightIn(max = 300.dp) else Modifier)
                    .padding(top = 2.dp),
            ) {
                androidx.compose.foundation.layout.Column(
                    Modifier
                        .fillMaxWidth()
                        .then(if (windowed) Modifier.verticalScroll(scroll).blockParentScroll() else Modifier)
                        .padding(bottom = 19.dp),
                ) {
                    renderedIndices.forEachIndexed { position, index ->
                        val step = steps[index]
                        val drawLine = position < renderedIndices.lastIndex
                        // 步骤之间的段距（用户：每步之间再大一点点）；最后一行不留空白
                        val stepGap = if (drawLine) 8.dp else 0.dp
                        when (step) {
                            is io.github.citynanflower.deepseekchat.chat.ReplyStep.ThinkingStep -> {
                                val markdown = step.blocks.joinToString("\n\n") { it.str("thinking").orEmpty() }
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                                ) {
                                    TimelineRail(
                                        firstIcon = null,
                                        lineColor = lineColor,
                                        dotColor = dotColor,
                                        drawLine = drawLine,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Box(Modifier.weight(1f).padding(bottom = stepGap)) {
                                        MarkdownText(
                                            markdown = markdown,
                                            variant = MarkdownVariant.Thinking,
                                            contentColor = thinkingTint,
                                        )
                                    }
                                }
                            }
                            is io.github.citynanflower.deepseekchat.chat.ReplyStep.SearchStep -> {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                                ) {
                                    TimelineRail(
                                        firstIcon = DsIcons.search,
                                        lineColor = lineColor,
                                        dotColor = dotColor,
                                        drawLine = drawLine,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Row(
                                        Modifier
                                            .weight(1f)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = onOpenSearchSources,
                                            )
                                            .padding(bottom = stepGap),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = when (step.status) {
                                                "wip" -> io.github.citynanflower.deepseekchat.ui.i18n.tr("搜索中…")
                                                "failed" -> io.github.citynanflower.deepseekchat.ui.i18n.tr("联网搜索暂不可用")
                                                else -> if (step.results.isEmpty()) {
                                                    io.github.citynanflower.deepseekchat.ui.i18n.tr("未搜索到合适内容")
                                                } else if (english) {
                                                    "Found ${step.results.size} pages"
                                                } else {
                                                    "搜索到 ${step.results.size} 个网页"
                                                }
                                            },
                                            fontSize = (15f * scale).sp,
                                            lineHeight = (24f * scale).sp,
                                            color = colors.mdSecondary,
                                        )
                                        if (step.results.isNotEmpty()) {
                                            Spacer(Modifier.width(6.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                step.results.take(3).forEach { source ->
                                                    SourceFavicon(source, size = 16.dp)
                                                }
                                            }
                                        }
                                        Spacer(Modifier.weight(1f))
                                        Icon(
                                            painter = DsIcons.chevronRight,
                                            contentDescription = null,
                                            tint = colors.mdSecondary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                            is io.github.citynanflower.deepseekchat.chat.ReplyStep.ToolStep -> {
                                if (step.action == "open_page") {
                                    // 所有打开的网页合并成一行（与搜索行同构），点击打开页面抽屉
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                                    ) {
                                        TimelineRail(
                                            firstIcon = DsIcons.browse,
                                            lineColor = lineColor,
                                            dotColor = dotColor,
                                            drawLine = drawLine,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Row(
                                            Modifier
                                                .weight(1f)
                                                .clickable(
                                                    enabled = browseSources.isNotEmpty(),
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = { onOpenBrowseSources(browseSources) },
                                                )
                                                .padding(bottom = stepGap),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = browseLabel,
                                                fontSize = (15f * scale).sp,
                                                lineHeight = (24f * scale).sp,
                                                color = colors.mdSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(Modifier.weight(1f))
                                            if (browseSources.isNotEmpty()) {
                                                Icon(
                                                    painter = DsIcons.chevronRight,
                                                    contentDescription = null,
                                                    tint = colors.mdSecondary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                                    ) {
                                        TimelineRail(
                                            firstIcon = DsIcons.browse,
                                            lineColor = lineColor,
                                            dotColor = dotColor,
                                            drawLine = drawLine,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = step.label,
                                            fontSize = (15f * scale).sp,
                                            lineHeight = (24f * scale).sp,
                                            color = colors.mdSecondary,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(bottom = stepGap),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                // 上下边缘过渡（滚动时出现，窄渐变）
                if (windowed && scrolledTop) {
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(16.dp)
                            .background(
                                Brush.verticalGradient(
                                    0f to colors.background,
                                    1f to colors.background.copy(alpha = 0f),
                                ),
                            ),
                    )
                }
                if (windowed && scrolledBottom) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(16.dp)
                            .background(
                                Brush.verticalGradient(
                                    0f to colors.background.copy(alpha = 0f),
                                    1f to colors.background,
                                ),
                            ),
                    )
                }
            }
        }
    }
}

/** 时间线左栏：首行圆点或图标 + 向下延续的 1dp 竖线。 */
@Composable
private fun TimelineRail(
    firstIcon: androidx.compose.ui.graphics.painter.Painter?,
    lineColor: Color,
    dotColor: Color,
    drawLine: Boolean,
) {
    Column(
        Modifier
            .width(16.dp)
            .fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 圆点/图标容器与首行文字同样的行高（随字号档位缩放），保证与第一行字垂直居中对齐
        val lineHeight = 24f * LocalFontScale.current
        Box(Modifier.width(16.dp).height(lineHeight.dp), contentAlignment = Alignment.Center) {
            if (firstIcon != null) {
                Icon(firstIcon, contentDescription = null, tint = dotColor, modifier = Modifier.size(15.dp))
            } else {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
        }
        if (drawLine) {
            Box(
                Modifier
                    .width(1.dp)
                    .weight(1f)
                    .background(lineColor),
            )
        }
    }
}

@Composable
private fun ThinkingCard(
    step: io.github.citynanflower.deepseekchat.chat.ReplyStep.ThinkingStep,
    streaming: Boolean,
    autoCollapse: Boolean,
    lineColor: Color,
    dotColor: Color,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val thinkingTint = if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) colors.textTertiary else Color(0xFF7D7F85)
    var expanded by remember(step.key) { mutableStateOf(streaming || !autoCollapse) }
    // 用户手动展开/收起后尊重用户选择，不再自动折叠（官方同手感）
    var userToggled by remember(step.key) { mutableStateOf(false) }
    LaunchedEffect(streaming, autoCollapse) {
        if (streaming) {
            expanded = true
            userToggled = false
        } else if (!userToggled && autoCollapse) {
            expanded = false
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 34.dp)
                .clickable {
                    userToggled = true
                    expanded = !expanded
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 官方折叠条：纯文字 + 紧随其后的 chevron，无左侧图标/圆点
            Text(
                text = when {
                    streaming -> io.github.citynanflower.deepseekchat.ui.i18n.tr("正在思考…")
                    step.seconds != null -> if (io.github.citynanflower.deepseekchat.ui.i18n.LocalEnglish.current) {
                        "Thought for ${step.seconds}s"
                    } else {
                        "已思考（用时 ${step.seconds} 秒）"
                    }
                    else -> io.github.citynanflower.deepseekchat.ui.i18n.tr("已思考")
                },
                // 复刻版思考标题 16.75sp/26sp、#7D7F85（暗=tertiary）
                fontSize = (16.75f * scale).sp,
                lineHeight = (26f * scale).sp,
                color = thinkingTint,
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                painter = DsIcons.chevronRight,
                contentDescription = null,
                tint = thinkingTint,
                modifier = Modifier
                    .size(14.dp)
                    .rotate(if (expanded) 90f else 0f),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(180)) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)),
            exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(180)) + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180)),
        ) {
            // 官方展开态：左侧竖线 + 首行圆点（时间线只存在于展开内容）
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                    .padding(top = 2.dp),
            ) {
                Column(
                    Modifier
                        .width(16.dp)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.width(16.dp).height(24.dp)) {
                        Box(
                            Modifier
                                .offset(x = 5.dp, y = 9.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                    Box(
                        Modifier
                            .width(1.dp)
                            .weight(1f)
                            .background(lineColor)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f).padding(bottom = 19.dp)) {
                    val markdown = step.blocks.joinToString("\n\n") { it.str("thinking").orEmpty() }
                    MarkdownText(
                        markdown = markdown,
                        variant = MarkdownVariant.Thinking,
                        contentColor = thinkingTint,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchStepCard(
    step: io.github.citynanflower.deepseekchat.chat.ReplyStep.SearchStep,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val english = io.github.citynanflower.deepseekchat.ui.i18n.LocalEnglish.current
    var expanded by remember(step.key) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(DsIcons.globe, contentDescription = null, tint = colors.mdSecondary, modifier = Modifier.size(15.dp))
            Text(
                text = when (step.status) {
                    "wip" -> "搜索中…"
                    "failed" -> "联网搜索暂不可用"
                    else -> if (step.results.isEmpty()) {
                                                    io.github.citynanflower.deepseekchat.ui.i18n.tr("未搜索到合适内容")
                                                } else if (english) {
                                                    "Found ${step.results.size} pages"
                                                } else {
                                                    "搜索到 ${step.results.size} 个网页"
                                                }
                },
                // 官方搜索状态行 15/24 W400 次要色
                fontSize = (15f * scale).sp,
                lineHeight = (24f * scale).sp,
                color = colors.mdSecondary,
                modifier = Modifier.weight(1f),
            )
            if (step.results.isNotEmpty()) {
                Icon(
                    painter = DsIcons.chevronDown,
                    contentDescription = null,
                    tint = colors.mdSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(if (expanded) 180f else 0f)
                        .clickable { expanded = !expanded },
                )
            }
        }
        if (step.queries.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                step.queries.take(3).forEach { query -> SearchQueryChip(query) }
            }
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                step.results.forEach { source ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.codeBackground)
                            .padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Text(
                                source.siteName,
                                fontSize = (12f * scale).sp,
                                lineHeight = (17f * scale).sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.mdSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        androidx.compose.material3.Text(
                            source.title,
                            fontSize = (16f * scale).sp,
                            lineHeight = (25f * scale).sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        source.snippet?.let {
                            androidx.compose.material3.Text(
                                it,
                                fontSize = (13f * scale).sp,
                                lineHeight = (20f * scale).sp,
                                color = colors.mdSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 官方搜索关键词 chip：圆角 12dp、底 #F5F5F5/#292929、padding h8/v2、文字 13/20。 */
@Composable
private fun SearchQueryChip(text: String) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Box(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (LocalIsDark.current) Color(0xFF292929) else Color(0xFFF5F5F5))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text,
            fontSize = (13f * scale).sp,
            lineHeight = (20f * scale).sp,
            color = colors.mdSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ToolStepRow(step: io.github.citynanflower.deepseekchat.chat.ReplyStep.ToolStep) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(DsIcons.globe, contentDescription = null, tint = colors.mdSecondary, modifier = Modifier.size(15.dp))
        Text(
            "${step.label}${if (step.status == "wip") "…" else ""}",
            fontSize = (15f * scale).sp,
            lineHeight = (24f * scale).sp,
            color = colors.mdSecondary,
        )
    }
}

@Composable
private fun SourcesRow(sources: List<io.github.citynanflower.deepseekchat.chat.Source>, onClick: () -> Unit) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    // 官方来源摘要 pill（真机 o5）：4 枚重叠链条图标 +「N 个网页」15/24、圆角 100、1dp 描边、高 34
    Row(
        Modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(100.dp))
            .border(1.dp, colors.border, RoundedCornerShape(100.dp))
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
            sources.take(4).forEach { source ->
                SourceFavicon(source, 16.dp)
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            if (io.github.citynanflower.deepseekchat.ui.i18n.LocalEnglish.current) {
                "${sources.size} pages"
            } else {
                "${sources.size} 个网页"
            },
            fontSize = (15f * scale).sp,
            lineHeight = (24f * scale).sp,
            color = if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) Color(0xFFE5E5E5) else Color(0xFF545557),
        )
    }
}

/** 点踩反馈抽屉（官方同构）：原因 chips + 可选补充 + 提交。 */
@Composable
private fun FeedbackSheet(onDismiss: () -> Unit, onSubmit: (String, String) -> Unit) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    var reason by remember { mutableStateOf<String?>(null) }
    var text by remember { mutableStateOf("") }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.LocalIndication provides io.github.citynanflower.deepseekchat.ui.components.NoIndication) {
        Box(
            Modifier.fillMaxSize().background(Color(0x5C000000)).clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss,
            ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 21.dp, topEnd = 21.dp))
                    .background(colors.surface)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                    .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
            ) {
                Text(io.github.citynanflower.deepseekchat.ui.i18n.tr("反馈"), fontSize = (16 * scale).sp, lineHeight = (24 * scale).sp, fontWeight = FontWeight.Medium, color = colors.textPrimary, modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(16.dp))
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(io.github.citynanflower.deepseekchat.ui.i18n.tr("有害/不安全"), io.github.citynanflower.deepseekchat.ui.i18n.tr("事实错误"), io.github.citynanflower.deepseekchat.ui.i18n.tr("没有帮助"), io.github.citynanflower.deepseekchat.ui.i18n.tr("其他")).forEach { r ->
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (reason == r) colors.brandSoft else colors.codeBackground)
                                .clickable { reason = r }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(r, fontSize = (13 * scale).sp, color = if (reason == r) colors.brand else colors.textSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                BasicTextField(
                    value = text,
                    onValueChange = { text = it.take(200) },
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = (14 * scale).sp, color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.brand),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.codeBackground)
                        .padding(12.dp),
                    decorationBox = { inner ->
                        Box {
                            if (text.isEmpty()) Text(io.github.citynanflower.deepseekchat.ui.i18n.tr("补充说明（可选）"), fontSize = (14 * scale).sp, color = colors.textTertiary)
                            inner()
                        }
                    },
                )
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (reason != null) colors.brand else colors.brand.copy(alpha = 0.4f))
                        .clickable(enabled = reason != null) { onSubmit(reason!!, text) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(io.github.citynanflower.deepseekchat.ui.i18n.tr("提交"), fontSize = (16 * scale).sp, color = Color.White, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
        }
}

/** 官方同构选字工具条：选区上方白色圆角卡，图标+文字竖排 复制/全选/分享。 */
private class ExcerptTextToolbar(
    private val context: android.content.Context,
    private val title: String,
    private val onToast: (String) -> Unit,
) : androidx.compose.ui.platform.TextToolbar {
    var rect by androidx.compose.runtime.mutableStateOf(androidx.compose.ui.geometry.Rect.Zero)
    var visible by androidx.compose.runtime.mutableStateOf(false)
    private var copy: (() -> Unit)? = null
    private var selectAll: (() -> Unit)? = null

    override val status: androidx.compose.ui.platform.TextToolbarStatus
        get() = if (visible) androidx.compose.ui.platform.TextToolbarStatus.Shown
        else androidx.compose.ui.platform.TextToolbarStatus.Hidden

    override fun showMenu(
        rect: androidx.compose.ui.geometry.Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) {
        this.rect = rect
        this.copy = onCopyRequested
        this.selectAll = onSelectAllRequested
        visible = true
    }

    override fun hide() {
        visible = false
    }

    @Composable
    fun Render() {
        if (!visible) return
        val colors = LocalDeepSeekColors.current
        val scale = LocalFontScale.current
        val density = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.ui.window.Popup(
            alignment = Alignment.TopStart,
            offset = androidx.compose.ui.unit.IntOffset(
                ((rect.left + rect.width / 2) - with(density) { 90.dp.toPx() }).toInt().coerceAtLeast(8),
                (rect.top - with(density) { 64.dp.toPx() }).toInt().coerceAtLeast(8),
            ),
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.foundation.LocalIndication provides NoIndication,
            ) {
            Row(
                Modifier
                    .shadow(12.dp, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surface)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    Triple("复制", DsIcons.copy) { copy?.invoke(); onToast("已复制"); hide() },
                    Triple("全选", DsIcons.checked) { selectAll?.invoke() },
                    Triple("分享", DsIcons.share) {
                        // 先复制选区到剪贴板再读回，生成摘录图（官方：分享选中内容=摘录图片）
                        copy?.invoke()
                        val clip = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        val text = clip.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (text.isNotBlank()) {
                            ExcerptShare.share(context, ExcerptShare.build(context, title, text.split("\n\n")))
                        }
                        hide()
                    },
                ).forEach { (label, icon, action) ->
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { action() }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(icon, null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.height(2.dp))
                        Text(io.github.citynanflower.deepseekchat.ui.i18n.tr(label), fontSize = (12 * scale).sp, color = colors.textPrimary)
                    }
                }
            }
            }
        }
    }
}

/**
 * 选择文本工具条（官方 2.9.0 实拍：白卡 203×69dp、圆角 10dp、三项 复制/全选/分享）。
 * 位置：选区首行上方 15dp；上方放不下则翻到选区下方；水平以选区首行为中心并夹在屏幕内。
 */
@Composable
private fun SelectionToolbarPopup(
    anchor: SelectionAnchor,
    showSelectAll: Boolean,
    onCopy: () -> Unit,
    onSelectAll: () -> Unit,
    onShare: () -> Unit,
    /** 用户气泡：工具条固定放在气泡下方，绝不遮住气泡正文 */
    forceBelow: Boolean = false,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    // 官方：每项 65dp；已全选时不出现「全选」，卡片按项数收窄
    val itemWidth = 65.dp
    val itemCount = if (showSelectAll) 3 else 2
    val toolbarWidth = with(density) { (itemWidth * itemCount + 8.dp).toPx() }
    val toolbarHeight = with(density) { 69.dp.toPx() }
    // 工具条贴近选区：上方留 4dp，下方给水滴手柄留 8dp
    val gap = with(density) { 4.dp.toPx() }
    val belowGap = with(density) { 8.dp.toPx() }
    val margin = with(density) { 12.dp.toPx() }
    val statusBar = with(density) { 28.dp.toPx() }
    val x = (anchor.centerX - toolbarWidth / 2f)
        .coerceIn(margin, (screenWidthPx - toolbarWidth - margin).coerceAtLeast(margin))
    val above = anchor.top - gap - toolbarHeight
    // 下方定位基于「仍在视口内的选区末行」，避免长选区把工具条推到屏幕外/特别远
    val below = anchor.visibleBottom + belowGap
    // 上方优先（贴近选区上界）；放不下翻到选区下界；两端都放不下再贴底/贴状态栏
    val y = when {
        forceBelow && below + toolbarHeight <= screenHeightPx - margin -> below
        forceBelow -> (screenHeightPx - toolbarHeight - margin).coerceAtLeast(statusBar + margin)
        above >= statusBar -> above
        below >= statusBar && below + toolbarHeight <= screenHeightPx - margin -> below
        else -> (screenHeightPx - toolbarHeight - margin).coerceAtLeast(statusBar + margin)
    }
    // 选区锚点已经是窗口坐标；用自定义 PositionProvider 直接落到该坐标，
    // 避免 Popup(alignment, offset) 以父布局/锚点 bounds 为基准产生的偏移（选字菜单不贴选区）。
    val positionProvider = remember(x, y) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                popupContentSize: androidx.compose.ui.unit.IntSize,
            ): androidx.compose.ui.unit.IntOffset =
                androidx.compose.ui.unit.IntOffset(x.toInt(), y.toInt())
        }
    }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = positionProvider,
        properties = androidx.compose.ui.window.PopupProperties(focusable = false),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.foundation.LocalIndication provides NoIndication,
        ) {
            androidx.compose.foundation.layout.Row(
                Modifier
                    .width(itemWidth * itemCount + 8.dp)
                    .height(69.dp)
                    .shadow(10.dp, RoundedCornerShape(10.dp), clip = false)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val items = buildList {
                    add(Triple(io.github.citynanflower.deepseekchat.ui.i18n.tr("复制"), DsIcons.copy, onCopy))
                    if (showSelectAll) add(Triple(io.github.citynanflower.deepseekchat.ui.i18n.tr("全选"), DsIcons.checked, onSelectAll))
                    add(Triple(io.github.citynanflower.deepseekchat.ui.i18n.tr("分享"), DsIcons.share, onShare))
                }
                items.forEach { (label, icon, action) ->
                    Column(
                        Modifier
                            .width(itemWidth)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = action,
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(icon, null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.height(5.dp))
                        Text(
                            io.github.citynanflower.deepseekchat.ui.i18n.tr(label),
                            fontSize = (12 * scale).sp,
                            lineHeight = (16 * scale).sp,
                            color = colors.textPrimary,
                        )
                    }
                }
            }
        }
    }
}

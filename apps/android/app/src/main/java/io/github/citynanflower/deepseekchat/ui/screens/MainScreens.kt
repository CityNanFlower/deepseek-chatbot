package io.github.citynanflower.deepseekchat.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawBehind
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import io.github.citynanflower.deepseekchat.ui.components.DsIcons
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import io.github.citynanflower.deepseekchat.chat.CreateTier
import io.github.citynanflower.deepseekchat.chat.getReplyText
import io.github.citynanflower.deepseekchat.chat.GenreProfile
import io.github.citynanflower.deepseekchat.chat.ModeId
import io.github.citynanflower.deepseekchat.chat.resolveSessionProfile
import io.github.citynanflower.deepseekchat.chat.modelSupportsVision
import io.github.citynanflower.deepseekchat.context.BUDGET_FOLLOW
import io.github.citynanflower.deepseekchat.context.ContextBudgetId
import io.github.citynanflower.deepseekchat.context.budgetFollowsMode
import io.github.citynanflower.deepseekchat.context.resolveContextBudget
import io.github.citynanflower.deepseekchat.context.analyzeSessionContext
import io.github.citynanflower.deepseekchat.local.LocalMessage
import io.github.citynanflower.deepseekchat.local.LocalPreset
import io.github.citynanflower.deepseekchat.local.LocalSession
import io.github.citynanflower.deepseekchat.local.visibleMessages
import io.github.citynanflower.deepseekchat.ui.ChatUiState
import io.github.citynanflower.deepseekchat.ui.ChatViewModel
import io.github.citynanflower.deepseekchat.ui.DsTokens
import io.github.citynanflower.deepseekchat.ui.DraftAttachment
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.components.UploadPanel
import io.github.citynanflower.deepseekchat.ui.components.Composer
import io.github.citynanflower.deepseekchat.ui.components.MessageItem
import io.github.citynanflower.deepseekchat.ui.components.ShareGroup
import io.github.citynanflower.deepseekchat.ui.components.ShareCheck
import io.github.citynanflower.deepseekchat.ui.components.ShareSelectionPanel
import io.github.citynanflower.deepseekchat.ui.components.ShareSelectionController
import io.github.citynanflower.deepseekchat.ui.components.ShareAction
import io.github.citynanflower.deepseekchat.ui.components.WhaleMark
import io.github.citynanflower.deepseekchat.ui.components.ModeCapsule
import java.time.LocalTime
import kotlin.random.Random
import io.github.citynanflower.deepseekchat.ui.i18n.tr

// 问候语只保留一份中文源文案，按当前语言经 tr() 翻译；getter 避免顶层 val 冻结语言。
private val greetingHello: List<String> get() = listOf(
    tr("你好，让我们开始聊天吧"),
    tr("你好，有什么我能帮你的吗？"),
    tr("你好，我能帮什么忙吗？"),
    tr("嗨！今天想聊些什么？"),
)
private val greetingWelcomeBack: List<String> get() = listOf(tr("欢迎回来，随时开始吧"), tr("欢迎回来，想从哪里开始？"))
private val greetingLateNight: List<String> get() = listOf(tr("深夜好，还在忙吗？"), tr("夜深了，注意休息，也随时聊聊"))

/** 与 Web greeting.ts 同池：深夜专属，其余时段问候 + 通用问候，有历史会话加欢迎回来 */
private fun pickGreeting(hasHistory: Boolean): String {
    val hour = LocalTime.now().hour
    val pool = if (hour >= 23 || hour < 5) {
        greetingLateNight
    } else {
        buildList {
            add(
                when {
                    hour < 12 -> tr("早上好，我能帮什么忙吗？")
                    hour < 18 -> tr("下午好，我能帮什么忙吗？")
                    else -> tr("晚上好，我能帮什么忙吗？")
                },
            )
            addAll(greetingHello)
            if (hasHistory) addAll(greetingWelcomeBack)
        }
    }
    return pool[Random.nextInt(pool.size)]
}

@Composable
fun WelcomeScreen(
    state: ChatUiState,
    vm: ChatViewModel,
    placeholder: String,
    voiceRecording: Boolean,
    voiceArmed: Boolean,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onAttach: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onFiles: () -> Unit,
    onVoiceHoldStart: () -> Boolean,
    onVoiceHoldMove: (Boolean) -> Unit,
    onVoiceHoldEnd: (cancelled: Boolean, holdMs: Long) -> Unit,
    onVoiceHoldCancel: () -> Unit,
    onRetryAttachment: (String) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onThinking: (Boolean) -> Unit,
    onSearch: (Boolean) -> Unit,
    onMode: (ModeId) -> Unit,
    onCreateTier: (CreateTier) -> Unit,
    onSelectPreset: (LocalPreset?) -> Unit,
    onSelectGenre: (GenreProfile) -> Unit,
    onTemperature: (Double) -> Unit,
    drawerOpen: Boolean = false,
    onComposerBounds: (androidx.compose.ui.geometry.Rect) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeepSeekColors.current
    val english = io.github.citynanflower.deepseekchat.ui.i18n.LocalEnglish.current
    val greeting = remember(english) { pickGreeting(state.sessions.isNotEmpty()) }
    val mode = if (state.settings.showModeSelector) state.welcomeMode else ModeId.from(state.settings.defaultMode)
    val profile = resolveSessionProfile(
        mode.wire,
        if (mode == ModeId.Create) {
            if (state.welcomeCreateTier == CreateTier.Pro) "deepseek-v4-pro" else "deepseek-flash"
        } else null,
    )
    var attachOpen by remember { mutableStateOf(false) }
    var holdBar by remember { mutableStateOf(false) }
    // 官方口径（用户实机确认）：打开侧边栏时更多面板默认关闭
    LaunchedEffect(drawerOpen) { if (drawerOpen) attachOpen = false }
    Column(modifier.fillMaxSize()) {
        Spacer(Modifier.weight(1f))
        Column(
            Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WhaleMark(size = DsTokens.whaleSizeMobile.dp)
            Spacer(Modifier.height(12.dp))
            Text(
                text = greeting,
                // 官方欢迎问候语：20sp/28sp W500（标准档实测偏小修正）
                fontSize = (20 * LocalFontScale.current).sp,
                lineHeight = (28 * LocalFontScale.current).sp,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            if (state.settings.showModeSelector) {
                // Web: .capsuleSlot { margin-top: 14px }，紧跟问候语
                Spacer(Modifier.height(14.dp))
                ModeCapsule(selected = state.welcomeMode, onSelect = onMode)
            }
        }
        Spacer(Modifier.weight(1f))
        Composer(
            home = true,
            holdBar = holdBar,
            recording = voiceRecording,
            holdArmed = voiceArmed,
            attachOpen = attachOpen,
            onVoice = {
                holdBar = true
                attachOpen = false
            },
            onKeyboard = { holdBar = false },
            onHoldStart = onVoiceHoldStart,
            onHoldMove = onVoiceHoldMove,
            onHoldEnd = onVoiceHoldEnd,
            onHoldCancel = onVoiceHoldCancel,
            onAttach = {
                attachOpen = !attachOpen
                onAttach()
            },
            onAttachClose = { attachOpen = false },
            attachPanel = {
                UploadPanel(
                    attachments = state.attachments,
                    vm = vm,
                    onCamera = onCamera,
                    onGallery = onGallery,
                    onFiles = onFiles,
                )
            },
            input = state.input,
            placeholder = placeholder,
            attachments = state.attachments,
            modeId = mode,
            floatingToolbar = true,
            createTier = state.welcomeCreateTier,
            thinking = state.settings.thinking,
            search = state.settings.search,
            minorMode = state.settings.minorMode,
            streaming = state.streaming,
            enabled = !state.importing,
            allowImages = modelSupportsVision(profile.model),
            presets = state.presets,
            selectedPresetId = state.welcomePreset?.id,
            selectedGenreId = state.welcomeGenreId,
            temperature = state.welcomeTemperature,
            context = null,
            onInput = onInput,
            onSend = onSend,
            onStop = onStop,
            onRemoveAttachment = onRemoveAttachment,
            onRetryAttachment = onRetryAttachment,
            onThinking = onThinking,
            onSearch = onSearch,
            onCreateTier = onCreateTier,
            onSelectPreset = onSelectPreset,
            onSelectGenre = onSelectGenre,
            onTemperature = onTemperature,
            onContext = {},
            onBoundsChanged = onComposerBounds,
        )
    }
}

@Composable
fun ChatScreen(
    state: ChatUiState,
    vm: ChatViewModel,
    session: LocalSession,
    onTextSelectingChanged: (Boolean) -> Unit = {},
    placeholder: String,
    voiceRecording: Boolean,
    voiceArmed: Boolean,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onAttach: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onFiles: () -> Unit,
    onVoiceHoldStart: () -> Boolean,
    onVoiceHoldMove: (Boolean) -> Unit,
    onVoiceHoldEnd: (cancelled: Boolean, holdMs: Long) -> Unit,
    onVoiceHoldCancel: () -> Unit,
    onRetryAttachment: (String) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onThinking: (Boolean) -> Unit,
    onSearch: (Boolean) -> Unit,
    onCreateTier: (CreateTier) -> Unit,
    onSelectPreset: (LocalPreset?) -> Unit,
    onSelectGenre: (GenreProfile) -> Unit,
    onTemperature: (Double) -> Unit,
    onContext: () -> Unit,
    onRegenerate: (String) -> Unit,
    onContinue: (String) -> Unit,
    onSwitchVersion: (String) -> Unit,
    onReadAloud: (String, String) -> Unit,
    readAloudMessageId: String?,
    readAloudPlaying: Boolean,
    onShare: (LocalMessage) -> Unit,
    onCitation: (Int) -> Unit,
    drawerOpen: Boolean = false,
    onComposerBounds: (androidx.compose.ui.geometry.Rect) -> Unit = {},
    /** 搜索命中定位：打开会话后滚动到该消息并短暂高亮 */
    focusMessageId: String? = null,
    onFocusConsumed: () -> Unit = {},
    /** 分享选择状态（宿主持有：分享态替换顶栏为「X / 已选 N 组 / 全选」） */
    shareController: ShareSelectionController = androidx.compose.runtime.remember { ShareSelectionController() },
    /** 选中的问答组 + 动作（图片预览/分享图片/导出 Markdown） */
    onShareSelected: (List<ShareGroup>, ShareAction) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,

    onToast: (String) -> Unit = {},
) {
    // 回到底部等零散控件的震动反馈（统一受设置开关控制）
    val hapticContext = androidx.compose.ui.platform.LocalContext.current
    var attachOpen by remember { mutableStateOf(false) }
    var holdBar by remember { mutableStateOf(false) }
    // 官方口径（用户实机确认）：打开侧边栏时更多面板默认关闭
    LaunchedEffect(drawerOpen) { if (drawerOpen) attachOpen = false }
    // 进入「修改输入」：自动切回文字输入（否则按住说话条会盖住要编辑的内容）
    LaunchedEffect(state.editing) {
        if (state.editing) {
            holdBar = false
            attachOpen = false
        }
    }
    val messages = session.visibleMessages()
    val shareSelecting = shareController.selecting
    // 分享选择：组 = 用户问题 + 当前可见回答（branch 取 selectedChildId 的可见链）
    // key 用标量（updatedAt/size）：messages 实例每 chunk 都是新的，用实例做 key 会让
    // 这个 O(全对话 join) 的计算在流式期间每 40ms 重跑一遍。
    val shareGroups = remember(session.id, session.updatedAt, messages.size, shareSelecting) {
        if (!shareSelecting) {
            emptyList()
        } else {
            val out = ArrayList<ShareGroup>()
            var i = 0
            while (i < messages.size) {
                val m = messages[i]
                if (m.role == "user") {
                    val answer = messages.getOrNull(i + 1)?.takeIf { it.role == "assistant" }
                    out.add(
                        ShareGroup(
                            id = m.id,
                            question = m.content,
                            answer = answer?.let { getReplyText(it.blocks) }.orEmpty(),
                        ),
                    )
                    i += if (answer != null) 2 else 1
                } else {
                    i++
                }
            }
            out
        }
    }
    val selectedShareGroups = shareController.selected
    // 会话/消息变化：同步组列表；切换会话时退出选择
    LaunchedEffect(session.id) { shareController.exit() }
    LaunchedEffect(shareGroups) {
        shareController.groups = shareGroups
        val valid = shareController.selected.filter { id -> shareGroups.any { it.id == id } }.toSet()
        if (valid != shareController.selected) shareController.selected = valid
    }
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    fun enterShareMode(preselected: Set<String>) {
        keyboardController?.hide()
        shareController.enter(preselected)
    }
    fun exitShareMode() {
        shareController.exit()
    }
    androidx.activity.compose.BackHandler(enabled = shareSelecting) { exitShareMode() }
    // 每个会话独立滚动状态（切换会话不继承上一条会话的位置）。
    // rememberSaveable + LazyListState.Saver：设置/帮助页会把本页移出组合，
    // 返回时 index/offset 原样恢复，不再「scrollToItem + scrollBy(1M)」重算（§20.1）。
    val colors = LocalDeepSeekColors.current
    val listState = rememberSaveable(session.id, saver = androidx.compose.foundation.lazy.LazyListState.Saver) {
        androidx.compose.foundation.lazy.LazyListState()
    }
    val nearBottom by remember(listState) { derivedStateOf { !listState.canScrollForward } }
    // 分享态勾选圈吸顶：长回答滚动、组头（用户消息）滚出屏幕后，左侧贴边常驻该组勾选圈；
    // 滚到下一组（首项变成新的用户消息）自然消失。
    // derivedStateOf 只在建一次，messages 经 State 读取（实例每 chunk 都换新，捕获会拿到旧列表）
    val messagesState = androidx.compose.runtime.rememberUpdatedState(messages)
    val stickyShareGroupId by remember(session.id, shareSelecting) {
        derivedStateOf {
            if (!shareSelecting) return@derivedStateOf null
            val currentMessages = messagesState.value
            val info = listState.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull() ?: return@derivedStateOf null
            val message = currentMessages.getOrNull(first.index) ?: return@derivedStateOf null
            if (message.role != "assistant") return@derivedStateOf null
            val groupId = message.parentId ?: return@derivedStateOf null
            val headerIndex = currentMessages.indexOfFirst { it.id == groupId }
            if (headerIndex < 0 || headerIndex >= first.index) return@derivedStateOf null
            // 组头还在屏幕内时不吸顶（用消息自身的勾选圈即可）
            val headerInfo = info.visibleItemsInfo.firstOrNull { it.index == headerIndex }
            if (headerInfo != null &&
                headerInfo.offset + headerInfo.size > info.viewportStartOffset + 6
            ) {
                return@derivedStateOf null
            }
            groupId
        }
    }
    // 用户手动滚动打断自动跟随；同轮内不再跟随
    var rootWindowTop by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var followInterrupted by rememberSaveable(session.id) { mutableStateOf(false) }
    val scrollScope = rememberCoroutineScope()
    var highlightedMessageId by remember(session.id) { mutableStateOf<String?>(null) }
    // 打开会话默认落在最新一条（官方：进入会话在底部；搜索命中时改由下方定位接管）
    var didInitialScroll by rememberSaveable(session.id) { mutableStateOf(false) }
    // 底部留白动画期间持续贴底（留白只扩大可滚动距离，不移动内容）
    var keepPinnedUntil by remember { mutableStateOf(0L) }
    // 滚到列表末端：直接朝末端平滑滚动（超大位移由 LazyList 自动夹到最大），
    // 避免 animateScrollToItem(末项) 先把末项顶部对齐视口再补滚造成「先到顶部再到底部」
    suspend fun scrollToBottom(animate: Boolean) {
        if (messages.isEmpty()) return
        if (animate) {
            listState.animateScrollBy(1_000_000f)
            return
        }
        // 等列表完成首次测量：maxValue=0 时 scrollBy 无效（§20.1 根因 3）
        if (listState.layoutInfo.totalItemsCount == 0) {
            androidx.compose.runtime.snapshotFlow { listState.layoutInfo.totalItemsCount }
                .first { it > 0 }
        }
        listState.scrollToItem(messages.lastIndex)
        // 超高单条消息（长回答）的高度要滚动过程中才逐段测出来，
        // 单次 scrollBy 会被当时已知的 maxValue 夹住；多帧内补滚到不能再往下为止。
        repeat(8) {
            androidx.compose.runtime.withFrameNanos { }
            if (!listState.canScrollForward) return
            listState.scrollBy(1_000_000f)
        }
    }
    // 切换回答版本后回到底部（items 内每个消息复用同一实例，不在每 chunk 重建）
    val switchVersionToBottom = remember(onSwitchVersion) {
        { id: String ->
            val wasAtBottom = !listState.canScrollForward
            onSwitchVersion(id)
            if (wasAtBottom) {
                scrollScope.launch {
                    repeat(3) {
                        androidx.compose.runtime.withFrameNanos { }
                        if (!listState.canScrollForward) return@launch
                        listState.scrollBy(1_000_000f)
                    }
                }
            }
        }
    }
    LaunchedEffect(session.id, messages.size) {
        if (!didInitialScroll && focusMessageId == null && messages.isNotEmpty()) {
            scrollToBottom(animate = false)
            // 输入区高度与底部留白随后才测量并动画生长：保持贴底一小段时间
            keepPinnedUntil = System.currentTimeMillis() + 450
            didInitialScroll = true
        }
    }
    LaunchedEffect(focusMessageId, messages) {
        if (focusMessageId == null) return@LaunchedEffect
        val index = messages.indexOfFirst { it.id == focusMessageId }
        if (index < 0) return@LaunchedEffect
        highlightedMessageId = focusMessageId
        didInitialScroll = true
        listState.scrollToItem(index)
        kotlinx.coroutines.delay(1400)
        highlightedMessageId = null
        onFocusConsumed()
    }
    val lastMessage = messages.lastOrNull()
    // 发送新消息（含修改/重试产生的用户消息）：立即跟随到最底部；
    // 之后的流式规则不变（只跟到最新回答首行进入视口，不一直贴底）。
    val lastUserId = messages.lastOrNull { it.role == "user" }?.id
    var prevLastUserId by rememberSaveable(session.id) { mutableStateOf<String?>(null) }
    // 正文首行窗口 y + 该锚点所属回答 id（重生成/切分支时旧锚点不能用于新消息）
    var answerTopY by rememberSaveable(session.id) { mutableStateOf(-1f) }
    var answerAnchorId by remember(session.id) { mutableStateOf<String?>(null) }
    var followedAnswerId by rememberSaveable(session.id) { mutableStateOf<String?>(null) }
    // 正文是否已出现：锚点属于「当前最后一条回答」才算。
    // 只清 followedAnswerId、不清锚点：重置可能发生在正文上报之后，
    // 若此时把 answerTopY 归 -1，布局稳定后不会再次上报 → 永远不跟随（用户反馈的「重新生成又跟丢」）。
    // derivedStateOf：answerTopY 在跟随期间每帧都被锚点回调刷新（float 每帧变化），
    // 直接在组合体读会让整个 ChatScreen 每帧重组；派生为布尔后只在翻转时通知。
    val answerStarted by remember {
        androidx.compose.runtime.derivedStateOf {
            answerAnchorId == messagesState.value.lastOrNull()?.id && answerTopY != -1f
        }
    }
    LaunchedEffect(lastUserId) {
        if (lastUserId != null && lastUserId != prevLastUserId && didInitialScroll) {
            // 新提问：清除手动滚动打断标记并跟随到最底部。
            // 必须无动画：animateScrollBy(1_000_000) 在长列表里要滚好几秒，用户会看到「没跟到底」。
            followInterrupted = false
            answerTopY = -1f
            answerAnchorId = null
            followedAnswerId = null
            scrollToBottom(animate = false)
            keepPinnedUntil = System.currentTimeMillis() + 450
        }
        prevLastUserId = lastUserId
    }
    // 新的回答消息（发送 / 重新生成 / 继续生成）：只清「已跟随」标记，
    // 等它自己的正文上报锚点后再做首行贴顶。
    LaunchedEffect(lastMessage?.id) {
        val message = lastMessage ?: return@LaunchedEffect
        if (message.role != "assistant" || message.id == followedAnswerId) return@LaunchedEffect
        if (message.status == "streaming") {
            followedAnswerId = null
            followInterrupted = false
        }
    }
    // 思考结束、开始输出：把回答正文第一行钉到视口顶部。
    // 分两段：先快速校正到位；随后整个流式期间低频守护，吸收「思考块折叠 / 窗口限高变化 /
    // 内容不足一屏时暂时滚不动」造成的首行漂移（内容够长后补齐贴顶）。
    // 每轮只读一次锚点、滚动一次并等待布局上报新值——逐帧读旧锚点会累积过冲。
    val streamingNow by androidx.compose.runtime.rememberUpdatedState(state.streaming)
    LaunchedEffect(lastMessage?.id, answerStarted, state.streaming) {
        val id = lastMessage?.id ?: return@LaunchedEffect
        if (!state.streaming || lastMessage.status != "streaming" || followInterrupted) return@LaunchedEffect
        if (!answerStarted || followedAnswerId == id) return@LaunchedEffect
        followedAnswerId = id
        // 前 4 轮 120ms 快速收敛，之后 150ms 低频守护（只在校正时才滚，正文增长不会动视口）。
        // 校正一律用短动画过渡：离散 scrollBy 在大位移时会呈现「一顿一跳」的阶梯感。
        // 守护持续到本轮流式结束（原 repeat(124)≈18.6s 硬上限：专家/创作模式长回答后半段
        // 会停止跟随，用户反馈「只有极速模式会跟」——慢模式动辄 30s~数分钟）。
        var round = 0
        while (!followInterrupted && streamingNow) {
            val delta = answerTopY - rootWindowTop
            if (kotlin.math.abs(delta) > 1.5f) {
                if (kotlin.math.abs(delta) <= 4f) {
                    listState.scrollBy(delta)
                } else {
                    listState.animateScrollBy(
                        delta,
                        androidx.compose.animation.core.tween(
                            // 位移越大给得越长，但封顶 180ms，保证不拖慢贴顶
                            durationMillis = (kotlin.math.abs(delta) / 6f).toInt().coerceIn(90, 180),
                        ),
                    )
                }
            }
            kotlinx.coroutines.delay(if (round < 4) 120 else 150)
            round++
        }
    }
    // 回答完成 / 思考链自动收起后：只回正「内容收缩把正文拉上去」造成的漂移（负向），
    // 绝不做向下位移（§22.2：官方完成后视口零动作）。用户拖动过则本轮不再跟随。
    // 只对「本轮实际跟随过的回答」做补偿：切换版本/切换分支时 lastMessage 会换成另一条消息，
    // 用它的旧锚点补偿会把视口从底部拉到消息中部（用户反馈的「切换回答跳到中部」）。
    LaunchedEffect(lastMessage?.id, lastMessage?.status, state.streaming, state.settings.thinkingAutoCollapse) {
        val message = lastMessage ?: return@LaunchedEffect
        if (state.streaming || followInterrupted) return@LaunchedEffect
        if (message.role != "assistant") return@LaunchedEffect
        if (message.status != "done" && message.status != "stopped") return@LaunchedEffect
        if (!answerStarted) return@LaunchedEffect
        if (followedAnswerId != message.id) return@LaunchedEffect
        if (state.settings.thinkingAutoCollapse) {
            // 折叠本身已由「瞬时收起 + 宿主预补偿」做到零位移（onReasoningAutoCollapse），
            // 这里只兜底吸收限高窗口/最后一段 Markdown 排版造成的残余漂移。
            // 阈值放到 2px：避免微米级误差每帧 scrollBy 造成细碎抖动。
            val deadline = System.currentTimeMillis() + 750
            while (System.currentTimeMillis() < deadline) {
                if (followInterrupted) return@LaunchedEffect
                val delta = answerTopY - rootWindowTop
                if (delta < -2f) listState.scrollBy(delta)
                androidx.compose.runtime.withFrameNanos { }
            }
        } else {
            val delta = answerTopY - rootWindowTop
            if (delta < -1f) listState.scrollBy(delta)
        }
    }
    val mode = ModeId.from(session.modeId)
    val profile = resolveSessionProfile(session.modeId, session.createModel)
    // key 用标量（updatedAt/模式）：session 实例每 chunk 都是新的，实例做 key 会让
    // 这两个 O(全部消息) 的统计在流式期间每 40ms 重算一遍
    val cumulativeCost = remember(session.id, session.updatedAt, profile.model) {
        io.github.citynanflower.deepseekchat.data.UsagePricing.sessionCost(
            session,
            profile.model,
        )
    }
    val budget = resolveContextBudget(state.settings.contextBudget, session.modeId)
    // 始终计算：用量抽屉的占用圈不受上下文与记忆开关影响；输入框下方卡片仍由开关控制。
    // 用户要求：状态卡在思考过程中保持不动，某轮结束后才更新（updatedAt 只在轮末变化）
    val contextUsage = remember(
        session.id,
        session.updatedAt,
        state.settings.contextBudget,
        state.settings.contextBudgetCustomK,
        state.settings.contextManagerEnabled,
    ) {
        analyzeSessionContext(
            session,
            budget,
            state.settings.contextManagerEnabled,
            limitsOverride = io.github.citynanflower.deepseekchat.context.budgetLimitsOverride(
                state.settings.contextBudget,
                state.settings.contextBudgetCustomK,
            ),
        )
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    var composerHeightPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // 输入区高度变化（面板展开/收起）时平滑过渡底部留白，对话不会突然下移
    val listBottomPadding by androidx.compose.animation.core.animateDpAsState(
        targetValue = with(density) { composerHeightPx.toDp() } + 24.dp,
        animationSpec = androidx.compose.animation.core.tween(200),
        label = "listBottomPadding",
    )
    // ChatScreen 根在窗口中的顶部：用于把消息上报的根坐标换算成屏幕带
    // 选择文本模式：任意消息处于选择态时，点击选择区外（含其他消息/空白/输入区）取消
    var textSelecting by remember { androidx.compose.runtime.mutableStateOf(false) }
    var clearSelectionSignal by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // 本轮额度明细（点回答操作行的额度图标）
    var usageDetail by remember(session.id) {
        androidx.compose.runtime.mutableStateOf<io.github.citynanflower.deepseekchat.data.UsageCost?>(null)
    }
    // 长思考吸顶条：每条消息的折叠条上报（位置/展开态/内容底边），按消息 id 记录
    val reasoningAnchors = remember {
        androidx.compose.runtime.mutableStateMapOf<String, io.github.citynanflower.deepseekchat.ui.components.ReasoningAnchorInfo>()
    }
    // 点击吸顶「已思考」条 → 收起思考过程
    var collapseReasoningSignal by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // 更多面板/键盘顶起时，贴底的消息一起上移，避免被输入区盖住
    var prevComposerHeightPx by remember(session.id) { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(composerHeightPx) {
        val delta = composerHeightPx - prevComposerHeightPx
        if (delta > 0 && messages.isNotEmpty()) {
            val info = listState.layoutInfo.visibleItemsInfo.lastOrNull { it.index == messages.lastIndex }
            if (info != null) {
                val gap = info.offset + info.size - listState.layoutInfo.viewportEndOffset
                // 原本贴底：内容底边与视口底只差新增的输入区高度
                if (gap <= delta + 2) {
                    keepPinnedUntil = System.currentTimeMillis() + 400
                    listState.scrollBy(delta.toFloat())
                }
            }
        }
        prevComposerHeightPx = composerHeightPx
    }
    // 留白动画每帧都在扩大 maxValue：在保持窗口内逐帧补滚，避免「停在输入框后面」
    LaunchedEffect(listBottomPadding) {
        if (System.currentTimeMillis() >= keepPinnedUntil) return@LaunchedEffect
        while (System.currentTimeMillis() < keepPinnedUntil) {
            androidx.compose.runtime.withFrameNanos { }
            if (listState.canScrollForward) listState.scrollBy(1_000_000f)
        }
        keepPinnedUntil = 0L
    }
    LaunchedEffect(lastMessage?.blocks, lastMessage?.status, answerStarted) {
        // 思考阶段：让最后一条的底边始终贴住「输入框上沿」（= 视口底 - 底部留白）。
        // 折叠开时这一步保证思考窗口的下界停在最下面；折叠关时就是整段跟尾。
        // 正文一旦出现就交给「首行贴顶」，此后视口绝对钉死。
        if (lastMessage?.status != "streaming" || messages.isEmpty() || followInterrupted) {
            return@LaunchedEffect
        }
        if (answerStarted) return@LaunchedEffect
        val info = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.index == messages.lastIndex } ?: return@LaunchedEffect
        val targetBottom = listState.layoutInfo.viewportEndOffset -
            with(density) { listBottomPadding.toPx() }.toInt()
        val delta = info.offset + info.size - targetBottom
        if (kotlin.math.abs(delta) >= 1) {
            listState.scrollBy(delta.toFloat())
        }
    }
    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned {
                rootWindowTop = it.positionInWindow().y
            }
            .pointerInput(textSelecting) {
                if (!textSelecting) return@pointerInput
                // 只观察不消费（Final pass）：轻点选择区外即取消；拖动（含手柄、滚动）不取消
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downAt = System.currentTimeMillis()
                    var traveled = 0f
                    var last = down.position
                    while (true) {
                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        traveled += (change.position - last).getDistance()
                        last = change.position
                        if (!change.pressed) {
                            // 轻点（非拖动、非长按）才取消；长按用于重选段落，不应取消
                            val quick = System.currentTimeMillis() - downAt < 400
                            if (quick && traveled < viewConfiguration.touchSlop * 1.5f) clearSelectionSignal++
                            break
                        }
                    }
                }
            }
    ) {
        LazyColumn(
            state = listState,
            // 列表铺满整屏，消息滚到输入卡背后 → 圆角外可透字（不再整排拦截）
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(attachOpen) {
                    // 展开更多面板时，轻点输入框以上区域自动收起；只观察不消费（滚动/长按正常）
                    if (!attachOpen) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downAt = System.currentTimeMillis()
                        var traveled = 0f
                        var last = down.position
                        while (true) {
                            val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            traveled += (change.position - last).getDistance()
                            last = change.position
                            if (!change.pressed) {
                                if (System.currentTimeMillis() - downAt < 400 &&
                                    traveled < viewConfiguration.touchSlop * 1.5f
                                ) {
                                    attachOpen = false
                                }
                                break
                            }
                        }
                    }
                }
                .pointerInput(Unit) {
                    // 只观察不消费：只有真正发生拖动/滑动才打断自动跟随，普通点击不算。
                    // 一旦打断，本轮后续（思考结束、正文输出、完成）都不再自动跟随。
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var moved = 0f
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) break
                            val dx = change.position.x - change.previousPosition.x
                            val dy = change.position.y - change.previousPosition.y
                            moved += kotlin.math.sqrt(dx * dx + dy * dy)
                            if (moved > slop) {
                                followInterrupted = true
                                break
                            }
                        }
                    }
                },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                // 官方内容列水平边距 20dp、首条顶 11.38dp
                start = 23.dp,
                end = 21.dp,
                top = 11.38.dp,
                bottom = listBottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(15.dp),

        ) {
            items(messages, key = { it.id }, contentType = { it.role }) { message ->
                // 切换回答版本：切换前若停在底部，切换后仍回到底部（新分支高度不同，
                // 保持首项不动会停在消息中部——用户反馈「切换回答应该还在对话底部」）。
                // 不做 delay + 多帧补滚（会先看到中部再跳到底，观感是「闪一下」）：
                // 等新分支完成一帧布局后一次性 scrollBy 到底，被 LazyList 自动夹到 maxValue。
                // （定义在 items 外、每个 item 复用同一实例，避免流式期间每 chunk 重建）
                val switchVersionKeepingPosition = remember { switchVersionToBottom }
                MessageItem(
                    message = message,
                    session = session,
                    streaming = state.streaming && message.id == messages.lastOrNull()?.id,
                    contextEnabled = state.settings.contextManagerEnabled,
                    thinkingAutoCollapse = state.settings.thinkingAutoCollapse,
                    onRegenerate = onRegenerate,
                    onContinue = onContinue,
                    onSwitchVersion = switchVersionKeepingPosition,
                    readAloudMessageId = readAloudMessageId,
                    readAloudPlaying = readAloudPlaying,
                    onReadAloud = onReadAloud,
                    onShare = { msg ->
                        val gid = if (msg.role == "user") msg.id else msg.parentId
                        if (gid != null) enterShareMode(setOf(gid)) else onShare(msg)
                    },
                    onCitation = onCitation,
                    onToast = onToast,
                    onEditUser = { msg -> vm.startEditMessage(msg) },
                    onSelectingChanged = { selecting ->
                        textSelecting = selecting
                        onTextSelectingChanged(selecting)
                    },
                    shareMode = shareSelecting,
                    shareSelected = (if (message.role == "user") message.id else message.parentId) in selectedShareGroups,
                    onToggleShare = {
                        val gid = if (message.role == "user") message.id else message.parentId
                        if (gid != null) shareController.toggle(gid)
                    },
                    clearSelectionSignal = clearSelectionSignal,
                    onUsage = { msg ->
                        msg.usage?.let {
                            usageDetail = io.github.citynanflower.deepseekchat.data.UsagePricing.cost(
                                it,
                                io.github.citynanflower.deepseekchat.data.UsagePricing.modelFor(msg, profile.model),
                                msg.createdAt,
                            )
                        }
                    },
                    onReasoningAnchor = { info ->
                        if (info != null) reasoningAnchors[message.id] = info else reasoningAnchors.remove(message.id)
                    },
                    onAnswerAnchor = { y ->
                        if (message.id == messages.lastOrNull()?.id) {
                            answerTopY = y ?: -1f
                            answerAnchorId = message.id
                        }
                    },
                    onReasoningAutoCollapse = { heightPx ->
                        // 自动折叠会瞬时移除思考内容：先把视口向下预滚同样的距离，
                        // 折叠布局在同一帧抵消它 → 正文首行在屏幕上零位移。
                        // 只在「本轮跟随中、首行已贴顶」时补偿，避免用户翻到别处时被拉走。
                        if (heightPx > 0 &&
                            message.id == messages.lastOrNull()?.id &&
                            followedAnswerId == message.id &&
                            !followInterrupted
                        ) {
                            listState.dispatchRawDelta(-heightPx.toFloat())
                        }
                    },
                    onExcerptShared = { text ->
                        vm.recordShare(session.id, session.title, "excerpt", 1, message.id, text)
                    },
                    collapseReasoningSignal = collapseReasoningSignal,
                    highlighted = message.id == highlightedMessageId,
                    initialFeedback = remember(message.id) { vm.messageFeedback(message.id) },
                    onFeedback = { value, note -> vm.recordFeedback(message.id, value, note) },
                )
            }
        }
        // 分享态：组头滚出屏幕后，左缘吸顶该组勾选圈（点击整组切换）
        stickyShareGroupId?.let { gid ->
            ShareCheck(
                selected = gid in selectedShareGroups,
                onToggle = { shareController.toggle(gid) },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 32.dp, top = 10.dp),
            )
        }
        // 长思考吸顶：仅当某个思考过程处于展开态、折叠条滚出顶部、且屏幕内仍能看到思考内容时常驻。
        // 点击 = 立即收起思考过程，并回到该消息顶部。
        // 派生为稳定 key：锚点 headerY 每帧被 onGloballyPositioned 刷新，
        // 在组合体直接 filter 会让整个 ChatScreen 每帧重组；只有吸顶目标切换时才通知。
        val stickyReasoningId by remember(density) {
            derivedStateOf {
                val topPx = rootWindowTop + 4f
                val bottomPx = rootWindowTop + with(density) { 24.dp.toPx() }
                reasoningAnchors.entries
                    .filter {
                        it.value.expanded &&
                            it.value.headerY < topPx &&
                            it.value.contentBottomY > bottomPx
                    }
                    .maxByOrNull { it.value.headerY }?.key
            }
        }
        val stickyEntry = stickyReasoningId?.let { reasoningAnchors[it] }
        if (stickyEntry != null) {
            val sticky = stickyEntry
            Row(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(colors.background)
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                    ) {
                        collapseReasoningSignal++
                        val target = messages.indexOfFirst { it.id == stickyReasoningId }
                            .takeIf { it >= 0 } ?: messages.lastIndex
                        scrollScope.launch {
                            if (target >= 0) listState.animateScrollToItem(target)
                        }
                    }
                    .padding(start = 23.dp, end = 21.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = DsIcons.think16,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    sticky.text,
                    fontSize = (16.75f * LocalFontScale.current).sp,
                    lineHeight = (26f * LocalFontScale.current).sp,
                    color = colors.textTertiary,
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    painter = DsIcons.chevronRight,
                    contentDescription = tr("收起思考过程"),
                    tint = colors.textTertiary,
                    modifier = Modifier.size(14.dp).rotate(90f),
                )
            }
        }
        // 回到底部：最上层绘制（覆盖消息）、贴输入卡上沿。
        // 生成中：圆环边缘沿轨道转动的蓝色渐变弧（箭头变蓝）；空闲：静态箭头。箭头本身不再上下浮动。
        androidx.compose.animation.AnimatedVisibility(
            visible = !nearBottom && messages.isNotEmpty(),
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(150)),
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = with(density) { composerHeightPx.toDp() } + 10.dp)
                .zIndex(2f),
        ) {
            val streamingNow = state.streaming
            val ringPhase = androidx.compose.animation.core.rememberInfiniteTransition(label = "scrollDownRing")
                .animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                        animation = androidx.compose.animation.core.tween(
                            durationMillis = 1100,
                            easing = androidx.compose.animation.core.LinearEasing,
                        ),
                    ),
                    label = "ringAngle",
                )
            val ringColor = colors.brand
            Box(
                Modifier
                    .size(36.dp)
                    // 官方截图口径：白底 + 1px 浅灰边线（无阴影、无填充）。
                    // 流式态由蓝色旋转圈承担边界，不再叠浅灰描边（§19.2）。
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(
                        if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) {
                            Color(0xFF2A2A2C)
                        } else {
                            Color.White
                        },
                    )
                    .then(
                        if (streamingNow) {
                            Modifier
                        } else {
                            Modifier.border(
                                1.dp,
                                if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) {
                                    Color(0x3DFFFFFF)
                                } else {
                                    Color(0xFFD7D9DD)
                                },
                                androidx.compose.foundation.shape.CircleShape,
                            )
                        },
                    )
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                    ) {
                        io.github.citynanflower.deepseekchat.voice.DsHaptics.perform(
                            hapticContext,
                            io.github.citynanflower.deepseekchat.voice.HapticPattern.Tap,
                            state.settings.haptics,
                        )
                        scrollScope.launch { scrollToBottom(true) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (streamingNow) {
                    // 只读 State 画弧：每帧只触发重绘，不重组整个按钮
                    Box(
                        Modifier
                            .matchParentSize()
                            .drawBehind {
                                val start = ringPhase.value
                                val stroke = 2.dp.toPx()
                                val inset = stroke / 2f
                                // 渐变弧：透明→品牌蓝→偏白高光→透明，头部亮、尾部淡，体现转动方向
                                val brush = androidx.compose.ui.graphics.Brush.sweepGradient(
                                    0f to Color.Transparent,
                                    0.18f to ringColor.copy(alpha = 0.05f),
                                    0.55f to ringColor,
                                    0.78f to ringColor.copy(alpha = 0.95f),
                                    0.92f to ringColor.copy(alpha = 0.15f),
                                    1f to Color.Transparent,
                                    center = center,
                                )
                                rotate(start) {
                                    drawArc(
                                        brush = brush,
                                        startAngle = 0f,
                                        sweepAngle = 300f,
                                        useCenter = false,
                                        topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                                        size = androidx.compose.ui.geometry.Size(
                                            size.width - stroke,
                                            size.height - stroke,
                                        ),
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                                            width = stroke,
                                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                        ),
                                    )
                                }
                            },
                    )
                }
                Icon(
                    DsIcons.chevronRight,
                    contentDescription = tr("回到底部"),
                    tint = if (streamingNow) ringColor else Color(0xFF5B5F66),
                    modifier = Modifier
                        .size(17.dp)
                        .rotate(90f),
                )
            }
        }
        if (!shareSelecting) {
        Composer(
            home = false,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { composerHeightPx = it.height },
            holdBar = holdBar,
            recording = voiceRecording,
            holdArmed = voiceArmed,
            attachOpen = attachOpen,
            onVoice = {
                holdBar = true
                attachOpen = false
            },
            onKeyboard = { holdBar = false },
            onHoldStart = onVoiceHoldStart,
            onHoldMove = onVoiceHoldMove,
            onHoldEnd = onVoiceHoldEnd,
            onHoldCancel = onVoiceHoldCancel,
            onAttach = {
                attachOpen = !attachOpen
                onAttach()
            },
            onAttachClose = { attachOpen = false },
            attachPanel = {
                UploadPanel(
                    attachments = state.attachments,
                    vm = vm,
                    onCamera = onCamera,
                    onGallery = onGallery,
                    onFiles = onFiles,
                )
            },
            input = state.input,
            placeholder = placeholder,
            attachments = state.attachments,
            modeId = mode,
            createTier = if (session.createModel == "deepseek-v4-pro") CreateTier.Pro else CreateTier.Flash,
            thinking = state.settings.thinking,
            search = state.settings.search,
            minorMode = state.settings.minorMode,
            streaming = state.streaming,
            enabled = !state.importing,
            allowImages = modelSupportsVision(profile.model),
            presets = state.presets,
            selectedPresetId = session.preset?.id,
            selectedGenreId = session.genreId,
            temperature = session.temperature ?: 1.0,
            context = if (state.settings.contextManagerEnabled) contextUsage else null,
            cumulativeCost = cumulativeCost,
            editing = state.editing,
            onCancelEdit = { vm.cancelEditMessage() },
            onInput = onInput,
            onSend = onSend,
            onStop = onStop,
            onRemoveAttachment = onRemoveAttachment,
            onRetryAttachment = onRetryAttachment,
            onBoundsChanged = onComposerBounds,
            onThinking = onThinking,
            onSearch = onSearch,
            onCreateTier = onCreateTier,
            onSelectPreset = onSelectPreset,
            onSelectGenre = onSelectGenre,
            onTemperature = onTemperature,
            onContext = onContext,
        )
        }
        if (shareSelecting) {
            ShareSelectionPanel(
                onGenerateImage = {
                    val groups = shareGroups.filter { it.id in selectedShareGroups }
                    exitShareMode()
                    onShareSelected(groups, ShareAction.ImagePreview)
                },
                onShareImage = {
                    val groups = shareGroups.filter { it.id in selectedShareGroups }
                    exitShareMode()
                    onShareSelected(groups, ShareAction.ImageShare)
                },
                onExportMarkdown = {
                    val groups = shareGroups.filter { it.id in selectedShareGroups }
                    exitShareMode()
                    onShareSelected(groups, ShareAction.Markdown)
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        usageDetail?.let { detail ->
            io.github.citynanflower.deepseekchat.ui.components.UsageSheet(
                cost = detail,
                percent = contextUsage.percent,
                onOpenManager = {
                    usageDetail = null
                    onContext()
                },
                onDismiss = { usageDetail = null },
            )
        }
    }
}

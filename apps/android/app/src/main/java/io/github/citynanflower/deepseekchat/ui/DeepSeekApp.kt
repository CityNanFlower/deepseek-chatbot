@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package io.github.citynanflower.deepseekchat.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import io.github.citynanflower.deepseekchat.chat.GENRES
import io.github.citynanflower.deepseekchat.chat.CreateTier
import io.github.citynanflower.deepseekchat.chat.ModeId
import io.github.citynanflower.deepseekchat.data.SettingsStore
import io.github.citynanflower.deepseekchat.local.LocalMessage
import io.github.citynanflower.deepseekchat.local.LocalSession
import io.github.citynanflower.deepseekchat.local.str
import io.github.citynanflower.deepseekchat.local.visibleMessages
import io.github.citynanflower.deepseekchat.ui.components.DSAvatar
import io.github.citynanflower.deepseekchat.ui.components.DSDialog
import io.github.citynanflower.deepseekchat.ui.components.DSIconButton
import io.github.citynanflower.deepseekchat.ui.components.DSTopBar
import io.github.citynanflower.deepseekchat.ui.components.DsButton
import io.github.citynanflower.deepseekchat.ui.components.DsButtonStyle
import io.github.citynanflower.deepseekchat.ui.components.DsCenterTip
import io.github.citynanflower.deepseekchat.ui.components.DsIcons
import io.github.citynanflower.deepseekchat.ui.components.DsMenuItem
import io.github.citynanflower.deepseekchat.ui.components.DsToast
import io.github.citynanflower.deepseekchat.ui.components.HoldOverlay
import io.github.citynanflower.deepseekchat.ui.components.ReadAloudIcon
import io.github.citynanflower.deepseekchat.ui.screens.ChatScreen
import io.github.citynanflower.deepseekchat.ui.screens.DrawerContent
import io.github.citynanflower.deepseekchat.ui.screens.HelpScreen
import io.github.citynanflower.deepseekchat.ui.screens.KeyGatePage
import io.github.citynanflower.deepseekchat.ui.screens.OnboardingPage
import io.github.citynanflower.deepseekchat.ui.screens.SettingsPage
import io.github.citynanflower.deepseekchat.ui.screens.SettingsScreen
import io.github.citynanflower.deepseekchat.ui.screens.VoiceCallScreen
import io.github.citynanflower.deepseekchat.ui.screens.VoiceCallSheetBackdrop
import io.github.citynanflower.deepseekchat.ui.screens.VoiceScenarioSheet
import io.github.citynanflower.deepseekchat.ui.screens.VoiceSettingsSheet
import io.github.citynanflower.deepseekchat.ui.screens.VoiceTranscriptTurn
import io.github.citynanflower.deepseekchat.ui.screens.WelcomeScreen
import io.github.citynanflower.deepseekchat.voice.DsHaptics
import io.github.citynanflower.deepseekchat.voice.VoiceCallPhase
import io.github.citynanflower.deepseekchat.voice.HapticPattern
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import io.github.citynanflower.deepseekchat.ui.i18n.tr

@Composable
fun DeepSeekApp(state: ChatUiState, vm: ChatViewModel) {
    val dark = when (state.settings.theme) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    // 官方字号体系：7 档密度表 + fontScale。跟随系统按系统字号映射档位（滑杆跳档）；
    // 关闭跟随时 VM 冻结当前档位 → 开关切换文字不跳变。图标用密度比（level 2 封顶）。
    val configuration = LocalConfiguration.current
    val level = if (state.settings.fontSizeFollowSystem) {
        SettingsStore.systemFontLevel(configuration.fontScale)
    } else {
        state.settings.fontSizeLevel
    }
    // 官方 cu4：max(xdpi,ydpi) > 460 视为高密度屏，密度表索引 +1。
    val displayMetrics = androidx.compose.ui.platform.LocalContext.current.resources.displayMetrics
    val highDensity = maxOf(displayMetrics.xdpi, displayMetrics.ydpi) > 460f
    val appContext = androidx.compose.ui.platform.LocalContext.current
    val updateState by vm.updateState.collectAsState()
    // 启动后延迟检查一次；回前台由生命周期回调触发（内部 24h 节流）
    LaunchedEffect(state.settings.onboarded) {
        if (state.settings.onboarded) {
            delay(5000)
            vm.autoCheckForUpdate()
        }
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) vm.onAppForeground()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.foundation.LocalIndication provides io.github.citynanflower.deepseekchat.ui.components.NoIndication,
    ) {
    // 语言：显式选择优先；跟随系统时读系统语言（英文系统 → 英文界面）。
    // 新增语言只需在 LanguageTables 注册，这里按 locale 解析语言代码。
    val lang = when (val locale = state.settings.locale) {
        "", "system" -> java.util.Locale.getDefault().language.ifBlank { "zh" }
        else -> locale.substringBefore('-')
    }
    val english = lang == "en"
    io.github.citynanflower.deepseekchat.ui.i18n.AppLanguage.current = lang
    androidx.compose.runtime.CompositionLocalProvider(
        io.github.citynanflower.deepseekchat.ui.i18n.LocalEnglish provides english,
    ) {
    DeepSeekTheme(
        darkTheme = dark,
        // 官方标准档即 17sp 正文，不做整体打折（正文行高取 V1=26sp，真机实测）。
        fontScale = SettingsStore.textScale(level, configuration.densityDpi, highDensity),
        iconScale = SettingsStore.iconScale(level, configuration.densityDpi, highDensity),
        hapticsEnabled = state.settings.haptics,
    ) {
        // 未成年人模式时段锁：20:00–6:00 全屏拦截（覆盖设置/帮助/通话等所有页面）
        var clock by remember { mutableStateOf(java.time.LocalTime.now()) }
        LaunchedEffect(Unit) {
            while (true) {
                clock = java.time.LocalTime.now()
                delay(30_000)
            }
        }
        val minorLocked = io.github.citynanflower.deepseekchat.chat.minorCurfewActive(
            state.settings.minorMode,
            clock,
        )
        LaunchedEffect(minorLocked) {
            if (minorLocked) {
                vm.closeVoiceCall()
                vm.stopReadAloud()
            }
        }
        Box(Modifier.fillMaxSize()) {
            AppContent(state, vm, dark)
            if (minorLocked) MinorCurfewLock()
            if (updateState.visible) {
                io.github.citynanflower.deepseekchat.ui.components.UpdateDialog(
                    state = updateState,
                    onDismiss = vm::dismissUpdate,
                    onSkip = vm::skipUpdateVersion,
                    onDownload = vm::downloadUpdate,
                    onRetry = vm::retryUpdate,
                    onBrowser = {
                        runCatching {
                            appContext.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(vm.updateBrowserUrl())),
                            )
                        }.onSuccess { vm.dismissUpdate() }
                    },
                    onOpenPermission = vm::downloadUpdate,
                )
            }
        }
    }
    }
    }
}

@Composable
private fun AppContent(state: ChatUiState, vm: ChatViewModel, dark: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalDeepSeekColors.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val configuration = LocalConfiguration.current
    val english = io.github.citynanflower.deepseekchat.ui.i18n.LocalEnglish.current
    // 官方 2.8.0 实测：抽屉开时主卡左缘 297dp（360dp 屏）→ 宽 = 屏宽 - 64dp
    // 官方 ChatDrawerHost：宽 = min(326dp, 屏宽dp × 0.8)
    val drawerWidth = minOf(326.dp, configuration.screenWidthDp.dp * 0.8f)
    // 顶部黑 toast（对齐 Web showToast：3s 自动消失，新的替换旧的）
    var toastMessage by remember { mutableStateOf<String?>(null) }
    // 自动朗读开关提示（官方「已开启/已关闭自动朗读」，检查更新同款居中黑弹窗，1.8s）
    var readAloudTip by remember { mutableStateOf<String?>(null) }
    // nonce 计时：连续切换开关时重新计时，不会提前消失
    var readAloudTipNonce by remember { mutableStateOf(0) }
    LaunchedEffect(readAloudTipNonce) {
        if (readAloudTip != null) {
            delay(1800)
            readAloudTip = null
        }
    }
    // 对话页的 saveable 状态（滚动位置、跟随状态）会在设置/帮助页移出组合后丢失；
    // 用 SaveableStateHolder 留存，返回时原位置恢复（§20.1）。
    val keepChatState = rememberSaveableStateHolder()
    var settingsOpen by remember { mutableStateOf(false) }
    var focusMessageId by remember { mutableStateOf<String?>(null) }
    var settingsInitialPage by remember { mutableStateOf(SettingsPage.Root) }
    var settingsJumpCurrentChat by remember { mutableStateOf(false) }
    var helpOpen by remember { mutableStateOf(false) }
    var drawerOpen by remember { mutableStateOf(false) }
    var mobileSearchOpen by remember { mutableStateOf(false) }
    // 从搜索结果进入会话：系统返回时回到刚才的搜索页（保留 query）
    var searchReturnPending by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<LocalSession?>(null) }
    var deleteTarget by remember { mutableStateOf<LocalSession?>(null) }
    var deleteManyTarget by remember { mutableStateOf<List<String>?>(null) }
    // 分享选择：分享态替换顶栏 + 预览/导出临时状态
    val shareController = remember { io.github.citynanflower.deepseekchat.ui.components.ShareSelectionController() }
    var sharePreviewFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var pendingShareMarkdown by remember { mutableStateOf<String?>(null) }
    var pendingShareAnchorId by remember { mutableStateOf<String?>(null) }
    var pendingShareMeta by remember { mutableStateOf<Triple<String?, String, Int>?>(null) }
    var exportTarget by remember { mutableStateOf<LocalSession?>(null) }
    var exportIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    // 语音：输入 / 通话 / 朗读
    val voiceInput by vm.voiceInput.collectAsState()
    val voiceCallState by vm.voiceCallState.collectAsState()
    val readAloudState by vm.readAloudState.collectAsState()
    var callScenarioSheet by remember { mutableStateOf(false) }
    var callSettingsSheet by remember { mutableStateOf(false) }

    // 麦克风权限：按住说话前请求；语音通话入口在授权前不进入
    var micGranted by remember {
        mutableStateOf(
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.RECORD_AUDIO,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }
    // 请求由语音通话入口发起时，授权成功直接进入通话（未授权则不进通话页）
    var pendingVoiceCall by remember { mutableStateOf(false) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        micGranted = granted
        if (granted) {
            if (pendingVoiceCall) {
                pendingVoiceCall = false
                vm.openVoiceCall()
            } else {
                // 首次授权后不自动开始录音：回到正常输入态，让用户重新按住说话
                vm.notify(tr("麦克风已授权，请再次按住说话"))
            }
        } else {
            pendingVoiceCall = false
            vm.notify(tr("无法使用麦克风，请在系统设置中允许访问"))
        }
    }
    val holdStart: () -> Boolean = {
        if (micGranted) {
            vm.startVoiceInput()
        } else {
            micPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
            false
        }
    }

    val exportAllLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let(vm::exportArchive) }
    val exportOneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val target = exportTarget
        if (uri != null && target != null) vm.exportSession(target.id, uri)
        exportTarget = null
    }
    // 多选批量导出（Web exportSessions 同款 zip）
    val exportManyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null && exportIds.isNotEmpty()) vm.exportSessions(exportIds, uri)
        exportIds = emptyList()
    }
    // 导入：先选文件，选完才弹确认（用户要求未选文件不出现确认导入）
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> pendingImportUri = uri }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) cameraUri?.let(vm::addAttachment)
        cameraUri = null
    }
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let(vm::addAttachment) }
    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(vm::addAttachment) }
    // 分享 Markdown：CreateDocument 后写入
    val shareMarkdownLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val text = pendingShareMarkdown
        val meta = pendingShareMeta
        pendingShareMarkdown = null
        pendingShareMeta = null
        if (uri != null && text != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(text) }
            }.onSuccess {
                meta?.let { (sessionId, title, count) ->
                    vm.recordShare(sessionId, title, "markdown", count, pendingShareAnchorId)
                }
                pendingShareAnchorId = null
            }.onFailure { vm.showNotice(tr("导出失败：%s").format(it.message)) }
        }
    }
    val handleShareSelected: (List<io.github.citynanflower.deepseekchat.ui.components.ShareGroup>, io.github.citynanflower.deepseekchat.ui.components.ShareAction) -> Unit =
        { groups, action ->
            if (groups.isEmpty()) {
                vm.showNotice(tr("没有选中可分享的对话"))
            } else {
                val shareTitle = state.active?.title?.ifBlank { null }
                    ?: io.github.citynanflower.deepseekchat.ui.i18n.tr("ChatBot 对话")
                when (action) {
                    io.github.citynanflower.deepseekchat.ui.components.ShareAction.Markdown -> {
                        pendingShareMarkdown = io.github.citynanflower.deepseekchat.ui.components.buildShareMarkdown(shareTitle, groups)
                        pendingShareMeta = Triple(state.active?.id, shareTitle, groups.size)
                        pendingShareAnchorId = groups.firstOrNull()?.id
                        shareMarkdownLauncher.launch(
                            io.github.citynanflower.deepseekchat.ui.components.ShareImage.shareBaseName(shareTitle) + ".md",
                        )
                    }
                    io.github.citynanflower.deepseekchat.ui.components.ShareAction.ImagePreview,
                    io.github.citynanflower.deepseekchat.ui.components.ShareAction.ImageShare,
                    -> scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        // Compose 渲染（与聊天页同一套 Markdown 排版：表格/代码块一致）
                        val files = io.github.citynanflower.deepseekchat.ui.components.ShareCardCompose
                            .render(context, shareTitle, groups)
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            if (files.isNullOrEmpty()) {
                                vm.showNotice(tr("生成分享图失败，请减少内容后重试"))
                            } else if (action == io.github.citynanflower.deepseekchat.ui.components.ShareAction.ImagePreview) {
                                vm.recordShare(state.active?.id, shareTitle, "image", groups.size, groups.firstOrNull()?.id)
                                sharePreviewFiles = files
                            } else {
                                vm.recordShare(state.active?.id, shareTitle, "image", groups.size, groups.firstOrNull()?.id)
                                runCatching {
                                    io.github.citynanflower.deepseekchat.ui.components.ShareImage.share(context, files, shareTitle)
                                }.onFailure { vm.showNotice(tr("没有可用的分享应用")) }
                            }
                        }
                    }
                }
            }
        }

    LaunchedEffect(state.notice) {
        state.notice?.let {
            toastMessage = it
            vm.consumeNotice()
        }
    }
    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3000)
            toastMessage = null
        }
    }
    BackHandler(enabled = drawerOpen) {
        drawerOpen = false
        mobileSearchOpen = false
        keyboard?.hide()
    }
    // 搜索进入的会话：返回时回到搜索页（保留结果），而不是退出应用/回首页
    BackHandler(
        enabled = searchReturnPending && !drawerOpen && !settingsOpen && !helpOpen &&
            !voiceInput.recording && voiceCallState.phase == VoiceCallPhase.Idle,
    ) {
        searchReturnPending = false
        drawerOpen = true
        mobileSearchOpen = true
    }
    LaunchedEffect(drawerOpen, mobileSearchOpen) {
        if (drawerOpen && !mobileSearchOpen) searchReturnPending = false
    }

    if (helpOpen && !settingsOpen) {
        BackHandler { helpOpen = false }
        HelpScreen(onClose = { helpOpen = false })
        return
    }
    // 首启 gating（官方登录三页同构）：无 Key → 登录/填 Key 页；填完未引导 → 一次性欢迎引导页
    // settingsOpen 时放行（首启点服务协议/隐私政策 → 内部协议页，返回回首启页）
    if (!state.settings.hasApiKey && !settingsOpen) {
        KeyGatePage(
            vm = vm,
            onHelp = { helpOpen = true },
            onAgreementUser = {
                settingsInitialPage = SettingsPage.AgreementUser
                settingsOpen = true
            },
            onAgreementPrivacy = {
                settingsInitialPage = SettingsPage.AgreementPrivacy
                settingsOpen = true
            },
        )
        return
    }
    // settingsOpen 时放行（首启协议页优先于一次性引导页）
    if (!state.settings.onboarded && !settingsOpen) {
        OnboardingPage(onStart = { vm.setOnboarded(true) })
        return
    }
    if (settingsOpen) {
        // 系统返回键退出设置 = 与顶栏返回同路径：连带关闭侧边栏，不残留抽屉态
        BackHandler {
            settingsOpen = false
            drawerOpen = false
            mobileSearchOpen = false
        }
        Box(Modifier.fillMaxSize()) {
        SettingsScreen(
            state = state,
            vm = vm,
            onClose = {
                settingsOpen = false
                // 与 Web 一致：返回直接落到对话页，不残留抽屉
                drawerOpen = false
                mobileSearchOpen = false
            },
            onExport = { exportAllLauncher.launch("deepseek_chatbot_${timestamp()}.zip") },
            onImport = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
            pendingImportName = pendingImportUri?.lastPathSegment,
            onConfirmImport = {
                pendingImportUri?.let(vm::importArchive)
                pendingImportUri = null
            },
            onCancelImport = { pendingImportUri = null },
            onHelp = { helpOpen = true },
            onOpenSession = { id, anchor ->
                settingsOpen = false
                drawerOpen = false
                mobileSearchOpen = false
                focusMessageId = anchor
                vm.openSession(id)
            },
            initialPage = settingsInitialPage,
            jumpToCurrentChat = settingsJumpCurrentChat,
        )
        if (helpOpen) {
            BackHandler { helpOpen = false }
            HelpScreen(onClose = { helpOpen = false })
        }
        // 设置页内也显示顶部 toast（导入成功/删除对话等反馈不能等到回首页）
        DsToast(message = toastMessage)
        }
        return
    }

    // 语音通话全屏层：盖在主界面之上（对齐 Web App.tsx 的 VoiceCallOverlay）
    if (voiceCallState.open) {
        val callSession = state.active?.takeIf { it.id == voiceCallState.sessionId }
        val sessionTitle = state.sessions
            .firstOrNull { it.id == voiceCallState.sessionId }?.title.orEmpty()
        // 转录列表流式刷新：key 用「最后一条回答的文本长度」——只用 messages.size 的话，
        // 轮内长度不变，正在生成的回答要等下一轮消息（size 变化）才会出现
        val streamTextLen = callSession?.messages?.lastOrNull()?.blocks?.sumOf { block ->
            (block["text"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.length ?: 0
        } ?: 0
        val turns = remember(callSession?.messages?.size, streamTextLen, voiceCallState.startIndex) {
            val streamingNow = state.streaming
            callSession?.visibleMessages()
                ?.drop(voiceCallState.startIndex)
                ?.mapNotNull { message ->
                    if (message.role == "user") {
                        if (message.content.isBlank()) null else VoiceTranscriptTurn(true, message.content)
                    } else {
                        val text = io.github.citynanflower.deepseekchat.chat.getReplyText(message.blocks)
                        if (text.isBlank()) null else VoiceTranscriptTurn(false, text, streamingNow && message.status == "streaming")
                    }
                }
                .orEmpty()
        }
        val searchAvailable = (callSession?.modeId ?: io.github.citynanflower.deepseekchat.chat.ModeId.Chat.wire) == "chat"
        BackHandler { vm.closeVoiceCall() }
        Box(Modifier.fillMaxSize()) {
            // 通话层也渲染顶部 toast：麦克风启动失败等反馈在通话页内可见（主界面的 DsToast 位于 return 之后）
            DsToast(message = toastMessage)
            VoiceCallScreen(
                state = voiceCallState,
                sessionTitle = sessionTitle,
                light = !dark,
                transcriptTurns = turns,
                onClose = { vm.closeVoiceCall() },
                onToggleMic = { vm.toggleVoiceCallMic() },
                onToggleTextMode = { vm.toggleVoiceCallTextMode() },
                onScenarioOpen = { callScenarioSheet = true },
                onSettingsOpen = { callSettingsSheet = true },
            )
            if (callScenarioSheet) {
                VoiceCallSheetBackdrop(onDismiss = { callScenarioSheet = false }) {
                    VoiceScenarioSheet(
                        colors = VoiceCallColors.of(!dark),
                        selected = voiceCallState.scenario,
                        onSelect = {
                            vm.setVoiceCallScenario(it)
                            vm.notify(tr("已切换到「%s」").format(it.label))
                            callScenarioSheet = false
                        },
                    )
                }
            }
            if (callSettingsSheet) {
                VoiceCallSheetBackdrop(onDismiss = { callSettingsSheet = false }) {
                    VoiceSettingsSheet(
                        colors = VoiceCallColors.of(!dark),
                        voice = voiceCallState.voice,
                        searchEnabled = voiceCallState.searchEnabled,
                        searchAvailable = searchAvailable,
                        onVoiceChange = { vm.setVoiceCallVoice(it) },
                        onSearchChange = { vm.setVoiceCallSearch(it) },
                    )
                }
            }
        }
        return
    }

    val allSessions = remember(state.sessions, state.active) {
        vm.allSessions().map { session ->
            if (session.id == state.active?.id) state.active ?: session else session
        }
    }
    val active = state.active
    // Web 过渡口径：0.28s ease（cubic-bezier(0.25, 0.1, 0.25, 1)）
    val ease280 = androidx.compose.animation.core.CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
    val drawerProgress = remember { Animatable(if (drawerOpen) 1f else 0f) }
    var swipeDragging by remember { mutableStateOf(false) }
    // 选择文本模式：手柄拖动优先，临时禁用根横滑（否则拖手柄会拉出侧栏）
    var textSelecting by remember { mutableStateOf(false) }
    // 输入区（composer 含展开面板）边界：起点落在其中的横滑不唤出抽屉（官方语义：TextField 优先消费）
    var composerBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var rootOrigin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    LaunchedEffect(drawerOpen) {
        drawerProgress.animateTo(if (drawerOpen) 1f else 0f, tween(280, easing = ease280))
    }
    // 搜索展开全屏：卡片被完全顶出屏幕；收起时按原过渡顶回来
    val searchProgress = remember { Animatable(if (mobileSearchOpen) 1f else 0f) }
    LaunchedEffect(mobileSearchOpen) {
        searchProgress.animateTo(if (mobileSearchOpen) 1f else 0f, tween(280, easing = ease280))
        // 关闭搜索时清焦点：残留焦点挂在已移出屏幕的搜索框上，会让部分输入法
        // 不再重新绑定输入连接（表现为输入框点不动，进一次设置页才恢复）
        if (!mobileSearchOpen) {
            keyboard?.hide()
            focusManager.clearFocus()
        }
    }
    val density = LocalDensity.current
    // 键盘与输入卡之间留出呼吸空隙（空隙处为页面底色，不透出对话文字）
    val imeVisible = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(density) > 0
    val pushPx = with(density) { drawerWidth.toPx() }
    val screenPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val overlayColor = if (dark) Color.Black else Color.White
    val overlayAlpha = (if (dark) 0.45f else 0.5f) * drawerProgress.value
    val animatedDrawerWidth by animateDpAsState(
        targetValue = if (mobileSearchOpen) configuration.screenWidthDp.dp else drawerWidth,
        animationSpec = tween(280, easing = ease280),
        label = "drawer-width",
    )
    val animatedDrawerPx = with(density) { animatedDrawerWidth.toPx() }
    val closeDrawer: () -> Unit = {
        drawerOpen = false
        mobileSearchOpen = false
        keyboard?.hide()
        focusManager.clearFocus()
        Unit
    }
    // 对话页整体放进 SaveableStateHolder：设置/帮助页打开时这里被移出组合，
    // 返回后 LazyListState 与跟随状态由 rememberSaveable 恢复（§20.1 返回定位）。
    keepChatState.SaveableStateProvider("chat") {
        Box(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { rootOrigin = it.positionInRoot() }
                // Web useSiderSwipe 同款全屏单指横滑：右滑拉出边栏 / 左滑收起，跟手拖动；
                // Initial pass 先于子滚动容器观察，横向意图成立才 consume（纵向滚动不受影响）
                .pointerInput(Unit) {
                    val slopPx = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (textSelecting) {
                            return@awaitEachGesture
                        }
                        // 输入区内的横滑不接管（左右滑动输入框不展开侧边栏）
                        val bounds = composerBounds
                        if (bounds != null && bounds.contains(rootOrigin + down.position)) {
                            return@awaitEachGesture
                        }
                        val downX = down.position.x
                        val startOpen = drawerProgress.value > 0.5f
                        var totalX = 0f
                        var totalY = 0f
                        var dragging = false
                        // 同步累计进度：snapTo 走协程有延迟，快滑松手时读 Animatable 会拿到旧值
                        var progress = drawerProgress.value
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) {
                                if (dragging) {
                                    progress = (
                                        ((if (startOpen) pushPx else 0f) + (change.position.x - downX)) / pushPx
                                        ).coerceIn(0f, 1f)
                                    // 灵敏落定：关态滑过 22% 即开、开态回滑过 22% 即关
                                    val target = if (startOpen) {
                                        if (progress > 0.78f) 1f else 0f
                                    } else {
                                        if (progress > 0.22f) 1f else 0f
                                    }
                                    swipeDragging = false
                                    drawerOpen = target == 1f
                                    scope.launch {
                                        drawerProgress.animateTo(target, tween(280, easing = ease280))
                                    }
                                }
                                break
                            }
                            if (change.isConsumed) {
                                // 遮罩插入命中路径会发 cancel：同样按最终指位落定，不能读旧 drawerOpen
                                if (dragging) {
                                    progress = (
                                        ((if (startOpen) pushPx else 0f) + (change.position.x - downX)) / pushPx
                                        ).coerceIn(0f, 1f)
                                    val target = if (startOpen) {
                                        if (progress > 0.78f) 1f else 0f
                                    } else {
                                        if (progress > 0.22f) 1f else 0f
                                    }
                                    swipeDragging = false
                                    drawerOpen = target == 1f
                                    scope.launch {
                                        drawerProgress.animateTo(target, tween(280, easing = ease280))
                                    }
                                }
                                break
                            }
                            val dx = change.positionChange().x
                            val dy = change.positionChange().y
                            totalX += dx
                            totalY += dy
                            if (!dragging) {
                                if (kotlin.math.abs(totalY) > slopPx && kotlin.math.abs(totalY) > kotlin.math.abs(totalX)) {
                                    break
                                }
                                // 横向意图判定放宽（1.5→1.15），轻扫即可唤出
                                val horiz = kotlin.math.abs(totalX) > slopPx * 0.9f &&
                                    kotlin.math.abs(totalX) > kotlin.math.abs(totalY) * 1.15f
                                if (horiz) {
                                    // 关态只认右滑、开态只认左滑（Web 方向语义）
                                    if (if (startOpen) totalX < 0 else totalX > 0) {
                                        dragging = true
                                        swipeDragging = true
                                    } else break
                                }
                            }
                            if (dragging) {
                                change.consume()
                                // 绝对坐标换算：consume 后 positionChange 增量会丢，跟手用指位移
                                progress = (
                                    (if (startOpen) pushPx else 0f) + (change.position.x - downX)
                                    ) / pushPx
                                progress = progress.coerceIn(0f, 1f)
                                val p = progress
                                scope.launch { drawerProgress.snapTo(p) }
                            }
                        }
                    }
                }
        ) {
            // 抽屉背景层：铺满整个界面（下下层），内容列宽 = 抽屉宽（搜索时全屏）
            Box(
                Modifier
                    .fillMaxSize()
                    .background(colors.sidebar)
            ) {
                Box(
                    Modifier
                        .width(animatedDrawerWidth)
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = -animatedDrawerPx * (1f - drawerProgress.value)
                        }
                ) {
                    DrawerContent(
                        state = state,
                        allSessions = allSessions,
                        searchOpen = mobileSearchOpen,
                        onSearchOpenChange = { mobileSearchOpen = it },
                        onOpen = { id ->
                            vm.openSession(id)
                            closeDrawer()
                        },
                        onOpenHit = { sessionId, messageId ->
                            vm.openSession(sessionId)
                            focusMessageId = messageId
                            searchReturnPending = true
                            closeDrawer()
                        },
                        onRename = { renameTarget = it },
                        onPin = { vm.togglePinned(it.id) },
                        onDelete = { deleteTarget = it },
                        onExport = {
                            exportTarget = it
                            exportOneLauncher.launch("deepseek_chatbot_${it.id.take(8)}.zip")
                        },
                        onExportMany = { ids ->
                            exportIds = ids
                            exportManyLauncher.launch("deepseek_chatbot_${timestamp()}.zip")
                        },
                        onDeleteMany = { ids -> deleteManyTarget = ids },
                        onUserClick = {
                            mobileSearchOpen = false
                            settingsInitialPage = SettingsPage.Root
                            settingsJumpCurrentChat = false
                            settingsOpen = true
                        },
                        drawerOpen = drawerOpen,
                    )
                }
            }
            // 主页卡片：覆盖在抽屉背景之上（右移 + 缩小 + 圆角 + 阴影 + 白色遮罩）
            // 左缘滑动手势唤起边栏：只有起点落在屏幕左缘 30dp 内才接管横向拖动，
            // 其余区域不消费事件，保证输入框/列表等子级交互不受影响
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX =
                            pushPx * drawerProgress.value + screenPx * searchProgress.value
                        scaleX = 1f - 0.05f * drawerProgress.value
                        scaleY = 1f - 0.05f * drawerProgress.value
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        clip = drawerProgress.value > 0.001f
                        shape = RoundedCornerShape((36f * drawerProgress.value).dp)
                        shadowElevation = with(density) { (40.dp * drawerProgress.value).toPx() }
                    }
            ) {
            Scaffold(
                containerColor = colors.background,
                topBar = {
                    if (active != null && shareController.selecting) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .height(52.dp),
                        ) {
                            Text(
                                tr("已选择 %s 组对话").format(shareController.selected.size),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textPrimary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.align(Alignment.Center),
                            )
                            Row(
                                Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                // 左上：勾选圈 + 全选（点击整组切换，勾选圈同步全选态）
                                Row(
                                    Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { shareController.toggleAll() },
                                        )
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        Modifier
                                            .size(20.dp)
                                            .clip(androidx.compose.foundation.shape.CircleShape)
                                            .background(
                                                if (shareController.allSelected) colors.brand else androidx.compose.ui.graphics.Color.Transparent,
                                            )
                                            .border(
                                                1.5.dp,
                                                if (shareController.allSelected) colors.brand else colors.textTertiary,
                                                androidx.compose.foundation.shape.CircleShape,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (shareController.allSelected) {
                                            Icon(
                                                painter = DsIcons.check,
                                                contentDescription = null,
                                                tint = androidx.compose.ui.graphics.Color.White,
                                                modifier = Modifier.size(12.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        io.github.citynanflower.deepseekchat.ui.i18n.tr("全选"),
                                        fontSize = 14.sp,
                                        color = colors.textPrimary,
                                    )
                                }
                                // 右上：取消
                                Text(
                                    io.github.citynanflower.deepseekchat.ui.i18n.tr("取消"),
                                    fontSize = 14.sp,
                                    color = colors.brand,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { shareController.exit() },
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    } else {
                    DSTopBar(
                        title = if (active == null) "" else active.title.ifBlank { io.github.citynanflower.deepseekchat.ui.i18n.tr("新对话") },
                        onMenu = {
                            keyboard?.hide()
                            drawerOpen = true
                        },
                        actions = {
                            // 自动朗读开关（对齐 Web MobileHeader：关闭时斜线划入、声波淡出）
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        if (readAloudState.messageId != null) {
                                            // 播放中点击 = 仅停止本次朗读，保持自动朗读开关状态
                                            vm.stopReadAloud()
                                        } else {
                                            val on = !state.settings.autoReadAloud
                                            vm.setAutoReadAloud(on)
                                            readAloudTip = if (on) tr("已开启自动朗读") else tr("已关闭自动朗读")
                                            readAloudTipNonce++
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                ReadAloudIcon(
                                    muted = !state.settings.autoReadAloud && readAloudState.messageId == null,
                                    tint = if (readAloudState.messageId != null) io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors.current.brand else null,
                                    playing = readAloudState.messageId != null,
                                    iconSize = 20.dp,
                                )
                            }
                            // 语音通话（App 独占入口，与 Web 移动顶栏同位）；未成年人模式隐藏；未授权麦克风不进入
                            if (!state.settings.minorMode) {
                                DSIconButton(
                                    icon = DsIcons.offPhone,
                                    contentDescription = tr("语音通话"),
                                    onClick = {
                                        if (micGranted) {
                                            vm.openVoiceCall()
                                        } else {
                                            pendingVoiceCall = true
                                            micPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    size = 40.dp,
                                    iconSize = 20.dp,
                                    tint = colors.textPrimary,
                                )
                            }
                            DSIconButton(
                                icon = DsIcons.offNewChat,
                                contentDescription = tr("发起新会话"),
                                onClick = { vm.newChat() },
                                size = 40.dp,
                                iconSize = 22.dp,
                                tint = colors.textPrimary,
                            )
                        },
                    )
                    }
                },
            ) { padding ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .imePadding()
                        .padding(bottom = if (imeVisible) 8.dp else 0.dp)
                ) {
                    if (active == null) {
                        WelcomeScreen(
                            state = state,
                            vm = vm,
                            placeholder = placeholder(state, english),
                            voiceRecording = voiceInput.recording,
                            voiceArmed = voiceInput.armed,
                            onInput = vm::setInput,
                            onSend = vm::send,
                            onStop = vm::stop,
                            onAttach = {},
                            onCamera = {
                                val uri = createCameraUri(context)
                                cameraUri = uri
                                cameraLauncher.launch(uri)
                            },
                            onGallery = { galleryLauncher.launch("image/*") },
                            onFiles = { fileLauncher.launch(arrayOf("*/*")) },
                            onVoiceHoldStart = holdStart,
                            onVoiceHoldMove = vm::setVoiceArmed,
                            onVoiceHoldEnd = { cancelled, holdMs ->
                                when {
                                    cancelled -> {
                                        DsHaptics.perform(context, HapticPattern.Warning, state.settings.haptics)
                                        vm.stopVoiceInput(cancelled = true)
                                    }
                                    holdMs < 300 -> vm.holdTooShort()
                                    else -> vm.stopVoiceInput(cancelled = false)
                                }
                            },
                            onVoiceHoldCancel = { vm.stopVoiceInput(cancelled = true) },
                            onRetryAttachment = vm::retryAttachment,
                            onRemoveAttachment = vm::removeAttachment,
                            onThinking = vm::setThinking,
                            onSearch = vm::setSearch,
                            onMode = vm::setWelcomeMode,
                            onCreateTier = vm::setWelcomeCreateTier,
                            onSelectPreset = { vm.setWelcomePreset(it) },
                            onSelectGenre = { vm.setWelcomeGenre(it.id) },
                            onTemperature = vm::setWelcomeTemperature,
                            drawerOpen = drawerOpen,
                            onComposerBounds = { composerBounds = it },
                        )
                    } else {
                        ChatScreen(
                            state = state,
                            vm = vm,
                            session = active,
                            onTextSelectingChanged = { textSelecting = it },
                            placeholder = placeholder(state, english),
                            voiceRecording = voiceInput.recording,
                            voiceArmed = voiceInput.armed,
                            onInput = vm::setInput,
                            onSend = vm::send,
                            onStop = vm::stop,
                            onAttach = {},
                            onCamera = {
                                val uri = createCameraUri(context)
                                cameraUri = uri
                                cameraLauncher.launch(uri)
                            },
                            onGallery = { galleryLauncher.launch("image/*") },
                            onToast = { toastMessage = it },
                            onFiles = { fileLauncher.launch(arrayOf("*/*")) },
                            onVoiceHoldStart = holdStart,
                            onVoiceHoldMove = vm::setVoiceArmed,
                            onVoiceHoldEnd = { cancelled, holdMs ->
                                when {
                                    cancelled -> {
                                        DsHaptics.perform(context, HapticPattern.Warning, state.settings.haptics)
                                        vm.stopVoiceInput(cancelled = true)
                                    }
                                    holdMs < 300 -> vm.holdTooShort()
                                    else -> vm.stopVoiceInput(cancelled = false)
                                }
                            },
                            onVoiceHoldCancel = { vm.stopVoiceInput(cancelled = true) },
                            onRetryAttachment = vm::retryAttachment,
                            onRemoveAttachment = vm::removeAttachment,
                            onThinking = vm::setThinking,
                            onSearch = vm::setSearch,
                            onCreateTier = vm::setSessionCreateTier,
                            onSelectPreset = { vm.setSessionPreset(it) },
                            onSelectGenre = { vm.setSessionGenre(it.id) },
                            onTemperature = vm::setSessionTemperature,
                            onContext = {
                                settingsInitialPage = SettingsPage.Context
                                settingsJumpCurrentChat = true
                                settingsOpen = true
                            },
                            onRegenerate = vm::regenerate,
                            onContinue = vm::continueReply,
                            onSwitchVersion = vm::switchVersion,
                            onReadAloud = { messageId, text -> vm.toggleReadAloud(messageId, text) },
                            readAloudMessageId = readAloudState.messageId,
                            readAloudPlaying = readAloudState.playing,
                            // 单条分享由 ChatScreen 内部直接进入选择模式并预选该组
                            onShare = { },
                            shareController = shareController,
                            onShareSelected = handleShareSelected,
                            onCitation = {},
                            drawerOpen = drawerOpen,
                            onComposerBounds = { composerBounds = it },
                            focusMessageId = focusMessageId,
                            onFocusConsumed = { focusMessageId = null },
                        )
                    }
                }
            }
                if (drawerProgress.value > 0f && !swipeDragging) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(overlayColor.copy(alpha = overlayAlpha))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = closeDrawer,
                            )
                    )
                }
                // 按住说话录音遮罩：盖在主卡片之上（对齐 Web HoldOverlay z-index 950）
                if (voiceInput.recording) {
                    HoldOverlay(
                        armed = voiceInput.armed,
                        dark = dark,
                        getSpectrum = vm::voiceSpectrumLevels,
                        modifier = Modifier.fillMaxSize(),
                        // 输入区上沿以下盖住统计卡/输入卡，以上正文照常透出
                        coverTopRootPx = composerBounds?.top,
                    )
                }
            }
            // 顶部黑 toast（对齐 Web Toast：z 最高、pointer 事件穿透由 AnimatedVisibility 内容控制）
            DsToast(message = toastMessage)
            // 自动朗读开关居中提示（检查更新同款）
            DsCenterTip(readAloudTip)
            // 左缘手势排除区：只负责让系统手势导航不把左缘事件抢成 BACK；
            // 滑动识别统一由根容器全屏横滑检测器处理（Web useSiderSwipe 同款）。
            // 高度 200dp = 系统手势排除上限，全高会被系统整组拒绝并吞掉汉堡键
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .height(200.dp)
                    .width(48.dp)
                    .systemGestureExclusion()
            )
        }
    }

    renameTarget?.let { target ->
        var value by remember(target.id) { mutableStateOf(target.title) }
        DSDialog(
            title = io.github.citynanflower.deepseekchat.ui.i18n.tr("重命名对话"),
            onDismiss = { renameTarget = null },
            content = {
                BasicTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.brand),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.codeBackground)
                        .padding(12.dp),
                )
            },
            footer = {
                DsButton(io.github.citynanflower.deepseekchat.ui.i18n.tr("取消"), style = DsButtonStyle.Outlined, onClick = { renameTarget = null })
                DsButton(io.github.citynanflower.deepseekchat.ui.i18n.tr("保存"), onClick = {
                    vm.renameSession(target.id, value)
                    renameTarget = null
                })
            },
        )
    }
    deleteTarget?.let { target ->
        DSDialog(
            title = io.github.citynanflower.deepseekchat.ui.i18n.tr("永久删除对话"),
            onDismiss = { deleteTarget = null },
            content = {
                Text(
                    tr("删除后，该对话及其中上传的文件将不可恢复。确认删除吗？"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            },
            footer = {
                DsButton(io.github.citynanflower.deepseekchat.ui.i18n.tr("取消"), style = DsButtonStyle.Outlined, onClick = { deleteTarget = null })
                DsButton(io.github.citynanflower.deepseekchat.ui.i18n.tr("删除"), style = DsButtonStyle.Danger, onClick = {
                    vm.deleteSession(target.id)
                    deleteTarget = null
                })
            },
        )
    }
    deleteManyTarget?.let { ids ->
        DSDialog(
            title = io.github.citynanflower.deepseekchat.ui.i18n.tr("永久删除对话"),
            onDismiss = { deleteManyTarget = null },
            content = {
                Text(
                    tr("删除后，所选 %s 个对话及其中上传的文件将不可恢复。确认删除吗？").format(ids.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            },
            footer = {
                DsButton(io.github.citynanflower.deepseekchat.ui.i18n.tr("取消"), style = DsButtonStyle.Outlined, onClick = { deleteManyTarget = null })
                DsButton(io.github.citynanflower.deepseekchat.ui.i18n.tr("删除"), style = DsButtonStyle.Danger, onClick = {
                    ids.forEach { vm.deleteSession(it) }
                    deleteManyTarget = null
                })
            },
        )
    }

    if (sharePreviewFiles.isNotEmpty()) {
        ShareImagePreviewDialog(
            files = sharePreviewFiles,
            onShare = {
                val files = sharePreviewFiles
                sharePreviewFiles = emptyList()
                runCatching {
                    io.github.citynanflower.deepseekchat.ui.components.ShareImage.share(
                        context,
                        files,
                        state.active?.title?.ifBlank { null }
                            ?: io.github.citynanflower.deepseekchat.ui.i18n.tr("ChatBot 对话"),
                    )
                }.onFailure { vm.showNotice(tr("没有可用的分享应用")) }
            },
            onDismiss = { sharePreviewFiles = emptyList() },
        )
    }
}

/** 分享长图预览：纵向滚动所有分页，底部「保存图片 / 分享图片」两个动作。 */
@Composable
private fun ShareImagePreviewDialog(
    files: List<File>,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val context = LocalContext.current
    var savedHint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(savedHint) {
        if (savedHint != null) {
            delay(1800)
            savedHint = null
        }
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(Modifier.fillMaxSize().background(Color(0xF2000000))) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(top = 48.dp, bottom = 96.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                androidx.compose.foundation.lazy.LazyColumn(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                ) {
                    items(files.size) { index ->
                        coil3.compose.AsyncImage(
                            model = files[index],
                            contentDescription = io.github.citynanflower.deepseekchat.ui.i18n.tr("第 %d 页").format(index + 1),
                            contentScale = androidx.compose.ui.layout.ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
                        )
                    }
                }
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 44.dp, end = 16.dp)
                    .size(34.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color(0x73000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(DsIcons.close, contentDescription = tr("关闭"), tint = Color.White, modifier = Modifier.size(16.dp))
            }
            savedHint?.let { hint ->
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 88.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                        .background(Color(0xCC000000))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(hint, color = Color.White, fontSize = 13.sp)
                }
            }
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                        .background(Color(0x33FFFFFF))
                        .border(
                            1.dp,
                            Color(0x66FFFFFF),
                            androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                        )
                        .clickable {
                            val saved = io.github.citynanflower.deepseekchat.ui.components.ShareImage
                                .saveToGallery(context, files)
                            savedHint = if (saved > 0) {
                                io.github.citynanflower.deepseekchat.ui.i18n.tr("已保存到相册")
                            } else {
                                io.github.citynanflower.deepseekchat.ui.i18n.tr("保存图片失败")
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        io.github.citynanflower.deepseekchat.ui.i18n.tr("保存图片"),
                        color = Color.White,
                        fontSize = 16.sp,
                    )
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                        .background(colors.brand)
                        .clickable(onClick = onShare),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        io.github.citynanflower.deepseekchat.ui.i18n.tr("分享图片"),
                        color = Color.White,
                        fontSize = 16.sp,
                    )
                }
            }
        }
    }
}

private fun createCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun timestamp(): String =
    SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())

private fun placeholder(state: ChatUiState, english: Boolean = false): String {
    val tips = if (english) {
        listOf(
            "Message DeepSeek",
            "What else is on your mind?",
            "Try asking from another angle…",
            "Write it down and let's refine it",
            "Ask a follow-up or start a new topic",
            "Continue whenever you're ready",
        )
    } else {
        listOf(
            tr("给 DeepSeek 发送消息"),
            tr("还有什么想聊的？"),
            tr("换个角度问问看…"),
            tr("把想法写下来，我们一起完善"),
            tr("继续追问，或开启新话题"),
            tr("准备好就继续吧"),
        )
    }
    val rounds = state.active?.messages?.count { it.role == "user" } ?: 0
    return if (rounds == 0) tips[0] else tips[(rounds % (tips.size - 1)) + 1]
}

/** 未成年人模式时段锁：全屏说明页（20:00–6:00），无可用操作。 */
@androidx.compose.runtime.Composable
private fun MinorCurfewLock() {
    val colors = LocalDeepSeekColors.current
    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(horizontal = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            io.github.citynanflower.deepseekchat.ui.components.WhaleMark(size = 56.dp, still = true)
            Spacer(Modifier.height(24.dp))
            Text(
                io.github.citynanflower.deepseekchat.ui.i18n.tr("未成年人模式已开启"),
                fontSize = 22.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                io.github.citynanflower.deepseekchat.ui.i18n.tr("每日 20:00 – 次日 6:00 暂停使用，6:00 后可继续。"),
                fontSize = 15.sp,
                lineHeight = 24.sp,
                color = colors.textSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                io.github.citynanflower.deepseekchat.ui.i18n.tr("如需调整，请在可使用时进入「设置 → 账号 → 未成年人模式」重新验证出生年月。"),
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = colors.textTertiary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

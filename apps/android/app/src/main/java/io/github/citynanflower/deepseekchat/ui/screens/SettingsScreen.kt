@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.citynanflower.deepseekchat.ui.screens

import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import io.github.citynanflower.deepseekchat.ui.components.Text
import io.github.citynanflower.deepseekchat.ui.components.formatTokens
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.citynanflower.deepseekchat.R
import io.github.citynanflower.deepseekchat.chat.CreateTier
import io.github.citynanflower.deepseekchat.chat.GENRES
import io.github.citynanflower.deepseekchat.chat.ModeId
import io.github.citynanflower.deepseekchat.chat.resolveSessionProfile
import io.github.citynanflower.deepseekchat.context.BUDGET_CUSTOM
import io.github.citynanflower.deepseekchat.context.BUDGET_FOLLOW
import io.github.citynanflower.deepseekchat.context.ContextBudgetId
import io.github.citynanflower.deepseekchat.context.budgetFollowsMode
import io.github.citynanflower.deepseekchat.context.resolveContextBudget
import io.github.citynanflower.deepseekchat.context.analyzeSessionContext
import io.github.citynanflower.deepseekchat.context.limitsFor
import io.github.citynanflower.deepseekchat.data.CacheCategory
import io.github.citynanflower.deepseekchat.data.CacheSnapshot
import io.github.citynanflower.deepseekchat.data.LocationData
import io.github.citynanflower.deepseekchat.local.visibleMessages
import io.github.citynanflower.deepseekchat.local.LocalPreset
import io.github.citynanflower.deepseekchat.ui.ChatUiState
import io.github.citynanflower.deepseekchat.ui.SessionSummary
import io.github.citynanflower.deepseekchat.ui.ChatViewModel
import io.github.citynanflower.deepseekchat.ui.DsTokens
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import io.github.citynanflower.deepseekchat.ui.LocalIconScale
import io.github.citynanflower.deepseekchat.ui.components.DSAvatar
import io.github.citynanflower.deepseekchat.ui.components.DSDialog
import io.github.citynanflower.deepseekchat.ui.components.DsButton
import io.github.citynanflower.deepseekchat.ui.components.DsButtonStyle
import io.github.citynanflower.deepseekchat.ui.components.DsScaleSlider
import io.github.citynanflower.deepseekchat.ui.components.DSCard
import io.github.citynanflower.deepseekchat.ui.components.DSDivider
import io.github.citynanflower.deepseekchat.ui.components.DSIconButton
import io.github.citynanflower.deepseekchat.ui.components.DSRow
import io.github.citynanflower.deepseekchat.ui.components.DSSectionLabel
import io.github.citynanflower.deepseekchat.ui.components.DSSwitch
import io.github.citynanflower.deepseekchat.ui.components.DsCaptionTextStyle
import io.github.citynanflower.deepseekchat.ui.components.DsCenterTip
import io.github.citynanflower.deepseekchat.ui.components.DsRowTextStyle
import io.github.citynanflower.deepseekchat.ui.components.DsActionMenu
import io.github.citynanflower.deepseekchat.ui.components.DsActionMenuItem
import io.github.citynanflower.deepseekchat.ui.components.DsMenu
import io.github.citynanflower.deepseekchat.ui.components.DsMenuItem
import io.github.citynanflower.deepseekchat.ui.components.DsIcons
import io.github.citynanflower.deepseekchat.ui.components.DsMiniSlider
import io.github.citynanflower.deepseekchat.ui.components.SoftChip
import io.github.citynanflower.deepseekchat.ui.components.blockParentScroll
import io.github.citynanflower.deepseekchat.ui.components.longPressRow
import io.github.citynanflower.deepseekchat.ui.components.UsageCostCard
import io.github.citynanflower.deepseekchat.ui.components.CumulativeCostCard
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/** 设置子页；父级返回关系与 Web mobileParents 一致 */
enum class SettingsPage(val title: String, val parent: SettingsPage?) {
    Root("设置", null),
    Account("账号管理", null),
    Data("数据管理", null),
    Storage("存储与缓存", Data),
    FontSize("字体大小", null),
    Personalize("个性化", null),
    Presets("预设管理", Personalize),
    Context("上下文与记忆", null),
    Agreement("服务协议", null),
    AgreementUser("用户协议", Agreement),
    AgreementPrivacy("隐私政策", Agreement),
    AgreementShare("第三方信息共享清单", Agreement),
    AgreementCollect("个人信息收集清单", Agreement),
    AgreementPerms("应用权限", Agreement),
    Minor("未成年人模式", Account),
    Shared("我分享过的对话", Data),
}

// 版本号唯一来源：gradle/libs.versions.toml 的 appVersionName / appVersionCode
private val APP_VERSION = io.github.citynanflower.deepseekchat.BuildConfig.VERSION_NAME
private val APP_VERSION_CODE = io.github.citynanflower.deepseekchat.BuildConfig.VERSION_CODE

@Composable
fun SettingsScreen(
    state: ChatUiState,
    vm: ChatViewModel,
    onClose: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    pendingImportName: String? = null,
    onConfirmImport: () -> Unit = {},
    onCancelImport: () -> Unit = {},
    onHelp: () -> Unit,
    onOpenSession: (String, String?) -> Unit = { _, _ -> },
    initialPage: SettingsPage = SettingsPage.Root,
    /** 从输入框下方用量卡进入：自动滚到「当前对话」 */
    jumpToCurrentChat: Boolean = false,
) {
    var page by remember { mutableStateOf(initialPage) }
    // 居中黑底白字小弹窗（未成年模式/检查更新结果），1.8s 自动消失
    var blackTip by remember { mutableStateOf<String?>(null) }
    // 用 nonce 计时：同一文案连续触发（如重复点确认）也能重新计时，不会提前消失
    var blackTipNonce by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val showTip: (String) -> Unit = { text -> blackTip = text; blackTipNonce++ }
    LaunchedEffect(blackTipNonce) {
        if (blackTip != null) {
            kotlinx.coroutines.delay(1800)
            blackTip = null
        }
    }
    // 检查更新：状态与弹窗由 UpdateManager 统一管理（启动/回前台/设置页共用）
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current

    // 返回导航：子页回父页，根页关闭设置（系统返回键与顶栏返回键同路径）
    val navigateBack: () -> Unit = {
        if (page == SettingsPage.Root) onClose()
        else if (!state.settings.hasApiKey && page.parent == SettingsPage.Agreement) onClose()
        else page = page.parent ?: SettingsPage.Root
    }
    // 子页拦截系统返回键回父页；根页放行给宿主（宿主负责连带关闭侧边栏）
    androidx.activity.compose.BackHandler(enabled = page != SettingsPage.Root) { navigateBack() }

    val checkUpdate: () -> Unit = { vm.checkForUpdate(manual = true) }

    val isDarkRoot = io.github.citynanflower.deepseekchat.ui.LocalIsDark.current
    // 用户协议 / 隐私政策：右上角「在浏览器中打开」跳官方全文
    val legalUrl = when (page) {
        SettingsPage.AgreementUser -> "https://cdn.deepseek.com/policies/zh-CN/deepseek-terms-of-use.html"
        SettingsPage.AgreementPrivacy -> "https://cdn.deepseek.com/policies/zh-CN/deepseek-privacy-policy.html"
        else -> null
    }
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    // 顶栏标题与官方一致：中文「DeepSeek 用户协议 / DeepSeek 隐私政策」
    val headerTitle = when (page) {
        SettingsPage.AgreementUser, SettingsPage.AgreementPrivacy ->
            if (io.github.citynanflower.deepseekchat.ui.i18n.LocalEnglish.current) {
                io.github.citynanflower.deepseekchat.ui.i18n.tr(page.title)
            } else {
                "DeepSeek ${page.title}"
            }
        else -> io.github.citynanflower.deepseekchat.ui.i18n.tr(page.title)
    }
    Box(Modifier.fillMaxSize().background(if (isDarkRoot) Color(0xFF151517) else Color(0xFFF8F8F8))) {
        Column(Modifier.fillMaxSize()) {
            SettingsHeader(
                title = headerTitle,
                onBack = navigateBack,
                trailing = if (legalUrl != null) {
                    {
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(colors.hover)
                                .clickable { runCatching { uriHandler.openUri(legalUrl) } },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = DsIcons.openInNew,
                                contentDescription = tr("在浏览器中打开"),
                                tint = colors.textPrimary,
                                modifier = Modifier.size((16 * LocalIconScale.current).dp),
                            )
                        }
                    }
                } else {
                    null
                },
            )
            if (page == SettingsPage.Minor) {
                // 未成年模式自带满高布局（内容滚动 + 确认按钮固定底部）
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    MinorModePage(state = state, vm = vm, showTip = showTip) {
                        page = SettingsPage.Account
                    }
                }
            } else if (page == SettingsPage.FontSize) {
                // 官方 o10：预览区 + 贴底全宽面板；不进滚动列（weight 贴底失效、15dp padding 会内缩）
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    FontSizePage(state, vm)
                }
            } else {
                val scrollStates = remember { androidx.compose.runtime.mutableStateMapOf<SettingsPage, androidx.compose.foundation.ScrollState>() }
                val bodyScroll = scrollStates.getOrPut(page) { androidx.compose.foundation.ScrollState(initial = 0) }
                LaunchedEffect(bodyScroll.value) { notifyScroll(bodyScroll.value) }
                // 从输入框下方用量卡进入：滚到「当前对话」锚点（等锚点测量完成）
                var bodyTopY by remember(page) { androidx.compose.runtime.mutableIntStateOf(0) }
                var contextAnchorY by remember(page) { androidx.compose.runtime.mutableIntStateOf(0) }
                var pendingJump by remember(page) { androidx.compose.runtime.mutableStateOf(jumpToCurrentChat) }
                LaunchedEffect(page, contextAnchorY, pendingJump) {
                    if (page == SettingsPage.Context && pendingJump && contextAnchorY > 0) {
                        kotlinx.coroutines.delay(60)
                        bodyScroll.animateScrollTo(contextAnchorY.coerceAtMost(bodyScroll.maxValue))
                        pendingJump = false
                    }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onGloballyPositioned { bodyTopY = it.positionInWindow().y.toInt() }
                        .verticalScroll(bodyScroll)
                        .padding(horizontal = 16.dp),
                ) {
                    Spacer(Modifier.height(12.dp))
                    when (page) {
                        SettingsPage.Root -> SettingsRoot(
                            state, vm,
                            onOpen = { page = it },
                            onCheckUpdate = checkUpdate,
                            onHelp = onHelp,
                        )
                        SettingsPage.FontSize -> {} // 宿主已独立满高分支处理
                        SettingsPage.Account -> AccountPage(state, vm, onOpen = { page = it }, showTip = showTip)
                        SettingsPage.Data -> DataPage(state, vm, onExport, onImport, pendingImportName, onConfirmImport, onCancelImport, onOpen = { page = it })
                        SettingsPage.Storage -> StoragePage(vm, showTip = showTip)
                        SettingsPage.Personalize -> PersonalizePage(state, vm) { page = SettingsPage.Presets }
                        SettingsPage.Presets -> PresetsPage(state, vm)
                        SettingsPage.Context -> ContextPage(
                            state, vm,
                            onCurrentChatY = { windowY ->
                                contextAnchorY = windowY - bodyTopY + bodyScroll.value
                            },
                        )
                        SettingsPage.Agreement -> AgreementPage(onOpen = { page = it })
                        SettingsPage.AgreementUser, SettingsPage.AgreementPrivacy,
                        SettingsPage.AgreementShare, SettingsPage.AgreementCollect,
                        SettingsPage.AgreementPerms -> LegalPage(page)
                        SettingsPage.Shared -> {
                            var recordsNonce by remember { mutableStateOf(0) }
                            val records = remember(recordsNonce) { vm.sharedRecords() }
                            SharedSessionsPage(
                                records = records,
                                onOpen = { id, anchor -> onOpenSession(id, anchor) },
                                onDelete = { id ->
                                    vm.deleteSharedRecord(id)
                                    recordsNonce++
                                },
                            )
                        }
                        SettingsPage.Minor -> {}
                    }
                    Spacer(Modifier.height(36.dp))
                }
            }
        }
        // 居中黑底白字小弹窗（与主页自动朗读提示共用 DsCenterTip）
        DsCenterTip(blackTip)
    }
}

@Composable
private fun SettingsHeader(
    title: String,
    onBack: () -> Unit,
    /** 右侧动作（协议页「在浏览器中打开」）；为空时保留 42dp 配重 */
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val scrollState = rememberScrollState()
    // 用户要求：下拉时只加一道淡化分割线，返回键/标题位置与尺寸完全不变
    val scrolled = remember { androidx.compose.runtime.mutableStateOf(false) }
    val dividerAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (scrolled.value) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(160),
        label = "settings-divider",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .background(if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) Color(0xFF151517) else Color(0xFFF8F8F8))
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                // 官方 TopBar：heightIn(min 44dp) + 水平 padding 4dp
                .heightIn(min = 44.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    // 官方返回键 32dp 圆形（恢复浅灰底圆，之前的白底+边线是误改）
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(colors.hover)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = DsIcons.chevronLeft,
                    contentDescription = tr("返回"),
                    tint = colors.textPrimary,
                    modifier = Modifier.size((18 * LocalIconScale.current).dp),
                )
            }
            Text(
                title,
                // 官方顶栏标题 16sp W500，水平 padding 24dp，LineHeightStyle(trimBoth, Center)
                fontSize = (16 * scale).sp,
                lineHeight = (24 * scale).sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp,
                color = colors.textPrimary,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 24.dp),
                textAlign = TextAlign.Center,
            )
            // 官方尾部配重 Box 宽 42dp（平衡左侧返回键）；协议页放「在浏览器中打开」
            Box(Modifier.width(42.dp), contentAlignment = Alignment.Center) {
                trailing?.invoke()
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background((if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) Color(0xFF353638) else Color(0xFFF0F0F0)).copy(alpha = dividerAlpha))
        )
    }
    // 该 header 不直接持有滚动容器；由 SettingsScreen 的滚动条驱动
    HeaderScrollBus.consume = { value -> scrolled.value = value > 2 }
}

/** 页面滚动 → 顶栏收窄状态的桥（避免把滚动状态层层下传） */
private object HeaderScrollBus {
    var consume: ((Int) -> Unit)? = null
}

private fun notifyScroll(scrollTop: Int) {
    HeaderScrollBus.consume?.invoke(scrollTop)
}

@Composable
private fun SettingsRoot(
    state: ChatUiState,
    vm: ChatViewModel,
    onOpen: (SettingsPage) -> Unit,
    onCheckUpdate: () -> Unit,
    onHelp: () -> Unit,
) {
    var sheet by remember { mutableStateOf<String?>(null) }
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current

    GroupLabel(io.github.citynanflower.deepseekchat.ui.i18n.tr("账号", en = "Account"), first = true)
    SettingsCard {
        NavRow(icon = DsIcons.offUser, label = io.github.citynanflower.deepseekchat.ui.i18n.tr("账号管理")) { onOpen(SettingsPage.Account) }
        NavRow(icon = DsIcons.offData, label = io.github.citynanflower.deepseekchat.ui.i18n.tr("数据管理")) { onOpen(SettingsPage.Data) }
    }

    GroupLabel(io.github.citynanflower.deepseekchat.ui.i18n.tr("应用", en = "App"))
    SettingsCard {
        NavRow(DsIcons.offGlobeLanguageRegular, io.github.citynanflower.deepseekchat.ui.i18n.tr("语言"), localeLabel(state.settings.locale)) { sheet = "locale" }
        NavRow(DsIcons.offSun, io.github.citynanflower.deepseekchat.ui.i18n.tr("外观"), themeLabel(state.settings.theme)) { sheet = "theme" }
        NavRow(
            label = io.github.citynanflower.deepseekchat.ui.i18n.tr("字体大小"),
            onClick = { onOpen(SettingsPage.FontSize) },
            customIcon = { FontAAIcon() },
        )
        NavRow(DsIcons.offWand, io.github.citynanflower.deepseekchat.ui.i18n.tr("个性化")) { onOpen(SettingsPage.Personalize) }
        NavRow(DsIcons.locationPin, io.github.citynanflower.deepseekchat.ui.i18n.tr("位置信息"), state.settings.location ?: io.github.citynanflower.deepseekchat.ui.i18n.tr("未设置")) { sheet = "location" }
        SwitchRow(
            io.github.citynanflower.deepseekchat.ui.i18n.tr("震动反馈"),
            state.settings.haptics,
            vm::setHaptics,
            icon = DsIcons.vibrate,
            hapticEnabled = false,
        )
    }

    GroupLabel(io.github.citynanflower.deepseekchat.ui.i18n.tr("语音", en = "Voice"))
    SettingsCard {
        NavRow(
            DsIcons.playMedia,
            io.github.citynanflower.deepseekchat.ui.i18n.tr("朗读音色"),
            if (state.settings.ttsVoice == "tide") io.github.citynanflower.deepseekchat.ui.i18n.tr("暗潮（男声）") else io.github.citynanflower.deepseekchat.ui.i18n.tr("海星（女声）"),
            iconSize = 18.dp,
        ) { sheet = "voice" }
    }

    GroupLabel(io.github.citynanflower.deepseekchat.ui.i18n.tr("开发者工具", en = "Developer"))
    SettingsCard {
        NavRow(DsIcons.sliders, io.github.citynanflower.deepseekchat.ui.i18n.tr("上下文与记忆")) { onOpen(SettingsPage.Context) }
    }

    GroupLabel(io.github.citynanflower.deepseekchat.ui.i18n.tr("关于"))
    SettingsCard {
        NavRow(DsIcons.offInfo, io.github.citynanflower.deepseekchat.ui.i18n.tr("检查更新"), "$APP_VERSION($APP_VERSION_CODE)") { onCheckUpdate() }
        NavRow(DsIcons.agreement, io.github.citynanflower.deepseekchat.ui.i18n.tr("服务协议")) { onOpen(SettingsPage.Agreement) }
    }

    // 帮助与反馈：独立部分（不属于账户/应用/关于）
    SettingsCard(modifier = Modifier.padding(top = 24.dp)) {
        // 官方：帮助与反馈 = FAQ 帮助页（旧误接共享会话页）
        NavRow(DsIcons.offHelp, io.github.citynanflower.deepseekchat.ui.i18n.tr("帮助与反馈")) { onHelp(); }
    }

    when (sheet) {
        "locale" -> OptionSheetModal(
            icon = DsIcons.offGlobeLanguage,
            title = io.github.citynanflower.deepseekchat.ui.i18n.tr("语言"),
            options = buildList {
                add("system" to io.github.citynanflower.deepseekchat.ui.i18n.tr("跟随系统"))
                addAll(io.github.citynanflower.deepseekchat.ui.i18n.LanguageTables.options())
            },
            selected = state.settings.locale,
            onSelect = { vm.setLocale(it); sheet = null },
            onDismiss = { sheet = null },
        )
        "theme" -> OptionSheetModal(
            icon = DsIcons.offSun,
            title = io.github.citynanflower.deepseekchat.ui.i18n.tr("外观"),
            options = listOf("light" to io.github.citynanflower.deepseekchat.ui.i18n.tr("浅色"), "dark" to io.github.citynanflower.deepseekchat.ui.i18n.tr("深色"), "system" to io.github.citynanflower.deepseekchat.ui.i18n.tr("跟随系统")),
            selected = state.settings.theme,
            onSelect = { vm.setTheme(it); sheet = null },
            onDismiss = { sheet = null },
        )
        "voice" -> VoiceSheet(
            selected = state.settings.ttsVoice,
            onConfirm = { vm.setTtsVoice(it); sheet = null },
            onDismiss = { sheet = null },
        )
        "location" -> LocationSheet(
            current = state.settings.location,
            onSave = { vm.setLocation(it); sheet = null },
            onDismiss = { sheet = null },
        )
    }
}

@Composable
private fun GroupLabel(text: String, first: Boolean = false) {
    val scale = LocalFontScale.current
    Text(
        text,
        // 复刻版组标题：13sp/18sp W400 muted，margin 0 16 8；组间 28.2dp（首组由滚动顶 12 起）
        fontSize = (13 * scale).sp,
        lineHeight = (18 * scale).sp,
        fontWeight = FontWeight.Normal,
        color = LocalDeepSeekColors.current.textTertiary,
        modifier = Modifier.padding(start = 16.dp, top = if (first) 0.dp else 28.2.dp, bottom = 8.dp),
    )
}

/** 白色圆角卡片 16dp：水平 16 由卡片统一提供（复刻版 row padding 16/15 同构），无垂直 padding */
@Composable
private fun SettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) Color(0xFF212123) else Color.White),
        content = content,
    )
}

/** 同卡多行之间的细分隔线（设置页统一 0.5dp；默认从行文字左缘起）。 */
@Composable
private fun SettingsRowDivider(start: androidx.compose.ui.unit.Dp = 12.dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = start)
            .height(0.5.dp)
            .background(LocalDeepSeekColors.current.border),
    )
}

/**
 * 设置卡片标题：与「用户名」「更多账号信息」等行文字完全同口径（16sp / 24sp / W400 / 左对齐）。
 * 用户反馈「头像 / API Key 管理 / 余额 / 更多」字号偏小，故与 DSRow（NavRow）基准统一，
 * 同时左侧基准从 13dp 收回 12dp（NavRow 行内 start=12dp），保证文字左缘、中线一致。
 */
@Composable
private fun SettingsCardTitle(text: String, modifier: Modifier = Modifier) {    val scale = LocalFontScale.current
    Text(
        text,
        fontSize = (DsTokens.fs16 * scale).sp,
        lineHeight = (24 * scale).sp,
        letterSpacing = 0.sp,
        fontWeight = FontWeight.Normal,
        color = LocalDeepSeekColors.current.textPrimary,
        textAlign = TextAlign.Start,
        modifier = modifier,
    )
}

@Composable
private fun AccountPage(
    state: ChatUiState,
    vm: ChatViewModel,
    onOpen: (SettingsPage) -> Unit,
    showTip: (String) -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    var cropAvatarUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        // 取消选择不清空既有头像
        if (uri != null) cropAvatarUri = uri
    }
    var editingKey by remember { mutableStateOf(false) }
    var editingName by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf(state.settings.userName) }
    // 进页即读余额（缓存优先），退出重进不丢
    LaunchedEffect(state.settings.hasApiKey) {
        if (state.settings.hasApiKey) vm.loadBalance()
    }
    var apiKeyInput by remember { mutableStateOf("") }
    var userName by remember(state.settings.userName) { mutableStateOf(state.settings.userName) }
    val uriHandler = LocalUriHandler.current
    fun open(url: String) = runCatching { uriHandler.openUri(url) }

    if (cropAvatarUri != null) {
        CropAvatarDialog(
            uri = cropAvatarUri!!,
            onCancel = { cropAvatarUri = null },
            onConfirm = { bitmap ->
                vm.setAvatarBitmap(bitmap)
                cropAvatarUri = null
            },
        )
    }
    // 卡片一：头像 / 用户名 / 更多账号信息 / 未成年人模式（Web 同构，无行分割线）
    SettingsCard {
        Row(
            // 卡片标题统一 12dp 左基准（与 NavRow 行内 start=12 一致），右缘 16dp
            Modifier.fillMaxWidth().clickable { pickAvatar.launch("image/*") }
                .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsCardTitle(io.github.citynanflower.deepseekchat.ui.i18n.tr("头像"))
            Spacer(Modifier.weight(1f))
            // 44dp 品牌蓝圆头像 + 右下相机角标（Web AvatarControl）
            Box(contentAlignment = Alignment.BottomEnd) {
                DSAvatar(
                    state.settings.avatarPath,
                    state.settings.userName.ifBlank { tr("用户") },
                    size = 44.dp,
                )
                Box(
                    Modifier
                        .offset(x = 2.dp, y = 2.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(colors.surface)
                        .clickable { pickAvatar.launch("image/*") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = DsIcons.camera,
                        contentDescription = tr("更换头像"),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        // 用户名：行内值 + >（与官方账号页同节奏），点行弹窗编辑
        NavRow(label = io.github.citynanflower.deepseekchat.ui.i18n.tr("用户名"), value = state.settings.userName.ifBlank { io.github.citynanflower.deepseekchat.ui.i18n.tr("未设置") }) {
            nameInput = state.settings.userName
            editingName = true
        }
        NavRow(label = io.github.citynanflower.deepseekchat.ui.i18n.tr("更多账号信息"), value = io.github.citynanflower.deepseekchat.ui.i18n.tr("前往")) {
            open("https://platform.deepseek.com/api_keys")
        }
        // 未成年人模式：无图标行，右侧已关闭/开启
        NavRow(
            label = io.github.citynanflower.deepseekchat.ui.i18n.tr("未成年人模式"),
            value = if (state.settings.minorMode) io.github.citynanflower.deepseekchat.ui.i18n.tr("已开启") else io.github.citynanflower.deepseekchat.ui.i18n.tr("已关闭"),
        ) { onOpen(SettingsPage.Minor) }
    }

    Spacer(Modifier.height(24.dp))
    // 卡片二：API Key（Web ApiKeyField：已保存 = 掩码胶囊 + 笔形编辑；编辑 = 胶囊输入 + 底部确定）
    SettingsCard {
        Column(Modifier.padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)) {
            SettingsCardTitle(io.github.citynanflower.deepseekchat.ui.i18n.tr("API Key 管理"))
            Spacer(Modifier.height(10.dp))
            val saved = state.settings.hasApiKey && !editingKey
            if (saved) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(40.dp))
                        .background(colors.codeBackground)
                        .padding(start = 16.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "*".repeat(16),
                        fontSize = (DsTokens.fs15 * scale).sp,
                        color = colors.textCaption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    DSIconButton(
                        icon = DsIcons.edit,
                        contentDescription = tr("修改 API Key"),
                        onClick = {
                            editingKey = true
                            apiKeyInput = ""
                        },
                        size = 32.dp,
                        iconSize = 20.dp,
                        tint = colors.textPrimary,
                    )
                }
            } else {
                BasicTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(mask = '*'),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = (DsTokens.fs15 * scale).sp,
                        color = colors.textPrimary,
                    ),
                    cursorBrush = SolidColor(colors.brand),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(40.dp))
                        .background(colors.codeBackground)
                        .padding(horizontal = 16.dp),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (apiKeyInput.isEmpty()) {
                                Text(
                                    io.github.citynanflower.deepseekchat.ui.i18n.tr("请输入 API Key"),
                                    fontSize = (DsTokens.fs15 * scale).sp,
                                    color = colors.textTertiary,
                                )
                            }
                            inner()
                        }
                    },
                )
                if (apiKeyInput.isNotBlank()) {
                    Spacer(Modifier.height(16.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(colors.brand)
                            .clickable {
                                vm.setApiKey(apiKeyInput.trim())
                                apiKeyInput = ""
                                editingKey = false
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            tr("确定"),
                            fontSize = (DsTokens.fs16 * scale).sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.onToast,
                        )
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(24.dp))
    // 卡片三：余额（fs18 w700 右值，点行查询）/ 更多（查询用量 ghost + 充值 blue）
    SettingsCard {
        val balance = state.balance
        val valueText = when {
            !state.settings.hasApiKey -> tr("填入 API Key 后可查询余额与账号可用性")
            balance.loading -> tr("查询中…")
            balance.error != null -> balance.error
            balance.available == false -> tr("账号暂不可用，请前往开放平台检查余额或账号状态")
            balance.balances.isNotEmpty() -> balance.balances.joinToString(" / ") {
                "${it.currency} ${it.totalBalance}"
            }
            else -> tr("账号暂不可用，请前往开放平台检查余额或账号状态")
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = state.settings.hasApiKey) {
                    vm.loadBalance(refresh = true) { ok -> showTip(if (ok) tr("余额已更新") else tr("余额读取失败，请稍后再试")) }
                }
                .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsCardTitle(io.github.citynanflower.deepseekchat.ui.i18n.tr("余额"))
            Spacer(Modifier.weight(1f))
            Text(
                valueText,
                fontSize = (DsTokens.fs16 * scale).sp,
                lineHeight = (24 * scale).sp,
                fontWeight = FontWeight.Normal,
                color = if (balance.error != null) colors.danger else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Right,
                modifier = Modifier.widthIn(max = 230.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsCardTitle(io.github.citynanflower.deepseekchat.ui.i18n.tr("更多"))
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .border(1.dp, colors.border, RoundedCornerShape(100.dp))
                        .clickable { open("https://platform.deepseek.com/usage") }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(io.github.citynanflower.deepseekchat.ui.i18n.tr("查询用量"), fontSize = (DsTokens.fs14 * scale).sp, color = colors.textPrimary)
                }
                Box(
                    Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .background(colors.brand)
                        .clickable { open("https://platform.deepseek.com/topup") }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(io.github.citynanflower.deepseekchat.ui.i18n.tr("充值"), fontSize = (DsTokens.fs14 * scale).sp, color = colors.onToast)
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        tr("DeepSeek 未对第三方开放账号资料接口，昵称与头像无法同步官方账号，仅保存在本机。"),
        fontSize = (DsTokens.fs13 * scale).sp,
        lineHeight = (20 * scale).sp,
        color = colors.textTertiary,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    if (editingName) {
        DSDialog(title = tr("修改用户名"), onDismiss = { editingName = false }, content = {
            BasicTextField(
                value = nameInput,
                onValueChange = { nameInput = it.take(24) },
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = (16 * scale).sp, color = colors.textPrimary),
                cursorBrush = SolidColor(colors.brand),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.codeBackground)
                    .padding(horizontal = 14.dp),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (nameInput.isEmpty()) Text(tr("输入用户名"), fontSize = (16 * scale).sp, color = colors.textTertiary)
                        inner()
                    }
                },
            )
        }, footer = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    tr("取消"),
                    fontSize = (16 * scale).sp,
                    color = colors.textSecondary,
                    modifier = Modifier.clickable { editingName = false }.padding(horizontal = 16.dp, vertical = 10.dp),
                )
                Text(
                    tr("保存"),
                    fontSize = (16 * scale).sp,
                    color = colors.brand,
                    modifier = Modifier.clickable { vm.setUserName(nameInput.trim()); editingName = false }.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        })
    }
}

@Composable
private fun MinorModePage(
    state: ChatUiState,
    vm: ChatViewModel,
    showTip: (String) -> Unit,
    /** 设置完成后自动退出本页（回账号管理） */
    onDone: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val englishUi = io.github.citynanflower.deepseekchat.ui.i18n.LocalEnglish.current
    val now = java.time.LocalDate.now()
    val years = remember { (1950..now.year).toList() }
    val months = remember { (1..12).toList() }
    // 官方两态：未设置=「选择」；已设置=「修改」并回显已保存年月
    val configured = state.settings.birthYear in 1950..now.year && state.settings.birthMonth in 1..12
    var year by remember(state.settings.birthYear) {
        mutableStateOf(if (configured) state.settings.birthYear else now.year - 20)
    }
    var month by remember(state.settings.birthMonth) {
        mutableStateOf(if (configured) state.settings.birthMonth else now.monthValue)
    }

    // 官方 AgeVerificationPage：页面 padding 40dp、标题 26/36、描述 14/22、滚轮 280dp
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 40.dp)
        ) {
            Spacer(Modifier.height(40.dp))
            Text(
                if (configured) tr("修改你的出生年月，验证是否进入未成年人模式")
                else tr("选择你的出生年月，验证是否进入未成年人模式"),
                fontSize = (26 * scale).sp,
                lineHeight = (36 * scale).sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                tr("仅用于本机判断年龄，不会上传。"),
                fontSize = (14 * scale).sp,
                lineHeight = (22 * scale).sp,
                color = colors.textTertiary,
            )
            Spacer(Modifier.height(40.dp))
            // 单条贯通选中带压在两列滚轮之下（官方 Cupertino 全宽选中区）
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .background(colors.neutralBluish150)
                )
                if (englishUi) {
                    Row(Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(top = 2.dp)) {
                        Text(
                            "Year",
                            fontSize = (12 * scale).sp,
                            color = colors.textTertiary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "Month",
                            fontSize = (12 * scale).sp,
                            color = colors.textTertiary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        MinorWheel(
                            values = years,
                            suffix = if (englishUi) "" else tr("年"),
                            selected = year,
                            onSelect = { year = it },
                            alignEnd = true,
                            showBand = false,
                            windowRows = 7,
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        MinorWheel(
                            values = months,
                            suffix = if (englishUi) "" else tr("月"),
                            selected = month,
                            onSelect = { month = it },
                            alignEnd = false,
                            showBand = false,
                            windowRows = 7,
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
        // 确认键与「朗读音色」抽屉一致：全宽胶囊 40dp、左右 24dp、距底安全区 + 24dp
        Box(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(100.dp))
                .background(colors.brand)
                .clickable {
                    // 满 18 周岁的时点 = 出生月 1 日 + 18 年
                    val adultAt = java.time.LocalDate.of(year, month, 1).plusYears(18)
                    val isAdult = !java.time.LocalDate.now().isBefore(adultAt)
                    // 官方确认键文案「确认」；写入已验证年月供下次「修改」态回显
                    vm.setMinorMode(!isAdult, year, month)
                    showTip(if (isAdult) tr("未成年模式已关闭") else tr("未成年模式已开启"))
                    // 设置完自动回到账号管理页（toast 挂在 SettingsScreen 顶层，跨页继续显示）
                    onDone()
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                tr("确认"),
                fontSize = (16 * scale).sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
            )
        }
    }
}

/** 滚轮列：scroll-snap + 3D 透视（密码锁手感），居中项黑字，其余灰字 */
@Composable
private fun MinorWheel(
    values: List<Int>,
    suffix: String,
    selected: Int,
    onSelect: (Int) -> Unit,
    alignEnd: Boolean,
    modifier: Modifier = Modifier,
    showBand: Boolean = true,
    windowRows: Int = 8,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val listState = rememberLazyListState()
    val fling = rememberSnapFlingBehavior(lazyListState = listState)
    val density = LocalDensity.current
    val itemDp = 40.dp
    val itemPx = with(density) { itemDp.toPx() }
    // 视窗 8 行：7 整行 + 上下各半行；上下留白对称 (视窗-行高)/2，保证居中无错位
    val windowPx = itemPx * windowRows
    val padPx = (windowPx - itemPx) / 2

    // 当前居中索引
    val index by remember {
        androidx.compose.runtime.derivedStateOf {
            val first = listState.firstVisibleItemIndex
            val offset = listState.firstVisibleItemScrollOffset
            val extra = if (offset > itemPx / 2) 1 else 0
            (first + extra).coerceIn(0, values.lastIndex)
        }
    }
    // 初次挂载：把选中项滚到正中
    LaunchedEffect(Unit) {
        val target = values.indexOf(selected)
        if (target > 0) listState.scrollToItem(target)
    }
    // 选中变化上报
    LaunchedEffect(index) {
        val v = values.getOrNull(index)
        if (v != null && v != selected) onSelect(v)
    }
    Box(
        modifier
            .height(with(density) { (windowPx / density.density).dp })
            .clip(RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        // 选中带（灰底比侧栏深一档）；贯通带由父级绘制时此处跳过
        if (showBand) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(itemDp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.neutralBluish150)
            )
        }
        LazyColumn(
            state = listState,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = with(density) { (padPx / density.density).dp }),
            horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(values) { value ->
                val isSelected = value == values[index.coerceIn(0, values.lastIndex)]
                val distance = kotlin.math.abs(values.indexOf(value) - index)
                    .toFloat()
                    .coerceAtMost(3.5f)
                Box(
                    Modifier
                        .height(itemDp)
                        .fillMaxWidth()
                        .graphicsLayer {
                            rotationX = distance * -10f
                            alpha = (1f - distance * 0.13f).coerceAtLeast(0.45f)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "$value$suffix",
                        fontSize = (DsTokens.fs16 * scale).sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        color = if (isSelected) colors.textPrimary else DsTokens.Light.staticNeutralBluish400,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AgreementPage(onOpen: (SettingsPage) -> Unit) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val sections = remember {
        listOf(
            tr("用户协议") to listOf(
                tr("本应用是基于官方开源示例开发的非官方 DeepSeek 客户端，与深度求索公司无关联；「DeepSeek」名称仅作描述性使用。"),
                tr("本应用采用 BYOK（自带密钥）模式：你需要自行在 DeepSeek 开放平台申请并配置 API Key，应用不代登录、不自动创建密钥。"),
                tr("你通过本应用发送的内容由你的 API Key 直连官方接口处理，请遵守官方服务条款与适用法律，不得生成违法违规内容。"),
                tr("本应用按「现状」提供，开发者不对服务可用性与输出准确性作担保；使用产生的费用由你的账户自行承担。"),
            ),
            tr("隐私政策") to listOf(
                tr("本应用不收集、不上传任何个人信息；所有对话、附件与设置仅保存在你的设备本地。"),
                tr("API Key 仅保存在本机（可随时删除），不进日志、埋点、崩溃上报或归档分享。"),
                tr("应用不接入任何统计/分析 SDK，也不请求账号登录。"),
                tr("为让回答里的日期/星期准确，启动时会向 ipapi.co 查询一次所在时区（仅携带出口 IP，不含任何对话内容）；查询失败时使用设备时区。"),
                tr("使用「删除所有历史对话」或卸载应用后，本地数据将被清除且无法找回。"),
            ),
            tr("第三方信息共享清单") to listOf(
                tr("本应用不向任何第三方共享你的个人信息，无内嵌第三方统计或广告 SDK。"),
                tr("外部传输一：在你主动发送消息或上传附件时，由你的 API Key 直连 DeepSeek 开放平台接口传输必要的对话内容。"),
                tr("外部传输二：启动时向 ipapi.co 查询一次所在时区（仅出口 IP，不含对话内容），用于生成正确的日期/星期；失败则用设备时区。"),
            ),
            tr("个人信息收集清单") to listOf(
                tr("不收集：姓名、手机号、精确定位、设备标识符、广告标识符等信息。"),
                tr("仅本机保存（不上传）：API Key、会话与消息、附件、设置项（语言/主题/字号/用户名/头像/出生年月等）。"),
                tr("出生年月仅用于在本机计算未成年人模式，不会公开或上传。"),
            ),
            tr("应用权限") to listOf(
                tr("网络访问：直连 DeepSeek 开放平台接口（发送消息、上传附件、查询余额）；向 ipapi.co 查询时区。"),
                tr("本地存储：保存会话、附件与设置。"),
                tr("震动：操作反馈提示（可关闭）。"),
                tr("相机/相册：拍摄或选择图片作为附件（按需授权）。"),
                tr("麦克风：语音输入与朗读（按需授权）。"),
            ),
        )
    }
    SettingsCard {
        NavRow(label = tr("用户协议")) { onOpen(SettingsPage.AgreementUser) }
        NavRow(label = tr("隐私政策")) { onOpen(SettingsPage.AgreementPrivacy) }
        NavRow(label = tr("第三方信息共享清单")) { onOpen(SettingsPage.AgreementShare) }
        NavRow(label = tr("个人信息收集清单")) { onOpen(SettingsPage.AgreementCollect) }
        NavRow(label = tr("应用权限")) { onOpen(SettingsPage.AgreementPerms) }
    }
}

/**
 * 协议子页：用户协议/隐私政策用 DeepSeek 官方全文（raw 内置），其余为本产品自撰。
 * 渲染按官方网页（HTML）层级排版：大标题 / 更新生效日期 / 章节标题 / 正文段落 / 条款列表，
 * 不再是一段段无层级的纯文本。
 */
@Composable
private fun LegalPage(page: SettingsPage) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val blocks = remember(page) {
        when (page) {
            SettingsPage.AgreementUser, SettingsPage.AgreementPrivacy -> {
                val res = if (page == SettingsPage.AgreementUser)
                    io.github.citynanflower.deepseekchat.R.raw.agreement_user
                else io.github.citynanflower.deepseekchat.R.raw.agreement_privacy
                val raw = context.resources.openRawResource(res).bufferedReader().use { it.readText() }
                parseLegalHtml(raw, tr(page.title))
            }
            SettingsPage.AgreementShare -> legalListPage(
                tr("第三方信息共享清单"),
                listOf(
                    tr("本应用不向任何第三方共享你的个人信息，无内嵌第三方统计或广告 SDK。"),
                    tr("外部传输一：在你主动发送消息或上传附件时，由你的 API Key 直连 DeepSeek 开放平台接口传输必要的对话内容。"),
                    tr("外部传输二：启动时向 ipapi.co 查询一次所在时区（仅出口 IP，不含对话内容），用于生成正确的日期/星期；失败则用设备时区。"),
                    tr("查询余额、查询用量与充值等操作仅在你点击时打开官方开放平台页面。"),
                ),
            )
            SettingsPage.AgreementCollect -> legalListPage(
                tr("个人信息收集清单"),
                listOf(
                    tr("不收集：姓名、手机号、精确定位、设备标识符、广告标识符等信息。"),
                    tr("仅本机保存（不上传）：API Key、会话与消息、附件、设置项（语言/主题/字号/用户名/头像/出生年月等）。"),
                    tr("出生年月仅用于在本机计算未成年人模式，不会公开或上传。"),
                ),
            )
            else -> legalListPage(
                tr("应用权限"),
                listOf(
                    tr("网络访问：直连 DeepSeek 开放平台接口（发送消息、上传附件、查询余额）；向 ipapi.co 查询时区。"),
                    tr("本地存储：保存会话、附件与设置。"),
                    tr("震动：操作反馈提示（可关闭）。"),
                    tr("相机/相册：拍摄或选择图片作为附件（按需授权）。"),
                    tr("麦克风：语音输入与朗读（按需授权）。"),
                ),
            )
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 16.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                // 版面按官方 App 协议页（2026-11-28 截图）：大标题 30sp 居中、正文 17sp/29sp、
                // 正文保留 **加粗** 与蓝色下划线超链接。
                is LegalBlock.H1 -> Text(
                    legalInline(block.text),
                    fontSize = (30 * scale).sp,
                    lineHeight = (40 * scale).sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                )
                is LegalBlock.Meta -> Text(
                    legalInline(block.text),
                    fontSize = (16 * scale).sp,
                    lineHeight = (26 * scale).sp,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                is LegalBlock.H2 -> Text(
                    legalInline(block.text),
                    fontSize = (20 * scale).sp,
                    lineHeight = (30 * scale).sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(top = 22.dp, bottom = 8.dp),
                )
                is LegalBlock.H3 -> Text(
                    legalInline(block.text),
                    fontSize = (17 * scale).sp,
                    lineHeight = (27 * scale).sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
                )
                is LegalBlock.Para -> Text(
                    legalInline(block.text),
                    fontSize = (17 * scale).sp,
                    lineHeight = (29 * scale).sp,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(top = 10.dp),
                )
                is LegalBlock.Item -> Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    if (block.bullet) {
                        Text(
                            "•",
                            fontSize = (17 * scale).sp,
                            lineHeight = (29 * scale).sp,
                            color = colors.textTertiary,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                    Text(
                        legalInline(block.text),
                        fontSize = (17 * scale).sp,
                        lineHeight = (29 * scale).sp,
                        color = colors.textPrimary,
                        modifier = if (block.bullet) Modifier.weight(1f) else Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

/**
 * 协议段落 inline 排版：`**加粗**` 与 `[文字](url)`。
 * 链接用 LinkAnnotation.Url（品牌蓝 + 下划线，点击交给系统浏览器）。
 */
@Composable
private fun legalInline(raw: String): AnnotatedString {
    val linkColor = LocalDeepSeekColors.current.brand
    return remember(raw, linkColor) {
        buildAnnotatedString {
            val token = Regex("""\*\*(.+?)\*\*|\[([^\]]+)]\((https?://[^)\s]+)\)""")
            var last = 0
            token.findAll(raw).forEach { m ->
                if (m.range.first > last) append(raw.substring(last, m.range.first))
                val bold = m.groupValues[1]
                val label = m.groupValues[2]
                val url = m.groupValues[3]
                if (bold.isNotEmpty()) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(bold) }
                } else {
                    withLink(
                        LinkAnnotation.Url(
                            url,
                            styles = TextLinkStyles(
                                style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                            ),
                        ),
                    ) { append(label) }
                }
                last = m.range.last + 1
            }
            if (last < raw.length) append(raw.substring(last))
        }
    }
}

/** 协议页的 HTML 式内容块（标题/日期/章节/段落/条款）。 */
private sealed interface LegalBlock {
    data class H1(val text: String) : LegalBlock
    data class Meta(val text: String) : LegalBlock
    data class H2(val text: String) : LegalBlock
    data class H3(val text: String) : LegalBlock
    data class Para(val text: String) : LegalBlock
    data class Item(val text: String, val bullet: Boolean = false) : LegalBlock
}

private fun legalListPage(title: String, items: List<String>): List<LegalBlock> =
    listOf(LegalBlock.H1(title)) + items.map { LegalBlock.Item(it, bullet = true) }

/**
 * 解析 raw 里的协议标记文本（由 tools 脚本从官方 HTML 离线转换，见 docs 对应说明）：
 * `# ` 大标题 / `## ` 章节 / `### ` 子标题 / `@ ` 日期 / `- ` 列表 / `T| ` 表格行 / 其余正文。
 * 兼容旧的纯文本格式（没有标记时按「更新日期」「一、」等启发式识别）。
 */
private fun parseLegalHtml(raw: String, title: String): List<LegalBlock> {
    val out = ArrayList<LegalBlock>()
    var h1Added = false
    val item = Regex("^（\\d+）|^\\d+\\)")
    val sectionCn = Regex("^[一二三四五六七八九十]+、")
    val sectionNum = Regex("^\\d+\\.(?!\\d)\\s*\\S")
    raw.replace("\r\n", "\n").split('\n').forEach { source ->
        val line = source.trim()
        if (line.isEmpty()) return@forEach
        when {
            line.startsWith("# ") -> {
                val text = line.removePrefix("# ").trim()
                if (!h1Added && text.isNotEmpty()) {
                    out.add(LegalBlock.H1(text))
                    h1Added = true
                }
            }
            line.startsWith("### ") -> out.add(LegalBlock.H3(line.removePrefix("### ").trim()))
            line.startsWith("## ") -> out.add(LegalBlock.H2(line.removePrefix("## ").trim()))
            line.startsWith("@ ") -> out.add(LegalBlock.Meta(line.removePrefix("@ ").trim()))
            line.startsWith("- ") -> out.add(LegalBlock.Item(line.removePrefix("- ").trim(), bullet = true))
            // 表格行（当前两份协议无表格，保留兼容）：单元格间用三空格分隔
            line.startsWith("T| ") -> out.add(
                LegalBlock.Para(line.removePrefix("T| ").trim().replace(" | ", "   ")),
            )
            item.containsMatchIn(line) -> out.add(LegalBlock.Item(line))
            (sectionCn.containsMatchIn(line) || sectionNum.containsMatchIn(line)) &&
                line.length <= 26 && !line.endsWith("。") && !line.contains("，") -> out.add(LegalBlock.H2(line))
            else -> out.add(LegalBlock.Para(line))
        }
    }
    if (!h1Added) out.add(0, LegalBlock.H1(title))
    return out
}

@Composable
private fun DataPage(
    state: ChatUiState,
    vm: ChatViewModel,
    onExport: () -> Unit,
    onImport: () -> Unit,
    pendingImportName: String? = null,
    onConfirmImport: () -> Unit = {},
    onCancelImport: () -> Unit = {},
    onOpen: (SettingsPage) -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    var confirmDelete by remember { mutableStateOf(false) }
    // 导出选择器 = 弹窗（与 Web ExportPicker 一致：搜索会话 + 全选）
    var exportOpen by remember { mutableStateOf(false) }
    var pendingExportIds by remember { mutableStateOf<List<String>>(emptyList()) }
    val exportSelectedLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        uri?.let { vm.exportSessions(pendingExportIds, it) }
    }

    // 设置根页同款分组规范：GroupLabel + 多行 SettingsCard；删除历史单独一张危险操作卡
    var cacheBytes by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) { cacheBytes = vm.loadCacheSnapshot().cacheTotal }

    GroupLabel(tr("对话数据"), first = true)
    SettingsCard {
        NavRow(label = io.github.citynanflower.deepseekchat.ui.i18n.tr("导入历史对话")) { onImport() }
        SettingsRowDivider()
        NavRow(label = io.github.citynanflower.deepseekchat.ui.i18n.tr("导出历史对话")) { exportOpen = true }
        SettingsRowDivider()
        NavRow(label = io.github.citynanflower.deepseekchat.ui.i18n.tr("我分享过的对话")) { onOpen(SettingsPage.Shared) }
    }

    GroupLabel(tr("存储与空间"))
    SettingsCard {
        NavRow(
            label = tr("存储与缓存"),
            value = cacheBytes?.let(::formatStorageSize),
        ) { onOpen(SettingsPage.Storage) }
    }

    GroupLabel(tr("危险操作"))
    SettingsCard {
        NavRow(label = io.github.citynanflower.deepseekchat.ui.i18n.tr("删除所有历史对话"), danger = true, showChevron = false) { confirmDelete = true }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        tr("导入会合并本地对话；导出 ZIP 不含 API Key。"),
        fontSize = (DsTokens.fs13 * scale).sp,
        lineHeight = (20 * scale).sp,
        color = colors.textTertiary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
    if (exportOpen) {
        ExportSessionsDialog(
            sessions = state.sessions,
            onExportAll = {
                exportOpen = false
                onExport()
            },
            onExportSelected = { ids ->
                exportOpen = false
                pendingExportIds = ids
                exportSelectedLauncher.launch("deepseek_chatbot_selected.zip")
            },
            onDismiss = { exportOpen = false },
        )
    }
    if (pendingImportName != null) {
        ConfirmDialog(
            title = tr("确认导入历史对话？"),
            body = tr("将导入「%s」，与当前对话合并，是否继续？").format(pendingImportName),
            confirm = tr("确认导入"),
            onConfirm = onConfirmImport,
            onDismiss = onCancelImport,
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = tr("删除全部历史对话？"),
            body = tr("删除后，历史对话、本地附件及未发送的草稿都将被清空且无法找回。"),
            confirm = tr("删除"),
            danger = true,
            onConfirm = { confirmDelete = false; vm.deleteAllSessions() },
            onDismiss = { confirmDelete = false },
        )
    }
}

/**
 * 存储与缓存：勾选式清理。只操作 cacheDir；会话与附件原件只读展示，永不在此删除。
 */
@Composable
private fun StoragePage(vm: ChatViewModel, showTip: (String) -> Unit) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val iconScale = LocalIconScale.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<CacheSnapshot?>(null) }
    var selected by remember { mutableStateOf(CacheCategory.entries.toSet()) }
    var expanded by remember { mutableStateOf(true) }
    var clearing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { snapshot = vm.loadCacheSnapshot() }

    val categories = CacheCategory.entries
    val total = snapshot?.cacheTotal ?: 0L
    val selectedBytes = snapshot?.let { snap -> selected.sumOf { snap.sizeOf(it) } } ?: 0L
    val allSelected = categories.all { it in selected }
    val someSelected = selected.isNotEmpty() && !allSelected

    Column(
        Modifier.fillMaxWidth().padding(top = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            formatStorageSize(total),
            fontSize = (DsTokens.fs24 * scale).sp,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            tr("缓存可再生，清理后按需重新生成"),
            fontSize = (DsTokens.fs13 * scale).sp,
            color = colors.textTertiary,
        )
    }
    Spacer(Modifier.height(14.dp))

    SettingsCard {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable { expanded = !expanded }
                .padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(24.dp * iconScale), contentAlignment = Alignment.Center) {
                Icon(
                    if (expanded) DsIcons.chevronDown else DsIcons.chevronRight,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(14.dp * iconScale),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                tr("缓存数据"),
                fontSize = (DsTokens.fs16 * scale).sp,
                color = colors.textPrimary,
            )
            Spacer(Modifier.weight(1f))
            Text(
                tr("已选 %s").format(formatStorageSize(selectedBytes)),
                fontSize = (DsTokens.fs13 * scale).sp,
                color = colors.textTertiary,
            )
            Box(
                Modifier
                    .size(40.dp)
                    .clickable {
                        selected = if (allSelected) emptySet() else categories.toSet()
                    },
                contentAlignment = Alignment.Center,
            ) {
                CheckBox(on = allSelected, indeterminate = someSelected)
            }
        }
        if (expanded) {
            SettingsRowDivider(start = 48.dp)
            categories.forEachIndexed { index, category ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable {
                            selected = if (category in selected) selected - category else selected + category
                        }
                        .padding(start = 48.dp, end = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        cacheCategoryLabel(category),
                        fontSize = (DsTokens.fs15 * scale).sp,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        formatStorageSize(snapshot?.sizeOf(category) ?: 0L),
                        fontSize = (DsTokens.fs13 * scale).sp,
                        color = colors.textTertiary,
                    )
                    Spacer(Modifier.width(12.dp))
                    CheckBox(on = category in selected)
                }
                if (index < categories.lastIndex) SettingsRowDivider(start = 48.dp)
            }
        }
    }

    GroupLabel(tr("用户数据"))
    SettingsCard {
        StorageInfoRow(tr("会话记录"), formatStorageSize(snapshot?.sessionsBytes ?: 0L))
        SettingsRowDivider()
        StorageInfoRow(tr("附件原件"), formatStorageSize(snapshot?.attachmentBytes ?: 0L))
    }
    Spacer(Modifier.height(8.dp))
    Text(
        tr("导出对话需要图片原件，缓存清理不会删除附件。"),
        fontSize = (DsTokens.fs12 * scale).sp,
        lineHeight = (18 * scale).sp,
        color = colors.textTertiary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )

    Spacer(Modifier.height(20.dp))
    DsButton(
        text = tr("清理已选（%s）").format(formatStorageSize(selectedBytes)),
        enabled = snapshot != null && selected.isNotEmpty() && !clearing,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            if (clearing) return@DsButton
            clearing = true
            vm.clearCaches(selected) { freed ->
                clearing = false
                showTip(tr("已清理 %s").format(formatStorageSize(freed)))
                scope.launch {
                    snapshot = vm.loadCacheSnapshot()
                    selected = CacheCategory.entries.toSet()
                }
            }
        },
    )
}

@Composable
private fun StorageInfoRow(label: String, value: String) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            fontSize = (DsTokens.fs16 * scale).sp,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(value, fontSize = (DsTokens.fs13 * scale).sp, color = colors.textTertiary)
    }
}

private fun cacheCategoryLabel(category: CacheCategory): String = when (category) {
    CacheCategory.Tts -> tr("朗读音频")
    CacheCategory.Updates -> tr("更新安装包")
    CacheCategory.Images -> tr("图片缓存")
    CacheCategory.ShareAndExcerpt -> tr("分享与摘录临时图")
    CacheCategory.Camera -> tr("相机临时照片")
    CacheCategory.ImportTemp -> tr("导入临时文件")
    CacheCategory.Other -> tr("其他临时文件")
}

private fun formatStorageSize(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f GB", bytes / 1024.0 / 1024 / 1024)
    bytes >= 1024L * 1024 -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1024.0 / 1024)
    bytes >= 1024L -> String.format(java.util.Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

/** 导出历史对话弹窗：搜索 + 全选 + 会话多选，底部导出全部/导出所选（对齐 Web ExportPicker） */
@Composable
private fun ExportSessionsDialog(
    sessions: List<SessionSummary>,
    onExportAll: () -> Unit,
    onExportSelected: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    var needle by remember { mutableStateOf("") }
    val selectedIds = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    val visible = visibleSessions(sessions, needle)
    val allSelected = visible.isNotEmpty() && visible.all { selectedIds.contains(it.id) }

    DSDialog(
        title = tr("导出历史对话"),
        onDismiss = onDismiss,
        content = {
            Column(Modifier.fillMaxWidth()) {
                // 搜索会话
                BasicTextField(
                    value = needle,
                    onValueChange = { needle = it },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = (DsTokens.fs15 * scale).sp,
                        color = colors.textPrimary,
                    ),
                    cursorBrush = SolidColor(colors.brand),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(19.dp))
                        .background(colors.codeBackground)
                        .padding(horizontal = 12.dp),
                    decorationBox = { inner ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = DsIcons.search,
                                contentDescription = null,
                                tint = colors.textTertiary,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (needle.isEmpty()) {
                                    Text(tr("搜索会话"), fontSize = (DsTokens.fs15 * scale).sp, color = colors.textTertiary)
                                }
                                inner()
                            }
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
                // 全选 / 取消全选
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            if (allSelected) {
                                selectedIds.clear()
                            } else {
                                selectedIds.clear()
                                selectedIds.addAll(visible.map { it.id })
                            }
                        }
                        .padding(vertical = 8.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CheckBox(allSelected)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (allSelected) tr("取消全选") else tr("全选"),
                        fontSize = (DsTokens.fs15 * scale).sp,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        tr("已选 %s 项").format(selectedIds.size),
                        fontSize = (DsTokens.fs13 * scale).sp,
                        color = colors.textTertiary,
                    )
                }
                Spacer(Modifier.height(2.dp))
                // 会话列表：限高滚动，避免弹窗超出屏幕
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (visible.isEmpty()) {
                        Text(
                            if (needle.isBlank()) tr("还没有历史对话") else tr("没有匹配的会话"),
                            fontSize = (DsTokens.fs14 * scale).sp,
                            color = colors.textTertiary,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                    visible.forEach { session ->
                        val on = selectedIds.contains(session.id)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    if (on) selectedIds.remove(session.id) else selectedIds.add(session.id)
                                }
                                .padding(vertical = 9.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CheckBox(on)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                session.title.ifBlank { tr("新对话") },
                                fontSize = (DsTokens.fs15 * scale).sp,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
        footer = {
            DsButton(io.github.citynanflower.deepseekchat.ui.i18n.tr("取消"), style = DsButtonStyle.Outlined, onClick = onDismiss)
            DsButton(tr("导出全部"), onClick = onExportAll)
            DsButton(
                tr("导出所选"),
                enabled = selectedIds.isNotEmpty(),
                onClick = { onExportSelected(selectedIds.toList()) },
            )
        },
    )
}

private fun visibleSessions(sessions: List<SessionSummary>, needle: String) =
    if (needle.isBlank()) {
        sessions
    } else {
        sessions.filter { it.title.lowercase().contains(needle.trim().lowercase()) }
    }

@Composable
private fun CheckBox(on: Boolean, indeterminate: Boolean = false) {
    val colors = LocalDeepSeekColors.current
    val filled = on || indeterminate
    Box(
        Modifier
            .size((18 * LocalIconScale.current).dp)
            .clip(CircleShape)
            .background(if (filled) colors.brand else Color.Transparent)
            .border(1.5.dp, if (filled) colors.brand else colors.textCaption, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        when {
            on -> Icon(DsIcons.check, contentDescription = null, tint = Color.White, modifier = Modifier.size((10 * LocalIconScale.current).dp))
            indeterminate -> Box(
                Modifier
                    .size(width = (8 * LocalIconScale.current).dp, height = 1.5.dp)
                    .background(Color.White, CircleShape),
            )
        }
    }
}

@Composable
private fun SharedSessionsPage(
    records: List<io.github.citynanflower.deepseekchat.data.SharedRecord>,
    onOpen: (String, String?) -> Unit,
    onDelete: (String) -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    if (records.isEmpty()) {
        SettingsCard {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    tr("还没有分享过的对话"),
                    fontSize = (DsTokens.fs14 * scale).sp,
                    lineHeight = (22 * scale).sp,
                    color = colors.textTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 10.dp),
                )
                Text(
                    tr("分享过的对话会出现在这里。"),
                    fontSize = (DsTokens.fs12 * scale).sp,
                    lineHeight = (18 * scale).sp,
                    color = colors.textTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp, start = 10.dp, end = 10.dp),
                )
            }
        }
    } else {
        SettingsCard {
            records.forEachIndexed { index, record ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(record.sessionId, record.anchorMessageId) }
                        .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.codeBackground),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = when (record.format) {
                                "image" -> DsIcons.image
                                "excerpt" -> DsIcons.textSelect
                                else -> DsIcons.download
                            },
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        androidx.compose.material3.Text(
                            record.title.ifBlank { io.github.citynanflower.deepseekchat.ui.i18n.tr("新对话") },
                            fontSize = (15 * scale).sp,
                            lineHeight = (22 * scale).sp,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val time = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                            .format(java.util.Date(record.sharedAt))
                        val formatLabel = when (record.format) {
                            "image" -> io.github.citynanflower.deepseekchat.ui.i18n.tr("图片")
                            "excerpt" -> io.github.citynanflower.deepseekchat.ui.i18n.tr("摘录")
                            else -> "Markdown"
                        }
                        val groupsText = tr("%s 组").format(record.groups)
                        Text(
                            "$formatLabel · $groupsText · $time",
                            fontSize = (12 * scale).sp,
                            lineHeight = (18 * scale).sp,
                            color = colors.textTertiary,
                            maxLines = 1,
                        )
                        // 摘录记录补一行内容预览：一眼能看出分享的是哪段话
                        val excerptPreview = record.excerpt
                            ?.replace('\n', ' ')
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() }
                        if (excerptPreview != null) {
                            Text(
                                excerptPreview,
                                fontSize = (12 * scale).sp,
                                lineHeight = (18 * scale).sp,
                                color = colors.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 1.dp),
                            )
                        }
                    }
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null,
                                onClick = { onDelete(record.sessionId) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = DsIcons.trash,
                            contentDescription = io.github.citynanflower.deepseekchat.ui.i18n.tr("删除记录"),
                            tint = colors.textTertiary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                if (index < records.lastIndex) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 58.dp, end = 12.dp)
                            .height(0.5.dp)
                            .background(colors.border),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            tr("仅记录本机分享历史。"),
            fontSize = (DsTokens.fs12 * scale).sp,
            lineHeight = (18 * scale).sp,
            color = colors.textTertiary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun FontSizePage(state: ChatUiState, vm: ChatViewModel) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val iconScale = io.github.citynanflower.deepseekchat.ui.LocalIconScale.current
    val isDark = io.github.citynanflower.deepseekchat.ui.LocalIsDark.current
    val store = io.github.citynanflower.deepseekchat.data.SettingsStore
    val levels = store.FONT_LEVELS
    val follow = state.settings.fontSizeFollowSystem
    // 跟随系统时档位 = 系统字号映射档（滑杆跳档）；预览文字取主题层生效比例 → 开关跟随不跳字
    val sysFontScale = androidx.compose.ui.platform.LocalConfiguration.current.fontScale
    val level = if (follow) store.systemFontLevel(sysFontScale) else state.settings.fontSizeLevel
    val index = levels.indexOf(level).coerceIn(0, levels.lastIndex)
    val stdIndex = levels.indexOf(store.STANDARD_FONT_LEVEL).coerceAtLeast(0)
    val effective = scale
    Column(Modifier.fillMaxSize()) {
        // 预览区（官方 q17/uj1）：用户气泡(右下小尾) + 两条助手纯文本，17sp/26sp
        Column(Modifier.fillMaxWidth().padding(top = 53.dp)) {
            BoxWithConstraints(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 15.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    Modifier
                        .widthIn(max = maxWidth * 0.85f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (isDark) Color(0xFF333333) else Color(0xFFEDF3FE))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        tr("预览文字大小"),
                        fontSize = (17 * effective).sp,
                        lineHeight = (26 * effective).sp,
                        color = colors.textPrimary,
                    )
                }
            }
            Text(
                tr("拖动滑块调整字号。"),
                fontSize = (17 * effective).sp,
                lineHeight = (26 * effective).sp,
                color = colors.textPrimary,
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 27.dp),
            )
            Text(
                tr("如果在使用过程中存在问题或建议，可反馈给我们。"),
                fontSize = (17 * effective).sp,
                lineHeight = (26 * effective).sp,
                color = colors.textPrimary,
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 27.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        // 贴底面板（官方 pn6/bu2）：仅上方两角 16dp、白底(深#292929)、padding 16/20/16/16
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(colors.surface)
                .padding(start = 24.dp, top = 12.dp, end = 15.dp, bottom = 36.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    tr("跟随系统"),
                    fontSize = (16 * scale).sp,
                    lineHeight = (24 * scale).sp,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                DSSwitch(on = follow, onChange = vm::setFontSizeFollowSystem)
            }
            Spacer(Modifier.height(14.dp))
            // 两端 A = 官方矢量 16×26dp（随图标比例缩放）；「标准」固定标签钉在标准刻度上方、可点重置
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    FontGlyph(height = (26 * iconScale).dp, large = false)
                    FontGlyph(height = (26 * iconScale).dp, large = true)
                }
                Text(
                    tr("标准"),
                    fontSize = (12 * scale).sp,
                    lineHeight = (18 * scale).sp,
                    color = colors.textTertiary,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = maxWidth * (stdIndex.toFloat() / (levels.size - 1).coerceAtLeast(1)))
                        .graphicsLayer { translationX = -size.width / 2f }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (follow) vm.setFontSizeFollowSystem(false)
                            vm.setFontSizeLevel(store.STANDARD_FONT_LEVEL)
                        },
                )
            }
            DsScaleSlider(
                index = index,
                count = levels.size,
                onIndexChange = {
                    // 跟随系统时拖动滑杆 = 自动脱离跟随（不锁死）
                    if (follow) vm.setFontSizeFollowSystem(false)
                    vm.setFontSizeLevel(levels[it])
                },
            )
        }
    }
}

@Composable
private fun PersonalizePage(state: ChatUiState, vm: ChatViewModel, onPresets: () -> Unit) {
    val colors = LocalDeepSeekColors.current

    // 个性化：通用 / 创作 两组（§20.5），组内单卡、卡距 28dp
    Text(
        io.github.citynanflower.deepseekchat.ui.i18n.tr("通用"),
        fontSize = (DsTokens.fs13 * LocalFontScale.current).sp,
        lineHeight = (20 * LocalFontScale.current).sp,
        color = colors.textTertiary,
        modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
    )
    SettingsCard {
        SwitchRow(io.github.citynanflower.deepseekchat.ui.i18n.tr("思考内容自动折叠"), state.settings.thinkingAutoCollapse, vm::setThinkingAutoCollapse)
    }
    Text(
        io.github.citynanflower.deepseekchat.ui.i18n.tr("开启后，思考结束后将自动折叠思考内容"),
        fontSize = (DsTokens.fs13 * LocalFontScale.current).sp,
        lineHeight = (20 * LocalFontScale.current).sp,
        color = colors.textTertiary,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp),
    )
    Spacer(Modifier.height(28.dp))
    SettingsCard {
        SwitchRow(io.github.citynanflower.deepseekchat.ui.i18n.tr("开启模式选择"), state.settings.showModeSelector, vm::setShowModeSelector)
    }
    if (!state.settings.showModeSelector) {
        Spacer(Modifier.height(28.dp))
        Text(
            tr("选择你的默认模式"),
            fontSize = (DsTokens.fs13 * LocalFontScale.current).sp,
            lineHeight = (20 * LocalFontScale.current).sp,
            color = colors.textTertiary,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
        )
        SettingsCard {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeId.entries.forEach { mode ->
                val selected = state.settings.defaultMode == mode.wire
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) colors.brandSoft else colors.codeBackground)
                        .clickable { vm.setDefaultMode(mode) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        mode.label,
                        style = DsRowTextStyle(),
                        color = if (selected) colors.brand else colors.textSecondary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
    }
    Spacer(Modifier.height(28.dp))
    Text(
        io.github.citynanflower.deepseekchat.ui.i18n.tr("创作"),
        fontSize = (DsTokens.fs13 * LocalFontScale.current).sp,
        lineHeight = (20 * LocalFontScale.current).sp,
        color = colors.textTertiary,
        modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
    )
    // 创作模式温度：从输入区工具条移到个性化，全局生效（预设/体裁仍留在输入区）
    SettingsCard {
        Column(Modifier.padding(start = 13.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingsCardTitle(
                    io.github.citynanflower.deepseekchat.ui.i18n.tr("创作温度"),
                    Modifier.weight(1f),
                )
                Text(
                    String.format("%.2f", state.settings.createTemperature),
                    fontSize = (DsTokens.fs14 * LocalFontScale.current).sp,
                    color = colors.textSecondary,
                )
            }
            Spacer(Modifier.height(10.dp))
            DsMiniSlider(
                value = state.settings.createTemperature.toFloat(),
                valueRange = 0.85f..1f,
                onValueChange = { vm.setCreateTemperature(it.toDouble()) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    Text(
        io.github.citynanflower.deepseekchat.ui.i18n.tr("仅在创作模式（非思考请求）生效，越高越发散。"),
        fontSize = (DsTokens.fs13 * LocalFontScale.current).sp,
        lineHeight = (20 * LocalFontScale.current).sp,
        color = colors.textTertiary,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp),
    )
    Spacer(Modifier.height(28.dp))
    SettingsCard {
        NavRow(label = io.github.citynanflower.deepseekchat.ui.i18n.tr("预设管理")) { onPresets() }
    }

}

@Composable
private fun ContextPage(
    state: ChatUiState,
    vm: ChatViewModel,
    onCurrentChatY: (Int) -> Unit = {},
) {
    val colors = LocalDeepSeekColors.current
    val session = state.active
    var confirmClear by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(0) }
    val managerOn = state.settings.contextManagerEnabled

    GroupLabel(tr("上下文与记忆"), first = true)
    SettingsCard {
        SwitchRow(io.github.citynanflower.deepseekchat.ui.i18n.tr("启用上下文与记忆"), managerOn, vm::setContextManagerEnabled)
    }
    Spacer(Modifier.height(10.dp))
    Text(
        if (managerOn) {
            tr("显示用量与上下文占用；按预算自动裁剪压缩、注入长期记忆（自动压缩随开关生效，不可单独关闭）。")
        } else {
            tr("关闭后按完整历史发送，不显示用量。")
        },
        fontSize = (DsTokens.fs13 * scaleOf()).sp,
        lineHeight = (20 * scaleOf()).sp,
        color = colors.textTertiary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )

    GroupLabel(io.github.citynanflower.deepseekchat.ui.i18n.tr("预算档位"))
    BudgetSection(state, vm)
    if (session == null) {
        Spacer(Modifier.height(16.dp))
        Text(
            tr("暂无当前对话"),
            fontSize = (DsTokens.fs13 * scaleOf()).sp,
            color = colors.textTertiary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        return
    }
    val usage = remember(session, state.settings.contextBudget, managerOn) {
        analyzeSessionContext(
            session,
            resolveContextBudget(state.settings.contextBudget, session.modeId),
            managerOn,
        )
    }
    val priceModel = remember(session.modeId, session.createModel) {
        resolveSessionProfile(session.modeId, session.createModel).model
    }
    // 冷却倒计时：每 10 秒刷新一次剩余时间（不触发 usage 重算）
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(session.id) {
        while (true) {
            kotlinx.coroutines.delay(10_000)
            now = System.currentTimeMillis()
        }
    }
    val cooldown = remember(session, now) {
        io.github.citynanflower.deepseekchat.context.memoryCooldownState(session, now)
    }

    Box(
        Modifier.onGloballyPositioned {
            onCurrentChatY(it.positionInWindow().y.toInt())
        },
    ) {
        GroupLabel(io.github.citynanflower.deepseekchat.ui.i18n.tr("当前对话"))
    }
    ContextTabs(selected = tab, onSelect = { tab = it })
    Spacer(Modifier.height(10.dp))
    if (tab == 0) {
        OccupancyTab(session, usage, priceModel)
    } else {
        MemoryTab(
            session = session,
            cooldown = cooldown,
            streaming = state.streaming,
            autoMemory = state.settings.autoMemory,
            onCompact = { vm.compactContext() },
            onClear = { confirmClear = true },
        )
    }
    Spacer(Modifier.height(10.dp))
    Text(
        tr("Token 为估算值，以服务端用量为准。"),
        fontSize = (DsTokens.fs13 * scaleOf()).sp,
        color = colors.textTertiary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
    if (confirmClear) {
        ConfirmDialog(
            title = tr("清除长期记忆"),
            body = tr("删除当前对话的长期记忆摘要，原始历史消息不受影响。"),
            confirm = tr("清除"),
            danger = true,
            onConfirm = { confirmClear = false; vm.clearMemory() },
            onDismiss = { confirmClear = false },
        )
    }
}

/** 预算档位：跟随模式（默认）+ 三档覆盖；管理器关闭时整块置灰并注明「开启后生效」。 */
@Composable
private fun BudgetSection(state: ChatUiState, vm: ChatViewModel) {
    val colors = LocalDeepSeekColors.current
    val scale = scaleOf()
    val managerOn = state.settings.contextManagerEnabled
    val follow = budgetFollowsMode(state.settings.contextBudget)
    val modeId = state.active?.modeId ?: "chat"
    val effective = resolveContextBudget(state.settings.contextBudget, modeId)
    var customOpen by remember { mutableStateOf(false) }
    val modeLabel = when (modeId) {
        "expert" -> io.github.citynanflower.deepseekchat.ui.i18n.tr("专家")
        "create" -> io.github.citynanflower.deepseekchat.ui.i18n.tr("创作")
        else -> io.github.citynanflower.deepseekchat.ui.i18n.tr("极速")
    }
    SettingsCard(Modifier.then(if (managerOn) Modifier else Modifier.alpha(0.45f))) {
        BudgetRow(
            title = tr("跟随模式"),
            desc = tr("极速 128K · 专家/创作 256K"),
            selected = follow,
            enabled = managerOn,
            value = if (follow) "$modeLabel ${formatTokens(limitsFor(effective).softLimit)}" else null,
            onClick = { vm.followContextBudget() },
        )
        ContextBudgetId.entries.forEach { budget ->
            BudgetRow(
                title = budget.label,
                desc = budget.desc,
                selected = !follow && state.settings.contextBudget == budget.wire,
                enabled = managerOn,
                value = null,
                divider = true,
                onClick = { vm.setContextBudget(budget) },
            )
        }
        BudgetRow(
            title = io.github.citynanflower.deepseekchat.ui.i18n.tr("自定义"),
            desc = io.github.citynanflower.deepseekchat.ui.i18n.tr("拖动选择 16K–512K"),
            selected = state.settings.contextBudget == BUDGET_CUSTOM,
            enabled = managerOn,
            value = if (state.settings.contextBudget == BUDGET_CUSTOM) {
                "${state.settings.contextBudgetCustomK}K"
            } else {
                null
            },
            divider = true,
            onClick = { customOpen = true },
        )
    }
    if (customOpen) {
        var k by remember { mutableStateOf(state.settings.contextBudgetCustomK.toFloat()) }
        DSDialog(
            title = io.github.citynanflower.deepseekchat.ui.i18n.tr("自定义上下文预算"),
            onDismiss = { customOpen = false },
            content = {
                Text(
                    io.github.citynanflower.deepseekchat.ui.i18n.tr("上限 %dK tokens（服务端硬窗口 1M）").format(k.toInt()),
                    fontSize = (DsTokens.fs15 * scale).sp,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(10.dp))
                DsMiniSlider(
                    value = k,
                    valueRange = 16f..512f,
                    onValueChange = { k = (it / 16f).toInt() * 16f },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            footer = {
                DsButton(text = tr("取消"), style = DsButtonStyle.Outlined, onClick = { customOpen = false })
                DsButton(text = tr("确定"), onClick = {
                    vm.setContextBudgetCustomK(k.toInt())
                    customOpen = false
                })
            },
        )
    }
    Text(
        if (!managerOn) {
            io.github.citynanflower.deepseekchat.ui.i18n.tr("开启后生效")
        } else {
            io.github.citynanflower.deepseekchat.ui.i18n.tr(
                tr("当前生效：") +
                    (if (follow) io.github.citynanflower.deepseekchat.ui.i18n.tr("跟随模式") + " · " else "") +
                    "$modeLabel ${formatTokens(limitsFor(effective).softLimit)}",
            )
        },
        fontSize = (DsTokens.fs13 * scale).sp,
        color = colors.textTertiary,
        modifier = Modifier.padding(start = 16.dp, top = 8.dp),
    )
}

@Composable
private fun BudgetRow(
    title: String,
    desc: String,
    selected: Boolean,
    enabled: Boolean,
    value: String?,
    divider: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = scaleOf()
    val haptic = io.github.citynanflower.deepseekchat.ui.components.rememberHaptics()
    Column(Modifier.fillMaxWidth()) {
        // 档位之间加分割线（首行不画），左内缩对齐行文字基准。
        // 用 1dp 而不是 0.5dp：0.5dp 在 2.6x 密度下取整时会在 1px/2px 之间跳，用户会看到粗细不一。
        if (divider) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp)
                    .height(1.dp)
                    .background(colors.border),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled) {
                    haptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Select)
                    onClick()
                }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = (DsTokens.fs16 * scale).sp, color = colors.textPrimary)
                Text(desc, fontSize = (DsTokens.fs13 * scale).sp, color = colors.textTertiary)
            }
            if (value != null) {
                Text(
                    value,
                    fontSize = (DsTokens.fs13 * scale).sp,
                    color = colors.textTertiary,
                    modifier = Modifier.padding(end = 6.dp),
                )
            }
            if (selected) SoftChip(tr("当前"), colors.brand)
        }
    }
}

/** 「占用 / 记忆」两个 tab（§19.4、§25.3）。 */
@Composable
private fun ContextTabs(selected: Int, onSelect: (Int) -> Unit) {
    val colors = LocalDeepSeekColors.current
    val scale = scaleOf()
    val haptic = io.github.citynanflower.deepseekchat.ui.components.rememberHaptics()
    Row(
        Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            // #FAFAFA 与页面底色几乎同色，分段控件看不出轨道：用略深的浅灰
            .background(if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) Color(0xFF2C2C2E) else Color(0xFFEDEDF0))
            .padding(3.dp),
    ) {
        listOf(tr("占用"), tr("记忆")).forEachIndexed { index, label ->
            val active = index == selected
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(15.dp))
                    .then(
                        if (active) {
                            Modifier.background(
                                if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) {
                                    Color(0xFF3A3A3C)
                                } else {
                                    Color.White
                                }
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clickable {
                        haptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Select)
                        onSelect(index)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontSize = (DsTokens.fs14 * scale).sp,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    color = if (active) colors.textPrimary else colors.textTertiary,
                )
            }
        }
    }
}

private data class ContextItem(val label: String, val tokens: Int, val color: Color, val percent: Int)

@Composable
private fun OccupancyTab(
    session: io.github.citynanflower.deepseekchat.local.LocalSession,
    usage: io.github.citynanflower.deepseekchat.context.ContextUsage,
    priceModel: io.github.citynanflower.deepseekchat.api.ChatModel,
) {
    val colors = LocalDeepSeekColors.current
    val scale = scaleOf()
    val approx = if (usage.measured) "≈" else ""
    val breakdown = usage.breakdown
    val content = usage.contentTokens.coerceAtLeast(1)
    fun pct(tokens: Int): Int = ((tokens * 100.0) / content).toInt().coerceIn(0, 100)

    // 分类与配色对齐 DSH「当前上下文」：系统提示词/记忆/工具/工具结果/用户/附件/助手/预留
    val items = buildList {
        if (breakdown.systemPrompt > 0) add(ContextItem(tr("系统提示词"), breakdown.systemPrompt, Color(0xFF7C5CFF), pct(breakdown.systemPrompt)))
        // 记忆摘要在上下文里的身份是「注入内容」：标注来源（长期记忆）与去向（system 注入）
        if (breakdown.memory > 0) add(ContextItem(tr("注入记忆（长期记忆）"), breakdown.memory, Color(0xFFA855F7), pct(breakdown.memory)))
        if (breakdown.attachments > 0) add(ContextItem(tr("附件"), breakdown.attachments, Color(0xFF06B6D4), pct(breakdown.attachments)))
        if (breakdown.toolResults > 0) add(ContextItem(tr("工具结果"), breakdown.toolResults, Color(0xFF14B8A6), pct(breakdown.toolResults)))
        if (breakdown.tools > 0) add(ContextItem(tr("工具定义"), breakdown.tools, Color(0xFFF59E0B), pct(breakdown.tools)))
        if (breakdown.userMessages > 0) add(ContextItem(tr("用户消息"), breakdown.userMessages, Color(0xFF22C55E), pct(breakdown.userMessages)))
        if (breakdown.assistantMessages > 0) add(ContextItem(tr("助手消息"), breakdown.assistantMessages, Color(0xFF3B82F6), pct(breakdown.assistantMessages)))
    }

    // 点击项目/色块 → 贴在该行右侧的黑色小卡片显示占比，2 秒自动消失。
    // 坐标用「卡片内相对 y」而不是窗口坐标：窗口坐标在 Popup/滚动容器里容易偏，之前黑卡会跑到标题栏上。
    var tipItem by remember { mutableStateOf<ContextItem?>(null) }
    var tipY by remember { mutableStateOf(0f) }
    LaunchedEffect(tipItem) {
        if (tipItem != null) {
            kotlinx.coroutines.delay(2000)
            tipItem = null
        }
    }

    SettingsCard {
        Box {
            Column(
                Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .pointerInput(Unit) {
                        // 点卡片空白处关闭小卡片（子项的手势会先消费，不会误清）
                        detectTapGestures(onTap = { tipItem = null })
                    },
            ) {
                // 三个卡片统一：首行「标题（左）+ 主数值（右）」，同字号加粗
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        io.github.citynanflower.deepseekchat.ui.i18n.tr("上下文占用"),
                        fontSize = (16 * scale).sp,
                        lineHeight = (24 * scale).sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${usage.percent}%",
                        fontSize = (16 * scale).sp,
                        lineHeight = (24 * scale).sp,
                        fontWeight = FontWeight.Bold,
                        color = if (usage.percent >= 85) colors.danger else colors.textPrimary,
                    )
                }
                Spacer(Modifier.height(4.dp))
                // 第二行：轮次（左）+ token 用量/上限（右），字号与图例一致
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        io.github.citynanflower.deepseekchat.ui.i18n.tr("%d/%d 轮").format(usage.plan.includedRounds, usage.plan.totalRounds),
                        fontSize = (14 * scale).sp,
                        color = colors.textTertiary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "$approx${formatTokens(usage.contentTokens)} / ${formatTokens(usage.limits.softLimit)} tokens",
                        fontSize = (14 * scale).sp,
                        color = colors.textTertiary,
                    )
                }
                Spacer(Modifier.height(10.dp))
                ContextBreakdownBar(
                    items = items,
                    content = usage.contentTokens,
                    limit = usage.limits.softLimit,
                    onPick = { item, y -> tipItem = item; tipY = y },
                )
                Spacer(Modifier.height(8.dp))
                items.forEach { item ->
                    ContextLegendRow(item, scale) { y -> tipItem = item; tipY = y }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    when {
                        usage.measured ->
                            io.github.citynanflower.deepseekchat.ui.i18n.tr("基于上一轮实测 + 本轮新增估算；分类按估算比例分摊")
                        // 有服务端用量、但当前分支已被预算裁剪：实测集合与将要发送的不一致，退回估算
                        usage.lastUsage != null && usage.plan.droppedRounds > 0 ->
                            io.github.citynanflower.deepseekchat.ui.i18n.tr("已裁掉旧轮次，按实际发送内容本地估算")
                        else ->
                            io.github.citynanflower.deepseekchat.ui.i18n.tr("本地估算（尚无服务端用量）")
                    },
                    fontSize = (12 * scale).sp,
                    lineHeight = (18 * scale).sp,
                    color = colors.textTertiary,
                )
                if (usage.outputReserve > 0) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        tr("另有输出预留 %s（不计入已用，用于本轮回答）").format(formatTokens(usage.outputReserve)),
                        fontSize = (12 * scale).sp,
                        lineHeight = (18 * scale).sp,
                        color = colors.textTertiary,
                    )
                }
                if (usage.plan.droppedRounds > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tr("共 %s 轮，已裁掉最旧 %s 轮").format(usage.plan.totalRounds, usage.plan.droppedRounds) +
                            tr("（约 %s tokens 未发送）").format(formatTokens(usage.plan.totalTokens - usage.plan.includedTokens)),
                        fontSize = (12 * scale).sp,
                        lineHeight = (18 * scale).sp,
                        color = colors.textTertiary,
                    )
                }
            }
            // 黑卡：贴在点击行右侧（卡片内相对坐标），2s 自动消失
            tipItem?.let { item ->
                val density = androidx.compose.ui.platform.LocalDensity.current
                val yOffset = with(density) { (tipY - 16.dp.toPx()).coerceAtLeast(0f).toDp() }
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 12.dp)
                        .offset(y = yOffset)
                        .width(124.dp)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xF20F1115)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        io.github.citynanflower.deepseekchat.ui.i18n.tr("占已用上下文 %s").format("${item.percent}%"),
                        fontSize = (13 * scale).sp,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    SettingsCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            CumulativeCostCard(
                io.github.citynanflower.deepseekchat.data.UsagePricing.sessionCost(session, priceModel),
            )
        }
    }
}

/** 分段彩条：已用内容按分类着色，剩余额度用斜纹表示（DSH 同款）；点击某段弹占比卡片。 */
@Composable
private fun ContextBreakdownBar(
    items: List<ContextItem>,
    content: Int,
    limit: Int,
    onPick: (ContextItem, Float) -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val total = limit.coerceAtLeast(1)
    val remain = (total - content).coerceAtLeast(0)
    Row(
        Modifier
            .fillMaxWidth()
            .height(16.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(colors.codeBackground),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.filter { it.tokens > 0 }.forEach { item ->
            var top by remember(item.label) { mutableStateOf(0f) }
            Box(
                Modifier
                    .weight(item.tokens.toFloat())
                    .fillMaxHeight()
                    .onGloballyPositioned { top = it.positionInParent().y }
                    .pointerInput(item.label) {
                        detectTapGestures { point -> onPick(item, top + point.y) }
                    }
                    .background(item.color),
            )
        }
        if (remain > 0) {
            Box(
                Modifier
                    .weight(remain.toFloat())
                    .fillMaxHeight()
                    .drawBehind {
                        drawRect(Color(0xFFF0F1F3))
                        val step = 12f
                        val stroke = 3f
                        var x = -size.height
                        while (x < size.width) {
                            drawLine(
                                Color(0xFFE1E3E8),
                                start = androidx.compose.ui.geometry.Offset(x, size.height),
                                end = androidx.compose.ui.geometry.Offset(x + size.height, 0f),
                                strokeWidth = stroke,
                            )
                            x += step
                        }
                    },
            )
        }
    }
}

/** 图例单列（两列在 400dp 宽下会互相挤压）：色块 + 名称 + 数值；点击弹占比卡片。 */
@Composable
private fun ContextLegendRow(
    item: ContextItem,
    scale: Float,
    onShow: (Float) -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    var top by remember(item.label) { mutableStateOf(0f) }
    Row(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { top = it.positionInParent().y }
            .pointerInput(item.label) {
                detectTapGestures { point -> onShow(top + point.y) }
            }
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(item.color))
        Spacer(Modifier.width(8.dp))
        Text(
            io.github.citynanflower.deepseekchat.ui.i18n.tr(item.label),
            fontSize = (14 * scale).sp,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            "≈${formatTokens(item.tokens)}",
            fontSize = (14 * scale).sp,
            color = colors.textTertiary,
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    val colors = LocalDeepSeekColors.current
    val scale = scaleOf()
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            io.github.citynanflower.deepseekchat.ui.i18n.tr(label),
            fontSize = (DsTokens.fs13 * scale).sp,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(value, fontSize = (DsTokens.fs13 * scale).sp, color = colors.textSecondary)
    }
}

@Composable
private fun MemoryTab(
    session: io.github.citynanflower.deepseekchat.local.LocalSession,
    cooldown: io.github.citynanflower.deepseekchat.context.MemoryCooldownState,
    streaming: Boolean,
    autoMemory: Boolean,
    onCompact: () -> Unit,
    onClear: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = scaleOf()
    val memory = session.memory?.trim().orEmpty()
    val enabled = !streaming && !cooldown.blocked
    val reason = when {
        streaming -> io.github.citynanflower.deepseekchat.ui.i18n.tr("生成中，暂时不能整理。")
        cooldown.blocked -> buildString {
            append(cooldownText(cooldown))
            if (cooldown.remainingRounds > 0) {
                if (isNotEmpty()) append(" · ")
                append(io.github.citynanflower.deepseekchat.ui.i18n.tr("还需 %d 轮").format(cooldown.remainingRounds))
            }
        }
        else -> null
    }
    SettingsCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    io.github.citynanflower.deepseekchat.ui.i18n.tr("长期记忆"),
                    fontSize = (16 * scale).sp,
                    lineHeight = (24 * scale).sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    io.github.citynanflower.deepseekchat.ui.i18n.tr("%d 字").format(memory.length),
                    fontSize = (16 * scale).sp,
                    lineHeight = (24 * scale).sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                buildString {
                    append(io.github.citynanflower.deepseekchat.ui.i18n.tr("自动压缩随开关自动生效"))
                    session.memoryUpdatedAt?.let { at ->
                        append(io.github.citynanflower.deepseekchat.ui.i18n.tr(" · 最近整理 "))
                        append(relativeTime(at))
                    }
                },
                fontSize = (12 * scale).sp,
                lineHeight = (18 * scale).sp,
                color = colors.textTertiary,
            )
            Spacer(Modifier.height(8.dp))
            if (memory.isNotEmpty()) {
                // 浅灰底圆角文本框；过长时限高内部滚动，不把页面撑长。
                // blockParentScroll 必须在 verticalScroll 外侧（Modifier 链左侧）才能截获
                // 内层到顶/到底后的剩余滚动，否则会继续带动整页滚动。
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.codeBackground)
                        .blockParentScroll()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        memory,
                        fontSize = (DsTokens.fs14 * scale).sp,
                        lineHeight = (22 * scale).sp,
                        color = colors.textSecondary,
                    )
                }
            } else {
                Text(
                    tr("尚未整理。整理只生成摘要，原始消息保留。"),
                    fontSize = (DsTokens.fs14 * scale).sp,
                    lineHeight = (22 * scale).sp,
                    color = colors.textTertiary,
                )
            }
            Spacer(Modifier.height(12.dp))
            // 「立即整理」独占记忆 tab 的主按钮：开启感明确、防误触（§19.4）
            DsButton(
                text = tr("立即整理"),
                onClick = onCompact,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
            if (reason != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    reason,
                    fontSize = (12 * scale).sp,
                    lineHeight = (18 * scale).sp,
                    color = colors.textTertiary,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                tr("整理会产生一次摘要请求并计入消耗。"),
                fontSize = (12 * scale).sp,
                lineHeight = (18 * scale).sp,
                color = colors.textTertiary,
            )
            // 整理事件记录（参考 dsh-context 的 Context Events）：何时、为何、覆盖多少轮
            if (session.memoryEvents.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    tr("整理记录（最近 3 次）"),
                    fontSize = (12 * scale).sp,
                    lineHeight = (18 * scale).sp,
                    color = colors.textTertiary,
                )
                session.memoryEvents.takeLast(3).reversed().forEach { event ->
                    val source = if (event.source == "auto") tr("自动") else tr("手动")
                    Text(
                        tr("%s · %s · 覆盖 %s 轮 · %s 字").format(relativeTime(event.at), source, event.rounds, event.chars),
                        fontSize = (12 * scale).sp,
                        lineHeight = (18 * scale).sp,
                        color = colors.textTertiary,
                    )
                }
            }
            if (memory.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(colors.border),
                )
                Text(
                    tr("清除记忆"),
                    fontSize = (DsTokens.fs15 * scale).sp,
                    lineHeight = (22 * scale).sp,
                    color = colors.danger,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = onClear,
                        )
                        .padding(vertical = 8.dp),
                )
            }
        }
    }
}

private fun cooldownText(state: io.github.citynanflower.deepseekchat.context.MemoryCooldownState): String {
    if (state.remainingMs <= 0) return ""
    val totalSeconds = (state.remainingMs + 999) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes > 0) {
        tr("%s 分 %s 秒后可整理").format(minutes, seconds)
    } else {
        tr("%s 秒后可整理").format(seconds)
    }
}

private fun relativeTime(at: Long): String {
    val delta = (System.currentTimeMillis() - at).coerceAtLeast(0)
    val minutes = delta / 60_000
    return when {
        minutes < 1 -> tr("刚刚")
        minutes < 60 -> tr("%s 分钟前").format(minutes)
        minutes < 24 * 60 -> tr("%s 小时前").format(minutes / 60)
        else -> tr("%s 天前").format(minutes / (24 * 60))
    }
}

@Composable
private fun scaleOf(): Float = LocalFontScale.current

@Composable
private fun PresetsPage(state: ChatUiState, vm: ChatViewModel) {
    val colors = LocalDeepSeekColors.current
    var editing by remember { mutableStateOf<LocalPreset?>(null) }
    var viewing by remember { mutableStateOf<LocalPreset?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<LocalPreset?>(null) }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            tr("内置「大肥鱼」+ 自建创作预设"),
            fontSize = (DsTokens.fs13 * LocalFontScale.current).sp,
            color = colors.textTertiary,
            modifier = Modifier.weight(1f),
        )
        DsButton(io.github.citynanflower.deepseekchat.ui.i18n.tr("新建预设"), onClick = { creating = true })
    }
    Spacer(Modifier.height(8.dp))
    var menuPreset by remember { mutableStateOf<LocalPreset?>(null) }
    // 每张预设卡片的窗口坐标中心：长按操作菜单贴着被按的卡片弹出（不再固定在屏幕底部）
    // 预设行的窗口 bounds：菜单要贴在行下方（放不下翻到上方），不能停在按压点附近
    val presetRects = remember { androidx.compose.runtime.mutableStateMapOf<String?, androidx.compose.ui.geometry.Rect>() }
    state.presets.forEach { preset ->
        // 统一的按住阈值：预设行与会话行同一套长按口径（§24.7）
        val presetInteraction = remember { MutableInteractionSource() }
        SettingsCard(Modifier.padding(bottom = 8.dp)) {
            Row(
                Modifier
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .onGloballyPositioned { coords ->
                        presetRects[preset.id] = coords.boundsInWindow()
                    }
                    .longPressRow(
                        interactionSource = presetInteraction,
                        // 点击 = 查看（只读）；编辑只走右侧编辑键/长按菜单
                        onClick = { viewing = preset },
                        onLongPress = { menuPreset = preset },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Text(preset.name, fontSize = (16 * LocalFontScale.current).sp, lineHeight = (24 * LocalFontScale.current).sp, color = colors.textPrimary)
                        if (preset.id == io.github.citynanflower.deepseekchat.chat.BUILTIN_PRESET_ID) {
                            Spacer(Modifier.width(6.dp))
                            SoftChip(tr("内置"), colors.brand)
                        }
                    }
                    androidx.compose.material3.Text(
                        preset.system.take(60).replace('\n', ' '),
                        fontSize = (DsTokens.fs13 * LocalFontScale.current).sp,
                        color = colors.textTertiary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                DSIconButton(
                    icon = DsIcons.edit,
                    contentDescription = tr("编辑"),
                    onClick = { editing = preset },
                    size = 32.dp,
                    iconSize = 18.dp,
                    tint = colors.textSecondary,
                )
            }
        }
    }
    menuPreset?.let { preset ->
        DsMenu(
            expanded = true,
            onDismiss = { menuPreset = null },
            anchor = presetRects[preset.id],
            offset = androidx.compose.ui.unit.DpOffset(x = 0.dp, y = 6.dp),
        ) {
            DsActionMenuItem(io.github.citynanflower.deepseekchat.ui.i18n.tr("编辑"), icon = DsIcons.edit, onClick = { editing = preset; menuPreset = null })
            if (preset.id != io.github.citynanflower.deepseekchat.chat.BUILTIN_PRESET_ID) {
                DsActionMenuItem(io.github.citynanflower.deepseekchat.ui.i18n.tr("删除"), icon = DsIcons.trash, danger = true, divider = true, onClick = { deleting = preset; menuPreset = null })
            }
        }
    }
    if (creating || editing != null) {
        PresetEditDialog(
            preset = editing,
            onDismiss = { creating = false; editing = null },
            onSave = { name, system ->
                vm.savePreset(editing?.id, name, system)
                creating = false
                editing = null
            },
        )
    }
    viewing?.let { preset ->
        PresetViewDialog(
            preset = preset,
            onDismiss = { viewing = null },
            onEdit = {
                viewing = null
                editing = preset
            },
        )
    }
    deleting?.let { preset ->
        ConfirmDialog(
            title = io.github.citynanflower.deepseekchat.ui.i18n.tr("删除预设"),
            body = tr("确定删除预设「%s」？删除后不影响已有会话。").format(preset.name),
            confirm = tr("删除"),
            danger = true,
            onConfirm = { vm.deletePreset(preset.id.orEmpty()); deleting = null },
            onDismiss = { deleting = null },
        )
    }
}

/**
 * 预设查看（只读）：点击预设卡片进入。描述很长时在灰色圆角框内滚动，
 * 弹窗整体高度受限（DSDialog 78% 屏高），不会被内容拉长。
 */
@Composable
private fun PresetViewDialog(
    preset: LocalPreset,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    DSDialog(
        title = preset.name,
        onDismiss = onDismiss,
        content = {
            Column {
                Text(
                    io.github.citynanflower.deepseekchat.ui.i18n.tr("预设描述"),
                    fontSize = (DsTokens.fs12 * LocalFontScale.current).sp,
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.codeBackground)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    androidx.compose.material3.Text(
                        preset.system,
                        fontSize = (14 * LocalFontScale.current).sp,
                        lineHeight = 22.sp,
                        color = colors.textPrimary,
                    )
                }
            }
        },
        footer = {
            DsButton(io.github.citynanflower.deepseekchat.ui.i18n.tr("关闭"), style = DsButtonStyle.Outlined, onClick = onDismiss)
            DsButton(io.github.citynanflower.deepseekchat.ui.i18n.tr("编辑"), onClick = onEdit)
        },
    )
}

@Composable
private fun PresetEditDialog(
    preset: LocalPreset?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    var name by remember { mutableStateOf(preset?.name.orEmpty()) }
    var system by remember { mutableStateOf(preset?.system.orEmpty()) }
    DSDialog(
        title = if (preset == null) io.github.citynanflower.deepseekchat.ui.i18n.tr("新建预设") else io.github.citynanflower.deepseekchat.ui.i18n.tr("编辑预设"),
        onDismiss = onDismiss,
        content = {
            Column {
                BasicTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.codeBackground)
                        .padding(12.dp),
                    decorationBox = { inner ->
                        Box {
                            if (name.isEmpty()) {
                                Text(io.github.citynanflower.deepseekchat.ui.i18n.tr("预设名称"), style = DsRowTextStyle(), color = colors.textTertiary)
                            }
                            inner()
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
                // 描述限高 + 内部滚动：长文本不会把弹窗撑出屏幕
                BasicTextField(
                    value = system,
                    onValueChange = { system = it },
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 280.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.codeBackground)
                        .padding(12.dp),
                    decorationBox = { inner ->
                        Box {
                            if (system.isEmpty()) {
                                Text(
                                    tr("描述 AI 的人设、写作风格与禁忌……"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textTertiary,
                                )
                            }
                            inner()
                        }
                    },
                )
            }
        },
        footer = {
            DsButton(io.github.citynanflower.deepseekchat.ui.i18n.tr("取消"), style = DsButtonStyle.Outlined, onClick = onDismiss)
            DsButton(
                io.github.citynanflower.deepseekchat.ui.i18n.tr("保存"),
                enabled = name.isNotBlank() && system.isNotBlank(),
                onClick = { onSave(name, system) },
            )
        },
    )
}

// ---------------------------------------------------------------------------
// 通用设置组件
// ---------------------------------------------------------------------------

/** 设置行：40dp 高；icon 可空（未成年人模式无图标）；label fs15/值 fs15 */
/** 字体大小图标：官方 ic_font_size_small + ic_font_size_large 双矢量并排（18dp 高、底对齐、2dp 隙）。 */
/** 字号图标：自绘 A/a（替代官方双矢量，避免直接复用官方资源）。 */
@Composable
private fun FontGlyph(height: androidx.compose.ui.unit.Dp, large: Boolean) {
    val colors = LocalDeepSeekColors.current
    Box(
        Modifier.height(height).aspectRatio(16f / 26f),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Text(
            text = if (large) "A" else "a",
            fontSize = (height.value * 0.82f).sp,
            lineHeight = (height.value * 0.92f).sp,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
        )
    }
}

@Composable
private fun FontAAIcon(modifier: Modifier = Modifier) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Row(
        modifier.size((24 * LocalIconScale.current).dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((-2).dp),
    ) {
        FontGlyph(height = (16 * LocalIconScale.current).dp, large = false)
        FontGlyph(height = (22 * LocalIconScale.current).dp, large = true)
    }
}

@Composable
private fun NavRow(
    icon: androidx.compose.ui.graphics.painter.Painter? = null,
    label: String,
    value: String? = null,
    danger: Boolean = false,
    external: Boolean = false,
    showChevron: Boolean = true,
    customIcon: (@Composable () -> Unit)? = null,
    /** 设置页统一光学尺寸：以「朗读音色」为基准 18dp，全部行同一中线/左右边界 */
    iconSize: androidx.compose.ui.unit.Dp = 18.dp,
    onClick: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val haptic = io.github.citynanflower.deepseekchat.ui.components.rememberHaptics()
    val hasIcon = customIcon != null || icon != null
    Row(
        Modifier
            .fillMaxWidth()
            // 官方同机实测：行 min 48dp、行内 start 12 / end 6（卡片另供 16）、子项 gap 12（箭头 7）
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptic(io.github.citynanflower.deepseekchat.voice.HapticPattern.Tap)
                    onClick()
                },
            )
            .padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (customIcon != null) {
            Box(Modifier.size(24.dp * LocalIconScale.current), contentAlignment = Alignment.Center) {
                customIcon()
            }
            Spacer(Modifier.width(12.dp))
        } else if (icon != null) {
            // 官方同机实测图标 ink 14.1dp → 24dp 绘制（outline 资源 ink 比 ~0.6）
            Box(Modifier.size(24.dp * LocalIconScale.current), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(iconSize * LocalIconScale.current))
            }
            Spacer(Modifier.width(12.dp))
        }
        Text(
            io.github.citynanflower.deepseekchat.ui.i18n.tr(label),
            // 复刻版行标题 16sp/24sp W400，字距 0
            fontSize = (16 * scale).sp,
            lineHeight = (24 * scale).sp,
            letterSpacing = 0.sp,
            color = if (danger) colors.danger else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (value != null) {
            Spacer(Modifier.width(12.dp))
            androidx.compose.material3.Text(
                io.github.citynanflower.deepseekchat.ui.i18n.tr(value),
                fontSize = (16 * scale).sp,
                lineHeight = (24 * scale).sp,
                color = colors.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // 官方行值 max 宽 180dp
                modifier = Modifier.widthIn(max = 180.dp),
            )
            Spacer(Modifier.width(7.dp))
        } else {
            Spacer(Modifier.width(7.dp))
        }
        if (showChevron) {
            Icon(
                painter = DsIcons.chevronRight,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(((if (external) 14 else 16) * LocalIconScale.current).dp),
            )
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    icon: androidx.compose.ui.graphics.painter.Painter? = null,
    iconSize: androidx.compose.ui.unit.Dp = 18.dp,
    hapticEnabled: Boolean = true,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(Modifier.size(24.dp * LocalIconScale.current), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(iconSize * LocalIconScale.current))
            }
            Spacer(Modifier.width(12.dp))
        }
        Text(
            io.github.citynanflower.deepseekchat.ui.i18n.tr(label),
            fontSize = (16 * scale).sp,
            lineHeight = (24 * scale).sp,
            letterSpacing = 0.sp,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        DSSwitch(on = checked, onChange = onChange, hapticEnabled = hapticEnabled)
    }
}

/**
 * 官方样式单选悬浮窗（对齐 Web OptionSheet + Modal.sheetModal）：
 * 居中卡片 min(400, vw-64)、icon+标题居中、选项 52dp + 20px 深色粗环单选、
 * 选项间内嵌分割线、底部品牌色文字确定键（min-height 40）。
 */
@Composable
private fun OptionSheetModal(
    icon: androidx.compose.ui.graphics.painter.Painter,
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val isDark = io.github.citynanflower.deepseekchat.ui.LocalIsDark.current
    var pending by remember { mutableStateOf(selected) }
    // window 级弹层（同 DSDialog）：设置页滚动容器内调用也全屏居中
    androidx.compose.ui.window.Popup(
        alignment = Alignment.TopStart,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
        onDismissRequest = onDismiss,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.LocalIndication provides io.github.citynanflower.deepseekchat.ui.components.NoIndication) {
    Box(
        Modifier
            .fillMaxSize()
            .background(if (isDark) Color(0x99000000) else Color(0x5C000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .widthIn(max = 290.dp)
                .shadow(
                    elevation = 24.dp,
                    shape = RoundedCornerShape(20.dp),
                    ambientColor = Color(0x14000000),
                    spotColor = Color(0x14000000),
                )
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(top = 22.dp, bottom = 0.dp),
        ) {
            // sheetTitle：icon(20) + 标题居中、fs15 w600
            Column(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 15.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size((20 * LocalIconScale.current).dp))
                Spacer(Modifier.height(8.dp))
                Text(
                    title,
                    fontSize = (16 * scale).sp,
                    lineHeight = (24 * scale).sp,
                    fontWeight = FontWeight.Normal,
                    color = colors.textPrimary,
                )
            }
            // 复刻版：标题下全宽分割线；选项间无分割线

            Box(Modifier.fillMaxWidth().height(0.5.dp).background(if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) Color(0xFF353638) else Color(0xFFF0F0F0)))
            options.forEachIndexed { i, (value, label) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { pending = value }
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // sheetRadio：20px 圆；选中 = 6px 深色粗环（白心）
                    val on = pending == value
                    // 官方 radio：16dp、2dp 深色粗环；选中加 6dp 实心点
                    Box(
                        Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .border(2.dp, if (on) colors.textPrimary else Color(0xFF6D7684), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (on) {
                            Box(Modifier.size(10.4.dp).clip(CircleShape).background(colors.textPrimary))
                        }
                    }
                    Spacer(Modifier.width(17.dp))
                    Text(
                        label,
                        fontSize = (DsTokens.fs15 * scale).sp,
                        lineHeight = (24 * scale).sp,
                        color = colors.textPrimary,
                    )
                }
            }
            // sheetConfirm：复刻版"确认"品牌色文字键（min-height 48、fs16）

            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelect(pending) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    tr("确认"),
                    fontSize = (16 * scale).sp,
                    lineHeight = (24 * scale).sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.brand,
                )
            }
        }
        }
    }
        }
}

@Composable
private fun LocationSheet(current: String?, onSave: (String?) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val provinces = LocationData.provinces
    // 历史值（"广东省 深圳市"）反解；解析失败按未设置处理
    var province by remember {
        mutableStateOf(provinces.firstOrNull { p -> current?.startsWith(p.name) == true })
    }
    var city by remember {
        mutableStateOf(
            province?.cities?.firstOrNull { name ->
                current?.replace(province?.name.orEmpty(), "")?.trim() == name
            }
        )
    }
    // 列表页：null=主视图；"province"/"city"=选择列表
    var picking by remember { mutableStateOf<String?>(null) }

    val rowShape = RoundedCornerShape(12.dp)
    DSDialog(
        title = when (picking) {
            "province" -> tr("选择省份")
            "city" -> tr("选择城市")
            else -> tr("位置信息")
        },
        onDismiss = onDismiss,
        content = {
            Column(Modifier.fillMaxWidth()) {
                if (picking == null) {
                    Text(
                        tr("仅用于搜索地域提示，不上传位置。"),
                        style = DsCaptionTextStyle(),
                        color = colors.textTertiary,
                    )
                    Spacer(Modifier.height(14.dp))
                    // 省份 / 城市 两行选择器（点击展开列表）
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(colors.codeBackground),
                    ) {
                        LocationPickRow(
                            label = tr("省份"),
                            value = province?.name,
                            enabled = true,
                        ) { picking = "province" }
                        Box(
                            Modifier.fillMaxWidth().padding(start = 14.dp).height(1.dp)
                                .background(colors.border)
                        )
                        LocationPickRow(
                            label = tr("城市"),
                            value = city,
                            enabled = province != null && province!!.cities.isNotEmpty(),
                        ) { picking = "city" }
                    }
                } else {
                    val options = if (picking == "province") {
                        provinces.map { it.name }
                    } else {
                        province?.cities.orEmpty()
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        options.forEach { name ->
                            val on = if (picking == "province") province?.name == name else city == name
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (picking == "province") {
                                            province = provinces.first { it.name == name }
                                            city = null
                                        } else {
                                            city = name
                                        }
                                        picking = null
                                    }
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    name,
                                    fontSize = (DsTokens.fs15 * scale).sp,
                                    color = if (on) colors.brand else colors.textPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                if (on) {
                                    Icon(
                                        painter = DsIcons.check,
                                        contentDescription = null,
                                        tint = colors.brand,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        footer = {
            if (picking != null) {
                DsButton(tr("返回"), style = DsButtonStyle.Outlined, onClick = { picking = null })
            } else {
                DsButton(tr("清除"), style = DsButtonStyle.Outlined, onClick = { onSave(null) })
                DsButton(
                    tr("保存"),
                    onClick = {
                        if (province == null) onDismiss()
                        else onSave(listOfNotNull(province?.name, city).joinToString(" "))
                    },
                )
            }
        },
    )
}

/**
 * 朗读音色抽屉：官方 bottom sheet（贴屏幕底 + 标题居中 + 流体胶囊 + 拖动切换 + 确认）。
 * 仅两枚音色（海星/暗潮），配色与 Web VoiceDrawer 一致。
 */
@Composable
private fun VoiceSheet(
    selected: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    var voice by remember(selected) { mutableStateOf(if (selected == "tide") "tide" else "stella") }
    // 预录 TTS 试听：选中/切换自动播放，切换打断上一条，关抽屉释放
    val context = androidx.compose.ui.platform.LocalContext.current
    val player = remember { arrayOfNulls<android.media.MediaPlayer>(1) }
    fun playPreview(v: String) {
        runCatching {
            player[0]?.release()
            val res = if (v == "tide") io.github.citynanflower.deepseekchat.R.raw.tide_intro else io.github.citynanflower.deepseekchat.R.raw.stella_intro
            player[0] = android.media.MediaPlayer.create(context, res)?.apply { start() }
        }
    }
    LaunchedEffect(voice) { playPreview(voice) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { runCatching { player[0]?.release() } }
    }
    var drag by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val screenWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.toFloat()
    val thresholdPx = with(density) { (screenWidthDp * 0.30f + 20f).dp.toPx() }
    val flowSpeed by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (dragging) (kotlin.math.abs(drag) / thresholdPx).coerceIn(0f, 1f) else 0f,
        animationSpec = androidx.compose.animation.core.tween(420),
        label = "voice-flow",
    )
    // 连续相位：基础漂移 + 拖动加速
    var phase by remember { mutableFloatStateOf(0f) }
    val speedRef = remember { floatArrayOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                    speedRef[0] = speedRef[0] + (flowSpeed - speedRef[0]) * dt * 6f
                    phase += (0.22f + speedRef[0] * 3f) * dt
                }
                last = now
            }
        }
    }

    // Dialog 全屏 + decorFitsSystemWindows=false：面板真正贴屏幕底（Popup 会留出导航条区域）
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.LocalIndication provides io.github.citynanflower.deepseekchat.ui.components.NoIndication) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x5C000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.76f)
                    .clip(RoundedCornerShape(topStart = 21.dp, topEnd = 21.dp))
                    .background(colors.surface)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .navigationBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 20.dp),
            ) {
                // 标题居中 + 右上圆形关闭
                Box(Modifier.fillMaxWidth()) {
                    Text(
                        io.github.citynanflower.deepseekchat.ui.i18n.tr("朗读音色"),
                        fontSize = (DsTokens.fs16 * scale).sp,
                        lineHeight = (24 * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.align(Alignment.Center),
                    )
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.hover)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onDismiss,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = DsIcons.offClose20,
                            contentDescription = tr("关闭"),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                // 拖拽舞台：胶囊 + 名称 + 描述 + 圆点
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(voice) {
                            detectHorizontalDragGestures(
                                onDragStart = { dragging = true; drag = 0f },
                                onDragEnd = {
                                    dragging = false
                                    if (kotlin.math.abs(drag) > thresholdPx) {
                                        voice = if (voice == "stella") "tide" else "stella"
                                    }
                                    drag = 0f
                                },
                                onDragCancel = { dragging = false; drag = 0f },
                            ) { change, amount ->
                                change.consume()
                                drag += amount
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    VoiceBlob(voice = voice, phase = phase, flowSpeed = flowSpeed)
                    // 名称 + 描述作为一个整体 1:1 跟手横移（可真正滑出屏幕，看到轨迹）
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationX = drag },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .padding(top = 28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (voice == "stella") tr("海星") else tr("暗潮"),
                                fontSize = (DsTokens.fs17 * scale).sp,
                                lineHeight = (24 * scale).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                            )
                        }
                        Text(
                            if (voice == "stella") tr("俏皮甜美") else tr("低沉浑厚"),
                            fontSize = (DsTokens.fs13 * scale).sp,
                            lineHeight = (20 * scale).sp,
                            color = colors.textTertiary,
                            modifier = Modifier.padding(top = 5.dp),
                        )
                    }
                    Row(
                        Modifier.padding(top = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        listOf("stella", "tide").forEach { item ->
                            Box(
                                Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (item == voice) colors.brand else colors.borderStrong)
                            )
                        }
                    }
                }
                // 官方确认键：全宽胶囊 40dp、品牌底、fs16 W500
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .background(colors.brand)
                        .clickable { onConfirm(voice) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tr("确认"),
                        fontSize = (DsTokens.fs16 * scale).sp,
                        lineHeight = (24 * scale).sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    )
                }
            }
        }
    }
        }
}

/** 流体胶囊：底色渐变 + 三层墨斑 + 两条横向流带（blur 层叠，随相位漂移） */
@Composable
private fun VoiceBlob(voice: String, phase: Float, flowSpeed: Float) {
    val stella = voice == "stella"
    val bgA = if (stella) Color(0xFFFDF3D4) else Color(0xFFA9C6D3)
    val bgB = if (stella) Color(0xFFEFD28C) else Color(0xFF5F8EA4)
    val cA = if (stella) Color(0xFFE9B83A) else Color(0xFF335D6E)
    val cB = if (stella) Color(0xFFFFF9E8) else Color(0xFFDDEBF0)
    val cC = if (stella) Color(0xFFCF9D1E) else Color(0xFF24505F)
    val boost = 1f + flowSpeed * 0.12f
    val t1 = phase + 0.4f
    val t2 = phase * 1.5f + 2.1f
    val t3 = phase * 0.62f + 4.2f
    BoxWithConstraints(
        Modifier
            .fillMaxWidth(0.52f)
            .widthIn(max = 248.dp)
            .aspectRatio(2f)
            .clip(RoundedCornerShape(999.dp))
    ) {
        val w = maxWidth
        val h = maxHeight
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(bgA, bgB),
                        start = androidx.compose.ui.geometry.Offset(0f, 0f),
                        end = androidx.compose.ui.geometry.Offset(1000f, 1000f),
                    )
                )
        )
        @Composable fun inkLayer(
            width: Dp,
            height: Dp,
            x: Dp,
            y: Dp,
            color: Color,
            alpha: Float,
            blurPx: Dp,
            t: Float,
            amp: Float,
        ) {
            Box(
                Modifier
                    .offset(x = x, y = y)
                    .size(width, height)
                    .graphicsLayer {
                        val s = 1f + amp * kotlin.math.sin(t * 1.6f)
                        scaleX = s * boost
                        scaleY = s * boost
                        rotationZ = 6f * kotlin.math.sin(t * 0.5f)
                    }
                    .blur(blurPx)
                    .background(
                        androidx.compose.ui.graphics.Brush.radialGradient(
                            listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)),
                        )
                    )
            )
        }
        // 三股墨斑
        // 三团柔墨（大半径模糊，无硬边条带）——官方胶囊的雾状流体
        inkLayer(w * 0.90f, h * 1.00f, w * (-0.18f + 0.12f * kotlin.math.sin(t1)), h * (-0.26f + 0.10f * kotlin.math.cos(t1 * 0.8f)), cA, 0.55f, 34.dp, t1, 0.30f)
        inkLayer(w * 0.92f, h * 1.02f, w * (0.20f + 0.12f * kotlin.math.cos(t2)), h * (0.26f + 0.10f * kotlin.math.sin(t2 * 0.8f)), cB, 0.62f, 26.dp, t2, 0.22f)
        inkLayer(w * 0.72f, h * 0.86f, w * (0.18f + 0.10f * kotlin.math.sin(t3)), h * (0.12f + 0.12f * kotlin.math.cos(t3 * 0.7f)), cC, 0.48f, 20.dp, t3, 0.34f)
    }
}

/** 位置选择行：label + 当前值 + 下箭头 */
@Composable
private fun LocationPickRow(
    label: String,
    value: String?,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            fontSize = (DsTokens.fs15 * scale).sp,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            value ?: tr("请选择"),
            fontSize = (DsTokens.fs15 * scale).sp,
            color = if (value != null) colors.textPrimary else colors.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(6.dp))
        Icon(
            painter = DsIcons.chevronDown,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size((14 * LocalIconScale.current).dp),
        )
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    danger: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    DSDialog(
        title = title,
        onDismiss = onDismiss,
        content = {
            Text(
                body,
                fontSize = (DsTokens.fs14 * LocalFontScale.current).sp,
                lineHeight = (22 * LocalFontScale.current).sp,
                color = colors.textSecondary,
            )
        },
        footer = {
            DsButton(io.github.citynanflower.deepseekchat.ui.i18n.tr("取消"), style = DsButtonStyle.Outlined, onClick = onDismiss)
            DsButton(
                confirm,
                style = if (danger) DsButtonStyle.Danger else DsButtonStyle.Primary,
                onClick = onConfirm,
            )
        },
    )
}

@Composable
private fun localeLabel(value: String): String {
    if (value == "system") return io.github.citynanflower.deepseekchat.ui.i18n.tr("跟随系统")
    val lang = value.substringBefore('-')
    return io.github.citynanflower.deepseekchat.ui.i18n.LanguageTables.names[lang] ?: lang
}

@Composable
private fun themeLabel(value: String): String = when (value) {
    "light" -> io.github.citynanflower.deepseekchat.ui.i18n.tr("浅色")
    "dark" -> io.github.citynanflower.deepseekchat.ui.i18n.tr("深色")
    else -> io.github.citynanflower.deepseekchat.ui.i18n.tr("跟随系统")
}

/** 头像裁剪：居中方形裁剪确认（预览 cover + 保存 JPEG）。 */
@Composable
private fun CropAvatarDialog(
    uri: android.net.Uri,
    onCancel: () -> Unit,
    onConfirm: (android.graphics.Bitmap) -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val bitmap = remember(uri) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 512 || bounds.outHeight / (sample * 2) >= 512) sample *= 2
            val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            resolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, options) }
        }.getOrNull()
    }
    // 裁剪框画布尺寸（px）；zoom 相对 cover 比例；offset 为图片中心相对裁剪框中心的偏移
    var framePx by remember(uri) { mutableStateOf(0f) }
    var zoom by remember(uri) { mutableStateOf(1f) }
    var offset by remember(uri) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val maxZoom = 6f
    fun coverScale(srcW: Int, srcH: Int): Float =
        if (framePx <= 0f) 1f else maxOf(framePx / srcW, framePx / srcH)

    androidx.compose.ui.window.Dialog(onDismissRequest = onCancel) {
        Column(
            Modifier
                .width(300.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(tr("裁剪头像"), fontSize = (16 * scale).sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .size(220.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.codeBackground)
                    .onSizeChanged { framePx = it.width.toFloat() }
                    .pointerInput(bitmap) {
                        val src = bitmap ?: return@pointerInput
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            val cover = coverScale(src.width, src.height)
                            val newZoom = (zoom * gestureZoom).coerceIn(1f, maxZoom)
                            val drawW = src.width * cover * newZoom
                            val drawH = src.height * cover * newZoom
                            val maxX = ((drawW - framePx) / 2f).coerceAtLeast(0f)
                            val maxY = ((drawH - framePx) / 2f).coerceAtLeast(0f)
                            zoom = newZoom
                            offset = androidx.compose.ui.geometry.Offset(
                                (offset.x + pan.x).coerceIn(-maxX, maxX),
                                (offset.y + pan.y).coerceIn(-maxY, maxY),
                            )
                        }
                    },
            ) {
                val src = bitmap
                if (src != null) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val cover = maxOf(size.width / src.width, size.height / src.height)
                        val drawScale = cover * zoom
                        val drawW = src.width * drawScale
                        val drawH = src.height * drawScale
                        val maxX = ((drawW - size.width) / 2f).coerceAtLeast(0f)
                        val maxY = ((drawH - size.height) / 2f).coerceAtLeast(0f)
                        val ox = offset.x.coerceIn(-maxX, maxX)
                        val oy = offset.y.coerceIn(-maxY, maxY)
                        val left = (size.width - drawW) / 2f + ox
                        val top = (size.height - drawH) / 2f + oy
                        drawImage(
                            image = src.asImageBitmap(),
                            srcOffset = androidx.compose.ui.unit.IntOffset.Zero,
                            srcSize = androidx.compose.ui.unit.IntSize(src.width, src.height),
                            dstOffset = androidx.compose.ui.unit.IntOffset(
                                left.roundToInt(),
                                top.roundToInt(),
                            ),
                            dstSize = androidx.compose.ui.unit.IntSize(
                                drawW.roundToInt().coerceAtLeast(1),
                                drawH.roundToInt().coerceAtLeast(1),
                            ),
                            filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
                        )
                    }
                } else {
                    Text(
                        tr("无法读取图片"),
                        fontSize = (13 * scale).sp,
                        color = colors.textTertiary,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                tr("双指缩放、拖动调整位置"),
                fontSize = (12 * scale).sp,
                color = colors.textTertiary,
            )
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .weight(1f).height(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .border(1.dp, colors.border, RoundedCornerShape(21.dp))
                        .clickable(onClick = onCancel),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(tr("取消"), fontSize = (15 * scale).sp, color = colors.textPrimary)
                }
                Box(
                    Modifier
                        .weight(1f).height(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(colors.brand)
                        .clickable {
                            val src = bitmap ?: return@clickable
                            if (framePx <= 0f) return@clickable
                            val cover = maxOf(framePx / src.width, framePx / src.height)
                            val drawScale = cover * zoom
                            val drawW = src.width * drawScale
                            val drawH = src.height * drawScale
                            val maxX = ((drawW - framePx) / 2f).coerceAtLeast(0f)
                            val maxY = ((drawH - framePx) / 2f).coerceAtLeast(0f)
                            val ox = offset.x.coerceIn(-maxX, maxX)
                            val oy = offset.y.coerceIn(-maxY, maxY)
                            val left = (framePx - drawW) / 2f + ox
                            val top = (framePx - drawH) / 2f + oy
                            val srcX = (0f - left) / drawScale
                            val srcY = (0f - top) / drawScale
                            val srcSide = framePx / drawScale
                            val output = android.graphics.Bitmap.createBitmap(512, 512, android.graphics.Bitmap.Config.ARGB_8888)
                            val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
                            android.graphics.Canvas(output).drawBitmap(
                                src,
                                android.graphics.Rect(
                                    srcX.roundToInt().coerceIn(0, src.width - 1),
                                    srcY.roundToInt().coerceIn(0, src.height - 1),
                                    (srcX + srcSide).roundToInt().coerceIn(1, src.width),
                                    (srcY + srcSide).roundToInt().coerceIn(1, src.height),
                                ),
                                android.graphics.RectF(0f, 0f, 512f, 512f),
                                paint,
                            )
                            onConfirm(output)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(tr("保存"), fontSize = (15 * scale).sp, color = Color.White)
                }
            }
        }
    }
}

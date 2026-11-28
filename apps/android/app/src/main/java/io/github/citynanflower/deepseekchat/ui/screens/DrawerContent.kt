package io.github.citynanflower.deepseekchat.ui.screens

import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import io.github.citynanflower.deepseekchat.ui.components.DsMenu
import io.github.citynanflower.deepseekchat.ui.components.DsMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import io.github.citynanflower.deepseekchat.chat.getReplyText
import io.github.citynanflower.deepseekchat.local.LocalMessage
import io.github.citynanflower.deepseekchat.local.LocalSession
import io.github.citynanflower.deepseekchat.local.visibleMessages
import io.github.citynanflower.deepseekchat.ui.ChatUiState
import io.github.citynanflower.deepseekchat.ui.DsTokens
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import io.github.citynanflower.deepseekchat.ui.LocalIconScale
import io.github.citynanflower.deepseekchat.ui.components.DSAvatar
import io.github.citynanflower.deepseekchat.ui.components.DsIcons
import io.github.citynanflower.deepseekchat.ui.components.longPressRow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/** 官方抽屉过渡 easing：cubic-bezier(0.42,0,0.58,1)，tween 200ms */
private val EaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

private data class SearchHit(
    val session: LocalSession,
    val message: LocalMessage,
    val snippet: String,
    /** 命中关键词在 snippet 里的区间（用于加粗），相对 snippet 起点 */
    val hitStart: Int,
    val hitEnd: Int,
    val timeText: String,
)

@Composable
@kotlin.OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun DrawerContent(
    state: ChatUiState,
    allSessions: List<LocalSession>,
    searchOpen: Boolean,
    onSearchOpenChange: (Boolean) -> Unit,
    onOpen: (String) -> Unit,
    /** 点击搜索命中：定位到具体消息（会话 id, 消息 id） */
    onOpenHit: (String, String) -> Unit = { id, _ -> onOpen(id) },
    onRename: (LocalSession) -> Unit,
    onPin: (LocalSession) -> Unit,
    onDelete: (LocalSession) -> Unit,
    onExport: (LocalSession) -> Unit,
    onExportMany: (List<String>) -> Unit,
    onDeleteMany: (List<String>) -> Unit,
    onUserClick: () -> Unit,
    drawerOpen: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val isDark = io.github.citynanflower.deepseekchat.ui.LocalIsDark.current
    val keyboard = LocalSoftwareKeyboardController.current
    // 多选模式（官方"多选"入口）：勾选会话后批量置顶/删除
    var selectionMode by remember { mutableStateOf(false) }
    val selectedIds = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    fun exitSelection() {
        selectionMode = false
        selectedIds.clear()
    }
    // 官方：抽屉完全关闭时自动退出多选
    LaunchedEffect(drawerOpen) {
        if (!drawerOpen && selectionMode) exitSelection()
    }
    val focusRequester = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }
    // 搜索框聚焦时亮起品牌色描边（默认无描边，灰底）
    var boxFocused by remember { mutableStateOf(false) }
    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }
    val sessions = remember(allSessions, state.sessions, query) {
        if (query.isBlank()) {
            allSessions
        } else {
            val needle = query.trim().lowercase()
            allSessions.filter { session ->
                session.title.lowercase().contains(needle) ||
                    session.visibleMessages().any { message ->
                        message.content.lowercase().contains(needle) ||
                            message.blocks.any { it.toString().lowercase().contains(needle) }
                    }
            }
        }
    }

    val hits = remember(allSessions, query) {
        if (query.isBlank()) {
            emptyList()
        } else {
            val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
            allSessions.flatMap { session ->
                session.visibleMessages().mapNotNull { message ->
                    val text = if (message.role == "user") message.content else getReplyText(message.blocks)
                    val index = text.indexOf(query, ignoreCase = true)
                    if (index < 0) {
                        null
                    } else {
                        val start = (index - 24).coerceAtLeast(0)
                        val end = (index + query.length + 48).coerceAtMost(text.length)
                        val snippet = text.substring(start, end).replace('\n', ' ')
                        val hitStart = snippet.indexOf(query, ignoreCase = true)
                        val time = Instant.ofEpochMilli(message.createdAt).atZone(ZoneId.systemDefault())
                            .toLocalDateTime()
                        SearchHit(
                            session,
                            message,
                            snippet,
                            if (hitStart >= 0) hitStart else -1,
                            if (hitStart >= 0) hitStart + query.length else -1,
                            "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}",
                        )
                    }
                }
            }.take(80)
        }
    }

    // 官方：搜索 = 全屏页（返回 + 灰 pill + 清除×；结果行圆头像+标题+日期+命中摘要）
    if (searchOpen) {
        SearchPage(
            query = query,
            onQuery = { query = it },
            hits = hits,
            avatarPath = state.settings.avatarPath,
            avatarName = state.settings.userName.ifBlank { io.github.citynanflower.deepseekchat.ui.i18n.tr("用户") },
            onBack = {
                keyboard?.hide()
                onSearchOpenChange(false)
                query = ""
            },
            onOpen = { hit ->
                keyboard?.hide()
                onSearchOpenChange(false)
                // 保留 query：从会话返回时仍显示刚才的搜索结果
                onOpenHit(hit.session.id, hit.message.id)
            },
        )
        return
    }

    val listState = rememberLazyListState()
    val listScope = androidx.compose.runtime.rememberCoroutineScope()
    val listScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 2 }
    }
    // 吸顶日期：多选按钮只跟随「当前正好顶到列表顶部」的日期分组（不是每行常驻）
    var listTopInWindow by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val headerTops = remember { androidx.compose.runtime.mutableStateMapOf<String, Float>() }
    val pinnedLabel by remember {
        derivedStateOf {
            headerTops.entries
                .filter { it.value <= listTopInWindow + 2f }
                .maxByOrNull { it.value }
                ?.key
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            // 列内边距 12px（Web：.sider padding: 6px 12px 0）
            .padding(horizontal = 12.dp)
    ) {
        // 搜索头 ↔ 多选头（官方 DrawerHeaderTransition：200ms EaseInOut crossfade + 高度动画）
        AnimatedContent(
            targetState = selectionMode,
            transitionSpec = {
                fadeIn(tween(200, easing = EaseInOut)) togetherWith
                    fadeOut(tween(200, easing = EaseInOut)) using
                    SizeTransform(clip = false) { _, _ -> tween(200, easing = EaseInOut) }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            label = "drawer-header",
        ) { selecting ->
        if (selecting) {
            // 官方 BatchSelectionHeader：48dp 行、标题 17sp W500（有选中=已选择 N 个对话）
            Row(
                // 右边界与搜索框一致（内收 6dp）
                Modifier.fillMaxWidth().height(48.dp).padding(start = 10.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (selectedIds.isEmpty()) io.github.citynanflower.deepseekchat.ui.i18n.tr("选择对话") else tr("已选择 %s 个对话").format(selectedIds.size),
                    fontSize = (17 * scale).sp,
                    lineHeight = (26 * scale).sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                // 官方 CloseButton：36dp 白圆 + 7% 黑软阴影 + 20dp 叉 #545557
                // 右缘对齐搜索框右边界（用户要求：比官方再右移一点）
                Box(
                    Modifier
                        .size(36.dp)
                        .shadow(4.dp, CircleShape, ambientColor = Color(0x12000000), spotColor = Color(0x12000000))
                        .clip(CircleShape)
                        .background(colors.surface)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { exitSelection() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = DsIcons.offClose20,
                        contentDescription = tr("取消"),
                        tint = if (isDark) Color(0xFFE5E5E5) else Color(0xFF545557),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        } else {
        Row(
            // 右边界内收 6dp（用户：搜索框略宽）
            Modifier.fillMaxWidth().padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 返回键在搜索框左侧（框外）：宽度+透明度+位移过渡进入
            val slotWidth by animateDpAsState(
                targetValue = if (searchOpen) 32.dp else 0.dp,
                animationSpec = tween(250),
                label = "back-slot",
            )
            val slotAlpha by animateFloatAsState(
                targetValue = if (searchOpen) 1f else 0f,
                animationSpec = tween(200),
                label = "back-alpha",
            )
            Box(
                Modifier
                    .width(slotWidth)
                    .height(28.dp)
                    .padding(end = 4.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            query = ""
                            onSearchOpenChange(false)
                            keyboard?.hide()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = DsIcons.chevronLeft,
                        contentDescription = tr("返回"),
                        tint = colors.textPrimary,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { alpha = slotAlpha }
                    )
                }
            }
            Row(
                Modifier
                    .weight(1f)
                    // 官方搜索框高 48dp
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) Color(0xFF2C2C2E) else Color(0xFFEBEBEB))
                    // 官方无聚焦描边：点击不变蓝
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 放大镜与占位字同一行内垂直居中（Row CenterVertically）
                Icon(
                    painter = DsIcons.search,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        if (it.isNotEmpty() && !searchOpen) onSearchOpenChange(true)
                    },
                    // 与 Web 一致：点击搜索框即进入全屏搜索（内容列扩到全宽、主页卡片顶出）
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .onFocusChanged {
                            boxFocused = it.isFocused
                            if (it.isFocused && !searchOpen) onSearchOpenChange(true)
                        },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = (DsTokens.fs17 * scale).sp,
                        lineHeight = (26 * scale).sp,
                        color = colors.textPrimary,
                    ),
                    cursorBrush = SolidColor(colors.brand),
                    decorationBox = { inner ->
                        Box {
                            if (query.isEmpty()) {
                                Text(
                                    io.github.citynanflower.deepseekchat.ui.i18n.tr("搜索对话内容..."),
                                    fontSize = (DsTokens.fs17 * scale).sp,
                                    lineHeight = (26 * scale).sp,
                                    color = colors.textTertiary,
                                )
                            }
                            inner()
                        }
                    },
                )
                if (query.isNotEmpty()) {
                    Icon(
                        painter = DsIcons.close,
                        contentDescription = tr("清除"),
                        tint = colors.textTertiary,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { query = "" },
                    )
                }
            }
        }
        }
        }
        if (searchOpen) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 8.dp),
            ) {
                if (query.isBlank()) {
                    item {
                        Text(
                            io.github.citynanflower.deepseekchat.ui.i18n.tr("输入关键词，搜索所有对话内容"),
                            fontSize = (DsTokens.fs13 * scale).sp,
                            lineHeight = (20 * scale).sp,
                            color = colors.textTertiary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                } else if (hits.isEmpty()) {
                    item {
                        Text(
                            io.github.citynanflower.deepseekchat.ui.i18n.tr("未找到匹配的对话"),
                            fontSize = (DsTokens.fs13 * scale).sp,
                            lineHeight = (20 * scale).sp,
                            color = colors.textTertiary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                } else {
                    items(hits, key = { "${it.session.id}-${it.message.id}" }) { hit ->
                        SearchHitRow(
                            hit = hit,
                            query = query,
                            avatarPath = state.settings.avatarPath,
                            avatarName = state.settings.userName.ifBlank { io.github.citynanflower.deepseekchat.ui.i18n.tr("用户") },
                            onOpen = {
                                keyboard?.hide()
                                onSearchOpenChange(false)
                                query = ""
                                // 官方：搜索结果携带消息级导航目标 → 打开会话并定位/高亮命中消息
                                onOpenHit(hit.session.id, hit.message.id)
                            },
                        )
                    }
                }
            }
        } else {
            // 官方侧边栏无「开启新会话」按钮：搜索框下直接是会话分组
            Spacer(Modifier.height(20.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
            val listEnglish = io.github.citynanflower.deepseekchat.ui.i18n.LocalEnglish.current
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { listTopInWindow = it.positionInWindow().y },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 8.dp),
            ) {
                val groups = groupSessions(sessions, listEnglish)
                groups.forEachIndexed { groupIndex, (label, items) ->
                    // 组间距用普通 item 占位，stickyHeader 自身高度恒定 → 吸顶时日期始终在同一位置
                    if (groupIndex > 0) {
                        item(key = "gap-$label") {
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                    stickyHeader(key = "label-$label") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { headerTops[label] = it.positionInWindow().y }
                                .background(colors.sidebar)
                                .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                label,
                                // 官方分组标签 14/20 W500 #8E9094
                                fontSize = (14 * scale).sp,
                                lineHeight = (20 * scale).sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF8E9094),
                                modifier = Modifier.weight(1f),
                            )
                            if (!selectionMode && pinnedLabel == label) {
                                // 多选入口：只有当前吸顶到列表顶部的日期分组显示（勾选期间隐藏）
                                Icon(
                                    painter = DsIcons.offSelectAll,
                                    contentDescription = tr("多选"),
                                    // 官方 SelectionEntryIcon tint #A2A4A6（深 #7D7F85）
                                    tint = if (isDark) Color(0xFF7D7F85) else Color(0xFFA2A4A6),
                                    modifier = Modifier
                                        .size((18 * LocalIconScale.current).dp)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                        ) {
                                            selectedIds.clear()
                                            query = ""
                                            keyboard?.hide()
                                            selectionMode = true
                                        },
                                )
                            }
                        }
                        // 时间线行下方的边缘过渡：列表滚离顶部后生效
                        if (listScrolled) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(12.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(colors.sidebar, colors.sidebar.copy(alpha = 0f)),
                                        ),
                                    ),
                            )
                        }
                    }
                    items(items, key = { it.id }) { session ->
                        SessionRow(
                            session = session,
                            selected = state.active?.id == session.id,
                            onOpen = {
                                if (selectionMode) {
                                    if (session.id in selectedIds) selectedIds.remove(session.id)
                                    else selectedIds.add(session.id)
                                } else {
                                    onOpen(session.id)
                                }
                            },
                            onRename = { onRename(session) },
                            onPin = {
                                val willPin = !session.pinned
                                onPin(session)
                                // 置顶后列表重排：跟随滚到最顶部（置顶分组）
                                if (willPin) {
                                    listScope.launch {
                                        listState.animateScrollToItem(0)
                                    }
                                }
                            },
                            onDelete = { onDelete(session) },
                            onExport = { onExport(session) },
                            selectionMode = selectionMode,
                            checked = session.id in selectedIds,
                        )
                    }
                }
            }
            // 用户 tab 上界过渡：与顶部日期过渡同款（12dp 纯渐变，不再用毛玻璃）
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(12.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(colors.sidebar.copy(alpha = 0f), colors.sidebar),
                        ),
                    ),
            )
            }
            // 底部：用户信息 ↔ 多选操作条（官方 DrawerFooterTransition：200ms EaseInOut crossfade）
            AnimatedContent(
                targetState = selectionMode,
                transitionSpec = {
                    fadeIn(tween(200, easing = EaseInOut)) togetherWith
                        fadeOut(tween(200, easing = EaseInOut)) using
                        SizeTransform(clip = false) { _, _ -> tween(200, easing = EaseInOut) }
                },
                modifier = Modifier.fillMaxWidth(),
                label = "drawer-footer",
            ) { selecting ->
                if (selecting) {
                    val selectedSessions = allSessions.filter { it.id in selectedIds }
                    SelectionActionBar(
                        count = selectedIds.size,
                        allSelected = allSessions.isNotEmpty() && selectedIds.size == allSessions.size,
                        allPinned = selectedSessions.isNotEmpty() && selectedSessions.all { it.pinned },
                        onSelectAll = {
                            if (allSessions.isNotEmpty() && selectedIds.size == allSessions.size) {
                                selectedIds.clear()
                            } else {
                                allSessions.forEach { if (it.id !in selectedIds) selectedIds.add(it.id) }
                            }
                        },
                        onPin = {
                            // 官方：全已置顶 → 取消置顶；否则置顶未置顶的
                            if (selectedSessions.all { it.pinned }) {
                                selectedSessions.forEach { onPin(it) }
                            } else {
                                selectedSessions.filter { !it.pinned }.forEach { onPin(it) }
                            }
                            exitSelection()
                        },
                        onExport = {
                            onExportMany(selectedIds.toList())
                            exitSelection()
                        },
                        onDelete = {
                            onDeleteMany(selectedIds.toList())
                            exitSelection()
                        },
                    )
                } else {
                    // 官方 UserInfoFooter：min62dp、padding h16/v12（列已有 h12 → 补 4）
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 62.dp)
                            .clickable(onClick = onUserClick)
                            .padding(horizontal = 4.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DSAvatar(
                            path = state.settings.avatarPath,
                            name = state.settings.userName.ifBlank { io.github.citynanflower.deepseekchat.ui.i18n.tr("用户") },
                            size = 32.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        androidx.compose.material3.Text(
                            state.settings.userName.ifBlank { io.github.citynanflower.deepseekchat.ui.i18n.tr("用户") },
                            // 官方用户名 bodyLarge（17sp）
                            fontSize = (DsTokens.fs17 * scale).sp,
                            lineHeight = (26 * scale).sp,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            painter = DsIcons.ellipsis,
                            contentDescription = tr("更多"),
                            tint = colors.textTertiary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchHitRow(
    hit: SearchHit,
    query: String,
    avatarPath: String?,
    avatarName: String,
    onOpen: () -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .border(1.dp, colors.border, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(DsIcons.chat, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            }
            // 命中用户消息：图标右下角叠加用户自己的头像（与抽屉底部用户 tab 一致）
            if (hit.message.role == "user") {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(colors.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    DSAvatar(path = avatarPath, name = avatarName, size = 14.dp)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    highlight(hit.session.title.ifBlank { io.github.citynanflower.deepseekchat.ui.i18n.tr("新对话") }, query, scale, colors.textPrimary, FontWeight.Medium),
                    fontSize = (16 * scale).sp,
                    lineHeight = (24 * scale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                Text(hit.timeText, fontSize = (12 * scale).sp, color = colors.textTertiary)
            }
            if (hit.snippet.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    highlight(hit.snippet, query, scale, colors.textTertiary, FontWeight.Normal),
                    fontSize = (13 * scale).sp,
                    lineHeight = (20 * scale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 关键词加粗/加深（官方命中高亮）。 */
@Composable
private fun highlight(
    text: String,
    query: String,
    scale: Float,
    base: androidx.compose.ui.graphics.Color,
    weight: FontWeight,
): androidx.compose.ui.text.AnnotatedString {
    val colors = LocalDeepSeekColors.current
    return androidx.compose.ui.text.buildAnnotatedString {
        if (query.isBlank()) {
            withStyle(androidx.compose.ui.text.SpanStyle(color = base, fontWeight = weight)) { append(text) }
            return@buildAnnotatedString
        }
        var idx = 0
        val lower = text.lowercase()
        val q = query.lowercase()
        while (true) {
            val at = lower.indexOf(q, idx)
            if (at < 0) {
                withStyle(androidx.compose.ui.text.SpanStyle(color = base, fontWeight = weight)) { append(text.substring(idx)) }
                break
            }
            withStyle(androidx.compose.ui.text.SpanStyle(color = base, fontWeight = weight)) { append(text.substring(idx, at)) }
            withStyle(androidx.compose.ui.text.SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.SemiBold)) { append(text.substring(at, at + q.length)) }
            idx = at + q.length
        }
    }
}

/** 官方同构全屏搜索页。 */
@Composable
private fun SearchPage(
    query: String,
    onQuery: (String) -> Unit,
    hits: List<SearchHit>,
    avatarPath: String?,
    avatarName: String,
    onBack: () -> Unit,
    onOpen: (SearchHit) -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val isDark = io.github.citynanflower.deepseekchat.ui.LocalIsDark.current
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.surface)
            .statusBarsPadding(),
    ) {
        // 与抽屉头部同垂直位置（top 14dp + 48dp 框）：展开时搜索框只横向延伸，不上下漂移
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(DsIcons.chevronLeft, null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(4.dp))
            Row(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (isDark) Color(0xFF2C2C2E) else Color(0xFFEBEBEB))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(DsIcons.search, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = (16 * scale).sp, color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.brand),
                    modifier = Modifier.weight(1f).focusRequester(focus),
                )
                if (query.isNotEmpty()) {
                    Box(
                        Modifier.size(20.dp).clip(CircleShape).background(colors.textTertiary).clickable { onQuery("") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(DsIcons.close, null, tint = Color.White, modifier = Modifier.size(12.dp))
                    }
                }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            if (query.isBlank()) {
                item {
                    Text(
                        io.github.citynanflower.deepseekchat.ui.i18n.tr("输入关键词，搜索所有对话内容"),
                        fontSize = (13 * scale).sp,
                        color = colors.textTertiary,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else if (hits.isEmpty()) {
                item {
                    Text(
                        io.github.citynanflower.deepseekchat.ui.i18n.tr("未找到匹配的对话"),
                        fontSize = (13 * scale).sp,
                        color = colors.textTertiary,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                items(hits, key = { "${it.session.id}-${it.message.id}" }) { hit ->
                    SearchHitRow(
                        hit = hit,
                        query = query,
                        avatarPath = avatarPath,
                        avatarName = avatarName,
                        onOpen = { onOpen(hit) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectionActionBar(
    count: Int,
    allSelected: Boolean,
    allPinned: Boolean,
    onSelectAll: () -> Unit,
    onPin: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    val isDark = io.github.citynanflower.deepseekchat.ui.LocalIsDark.current
    val divider = if (isDark) Color(0xFF333333) else Color(0xFFEDEDED)
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(divider))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 61.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 四等分列宽有限：标签固定两字，状态用图标表达（置顶=unpin 图标）
            SelectionAction(
                icon = DsIcons.offSelectAllSquare,
                label = io.github.citynanflower.deepseekchat.ui.i18n.tr("全选"),
                enabled = true,
                onClick = onSelectAll,
                modifier = Modifier.weight(1f),
            )
            SelectionDivider(divider)
            SelectionAction(
                icon = if (allPinned) DsIcons.offUnpin else DsIcons.offPin,
                label = io.github.citynanflower.deepseekchat.ui.i18n.tr("置顶"),
                enabled = count > 0,
                onClick = onPin,
                modifier = Modifier.weight(1f),
            )
            SelectionDivider(divider)
            SelectionAction(
                icon = DsIcons.offDownload20,
                label = io.github.citynanflower.deepseekchat.ui.i18n.tr("导出"),
                enabled = count > 0,
                onClick = onExport,
                modifier = Modifier.weight(1f),
            )
            SelectionDivider(divider)
            SelectionAction(
                icon = DsIcons.offTrash,
                label = io.github.citynanflower.deepseekchat.ui.i18n.tr("删除"),
                enabled = count > 0,
                danger = true,
                onClick = onDelete,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SelectionDivider(color: Color) {
    Box(
        Modifier
            .width(1.dp)
            .height(24.dp)
            .background(color)
    )
}

@Composable
private fun SelectionAction(
    icon: androidx.compose.ui.graphics.painter.Painter,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val iconScale = LocalIconScale.current
    val tint = when {
        !enabled -> Color(0xFFA2A4A6)
        danger -> colors.danger
        else -> colors.textPrimary
    }
    Row(
        modifier
            .heightIn(min = 61.dp)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size((20 * iconScale).dp),
        )
        Text(
            label,
            // 官方底栏字号体系：15sp W500（视觉与设置行一致）
            fontSize = (15 * scale).sp,
            lineHeight = (22 * scale).sp,
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
private fun SessionRow(
    session: LocalSession,
    selected: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit,
    onExport: () -> Unit,
    selectionMode: Boolean = false,
    checked: Boolean = false,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    var menuOpen by remember { mutableStateOf(false) }
    var menuAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    // 整行 bounds：行尾「…」只在当前选中行渲染，未选中行长按菜单需要回退锚点，
    // 否则 menuAnchor 为 null → DsMenu 直接 return（长按任何非当前会话都弹不出菜单）。
    var rowBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    // 长按/按压反馈：与选中态同款圆角矩形，但用灰色（菜单弹出期间保持）
    val rowInteraction = remember { MutableInteractionSource() }
    val rowPressed by rowInteraction.collectIsPressedAsState()
    val pressHighlighted = (rowPressed || menuOpen) && !(selected && !selectionMode) &&
        !(selectionMode && checked)
    BoxWithConstraints {
        val menuOffsetX = (maxWidth - 216.dp).coerceAtLeast(0.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 1.dp)
                .heightIn(min = 44.dp)
                // 官方会话行圆角 16dp；选中底 #F5F5F5（深色 #2C2C2E）
                .clip(RoundedCornerShape(16.dp))
                .background(
                    when {
                        // 官方多选态行底 #EDF3FE
                        selectionMode && checked -> {
                            if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) {
                                Color(0xFF283142)
                            } else {
                                Color(0xFFEDF3FE)
                            }
                        }
                        selected && !selectionMode -> {
                            if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) {
                                Color(0xFF283142)
                            } else {
                                Color(0xFFEDF3FE)
                            }
                        }
                        pressHighlighted -> {
                            if (io.github.citynanflower.deepseekchat.ui.LocalIsDark.current) {
                                Color(0xFF2C2C2E)
                            } else {
                                Color(0xFFF5F5F5)
                            }
                        }
                        else -> androidx.compose.ui.graphics.Color.Transparent
                    }
                )
                .longPressRow(
                    interactionSource = rowInteraction,
                    enabled = !selectionMode,
                    onClick = onOpen,
                    onLongPress = { menuOpen = true },
                )
                .onGloballyPositioned { rowBounds = it.boundsInWindow() }
                .padding(start = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 官方 AppCheckbox：20dp 布局盒内 16dp 可视圆、1.5dp 灰描边(#D4D4D4)、
            // 选中=#426EFE 实心+白勾；进入时圆圈淡入+标题右移 30dp（200ms EaseInOut）；
            // 尺寸随密度比(iconScale)缩放 = 官方 density 机制下与标题字号协调
            val iconScale = LocalIconScale.current
            val isDark = io.github.citynanflower.deepseekchat.ui.LocalIsDark.current
            val checkAlpha by animateFloatAsState(
                if (selectionMode) 1f else 0f, tween(200, easing = EaseInOut), label = "checkAlpha",
            )
            val checkW by animateDpAsState(
                if (selectionMode) (20 * iconScale).dp else 0.dp, tween(200, easing = EaseInOut), label = "checkW",
            )
            val titleShift by animateDpAsState(
                if (selectionMode) (10 * iconScale).dp else 0.dp, tween(200, easing = EaseInOut), label = "titleShift",
            )
            Box(
                Modifier
                    .width(checkW)
                    .height((20 * iconScale).dp)
                    .graphicsLayer { alpha = checkAlpha },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size((16 * iconScale).dp)
                        .clip(CircleShape)
                        .background(if (checked) Color(0xFF426EFE) else Color.Transparent)
                        .border(
                            1.5.dp,
                            if (checked) Color(0xFF426EFE)
                            else if (isDark) Color(0xFF474849) else Color(0xFFD4D4D4),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (checked) {
                        Icon(
                            painter = DsIcons.check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size((10 * iconScale).dp),
                        )
                    }
                }
            }
            androidx.compose.material3.Text(
                text = session.title.ifBlank { io.github.citynanflower.deepseekchat.ui.i18n.tr("新对话") },
                // 官方会话标题 16sp；选中 W500/#426EFE，普通 W400/#0F0F0F
                fontSize = (16 * scale).sp,
                lineHeight = (22 * scale).sp,
                fontWeight = if (selected && !selectionMode) FontWeight.Medium else FontWeight.Normal,
                color = if (selected && !selectionMode) {
                    if (isDark) colors.brand else Color(0xFF426EFE)
                } else {
                    colors.textPrimary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = titleShift),
            )
            if (selected && !selectionMode) {
                Icon(
                    painter = DsIcons.ellipsis,
                    contentDescription = tr("会话操作"),
                    tint = colors.textTertiary,
                    modifier = Modifier
                        .size(28.dp)
                        .onGloballyPositioned { menuAnchor = it.boundsInWindow() }
                        .clickable { menuOpen = true },
                )
            }
        }
        DsMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            modifier = Modifier.width(208.dp),
            offset = androidx.compose.ui.unit.DpOffset(x = 0.dp, y = 4.dp),
            anchor = menuAnchor ?: rowBounds,
            anchorAlignEnd = true,
        ) {
            DsMenuItem(io.github.citynanflower.deepseekchat.ui.i18n.tr("重命名"), icon = DsIcons.edit, onClick = { menuOpen = false; onRename() })
            DsMenuItem(
                if (session.pinned) io.github.citynanflower.deepseekchat.ui.i18n.tr("取消置顶") else io.github.citynanflower.deepseekchat.ui.i18n.tr("置顶"),
                icon = DsIcons.pin,
                divider = true,
                onClick = { menuOpen = false; onPin() },
            )
            DsMenuItem(io.github.citynanflower.deepseekchat.ui.i18n.tr("导出"), icon = DsIcons.download, divider = true, onClick = { menuOpen = false; onExport() })
            DsMenuItem(io.github.citynanflower.deepseekchat.ui.i18n.tr("删除"), icon = DsIcons.trash, danger = true, divider = true, onClick = { menuOpen = false; onDelete() })
        }
    }
}

/** 分组：置顶 / 今天 / 昨天 / 7 天内 / 30 天内 / 按月（2026年10月） */
private fun groupSessions(
    sessions: List<LocalSession>,
    english: Boolean = false,
): List<Pair<String, List<LocalSession>>> {
    fun tr(zh: String) = io.github.citynanflower.deepseekchat.ui.i18n.trStatic(zh, english)
    if (sessions.isEmpty()) return emptyList()
    val now = Instant.now()
    val zone = ZoneId.systemDefault()
    val today = now.atZone(zone).toLocalDate()
    val pinned = sessions.filter { it.pinned }
    val rest = sessions.filterNot { it.pinned }
    val groups = LinkedHashMap<String, MutableList<LocalSession>>()
    if (pinned.isNotEmpty()) groups[tr("置顶")] = pinned.toMutableList()
    rest.forEach { session ->
        val date = Instant.ofEpochMilli(session.updatedAt).atZone(zone).toLocalDate()
        val days = ChronoUnit.DAYS.between(date, today)
        val label = when {
            days <= 0 -> tr("今天")
            days == 1L -> tr("昨天")
            days <= 7L -> tr("7 天内")
            days <= 30L -> tr("30 天内")
            else -> if (english) {
                java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.ENGLISH).format(date)
            } else {
                tr("%s年%s月").format(date.year, date.monthValue)
            }
        }
        groups.getOrPut(label) { mutableListOf() }.add(session)
    }
    return groups.map { it.key to it.value }
}

package io.github.citynanflower.deepseekchat.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.citynanflower.deepseekchat.chat.getReplyText
import io.github.citynanflower.deepseekchat.local.LocalMessage
import io.github.citynanflower.deepseekchat.local.LocalSession
import io.github.citynanflower.deepseekchat.local.visibleMessages
import io.github.citynanflower.deepseekchat.ui.ChatUiState
import io.github.citynanflower.deepseekchat.ui.DsTokens
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import io.github.citynanflower.deepseekchat.ui.components.DSAvatar
import io.github.citynanflower.deepseekchat.ui.components.DsIcons
import io.github.citynanflower.deepseekchat.ui.components.NewChatButton
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private data class SearchHit(
    val session: LocalSession,
    val message: LocalMessage,
    val snippet: String,
)

@Composable
fun DrawerContent(
    state: ChatUiState,
    allSessions: List<LocalSession>,
    searchOpen: Boolean,
    onSearchOpenChange: (Boolean) -> Unit,
    onNewChat: () -> Unit,
    onOpen: (String) -> Unit,
    onRename: (LocalSession) -> Unit,
    onPin: (LocalSession) -> Unit,
    onDelete: (LocalSession) -> Unit,
    onExport: (LocalSession) -> Unit,
    onUserClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }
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
            allSessions.flatMap { session ->
                session.visibleMessages().mapNotNull { message ->
                    val text = if (message.role == "user") message.content else getReplyText(message.blocks)
                    val index = text.indexOf(query, ignoreCase = true)
                    if (index < 0) {
                        null
                    } else {
                        val start = (index - 24).coerceAtLeast(0)
                        val end = (index + query.length + 48).coerceAtMost(text.length)
                        SearchHit(session, message, text.substring(start, end).replace('\n', ' '))
                    }
                }
            }.take(80)
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .background(colors.sidebar)
            .statusBarsPadding()
            .imePadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(22.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (searchOpen) {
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
                            painter = DsIcons.back,
                            contentDescription = "返回",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    Icon(
                        painter = DsIcons.search,
                        contentDescription = null,
                        tint = colors.textTertiary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        if (it.isNotEmpty() && !searchOpen) onSearchOpenChange(true)
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = (DsTokens.fs16 * scale).sp,
                        color = colors.textPrimary,
                    ),
                    cursorBrush = SolidColor(colors.brand),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    decorationBox = { inner ->
                        Box {
                            if (query.isEmpty()) {
                                Text(
                                    "搜索对话内容",
                                    fontSize = (DsTokens.fs16 * scale).sp,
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
                        contentDescription = "清除",
                        tint = colors.textTertiary,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { query = "" },
                    )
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
                            "输入关键词，搜索所有对话内容",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else if (hits.isEmpty()) {
                    item {
                        Text(
                            "未找到匹配的对话",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    items(hits, key = { "${it.session.id}-${it.message.id}" }) { hit ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    keyboard?.hide()
                                    onSearchOpenChange(false)
                                    query = ""
                                    onOpen(hit.session.id)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            if (hit.message.role == "user") {
                                Box(
                                    Modifier
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.codeBackground),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = DsIcons.user,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    hit.session.title.ifBlank { "新对话" },
                                    fontSize = (DsTokens.fs14 * scale).sp,
                                    lineHeight = (22 * scale).sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    hit.snippet,
                                    fontSize = (DsTokens.fs13 * scale).sp,
                                    lineHeight = (20 * scale).sp,
                                    color = colors.textTertiary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Spacer(Modifier.height(12.dp))
            Box(Modifier.padding(horizontal = 12.dp).fillMaxWidth()) {
                NewChatButton(onClick = onNewChat)
            }
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 8.dp),
            ) {
                val groups = groupSessions(sessions)
                groups.forEach { (label, items) ->
                    item(key = "label-$label") {
                        Text(
                            label,
                            fontSize = (DsTokens.fs14 * scale).sp,
                            lineHeight = (18 * scale).sp,
                            color = colors.textTertiary,
                            modifier = Modifier.padding(start = 10.dp, top = 16.dp, bottom = 3.dp),
                        )
                    }
                    items(items, key = { it.id }) { session ->
                        SessionRow(
                            session = session,
                            selected = state.active?.id == session.id,
                            onOpen = { onOpen(session.id) },
                            onRename = { onRename(session) },
                            onPin = { onPin(session) },
                            onDelete = { onDelete(session) },
                            onExport = { onExport(session) },
                        )
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .clickable(onClick = onUserClick)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DSAvatar(
                    path = state.settings.avatarPath,
                    name = state.settings.userName.ifBlank { "用户" },
                    size = 36.dp,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    state.settings.userName.ifBlank { "用户" },
                    fontSize = (DsTokens.fs16 * scale).sp,
                    lineHeight = (22 * scale).sp,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    painter = DsIcons.ellipsis,
                    contentDescription = "更多",
                    tint = colors.textTertiary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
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
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 1.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) colors.sidebarItemActive else androidx.compose.ui.graphics.Color.Transparent)
                .combinedClickable(onClick = onOpen, onLongClick = { menuOpen = true })
                .padding(start = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = session.title.ifBlank { "新对话" },
                fontSize = (DsTokens.sessionItemFsMobile * scale).sp,
                lineHeight = (DsTokens.sessionItemTitleLineHeight * scale).sp,
                color = if (selected) colors.sidebarItemActiveText else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    painter = DsIcons.ellipsis,
                    contentDescription = "会话操作",
                    tint = colors.textTertiary,
                    modifier = Modifier
                        .size(28.dp)
                        .clickable { menuOpen = true },
                )
            }
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            shape = RoundedCornerShape(12.dp),
            containerColor = colors.surface,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
        ) {
            DropdownMenuItem(
                text = { Text("重命名", fontSize = (DsTokens.fs14 * scale).sp) },
                leadingIcon = { Icon(DsIcons.edit, null, Modifier.size(16.dp)) },
                onClick = { menuOpen = false; onRename() },
            )
            DropdownMenuItem(
                text = { Text(if (session.pinned) "取消置顶" else "置顶", fontSize = (DsTokens.fs14 * scale).sp) },
                leadingIcon = { Icon(DsIcons.pin, null, Modifier.size(16.dp)) },
                onClick = { menuOpen = false; onPin() },
            )
            DropdownMenuItem(
                text = { Text("导出", fontSize = (DsTokens.fs14 * scale).sp) },
                leadingIcon = { Icon(DsIcons.download, null, Modifier.size(16.dp)) },
                onClick = { menuOpen = false; onExport() },
            )
            DropdownMenuItem(
                text = { Text("删除", fontSize = (DsTokens.fs14 * scale).sp, color = colors.danger) },
                leadingIcon = { Icon(DsIcons.trash, null, Modifier.size(16.dp), tint = colors.danger) },
                onClick = { menuOpen = false; onDelete() },
            )
        }
    }
}

private fun groupSessions(sessions: List<LocalSession>): List<Pair<String, List<LocalSession>>> {
    if (sessions.isEmpty()) return emptyList()
    val now = Instant.now()
    val zone = ZoneId.systemDefault()
    val today = now.atZone(zone).toLocalDate()
    val pinned = sessions.filter { it.pinned }
    val rest = sessions.filterNot { it.pinned }
    val groups = LinkedHashMap<String, MutableList<LocalSession>>()
    if (pinned.isNotEmpty()) groups["置顶"] = pinned.toMutableList()
    rest.forEach { session ->
        val date = Instant.ofEpochMilli(session.updatedAt).atZone(zone).toLocalDate()
        val days = ChronoUnit.DAYS.between(date, today)
        val label = when {
            days <= 0 -> "今天"
            days == 1L -> "昨天"
            days <= 7L -> "7 天内"
            days <= 30L -> "30 天内"
            else -> "更早"
        }
        groups.getOrPut(label) { mutableListOf() }.add(session)
    }
    return groups.map { it.key to it.value }
}

package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.citynanflower.deepseekchat.chat.buildReplyView
import io.github.citynanflower.deepseekchat.chat.canContinueReply
import io.github.citynanflower.deepseekchat.chat.getReplyText
import io.github.citynanflower.deepseekchat.local.LocalFile
import io.github.citynanflower.deepseekchat.local.LocalMessage
import io.github.citynanflower.deepseekchat.local.LocalSession
import io.github.citynanflower.deepseekchat.local.bool
import io.github.citynanflower.deepseekchat.local.str
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors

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
    onReadAloud: (LocalMessage) -> Unit,
    onShare: (LocalMessage) -> Unit,
    onCitation: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (message.role == "user") {
        UserMessageItem(message, modifier)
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
            onReadAloud = onReadAloud,
            onShare = onShare,
            onCitation = onCitation,
            modifier = modifier,
        )
    }
}

@Composable
private fun UserMessageItem(message: LocalMessage, modifier: Modifier) {
    val colors = LocalDeepSeekColors.current
    Row(
        modifier.fillMaxWidth().padding(start = 48.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        Column(
            Modifier
                .widthIn(max = 620.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.bubbleUser)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (message.files.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (message.content.isNotBlank()) 8.dp else 0.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    message.files.take(3).forEach { file -> FileChip(file) }
                    if (message.files.size > 3) {
                        Text(
                            "+${message.files.size - 3}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary,
                        )
                    }
                }
            }
            if (message.content.isNotBlank()) {
                SelectionContainer {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun FileChip(file: LocalFile) {
    val colors = LocalDeepSeekColors.current
    Row(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface.copy(alpha = 0.6f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (file.isImage) DsIcons.image else DsIcons.browse,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            file.name,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 140.dp),
        )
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
    onReadAloud: (LocalMessage) -> Unit,
    onShare: (LocalMessage) -> Unit,
    onCitation: (Int) -> Unit,
    modifier: Modifier,
) {
    val colors = LocalDeepSeekColors.current
    val view = remember(message.blocks, streaming) { buildReplyView(message.blocks, streaming) }
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    var liked by remember(message.id) { mutableStateOf<Boolean?>(null) }
    val template = message.blocks.filter { it.str("type") == "text" && it.bool("isTemplate") == true }
        .joinToString("\n") { it.str("text").orEmpty() }
    val siblings = session.messages.filter { it.parentId == message.parentId && it.role == "assistant" }
    val siblingIndex = siblings.indexOfFirst { it.id == message.id }

    Column(modifier.fillMaxWidth()) {
        if (view.steps.isNotEmpty()) {
            view.steps.forEach { step ->
                when (step) {
                    is io.github.citynanflower.deepseekchat.chat.ReplyStep.ThinkingStep -> {
                        ThinkingCard(
                            step = step,
                            streaming = streaming && message.status == "streaming",
                            autoCollapse = thinkingAutoCollapse,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    is io.github.citynanflower.deepseekchat.chat.ReplyStep.SearchStep -> {
                        SearchStepCard(step)
                        Spacer(Modifier.height(8.dp))
                    }
                    is io.github.citynanflower.deepseekchat.chat.ReplyStep.ToolStep -> {
                        ToolStepRow(step)
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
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
            SelectionContainer {
                MarkdownText(
                    markdown = answer,
                    streaming = streaming,
                    onCitationClick = onCitation,
                )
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
                        "正在搜索…"
                    } else {
                        "正在思考…"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textTertiary,
                )
            }
        }

        if (view.sources.isNotEmpty() && view.answerMarkdown != null) {
            Spacer(Modifier.height(10.dp))
            SourcesRow(view.sources) { url -> runCatching { uriHandler.openUri(url) } }
        }

        if (!streaming && (view.answerMarkdown != null || message.status == "error")) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DSIconButton(
                    icon = DsIcons.copy,
                    contentDescription = "复制",
                    onClick = { clipboard.setText(AnnotatedString(getReplyText(message.blocks))) },
                    size = 32.dp,
                    iconSize = 17.dp,
                    tint = colors.textTertiary,
                )
                DSIconButton(
                    icon = DsIcons.like,
                    contentDescription = "喜欢",
                    onClick = { liked = if (liked == true) null else true },
                    size = 32.dp,
                    iconSize = 17.dp,
                    tint = if (liked == true) colors.brand else colors.textTertiary,
                )
                DSIconButton(
                    icon = DsIcons.dislike,
                    contentDescription = "不喜欢",
                    onClick = { liked = if (liked == false) null else false },
                    size = 32.dp,
                    iconSize = 17.dp,
                    tint = if (liked == false) colors.brand else colors.textTertiary,
                )
                DSIconButton(
                    icon = DsIcons.share,
                    contentDescription = "分享",
                    onClick = { onShare(message) },
                    size = 32.dp,
                    iconSize = 17.dp,
                    tint = colors.textTertiary,
                )
                DSIconButton(
                    icon = DsIcons.playMedia,
                    contentDescription = "朗读",
                    onClick = { onReadAloud(message) },
                    size = 32.dp,
                    iconSize = 17.dp,
                    tint = colors.textTertiary,
                )
                if (canContinueReply(message)) {
                    DSIconButton(
                        icon = DsIcons.rightUp,
                        contentDescription = "继续生成",
                        onClick = { onContinue(message.id) },
                        size = 32.dp,
                        iconSize = 18.dp,
                        tint = colors.textTertiary,
                    )
                }
                DSIconButton(
                    icon = DsIcons.refresh,
                    contentDescription = "重新生成",
                    onClick = { onRegenerate(message.id) },
                    size = 32.dp,
                    iconSize = 17.dp,
                    tint = colors.textTertiary,
                )
                if (siblings.size > 1) {
                    Spacer(Modifier.width(4.dp))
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
                            tint = colors.textTertiary,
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
                            tint = colors.textTertiary,
                            enabled = siblingIndex < siblings.lastIndex,
                        )
                    }
                }
            }
            if (contextEnabled) {
                message.usage?.let { usage ->
                    Text(
                        "↑${usage.inputTotal} ↓${usage.outputTokens} · ${usage.total} tok",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textCaption,
                        modifier = Modifier.padding(start = 8.dp, top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ThinkingCard(
    step: io.github.citynanflower.deepseekchat.chat.ReplyStep.ThinkingStep,
    streaming: Boolean,
    autoCollapse: Boolean,
) {
    val colors = LocalDeepSeekColors.current
    var expanded by remember(step.key) { mutableStateOf(streaming || !autoCollapse) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.codeBackground)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(DsIcons.think16, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = when {
                    streaming -> "正在思考…"
                    step.seconds != null -> "已思考（用时 ${step.seconds} 秒）"
                    else -> "已思考"
                },
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painter = DsIcons.chevronDown,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(if (expanded) 180f else 0f),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(top = 6.dp)) {
                val markdown = step.blocks.joinToString("\n\n") { it.str("thinking").orEmpty() }
                Text(
                    text = markdown,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun SearchStepCard(
    step: io.github.citynanflower.deepseekchat.chat.ReplyStep.SearchStep,
) {
    val colors = LocalDeepSeekColors.current
    var expanded by remember(step.key) { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .background(colors.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(DsIcons.globe, contentDescription = null, tint = colors.brand, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = when (step.status) {
                    "wip" -> "搜索中…"
                    "failed" -> "联网搜索暂不可用"
                    else -> if (step.results.isEmpty()) "未搜索到合适内容" else "搜索到 ${step.results.size} 个网页"
                },
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
            if (step.results.isNotEmpty()) {
                Icon(
                    painter = DsIcons.chevronDown,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier
                        .size(18.dp)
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
                step.queries.take(3).forEach { query -> SoftChip(query) }
            }
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                step.results.forEach { source ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.codeBackground)
                            .padding(10.dp)
                    ) {
                        Text(
                            "${source.index}. ${source.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            source.siteName,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary,
                        )
                        source.snippet?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolStepRow(step: io.github.citynanflower.deepseekchat.chat.ReplyStep.ToolStep) {
    val colors = LocalDeepSeekColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(DsIcons.globe, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            "${step.label}${if (step.status == "wip") "…" else ""}",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun SourcesRow(
    sources: List<io.github.citynanflower.deepseekchat.chat.Source>,
    onOpen: (String) -> Unit,
) {
    val colors = LocalDeepSeekColors.current
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(DsIcons.globe, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                "${sources.size} 个网页",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
            )
        }
        Spacer(Modifier.height(4.dp))
        sources.take(6).forEach { source ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onOpen(source.url) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(colors.codeBackground),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        source.index.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    source.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.brand,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    source.siteName,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                    maxLines = 1,
                )
            }
        }
    }
}

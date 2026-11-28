package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.LocalIndication
import io.github.citynanflower.deepseekchat.chat.Source
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import coil3.compose.AsyncImage
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/**
 * 官方「搜索结果」来源面板（2.9.0 实拍）：
 * 90% 高底部 sheet、顶部 28 圆角、居中标题 + 右上圆形关闭键；
 * 列表项 = 站名行（favicon + 站名 + 日期 + 右侧序号块）+ 两行标题 + 两行摘要。
 */
@Composable
fun SourcesSheet(
    sources: List<Source>,
    initialIndex: Int,
    onOpen: (String) -> Unit,
    onDismiss: () -> Unit,
    title: String = tr("搜索结果"),
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listState = rememberLazyListState()
    val targetIndex = initialIndex.coerceIn(0, (sources.size - 1).coerceAtLeast(0))
    LaunchedEffect(sources.size, targetIndex) {
        if (sources.isNotEmpty()) {
            listState.scrollToItem(targetIndex)
        }
    }
    androidx.compose.ui.window.Popup(
        alignment = Alignment.TopStart,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
        onDismissRequest = onDismiss,
    ) {
        CompositionLocalProvider(LocalIndication provides NoIndication) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x5C000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            ) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(0.9f)
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(colors.surface),
                ) {
                    Box(Modifier.fillMaxWidth().height(56.dp)) {
                        Text(
                            title,
                            modifier = Modifier.align(Alignment.Center),
                            fontSize = (17 * scale).sp,
                            lineHeight = (24 * scale).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                        Box(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp)) {
                            DSIconButton(
                                icon = DsIcons.close20,
                                contentDescription = tr("关闭"),
                                onClick = onDismiss,
                                size = 40.dp,
                                iconSize = 20.dp,
                                background = colors.codeBackground,
                                tint = colors.textSecondary,
                            )
                        }
                    }
                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth(),
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 24.dp + navBottom,
                        ),
                        verticalArrangement = Arrangement.spacedBy(26.dp),
                    ) {
                        itemsIndexed(sources, key = { _, source -> source.index }) { _, source ->
                            SourceSheetRow(source, onOpen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceSheetRow(source: Source, onOpen: (String) -> Unit) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val host = remember(source.url) {
        runCatching { android.net.Uri.parse(source.url).host?.removePrefix("www.") }.getOrNull()
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onOpen(source.url) },
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SourceFavicon(source, 16.dp)
            Spacer(Modifier.width(6.dp))
            Text(
                source.siteName.ifBlank { host ?: "" },
                fontSize = (13 * scale).sp,
                lineHeight = (19 * scale).sp,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val date = source.date
            if (!date.isNullOrBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    date,
                    fontSize = (13 * scale).sp,
                    lineHeight = (19 * scale).sp,
                    color = colors.textTertiary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(width = 24.dp, height = 20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.codeBackground),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${source.index}",
                    fontSize = (11 * scale).sp,
                    lineHeight = (16 * scale).sp,
                    color = colors.textSecondary,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            source.title,
            fontSize = (17 * scale).sp,
            lineHeight = (26 * scale).sp,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val snippet = source.snippet
        if (!snippet.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                snippet,
                fontSize = (15 * scale).sp,
                lineHeight = (23 * scale).sp,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

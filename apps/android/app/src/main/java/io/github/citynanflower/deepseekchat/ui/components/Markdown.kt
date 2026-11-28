package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import ru.noties.jlatexmath.JLatexMathDrawable
import io.github.citynanflower.deepseekchat.ui.DsTokens
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import io.github.citynanflower.deepseekchat.ui.LocalIsDark
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/**
 * 轻量 Markdown 渲染：标题/段落/列表/引用/代码块/表格/分隔线/图片/行内样式/引用角标。
 * 排版尺寸全部对齐官方 Android 2.9.0 V1（真机 o5 实测 + MarkdownTypography.kt）：
 * - 正文 17/26，字距 0，LineHeightStyle(Center, trimNone)，LineBreak HighQuality+Strict
 * - 段落/列表项距 13dp（实测行距 26dp、段间 39dp）；标题前距 h1..h3=32 / h4..h6=16，标题后 16dp
 * - 有序序号宽 12dp + 3dp，Monospace 次要色
 * - 引用 3dp 竖线、无底色；代码块 13/20、padding 16、无描边；表格无外框
 * - 引用角标 12/18 Monospace 次要色，可点
 */
enum class MarkdownVariant { Body, Thinking }

@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    streaming: Boolean = false,
    onCitationClick: (Int) -> Unit = {},
    variant: MarkdownVariant = MarkdownVariant.Body,
    contentColor: Color = LocalDeepSeekColors.current.textPrimary,
    /** 选择文本模式：整段/跨段字符选区；工具条由调用方按 anchor 渲染 */
    selectionMode: Boolean = false,
    wholeSelection: WholeSelection? = null,
    onWholeSelectionChange: (WholeSelection) -> Unit = {},
    /** 上报每个可选文本段的窗口纵向范围 key/top/bottom（进入选择时定位长按所在段） */
    onSegmentBounds: (Int, Float, Float) -> Unit = { _, _, _ -> },
    /** 上报选区首行位置（工具条锚点，窗口坐标） */
    onSelectionAnchor: (SelectionAnchor) -> Unit = {},
) {
    // 流式预闭合：chunk 增量到达时 **/` 可能尚未闭合，Markdown 解析会把未配对符号按字面渲染，
    // 观感就是「输出里经常闪出单独的 **」。末尾自动补一个闭合符让粗体/代码即时成型；
    // 完成后（streaming=false）原文已配对，不做处理。
    val displayMarkdown = remember(markdown, streaming) {
        if (streaming) {
            var m = markdown
            // String.count 只有谓词重载，用 split 计出现次数
            if (m.split("**").size - 1 == 1) m += "**"
            if (m.count { it == '`' } % 2 == 1) m += "`"
            m
        } else {
            markdown
        }
    }
    val blocks = remember(displayMarkdown, streaming) { parseMarkdown(displayMarkdown) }
    val selectionDensity = androidx.compose.ui.platform.LocalDensity.current
    val scale = LocalFontScale.current
    val colors = LocalDeepSeekColors.current
    val paragraphStyle = if (variant == MarkdownVariant.Thinking) {
        MaterialTheme.typography.bodySmall
    } else {
        MaterialTheme.typography.bodyLarge
    }
    val mdLineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    )
    val mdLineBreak = LineBreak(
        strategy = LineBreak.Strategy.HighQuality,
        strictness = LineBreak.Strictness.Strict,
        wordBreak = LineBreak.WordBreak.Default,
    )
    // 可选文本段（段落/标题/引用/列表项）与全局文本；跨段选区 offset 基于此
    val segments = remember(blocks) { selectionSegments(blocks) }
    val segByKey = remember(segments) { segments.associateBy { it.key } }
    val wholeText = remember(segments) { segments.joinToString("\n") { it.text } }
    var rootWinPos by remember { mutableStateOf(Offset.Zero) }
    // 每段的布局与窗口位置（选择锚点、手柄绘制、跨段拖动命中）
    val segLayouts = remember { androidx.compose.runtime.mutableStateMapOf<Int, SegLayout>() }
    val currentSelection by rememberUpdatedState(wholeSelection)
    // 官方选择色：高亮 #DEEAFF、水滴手柄品牌蓝（尖端贴选区边界、球心在下）
    val highlightColor = if (LocalIsDark.current) colors.brand.copy(alpha = 0.32f) else Color(0xFFDEEAFF)
    val handleColor = if (LocalIsDark.current) colors.brand else Color(0xFF4D6BFE)
    val handleRadius = with(selectionDensity) { 6.5.dp.toPx() }
    // 选区锚点随选区/段落布局变化重算（不能无 key remember，否则回调捕获旧选区）
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val viewportTop = with(selectionDensity) { 24.dp.toPx() }
    val viewportBottom = with(selectionDensity) {
        configuration.screenHeightDp.dp.toPx() - 24.dp.toPx()
    }
    val selectionAnchor = wholeSelection?.let {
        anchorOf(it, segments, segLayouts, viewportTop, viewportBottom)
    }
    LaunchedEffect(selectionAnchor) { selectionAnchor?.let(onSelectionAnchor) }
    val reportBounds: (Int, androidx.compose.ui.layout.LayoutCoordinates) -> Unit = { key, coords ->
        val p = coords.positionInWindow()
        val prev = segLayouts[key] ?: SegLayout()
        segLayouts[key] = prev.copy(windowTop = p.y, windowLeft = p.x)
        onSegmentBounds(key, p.y, p.y + coords.size.height)
    }
    val reportLayout: (Int, TextLayoutResult) -> Unit = { key, layout ->
        val prev = segLayouts[key] ?: SegLayout()
        segLayouts[key] = prev.copy(layout = layout)
    }
    fun segOf(blockIndex: Int, itemIndex: Int = 0): SelSegment? = segByKey[blockIndex * 100 + itemIndex]
    Box(
        modifier
            .fillMaxWidth()
            .onGloballyPositioned { rootWinPos = it.positionInWindow() }
            .then(
                if (selectionMode && wholeSelection != null) {
                    Modifier.pointerInput(Unit) {
                        val heat = 24.dp.toPx()
                        awaitEachGesture {
                            val sel = currentSelection ?: return@awaitEachGesture
                            val geo = handleGeo(sel, segments, segLayouts, handleRadius) ?: return@awaitEachGesture
                            val down = awaitFirstDown(requireUnconsumed = false)
                            // 手柄是窗口坐标，按压点是局部坐标 → 统一到窗口再判热区
                            val downWin = Offset(rootWinPos.x + down.position.x, rootWinPos.y + down.position.y)
                            val startBulb = handleBulbOf(geo.first, handleRadius)
                            val endBulb = handleBulbOf(geo.second, handleRadius)
                            val nearStart = (downWin - startBulb).getDistance() <= heat
                            val nearEnd = (downWin - endBulb).getDistance() <= heat
                            if (!nearStart && !nearEnd) return@awaitEachGesture
                            down.consume()
                            var draggingStart = nearStart
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                change.consume()
                                val winPoint = Offset(rootWinPos.x + change.position.x, rootWinPos.y + change.position.y)
                                val hit = hitSegmentAt(winPoint.y, segments, segLayouts) ?: continue
                                val sl = segLayouts[hit.key] ?: continue
                                val layout = sl.layout ?: continue
                                val local = Offset(winPoint.x - sl.windowLeft, winPoint.y - sl.windowTop)
                                val offset = layout.getOffsetForPosition(local)
                                    .coerceIn(0, layout.layoutInput.text.length)
                                val global = hit.globalStart + offset
                                val s0 = currentSelection ?: continue
                                if (draggingStart) {
                                    val next = global.coerceIn(0, s0.end - 1)
                                    if (next != s0.start) onWholeSelectionChange(WholeSelection(next, s0.end))
                                } else {
                                    val next = global.coerceIn(s0.start + 1, wholeText.length)
                                    if (next != s0.end) onWholeSelectionChange(WholeSelection(s0.start, next))
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            blocks.forEachIndexed { index, block ->
                if (index > 0) {
                    Spacer(Modifier.height(gapBetween(blocks[index - 1], block, variant)))
                }
                when (block) {
                    is MdBlock.Heading -> {
                        val seg = segOf(index)
                        val type = when (block.level) {
                            1 -> DsTokens.fontMarkdownH1
                            2 -> DsTokens.fontMarkdownH2
                            3 -> DsTokens.fontMarkdownH3
                            4 -> DsTokens.fontMarkdownH4
                            5 -> DsTokens.fontMarkdownH5
                            else -> DsTokens.fontMarkdownH6
                        }
                        // 思考区所有标题压到 bodySmall(15/24) strong（官方 defaultThinkingMarkdownTypography 全为 bodySmall）
                        val thinking = variant == MarkdownVariant.Thinking
                        val rich = richInline(
                            block.text, seg, wholeSelection, onCitationClick, variant, highlightColor, !selectionMode,
                        )
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .then(if (seg != null) Modifier.onGloballyPositioned { reportBounds(seg.key, it) } else Modifier),
                        ) {
                            Text(
                                text = rich.text,
                                inlineContent = rich.inlineContent,
                                style = TextStyle(
                                    fontSize = ((if (thinking) 15f else type.size.toFloat()) * scale).sp,
                                    lineHeight = ((if (thinking) 24f else type.lineHeight.toFloat()) * scale).sp,
                                    fontWeight = if (thinking) FontWeight.SemiBold else FontWeight(type.weight),
                                    letterSpacing = 0.sp,
                                    lineHeightStyle = mdLineHeightStyle,
                                    lineBreak = mdLineBreak,
                                ),
                                color = contentColor,
                                onTextLayout = { if (seg != null) reportLayout(seg.key, it) },
                            )
                        }
                    }
                    is MdBlock.Paragraph -> {
                        val seg = segOf(index)
                        val rich = richInline(
                            block.text, seg, wholeSelection, onCitationClick, variant, highlightColor, !selectionMode,
                        )
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .then(if (seg != null) Modifier.onGloballyPositioned { reportBounds(seg.key, it) } else Modifier),
                        ) {
                            Text(
                                text = rich.text,
                                inlineContent = rich.inlineContent,
                                style = paragraphStyle,
                                color = contentColor,
                                onTextLayout = { if (seg != null) reportLayout(seg.key, it) },
                            )
                        }
                    }
                    is MdBlock.Bullet -> Column(
                        verticalArrangement = Arrangement.spacedBy(
                            if (variant == MarkdownVariant.Thinking) 2.dp else 6.dp
                        )
                    ) {
                        block.items.forEachIndexed { itemIndex, item ->
                            val seg = segOf(index, itemIndex)
                            Row(Modifier.fillMaxWidth()) {
                                if (block.ordered) {
                                    Text(
                                        text = "${block.numbers?.getOrNull(itemIndex) ?: (itemIndex + 1)}.",
                                        style = paragraphStyle.copy(fontFamily = FontFamily.Monospace),
                                        color = colors.mdSecondary,
                                        modifier = Modifier.widthIn(min = 12.dp),
                                    )
                                    Spacer(Modifier.width(3.dp))
                                } else {
                                    Text(
                                        text = "•",
                                        style = paragraphStyle,
                                        color = colors.mdSecondary,
                                        modifier = Modifier.width(14.dp),
                                    )
                                }
                                val rich = richInline(
                                    item, seg, wholeSelection, onCitationClick, variant, highlightColor, !selectionMode,
                                )
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .then(if (seg != null) Modifier.onGloballyPositioned { reportBounds(seg.key, it) } else Modifier),
                                ) {
                                    Text(
                                        text = rich.text,
                                        inlineContent = rich.inlineContent,
                                        style = paragraphStyle,
                                        color = contentColor,
                                        modifier = Modifier.fillMaxWidth(),
                                        onTextLayout = { if (seg != null) reportLayout(seg.key, it) },
                                    )
                                }
                            }
                        }
                    }
                    is MdBlock.Quote -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .padding(vertical = 2.dp)
                                .width(3.dp)
                                .background(colors.mdQuoteBar)
                        )
                        Spacer(Modifier.width(10.dp))
                        val seg = segOf(index)
                        val rich = richInline(
                            block.text, seg, wholeSelection, onCitationClick, variant, highlightColor, !selectionMode,
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .then(if (seg != null) Modifier.onGloballyPositioned { reportBounds(seg.key, it) } else Modifier),
                        ) {
                            Text(
                                text = rich.text,
                                inlineContent = rich.inlineContent,
                                style = paragraphStyle,
                                color = contentColor,
                                modifier = Modifier.fillMaxWidth(),
                                onTextLayout = { if (seg != null) reportLayout(seg.key, it) },
                            )
                        }
                    }
                    is MdBlock.Latex -> LatexBlock(block.formula)
                    is MdBlock.Code -> CodeBlock(block.language, block.code)
                    is MdBlock.Rule -> Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.border)
                    )
                    is MdBlock.Image -> AsyncImage(
                        model = block.url,
                        contentDescription = block.alt,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    is MdBlock.Table -> MdTable(
                        block,
                        onCitationClick,
                        variant,
                        rowSelected = { itemIndex ->
                            val seg = segOf(index, itemIndex) ?: return@MdTable false
                            selectionRangeOf(seg, wholeSelection) != null
                        },
                        highlightColor = highlightColor,
                    )
                }
            }
            // 选择模式给水滴球体留出绘制/点击空间（尾行手柄不被父高度裁掉）
            if (selectionMode) Spacer(Modifier.height(14.dp))
        }
        if (selectionMode && wholeSelection != null) {
            Canvas(Modifier.matchParentSize()) {
                val geo = handleGeo(wholeSelection, segments, segLayouts, handleRadius) ?: return@Canvas
                drawSelectionHandle(geo.first - rootWinPos, handleRadius, handleColor)
                drawSelectionHandle(geo.second - rootWinPos, handleRadius, handleColor)
            }
        }
    }
}

/** 行内富文本：样式化 AnnotatedString + 行内公式 inline content。 */
internal data class RichInline(
    val text: AnnotatedString,
    val inlineContent: Map<String, InlineTextContent>,
)

/** 行内美文 + 选区高亮 + 行内公式（选择模式显示公式原文，保证字符 offset 与复制一致）。 */
@Composable
private fun richInline(
    text: String,
    seg: SelSegment?,
    selection: WholeSelection?,
    onCitationClick: (Int) -> Unit,
    variant: MarkdownVariant,
    highlightColor: Color,
    renderMath: Boolean,
): RichInline {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val range = seg?.let { selectionRangeOf(it, selection) }
    val spans = remember(text) { inlineMathSpans(text) }
    val baseSp = if (variant == MarkdownVariant.Thinking) 15f else 17f
    val pixelSize = with(density) { (baseSp * scale).sp.toPx() }
    // 预解析公式（失败项回退原文）；与 inline content 共用同一批 drawable
    val drawables = remember(spans, renderMath, colors.textPrimary, pixelSize) {
        if (!renderMath) {
            emptyList()
        } else {
            spans.map { (_, formula) ->
                runCatching {
                    JLatexMathDrawable.builder(stripBoxed(wrapCjkInLatex(formula)).first)
                        .textSize(pixelSize)
                        .color(colors.textPrimary.toArgb())
                        .build()
                }.onFailure {
                    android.util.Log.d("TEXERR", "inline ${formula.take(40)} -> ${it.message}")
                }.getOrNull()
            }
        }
    }
    val keys: List<String?> = if (!renderMath) {
        emptyList()
    } else {
        spans.indices.map { index ->
            if (drawables.getOrNull(index) != null) "math-$index" else null
        }
    }
    // 引用角标（§25.2）：文中任意位置的一整组 [citation:N] 都渲染成一个内联块，
    // 放不下时整组换行、不会被拆开；选择模式不渲染（保持字符 offset 与复制口径）。
    // 正则扫描按段落文本缓存：流式期间未变段落不再每 chunk 重扫全文。
    val allCiteRuns = remember(text) { citationRunsAll(text) }
    val citeRuns = if (selection == null) allCiteRuns else emptyList()
    val citeKeys = citeRuns.indices.map { "cite-$it" }
    var annotated = inlineAnnotated(text, onCitationClick, variant, range, highlightColor, keys, citeKeys)
    val citationContent = LinkedHashMap<String, InlineTextContent>()
    citeRuns.forEachIndexed { index, numbers ->
        val chipCount = minOf(2, numbers.size) + if (numbers.size > 2) 1 else 0
        if (chipCount <= 0) return@forEachIndexed
        // 与 chip 的实际宽度严格同口径（22dp/个 + 5dp 间距），否则占位框会裁掉首尾
        val widthDp = (chipCount * 22 + (chipCount - 1).coerceAtLeast(0) * 5).dp
        val heightDp = 17.dp
        citationContent["cite-$index"] = InlineTextContent(
            Placeholder(
                width = with(density) { widthDp.toSp() },
                height = with(density) { heightDp.toSp() },
                placeholderVerticalAlign = PlaceholderVerticalAlign.TextBottom,
            ),
        ) {
            Box(
                Modifier.fillMaxSize().padding(bottom = 3.dp),
                contentAlignment = Alignment.BottomStart,
            ) {
                CitationChipGroup(numbers, onCitationClick)
            }
        }
    }
    if (!renderMath || spans.isEmpty()) {
        return RichInline(annotated, citationContent)
    }
    val content = LinkedHashMap<String, InlineTextContent>()
    val fontPx = density.density * density.fontScale
    for (index in spans.indices) {
        val drawable = drawables.getOrNull(index) ?: continue
        val widthDp = with(density) { drawable.intrinsicWidth.toDp() }
        val heightDp = with(density) { drawable.intrinsicHeight.toDp() }
        val widthSp = drawable.intrinsicWidth / fontPx
        val heightSp = drawable.intrinsicHeight / fontPx
        content["math-$index"] = InlineTextContent(
            Placeholder(
                width = widthSp.sp,
                height = heightSp.sp,
                placeholderVerticalAlign = PlaceholderVerticalAlign.TextBottom,
            ),
        ) {
            Canvas(Modifier.size(widthDp, heightDp)) {
                drawable.setBounds(0, 0, drawable.intrinsicWidth, drawable.intrinsicHeight)
                drawIntoCanvas { drawable.draw(it.nativeCanvas) }
            }
        }
    }
    content.putAll(citationContent)
    return RichInline(annotated, content)
}

/** 文中所有 `[citation:N]` 连写组（按出现顺序，组内去重）。 */
private val CITATION_RUN = Regex("""(?:\[citation:\d+])+""")
private val CITATION_ONE = Regex("""\[citation:(\d+)]""")

internal fun citationRunsAll(text: String): List<List<Int>> =
    CITATION_RUN.findAll(text).mapNotNull { match ->
        CITATION_ONE.findAll(match.value)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .distinct()
            .toList()
            .takeIf { it.isNotEmpty() }
    }.toList()

/** 引用 chip 组：最多 2 个数字 + 1 个溢出（列表）chip；点击打开该处来源。 */
@Composable
private fun CitationChipGroup(numbers: List<Int>, onCitationClick: (Int) -> Unit) {
    val dark = LocalIsDark.current
    val bg = if (dark) Color(0x14FFFFFF) else Color(0xFFF2F3F5)
    val fg = if (dark) Color(0xFF9BA1AB) else Color(0xFF8A9099)
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        numbers.take(2).forEach { number ->
            Box(
                Modifier
                    .width(22.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(bg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onCitationClick(number) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$number",
                    // 11sp 字的行盒默认比 14dp chip 高，会被 clip 裁掉下缘：
                    // 关掉 includeFontPadding 并把 lineHeight 压到字号，正好放进 14dp
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 11.sp,
                        lineHeight = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = fg,
                        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                )
            }
        }
        if (numbers.size > 2) {
            Box(
                Modifier
                    .width(22.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(bg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onCitationClick(numbers.first()) },
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    DsIcons.menu,
                    contentDescription = io.github.citynanflower.deepseekchat.ui.i18n.tr("查看全部来源"),
                    tint = fg,
                    modifier = Modifier.size(10.dp),
                )
            }
        }
    }
}

/** 每段的布局与窗口位置（选择锚点/手柄绘制/跨段命中）。 */
internal data class SegLayout(
    val layout: TextLayoutResult? = null,
    val windowTop: Float = 0f,
    val windowLeft: Float = 0f,
)

/** 选区锚点（窗口坐标）：首行 top/bottom、整选区末行 bottom、水平中心。 */
data class SelectionAnchor(
    val top: Float,
    val bottom: Float,
    val centerX: Float,
    val selectionBottom: Float = bottom,
    /** 选区中最后一条仍在视口内的行底（工具条放下方时用，避免跑到屏幕外） */
    val visibleBottom: Float = bottom,
)

/** 手柄水滴的球心：尖端在选区行底，球心在下方（半径 × 1.45）。 */
internal fun handleBulbOf(tip: Offset, radius: Float): Offset =
    Offset(tip.x, tip.y + radius * 1.45f)

/** 官方同款水滴手柄：尖端精确指示选区左右边界，下方为品牌蓝圆球。 */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSelectionHandle(
    tip: Offset,
    radius: Float,
    color: Color,
) {
    val bulb = handleBulbOf(tip, radius)
    val neck = radius * 0.46f
    val path = androidx.compose.ui.graphics.Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(tip.x - neck, bulb.y - radius * 0.74f)
        lineTo(tip.x + neck, bulb.y - radius * 0.74f)
        close()
    }
    drawPath(path, color)
    drawCircle(color, radius, bulb)
}

/** 跨段选区手柄尖端（窗口坐标）。 */
private fun handleGeo(
    sel: WholeSelection,
    segments: List<SelSegment>,
    layouts: Map<Int, SegLayout>,
    radius: Float,
): Pair<Offset, Offset>? {
    fun tip(global: Int, isStart: Boolean): Offset? {
        val seg = segments.firstOrNull {
            global >= it.globalStart && global < it.globalStart + it.text.length
        } ?: return null
        val sl = layouts[seg.key] ?: return null
        val layout = sl.layout ?: return null
        if (layout.layoutInput.text.isEmpty()) return null
        val local = (global - seg.globalStart).coerceIn(0, layout.layoutInput.text.length - 1)
        val box = layout.getBoundingBox(local)
        return Offset(
            sl.windowLeft + if (isStart) box.left else box.right,
            sl.windowTop + box.bottom,
        )
    }
    val start = tip(sel.start, true) ?: return null
    val end = tip(sel.end - 1, false) ?: return null
    return start to end
}

/**
 * 选区锚点（窗口坐标）：垂直取选区首行，水平取整个选区包围盒中心。
 * 官方工具条中心对齐选区整体（不只是首字符），长段换行时不会偏左。
 */
private fun anchorOf(
    sel: WholeSelection,
    segments: List<SelSegment>,
    layouts: Map<Int, SegLayout>,
    viewportTop: Float,
    viewportBottom: Float,
): SelectionAnchor? {
    var minLeft = Float.MAX_VALUE
    var maxRight = -Float.MAX_VALUE
    var anchorTop: Float? = null
    var anchorBottom = 0f
    var selectionBottom = 0f
    var visibleBottom = 0f
    for (seg in segments) {
        val segEnd = seg.globalStart + seg.text.length
        if (seg.globalStart >= sel.end || segEnd <= sel.start) continue
        val sl = layouts[seg.key] ?: continue
        val layout = sl.layout ?: continue
        if (layout.layoutInput.text.isEmpty()) continue
        val localStart = (sel.start - seg.globalStart).coerceIn(0, seg.text.length)
        val localEnd = (sel.end - seg.globalStart).coerceIn(0, seg.text.length)
        if (localEnd <= localStart) continue
        for (line in 0 until layout.lineCount) {
            val lineStart = layout.getLineStart(line)
            val lineEnd = layout.getLineEnd(line)
            val from = maxOf(lineStart, localStart)
            val to = minOf(lineEnd, localEnd)
            if (to <= from) continue
            val first = layout.getBoundingBox(from)
            val last = layout.getBoundingBox(to - 1)
            minLeft = minOf(minLeft, sl.windowLeft + first.left)
            maxRight = maxOf(maxRight, sl.windowLeft + last.right)
            val lineTop = sl.windowTop + first.top
            val lineBottom = sl.windowTop + first.bottom
            selectionBottom = maxOf(selectionBottom, lineBottom)
            if (lineBottom > viewportTop && lineTop < viewportBottom) {
                visibleBottom = maxOf(visibleBottom, lineBottom)
            }
            // 取选区中第一条与视口相交的行做垂直锚点（起点滚出屏幕时工具条不遮可见选区）
            if (anchorTop == null && lineBottom > viewportTop && lineTop < viewportBottom) {
                anchorTop = lineTop
                anchorBottom = lineBottom
            }
        }
    }
    val top = anchorTop ?: return null
    if (minLeft == Float.MAX_VALUE) return null
    return SelectionAnchor(
        top = top,
        bottom = anchorBottom,
        centerX = (minLeft + maxRight) / 2f,
        selectionBottom = selectionBottom,
        visibleBottom = if (visibleBottom > 0f) visibleBottom else selectionBottom,
    )
}

/** 窗口 y 命中的文本段：优先包含该 y 的段，否则取纵向最近段。 */
private fun hitSegmentAt(
    yWin: Float,
    segments: List<SelSegment>,
    layouts: Map<Int, SegLayout>,
): SelSegment? {
    var best: SelSegment? = null
    var bestDistance = Float.MAX_VALUE
    for (seg in segments) {
        val sl = layouts[seg.key] ?: continue
        val layout = sl.layout ?: continue
        val top = sl.windowTop
        val bottom = top + layout.size.height
        if (yWin >= top && yWin <= bottom) return seg
        val distance = if (yWin < top) top - yWin else yWin - bottom
        if (distance < bestDistance) {
            bestDistance = distance
            best = seg
        }
    }
    return best ?: segments.firstOrNull()
}

/** 段落选择的纯文本（复制/分享用；与正文渲染内容一致，不含角标编号）。 */
fun MdBlock.plainText(): String = when (this) {
    is MdBlock.Heading -> text
    is MdBlock.Paragraph -> text
    is MdBlock.Bullet -> items.mapIndexed { index, item ->
        if (ordered) "${index + 1}. $item" else "• $item"
    }.joinToString("\n")
    is MdBlock.Quote -> text
    is MdBlock.Code -> code
    is MdBlock.Table -> (listOf(headers) + rows).joinToString("\n") { it.joinToString(" | ") }
    is MdBlock.Image -> alt
    is MdBlock.Latex -> "\$\$${formula}\$\$"
    MdBlock.Rule -> ""
}

/** 标题前距：h1..h3=32 / h4..h6=16（官方 demo 同构 margin，折叠后净距）。 */
private fun headingTopSpacing(level: Int): Int = when (level) {
    1, 2, 3 -> 32
    else -> 16
}

private fun gapBetween(
    previous: MdBlock,
    next: MdBlock,
    variant: MarkdownVariant,
): androidx.compose.ui.unit.Dp {
    if (variant == MarkdownVariant.Thinking) return 12.dp
    if (next is MdBlock.Latex || previous is MdBlock.Latex) return 16.dp
    if (next is MdBlock.Heading) return headingTopSpacing(next.level).dp
    // 标题后 / 列表与段落之间 16dp；段落间、列表项间 13dp（真机实测）
    if (previous is MdBlock.Heading) return 16.dp
    if (previous is MdBlock.Bullet && next is MdBlock.Paragraph) return 16.dp
    if (previous is MdBlock.Paragraph && next is MdBlock.Bullet) return 16.dp
    return 20.dp
}

/** 官方引用角标：24×18dp、圆角 3dp、底 #EBEEF2、12sp Monospace 次要色。 */
private fun citationIds(text: String): List<Int> =
    Regex("""\[citation:(\d+)]""").findAll(text).mapNotNull { it.groupValues[1].toIntOrNull() }.toList()

@Composable
private fun citationInlineContent(
    numbers: List<Int>,
    onCitationClick: (Int) -> Unit,
): Map<String, InlineTextContent> {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    if (numbers.isEmpty()) return emptyMap()
    return numbers.distinct().associate { number ->
        "cite-$number" to InlineTextContent(
            Placeholder(
                width = 24.sp,
                height = 18.sp,
                placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
            ),
        ) {
            Box(
                Modifier
                    .size(width = 24.dp, height = 18.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.inlineCode)
                    .clickable { onCitationClick(number) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$number",
                    fontSize = (12f * scale).sp,
                    lineHeight = (18f * scale).sp,
                    fontFamily = FontFamily.Monospace,
                    color = colors.mdSecondary,
                )
            }
        }
    }
}

/**
 * 块级 LaTeX 公式：jlatexmath 排版（官方 App 同款库），失败时回退等宽原文。
 * 文字色跟随主题，深色模式自动反色；居中显示（对齐 Web KaTeX display）。
 */
@Composable
private fun LatexBlock(formula: String) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val prepared = remember(formula) { stripBoxed(wrapCjkInLatex(formula)) }
    val drawable = remember(prepared, colors.textPrimary, scale, density.density) {
        runCatching {
            JLatexMathDrawable.builder(prepared.first)
                .textSize(20f * scale * density.density)
                .color(colors.textPrimary.toArgb())
                .padding(if (prepared.second) 10 else 4)
                .build()
        }.onFailure {
            android.util.Log.d("TEXERR", "block ${formula.take(40)} -> ${it.message}")
        }.getOrNull()
    }
    val width = drawable?.let { with(density) { it.intrinsicWidth.toDp() } }
    val height = drawable?.let { with(density) { it.intrinsicHeight.toDp() } }
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        if (drawable != null && width != null && height != null) {
            val scrollState = androidx.compose.foundation.rememberScrollState()
            if (width <= maxWidth) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(width, height)) {
                        drawable.setBounds(0, 0, drawable.intrinsicWidth, drawable.intrinsicHeight)
                        drawIntoCanvas { drawable.draw(it.nativeCanvas) }
                        if (prepared.second) {
                            drawRect(
                                color = colors.textPrimary,
                                topLeft = androidx.compose.ui.geometry.Offset(1.5f, 1.5f),
                                size = androidx.compose.ui.geometry.Size(size.width - 3f, size.height - 3f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f),
                            )
                        }
                    }
                }
            } else {
                // 官方/Web：超宽公式可横向滚动，不缩小也不裁切
                Box(Modifier.fillMaxWidth().horizontalScroll(scrollState)) {
                    Canvas(Modifier.size(width, height)) {
                        drawable.setBounds(0, 0, drawable.intrinsicWidth, drawable.intrinsicHeight)
                        drawIntoCanvas { drawable.draw(it.nativeCanvas) }
                        if (prepared.second) {
                            drawRect(
                                color = colors.textPrimary,
                                topLeft = androidx.compose.ui.geometry.Offset(1.5f, 1.5f),
                                size = androidx.compose.ui.geometry.Size(size.width - 3f, size.height - 3f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f),
                            )
                        }
                    }
                }
            }
        } else {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Text(
                    humanizeLatex(formula),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    color = colors.mdSecondary,
                )
            }
        }
    }
}

@Composable
private fun CodeBlock(language: String?, code: String) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    val clipboard = LocalClipboardManager.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.codeBackground)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 30.dp)
                .background(colors.codeBanner)
                .padding(horizontal = 15.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = language?.takeIf { it.isNotBlank() } ?: tr("代码"),
                fontSize = (13 * scale).sp,
                lineHeight = (20 * scale).sp,
                color = colors.textTertiary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Outlined.ContentCopy,
                contentDescription = tr("复制代码"),
                tint = colors.textTertiary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { clipboard.setText(AnnotatedString(code)) },
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                // 高亮结果按内容缓存：流式期间未变代码块不重做逐 token 高亮（O(代码长度)/重组）
                text = remember(code, language, colors) { highlightCode(code, language, colors.textTertiary) },
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = (DsTokens.fontMarkdownCodeBlock.size * scale).sp,
                    lineHeight = (DsTokens.fontMarkdownCodeBlock.lineHeight * scale).sp,
                ),
                softWrap = false,
            )
        }
    }
}

@Composable
private fun MdTable(
    block: MdBlock.Table,
    onCitationClick: (Int) -> Unit,
    variant: MarkdownVariant,
    rowSelected: (Int) -> Boolean = { false },
    highlightColor: Color = Color.Transparent,
) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    fun cellModifier(index: Int, count: Int): Modifier = Modifier.padding(
        start = if (index == 0) 0.dp else 16.dp,
        end = if (index == count - 1) 0.dp else 16.dp,
        top = 10.dp,
        bottom = 10.dp,
    )
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().background(if (rowSelected(0)) highlightColor else Color.Transparent)) {
            Row(Modifier.fillMaxWidth()) {
                block.headers.forEachIndexed { index, cell ->
                    Text(
                        inlineAnnotated(cell, onCitationClick, variant),
                        inlineContent = citationInlineContent(citationIds(cell), onCitationClick),
                        fontSize = (DsTokens.fontMarkdownTableHead.size * scale).sp,
                        lineHeight = (DsTokens.fontMarkdownTableHead.lineHeight * scale).sp,
                        fontWeight = FontWeight(DsTokens.fontMarkdownTableHead.weight),
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f).then(cellModifier(index, block.headers.size)),
                    )
                }
            }
        }
        block.rows.forEachIndexed { rowIndex, row ->
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
            Box(Modifier.fillMaxWidth().background(if (rowSelected(rowIndex + 1)) highlightColor else Color.Transparent)) {
                Row(Modifier.fillMaxWidth()) {
                    row.forEachIndexed { index, cell ->
                        Text(
                            inlineAnnotated(cell, onCitationClick, variant),
                            inlineContent = citationInlineContent(citationIds(cell), onCitationClick),
                            fontSize = (DsTokens.fontMarkdownTable.size * scale).sp,
                            lineHeight = (DsTokens.fontMarkdownTable.lineHeight * scale).sp,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f).then(cellModifier(index, row.size)),
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 解析
// ---------------------------------------------------------------------------

/** 整条消息的字符选区（跨段，offset 基于 selectionSegments 拼接后的全文）。 */
data class WholeSelection(val start: Int, val end: Int)

/**
 * 参与跨段选择的文本段：段落/标题/引用各一段，列表按项拆段。
 * key = blockIndex * 100 + itemIndex；globalStart 为在拼接全文中的起点（段间一个 \n）。
 */
data class SelSegment(
    val key: Int,
    val blockIndex: Int,
    val itemIndex: Int,
    val globalStart: Int,
    val text: String,
)

/** 可跨段选择的段落映射（顺序与正文一致）。 */
fun selectionSegments(blocks: List<MdBlock>): List<SelSegment> {
    val out = ArrayList<SelSegment>()
    var cursor = 0
    blocks.forEachIndexed { index, block ->
        val texts = when (block) {
            is MdBlock.Paragraph -> listOf(block.text)
            is MdBlock.Heading -> listOf(block.text)
            is MdBlock.Quote -> listOf(block.text)
            is MdBlock.Bullet -> block.items
            // 表格：表头 + 每行各成一段，复制/全选时可把表格文字一起带走
            is MdBlock.Table -> buildList {
                add(block.headers.joinToString(" | "))
                block.rows.forEach { add(it.joinToString(" | ")) }
            }
            else -> emptyList()
        }
        texts.forEachIndexed { itemIndex, text ->
            // 段落之间用换行分隔；空行（如空表格行）也保留换行占位
            if (out.isNotEmpty()) cursor += 1
            out.add(SelSegment(index * 100 + itemIndex, index, itemIndex, cursor, text))
            cursor += text.length
        }
    }
    return out
}

/** 选区在该段内的字符范围（原文 offset，供行内高亮）；无交集返回 null。 */
internal fun selectionRangeOf(seg: SelSegment, selection: WholeSelection?): IntRange? {
    val sel = selection ?: return null
    val start = (sel.start - seg.globalStart).coerceIn(0, seg.text.length)
    val end = (sel.end - seg.globalStart).coerceIn(0, seg.text.length)
    return if (end > start) start until end else null
}

sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class Bullet(val ordered: Boolean, val items: List<String>, val numbers: List<Int>? = null) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val language: String?, val code: String) : MdBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
    data class Image(val alt: String, val url: String) : MdBlock
    /** 块级 LaTeX 公式（$$...$$ / \[...\]），用 jlatexmath 排版 */
    data class Latex(val formula: String) : MdBlock
    data object Rule : MdBlock
}

private val imageOnly = Regex("^!\\[([^]]*)]\\(([^)]+)\\)\\s*$")

fun parseMarkdown(source: String): List<MdBlock> {
    val blocks = ArrayList<MdBlock>()
    val lines = source.replace("\r\n", "\n").split('\n')
    var index = 0
    var orderedNext = 1
    val paragraph = StringBuilder()

    fun flushParagraph() {
        val text = paragraph.toString().trim()
        if (text.isNotEmpty()) {
            imageOnly.matchEntire(text)?.let { match ->
                blocks.add(MdBlock.Image(match.groupValues[1], match.groupValues[2]))
            } ?: blocks.add(MdBlock.Paragraph(text))
        }
        paragraph.setLength(0)
    }

    while (index < lines.size) {
        val line = lines[index]
        val trimmed = line.trim()
        when {
            trimmed.isEmpty() -> {
                flushParagraph()
                index++
            }
            trimmed.startsWith("$$") || trimmed.startsWith("\\[") -> {
                flushParagraph()
                val marker = if (trimmed.startsWith("$$")) "$$" else "\\["
                // 容错：模型常混用 $$ 与 \] 闭合，任一出现都视为结束，避免吞掉后续整篇文档
                val endMarkers = listOf("$$", "\\]")
                fun endOf(s: String): String? = endMarkers.firstOrNull { s.contains(it) }
                val body = StringBuilder()
                val rest = trimmed.removePrefix(marker)
                val inlineEnd = endOf(rest)
                if (inlineEnd != null) {
                    body.append(rest.substringBefore(inlineEnd))
                } else {
                    body.append(rest)
                    index++
                    while (index < lines.size) {
                        val raw = lines[index]
                        val t = raw.trim()
                        val end = endOf(t)
                        if (end != null) {
                            body.append('\n').append(t.substringBefore(end))
                            break
                        }
                        body.append('\n').append(raw)
                        index++
                    }
                }
                val formula = body.toString().trim()
                if (formula.isNotEmpty()) blocks.add(MdBlock.Latex(formula))
                index++
            }
            trimmed.startsWith("```") -> {
                flushParagraph()
                val language = trimmed.removePrefix("```").trim().ifBlank { null }
                val code = StringBuilder()
                index++
                while (index < lines.size && !lines[index].trim().startsWith("```")) {
                    code.append(lines[index]).append('\n')
                    index++
                }
                if (index < lines.size) index++
                blocks.add(MdBlock.Code(language, code.toString().trimEnd('\n')))
            }
            trimmed.matches(Regex("^#{1,6}\\s+.*")) -> {
                flushParagraph()
                val level = trimmed.takeWhile { it == '#' }.length
                blocks.add(MdBlock.Heading(level, trimmed.drop(level).trim()))
                index++
            }
            trimmed.matches(Regex("^([-*_])\\s*\\1\\s*\\1[\\s\\-_]*$")) -> {
                flushParagraph()
                blocks.add(MdBlock.Rule)
                index++
            }
            trimmed.startsWith(">") -> {
                flushParagraph()
                val quote = ArrayList<String>()
                while (index < lines.size && lines[index].trim().startsWith(">")) {
                    quote.add(lines[index].trim().removePrefix(">").trim())
                    index++
                }
                blocks.add(MdBlock.Quote(quote.joinToString("\n")))
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ") -> {
                flushParagraph()
                val items = ArrayList<String>()
                while (index < lines.size) {
                    val itemLine = lines[index].trim()
                    if (itemLine.startsWith("- ") || itemLine.startsWith("* ") || itemLine.startsWith("+ ")) {
                        items.add(itemLine.substring(2))
                        index++
                    } else if (itemLine.startsWith("  ") && items.isNotEmpty()) {
                        items[items.lastIndex] += "\n" + itemLine.trim()
                        index++
                    } else {
                        break
                    }
                }
                blocks.add(MdBlock.Bullet(ordered = false, items = items))
            }
            trimmed.matches(Regex("^\\d+[.)]\\s+.*")) -> {
                flushParagraph()
                val items = ArrayList<String>()
                val rawNumbers = ArrayList<Int>()
                while (index < lines.size) {
                    val itemLine = lines[index].trim()
                    val match = Regex("^(\\d+)[.)]\\s+(.*)$").matchEntire(itemLine)
                    if (match != null) {
                        rawNumbers.add(match.groupValues[1].toIntOrNull() ?: (rawNumbers.size + 1))
                        items.add(match.groupValues[2])
                        index++
                    } else {
                        break
                    }
                }
                // 模型常把连续章节都写成 1.：首项为 1 且前面已出现有序列表时接续编号
                val first = rawNumbers.firstOrNull() ?: 1
                val startNumber = if (first <= 1 && orderedNext > 1) orderedNext else first
                val numbers = rawNumbers.indices.map { startNumber + it }
                orderedNext = startNumber + rawNumbers.size
                blocks.add(MdBlock.Bullet(ordered = true, items = items, numbers = numbers))
            }
            trimmed.contains('|') && index + 1 < lines.size &&
                lines[index + 1].trim().matches(Regex("^\\|?\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)+\\|?$")) -> {
                flushParagraph()
                val headers = splitTableRow(trimmed)
                index += 2
                val rows = ArrayList<List<String>>()
                while (index < lines.size && lines[index].contains('|') && lines[index].trim().isNotEmpty()) {
                    rows.add(splitTableRow(lines[index].trim()))
                    index++
                }
                blocks.add(MdBlock.Table(headers, rows))
            }
            else -> {
                if (paragraph.isNotEmpty()) paragraph.append('\n')
                paragraph.append(trimmed)
                index++
            }
        }
    }
    flushParagraph()
    return blocks
}

private fun splitTableRow(line: String): List<String> =
    line.trim().removePrefix("|").removeSuffix("|").split('|').map { it.trim() }

// ---------------------------------------------------------------------------
// 行内样式
// ---------------------------------------------------------------------------

/** 行内公式：\\(...\\) 或 $...$（非 $$、非多行）。 */
internal val inlineMathPattern = Regex("""\\\((.+?)\\\)|\$([^$\n]+?)\$""")

/** 行内公式 span（原文 offset）与公式体；跳过行内代码里的 `$`。 */
internal fun inlineMathSpans(text: String): List<Pair<IntRange, String>> {
    val codeSpans = Regex("`[^`]+`").findAll(text).map { it.range }.toList()
    return inlineMathPattern.findAll(text).mapNotNull { match ->
        if (codeSpans.any { match.range.first >= it.first && match.range.last <= it.last }) {
            return@mapNotNull null
        }
        val formula = if (match.groupValues[1].isNotEmpty()) {
            match.groupValues[1]
        } else {
            match.groupValues[2]
        }
        if (formula.isBlank()) null else match.range to formula
    }.toList()
}

/**
 * jlatexmath 的数学字体没有中文字形；把公式里的中文包进 \text{...}（走系统字体）。
 * 已在 \text{...} 内的中文保持原样。
 */
internal fun wrapCjkInLatex(src: String): String {
    if (src.none { it in '\u4e00'..'\u9fff' }) return src
    val out = StringBuilder(src.length + 16)
    var i = 0
    while (i < src.length) {
        if (src.startsWith("\\text{", i) || src.startsWith("\\mbox{", i)) {
            val close = src.indexOf('}', i + 6)
            if (close > 0) {
                out.append(src, i, close + 1)
                i = close + 1
                continue
            }
        }
        if (src[i] in '\u4e00'..'\u9fff') {
            var j = i
            while (j < src.length && src[j] in '\u4e00'..'\u9fff') j++
            out.append("\\text{").append(src, i, j).append('}')
            i = j
            continue
        }
        out.append(src[i])
        i++
    }
    return out.toString()
}

/** 去掉 oxed{...} 外壳（jlatexmath 的 boxed 会白字），返回内容与是否曾有 boxed。 */
internal fun stripBoxed(src: String): Pair<String, Boolean> {
    var out = src
    var had = false
    val marker = "\boxed{"
    while (true) {
        val start = out.indexOf(marker)
        if (start < 0) break
        var depth = 1
        var i = start + marker.length
        while (i < out.length && depth > 0) {
            when (out[i]) {
                '{' -> depth++
                '}' -> depth--
            }
            i++
        }
        if (depth != 0) break
        val inner = out.substring(start + marker.length, i - 1)
        out = out.substring(0, start) + inner + out.substring(i)
        had = true
    }
    return out to had
}

/** 公式无法渲染时的可读回退：去包装命令/上下标花括号，常见符号转义为 Unicode。 */
internal fun humanizeLatex(src: String): String {
    var out = src
    for (cmd in listOf("\\boxed", "\\text", "\\mathrm", "\\mathbf", "\\mathit", "\\operatorname", "\\mbox")) {
        while (true) {
            val at = out.indexOf(cmd + "{")
            if (at < 0) break
            var depth = 1
            var i = at + cmd.length + 1
            while (i < out.length && depth > 0) {
                when (out[i]) {
                    '{' -> depth++
                    '}' -> depth--
                }
                i++
            }
            if (depth != 0) break
            out = out.substring(0, at) + out.substring(at + cmd.length + 1, i - 1) + out.substring(i)
        }
    }
    out = Regex("""[_^]\{([^{}]*)\}""").replace(out, "$1")
    val symbols = mapOf(
        "\\times" to "×", "\\cdot" to "·", "\\div" to "÷", "\\pm" to "±",
        "\\Delta" to "Δ", "\\alpha" to "α", "\\beta" to "β", "\\gamma" to "γ",
        "\\theta" to "θ", "\\lambda" to "λ", "\\mu" to "μ", "\\pi" to "π",
        "\\sigma" to "σ", "\\omega" to "ω", "\\approx" to "≈", "\\neq" to "≠",
        "\\leq" to "≤", "\\geq" to "≥", "\\infty" to "∞", "\\sum" to "∑",
        "\\int" to "∫", "\\sqrt" to "√", "\\left" to "", "\\right" to "",
        "\\," to " ", "\\;" to " ", "\\!" to "", "\\quad" to "  ", "\\qquad" to "   ",
        "\\%" to "%",
    )
    for ((k, v) in symbols) out = out.replace(k, v)
    out = Regex("""\\frac\{([^{}]*)\}\{([^{}]*)\}""").replace(out, "($1)/($2)")
    out = out.replace("{", "").replace("}", "")
    return out.trim()
}

@Composable
fun inlineAnnotated(
    text: String,
    onCitationClick: (Int) -> Unit = {},
    variant: MarkdownVariant = MarkdownVariant.Body,
    /** 高亮范围（原文 offset，含首尾）；行内样式/角标被裁剪时按原文位置映射 */
    highlight: IntRange? = null,
    highlightColor: Color = Color.Transparent,
    /** 行内公式占位 key（与 inlineMathSpans 一一对应；null=该公式回退原文；空=全部原文/选择模式） */
    mathKeys: List<String?> = emptyList(),
    /** 正文引用角标 key（按文中出现顺序一一对应；空=不渲染，选择模式用） */
    citeKeys: List<String> = emptyList(),
): AnnotatedString {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    // 官方行内代码 0.9411765em（相对正文 17sp ≈ 16sp）
    val inlineCodeSize = (16f * scale).sp
    // 公式压缩成一个占位符：**粗体**、链接等标记可以跨公式匹配（如 **技术系数 $a_{ij}$**）
    val mathSpans = remember(text, mathKeys) {
        if (mathKeys.isEmpty()) emptyList() else inlineMathSpans(text)
    }
    val placeholder = '\uFFFC'
    val template = remember(text, mathSpans) {
        buildString {
            var cursor = 0
            for (span in mathSpans) {
                append(text, cursor, span.first.first)
                append(placeholder)
                cursor = span.first.last + 1
            }
            append(text, cursor, text.length)
        }
    }
    // template 下标 → 原文 offset
    val srcOf = remember(template, mathSpans, text) {
        IntArray(template.length).also { arr ->
            var t = 0
            var src = 0
            for (span in mathSpans) {
                while (src < span.first.first) arr[t++] = src++
                arr[t++] = span.first.first
                src = span.first.last + 1
            }
            while (src < text.length) arr[t++] = src++
        }
    }
    // template 下标 → 公式序号（仅占位符位置）
    val mathAt = remember(template, mathSpans) {
        IntArray(template.length) { -1 }.also { arr ->
            var t = 0
            var mi = 0
            var src = 0
            for (span in mathSpans) {
                while (src < span.first.first) {
                    t++
                    src++
                }
                arr[t] = mi
                mi++
                t++
                src = span.first.last + 1
            }
        }
    }
    val linkStyle = SpanStyle(color = colors.brand, textDecoration = TextDecoration.Underline)
    val codeStyle = SpanStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = inlineCodeSize,
        color = colors.textTertiary,
    )
    var citeIndex = 0
    return buildAnnotatedString {
        fun emitMath(index: Int) {
            val mi = mathAt[index]
            val span = mathSpans.getOrNull(mi)
            if (span != null) {
                val key = if (mi >= 0) mathKeys.getOrNull(mi) else null
                if (key != null) {
                    appendInlineContent(key, text.substring(span.first))
                } else {
                    append(humanizeLatex(span.second))
                }
            }
        }

        fun emitText(from: Int, to: Int) {
            var i = from
            while (i < to) {
                if (template[i] == placeholder) {
                    emitMath(i)
                    i++
                    continue
                }
                // 反斜杠转义：输出下一个字符本身
                if (template[i] == '\\' && i + 1 < to) {
                    append(template[i + 1])
                    i += 2
                    continue
                }
                val inside = highlight != null && srcOf[i] in highlight
                var j = i + 1
                while (j < to && template[j] != placeholder && template[j] != '\\' &&
                    (highlight != null && srcOf[j] in highlight) == inside
                ) {
                    j++
                }
                if (inside && highlightColor != Color.Transparent) {
                    withStyle(SpanStyle(background = highlightColor)) {
                        append(template.substring(i, j))
                    }
                } else {
                    append(template.substring(i, j))
                }
                i = j
            }
        }

        fun findClose(marker: String, from: Int, to: Int): Int? {
            var j = from
            while (j + marker.length <= to) {
                if (template.startsWith(marker, j)) return j
                j++
            }
            return null
        }

        /** 单个 * 或 _ 的关闭标记：不能是 ** / __ 的一部分。 */
        fun findItalicClose(char: Char, from: Int, to: Int): Int? {
            var j = from
            while (j < to) {
                if (template[j] == char &&
                    (j + 1 >= to || template[j + 1] != char) &&
                    (j == from || template[j - 1] != char)
                ) {
                    return j
                }
                j++
            }
            return null
        }

        fun parse(from: Int, to: Int, depth: Int) {
            if (from >= to) return
            if (depth > 8) {
                emitText(from, to)
                return
            }
            var i = from
            var plain = from
            fun flush(end: Int) {
                if (end > plain) emitText(plain, end)
            }
            while (i < to) {
                val ch = template[i]
                if (ch == placeholder) {
                    i++
                    continue
                }
                if (ch == '\\' && i + 1 < to) {
                    i += 2
                    continue
                }
                if (ch == '`') {
                    val close = findClose("`", i + 1, to)
                    if (close != null) {
                        flush(i)
                        withStyle(codeStyle) { emitText(i + 1, close) }
                        i = close + 1
                        plain = i
                        continue
                    }
                    i++
                    continue
                }
                if (ch == '*' && i + 1 < to && template[i + 1] == '*') {
                    val close = findClose("**", i + 2, to)
                    if (close != null) {
                        flush(i)
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            parse(i + 2, close, depth + 1)
                        }
                        i = close + 2
                        plain = i
                        continue
                    }
                    i += 2
                    continue
                }
                if (ch == '_' && i + 1 < to && template[i + 1] == '_') {
                    val close = findClose("__", i + 2, to)
                    if (close != null) {
                        flush(i)
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            parse(i + 2, close, depth + 1)
                        }
                        i = close + 2
                        plain = i
                        continue
                    }
                    i += 2
                    continue
                }
                if (ch == '~' && i + 1 < to && template[i + 1] == '~') {
                    val close = findClose("~~", i + 2, to)
                    if (close != null) {
                        flush(i)
                        withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                            parse(i + 2, close, depth + 1)
                        }
                        i = close + 2
                        plain = i
                        continue
                    }
                    i += 2
                    continue
                }
                if (ch == '*') {
                    val close = findItalicClose('*', i + 1, to)
                    if (close != null) {
                        flush(i)
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            parse(i + 1, close, depth + 1)
                        }
                        i = close + 1
                        plain = i
                        continue
                    }
                    i++
                    continue
                }
                if (ch == '_') {
                    val close = findItalicClose('_', i + 1, to)
                    if (close != null) {
                        flush(i)
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            parse(i + 1, close, depth + 1)
                        }
                        i = close + 1
                        plain = i
                        continue
                    }
                    i++
                    continue
                }
                if (ch == '[') {
                    val closeBracket = template.indexOf(']', i + 1)
                    if (closeBracket in (i + 1) until to) {
                        val label = template.substring(i + 1, closeBracket)
                        if (label.startsWith("citation:")) {
                            // 引用角标：把「连续的一整组 [citation:N]」渲染成一个内联块（不会被换行拆开）。
                            // 组可能出现在句子中间，不只是段尾。
                            var end = closeBracket + 1
                            while (end < to && template.startsWith("[citation:", end)) {
                                val nextClose = template.indexOf(']', end + 1)
                                if (nextClose < 0 || nextClose >= to) break
                                end = nextClose + 1
                            }
                            flush(i)
                            val key = citeKeys.getOrNull(citeIndex)
                            if (key != null) appendInlineContent(key, template.substring(i, end))
                            citeIndex++
                            i = end
                            plain = i
                            continue
                        }
                        if (closeBracket + 1 < to && template[closeBracket + 1] == '(') {
                            val closeParen = template.indexOf(')', closeBracket + 2)
                            if (closeParen in (closeBracket + 2) until to) {
                                flush(i)
                                val url = template.substring(closeBracket + 2, closeParen)
                                withLink(
                                    LinkAnnotation.Url(
                                        url = url,
                                        styles = TextLinkStyles(style = linkStyle),
                                    )
                                ) {
                                    parse(i + 1, closeBracket, depth + 1)
                                }
                                i = closeParen + 1
                                plain = i
                                continue
                            }
                        }
                    }
                    i++
                    continue
                }
                i++
            }
            flush(to)
        }
        parse(0, template.length, 0)
    }
}

// ---------------------------------------------------------------------------
// 简易代码高亮
// ---------------------------------------------------------------------------

private val KEYWORDS = setOf(
    "fun", "val", "var", "class", "object", "interface", "if", "else", "when", "for", "while",
    "return", "import", "package", "try", "catch", "finally", "throw", "suspend", "data",
    "const", "private", "public", "internal", "override", "open", "sealed", "enum", "null",
    "true", "false", "def", "from", "as", "with", "lambda", "async", "await", "yield",
    "function", "const", "let", "new", "this", "typeof", "instanceof", "export", "default",
    "void", "int", "long", "float", "double", "char", "boolean", "struct", "impl", "pub", "use",
    "fn", "mut", "match", "loop", "break", "continue", "static", "final", "extends", "implements",
)

// 非 Composable + 颜色作参数：调用点用 remember(code, language, colors) 缓存高亮结果，
// 流式期间未变代码块不再每重组重做逐 token 高亮
private fun highlightCode(code: String, language: String?, commentColor: Color): AnnotatedString {
    val keyword = Color(0xFF8B5CF6)
    val stringColor = Color(0xFF16A34A)
    val numberColor = Color(0xFFD97706)
    val commentMark = when (language?.lowercase()) {
        "python", "py", "bash", "sh", "shell", "yaml", "yml", "toml", "ruby" -> "#"
        else -> "//"
    }
    return buildAnnotatedString {
        code.lineSequence().forEachIndexed { lineIndex, line ->
            if (lineIndex > 0) append('\n')
            val trimmed = line.trimStart()
            if (trimmed.startsWith(commentMark) || trimmed.startsWith("/*") || trimmed.startsWith("*")) {
                withStyle(SpanStyle(color = commentColor, fontStyle = FontStyle.Italic)) { append(line) }
                return@forEachIndexed
            }
            var cursor = 0
            var inString: Char? = null
            var token = StringBuilder()
            fun flushToken() {
                if (token.isEmpty()) return
                val word = token.toString()
                when {
                    word in KEYWORDS -> withStyle(SpanStyle(color = keyword, fontWeight = FontWeight.Medium)) {
                        append(word)
                    }
                    word.toDoubleOrNull() != null -> withStyle(SpanStyle(color = numberColor)) { append(word) }
                    else -> append(word)
                }
                token = StringBuilder()
            }
            while (cursor < line.length) {
                val char = line[cursor]
                if (inString != null) {
                    withStyle(SpanStyle(color = stringColor)) { append(char) }
                    if (char == inString && (cursor == 0 || line[cursor - 1] != '\\')) inString = null
                    cursor++
                    continue
                }
                when {
                    char == '"' || char == '\'' || char == '`' -> {
                        flushToken()
                        inString = char
                        withStyle(SpanStyle(color = stringColor)) { append(char) }
                    }
                    char.isLetterOrDigit() || char == '_' -> token.append(char)
                    else -> {
                        flushToken()
                        append(char)
                    }
                }
                cursor++
            }
            flushToken()
        }
    }
}

/**
 * 段落字符级选择：选区背景高亮 + 首尾两个品牌蓝水滴手柄（尖端指示左右边界）。
 * 手柄热区按下才消费手势，其余点击继续交给消息根（取消选择）。
 */
@Composable
internal fun CharSelectableText(
    text: AnnotatedString,
    style: TextStyle,
    color: Color,
    start: Int,
    end: Int,
    onSelectionChange: (Int, Int) -> Unit,
    /** false 时不撑满父宽（用户气泡按内容收缩） */
    fillWidth: Boolean = true,
) {
    val colors = LocalDeepSeekColors.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val length = text.length
    val safeStart = start.coerceIn(0, length)
    val safeEnd = end.coerceIn(safeStart, length)
    val highlightColor = if (LocalIsDark.current) colors.brand.copy(alpha = 0.32f) else Color(0xFFDEEAFF)
    val handleColor = if (LocalIsDark.current) colors.brand else Color(0xFF4D6BFE)
    val radius = with(density) { 6.5.dp.toPx() }
    val currentStart by rememberUpdatedState(safeStart)
    val currentEnd by rememberUpdatedState(safeEnd)
    val currentLayout by rememberUpdatedState(layout)
    val highlighted = remember(text, safeStart, safeEnd, highlightColor) {
        if (safeStart >= safeEnd) {
            text
        } else {
            buildAnnotatedString {
                append(text)
                addStyle(SpanStyle(background = highlightColor), safeStart, safeEnd)
            }
        }
    }
    Box(
        Modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .pointerInput(Unit) {
                val heat = with(density) { 22.dp.toPx() }
                awaitEachGesture {
                    // 每次手势开始时读取最新布局/选区（pointerInput 不随选区变化重启，避免拖拽中断）
                    val current = currentLayout ?: return@awaitEachGesture
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startTip = handleTip(current, currentStart, isStart = true)
                    val endTip = handleTip(current, (currentEnd - 1).coerceAtLeast(0), isStart = false)
                    val nearStart = (down.position - handleBulbOf(startTip, radius)).getDistance() <= heat
                    val nearEnd = (down.position - handleBulbOf(endTip, radius)).getDistance() <= heat
                    if (!nearStart && !nearEnd) {
                        return@awaitEachGesture
                    }
                    down.consume()
                    var draggingStart = nearStart
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        val offset = current.getOffsetForPosition(change.position).coerceIn(0, length)
                        if (draggingStart) {
                            val nextStart = offset.coerceAtMost(currentEnd - 1).coerceAtLeast(0)
                            onSelectionChange(nextStart, currentEnd)
                        } else {
                            val nextEnd = offset.coerceAtLeast(currentStart + 1).coerceAtMost(length)
                            onSelectionChange(currentStart, nextEnd)
                        }
                    }
                }
            },
    ) {
        Column {
            Text(
                text = highlighted,
                style = style,
                color = color,
                onTextLayout = { layout = it },
            )
            // 水滴球体的绘制与触摸空间（不被气泡高度裁掉）
            Spacer(Modifier.height(14.dp))
        }
        Canvas(Modifier.matchParentSize()) {
            val current = layout ?: return@Canvas
            if (safeEnd <= safeStart) return@Canvas
            drawSelectionHandle(
                handleTip(current, safeStart, isStart = true),
                radius,
                handleColor,
            )
            drawSelectionHandle(
                handleTip(current, (safeEnd - 1).coerceAtLeast(0), isStart = false),
                radius,
                handleColor,
            )
        }
    }
}

private fun handleTip(
    layout: TextLayoutResult,
    offset: Int,
    isStart: Boolean,
): Offset {
    val length = layout.layoutInput.text.length
    if (length == 0) return Offset.Zero
    val box = layout.getBoundingBox(offset.coerceIn(0, length - 1))
    return Offset(if (isStart) box.left else box.right, box.bottom)
}

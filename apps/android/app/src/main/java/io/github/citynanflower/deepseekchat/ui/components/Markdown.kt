package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.citynanflower.deepseekchat.ui.DsTokens
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale

/**
 * 轻量 Markdown 渲染：标题/段落/列表/引用/代码块/表格/分隔线/图片/行内样式/引用角标。
 * 数学公式与 Mermaid 以代码块形式展示（后续可用 WebView 增强）。
 */
@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    streaming: Boolean = false,
    onCitationClick: (Int) -> Unit = {},
) {
    val blocks = remember(markdown, streaming) { parseMarkdown(markdown) }
    val scale = LocalFontScale.current
    Column(modifier = modifier.fillMaxWidth()) {
        blocks.forEachIndexed { index, block ->
            if (index > 0) Spacer(Modifier.height(10.dp))
            when (block) {
                is MdBlock.Heading -> {
                    val type = when (block.level) {
                        1 -> DsTokens.fontMarkdownH1
                        2 -> DsTokens.fontMarkdownH2
                        3 -> DsTokens.fontMarkdownH3
                        else -> DsTokens.fontMarkdownH4
                    }
                    Text(
                        text = inlineAnnotated(block.text, onCitationClick),
                        fontSize = (type.size * scale).sp,
                        lineHeight = (type.lineHeight * scale).sp,
                        fontWeight = FontWeight(type.weight),
                        color = LocalDeepSeekColors.current.textPrimary,
                    )
                }
                is MdBlock.Paragraph -> Text(
                    text = inlineAnnotated(block.text, onCitationClick),
                    style = MaterialTheme.typography.bodyLarge,
                    color = LocalDeepSeekColors.current.textPrimary,
                )
                is MdBlock.Bullet -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    block.items.forEachIndexed { itemIndex, item ->
                        Row {
                            Text(
                                text = if (block.ordered) "${itemIndex + 1}." else "•",
                                style = MaterialTheme.typography.bodyLarge,
                                color = LocalDeepSeekColors.current.textSecondary,
                                modifier = Modifier.width(24.dp),
                            )
                            Text(
                                text = inlineAnnotated(item, onCitationClick),
                                style = MaterialTheme.typography.bodyLarge,
                                color = LocalDeepSeekColors.current.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                is MdBlock.Quote -> Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(LocalDeepSeekColors.current.codeBackground)
                        .padding(12.dp),
                ) {
                    Box(
                        Modifier
                            .width(3.dp)
                            .height(20.dp)
                            .background(LocalDeepSeekColors.current.brand)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        inlineAnnotated(block.text, onCitationClick),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalDeepSeekColors.current.textSecondary,
                    )
                }
                is MdBlock.Code -> CodeBlock(block.language, block.code)
                is MdBlock.Rule -> Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(LocalDeepSeekColors.current.border)
                )
                is MdBlock.Image -> AsyncImage(
                    model = block.url,
                    contentDescription = block.alt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp)),
                )
                is MdBlock.Table -> MdTable(block, onCitationClick)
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
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .background(colors.codeBackground)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(colors.codeBanner)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = language?.takeIf { it.isNotBlank() } ?: "代码",
                fontSize = (DsTokens.fs12 * scale).sp,
                lineHeight = (18 * scale).sp,
                color = colors.textTertiary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Outlined.ContentCopy,
                contentDescription = "复制代码",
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
                .padding(12.dp)
        ) {
            Text(
                text = highlightCode(code, language),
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
private fun MdTable(block: MdBlock.Table, onCitationClick: (Int) -> Unit) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
    ) {
        Row(Modifier.fillMaxWidth().background(colors.codeBackground)) {
            block.headers.forEach { cell ->
                Text(
                    inlineAnnotated(cell, onCitationClick),
                    fontSize = (DsTokens.fontMarkdownTable.size * scale).sp,
                    lineHeight = (DsTokens.fontMarkdownTable.lineHeight * scale).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
        block.rows.forEach { row ->
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
            Row(Modifier.fillMaxWidth()) {
                row.forEach { cell ->
                    Text(
                        inlineAnnotated(cell, onCitationClick),
                        fontSize = (DsTokens.fontMarkdownTable.size * scale).sp,
                        lineHeight = (DsTokens.fontMarkdownTable.lineHeight * scale).sp,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 解析
// ---------------------------------------------------------------------------

sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class Bullet(val ordered: Boolean, val items: List<String>) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val language: String?, val code: String) : MdBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
    data class Image(val alt: String, val url: String) : MdBlock
    data object Rule : MdBlock
}

private val imageOnly = Regex("^!\\[([^]]*)]\\(([^)]+)\\)\\s*$")

fun parseMarkdown(source: String): List<MdBlock> {
    val blocks = ArrayList<MdBlock>()
    val lines = source.replace("\r\n", "\n").split('\n')
    var index = 0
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
                while (index < lines.size) {
                    val itemLine = lines[index].trim()
                    val match = Regex("^\\d+[.)]\\s+(.*)$").matchEntire(itemLine)
                    if (match != null) {
                        items.add(match.groupValues[1])
                        index++
                    } else {
                        break
                    }
                }
                blocks.add(MdBlock.Bullet(ordered = true, items = items))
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

private val inlinePattern = Regex(
    """(`[^`]+`)|(\*\*[^*]+\*\*)|(__[^_]+__)|(\*[^*]+\*)|(_[^_]+_)|(~~[^~]+~~)|(\[[^\]]+]\([^)]+\))|(\[citation:\d+])"""
)

@Composable
fun inlineAnnotated(text: String, onCitationClick: (Int) -> Unit = {}): AnnotatedString {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    return buildAnnotatedString {
        var cursor = 0
        inlinePattern.findAll(text).forEach { match ->
            if (match.range.first > cursor) append(text.substring(cursor, match.range.first))
            val raw = match.value
            when {
                raw.startsWith("`") -> withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = (DsTokens.fontMarkdownCode.size * scale).sp,
                        background = colors.inlineCode,
                        color = colors.textPrimary,
                    )
                ) { append(raw.trim('`')) }
                raw.startsWith("**") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(raw.removePrefix("**").removeSuffix("**"))
                }
                raw.startsWith("__") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(raw.removePrefix("__").removeSuffix("__"))
                }
                raw.startsWith("~~") -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                    append(raw.trim('~'))
                }
                raw.startsWith("*") -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(raw.trim('*'))
                }
                raw.startsWith("_") -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(raw.trim('_'))
                }
                raw.startsWith("[") && !raw.startsWith("[citation:") -> {
                    val label = raw.substringAfter('[').substringBefore(']')
                    val url = raw.substringAfter('(').substringBefore(')')
                    withLink(
                        LinkAnnotation.Url(
                            url = url,
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = colors.brand,
                                    textDecoration = TextDecoration.Underline,
                                )
                            )
                        )
                    ) { append(label) }
                }
                raw.startsWith("[citation:") -> {
                    val number = raw.removePrefix("[citation:").removeSuffix("]").toIntOrNull() ?: 0
                    withStyle(
                        SpanStyle(
                            color = colors.brand,
                            fontSize = (DsTokens.fs11 * scale).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    ) {
                        val start = length
                        append("[$number]")
                        addStringAnnotation("citation", number.toString(), start, length)
                    }
                }
                else -> append(raw)
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) append(text.substring(cursor))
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

@Composable
private fun highlightCode(code: String, language: String?): AnnotatedString {
    val colors = LocalDeepSeekColors.current
    val keyword = Color(0xFF8B5CF6)
    val stringColor = Color(0xFF16A34A)
    val commentColor = colors.textTertiary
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

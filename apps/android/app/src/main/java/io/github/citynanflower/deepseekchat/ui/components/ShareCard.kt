package io.github.citynanflower.deepseekchat.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import io.github.citynanflower.deepseekchat.R
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalFontScale
import io.github.citynanflower.deepseekchat.ui.i18n.AppLanguage
import io.github.citynanflower.deepseekchat.ui.i18n.tr
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 分享动作：生成图片预览 / 直接分享图片 / 导出 Markdown。 */
enum class ShareAction { ImagePreview, ImageShare, Markdown }

/** 一组可分享的问答（组 id = 用户消息 id）。 */
data class ShareGroup(
    val id: String,
    val question: String,
    val answer: String,
)

/**
 * 分享长图：把选中的问答组渲染成竖版卡片（官方分享面板「生成图片」同构）。
 * - logo 使用应用图标（蓝底白鲸），不再是「DS」色块；
 * - 以完整问答组为分页单位，目标页高约 8000px（2x），超页不裁切；
 * - 单页文件名不带页码，多页 `-01/-02`。
 */
object ShareImage {
    private const val WIDTH = 1080
    private const val PAD = 56
    private const val TARGET_CONTENT = 7600
    private const val MAX_HEIGHT = 16000

    /** 兼容旧调用：单页渲染所有 turn。 */
    data class Turn(val question: String, val answer: String)

    private data class Bubble(val layout: StaticLayout, val isUser: Boolean, val height: Int, val width: Int)
    private data class MeasuredGroup(val bubbles: List<Bubble>, val height: Int)

    fun render(
        context: Context,
        title: String,
        groups: List<ShareGroup>,
        includeProcess: Boolean = false,
    ): List<File>? = runCatching { renderPages(context, title, groups) }.getOrNull()

    /** 渲染所有分页并写入 cache/shared/；失败返回 null。 */
    fun renderPages(context: Context, title: String, groups: List<ShareGroup>): List<File>? = runCatching {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        // 清理 24h 前的分享图，避免缓存无限增长
        val cutoff = System.currentTimeMillis() - 24L * 60 * 60 * 1000
        dir.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }

        val titlePaint = TextPaint().apply {
            isAntiAlias = true
            color = 0xFF0F1115.toInt()
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val brandPaint = TextPaint().apply {
            isAntiAlias = true
            color = 0xFF4D6BFE.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = TextPaint().apply {
            isAntiAlias = true
            color = 0xFF8E9094.toInt()
            textSize = 24f
        }
        val bodyPaint = TextPaint().apply {
            isAntiAlias = true
            color = 0xFF0F1115.toInt()
            textSize = 31f
        }

        val contentWidth = WIDTH - PAD * 2
        val bubbleWidth = (contentWidth * 0.86f).toInt()
        val textWidth = bubbleWidth - 48
        val titleLayout = layoutOf(
            title.ifBlank { tr("DeepSeek 对话") },
            contentWidth - 140,
            titlePaint,
        )
        val dateY = 150f + titleLayout.height + 22f
        val headerHeight = (dateY + 26f).toInt()
        val footerHeight = 110

        // 先按组测量，再按完整组装箱分页
        val measured = groups.mapNotNull { group ->
            val bubbles = ArrayList<Bubble>()
            var height = 0
            if (group.question.isNotBlank()) {
                val bubble = bubbleOf(group.question, true, bubbleWidth, textWidth, bodyPaint)
                bubbles.add(bubble)
                height += bubble.height + 26
            }
            if (group.answer.isNotBlank()) {
                val bubble = bubbleOf(group.answer, false, bubbleWidth, textWidth, bodyPaint)
                bubbles.add(bubble)
                height += bubble.height + 26
            }
            if (bubbles.isEmpty()) null else MeasuredGroup(bubbles, height)
        }
        if (measured.isEmpty()) return@runCatching emptyList()

        val pages = ArrayList<List<MeasuredGroup>>()
        var current = ArrayList<MeasuredGroup>()
        var currentHeight = 0
        for (group in measured) {
            if (current.isNotEmpty() && currentHeight + group.height > TARGET_CONTENT) {
                pages.add(current)
                current = ArrayList()
                currentHeight = 0
            }
            current.add(group)
            currentHeight += group.height
        }
        if (current.isNotEmpty()) pages.add(current)

        val base = shareBaseName(title)
        val stamp = System.currentTimeMillis()
        pages.mapIndexed { index, pageGroups ->
            val contentHeight = pageGroups.sumOf { it.height }
            val height = (headerHeight + contentHeight + footerHeight).coerceAtMost(MAX_HEIGHT)
            val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(0xFFFFFFFF.toInt())

            // 顶部：应用图标 + 品牌名 + 标题 + 时间
            val iconTop = 44f
            val iconSize = 68f
            drawAppIcon(context, canvas, PAD.toFloat(), iconTop, iconSize)
            val brandMetrics = brandPaint.fontMetrics
            // 品牌名与图标中线对齐（按字形上下缘中点，而不是固定基线）
            val brandBaseline = iconTop + iconSize / 2f - (brandMetrics.ascent + brandMetrics.descent) / 2f
            canvas.save()
            canvas.translate(PAD.toFloat() + iconSize + 16f, brandBaseline)
            canvas.drawText("DeepSeek ChatBot", 0f, 0f, brandPaint)
            canvas.restore()
            canvas.save()
            canvas.translate(PAD.toFloat(), 150f)
            titleLayout.draw(canvas)
            canvas.restore()
            val dateText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
            canvas.drawText(dateText, PAD.toFloat(), dateY, metaPaint)

            var y = headerHeight.toFloat()
            val margin = 26f
            for (group in pageGroups) {
                for (bubble in group.bubbles) {
                    val left = if (bubble.isUser) (WIDTH - PAD - bubble.width).toFloat() else PAD.toFloat()
                    val rect = RectF(left, y, left + bubble.width, y + bubble.height)
                    canvas.drawRoundRect(
                        rect,
                        28f,
                        28f,
                        Paint().apply {
                            color = if (bubble.isUser) 0xFFEDF3FE.toInt() else 0xFFF7F8FA.toInt()
                            isAntiAlias = true
                        },
                    )
                    canvas.save()
                    canvas.translate(left + 24f, y + 22f)
                    bubble.layout.draw(canvas)
                    canvas.restore()
                    y += bubble.height + margin
                }
            }

            canvas.drawText(
                tr("由 DeepSeek ChatBot 生成 · 非官方客户端"),
                PAD.toFloat(),
                height - 48f,
                metaPaint,
            )
            if (pages.size > 1) {
                val pageText = "${index + 1}/${pages.size}"
                val textWidthPx = metaPaint.measureText(pageText)
                canvas.drawText(pageText, WIDTH - PAD - textWidthPx, height - 48f, metaPaint)
            }

            val file = File(
                dir,
                if (pages.size > 1) "${base}_${stamp}_${"%02d".format(index + 1)}.png"
                else "${base}_$stamp.png",
            )
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            file
        }
    }.getOrNull()

    /** 应用图标：蓝色渐变圆 + 白色鲸尾（与启动器图标一致）。 */
    private fun drawAppIcon(context: Context, canvas: Canvas, left: Float, top: Float, size: Float) {
        val bg = Paint().apply { isAntiAlias = true }
        bg.shader = LinearGradient(
            left, top, left + size, top + size,
            0xFF2C54FB.toInt(), 0xFF6E95FC.toInt(), Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(left + size / 2f, top + size / 2f, size / 2f, bg)
        runCatching {
            val drawable = context.getDrawable(R.drawable.ic_whale) ?: return@runCatching
            drawable.setTint(0xFFFFFFFF.toInt())
            // 鲸尾+海浪在圆内放大（原 17% 内边距显得偏小）
            val pad = size * 0.08f
            drawable.setBounds(
                (left + pad).toInt(),
                (top + pad).toInt(),
                (left + size - pad).toInt(),
                (top + size - pad).toInt(),
            )
            drawable.draw(canvas)
        }
    }

    /** 短内容按实际行宽收窄气泡，长内容保持最大宽度。 */
    private fun bubbleOf(
        text: String,
        isUser: Boolean,
        maxWidth: Int,
        textWidth: Int,
        paint: TextPaint,
    ): Bubble {
        val layout = layoutOf(richText(text), textWidth, paint)
        var longest = 0f
        for (i in 0 until layout.lineCount) {
            longest = maxOf(longest, layout.getLineWidth(i))
        }
        val width = (longest + 48f).toInt().coerceIn(240, maxWidth)
        return Bubble(layout, isUser, layout.height + 44, width)
    }

    private fun layoutOf(text: CharSequence, width: Int, paint: TextPaint): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setLineSpacing(12f, 1f)
            .setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL)
            .build()

    private val MD_HEADING = Regex("^(#{1,6})\\s+(.+)$")
    private val MD_BULLET = Regex("^\\s*[-*+]\\s+(.+)$")
    private val MD_ORDERED = Regex("^\\s*(\\d+)[.)]\\s+(.+)$")
    private val MD_QUOTE = Regex("^\\s*>\\s?(.*)$")
    private val TABLE_ROW = Regex("^\\s*\\|(.+)\\|\\s*$")
    private val TABLE_SEP_CELL = Regex("^:?-{2,}:?$")
    private val INLINE_TOKEN = Regex(
        "\\*\\*([^*]+)\\*\\*|__([^_]+)__|\\*([^*\\n]+)\\*|_([^_\\n]+)_|`([^`]+)`|" +
            "!\\[([^\\]]*)\\]\\([^)]*\\)|\\[([^\\]]+)\\]\\([^)]*\\)|\\$\\$?([^$]+)\\$\\$?",
    )

    private fun span(sb: android.text.SpannableStringBuilder, start: Int, end: Int, what: Any) {
        if (end > start) {
            sb.setSpan(what, start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    /**
     * 分享图 Markdown → 带样式的 CharSequence：
     * 标题放大加粗、粗体/斜体/行内代码、代码块等宽+浅灰底、列表圆点/序号、引用竖线、表格按行渲染。
     */
    private fun richText(text: String): CharSequence {
        val sb = android.text.SpannableStringBuilder()
        val lines = text.replace("\r\n", "\n").split('\n')
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            when {
                trimmed.startsWith("```") -> {
                    val lang = trimmed.removePrefix("```").trim()
                    val code = StringBuilder()
                    i++
                    while (i < lines.size && !lines[i].trim().startsWith("```")) {
                        code.append(lines[i]).append('\n')
                        i++
                    }
                    if (i < lines.size) i++
                    appendCodeBlock(sb, lang, code.toString().trimEnd('\n'))
                }
                trimmed.isEmpty() -> {
                    if (sb.isNotEmpty() && !sb.endsWith("\n\n")) sb.append('\n')
                    i++
                }
                MD_HEADING.matches(trimmed) -> {
                    val m = MD_HEADING.matchEntire(trimmed)!!
                    val level = m.groupValues[1].length
                    val start = sb.length
                    appendInline(sb, m.groupValues[2])
                    val scale = when (level) {
                        1 -> 1.5f
                        2 -> 1.34f
                        3 -> 1.2f
                        else -> 1.1f
                    }
                    span(sb, start, sb.length, android.text.style.RelativeSizeSpan(scale))
                    span(sb, start, sb.length, android.text.style.StyleSpan(android.graphics.Typeface.BOLD))
                    sb.append("\n\n")
                    i++
                }
                trimmed.startsWith("|") -> {
                    val rows = ArrayList<List<String>>()
                    while (i < lines.size && lines[i].trim().startsWith("|")) {
                        val cells = TABLE_ROW.matchEntire(lines[i].trim())?.groupValues?.get(1)
                            ?.split('|')?.map { it.trim() }.orEmpty()
                        if (cells.isNotEmpty() && !cells.all { TABLE_SEP_CELL.matches(it) }) {
                            rows.add(cells)
                        }
                        i++
                    }
                    appendTable(sb, rows)
                }
                MD_QUOTE.matches(trimmed) -> {
                    val m = MD_QUOTE.matchEntire(trimmed)!!
                    sb.append("│ ")
                    appendInline(sb, m.groupValues[1])
                    sb.append('\n')
                    i++
                }
                MD_BULLET.matches(trimmed) -> {
                    val m = MD_BULLET.matchEntire(trimmed)!!
                    sb.append("• ")
                    appendInline(sb, m.groupValues[1])
                    sb.append('\n')
                    i++
                }
                MD_ORDERED.matches(trimmed) -> {
                    val m = MD_ORDERED.matchEntire(trimmed)!!
                    sb.append(m.groupValues[1]).append(". ")
                    appendInline(sb, m.groupValues[2])
                    sb.append('\n')
                    i++
                }
                else -> {
                    appendInline(sb, line)
                    sb.append('\n')
                    i++
                }
            }
        }
        return sb
    }

    private fun appendCodeBlock(sb: android.text.SpannableStringBuilder, lang: String, code: String) {
        if (code.isBlank()) return
        if (sb.isNotEmpty() && !sb.endsWith("\n")) sb.append('\n')
        if (lang.isNotEmpty()) {
            val labelStart = sb.length
            sb.append(lang).append('\n')
            span(sb, labelStart, labelStart + lang.length, android.text.style.ForegroundColorSpan(0xFF8E9094.toInt()))
        }
        val start = sb.length
        sb.append(code)
        span(sb, start, sb.length, android.text.style.TypefaceSpan("monospace"))
        span(sb, start, sb.length, android.text.style.BackgroundColorSpan(0xFFF2F3F5.toInt()))
        sb.append("\n\n")
    }

    private fun appendTable(sb: android.text.SpannableStringBuilder, rows: List<List<String>>) {
        if (rows.isEmpty()) return
        rows.forEachIndexed { rowIndex, cells ->
            val rowStart = sb.length
            cells.forEachIndexed { index, cell ->
                if (index > 0) sb.append("   ｜   ")
                appendInline(sb, cell)
            }
            if (rowIndex == 0) {
                span(sb, rowStart, sb.length, android.text.style.StyleSpan(android.graphics.Typeface.BOLD))
            }
            sb.append('\n')
        }
        sb.append('\n')
    }

    /** 行内 Markdown：粗体/斜体/行内代码/链接/图片/公式；递归处理嵌套粗斜体。 */
    private fun appendInline(sb: android.text.SpannableStringBuilder, raw: String) {
        if (raw.isEmpty()) return
        var index = 0
        INLINE_TOKEN.findAll(raw).forEach { m ->
            if (m.range.first > index) sb.append(raw.substring(index, m.range.first))
            val g = m.groupValues
            when {
                g[1].isNotEmpty() -> {
                    val start = sb.length
                    appendInline(sb, g[1])
                    span(sb, start, sb.length, android.text.style.StyleSpan(android.graphics.Typeface.BOLD))
                }
                g[2].isNotEmpty() -> {
                    val start = sb.length
                    appendInline(sb, g[2])
                    span(sb, start, sb.length, android.text.style.StyleSpan(android.graphics.Typeface.BOLD))
                }
                g[3].isNotEmpty() -> {
                    val start = sb.length
                    appendInline(sb, g[3])
                    span(sb, start, sb.length, android.text.style.StyleSpan(android.graphics.Typeface.ITALIC))
                }
                g[4].isNotEmpty() -> {
                    val start = sb.length
                    appendInline(sb, g[4])
                    span(sb, start, sb.length, android.text.style.StyleSpan(android.graphics.Typeface.ITALIC))
                }
                g[5].isNotEmpty() -> {
                    val start = sb.length
                    sb.append(g[5])
                    span(sb, start, sb.length, android.text.style.TypefaceSpan("monospace"))
                    span(sb, start, sb.length, android.text.style.BackgroundColorSpan(0xFFF2F3F5.toInt()))
                }
                g[6].isNotEmpty() || m.value.startsWith("![") -> sb.append(tr("〔图片〕"))
                g[7].isNotEmpty() -> appendInline(sb, g[7])
                g[8].isNotEmpty() -> sb.append(g[8])
            }
            index = m.range.last + 1
        }
        if (index < raw.length) sb.append(raw.substring(index))
            .also { /* no-op */ }
    }

    /** 文件名：`DeepSeek-标题`，清理非法字符/过长截断，无标题用时间。 */
    fun shareBaseName(title: String): String {
        val cleaned = title.replace(Regex("[\\\\/:*?\"<>|\\n\\r\\t]"), "_")
            .trim()
            .trim('.', '_')
            .take(40)
        val fallback = SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())
        return "DeepSeek-" + (cleaned.ifBlank { fallback })
    }

    /**
     * 保存分享图到系统相册（MediaStore）。
     * Q+ 走 RELATIVE_PATH（Pictures/DeepSeek ChatBot）；Q 以下写应用外部图片目录兜底。
     * 返回成功保存的数量。
     */
    fun saveToGallery(context: Context, files: List<File>): Int {
        if (files.isEmpty()) return 0
        var saved = 0
        files.forEach { file ->
            val resolver = context.contentResolver
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, file.name)
                    put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(
                        android.provider.MediaStore.Images.Media.RELATIVE_PATH,
                        android.os.Environment.DIRECTORY_PICTURES + "/DeepSeek ChatBot",
                    )
                    put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = runCatching {
                    resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                }.getOrNull() ?: return@forEach
                val ok = runCatching {
                    resolver.openOutputStream(uri)?.use { out ->
                        file.inputStream().use { it.copyTo(out) }
                    } ?: error("无法写入相册")
                }.isSuccess
                if (ok) {
                    values.clear()
                    values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    saved++
                } else {
                    runCatching { resolver.delete(uri, null, null) }
                }
            } else {
                // Android 8/9：MediaStore 需要 WRITE_EXTERNAL_STORAGE，这里落应用外部图片目录（无需权限）
                val dir = File(
                    context.getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES),
                    "DeepSeek ChatBot",
                ).apply { mkdirs() }
                val out = File(dir, file.name)
                if (runCatching { file.copyTo(out, overwrite = true) }.isSuccess) saved++
            }
        }
        return saved
    }

    /** 系统分享图片：单页直接分享，多页用 ACTION_SEND_MULTIPLE。 */
    fun share(context: Context, files: List<File>, title: String) {
        if (files.isEmpty()) return
        val uris = ArrayList<android.net.Uri>()
        files.forEach { file ->
            uris.add(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
        }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uris[0])
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/png"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
        }
        intent.putExtra(Intent.EXTRA_SUBJECT, title)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, tr("分享对话")))
    }
}

/** 生成选中问答组的 Markdown 文本。 */
fun buildShareMarkdown(title: String, groups: List<ShareGroup>): String {
    val english = AppLanguage.english
    val builder = StringBuilder()
    builder.append("# ")
        .append(title.ifBlank { if (english) "New chat" else "新对话" })
        .append("\n\n")
    groups.forEach { group ->
        if (group.question.isNotBlank()) {
            builder.append(if (english) "**User:**\n\n" else "**用户：**\n\n")
                .append(group.question).append("\n\n")
        }
        if (group.answer.isNotBlank()) {
            builder.append(if (english) "**DeepSeek:**\n\n" else "**DeepSeek：**\n\n")
                .append(group.answer).append("\n\n")
        }
    }
    return builder.toString().trim() + "\n"
}

/** 选择模式底部面板：三个分享动作（无复制入口；已选数量由顶栏展示）。 */
@Composable
fun ShareSelectionPanel(
    onGenerateImage: () -> Unit,
    onShareImage: () -> Unit,
    onExportMarkdown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalDeepSeekColors.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 21.dp, topEnd = 21.dp))
            .background(colors.surface)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShareAction(
                label = io.github.citynanflower.deepseekchat.ui.i18n.tr("生成图片"),
                icon = DsIcons.image,
                onClick = onGenerateImage,
                modifier = Modifier.weight(1f),
            )
            ShareAction(
                label = io.github.citynanflower.deepseekchat.ui.i18n.tr("分享图片"),
                icon = DsIcons.share,
                onClick = onShareImage,
                modifier = Modifier.weight(1f),
            )
            ShareAction(
                label = io.github.citynanflower.deepseekchat.ui.i18n.tr("导出 Markdown"),
                icon = DsIcons.download,
                onClick = onExportMarkdown,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ShareAction(label: String, icon: Painter, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalDeepSeekColors.current
    val scale = LocalFontScale.current
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.codeBackground)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(colors.surface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(label, fontSize = (12 * scale).sp, color = colors.textPrimary, maxLines = 1)
    }
}

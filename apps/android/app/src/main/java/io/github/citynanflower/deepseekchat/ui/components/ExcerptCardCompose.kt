package io.github.citynanflower.deepseekchat.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.citynanflower.deepseekchat.R
import io.github.citynanflower.deepseekchat.ui.DeepSeekTheme
import io.github.citynanflower.deepseekchat.ui.i18n.tr
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 摘录分享卡（选中文字 → 分享）：与分享长图同一套视觉（logo/页眉/页脚/字体），
 * 渲染用 Compose + 与聊天页相同的正文样式。
 *
 * 「摘录感」：
 * - 选中的文字正常色（#0F1115），上下文最多各 2 行且为灰色（#A0A4AB）；
 * - 上下文区域的上下边缘做渐隐（遮罩颜色 = 卡片底色），越靠外越淡。
 */
object ExcerptCardCompose {
    private const val WIDTH_PX = 1080
    private const val RENDER_DENSITY = 2.75f
    private const val CONTEXT_LINES = 2
    /** 选中内容最多保留的行数，超出用省略号收尾，避免卡片过高 */
    private const val MAX_SELECTION_LINES = 24
    private const val DESIGN_WIDTH = WIDTH_PX / RENDER_DENSITY

    private const val INK = 0xFF0F1115.toInt()
    private const val MUTED = 0xFFA0A4AB.toInt()
    private const val CARD_BG = 0xFFF6F7F9.toInt()
    private const val META = 0xFF8E9094.toInt()
    private const val BRAND = 0xFF4D6BFE.toInt()

    /** 截取「选区 ± 2 行」的窗口，返回窗口文本与新选区偏移。 */
    private data class ExcerptWindow(val text: String, val selStart: Int, val selEnd: Int, val topContextLines: Int, val bottomContextLines: Int)

    private fun excerptWindow(full: String, start: Int, end: Int): ExcerptWindow {
        val text = full.replace("\r\n", "\n")
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        val lineStarts = ArrayList<Int>().apply {
            add(0)
            text.forEachIndexed { i, c -> if (c == '\n') add(i + 1) }
        }
        fun lineOf(offset: Int): Int = lineStarts.indexOfLast { it <= offset }.coerceAtLeast(0)
        val startLine = lineOf(s)
        val endLine = lineOf((e - 1).coerceAtLeast(s))
        val truncatedEndLine = minOf(endLine, startLine + MAX_SELECTION_LINES - 1)
        val fromLine = maxOf(0, startLine - CONTEXT_LINES)
        val toLine = minOf(lineStarts.size - 1, truncatedEndLine + CONTEXT_LINES)
        val fromOffset = lineStarts[fromLine]
        val toOffset = if (toLine + 1 < lineStarts.size) lineStarts[toLine + 1] - 1 else text.length
        var windowText = text.substring(fromOffset, toOffset)
        var newSelStart = s - fromOffset
        var newSelEnd = minOf(e, toOffset) - fromOffset
        if (truncatedEndLine < endLine) {
            // 选中的行数超限：在截断处补省略号
            newSelEnd = minOf(newSelEnd, windowText.length)
            windowText = windowText.substring(0, newSelEnd) + "…"
        }
        newSelStart = newSelStart.coerceIn(0, windowText.length)
        newSelEnd = newSelEnd.coerceIn(newSelStart, windowText.length)
        return ExcerptWindow(
            text = windowText,
            selStart = newSelStart,
            selEnd = newSelEnd,
            topContextLines = startLine - fromLine,
            bottomContextLines = toLine - truncatedEndLine,
        )
    }

    /** 渲染并写入 cache/excerpt/；失败返回 null。 */
    suspend fun render(
        context: Context,
        title: String,
        fullText: String,
        selStart: Int,
        selEnd: Int,
    ): File? = withContext(Dispatchers.Main) {
        runCatching { renderInternal(context, title, fullText, selStart, selEnd) }.getOrNull()
    }

    private suspend fun renderInternal(
        context: Context,
        title: String,
        fullText: String,
        selStart: Int,
        selEnd: Int,
    ): File? {
        if (fullText.isBlank() || selStart >= selEnd) return null
        val activity = context.findActivity() ?: return null
        val decor = activity.window?.decorView as? ViewGroup ?: return null
        val host = FrameLayout(activity)
        val composeView = ComposeView(activity)
        host.visibility = View.INVISIBLE
        host.addView(composeView, ViewGroup.LayoutParams(FrameLayout.LayoutParams(1, 1)))
        decor.addView(host, ViewGroup.LayoutParams(1, 1))
        host.setViewTreeLifecycleOwner(activity as LifecycleOwner)
        host.setViewTreeSavedStateRegistryOwner(activity as SavedStateRegistryOwner)
        host.setViewTreeViewModelStoreOwner(activity as ViewModelStoreOwner)
        composeView.setViewTreeLifecycleOwner(activity as LifecycleOwner)
        composeView.setViewTreeSavedStateRegistryOwner(activity as SavedStateRegistryOwner)
        composeView.setViewTreeViewModelStoreOwner(activity as ViewModelStoreOwner)
        try {
            val window = excerptWindow(fullText, selStart, selEnd)
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val ready = CompletableDeferred<Unit>()
            composeView.setContent {
                CompositionLocalProvider(LocalDensity provides Density(RENDER_DENSITY)) {
                    DeepSeekTheme(darkTheme = false, fontScale = 1f, iconScale = 1f) {
                        ExcerptCard(
                            title = title.ifBlank { tr("ChatBot 对话") },
                            window = window,
                            date = date,
                        )
                    }
                }
                LaunchedEffect(Unit) { ready.complete(Unit) }
            }
            if (withTimeoutOrNull(5000) { ready.await() } == null) return null
            repeat(2) { delay(32) }
            composeView.measure(
                View.MeasureSpec.makeMeasureSpec(WIDTH_PX, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            )
            val height = composeView.measuredHeight
            if (height <= 0 || height > 20000) return null
            composeView.layout(0, 0, WIDTH_PX, height)
            val bitmap = Bitmap.createBitmap(WIDTH_PX, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.WHITE)
            composeView.draw(Canvas(bitmap))
            val dir = File(context.cacheDir, "excerpt").apply { mkdirs() }
            val cutoff = System.currentTimeMillis() - 24L * 60 * 60 * 1000
            dir.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }
            val file = File(dir, "excerpt_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            return file
        } finally {
            runCatching { composeView.setContent { } }
            runCatching { decor.removeView(host) }
        }
    }

    @Composable
    private fun ExcerptCard(title: String, window: ExcerptWindow, date: String) {
        val lineDp = 29f
        Column(
            Modifier
                .width(DESIGN_WIDTH.dp)
                .background(Color.White)
                .padding(horizontal = 20.dp),
        ) {
            // 页眉（与分享长图同构）
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShareBrandMark()
                Spacer(Modifier.width(8.dp))
                Text("ChatBot for DeepSeek", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(BRAND))
            }
            Spacer(Modifier.height(12.dp))
            Text(
                title,
                fontSize = 21.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.Bold,
                color = Color(INK),
            )
            Spacer(Modifier.height(14.dp))

            // 摘录块：选中正常色、上下文灰色，上下边缘渐隐
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(CARD_BG))
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Text(
                    annotated(window),
                    fontSize = 17.sp,
                    lineHeight = lineDp.sp,
                    color = Color(MUTED),
                )
                // 只覆盖实际存在的上下文行数：选中在第一行时不遮到选中文字
                if (window.topContextLines > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height((lineDp * window.topContextLines).dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(CARD_BG), Color(CARD_BG).copy(alpha = 0f)),
                                ),
                            ),
                    )
                }
                if (window.bottomContextLines > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height((lineDp * window.bottomContextLines).dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(CARD_BG).copy(alpha = 0f), Color(CARD_BG)),
                                ),
                            ),
                    )
                }
            }

            // 页脚（与分享长图同构）
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFFEBEEF2)),
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("摘录于 %s").format(date),
                    fontSize = 12.sp,
                    color = Color(META),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    tr("回答由 AI 生成，仅供参考"),
                    fontSize = 12.sp,
                    color = Color(META),
                )
            }
            Spacer(Modifier.height(18.dp))
        }
    }

    private fun annotated(window: ExcerptWindow): AnnotatedString {
        // 选区来自消息的纯文本，仍带 Markdown 的 ** 粗体记号：这里内联解析，
        // 去掉记号并加粗，同时把选区偏移映射到去掉记号后的坐标。
        val src = window.text
        val out = StringBuilder(src.length)
        val boldRanges = ArrayList<IntRange>()
        val map = IntArray(src.length + 1)
        var i = 0
        while (i < src.length) {
            if (i + 1 < src.length && src[i] == '*' && src[i + 1] == '*') {
                val close = src.indexOf("**", i + 2)
                if (close > 0) {
                    map[i] = out.length
                    map[i + 1] = out.length
                    val startNew = out.length
                    for (k in i + 2 until close) {
                        map[k] = out.length
                        out.append(src[k])
                    }
                    map[close] = out.length
                    map[close + 1] = out.length
                    boldRanges.add(startNew until out.length)
                    i = close + 2
                    continue
                }
            }
            map[i] = out.length
            out.append(src[i])
            i++
        }
        map[src.length] = out.length
        val selStart = map[window.selStart.coerceIn(0, src.length)]
        val selEnd = map[window.selEnd.coerceIn(0, src.length)]
        return buildAnnotatedString {
            append(out.toString())
            if (selEnd > selStart) {
                addStyle(SpanStyle(color = Color(INK)), selStart, selEnd)
            }
            boldRanges.forEach { range ->
                if (range.last + 1 > range.first) {
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold), range.first, range.last + 1)
                }
            }
        }
    }

    private fun Context.findActivity(): Activity? {
        var ctx: Context? = this
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }
}


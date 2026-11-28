package io.github.citynanflower.deepseekchat.ui.components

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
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
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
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
 * Compose 渲染分享长图：直接复用 App 内的 [MarkdownText]，
 * 表格、代码块、列表、标题、引用、公式的排版与聊天页完全一致
 * （旧实现是 StaticLayout + Spannable 近似，表格会退化成「a ｜ b」纯文本）。
 *
 * - 固定 1080px 宽、固定 2.75 渲染密度，保证不同设备产物一致；
 * - 按「组」分页装箱，每组 = 一个提问 + 回答；
 * - 离屏 ComposeView 挂在 1×1 透明 Dialog 上完成组合，再 measure / draw 到 Bitmap。
 */
object ShareCardCompose {
    private const val WIDTH_PX = 1080

    // 与 1080px 对应：1080 / 2.75 ≈ 392.7dp（固定密度 → 不同设备输出一致）
    private const val RENDER_DENSITY = 2.75f
    private const val TARGET_PAGE_PX = 7600
    private const val MAX_PAGE_PX = 20000

    /** 渲染并写入 cache/shared/；失败返回 null。 */
    suspend fun render(context: Context, title: String, groups: List<ShareGroup>): List<File>? =
        withContext(Dispatchers.Main) {
            runCatching { renderInternal(context, title, groups) }.getOrNull()
        }

    private suspend fun renderInternal(
        context: Context,
        title: String,
        groups: List<ShareGroup>,
    ): List<File>? {
        if (groups.isEmpty()) return emptyList()
        val activity = context.findActivity() ?: run {
            android.util.Log.w("SHARECARD", "no activity context: ${context.javaClass.name}")
            return null
        }
        // 直接挂到 Activity 的 decorView：已 attach、LifecycleOwner 沿 view 链天然可得，
        // 不需要自建 Dialog 窗口（自建窗口曾在 attach 时因 owner 查找失败崩溃）。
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
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            cleanOld(dir)

            val dateText = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
            val safeTitle = title.ifBlank { tr("ChatBot 对话") }
            val probe = RenderProbe()

            fun setPage(
                latch: CompletableDeferred<Unit>,
                pageGroups: List<ShareGroup>,
                pageIndex: Int,
                pageCount: Int,
                measure: Boolean,
            ) {
                // setContent 复用同一 composition：LaunchedEffect 必须带递增 key，否则不会重启
                val generation = ++probe.generation
                composeView.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(RENDER_DENSITY)) {
                        DeepSeekTheme(darkTheme = false, fontScale = 1f, iconScale = 1f) {
                            ShareCardPage(
                                title = safeTitle,
                                dateText = dateText,
                                groups = pageGroups,
                                pageIndex = pageIndex,
                                pageCount = pageCount,
                                firstGroupIndex = 0,
                                probe = if (measure) probe else null,
                            )
                        }
                    }
                    LaunchedEffect(generation) { latch.complete(Unit) }
                }
            }

            /** 先备好 latch 再 setContent，避免组合先完成导致永远等不到信号。 */
            suspend fun layoutPage(
                pageGroups: List<ShareGroup>,
                pageIndex: Int,
                pageCount: Int,
                measure: Boolean,
            ): Boolean {
                val latch = CompletableDeferred<Unit>()
                setPage(latch, pageGroups, pageIndex, pageCount, measure)
                val ok = withTimeoutOrNull(5000) { latch.await() } != null
                if (!ok) android.util.Log.w("SHARECARD", "compose layout timeout (page $pageIndex, measure=$measure)")
                // Compose 首帧后字体行高可能再微调一帧，等两帧稳定
                if (ok) repeat(2) { delay(32) }
                return ok
            }

            // ---- 第一遍：整篇测量，收页眉/组/页脚高度 ----
            if (!layoutPage(groups, 0, 1, measure = true)) return null
            composeView.measure(
                View.MeasureSpec.makeMeasureSpec(WIDTH_PX, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            )
            composeView.layout(0, 0, WIDTH_PX, composeView.measuredHeight)

            val headerPx = probe.headerPx
            val footerPx = probe.footerPx
            val groupPx = groups.indices.map { probe.groupHeights[it] ?: 0 }
            if (headerPx <= 0 || footerPx <= 0 || groupPx.any { it <= 0 }) {
                android.util.Log.w(
                    "SHARECARD",
                    "bad probe header=$headerPx footer=$footerPx groups=$groupPx measured=${composeView.measuredHeight}",
                )
                return null
            }

            // ---- 按组装箱 ----
            val budget = TARGET_PAGE_PX - headerPx - footerPx
            val pages = ArrayList<IntRange>()
            var start = 0
            while (start < groups.size) {
                var end = start
                var used = 0
                while (end < groups.size && (end == start || used + groupPx[end] <= budget)) {
                    used += groupPx[end]
                    end++
                }
                pages.add(start until end)
                start = end
            }
            if (pages.isEmpty()) return null

            val base = ShareImage.shareBaseName(safeTitle)
            val stamp = System.currentTimeMillis()
            val files = ArrayList<File>()
            pages.forEachIndexed { pageIndex, range ->
                val pageGroups = groups.subList(range.first, range.last + 1)
                if (!layoutPage(pageGroups, pageIndex, pages.size, measure = false)) return null
                composeView.measure(
                    View.MeasureSpec.makeMeasureSpec(WIDTH_PX, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                )
                val pageHeight = composeView.measuredHeight
                if (pageHeight <= 0 || pageHeight > MAX_PAGE_PX) return null
                composeView.layout(0, 0, WIDTH_PX, pageHeight)
                val bitmap = Bitmap.createBitmap(WIDTH_PX, pageHeight, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.WHITE)
                composeView.draw(Canvas(bitmap))
                val file = File(
                    dir,
                    if (pages.size > 1) "${base}_${stamp}_${"%02d".format(pageIndex + 1)}.png"
                    else "${base}_$stamp.png",
                )
                FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
                files.add(file)
            }
            return files
        } finally {
            runCatching {
                composeView.setContent { }
            }
            runCatching { decor.removeView(host) }
        }
    }

    private fun cleanOld(dir: File) {
        val cutoff = System.currentTimeMillis() - 24L * 60 * 60 * 1000
        dir.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }
    }

    private class RenderProbe {
        var generation: Int = 0
        var headerPx: Int = 0
        var footerPx: Int = 0
        val groupHeights = HashMap<Int, Int>()
    }

    @Composable
    private fun ShareCardPage(
        title: String,
        dateText: String,
        groups: List<ShareGroup>,
        pageIndex: Int,
        pageCount: Int,
        firstGroupIndex: Int,
        probe: RenderProbe?,
    ) {
        val colors = LocalDeepSeekColors.current
        val ink = Color(0xFF0F1115)
        val meta = Color(0xFF8E9094)
        Column(
            Modifier
                .width((WIDTH_PX / RENDER_DENSITY).dp)
                .background(Color.White)
                .padding(horizontal = 20.dp),
        ) {
            // ---- 页眉：logo + 品牌 + 标题 + 时间 ----
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightProbe(probe) { probe?.headerPx = it },
            ) {
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ShareBrandMark()
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "ChatBot for DeepSeek",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF4D6BFE),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    title,
                    fontSize = 21.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.Bold,
                    color = ink,
                )
                Spacer(Modifier.height(4.dp))
                Text(dateText, fontSize = 12.sp, color = meta)
                Spacer(Modifier.height(14.dp))
            }

            // ---- 问答组 ----
            groups.forEachIndexed { localIndex, group ->
                val globalIndex = firstGroupIndex + localIndex
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightProbe(probe) { h -> probe?.groupHeights?.set(globalIndex, h) },
                ) {
                    if (group.question.isNotBlank()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Text(
                                group.question,
                                fontSize = 17.sp,
                                lineHeight = 26.sp,
                                color = ink,
                                modifier = Modifier
                                    .widthIn(max = (WIDTH_PX / RENDER_DENSITY * 0.82f).dp)
                                    .clip(
                                        RoundedCornerShape(
                                            topStart = 22.dp,
                                            topEnd = 20.dp,
                                            bottomEnd = 5.dp,
                                            bottomStart = 22.dp,
                                        ),
                                    )
                                    .background(colors.bubbleUser)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    if (group.answer.isNotBlank()) {
                        MarkdownText(markdown = group.answer, modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }

            // ---- 页脚 ----
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightProbe(probe) { probe?.footerPx = it }
                    .padding(bottom = 18.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(0xFFEBEEF2)),
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tr("由 ChatBot for DeepSeek 生成 · 非官方客户端"),
                        fontSize = 12.sp,
                        color = meta,
                        modifier = Modifier.weight(1f),
                    )
                    if (pageCount > 1) {
                        Text("${pageIndex + 1}/$pageCount", fontSize = 12.sp, color = meta)
                    }
                }
            }
        }
    }

    /** 测量遍上报高度；渲染遍（probe=null）不挂任何附加 Modifier。 */
    private fun Modifier.heightProbe(probe: RenderProbe?, onHeight: (Int) -> Unit): Modifier =
        if (probe == null) this else this.onSizeChanged { onHeight(it.height) }

    private fun Context.findActivity(): android.app.Activity? {
        var ctx: Context? = this
        while (ctx is ContextWrapper) {
            if (ctx is android.app.Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }
}
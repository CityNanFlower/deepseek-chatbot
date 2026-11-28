package io.github.citynanflower.deepseekchat.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/** 摘录分享图（官方同构）：白底 + logo + 标题 + 选中段落 + 分隔线 + 摘录日期 + AI 提示。 */
object ExcerptShare {
    fun build(context: Context, title: String, paragraphs: List<String>): Bitmap {
        val density = context.resources.displayMetrics.density
        fun dp(v: Float) = (v * density).toInt()
        val width = dp(360f)
        val pad = dp(24f)
        val textWidth = width - pad * 2
        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1115")
            textSize = dp(16f).toFloat()
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val bold = TextPaint(body).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
        val gray = TextPaint(body).apply { color = Color.parseColor("#81858C"); textSize = dp(13f).toFloat() }
        val layouts = paragraphs.map { para ->
            StaticLayout.Builder.obtain(para, 0, para.length, body, textWidth)
                .setLineSpacing(dp(4f).toFloat(), 1f)
                .build()
        }
        val titleLayout = StaticLayout.Builder.obtain(title, 0, title.length, bold, textWidth).build()
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val footer1 = io.github.citynanflower.deepseekchat.ui.i18n.tr("摘录于 %s").format(date)
        val footer2 = io.github.citynanflower.deepseekchat.ui.i18n.tr("回答由 AI 生成，仅供参考")
        val f1 = StaticLayout.Builder.obtain(footer1, 0, footer1.length, gray, textWidth).build()
        val f2 = StaticLayout.Builder.obtain(footer2, 0, footer2.length, gray, textWidth).build()
        var height = dp(24f) + dp(28f) + dp(20f) + titleLayout.height + dp(20f)
        layouts.forEach { height += it.height + dp(14f) }
        height += dp(16f) + 1 + dp(16f) + f1.height + dp(4f) + f2.height + dp(24f)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#F7F8FA"))
        var y = dp(24f).toFloat()
        // logo
        runCatching {
            val d = androidx.core.content.ContextCompat.getDrawable(
                context, io.github.citynanflower.deepseekchat.R.drawable.ic_whale,
            )
            d?.setBounds(pad, y.toInt(), pad + dp(28f), y.toInt() + dp(28f))
            d?.draw(canvas)
        }
        y += dp(28f) + dp(20f)
        canvas.save(); canvas.translate(pad.toFloat(), y); titleLayout.draw(canvas); canvas.restore()
        y += titleLayout.height + dp(20f)
        layouts.forEach { l ->
            canvas.save(); canvas.translate(pad.toFloat(), y); l.draw(canvas); canvas.restore()
            y += l.height + dp(14f)
        }
        y += dp(16f)
        val line = Paint().apply { color = Color.parseColor("#EBEEF2") }
        canvas.drawRect(pad.toFloat(), y, (width - pad).toFloat(), y + 1, line)
        y += 1 + dp(16f)
        canvas.save(); canvas.translate(pad.toFloat(), y); f1.draw(canvas); canvas.restore()
        y += f1.height + dp(4f)
        canvas.save(); canvas.translate(pad.toFloat(), y); f2.draw(canvas); canvas.restore()
        return bmp
    }

    /** 分享已渲染好的摘录图（Compose 渲染产物）；失败返回 false。 */
    fun shareFile(context: Context, file: File): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, tr("分享摘录")))
        }.isSuccess
    }

    /** 分享摘录图；失败返回 false（调用方据此提示，不再静默无反应）。 */
    fun share(context: Context, bmp: Bitmap): Boolean {
        return runCatching {
            val dir = File(context.cacheDir, "excerpt").apply { mkdirs() }
            val file = File(dir, "excerpt_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, tr("分享摘录")))
        }.isSuccess
    }
}

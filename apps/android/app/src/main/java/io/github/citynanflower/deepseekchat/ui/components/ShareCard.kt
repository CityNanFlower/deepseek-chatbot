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

    /** 文件名：`ChatBot-标题`，清理非法字符/过长截断，无标题用时间。 */
    fun shareBaseName(title: String): String {
        val cleaned = title.replace(Regex("[\\\\/:*?\"<>|\\n\\r\\t]"), "_")
            .trim()
            .trim('.', '_')
            .take(40)
        val fallback = SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())
        return "ChatBot-" + (cleaned.ifBlank { fallback })
    }

    /**
     * 保存分享图到系统相册（MediaStore）。
     * Q+ 走 RELATIVE_PATH（Pictures/ChatBot for DeepSeek）；Q 以下写应用外部图片目录兜底。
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
                        android.os.Environment.DIRECTORY_PICTURES + "/ChatBot for DeepSeek",
                    )
                    put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = runCatching {
                    resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                }.getOrNull() ?: return@forEach
                val ok = runCatching {
                    resolver.openOutputStream(uri)?.use { out ->
                        file.inputStream().use { it.copyTo(out) }
                    } ?: error(tr("无法写入相册"))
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
                    "ChatBot for DeepSeek",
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
    val builder = StringBuilder()
    builder.append("# ")
        .append(title.ifBlank { tr("新对话") })
        .append("\n\n")
    groups.forEach { group ->
        if (group.question.isNotBlank()) {
            builder.append(tr("**用户：**\n\n"))
                .append(group.question).append("\n\n")
        }
        if (group.answer.isNotBlank()) {
            builder.append(tr("**DeepSeek：**\n\n"))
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

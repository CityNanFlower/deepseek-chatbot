package io.github.citynanflower.deepseekchat.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import io.github.citynanflower.deepseekchat.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.citynanflower.deepseekchat.local.LocalFile
import io.github.citynanflower.deepseekchat.ui.DraftAttachment
import io.github.citynanflower.deepseekchat.ui.LocalDeepSeekColors
import io.github.citynanflower.deepseekchat.ui.LocalIsDark
import java.io.File
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/** 附件原件路径：应用私有目录 attachments/ 或 images/（与 SessionRepository 约定一致）。 */
internal fun localFileOf(context: android.content.Context, file: LocalFile): File? {
    val name = (file.localPath ?: file.name).replace('\\', '/').substringAfterLast('/')
    return listOf(
        File(File(context.filesDir, "attachments"), name),
        File(File(context.filesDir, "images"), name),
    ).firstOrNull { it.isFile }
}

internal data class FileBadge(val label: String, val color: Color)

internal fun fileBadgeFor(name: String): FileBadge {
    val ext = name.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "pdf" -> FileBadge("PDF", Color(0xFFE5484D))
        "doc", "docx" -> FileBadge("DOC", Color(0xFF2B6CB0))
        "xls", "xlsx", "csv" -> FileBadge("XLS", Color(0xFF2F855A))
        "ppt", "pptx" -> FileBadge("PPT", Color(0xFFDD6B20))
        "zip", "rar", "7z", "tar", "gz" -> FileBadge("ZIP", Color(0xFF6B7280))
        "txt", "md", "log" -> FileBadge("TXT", Color(0xFF4B5563))
        "png", "jpg", "jpeg", "gif", "webp", "bmp", "heic" -> FileBadge("IMG", Color(0xFF319795))
        "mp3", "wav", "m4a", "aac", "flac" -> FileBadge("AUD", Color(0xFF805AD5))
        "mp4", "mov", "mkv", "webm" -> FileBadge("VID", Color(0xFFD53F8C))
        else -> FileBadge("FILE", Color(0xFF6B7280))
    }
}

internal fun formatFileSize(size: Long): String = when {
    size >= 1024L * 1024L -> String.format("%.1f MB", size / 1024f / 1024f)
    size >= 1024L -> String.format("%.0f KB", size / 1024f)
    else -> "$size B"
}

/**
 * 文件类型图标：彩色圆角块 + 白色「纸页」轮廓 + 类型缩写。
 * PDF 红 / Word 蓝 / Excel 绿 / PPT 橙 / ZIP 灰 / 文本 / 音频 / 视频…（官方卡片同款语义）。
 */
@Composable
internal fun FileTypeIcon(
    fileName: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val badge = remember(fileName) { fileBadgeFor(fileName) }
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.26f))
            .background(badge.color),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val left = w * 0.28f
            val right = w * 0.72f
            val top = h * 0.16f
            val bottom = h * 0.84f
            val fold = w * 0.14f
            val path = Path().apply {
                moveTo(left, top)
                lineTo(right - fold, top)
                lineTo(right, top + fold)
                lineTo(right, bottom)
                lineTo(left, bottom)
                close()
            }
            drawPath(path, Color.White.copy(alpha = 0.96f))
            val foldPath = Path().apply {
                moveTo(right - fold, top)
                lineTo(right - fold, top + fold)
                lineTo(right, top + fold)
                close()
            }
            drawPath(foldPath, badge.color.copy(alpha = 0.45f))
        }
        Text(
            badge.label,
            color = Color.White,
            fontSize = (size.value * 0.20f).sp,
            lineHeight = (size.value * 0.22f).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(top = size * 0.16f),
        )
    }
}

/**
 * 输入区文件卡（官方格式）：圆角 16、浅灰底、40dp 类型图标 + 文件名/大小 + 右上角移除键。
 * 超长文件名省略；上传中/失败遮罩沿用。
 */
@Composable
internal fun AttachmentFileCard(
    item: DraftAttachment,
    onRemove: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDark.current
    val colors = LocalDeepSeekColors.current
    Box(
        modifier
            .width(178.dp)
            .height(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDark) Color(0xFF2C2C2E) else Color(0xFFF7F8FA))
            .border(1.dp, if (isDark) Color(0x1FFFFFFF) else Color(0x0F000000), RoundedCornerShape(16.dp))
    ) {
        Row(
            Modifier.fillMaxSize().padding(start = 10.dp, end = 22.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FileTypeIcon(item.file.name, 40.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                androidx.compose.material3.Text(
                    item.file.name,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    formatFileSize(item.file.size),
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = colors.textTertiary,
                    maxLines = 1,
                )
            }
        }
        if (item.uploading) {
            Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(Color(0x33000000)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = Color.White,
                )
            }
        } else if (item.error != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x59000000))
                    .clickable { onRetry() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = DsIcons.refresh,
                    contentDescription = tr("上传失败，点击重试"),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        RemoveBadge(onRemove, Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 6.dp))
    }
}

/** 输入区图片卡：方形缩略图（官方：图片排在文件卡之后），点击预览。 */
@Composable
internal fun AttachmentImageCard(
    item: DraftAttachment,
    onRemove: () -> Unit,
    onRetry: () -> Unit,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = LocalDeepSeekColors.current
    val local = remember(item.file.localPath, item.file.name) { localFileOf(context, item.file) }
    Box(
        modifier
            .size(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.codeBackground)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .clickable(enabled = !item.uploading && item.error == null) { onPreview() },
    ) {
        if (local != null) {
            AsyncImage(
                model = local,
                contentDescription = item.file.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(DsIcons.image, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(22.dp))
            }
        }
        if (item.uploading) {
            Box(Modifier.fillMaxSize().background(Color(0x33000000)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = Color.White,
                )
            }
        } else if (item.error != null) {
            Box(
                Modifier.fillMaxSize().background(Color(0x59000000)).clickable { onRetry() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(DsIcons.refresh, contentDescription = tr("上传失败，点击重试"), tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        RemoveBadge(onRemove, Modifier.align(Alignment.TopEnd).offset(x = (-5).dp, y = 5.dp))
    }
}

/** 右上角移除键：半透明黑圆 + 白叉（官方卡片同款）。 */
@Composable
private fun RemoveBadge(onRemove: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(19.dp)
            .clip(CircleShape)
            .background(Color(0x99000000))
            .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onRemove,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = DsIcons.closeFill,
            contentDescription = tr("移除"),
            tint = Color.White,
            modifier = Modifier.size(11.dp),
        )
    }
}

/**
 * 全屏图片预览：黑底、双击/双指缩放、拖动，点空白或右上角关闭。
 */
@Composable
internal fun ImagePreviewDialog(file: File, onDismiss: () -> Unit) {
    val colors = LocalDeepSeekColors.current
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xF2000000))
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onDismiss() })
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 5f)
                        offset = if (scale <= 1.02f) {
                            Offset.Zero
                        } else {
                            Offset(
                                (offset.x + pan.x).coerceIn(-size.width * (scale - 1), size.width * (scale - 1)),
                                (offset.y + pan.y).coerceIn(-size.height * (scale - 1), size.height * (scale - 1)),
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = file,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 40.dp, end = 16.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0x73000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(DsIcons.close, contentDescription = tr("关闭"), tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** 气泡内图片缩略图（发出后仍可点开预览）。 */
@Composable
internal fun MessageImageThumb(file: LocalFile, size: Dp = 96.dp) {
    val colors = LocalDeepSeekColors.current
    val context = LocalContext.current
    val local = remember(file.localPath, file.name) { localFileOf(context, file) }
    var preview by remember { mutableStateOf(false) }
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.codeBackground)
            .clickable(enabled = local != null) { preview = true },
        contentAlignment = Alignment.Center,
    ) {
        if (local != null) {
            AsyncImage(
                model = local,
                contentDescription = file.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(DsIcons.image, contentDescription = file.name, tint = colors.textTertiary, modifier = Modifier.size(24.dp))
        }
    }
    if (preview && local != null) {
        ImagePreviewDialog(local, onDismiss = { preview = false })
    }
}

/** 气泡内文件卡（发送后）：与输入区同款格式，紧凑版。 */
@Composable
internal fun MessageFileCard(file: LocalFile) {
    val isDark = LocalIsDark.current
    val colors = LocalDeepSeekColors.current
    Row(
        Modifier
            .width(190.dp)
            .height(60.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isDark) Color(0x14FFFFFF) else Color(0x8CFFFFFF))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FileTypeIcon(file.name, 36.dp)
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            androidx.compose.material3.Text(
                file.name,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                formatFileSize(file.size),
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = colors.textTertiary,
            )
        }
    }
}

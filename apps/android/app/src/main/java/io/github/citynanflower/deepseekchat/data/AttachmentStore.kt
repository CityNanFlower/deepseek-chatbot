package io.github.citynanflower.deepseekchat.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import io.github.citynanflower.deepseekchat.local.LocalFile
import java.io.File
import java.util.UUID

/**
 * 附件原件仓库：复制到应用私有目录，避免 SAF 授权过期后读不到。
 * 非图片附件仅保留本地原件用于重传；归档导出时只打包图片（与官方一致）。
 */
class AttachmentStore(context: Context) {
    private val context = context.applicationContext
    private val root = File(context.filesDir, "attachments").apply { mkdirs() }

    fun import(uri: Uri, fallbackName: String? = null): LocalFile? {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri).orEmpty().ifBlank { "application/octet-stream" }
        var displayName = fallbackName.orEmpty()
        var size = 0L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIndex >= 0) displayName = cursor.getString(nameIndex).orEmpty()
                        if (sizeIndex >= 0) size = cursor.getLong(sizeIndex)
                    }
                }
        }
        if (displayName.isBlank()) displayName = "attachment"
        val id = UUID.randomUUID().toString()
        val extension = displayName.substringAfterLast('.', "").takeIf { it.isNotBlank() }
        val target = File(root, if (extension != null) "$id.$extension" else id)
        val bytes = runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            ?: return null
        runCatching { target.writeBytes(bytes) }.getOrNull() ?: return null
        // isImage 兜底嗅探：部分文件选择器对图片报 application/octet-stream，
        // 只看 mime 会把图当文档按 size/4 估算 token（一张 3MB 图 ≈ 32K，直接吃满对话预算）
        val isImage = mime.startsWith("image/") ||
            extension?.lowercase() in setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif")
        return LocalFile(
            id = id,
            serverId = null,
            name = displayName,
            size = if (size > 0) size else bytes.size.toLong(),
            isImage = isImage,
            mimeType = mime,
            localPath = target.name,
        )
    }

    fun bytes(file: LocalFile): ByteArray? {
        val name = file.localPath ?: return null
        val target = File(root, name)
        if (!target.exists()) return null
        return runCatching { target.readBytes() }.getOrNull()
    }

    fun file(file: LocalFile): File? {
        val name = file.localPath ?: return null
        val target = File(root, name)
        return target.takeIf { it.exists() }
    }

    fun delete(file: LocalFile) {
        file.localPath?.let { File(root, it).delete() }
    }

    fun clear() {
        root.listFiles()?.forEach { it.delete() }
    }
}

package io.github.citynanflower.deepseekchat.data

import android.content.Context
import io.github.citynanflower.deepseekchat.archive.PortableArchive
import io.github.citynanflower.deepseekchat.archive.PortableBundle
import io.github.citynanflower.deepseekchat.archive.PortableIndexEntry
import io.github.citynanflower.deepseekchat.archive.PortableSession
import io.github.citynanflower.deepseekchat.archive.portableJson
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * 会话仓库：每个会话一个 Portable v3 JSON 文件（内部存储也直接使用跨端格式）。
 * - 写入走临时文件 + rename，避免中途被杀留下截断 JSON；
 * - 导入先整体校验，再替换目录（staging → 正式），失败保留原数据。
 */
class SessionRepository(context: Context) {
    private val root = File(context.filesDir, "sessions").apply { mkdirs() }
    private val imagesDir = File(context.filesDir, "images").apply { mkdirs() }

    fun list(): List<PortableSession> =
        root.listFiles()
            ?.filter { it.isFile && it.extension == "json" }
            ?.mapNotNull { file ->
                runCatching {
                    portableJson.decodeFromString(PortableSession.serializer(), file.readText())
                }.getOrNull()
            }
            ?.sortedByDescending { it.updated_at }
            .orEmpty()

    fun load(id: String): PortableSession? {
        val file = fileFor(id)
        if (!file.exists()) return null
        return runCatching {
            portableJson.decodeFromString(PortableSession.serializer(), file.readText())
        }.getOrNull()
    }

    fun save(session: PortableSession) {
        val target = fileFor(session.id)
        val temp = File(target.parentFile, target.name + ".tmp")
        FileOutputStream(temp).use { out ->
            out.write(portableJson.encodeToString(PortableSession.serializer(), session).toByteArray())
            out.fd.sync()
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }

    fun delete(id: String) {
        fileFor(id).delete()
    }

    fun replaceAll(bundle: PortableBundle) {
        val staging = File(root.parentFile, "sessions.staging")
        val backup = File(root.parentFile, "sessions.backup")
        staging.deleteRecursively()
        staging.mkdirs()
        try {
            for (session in bundle.sessions) {
                val file = File(staging, safeName(session.id) + ".json")
                file.writeText(portableJson.encodeToString(PortableSession.serializer(), session))
            }
            backup.deleteRecursively()
            if (root.exists() && !root.renameTo(backup)) {
                throw IllegalStateException("无法备份原会话")
            }
            if (!staging.renameTo(root)) {
                if (backup.exists()) backup.renameTo(root)
                throw IllegalStateException("无法替换会话目录")
            }
            backup.deleteRecursively()
            // 图片：按归档条目名保存（后续附件渲染使用）
            bundle.images.forEach { (path, bytes) ->
                val name = path.substringAfterLast('/').substringAfterLast('\\')
                if (name.isNotBlank()) {
                    File(imagesDir, name).writeBytes(bytes)
                }
            }
        } catch (error: Throwable) {
            staging.deleteRecursively()
            if (!root.exists() && backup.exists()) backup.renameTo(root)
            throw error
        }
    }

    fun exportBundle(): PortableBundle {
        val sessions = list()
        return PortableBundle(
            sessions = sessions,
            index = sessions.map { session ->
                PortableIndexEntry(
                    id = session.id,
                    title = session.title,
                    pinned = session.pinned,
                    message_count = session.messages.size,
                    inserted_at = session.inserted_at,
                    updated_at = session.updated_at,
                )
            },
            images = emptyMap(),
        )
    }

    fun newSession(modeId: String = "chat"): PortableSession {
        val now = io.github.citynanflower.deepseekchat.archive.nowIso()
        return PortableSession(
            id = UUID.randomUUID().toString(),
            title = null,
            pinned = false,
            current_message_id = 0,
            inserted_at = now,
            updated_at = now,
            messages = emptyList(),
            extension = io.github.citynanflower.deepseekchat.archive.PortableExtension(mode_id = modeId),
        )
    }

    private fun fileFor(id: String): File = File(root, safeName(id) + ".json")

    private fun safeName(id: String): String {
        val cleaned = id.filter { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' }
        return cleaned.ifBlank { UUID.randomUUID().toString() }
    }

    /** 仅测试/维护用：归档写出的原始字节。 */
    fun archiveBytes(): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        PortableArchive.write(exportBundle(), out)
        return out.toByteArray()
    }
}

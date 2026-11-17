package io.github.citynanflower.deepseekchat.data

import android.content.Context
import io.github.citynanflower.deepseekchat.archive.PortableArchive
import io.github.citynanflower.deepseekchat.archive.PortableBundle
import io.github.citynanflower.deepseekchat.archive.PortableIndexEntry
import io.github.citynanflower.deepseekchat.archive.PortableSession
import io.github.citynanflower.deepseekchat.local.LocalPreset
import io.github.citynanflower.deepseekchat.local.LocalSession
import io.github.citynanflower.deepseekchat.local.localJson
import io.github.citynanflower.deepseekchat.local.toLocal
import io.github.citynanflower.deepseekchat.local.toPortable
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * 会话仓库：每个会话一个 LocalSession JSON 文件。
 * - 写入走临时文件 + rename，避免中途被杀留下截断 JSON；
 * - 读取兼容旧版 Portable v3 JSON（首次读取后按需重写）；
 * - 导入先整体校验，再替换目录（staging → 正式），失败保留原数据。
 */
class SessionRepository(context: Context) {
    private val root = File(context.filesDir, "sessions").apply { mkdirs() }
    private val imagesDir = File(context.filesDir, "images").apply { mkdirs() }

    fun list(): List<LocalSession> =
        root.listFiles()
            ?.filter { it.isFile && it.extension == "json" }
            ?.mapNotNull { file -> readFile(file) }
            ?.sortedWith(compareByDescending<LocalSession> { it.pinned }.thenByDescending { it.updatedAt })
            .orEmpty()

    fun load(id: String): LocalSession? {
        val file = fileFor(id)
        if (!file.exists()) return null
        return readFile(file)
    }

    fun save(session: LocalSession) {
        val target = fileFor(session.id)
        val temp = File(target.parentFile, target.name + ".tmp")
        FileOutputStream(temp).use { out ->
            out.write(localJson.encodeToString(LocalSession.serializer(), session).toByteArray())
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

    fun deleteAll() {
        root.listFiles()?.forEach { it.delete() }
    }

    fun setPinned(id: String, pinned: Boolean) {
        val session = load(id) ?: return
        save(session.copy(pinned = pinned, updatedAt = System.currentTimeMillis()))
    }

    fun rename(id: String, title: String) {
        val session = load(id) ?: return
        save(session.copy(title = title.trim(), updatedAt = System.currentTimeMillis()))
    }

    fun replaceAll(bundle: PortableBundle) {
        val staging = File(root.parentFile, "sessions.staging")
        val backup = File(root.parentFile, "sessions.backup")
        staging.deleteRecursively()
        staging.mkdirs()
        try {
            for (portable in bundle.sessions) {
                val session = portable.toLocal()
                val file = File(staging, safeName(session.id) + ".json")
                file.writeText(localJson.encodeToString(LocalSession.serializer(), session))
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
            sessions = sessions.map { it.toPortable() },
            index = sessions.map { session ->
                PortableIndexEntry(
                    id = session.id,
                    title = session.title.takeIf { it.isNotBlank() },
                    pinned = false,
                    message_count = session.messages.size,
                    inserted_at = io.github.citynanflower.deepseekchat.archive.isoFromEpochMillis(session.createdAt),
                    updated_at = io.github.citynanflower.deepseekchat.archive.isoFromEpochMillis(session.updatedAt),
                )
            },
            images = emptyMap(),
        )
    }

    fun newSession(
        modeId: String = "chat",
        createModel: String? = null,
        preset: LocalPreset? = null,
        genreId: String? = null,
        temperature: Double? = null,
    ): LocalSession {
        val now = System.currentTimeMillis()
        return LocalSession(
            id = UUID.randomUUID().toString(),
            title = "",
            createdAt = now,
            updatedAt = now,
            modeId = modeId,
            createModel = if (modeId == "create") createModel else null,
            preset = if (modeId == "create") preset else null,
            genreId = if (modeId == "create") genreId else null,
            temperature = if (modeId == "create") temperature else null,
            rootMessageId = null,
        )
    }

    private fun readFile(file: File): LocalSession? {
        val raw = runCatching { file.readText() }.getOrNull() ?: return null
        val local = runCatching {
            localJson.decodeFromString(LocalSession.serializer(), raw)
        }.getOrNull()
        if (local != null) return local
        // 旧版直接存 Portable v3；读出来转换后顺手重写为本地格式。
        val portable = runCatching {
            io.github.citynanflower.deepseekchat.archive.portableJson
                .decodeFromString(PortableSession.serializer(), raw)
        }.getOrNull() ?: return null
        val converted = portable.toLocal()
        runCatching { save(converted) }
        return converted
    }

    private fun fileFor(id: String): File = File(root, safeName(id) + ".json")

    private fun safeName(id: String): String {
        val cleaned = id.filter { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' }
        return cleaned.ifBlank { UUID.randomUUID().toString() }
    }

    /** 归档写出的原始字节。 */
    fun archiveBytes(): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        PortableArchive.write(exportBundle(), out)
        return out.toByteArray()
    }
}

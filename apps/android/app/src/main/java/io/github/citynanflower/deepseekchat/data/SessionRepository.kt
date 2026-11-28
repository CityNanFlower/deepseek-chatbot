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
import io.github.citynanflower.deepseekchat.ui.i18n.tr

/**
 * 会话仓库：每个会话一个 LocalSession JSON 文件。
 * - 写入走临时文件 + rename，避免中途被杀留下截断 JSON；
 * - 读取兼容旧版 Portable v3 JSON（首次读取后按需重写）；
 * - 导入先整体校验，再替换目录（staging → 正式），失败保留原数据。
 */
class SessionRepository(context: Context) {
    private val root = File(context.filesDir, "sessions").apply { mkdirs() }
    private val imagesDir = File(context.filesDir, "images").apply { mkdirs() }
    /** 附件原件目录与 AttachmentStore 一致：导出从这里读、导入往这里写。 */
    private val attachmentsDir = File(context.filesDir, "attachments").apply { mkdirs() }

    /** 会话摘要缓存：导入大量对话后避免每次操作全量读盘/反序列化。 */
    private var cache: List<LocalSession>? = null

    private fun sortSessions(sessions: List<LocalSession>): List<LocalSession> =
        sessions.sortedWith(
            compareByDescending<LocalSession> { it.pinned }.thenByDescending { it.updatedAt },
        )

    fun list(): List<LocalSession> {
        cache?.let { return it }
        val loaded = sortSessions(
            root.listFiles()
                ?.filter { it.isFile && it.extension == "json" }
                ?.mapNotNull { file -> readFile(file) }
                .orEmpty(),
        )
        cache = loaded
        return loaded
    }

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
        cache = cache?.let { current -> sortSessions(current.filter { it.id != session.id } + session) }
    }

    fun delete(id: String) {
        fileFor(id).delete()
        cache = cache?.filter { it.id != id }
    }

    fun deleteAll() {
        root.listFiles()?.forEach { it.delete() }
        cache = emptyList()
    }

    fun setPinned(id: String, pinned: Boolean) {
        val session = load(id) ?: return
        save(session.copy(pinned = pinned, updatedAt = System.currentTimeMillis()))
    }

    fun rename(id: String, title: String) {
        val session = load(id) ?: return
        save(session.copy(title = title.trim(), updatedAt = System.currentTimeMillis()))
    }

    fun replaceAll(bundle: PortableBundle, zipFile: java.io.File? = null) {
        val staging = File(root.parentFile, "sessions.staging")
        val backup = File(root.parentFile, "sessions.backup")
        staging.deleteRecursively()
        staging.mkdirs()
        try {
            val imported = ArrayList<LocalSession>()
            for (portable in bundle.sessions) {
                val session = portable.toLocal()
                // 导入图片的 export_path 是 ZIP 内路径；本地统一落盘为 attachments/{最后一段}，
                // 并把 localPath 归一为文件名（AttachmentStore / 草稿缩略图都按文件名查找）。
                val fixed = session.copy(
                    messages = session.messages.map { message ->
                        if (message.files.isEmpty()) {
                            message
                        } else {
                            message.copy(
                                files = message.files.map { file ->
                                    val path = file.localPath
                                    if (file.isImage && !path.isNullOrBlank()) {
                                        file.copy(localPath = path.replace('\\', '/').substringAfterLast('/'))
                                    } else {
                                        file
                                    }
                                },
                            )
                        }
                    },
                )
                val target = File(staging, safeName(fixed.id) + ".json")
                target.writeText(localJson.encodeToString(LocalSession.serializer(), fixed))
                imported.add(fixed)
            }
            backup.deleteRecursively()
            if (root.exists() && !root.renameTo(backup)) {
                throw IllegalStateException(tr("无法备份原会话"))
            }
            if (!staging.renameTo(root)) {
                if (backup.exists()) backup.renameTo(root)
                throw IllegalStateException(tr("无法替换会话目录"))
            }
            backup.deleteRecursively()
            cache = sortSessions(imported)
            if (zipFile != null) {
                // 大归档：附件逐条流式落盘，不进内存
                java.util.zip.ZipFile(zipFile).use { z ->
                    bundle.imageNames.forEach { path ->
                        val entry = z.getEntry(path) ?: return@forEach
                        val name = path.replace('\\', '/').substringAfterLast('/')
                        if (name.isNotBlank()) {
                            z.getInputStream(entry).use { input ->
                                File(attachmentsDir, name).outputStream().use { out -> input.copyTo(out) }
                            }
                        }
                    }
                }
            } else {
                bundle.images.forEach { (path, bytes) ->
                    val name = path.replace('\\', '/').substringAfterLast('/')
                    if (name.isNotBlank()) {
                        File(attachmentsDir, name).writeBytes(bytes)
                    }
                }
            }
        } catch (error: Throwable) {
            cache = null
            staging.deleteRecursively()
            if (!root.exists() && backup.exists()) backup.renameTo(root)
            throw error
        }
    }

    /**
     * 构建导出归档（全量 ids=null 或选中会话）：图片按官方路径
     * `chat_sessions/{session_id}_files/{file_id}_{file_name}` 打包；
     * 返回 bundle 与需要流式写入的文件映射（不载入内存，大导出不 OOM）。
     */
    /**
     * 合并导入：保留本机现有会话，只把归档里的会话追加进来。
     * - 会话 id 冲突时给导入会话重新生成 id，并重映射消息 id/parentId/selectedChildId；
     * - 附件按文件名落盘，已存在则不覆盖；
     * - 返回实际新增的会话数。
     */
    fun mergeAll(bundle: PortableBundle, zipFile: java.io.File? = null): Int {
        val existingIds = list().map { it.id }.toMutableSet()
        val imported = ArrayList<LocalSession>()
        for (portable in bundle.sessions) {
            var session = portable.toLocal()
            // 同一归档重复导入：已存在的会话直接跳过，避免生成重复副本
            if (session.id in existingIds) continue
            // 导入图片的 export_path 是 ZIP 内路径；本地统一落盘为 attachments/{最后一段}
            session = session.copy(
                messages = session.messages.map { message ->
                    if (message.files.isEmpty()) {
                        message
                    } else {
                        message.copy(
                            files = message.files.map { file ->
                                val path = file.localPath
                                if (file.isImage && !path.isNullOrBlank()) {
                                    file.copy(localPath = path.replace('\\', '/').substringAfterLast('/'))
                                } else {
                                    file
                                }
                            },
                        )
                    }
                },
            )
            save(session)
            existingIds += session.id
            imported += session
        }
        if (zipFile != null) {
            java.util.zip.ZipFile(zipFile).use { z ->
                bundle.imageNames.forEach { path ->
                    val entry = z.getEntry(path) ?: return@forEach
                    val name = path.replace('\\', '/').substringAfterLast('/')
                    if (name.isNotBlank()) {
                        val target = File(attachmentsDir, name)
                        // 不覆盖本机同名附件：内容相同则复用，不同则保留本机原件
                        if (!target.exists()) {
                            z.getInputStream(entry).use { input ->
                                target.outputStream().use { out -> input.copyTo(out) }
                            }
                        }
                    }
                }
            }
        } else {
            bundle.images.forEach { (path, bytes) ->
                val name = path.replace('\\', '/').substringAfterLast('/')
                if (name.isNotBlank()) {
                    val target = File(attachmentsDir, name)
                    if (!target.exists()) target.writeBytes(bytes)
                }
            }
        }
        return imported.size
    }

    fun buildExportBundle(ids: List<String>? = null): ArchiveExport {
        val sessions = if (ids == null) list() else ids.mapNotNull { load(it) }
        val imageFiles = LinkedHashMap<String, File>()
        val portables = sessions.map { session ->
            session.toPortable { file ->
                if (!file.isImage) return@toPortable null
                val local = resolveImageFile(file) ?: return@toPortable null
                val safeFileId = file.id
                    .filter { it.isLetterOrDigit() || it == '-' || it == '_' }
                    .ifBlank { "file" }
                val safeFileName = file.name
                    .replace('/', '_')
                    .replace('\\', '_')
                    .ifBlank { "image" }
                val path = "chat_sessions/${safeName(session.id)}_files/${safeFileId}_$safeFileName"
                imageFiles[path] = local
                path
            }
        }
        val index = portables.map { portable ->
            PortableIndexEntry(
                id = portable.id,
                title = portable.title,
                pinned = false,
                message_count = portable.messages.size,
                inserted_at = portable.inserted_at,
                updated_at = portable.updated_at,
            )
        }
        return ArchiveExport(
            bundle = PortableBundle(sessions = portables, index = index, images = emptyMap()),
            imageFiles = imageFiles,
        )
    }

    /** 本地图片原件：优先 attachments（新上传/导入），兼容旧 images 目录与带目录的旧 localPath。 */
    private fun resolveImageFile(file: io.github.citynanflower.deepseekchat.local.LocalFile): File? {
        val localPath = file.localPath ?: return null
        val name = localPath.replace('\\', '/').substringAfterLast('/')
        return listOf(
            File(attachmentsDir, localPath),
            File(attachmentsDir, name),
            File(imagesDir, name),
        ).firstOrNull { it.isFile }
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
        val export = buildExportBundle()
        val out = java.io.ByteArrayOutputStream()
        PortableArchive.write(export.bundle, out, export.imageFiles)
        return out.toByteArray()
    }
}

/** 导出数据：bundle + 待流式写入 ZIP 的本地图片文件。 */
data class ArchiveExport(
    val bundle: PortableBundle,
    val imageFiles: Map<String, File>,
)

package io.github.citynanflower.deepseekchat.archive

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Portable v3 ZIP 编解码（与官方 chat-demo 的条目顺序/字段保持一致）。
 *
 * 结构：
 *   manifest.json
 *   chat_sessions/{id}.json
 *   chat_session_index.json
 *   chat_sessions/{id}_files/{file_id}_{file_name}
 *
 * 写：STORE（不压缩）+ ZIP32，和官方导出一致；不写额外条目；
 * 读：支持官方顺序、会话/图片交错、index 在末尾、user.json 跳过；拒绝路径穿越。
 */
object PortableArchive {
    const val MANIFEST_PATH = "manifest.json"
    const val INDEX_PATH = "chat_session_index.json"
    private const val SESSIONS_DIR = "chat_sessions/"
    private const val FILES_SUFFIX = "_files/"

    class ArchiveException(message: String) : Exception(message)

    fun write(bundle: PortableBundle, output: OutputStream) {
        ZipOutputStream(output).use { zip ->
            zip.setMethod(ZipOutputStream.STORED)
            put(zip, MANIFEST_PATH, portableJson.encodeToString(PortableManifest()).encodeToByteArray())
            for (session in bundle.sessions) {
                put(zip, "$SESSIONS_DIR${session.id}.json", session.toJson().toString().encodeToByteArray())
            }
            put(
                zip,
                INDEX_PATH,
                portableJson.encodeToString(bundle.index).encodeToByteArray(),
            )
            for ((path, bytes) in bundle.images) {
                put(zip, path, bytes)
            }
        }
    }

    fun read(input: InputStream): PortableBundle {
        val sessions = LinkedHashMap<String, PortableSession>()
        val images = LinkedHashMap<String, ByteArray>()
        var index = emptyList<PortableIndexEntry>()
        var manifestSeen = false
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.replace('\\', '/')
                if (name.startsWith("/") || name.contains("..")) {
                    throw ArchiveException("归档路径不合法：$name")
                }
                when {
                    name == MANIFEST_PATH -> {
                        val root = parseObject(zip.readBytes(), "manifest.json")
                        val version = root["export_format_version"]?.jsonPrimitive?.int
                            ?: throw ArchiveException("manifest 缺少 export_format_version")
                        if (version != PORTABLE_FORMAT_VERSION && version != LEGACY_FORMAT_VERSION_V4) {
                            throw ArchiveException("归档格式版本无效：$version")
                        }
                        manifestSeen = true
                    }
                    name == INDEX_PATH -> {
                        val array = kotlinx.serialization.json.Json.parseToJsonElement(
                            zip.readBytes().decodeToString()
                        ) as? kotlinx.serialization.json.JsonArray
                            ?: throw ArchiveException("会话索引格式无效")
                        index = array.map { element ->
                            portableJson.decodeFromJsonElement(
                                PortableIndexEntry.serializer(),
                                element,
                            )
                        }
                    }
                    name.startsWith(SESSIONS_DIR) && name.endsWith(".json") -> {
                        val id = name.removePrefix(SESSIONS_DIR).removeSuffix(".json")
                        if (id.isBlank() || id.contains('/')) {
                            throw ArchiveException("会话 ID 不合法：$id")
                        }
                        sessions[id] = parseSession(zip.readBytes(), id)
                    }
                    name.startsWith(SESSIONS_DIR) && name.contains(FILES_SUFFIX) -> {
                        images[name] = zip.readBytes()
                    }
                    name == "user.json" -> Unit // 官方账号信息，忽略
                    else -> Unit // 未知条目忽略（官方/未来扩展）
                }
                zip.closeEntry()
            }
        }
        if (!manifestSeen) {
            throw ArchiveException("归档缺少 manifest.json")
        }
        val ordered = sessions.values.toList()
        return PortableBundle(
            sessions = ordered,
            index = index.ifEmpty {
                ordered.map { session ->
                    PortableIndexEntry(
                        id = session.id,
                        title = session.title,
                        pinned = session.pinned,
                        message_count = session.messages.size,
                        inserted_at = session.inserted_at,
                        updated_at = session.updated_at,
                    )
                }
            },
            images = images,
        )
    }

    private fun parseSession(bytes: ByteArray, expectedId: String): PortableSession {
        val root = parseObject(bytes, "chat_sessions/$expectedId.json")
        val id = root["id"]?.jsonPrimitive?.contentOrNull
            ?: throw ArchiveException("会话缺少 id")
        if (id != expectedId) {
            throw ArchiveException("会话文件名与 id 不一致：$expectedId != $id")
        }
        val title = root["title"]?.let { element ->
            if (element is kotlinx.serialization.json.JsonNull) null else element.jsonPrimitive.contentOrNull
        }
        val pinned = root["pinned"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false
        val current = root["current_message_id"]?.jsonPrimitive?.int
            ?: throw ArchiveException("会话缺少 current_message_id")
        val inserted = root["inserted_at"]?.jsonPrimitive?.contentOrNull
            ?: throw ArchiveException("会话缺少 inserted_at")
        val updated = root["updated_at"]?.jsonPrimitive?.contentOrNull
            ?: throw ArchiveException("会话缺少 updated_at")
        val messagesElement = root["messages"] as? kotlinx.serialization.json.JsonArray
            ?: throw ArchiveException("会话缺少 messages")
        val messages = messagesElement.map { element ->
            val item = element.jsonObject
            PortableMessage(
                id = item["id"]?.jsonPrimitive?.int ?: throw ArchiveException("消息缺少 id"),
                parent_id = item["parent_id"]?.let {
                    if (it is kotlinx.serialization.json.JsonNull) null else it.jsonPrimitive.int
                },
                role = item["role"]?.jsonPrimitive?.contentOrNull
                    ?: throw ArchiveException("消息缺少 role"),
                status = item["status"]?.jsonPrimitive?.contentOrNull ?: "FINISHED",
                thinking_enabled = item["thinking_enabled"]?.jsonPrimitive?.contentOrNull
                    ?.toBooleanStrictOrNull() ?: false,
                search_enabled = item["search_enabled"]?.jsonPrimitive?.contentOrNull
                    ?.toBooleanStrictOrNull() ?: false,
                accumulated_token_usage = item["accumulated_token_usage"]?.jsonPrimitive?.int ?: 0,
                inserted_at = item["inserted_at"]?.jsonPrimitive?.contentOrNull
                    ?: throw ArchiveException("消息缺少 inserted_at"),
                fragments = (item["fragments"] as? kotlinx.serialization.json.JsonArray)
                    ?.mapNotNull { it as? JsonObject } ?: emptyList(),
            )
        }
        val extension = root[EXTENSION_KEY]?.let { element ->
            runCatching {
                portableJson.decodeFromJsonElement(
                    PortableExtension.serializer(),
                    element,
                )
            }.getOrNull()
        } ?: extensionFromLegacy(root)
        return PortableSession(
            id = id,
            title = title,
            pinned = pinned || extension?.pinned == true,
            current_message_id = current,
            inserted_at = inserted,
            updated_at = updated,
            messages = messages,
            extension = extension,
        )
    }

    /** 旧 v4：扩展字段写在会话顶层；只有存在合法字段时才生成扩展对象。 */
    private fun extensionFromLegacy(root: JsonObject): PortableExtension? {
        val mode = root["mode_id"]?.jsonPrimitive?.contentOrNull
        val createModel = root["create_model"]?.jsonPrimitive?.contentOrNull
        val presetName = root["preset_name"]?.jsonPrimitive?.contentOrNull
        val presetSystem = root["preset_system"]?.jsonPrimitive?.contentOrNull
        val genre = root["genre_id"]?.jsonPrimitive?.contentOrNull
        val temperature = root["temperature"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
        val memory = root["memory"]?.jsonPrimitive?.contentOrNull
        val preset =
            if (!presetName.isNullOrBlank() && !presetSystem.isNullOrBlank()) {
                PortablePreset(name = presetName, system = presetSystem)
            } else {
                null
            }
        if (
            mode == null && createModel == null && preset == null && genre == null &&
            temperature == null && memory.isNullOrBlank()
        ) {
            return null
        }
        return PortableExtension(
            mode_id = mode,
            create_model = createModel,
            preset = preset,
            genre_id = genre,
            temperature = temperature,
            memory = memory,
        )
    }

    private fun parseObject(bytes: ByteArray, name: String): JsonObject = runCatching {
        kotlinx.serialization.json.Json.parseToJsonElement(bytes.decodeToString()).jsonObject
    }.getOrElse { throw ArchiveException("无法解析 $name") }

    private fun put(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        val entry = ZipEntry(name)
        entry.size = bytes.size.toLong()
        entry.compressedSize = bytes.size.toLong()
        val crc = java.util.zip.CRC32()
        crc.update(bytes)
        entry.crc = crc.value
        zip.putNextEntry(entry)
        zip.write(bytes)
        zip.closeEntry()
    }
}

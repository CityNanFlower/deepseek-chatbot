package io.github.citynanflower.deepseekchat.archive

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Portable v3 归档模型。
 *
 * 这是 Web / Android / 官方 chat-demo 的唯一交换契约：
 * - manifest 固定 export_format_version = 3；
 * - 官方字段按官方 schema 原样；
 * - 我们的模式/预设/记忆/置顶等扩展只放在 x_deepseek_chatbot 对象里，官方导入器会忽略。
 */
const val PORTABLE_FORMAT_VERSION = 3
const val LEGACY_FORMAT_VERSION_V4 = 4
const val EXTENSION_KEY = "x_deepseek_chatbot"

@Serializable
data class PortableManifest(val export_format_version: Int = PORTABLE_FORMAT_VERSION)

@Serializable
data class PortableExtension(
    val version: Int = 1,
    val mode_id: String? = null,
    val create_model: String? = null,
    val preset: PortablePreset? = null,
    val genre_id: String? = null,
    val temperature: Double? = null,
    val memory: String? = null,
    val pinned: Boolean? = null,
)

@Serializable
data class PortablePreset(
    val id: String? = null,
    val name: String,
    val system: String,
)

@Serializable
data class PortableMessage(
    val id: Int,
    val parent_id: Int? = null,
    val role: String,
    val status: String,
    val thinking_enabled: Boolean = false,
    val search_enabled: Boolean = false,
    val accumulated_token_usage: Int = 0,
    val inserted_at: String,
    val fragments: List<JsonObject> = emptyList(),
)

@Serializable
data class PortableSession(
    val id: String,
    val title: String? = null,
    val pinned: Boolean = false,
    val current_message_id: Int,
    val inserted_at: String,
    val updated_at: String,
    val messages: List<PortableMessage> = emptyList(),
    @SerialName(EXTENSION_KEY)
    val extension: PortableExtension? = null,
)

@Serializable
data class PortableIndexEntry(
    val id: String,
    val title: String? = null,
    val pinned: Boolean = false,
    val message_count: Int,
    val inserted_at: String,
    val updated_at: String,
)

data class PortableBundle(
    val sessions: List<PortableSession>,
    val index: List<PortableIndexEntry>,
    /** ZIP 条目名 → 图片字节；条目名与 FILE 片段的 export_path 对应 */
    val images: Map<String, ByteArray>,
    val imageNames: List<String> = emptyList(),
)

val portableJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

private val isoFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

fun nowIso(): String = isoFormatter.format(Instant.now())

fun isoFromEpochMillis(millis: Long): String = isoFormatter.format(Instant.ofEpochMilli(millis))

fun epochMillisFromIso(value: String): Long = Instant.parse(value).toEpochMilli()

/** 当前分支：从 current_message_id 沿 parent_id 回溯，再反转。 */
fun PortableSession.visibleMessages(): List<PortableMessage> {
    val byId = messages.associateBy { it.id }
    val result = ArrayList<PortableMessage>()
    var current = byId[current_message_id]
    var guard = 0
    while (current != null && guard++ <= messages.size) {
        result.add(current)
        current = current.parent_id?.let(byId::get)
    }
    result.reverse()
    return result
}

/** 官方片段的可展示正文（RESPONSE / TEMPLATE_RESPONSE）。 */
fun PortableMessage.responseText(): String =
    fragments.filter { it.string("type") == "RESPONSE" }
        .joinToString("") { it.string("content") ?: "" }

fun PortableMessage.templateText(): String =
    fragments.filter { it.string("type") == "TEMPLATE_RESPONSE" }
        .joinToString("") { it.string("content") ?: "" }

fun PortableMessage.thinkingText(): String =
    fragments.filter { it.string("type") == "THINK" }
        .joinToString("") { it.string("content") ?: "" }

fun PortableMessage.requestText(): String =
    fragments.filter { it.string("type") == "REQUEST" }
        .joinToString("") { it.string("content") ?: "" }

fun PortableMessage.displayText(): String =
    if (role == "USER") requestText() else responseText().ifBlank { templateText() }

fun JsonObject.string(name: String): String? = (get(name) as? JsonPrimitive)?.contentOrNull

fun JsonObject.int(name: String): Int? = (get(name) as? JsonPrimitive)?.intOrNull

fun JsonObject.long(name: String): Long? = (get(name) as? JsonPrimitive)?.long

fun JsonObject.bool(name: String): Boolean? = (get(name) as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull()

fun JsonObject.array(name: String): List<JsonElement> = (get(name) as? JsonArray)?.toList() ?: emptyList()

fun requestFragment(text: String): JsonObject = buildJsonObject {
    put("type", "REQUEST")
    put("content", text)
}

fun responseFragment(text: String): JsonObject = buildJsonObject {
    put("type", "RESPONSE")
    put("content", text)
}

fun templateFragment(text: String): JsonObject = buildJsonObject {
    put("type", "TEMPLATE_RESPONSE")
    put("content", text)
}

fun thinkFragment(content: String, elapsedSeconds: Double? = null): JsonObject = buildJsonObject {
    put("type", "THINK")
    put("content", content)
    put("elapsed_secs", elapsedSeconds?.let(::JsonPrimitive) ?: JsonNull)
}

fun fileFragment(
    id: String,
    name: String,
    size: Long,
    exportPath: String?,
    isImage: Boolean,
    mimeType: String? = null,
): JsonObject = buildJsonObject {
    put("type", "FILE")
    put(
        "files",
        JsonArray(
            listOf(
                buildJsonObject {
                    put("id", id)
                    put("file_name", name)
                    put("file_size", size)
                    put("token_usage", JsonNull)
                    put("inserted_at", nowIso())
                    put("export_path", exportPath?.let(::JsonPrimitive) ?: JsonNull)
                    put("is_image", isImage)
                    put("width", JsonNull)
                    put("height", JsonNull)
                    if (mimeType != null) put("mime_type", mimeType)
                }
            )
        )
    )
}

/** 生成官方会话 JSON；扩展为空时不写该字段。 */
fun PortableSession.toJson(): JsonObject = buildJsonObject {
    put("id", id)
    put("title", title?.let(::JsonPrimitive) ?: JsonNull)
    put("pinned", pinned)
    put("current_message_id", current_message_id)
    put("inserted_at", inserted_at)
    put("updated_at", updated_at)
    put(
        "messages",
        JsonArray(
            messages.map { message ->
                buildJsonObject {
                    put("id", message.id)
                    put("parent_id", message.parent_id?.let(::JsonPrimitive) ?: JsonNull)
                    put("role", message.role)
                    put("status", message.status)
                    put("thinking_enabled", message.thinking_enabled)
                    put("search_enabled", message.search_enabled)
                    put("accumulated_token_usage", message.accumulated_token_usage)
                    put("inserted_at", message.inserted_at)
                    put("fragments", JsonArray(message.fragments))
                }
            }
        )
    )
    extension?.let { ext ->
        put(
            EXTENSION_KEY,
            buildJsonObject {
                put("version", ext.version)
                ext.mode_id?.let { put("mode_id", it) }
                ext.create_model?.let { put("create_model", it) }
                ext.preset?.let { preset ->
                    put(
                        "preset",
                        buildJsonObject {
                            preset.id?.let { put("id", it) }
                            put("name", preset.name)
                            put("system", preset.system)
                        }
                    )
                }
                ext.genre_id?.let { put("genre_id", it) }
                ext.temperature?.let { put("temperature", it) }
                ext.memory?.let { put("memory", it) }
                ext.pinned?.let { put("pinned", it) }
            }
        )
    }
}

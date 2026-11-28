package io.github.citynanflower.deepseekchat.local

import io.github.citynanflower.deepseekchat.archive.EXTENSION_KEY
import io.github.citynanflower.deepseekchat.archive.PortableExtension
import io.github.citynanflower.deepseekchat.archive.PortableMessage
import io.github.citynanflower.deepseekchat.archive.PortablePreset
import io.github.citynanflower.deepseekchat.archive.PortableSession
import io.github.citynanflower.deepseekchat.archive.nowIso
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/**
 * 应用内会话模型（比 Portable v3 更完整）。
 *
 * - Portable v3 是跨端交换契约，只保存官方字段 + 扩展；
 * - 应用内为了分支、引用、工具块签名、附件 serverId 等信息，需要更完整的结构；
 * - 本地存储写 LocalSession JSON；导入/导出时才转 Portable v3。
 */
@Serializable
data class LocalSession(
    val id: String,
    val title: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean = false,
    val messages: List<LocalMessage> = emptyList(),
    /** 当前分支的根消息；空会话为 null。 */
    val rootMessageId: String? = null,
    val modeId: String = "chat",
    val createModel: String? = null,
    val preset: LocalPreset? = null,
    val genreId: String? = null,
    val temperature: Double? = null,
    val memory: String? = null,
    /** 整理记忆（手动/自动）的摘要请求用量：计入会话累计消耗，不进「本轮用量」，不进归档 */
    val memorySummaryUsage: LocalUsage? = null,
    /** 最近一次整理记忆的时间（仅本机，用于冷却展示；不进归档） */
    val memoryUpdatedAt: Long? = null,
    /** 最近一次整理时的对话轮数（配合 8 轮间隔）；容忍旧数据的 null，解析失败会丢整个会话 */
    val memoryUpdatedRounds: Int? = null,
    /** 记忆整理事件记录（最近 20 条，仅本机，不进归档） */
    val memoryEvents: List<MemoryEvent> = emptyList(),
)

/** 一次记忆整理事件（仅本机统计：何时、为何、覆盖多少轮、记忆多长） */
@Serializable
data class MemoryEvent(
    val at: Long,
    /** auto / manual */
    val source: String,
    /** 本次整理覆盖的轮次数 */
    val rounds: Int,
    /** 整理后的记忆字数 */
    val chars: Int,
)

@Serializable
data class LocalPreset(
    val id: String? = null,
    val name: String,
    val system: String,
)

@Serializable
data class LocalMessage(
    val id: String,
    val parentId: String? = null,
    /** user / assistant */
    val role: String,
    val createdAt: Long,
    /** 当前选中的下一条消息；切版本时保留每条分支自己的选择。 */
    val selectedChildId: String? = null,
    // user
    val content: String = "",
    val files: List<LocalFile> = emptyList(),
    // assistant
    val model: String? = null,
    val thinking: Boolean = false,
    val search: Boolean = false,
    val latestReminder: String? = null,
    val prefix: Boolean = true,
    /** pending / streaming / done / stopped / error */
    val status: String = "done",
    /** text / thinking / server_tool_use / web_search_tool_result / web_fetch_tool_result */
    val blocks: List<JsonObject> = emptyList(),
    val stopReason: String? = null,
    val usage: LocalUsage? = null,
    val error: LocalError? = null,
    /** 本轮流式请求开始时间（毫秒）；用于会话平均 tok/s，不进入导出。 */
    val startedAt: Long? = null,
    /** 本轮结束时间（毫秒）；生成中为 null，结束后写入。 */
    val finishedAt: Long? = null,
    /** 纯生成耗时毫秒（首个输出增量→流结束，扣除服务端工具往返等待）；旧数据为 null 时回退 finishedAt-startedAt。 */
    val netGenMillis: Long? = null,
)

@Serializable
data class LocalFile(
    val id: String,
    /** Files API 返回的 file_id；导入或未上传时为 null。 */
    val serverId: String? = null,
    val name: String,
    val size: Long,
    val isImage: Boolean,
    val mimeType: String = "",
    /** 应用私有目录内的文件名（附件原件）。 */
    val localPath: String? = null,
)

@Serializable
data class LocalUsage(
    val inputTokens: Int = 0,
    val cacheCreationInputTokens: Int = 0,
    val cacheReadInputTokens: Int = 0,
    val outputTokens: Int = 0,
    /** 服务端搜索工具用量（usage.server_tool_use.web_search_requests），仅 pro 标准搜索有值。 */
    val webSearchRequests: Int = 0,
) {
    val inputTotal: Int get() = inputTokens + cacheCreationInputTokens + cacheReadInputTokens
    val total: Int get() = inputTotal + outputTokens
    val cacheHitPercent: Int get() = if (inputTotal > 0) cacheReadInputTokens * 100 / inputTotal else 0
}

@Serializable
data class LocalError(
    /** http / stream / network / interrupted / protocol / upload */
    val kind: String,
    val message: String,
    val status: Int? = null,
    val retryable: Boolean = true,
)

val localJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

// ---------------------------------------------------------------------------
// 分支遍历
// ---------------------------------------------------------------------------

fun LocalSession.childrenByParent(): Map<String?, List<LocalMessage>> =
    messages.groupBy { it.parentId }

/** 当前分支：从 root 沿 selectedChildId 向下，直到没有选中子消息。 */
fun LocalSession.visibleMessages(): List<LocalMessage> {
    if (messages.isEmpty()) return emptyList()
    val byId = messages.associateBy { it.id }
    val root = rootMessageId?.let(byId::get)
        ?: messages.firstOrNull { it.parentId == null }
        ?: return emptyList()
    // 分组按需构建一次：原实现每步循环里调 childrenByParent()（全量 groupBy），长会话 O(n²)
    var byParent: Map<String?, List<LocalMessage>>? = null
    val result = ArrayList<LocalMessage>()
    var current: LocalMessage? = root
    var guard = 0
    while (current != null && guard++ <= messages.size) {
        result.add(current)
        val next = current.selectedChildId?.let(byId::get)
            ?: (byParent ?: childrenByParent().also { byParent = it })[current.id]?.maxByOrNull { numericOrder(it) }
        current = next
    }
    return result
}

fun LocalSession.currentMessage(): LocalMessage? = visibleMessages().lastOrNull()

/** 消息版本的兄弟列表（同父同角色），用于「上一个/下一个版本」。 */
fun LocalSession.siblingVersions(message: LocalMessage): List<LocalMessage> =
    childrenByParent()[message.parentId].orEmpty().filter { it.role == message.role }

private fun numericOrder(message: LocalMessage): Long =
    message.id.toLongOrNull() ?: message.createdAt

/** 以指定消息为当前停留点，重建 root 与 selectedChildId 链。 */
fun LocalSession.withCurrent(messageId: String?): LocalSession {
    if (messageId == null) return copy(rootMessageId = null)
    val byId = messages.associateBy { it.id }
    val target = byId[messageId] ?: return this
    val path = ArrayList<LocalMessage>()
    var current: LocalMessage? = target
    var guard = 0
    while (current != null && guard++ <= messages.size) {
        path.add(current)
        current = current.parentId?.let(byId::get)
    }
    path.reverse()
    val root = path.firstOrNull() ?: return this
    val selected = path.zipWithNext().associate { (parent, child) -> parent.id to child.id }
    val updated = messages.map { message ->
        when {
            message.id == target.id -> message.copy(selectedChildId = null)
            selected.containsKey(message.id) -> message.copy(selectedChildId = selected[message.id])
            else -> message
        }
    }
    return copy(messages = updated, rootMessageId = root.id)
}

// ---------------------------------------------------------------------------
// Local -> Portable v3
// ---------------------------------------------------------------------------

fun LocalSession.toPortable(
    /** 导出时重写图片 export_path（返回 null 表示该文件没有本地原件，不写路径）。 */
    imageExportPath: ((LocalFile) -> String?)? = null,
): PortableSession {
    val (ordered, ids) = numberMessages(messages)
    val firstReply = HashMap<String, LocalMessage>()
    for (message in ordered) {
        if (message.role == "assistant" && message.parentId != null && !firstReply.containsKey(message.parentId)) {
            firstReply[message.parentId] = message
        }
    }
    val portableMessages = ordered.map { message ->
        val reply = if (message.role == "assistant") message else firstReply[message.id]
        PortableMessage(
            id = ids.getValue(message.id),
            parent_id = message.parentId?.let(ids::get),
            role = if (message.role == "user") "USER" else "ASSISTANT",
            status = if (message.role == "user") "FINISHED" else portableStatus(message),
            thinking_enabled = reply?.thinking ?: false,
            search_enabled = reply?.search ?: false,
            accumulated_token_usage = if (message.role == "user") 0 else (message.usage?.total ?: 0),
            inserted_at = isoFromMillis(message.createdAt),
            fragments = if (message.role == "user") userFragments(message, imageExportPath) else assistantFragments(message),
        )
    }
    val current = visibleMessages().lastOrNull()
    val extension = PortableExtension(
        mode_id = modeId.takeIf { it != "chat" },
        create_model = createModel.takeIf { modeId == "create" },
        preset = preset?.let { PortablePreset(id = it.id, name = it.name, system = it.system) }
            ?.takeIf { modeId == "create" },
        genre_id = genreId.takeIf { modeId == "create" },
        temperature = temperature.takeIf { modeId == "create" },
        memory = memory?.takeIf { it.isNotBlank() },
        pinned = true.takeIf { pinned },
    )
    val hasExtension = extension.mode_id != null || extension.create_model != null ||
        extension.preset != null || extension.genre_id != null ||
        extension.temperature != null || extension.memory != null || extension.pinned != null
    return PortableSession(
        id = id,
        title = title.takeIf { it.isNotBlank() },
        pinned = false,
        current_message_id = current?.let { ids[it.id] } ?: 0,
        inserted_at = isoFromMillis(createdAt),
        updated_at = isoFromMillis(updatedAt),
        messages = portableMessages,
        extension = extension.takeIf { hasExtension },
    )
}

private fun numberMessages(messages: List<LocalMessage>): Pair<List<LocalMessage>, Map<String, Int>> {
    val byId = messages.associateBy { it.id }
    val ids = LinkedHashMap<String, Int>()
    val ordered = ArrayList<LocalMessage>()
    fun visit(message: LocalMessage, depth: Int) {
        if (ids.containsKey(message.id) || depth > messages.size) return
        message.parentId?.let { parentId ->
            byId[parentId]?.let { visit(it, depth + 1) }
        }
        ids[message.id] = ordered.size + 1
        ordered.add(message)
    }
    messages.forEach { visit(it, 0) }
    return ordered to ids
}

private fun portableStatus(message: LocalMessage): String = when {
    message.stopReason == "refusal" -> "CONTENT_FILTER"
    message.status == "done" && message.stopReason == "max_tokens" -> "INCOMPLETE"
    message.status == "done" -> "FINISHED"
    message.status == "stopped" -> "INCOMPLETE"
    message.status == "error" -> "FAILED"
    else -> "WIP"
}

private fun userFragments(
    message: LocalMessage,
    imageExportPath: ((LocalFile) -> String?)? = null,
): List<JsonObject> = buildList {
    if (message.files.isNotEmpty()) {
        add(
            buildJsonObject {
                put("type", "FILE")
                put(
                    "files",
                    buildJsonArray {
                        message.files.forEach { file ->
                            add(
                                buildJsonObject {
                                    put("id", file.id)
                                    put("file_name", file.name)
                                    put("file_size", file.size)
                                    put("token_usage", JsonNull)
                                    put("inserted_at", isoFromMillis(message.createdAt))
                                    put("export_path", (imageExportPath?.invoke(file) ?: file.localPath)?.let(::JsonPrimitive) ?: JsonNull)
                                    put("is_image", file.isImage)
                                    put("width", JsonNull)
                                    put("height", JsonNull)
                                }
                            )
                        }
                    }
                )
            }
        )
    }
    add(
        buildJsonObject {
            put("type", "REQUEST")
            put("content", message.content)
        }
    )
}

private fun assistantFragments(message: LocalMessage): List<JsonObject> {
    val results = message.blocks
        .filter { it.str("type") == "web_search_tool_result" || it.str("type") == "web_fetch_tool_result" }
        .associateBy { it.str("tool_use_id") }
    val usedWeb = message.blocks.any { it.str("type") == "server_tool_use" }
    val fragments = ArrayList<JsonObject>()
    var responseType: String? = null
    var responseContent: StringBuilder? = null

    fun flushResponse() {
        val text = responseContent?.toString().orEmpty()
        if (responseType != null && text.isNotEmpty()) {
            fragments.add(
                buildJsonObject {
                    put("type", responseType!!)
                    put("content", text)
                }
            )
        }
        responseType = null
        responseContent = null
    }

    for (block in message.blocks) {
        when (block.str("type")) {
            "text" -> {
                val template = block.bool("isTemplate") == true
                val type = if (template) "TEMPLATE_RESPONSE" else "RESPONSE"
                if (responseType != type) {
                    flushResponse()
                    responseType = type
                    responseContent = StringBuilder()
                }
                var text = block.str("text").orEmpty()
                if (usedWeb) text = CITATION_PATTERN.replace(text, "")
                responseContent?.append(text)
            }
            "thinking" -> {
                val thinking = block.str("thinking").orEmpty()
                if (thinking.isNotBlank()) {
                    flushResponse()
                    fragments.add(
                        buildJsonObject {
                            put("type", "THINK")
                            put("content", thinking)
                            val elapsed = block.dbl("elapsedSeconds")
                                ?: run {
                                    val start = block.long("startedAt")
                                    val end = block.long("endedAt")
                                    if (start != null && end != null) (end - start) / 1000.0 else null
                                }
                            put("elapsed_secs", elapsed?.let(::JsonPrimitive) ?: JsonNull)
                        }
                    )
                }
            }
            "server_tool_use" -> {
                flushResponse()
                fragments.addAll(toolFragments(block, results[block.str("id")]))
            }
        }
    }
    flushResponse()
    return fragments
}

private fun toolFragments(tool: JsonObject, result: JsonObject?): List<JsonObject> {
    val input = tool["input"] as? JsonObject ?: return emptyList()
    val action = input.str("action") ?: return emptyList()
    return when (action) {
        "search" -> {
            val queries = (input["queries"] as? JsonArray)?.mapNotNull { it.stringOrNull() }.orEmpty()
            val items = (result?.get("content") as? JsonArray).orEmpty()
            val failed = items.any { it.objectOrNull()?.str("type") == "web_search_tool_result_error" }
            listOf(
                buildJsonObject {
                    put("type", "TOOL_SEARCH")
                    put("queries", buildJsonArray { queries.forEach { add(JsonPrimitive(it)) } })
                    put(
                        "status",
                        when {
                            result == null -> "WIP"
                            failed -> "FAILED"
                            else -> "FINISHED"
                        }
                    )
                    put(
                        "results",
                        buildJsonArray {
                            items.forEach { item ->
                                val obj = item.objectOrNull() ?: return@forEach
                                if (obj.str("type") != "web_search_result") return@forEach
                                add(
                                    buildJsonObject {
                                        put("url", obj.str("url") ?: "")
                                        put("title", obj.str("title") ?: "")
                                        put("snippet", obj.str("snippet")?.let(::JsonPrimitive) ?: JsonNull)
                                        put("published_at", obj.str("page_age")?.let(::JsonPrimitive) ?: JsonNull)
                                        put("site_name", obj.str("site_name")?.let(::JsonPrimitive) ?: JsonNull)
                                        put("site_icon", obj.str("site_icon")?.let(::JsonPrimitive) ?: JsonNull)
                                    }
                                )
                            }
                        }
                    )
                }
            )
        }
        "read_link" -> {
            val signature = result?.str("signature")?.trim().orEmpty()
            if (signature.isEmpty()) return emptyList()
            val content = result?.get("content") as? JsonObject
            val url = content?.str("url")?.takeIf { it.isNotBlank() }
                ?: input.str("url").orEmpty()
            val title = (content?.get("content") as? JsonObject)?.str("title")
            listOf(
                buildJsonObject {
                    put("type", "READ_LINK")
                    put(
                        "results",
                        buildJsonArray {
                            add(
                                buildJsonObject {
                                    if (url.isNotBlank()) put("url", url)
                                    put("title", title?.let(::JsonPrimitive) ?: JsonNull)
                                    put("signature", signature)
                                }
                            )
                        }
                    )
                }
            )
        }
        "find_in_page" -> {
            val content = result?.get("content") as? JsonObject
            listOf(
                buildJsonObject {
                    put(
                        "type",
                        "TOOL_FIND"
                    )
                    put(
                        "status",
                        when {
                            result == null -> "WIP"
                            content?.str("type") == "web_fetch_result" -> "FINISHED"
                            else -> "FAILED"
                        }
                    )
                    put("pattern", input.str("pattern") ?: "")
                }
            )
        }
        else -> {
            val content = result?.get("content") as? JsonObject
            val page = content?.takeIf { it.str("type") == "web_fetch_result" }
            listOf(
                buildJsonObject {
                    put("type", "TOOL_OPEN")
                    put(
                        "status",
                        when {
                            result == null -> "WIP"
                            page != null -> "FINISHED"
                            else -> "FAILED"
                        }
                    )
                    put("url", input.str("url")?.let(::JsonPrimitive) ?: page?.str("url")?.let(::JsonPrimitive) ?: JsonNull)
                    put("title", page?.get("content")?.objectOrNull()?.str("title")?.let(::JsonPrimitive) ?: JsonNull)
                    put("snippet", page?.let { JsonPrimitive("") } ?: JsonNull)
                    put("site_name", JsonNull)
                    put("published_at", page?.str("published_at")?.let(::JsonPrimitive) ?: JsonNull)
                }
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Portable v3 -> Local
// ---------------------------------------------------------------------------

fun PortableSession.toLocal(): LocalSession {
    val sorted = messages.sortedBy { it.id }
    val byId = LinkedHashMap<Int, LocalMessage>()
    for (message in sorted) {
        val parent = message.parent_id?.let(byId::get)
        val id = message.id.toString()
        val local = if (message.role == "USER") {
            LocalMessage(
                id = id,
                parentId = parent?.id,
                role = "user",
                createdAt = parseIsoMillis(message.inserted_at),
                content = message.fragments
                    .filter { it.str("type") == "REQUEST" }
                    .joinToString("") { it.str("content").orEmpty() },
                files = message.fragments
                    .filter { it.str("type") == "FILE" }
                    .flatMap { fragment ->
                        (fragment["files"] as? JsonArray).orEmpty().mapNotNull { entry ->
                            val obj = entry.objectOrNull() ?: return@mapNotNull null
                            LocalFile(
                                id = obj.str("id") ?: return@mapNotNull null,
                                serverId = null,
                                name = obj.str("file_name") ?: "",
                                size = obj.long("file_size") ?: 0,
                                isImage = obj.bool("is_image") == true,
                                mimeType = "",
                                localPath = obj.str("export_path"),
                            )
                        }
                    },
            )
        } else {
            val refused = message.status == "CONTENT_FILTER"
            var blocks = fragmentsToBlocks(message.fragments, message.id.toString())
            if (refused) {
                blocks = blocks.filter { block ->
                    block.str("type") != "thinking" &&
                        (block.str("type") != "text" || block.bool("isTemplate") == true)
                }
            }
            LocalMessage(
                id = id,
                parentId = parent?.id,
                role = "assistant",
                createdAt = parseIsoMillis(message.inserted_at),
                thinking = message.thinking_enabled,
                search = message.search_enabled,
                prefix = false,
                status = when (message.status) {
                    "FINISHED", "CONTENT_FILTER" -> "done"
                    "INCOMPLETE" -> "stopped"
                    "FAILED", "CONTEXT_LENGTH_EXCEEDED", "TIMEOUT" -> "error"
                    else -> "stopped"
                },
                blocks = blocks,
                stopReason = if (refused) "refusal" else null,
                // 官方归档只有累计总量，无法还原输入/缓存/输出拆分；留空避免误导。
                usage = null,
            )
        }
        byId[message.id] = local
    }

    val raw = sorted.mapNotNull { byId[it.id] }
    val children = raw.groupBy { it.parentId }
    val currentId = messages.firstOrNull { it.id == current_message_id }?.id?.toString()

    // 当前消息 -> 根 的路径；用于还原 current_message_id 指定的分支。
    val currentPath = LinkedHashSet<String>()
    var cursor = raw.firstOrNull { it.id == currentId }
    var guard = 0
    while (cursor != null && guard++ <= raw.size) {
        currentPath.add(cursor.id)
        cursor = cursor.parentId?.let { parentId -> raw.firstOrNull { it.id == parentId } }
    }

    // 默认选中 id 最大的子消息；当前分支路径稍后覆盖。
    val repaired = raw.map { message ->
        val selected = if (message.id == currentId) {
            null
        } else {
            children[message.id].orEmpty().maxByOrNull { it.createdAt }?.id
        }
        message.copy(selectedChildId = selected)
    }
    val selectedByParent = HashMap<String, String>()
    currentPath.forEach { id ->
        val child = repaired.firstOrNull { it.id == id } ?: return@forEach
        child.parentId?.let { selectedByParent[it] = id }
    }
    val normalized = repaired.map { message ->
        selectedByParent[message.id]?.let { message.copy(selectedChildId = it) } ?: message
    }

    val root = if (currentId != null) {
        var node = normalized.firstOrNull { it.id == currentId }
        var hops = 0
        while (node != null && hops++ <= normalized.size) {
            val parentId = node.parentId ?: break
            node = normalized.firstOrNull { it.id == parentId }
        }
        node
    } else {
        normalized.firstOrNull { it.parentId == null }
    }

    return LocalSession(
        id = id,
        title = title.orEmpty(),
        createdAt = parseIsoMillis(inserted_at),
        updatedAt = parseIsoMillis(updated_at),
        pinned = pinned || extension?.pinned == true,
        messages = normalized,
        rootMessageId = root?.id,
        modeId = extension?.mode_id ?: "chat",
        createModel = extension?.create_model,
        preset = extension?.preset?.let { LocalPreset(it.id, it.name, it.system) },
        genreId = extension?.genre_id,
        temperature = extension?.temperature,
        memory = extension?.memory,
    )
}

private fun fragmentsToBlocks(fragments: List<JsonObject>, messageId: String): List<JsonObject> {
    val deep = fragments.any { it.str("type") == "TOOL_OPEN" || it.str("type") == "TOOL_FIND" }
    val searchKind = if (deep) "deep_search" else "search"
    val blocks = ArrayList<JsonObject>()
    fragments.forEachIndexed { index, fragment ->
        val id = "history-$messageId-$index"
        when (fragment.str("type")) {
            "RESPONSE" -> blocks.add(
                buildJsonObject {
                    put("type", "text")
                    put("text", fragment.str("content").orEmpty())
                }
            )
            "TEMPLATE_RESPONSE" -> blocks.add(
                buildJsonObject {
                    put("type", "text")
                    put("text", fragment.str("content").orEmpty())
                    put("isTemplate", true)
                }
            )
            "THINK" -> {
                val elapsed = fragment.dbl("elapsed_secs")
                blocks.add(
                    buildJsonObject {
                        put("type", "thinking")
                        put("thinking", fragment.str("content").orEmpty())
                        if (elapsed != null) put("elapsedSeconds", elapsed)
                    }
                )
            }
            "TOOL_SEARCH" -> {
                val queries = (fragment["queries"] as? JsonArray)?.mapNotNull { it.stringOrNull() }.orEmpty()
                blocks.add(
                    buildJsonObject {
                        put("type", "server_tool_use")
                        put("id", id)
                        put(
                            "name",
                            if (searchKind == "read_link") "deepseek_read_url" else "deepseek_web_search"
                        )
                        put(
                            "input",
                            buildJsonObject {
                                put("action", "search")
                                put("query", queries.firstOrNull() ?: "")
                                put("queries", buildJsonArray { queries.forEach { add(JsonPrimitive(it)) } })
                            }
                        )
                        put("kind", searchKind)
                        put("caller", buildJsonObject { put("type", "direct") })
                    }
                )
                val status = fragment.str("status") ?: "FINISHED"
                if (status != "WIP") {
                    blocks.add(
                        buildJsonObject {
                            put("type", "web_search_tool_result")
                            put("tool_use_id", id)
                            put("kind", searchKind)
                            put(
                                "content",
                                if (status == "FAILED") {
                                    buildJsonArray {
                                        add(
                                            buildJsonObject {
                                                put("type", "web_search_tool_result_error")
                                                put("error_code", "unavailable")
                                            }
                                        )
                                    }
                                } else {
                                    buildJsonArray {
                                        (fragment["results"] as? JsonArray).orEmpty().forEach { result ->
                                            val obj = result.objectOrNull() ?: return@forEach
                                            add(
                                                buildJsonObject {
                                                    put("type", "web_search_result")
                                                    put("url", obj.str("url") ?: "")
                                                    put("title", obj.str("title") ?: "")
                                                    put("snippet", obj.str("snippet")?.let(::JsonPrimitive) ?: JsonNull)
                                                    put("site_icon", obj.str("site_icon")?.let(::JsonPrimitive) ?: JsonNull)
                                                    put("site_name", obj.str("site_name")?.let(::JsonPrimitive) ?: JsonNull)
                                                    put("page_age", obj.str("published_at")?.let(::JsonPrimitive) ?: JsonNull)
                                                    put("encrypted_content", "")
                                                }
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    )
                }
            }
            "TOOL_OPEN" -> {
                val url = fragment.str("url") ?: return@forEachIndexed
                blocks.add(
                    buildJsonObject {
                        put("type", "server_tool_use")
                        put("id", id)
                        put("name", "deepseek_web_search")
                        put("input", buildJsonObject { put("action", "open_page"); put("url", url) })
                        put("kind", "deep_search")
                        put("caller", buildJsonObject { put("type", "direct") })
                    }
                )
                val status = fragment.str("status") ?: "FINISHED"
                if (status != "WIP") {
                    blocks.add(
                        buildJsonObject {
                            put("type", "web_fetch_tool_result")
                            put("tool_use_id", id)
                            put("kind", "deep_search")
                            put(
                                "content",
                                if (status == "FINISHED") {
                                    buildJsonObject {
                                        put("type", "web_fetch_result")
                                        put("url", url)
                                        put(
                                            "content",
                                            buildJsonObject {
                                                put("type", "document")
                                                put(
                                                    "source",
                                                    buildJsonObject {
                                                        put("type", "text")
                                                        put("media_type", "text/plain")
                                                        put("data", "")
                                                    }
                                                )
                                                put("title", fragment.str("title")?.let(::JsonPrimitive) ?: JsonNull)
                                            }
                                        )
                                        put("published_at", fragment.str("published_at")?.let(::JsonPrimitive) ?: JsonNull)
                                    }
                                } else {
                                    buildJsonObject {
                                        put("type", "web_fetch_tool_result_error")
                                        put("error_code", "unavailable")
                                    }
                                }
                            )
                        }
                    )
                }
            }
            "TOOL_FIND" -> {
                blocks.add(
                    buildJsonObject {
                        put("type", "server_tool_use")
                        put("id", id)
                        put("name", "deepseek_web_search")
                        put(
                            "input",
                            buildJsonObject {
                                put("action", "find_in_page")
                                put("url", "")
                                put("pattern", fragment.str("pattern") ?: "")
                            }
                        )
                        put("kind", "deep_search")
                        put("caller", buildJsonObject { put("type", "direct") })
                    }
                )
            }
            "READ_LINK" -> {
                (fragment["results"] as? JsonArray).orEmpty().forEachIndexed { resultIndex, result ->
                    val obj = result.objectOrNull() ?: return@forEachIndexed
                    val url = obj.str("url").orEmpty()
                    val signature = obj.str("signature").orEmpty()
                    if (url.isBlank() && signature.isBlank()) return@forEachIndexed
                    val toolId = "$id-$resultIndex"
                    blocks.add(
                        buildJsonObject {
                            put("type", "server_tool_use")
                            put("id", toolId)
                            put("name", "deepseek_read_url")
                            put(
                                "input",
                                buildJsonObject {
                                    put("action", "read_link")
                                    put("url", url)
                                }
                            )
                            put("kind", "read_link")
                            put("caller", buildJsonObject { put("type", "direct") })
                        }
                    )
                    blocks.add(
                        buildJsonObject {
                            put("type", "web_fetch_tool_result")
                            put("tool_use_id", toolId)
                            put("kind", "read_link")
                            put(
                                "content",
                                buildJsonObject {
                                    put("type", "web_fetch_result")
                                    put("url", url)
                                    put(
                                        "content",
                                        buildJsonObject {
                                            put("type", "document")
                                            put(
                                                "source",
                                                buildJsonObject {
                                                    put("type", "text")
                                                    put("media_type", "text/plain")
                                                    put("data", "")
                                                }
                                            )
                                            put("title", obj.str("title")?.let(::JsonPrimitive) ?: JsonNull)
                                        }
                                    )
                                    put("published_at", JsonNull)
                                }
                            )
                            put("signature", signature)
                        }
                    )
                }
            }
        }
    }
    return blocks
}

// ---------------------------------------------------------------------------
// JSON / 时间工具
// ---------------------------------------------------------------------------

fun JsonObject.str(name: String): String? = (get(name) as? JsonPrimitive)?.contentOrNull

fun JsonObject.long(name: String): Long? = (get(name) as? JsonPrimitive)?.contentOrNull?.toLongOrNull()

fun JsonObject.int(name: String): Int? = (get(name) as? JsonPrimitive)?.intOrNull

fun JsonObject.dbl(name: String): Double? = (get(name) as? JsonPrimitive)?.doubleOrNull

fun JsonObject.bool(name: String): Boolean? = (get(name) as? JsonPrimitive)?.booleanOrNull

fun JsonElement.objectOrNull(): JsonObject? = this as? JsonObject

fun JsonElement.stringOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull

private val CITATION_PATTERN = Regex("\\[citation:\\d+]")

private fun isoFromMillis(millis: Long): String = io.github.citynanflower.deepseekchat.archive.isoFromEpochMillis(millis)

private fun parseIsoMillis(value: String): Long =
    runCatching { io.github.citynanflower.deepseekchat.archive.epochMillisFromIso(value) }
        .getOrElse { System.currentTimeMillis() }

/** 会话扩展里的模式名；空值按极速处理。 */
fun LocalSession.effectiveMode(): String = modeId.ifBlank { "chat" }

/** 当前时间 ISO（对外接口保留，便于 ViewModel 生成新会话）。 */
fun localNowIso(): String = nowIso()

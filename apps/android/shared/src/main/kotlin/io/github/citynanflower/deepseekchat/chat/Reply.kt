package io.github.citynanflower.deepseekchat.chat

import io.github.citynanflower.deepseekchat.api.MessageUsage
import io.github.citynanflower.deepseekchat.api.StreamEvent
import io.github.citynanflower.deepseekchat.local.LocalMessage
import io.github.citynanflower.deepseekchat.local.LocalSession
import io.github.citynanflower.deepseekchat.local.LocalUsage
import io.github.citynanflower.deepseekchat.local.bool
import io.github.citynanflower.deepseekchat.local.dbl
import io.github.citynanflower.deepseekchat.local.int
import io.github.citynanflower.deepseekchat.local.long
import io.github.citynanflower.deepseekchat.local.objectOrNull
import io.github.citynanflower.deepseekchat.local.str
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * 流式回复归并（对齐 Web `services/chat/reply.ts`）：
 * 只保存可识别的内容块；工具块原样保留；思考块记录起止时间。
 */
class ReplyAccumulator {
    private val blocks = mutableListOf<JsonObject>()
    private val blockIndexes = mutableMapOf<Int, Int>()
    var usage: LocalUsage? = null
        private set
    var stopReason: String? = null
        private set

    /** 客户端工具调用出现后，不允许续写。 */
    var prefixAllowed: Boolean = true
        private set

    fun blockList(): List<JsonObject> = blocks.toList()

    fun apply(event: StreamEvent, now: Long) {
        val payload = event.payload
        when (event.type) {
            "message_start" -> {
                val message = payload["message"]?.objectOrNull() ?: return
                message["usage"]?.objectOrNull()?.let { usage = it.toLocalUsage() }
            }
            "content_block_start" -> {
                val index = payload.int("index") ?: return
                val block = payload["content_block"]?.objectOrNull() ?: return
                blockIndexes.remove(index)
                when (block.str("type")) {
                    "text" -> {
                        blockIndexes[index] = blocks.size
                        blocks.add(
                            buildJsonObject {
                                put("type", "text")
                                put("text", block.str("text").orEmpty())
                                (block["citations"] as? JsonArray)?.let { put("citations", it) }
                            }
                        )
                    }
                    "thinking" -> {
                        blockIndexes[index] = blocks.size
                        blocks.add(
                            buildJsonObject {
                                put("type", "thinking")
                                put("thinking", block.str("thinking").orEmpty())
                                block.str("signature")?.let { put("signature", it) }
                                put("startedAt", now)
                            }
                        )
                    }
                    "server_tool_use" -> {
                        blockIndexes[index] = blocks.size
                        blocks.add(block)
                    }
                    "web_search_tool_result", "web_fetch_tool_result" -> {
                        blockIndexes[index] = blocks.size
                        blocks.add(block)
                    }
                    "tool_use" -> prefixAllowed = false
                }
            }
            "content_block_delta" -> {
                val index = payload.int("index") ?: return
                val delta = payload["delta"]?.objectOrNull() ?: return
                val target = blockIndexes[index] ?: return
                val block = blocks.getOrNull(target) ?: return
                val updated = when (block.str("type")) {
                    "text" -> when (delta.str("type")) {
                        "text_delta" -> block.copyString("text", block.str("text").orEmpty() + delta.str("text").orEmpty())
                        "citations_delta" -> {
                            val citation = delta["citation"]?.objectOrNull()
                            if (citation == null) block else block.appendArray("citations", citation)
                        }
                        else -> block
                    }
                    "thinking" -> when (delta.str("type")) {
                        "thinking_delta" -> block.copyString(
                            "thinking",
                            block.str("thinking").orEmpty() + delta.str("thinking").orEmpty()
                        )
                        "signature_delta" -> block.copyString(
                            "signature",
                            block.str("signature").orEmpty() + delta.str("signature").orEmpty()
                        )
                        else -> block
                    }
                    else -> block
                }
                blocks[target] = updated
            }
            "content_block_stop" -> {
                val index = payload.int("index") ?: return
                val target = blockIndexes.remove(index) ?: return
                val block = blocks.getOrNull(target) ?: return
                if (block.str("type") == "thinking" && block.long("startedAt") != null && block.long("endedAt") == null) {
                    blocks[target] = block.withLong("endedAt", now)
                }
            }
            "message_delta" -> {
                val delta = payload["delta"]?.objectOrNull()
                delta?.str("stop_reason")?.let { stopReason = it }
                payload["usage"]?.objectOrNull()?.let { usage = it.toLocalUsage() }
            }
        }
    }

    fun finish(status: String, now: Long): List<JsonObject> {
        val settled = blocks.map { block ->
            if (block.str("type") == "thinking" && block.long("startedAt") != null && block.long("endedAt") == null) {
                block.withLong("endedAt", now)
            } else {
                block
            }
        }
        blocks.clear()
        blocks.addAll(settled)
        if (stopReason == "refusal") {
            return settled.filter { block ->
                block.str("type") != "thinking" && block.str("type") != "text"
            }
        }
        return settled
    }
}

fun MessageUsage.toLocal(): LocalUsage = LocalUsage(
    inputTokens = inputTokens,
    cacheCreationInputTokens = cacheCreationInputTokens,
    cacheReadInputTokens = cacheReadInputTokens,
    outputTokens = outputTokens,
)

fun JsonObject.toLocalUsage(): LocalUsage = LocalUsage(
    inputTokens = int("input_tokens") ?: 0,
    cacheCreationInputTokens = int("cache_creation_input_tokens") ?: 0,
    cacheReadInputTokens = int("cache_read_input_tokens") ?: 0,
    outputTokens = int("output_tokens") ?: 0,
)

private fun JsonObject.copyString(key: String, value: String): JsonObject =
    JsonObject(toMutableMap().also { it[key] = JsonPrimitive(value) })

private fun JsonObject.withLong(key: String, value: Long): JsonObject =
    JsonObject(toMutableMap().also { it[key] = JsonPrimitive(value) })

private fun JsonObject.appendArray(key: String, value: JsonObject): JsonObject {
    val current = (this[key] as? JsonArray)?.toMutableList() ?: mutableListOf()
    current.add(value)
    return JsonObject(toMutableMap().also { it[key] = JsonArray(current) })
}

// ---------------------------------------------------------------------------
// 展示
// ---------------------------------------------------------------------------

fun getReplyText(blocks: List<JsonObject>): String =
    blocks.filter { it.str("type") == "text" }.joinToString("") { it.str("text").orEmpty() }

fun hasTemplate(blocks: List<JsonObject>): Boolean =
    blocks.any { it.str("type") == "text" && it.bool("isTemplate") == true }

fun canContinueReply(message: LocalMessage): Boolean {
    if (!message.prefix || message.stopReason == "refusal" || hasTemplate(message.blocks)) return false
    return message.status == "stopped" ||
        (message.status == "done" && message.stopReason == "max_tokens")
}

/** 一轮可用回答：完成/停止、非拒绝、有正文。 */
fun isUsableReply(message: LocalMessage): Boolean =
    message.role == "assistant" &&
        (message.status == "done" || message.status == "stopped") &&
        message.stopReason != "refusal" &&
        !hasTemplate(message.blocks) &&
        getReplyText(message.blocks).isNotBlank()

data class ContextRound(val user: LocalMessage, val reply: LocalMessage)

fun getContextRounds(history: List<LocalMessage>): List<ContextRound> {
    val rounds = ArrayList<ContextRound>()
    var index = 0
    while (index + 1 < history.size) {
        val user = history[index]
        val reply = history[index + 1]
        if (user.role == "user" && isUsableReply(reply)) {
            rounds.add(ContextRound(user, reply))
            index += 2
        } else {
            index += 1
        }
    }
    return rounds
}

// ---------------------------------------------------------------------------
// 请求消息组装
// ---------------------------------------------------------------------------

private fun fileBlocks(message: LocalMessage, includeImages: Boolean): JsonArray {
    val blocks = message.files.flatMap { file ->
        val serverId = file.serverId ?: return@flatMap emptyList()
        if (file.isImage && !includeImages) return@flatMap emptyList()
        listOf(
            buildJsonObject {
                put("type", if (file.isImage) "image" else "document")
                put(
                    "source",
                    buildJsonObject {
                        put("type", "file")
                        put("file_id", serverId)
                    }
                )
            }
        )
    }
    return JsonArray(blocks)
}

fun toUserParam(message: LocalMessage, includeImages: Boolean): JsonObject {
    val files = fileBlocks(message, includeImages)
    return if (files.isEmpty()) {
        buildJsonObject {
            put("role", "user")
            put("content", message.content)
        }
    } else {
        buildJsonObject {
            put("role", "user")
            put("content", buildJsonArray {
                files.forEach { add(it) }
                if (message.content.isNotBlank()) {
                    add(
                        buildJsonObject {
                            put("type", "text")
                            put("text", message.content)
                        }
                    )
                }
            })
        }
    }
}

fun toAssistantParam(message: LocalMessage, prefix: Boolean = false, thinking: Boolean = false): JsonObject {
    val unsignedReadLinks = message.blocks.filter { block ->
        block.str("type") == "web_fetch_tool_result" &&
            block.str("kind") == "read_link" &&
            (block.str("signature")?.trim().isNullOrEmpty())
    }.mapNotNull { it.str("tool_use_id") }.toSet()

    val content = ArrayList<JsonObject>()
    var text: MutableMap<String, Any>? = null
    for (block in message.blocks) {
        when (block.str("type")) {
            "text" -> {
                val value = block.str("text").orEmpty()
                if (text == null) {
                    val previous = content.lastOrNull()
                    val prefixText = if (previous?.str("type") == "text") "\n\n" else ""
                    text = linkedMapOf("type" to "text", "text" to (prefixText + value))
                    content.add(JsonObject(text.mapValues { (_, v) -> JsonPrimitive(v as String) }))
                } else {
                    text["text"] = (text.getValue("text") as String) + value
                    content[content.lastIndex] = JsonObject(text.mapValues { (_, v) -> JsonPrimitive(v as String) })
                }
            }
            "thinking" -> {
                text = null
                val thoughts = block.str("thinking").orEmpty()
                if (prefix && thinking && thoughts.isNotBlank()) {
                    content.add(
                        buildJsonObject {
                            put("type", "thinking")
                            put("thinking", thoughts)
                            put("signature", block.str("signature").orEmpty())
                        }
                    )
                }
            }
            "server_tool_use" -> {
                text = null
                if (block.str("kind") == "read_link" && block.str("id") !in unsignedReadLinks) {
                    content.add(block)
                }
            }
            "web_fetch_tool_result" -> {
                text = null
                if (block.str("kind") == "read_link" && block.str("tool_use_id") !in unsignedReadLinks) {
                    content.add(block)
                }
            }
        }
    }
    return buildJsonObject {
        put("role", "assistant")
        put("content", JsonArray(content.filter { it.str("type") != "text" || !it.str("text").isNullOrEmpty() }))
    }
}

fun toRequestMessages(
    history: List<LocalMessage>,
    question: LocalMessage,
    prefix: LocalMessage? = null,
    thinking: Boolean = prefix?.thinking ?: false,
    includeImages: Boolean = true,
    rounds: List<ContextRound>? = null,
): List<JsonObject> {
    val messages = ArrayList<JsonObject>()
    for (round in rounds ?: getContextRounds(history)) {
        if (round.user.content.isBlank() && fileBlocks(round.user, includeImages).isEmpty()) continue
        messages.add(toUserParam(round.user, includeImages))
        messages.add(toAssistantParam(round.reply))
    }
    messages.add(toUserParam(question, includeImages))
    if (prefix != null && prefix.prefix) {
        val assistant = toAssistantParam(prefix, prefix = true, thinking = thinking)
        val content = assistant["content"] as? JsonArray
        val hasContent = content.orEmpty().any { block ->
            val obj = block.objectOrNull() ?: return@any false
            (obj.str("type") == "text" && obj.str("text").orEmpty().isNotBlank()) ||
                (obj.str("type") == "thinking" && obj.str("thinking").orEmpty().isNotBlank())
        }
        if (hasContent) messages.add(assistant)
    }
    return messages
}

// ---------------------------------------------------------------------------
// 展示结构
// ---------------------------------------------------------------------------

sealed interface ReplyStep {
    data class ThinkingStep(
        val key: String,
        val blocks: List<JsonObject>,
        val seconds: Int?,
    ) : ReplyStep

    data class SearchStep(
        val key: String,
        val queries: List<String>,
        val results: List<Source>,
        val status: String,
    ) : ReplyStep

    data class ToolStep(
        val key: String,
        val kind: String,
        val label: String,
        val status: String,
    ) : ReplyStep
}

data class Source(
    val url: String,
    val title: String,
    val siteName: String,
    val snippet: String?,
    val index: Int,
)

data class ReplyView(
    val steps: List<ReplyStep>,
    val answerMarkdown: String?,
    val answerText: String?,
    val sources: List<Source>,
    val searchResults: List<Source>,
    val thinkingSeconds: Int?,
)

private fun siteName(url: String): String =
    runCatching { java.net.URI(url).host?.removePrefix("www.") ?: "" }.getOrDefault("")

fun buildReplyView(blocks: List<JsonObject>, streaming: Boolean): ReplyView {
    val results = blocks
        .filter { it.str("type") == "web_search_tool_result" || it.str("type") == "web_fetch_tool_result" }
        .associateBy { it.str("tool_use_id") }
    val sources = LinkedHashMap<String, Source>()
    val searchResults = ArrayList<Source>()

    fun addSource(url: String, title: String?, snippet: String? = null): Source {
        val existing = sources[url]
        if (existing != null) {
            if (existing.title == url && !title.isNullOrBlank()) {
                val updated = existing.copy(title = title)
                sources[url] = updated
                return updated
            }
            return existing
        }
        val source = Source(
            url = url,
            title = title?.takeIf { it.isNotBlank() } ?: url,
            siteName = siteName(url),
            snippet = snippet,
            index = sources.size + 1,
        )
        sources[url] = source
        return source
    }

    // 先按工具结果登记来源，保证编号顺序与 Web 一致（搜索结果/打开的网页出现顺序）。
    for (block in blocks) {
        if (block.str("type") != "server_tool_use") continue
        val result = results[block.str("id")] ?: continue
        if (result.str("type") == "web_search_tool_result") {
            (result["content"] as? JsonArray).orEmpty().forEach { item ->
                val obj = item.objectOrNull() ?: return@forEach
                if (obj.str("type") != "web_search_result") return@forEach
                val source = addSource(obj.str("url").orEmpty(), obj.str("title"), obj.str("snippet"))
                if (searchResults.none { it.url == source.url }) searchResults.add(source)
            }
        }
    }

    val steps = ArrayList<ReplyStep>()
    val textParts = ArrayList<Pair<String, List<JsonObject>>>()
    var pendingText = StringBuilder()
    var pendingCitations = ArrayList<JsonObject>()

    fun flushText() {
        if (pendingText.isNotEmpty()) {
            val markdown = pendingText.toString()
            val citations = pendingCitations.toList()
            val body = if (citations.isEmpty()) markdown else {
                val indexes = LinkedHashSet<Int>()
                citations.forEach { citation ->
                    val url = citation.str("url") ?: return@forEach
                    indexes.add(addSource(url, citation.str("title")).index)
                }
                val trimmed = markdown.trimEnd()
                trimmed + indexes.joinToString("") { "[citation:$it]" } + markdown.substring(trimmed.length)
            }
            textParts.add(body to emptyList())
            pendingText = StringBuilder()
            pendingCitations = ArrayList()
        }
    }

    var mergedThinking: MutableList<JsonObject>? = null
    var thinkingKey: String? = null

    blocks.forEachIndexed { index, block ->
        when (block.str("type")) {
            "text" -> {
                if (block.bool("isTemplate") == true) return@forEachIndexed
                mergedThinking = null
                pendingText.append(block.str("text").orEmpty())
                (block["citations"] as? JsonArray).orEmpty().forEach { citation ->
                    citation.objectOrNull()?.let { pendingCitations.add(it) }
                }
            }
            "thinking" -> {
                val thoughts = block.str("thinking").orEmpty()
                if (thoughts.isBlank()) return@forEachIndexed
                val current = mergedThinking
                if (current == null) {
                    flushText()
                    val list = mutableListOf(block)
                    mergedThinking = list
                    val key = "thinking-$index"
                    thinkingKey = key
                    steps.add(ReplyStep.ThinkingStep(key, list, thinkingSeconds(block)))
                } else {
                    current.add(block)
                    val seconds = current.mapNotNull { thinkingSeconds(it) }.takeIf { it.isNotEmpty() }
                        ?.sum()
                    steps[steps.lastIndex] = ReplyStep.ThinkingStep(thinkingKey.orEmpty(), current, seconds)
                }
            }
            "server_tool_use" -> {
                mergedThinking = null
                flushText()
                val result = results[block.str("id")]
                val kind = block.str("kind") ?: "search"
                val status = toolStatus(result, streaming)
                val input = block["input"]?.objectOrNull()
                when (input?.str("action")) {
                    "search" -> {
                        val queries = (input["queries"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }
                            ?: emptyList()
                        val found = (result?.get("content") as? JsonArray).orEmpty().mapNotNull { item ->
                            val obj = item.objectOrNull() ?: return@mapNotNull null
                            if (obj.str("type") != "web_search_result") return@mapNotNull null
                            addSource(obj.str("url").orEmpty(), obj.str("title"), obj.str("snippet"))
                        }
                        steps.add(ReplyStep.SearchStep(block.str("id").orEmpty(), queries, found, status))
                    }
                    "read_link" -> {
                        if (status == "wip") {
                            steps.add(ReplyStep.ToolStep(block.str("id").orEmpty(), kind, "正在阅读", status))
                        }
                    }
                    "open_page" -> steps.add(ReplyStep.ToolStep(block.str("id").orEmpty(), kind, "浏览网页", status))
                    "find_in_page" -> steps.add(ReplyStep.ToolStep(block.str("id").orEmpty(), kind, "查找关键词", status))
                }
            }
        }
    }
    flushText()

    val markdown = textParts.joinToString("") { it.first }
    val plain = markdown.replace(Regex("\\[citation:\\d+]"), "")
    val thinkingSeconds = steps.filterIsInstance<ReplyStep.ThinkingStep>()
        .mapNotNull { it.seconds }
        .takeIf { it.isNotEmpty() }
        ?.sum()
    return ReplyView(
        steps = steps,
        answerMarkdown = markdown.takeIf { it.isNotBlank() },
        answerText = plain.takeIf { it.isNotBlank() },
        sources = sources.values.toList(),
        searchResults = searchResults,
        thinkingSeconds = thinkingSeconds,
    )
}

private fun thinkingSeconds(block: JsonObject): Int? {
    block.dbl("elapsedSeconds")?.let { return maxOf(1, it.roundToInt()) }
    val start = block.long("startedAt") ?: return null
    val end = block.long("endedAt") ?: System.currentTimeMillis()
    return maxOf(1, ((end - start) / 1000).toInt())
}

private fun toolStatus(result: JsonObject?, streaming: Boolean): String = when {
    result == null -> if (streaming) "wip" else "failed"
    result.str("type") == "web_search_tool_result" -> {
        val items = (result["content"] as? JsonArray).orEmpty()
        if (items.any { it.objectOrNull()?.str("type") == "web_search_tool_result_error" }) "failed" else "done"
    }
    else -> {
        val content = result["content"]?.objectOrNull()
        if (content?.str("type") == "web_fetch_result") "done" else "failed"
    }
}

private fun Double.roundToInt(): Int = kotlin.math.round(this).toInt()

/** 取本轮回答的纯文本，用于复制、续写、分享。 */
fun LocalMessage.replyText(): String = getReplyText(blocks)

/** 思考总秒数（用于折叠标题）。 */
fun LocalMessage.thinkingSeconds(): Int? =
    blocks.filter { it.str("type") == "thinking" }.mapNotNull { thinkingSeconds(it) }.takeIf { it.isNotEmpty() }?.sum()

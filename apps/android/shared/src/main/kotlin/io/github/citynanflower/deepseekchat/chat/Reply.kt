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
 * 引用位置记号：流式里 citations_delta 到达时插在正文当前长度处，
 * 结束时再换成正式 `[citation:N]`（不能带这个记号落盘/导出/分享）。
 */
const val CITE_MARK = "\u0000CITE:"
const val CITE_MARK_END = '\u0000'

/** 把带位置记号的文本换成正式角标；编号按 `numberOf(url)` 取。 */
fun applyCitationMarks(
    text: String,
    numberOf: (String) -> Int,
): Pair<String, Set<String>> {
    if (!text.contains(CITE_MARK)) return text to emptySet()
    val used = LinkedHashSet<String>()
    val out = StringBuilder(text.length)
    var i = 0
    while (true) {
        val start = text.indexOf(CITE_MARK, i)
        if (start < 0) {
            out.append(text, i, text.length)
            break
        }
        out.append(text, i, start)
        val end = text.indexOf(CITE_MARK_END, start + CITE_MARK.length)
        if (end < 0) {
            out.append(text, start, text.length)
            break
        }
        val url = text.substring(start + CITE_MARK.length, end)
        val number = numberOf(url)
        used.add(url)
        out.append("[citation:$number]")
        i = end + 1
    }
    return out.toString() to used
}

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

    /** 首个输出增量（thinking/text delta）到达时刻：token 速度分母的起点（不含首字前等待）。 */
    var firstDeltaAt: Long? = null
        private set

    /** 服务端工具（搜索/浏览网页）往返等待的累计毫秒：从工具块 start 到对应 result 块到达。 */
    var toolWaitMillis: Long = 0L
        private set

    /**
     * 活跃生成时间：只累计相邻输出增量之间的间隔（间隔 > 2 秒视为服务端停顿/工具处理，剔除）。
     * 比「总时长 − 工具区间」精确——后者仍把每轮工具调用后服务端重新推理的停顿算进分母，
     * 带搜索的回答会被系统性拉低（真机：纯文本轮 220+ tps，6 次搜索轮只剩 88-138）。
     */
    var genActiveMillis: Long = 0L
        private set
    /** 输出增量事件数（诊断用：区分「逐 token 推」与「批量推」） */
    var deltaCount: Int = 0
        private set
    private var lastDeltaAt: Long? = null

    /** 纯生成耗时：优先活跃生成时间（新口径），旧数据/无增量时回退「now − 首增量 − 工具往返」。 */
    fun netGenMillis(now: Long): Long? = if (genActiveMillis > 0) {
        genActiveMillis
    } else {
        firstDeltaAt?.let { first ->
            (now - first - toolWaitMillis).coerceAtLeast(0L)
        }
    }

    // SSE index → server_tool_use 块开始时刻，result 块到达时结算
    private val openToolStarts = mutableMapOf<Int, Long>()

    fun blockList(): List<JsonObject> = blocks.toList()

    fun apply(event: StreamEvent, now: Long) {
        val payload = event.payload
        // 时间戳优先用 IO 线程的到达时刻：主线程 collect 的调度延迟（长会话渲染负载）
        // 会人为拉长 delta 间隔、让 TPS 随轮数增长而虚低（真机实测 176→145→116→103）
        val at = event.receivedAt.takeIf { it > 0L } ?: now
        if (event.type == "content_block_delta") {
            if (firstDeltaAt == null) firstDeltaAt = at
            // 活跃生成时间：相邻增量间隔 ≤2s 才计入（>2s = 工具执行/服务端停顿）
            val prev = lastDeltaAt
            if (prev != null) {
                val gap = at - prev
                if (gap in 0..2000) genActiveMillis += gap
            }
            lastDeltaAt = at
            deltaCount += 1
        }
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
                        openToolStarts[index] = now
                    }
                    "web_search_tool_result", "web_fetch_tool_result" -> {
                        blockIndexes[index] = blocks.size
                        blocks.add(block)
                        // 工具往返等待 = use 块 start → result 块到达；结算后移除
                        openToolStarts.remove(index)?.let { start ->
                            if (now > start) toolWaitMillis += now - start
                        }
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
                            if (citation == null) {
                                block
                            } else {
                                val withArray = block.appendArray("citations", citation)
                                val url = citation.str("url")
                                if (url == null) {
                                    withArray
                                } else {
                                    // 记下引用在正文中的位置（内存态，结束前会替换成 [citation:N]）
                                    withArray.copyString(
                                        "text",
                                        withArray.str("text").orEmpty() + CITE_MARK + url + CITE_MARK_END,
                                    )
                                }
                            }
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
                payload["usage"]?.objectOrNull()?.let { incoming ->
                    val next = incoming.toLocalUsage()
                    val base = usage ?: LocalUsage()
                    // message_delta 通常只带 output_tokens；不能整包覆盖掉 message_start 的输入/缓存字段
                    usage = LocalUsage(
                        inputTokens = next.inputTokens.takeIf { it > 0 } ?: base.inputTokens,
                        cacheCreationInputTokens = next.cacheCreationInputTokens.takeIf { it > 0 }
                            ?: base.cacheCreationInputTokens,
                        cacheReadInputTokens = next.cacheReadInputTokens.takeIf { it > 0 }
                            ?: base.cacheReadInputTokens,
                        outputTokens = next.outputTokens.takeIf { it > 0 } ?: base.outputTokens,
                        webSearchRequests = next.webSearchRequests.takeIf { it > 0 }
                            ?: base.webSearchRequests,
                    )
                }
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
    webSearchRequests = (this["server_tool_use"] as? JsonObject)?.int("web_search_requests") ?: 0,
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
    // 思考阶段就被停止：没有可续写的前缀，只能用「重新生成」
    if (getReplyText(message.blocks).isBlank()) return false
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

/**
 * 官方「用户元信息」提醒（latest_reminder）：`日期,星期,所在地,平台,语言`，
 * 放在每条 user 消息前、不插进 system（§21.3）。历史轮原样回传。
 */
fun buildLatestReminder(
    location: String?,
    locale: String,
    zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    now: Long = System.currentTimeMillis(),
): String {
    // 时区优先按 IP 判定（调用方传入），失败才回落设备时区；英文界面 ≠ 在美国
    val zoned = java.time.Instant.ofEpochMilli(now).atZone(zone)
    val english = locale.startsWith("en")
    val weekday = if (english) {
        zoned.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
    } else {
        when (zoned.dayOfWeek) {
            java.time.DayOfWeek.MONDAY -> "星期一"
            java.time.DayOfWeek.TUESDAY -> "星期二"
            java.time.DayOfWeek.WEDNESDAY -> "星期三"
            java.time.DayOfWeek.THURSDAY -> "星期四"
            java.time.DayOfWeek.FRIDAY -> "星期五"
            java.time.DayOfWeek.SATURDAY -> "星期六"
            java.time.DayOfWeek.SUNDAY -> "星期日"
        }
    }
    val language = if (english) "English" else "中文"
    // 文档口径：location 可空（允许空串），不要把「未设置」写成一个假地点
    val place = location?.trim().orEmpty()
    return listOf(zoned.toLocalDate().toString(), weekday, place, "App", language).joinToString(",")
}

fun toRequestMessages(
    history: List<LocalMessage>,
    question: LocalMessage,
    prefix: LocalMessage? = null,
    thinking: Boolean = prefix?.thinking ?: false,
    includeImages: Boolean = true,
    rounds: List<ContextRound>? = null,
    /**
     * 服务端只对 flash 提供 `latest_reminder`；pro 会整轮 400
     * （"latest_reminder message is unavailable for model deepseek-v4-pro"）。
     */
    supportsLatestReminder: Boolean = true,
): List<JsonObject> {
    val messages = ArrayList<JsonObject>()
    fun appendReminder(message: LocalMessage) {
        if (!supportsLatestReminder) return
        val reminder = message.latestReminder?.takeIf { it.isNotBlank() } ?: return
        messages.add(
            buildJsonObject {
                put("role", "latest_reminder")
                put("content", reminder)
            }
        )
    }
    for (round in rounds ?: getContextRounds(history)) {
        if (round.user.content.isBlank() && fileBlocks(round.user, includeImages).isEmpty()) continue
        appendReminder(round.user)
        messages.add(toUserParam(round.user, includeImages))
        messages.add(toAssistantParam(round.reply))
    }
    appendReminder(question)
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
        /** 原始工具动作：open_page / find_in_page / read_link */
        val action: String = "",
        /** 网页地址与标题（open_page 用于「已浏览 N 个页面」抽屉） */
        val url: String = "",
        val title: String = "",
    ) : ReplyStep
}

data class Source(
    val url: String,
    val title: String,
    val siteName: String,
    val snippet: String?,
    val index: Int,
    /** 官方来源面板显示的发布日期（API 提供时才有） */
    val date: String? = null,
    /** 官方站点图标（URL/data URI，API 提供时才有） */
    val siteIcon: String? = null,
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

/**
 * 落盘前把流式位置记号换成正式 `[citation:N]`。
 * 编号直接复用 `buildReplyView` 的来源顺序（工具结果先、引用按出现顺序），
 * 保存后的文本与来源抽屉序号天然一致；未知 URL 的记号直接丢弃。
 */
fun normalizeCitationMarks(blocks: List<JsonObject>): List<JsonObject> {
    if (blocks.none { it.str("type") == "text" && it.str("text").orEmpty().contains(CITE_MARK) }) {
        return blocks
    }
    val numbers = buildReplyView(blocks, streaming = false).sources.associate { it.url to it.index }
    return blocks.map { block ->
        if (block.str("type") != "text") return@map block
        val text = block.str("text").orEmpty()
        if (!text.contains(CITE_MARK)) return@map block
        val (cleaned, _) = applyCitationMarks(text) { numbers[it] ?: -1 }
        block.copyString("text", cleaned.replace("[citation:-1]", ""))
    }
}

fun buildReplyView(blocks: List<JsonObject>, streaming: Boolean): ReplyView {
    val results = blocks
        .filter { it.str("type") == "web_search_tool_result" || it.str("type") == "web_fetch_tool_result" }
        .associateBy { it.str("tool_use_id") }
    val sources = LinkedHashMap<String, Source>()
    val searchResults = ArrayList<Source>()

    fun addSource(
        url: String,
        title: String?,
        snippet: String? = null,
        date: String? = null,
        siteIcon: String? = null,
    ): Source {
        val existing = sources[url]
        if (existing != null) {
            if (existing.title == url && !title.isNullOrBlank()) {
                val updated = existing.copy(
                    title = title,
                    date = existing.date ?: date,
                    siteIcon = existing.siteIcon ?: siteIcon,
                )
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
            date = date,
            siteIcon = siteIcon,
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
                val source = addSource(obj.str("url").orEmpty(), obj.str("title"), obj.str("snippet"), obj.str("page_age"), obj.str("site_icon"))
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
            val body = if (citations.isEmpty()) {
                markdown
            } else if (markdown.contains("[citation:")) {
                // 已经带正式角标（流式结束时把位置记号换成 [citation:N] 了）：
                // 只登记来源、不再追加到段尾；编号顺序与原生成时一致。
                citations.forEach { citation ->
                    citation.str("url")?.let { addSource(it, citation.str("title")) }
                }
                markdown
            } else {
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
                // web_fetch 结果里带页面地址与标题；open_page 用它做「已浏览网页」抽屉
                val fetched = result?.takeIf { it.str("type") == "web_fetch_tool_result" }
                val fetchedContent = fetched?.get("content")?.objectOrNull()
                    ?.takeIf { it.str("type") == "web_fetch_result" }
                val pageUrl = input?.str("url").orEmpty().ifBlank {
                    fetchedContent?.str("url").orEmpty()
                }
                val pageTitle = fetchedContent?.get("content")?.objectOrNull()?.str("title")
                    ?: fetchedContent?.str("title")
                    ?: pageUrl
                when (input?.str("action")) {
                    "search" -> {
                        val queries = (input["queries"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }
                            ?: emptyList()
                        val found = (result?.get("content") as? JsonArray).orEmpty().mapNotNull { item ->
                            val obj = item.objectOrNull() ?: return@mapNotNull null
                            if (obj.str("type") != "web_search_result") return@mapNotNull null
                            addSource(obj.str("url").orEmpty(), obj.str("title"), obj.str("snippet"), obj.str("page_age"), obj.str("site_icon"))
                        }
                        steps.add(ReplyStep.SearchStep(block.str("id").orEmpty(), queries, found, status))
                    }
                    "read_link" -> {
                        if (status == "wip") {
                            steps.add(
                                ReplyStep.ToolStep(
                                    block.str("id").orEmpty(), kind, "正在阅读", status,
                                    action = "read_link", url = pageUrl, title = pageTitle,
                                ),
                            )
                        }
                    }
                    "open_page" -> steps.add(
                        ReplyStep.ToolStep(
                            block.str("id").orEmpty(), kind, "浏览网页", status,
                            action = "open_page", url = pageUrl, title = pageTitle,
                        ),
                    )
                    "find_in_page" -> steps.add(
                        ReplyStep.ToolStep(
                            block.str("id").orEmpty(), kind, "查找关键词", status,
                            action = "find_in_page", url = pageUrl, title = pageTitle,
                        ),
                    )
                    else -> {
                        // Anthropic 标准 web_search：input 只有 query，没有 action 字段
                        if (block.str("name") == "web_search") {
                            val queries = listOfNotNull(
                                input?.str("query")?.takeIf { it.isNotBlank() },
                            )
                            val found = (result?.get("content") as? JsonArray).orEmpty().mapNotNull { item ->
                                val obj = item.objectOrNull() ?: return@mapNotNull null
                                if (obj.str("type") != "web_search_result") return@mapNotNull null
                                addSource(
                                    obj.str("url").orEmpty(), obj.str("title"),
                                    obj.str("snippet"), obj.str("page_age"), obj.str("site_icon"),
                                )
                            }
                            steps.add(
                                ReplyStep.SearchStep(block.str("id").orEmpty(), queries, found, status),
                            )
                        }
                    }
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

package io.github.citynanflower.deepseekchat.api

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * DeepSeek Messages API（Anthropic 兼容）与语音 Tools API 的请求/事件模型。
 * 协议细节与 Web 端 `src/services/api` 保持一致，Android 不另造字段。
 */

enum class ChatModel(val wire: String) {
    Flash("deepseek-flash"),
    Pro("deepseek-v4-pro"),
}

/** 一次回复的 token 用量；total 与 Web 的 accumulated_token_usage 一致（不含缓存写入/读取的重复计算）。 */
data class MessageUsage(
    val inputTokens: Int = 0,
    val cacheCreationInputTokens: Int = 0,
    val cacheReadInputTokens: Int = 0,
    val outputTokens: Int = 0,
) {
    val total: Int
        get() = inputTokens + cacheCreationInputTokens + cacheReadInputTokens + outputTokens

    val cacheHitRate: Int
        get() {
            val input = inputTokens + cacheCreationInputTokens + cacheReadInputTokens
            return if (input > 0) (cacheReadInputTokens * 100.0 / input).toInt() else 0
        }
}

/** 流式事件：保留 type 与原始 JSON，解析函数按需取字段。 */
data class StreamEvent(
    val type: String,
    val payload: JsonObject,
    /** SSE 行在 IO 线程解析的时刻（网络到达时间）；主线程处理延迟不影响 TPS 测量 */
    val receivedAt: Long = 0L,
)

fun StreamEvent.textDelta(): String? =
    if (type == "content_block_delta") {
        payload["delta"]?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
    } else {
        null
    }

fun StreamEvent.thinkingDelta(): String? =
    if (type == "content_block_delta") {
        payload["delta"]?.jsonObject?.get("thinking")?.jsonPrimitive?.contentOrNull
    } else {
        null
    }

fun StreamEvent.stopReason(): String? =
    if (type == "message_delta") {
        payload["delta"]?.jsonObject?.get("stop_reason")?.jsonPrimitive?.contentOrNull
    } else {
        null
    }

fun StreamEvent.title(): String? =
    if (type == "message_delta") {
        payload["delta"]?.jsonObject?.get("title")?.jsonPrimitive?.contentOrNull
    } else {
        null
    }

fun StreamEvent.usage(): MessageUsage? {
    val usage = when (type) {
        "message_start" -> payload["message"]?.jsonObject?.get("usage") as? JsonObject
        "message_delta" -> payload["usage"] as? JsonObject
        else -> null
    } ?: return null
    return MessageUsage(
        inputTokens = usage.intOrZero("input_tokens"),
        cacheCreationInputTokens = usage.intOrZero("cache_creation_input_tokens"),
        cacheReadInputTokens = usage.intOrZero("cache_read_input_tokens"),
        outputTokens = usage.intOrZero("output_tokens"),
    )
}

private fun JsonObject.intOrZero(name: String): Int =
    (get(name) as? JsonPrimitive)?.intOrNull ?: 0

fun userMessageParam(text: String): JsonObject = buildJsonObject {
    put("role", "user")
    put("content", text)
}

fun assistantMessageParam(text: String): JsonObject = buildJsonObject {
    put("role", "assistant")
    put(
        "content",
        buildJsonArray {
            add(
                buildJsonObject {
                    put("type", "text")
                    put("text", text)
                }
            )
        },
    )
}

/**
 * 组装 POST /anthropic/v1/messages 请求体。
 * 省略 safety_check / title / tools 才能保留采样参数，因此只在需要时写入。
 */
fun buildMessageRequest(
    model: ChatModel,
    system: String,
    messages: List<JsonObject>,
    thinking: Boolean,
    effort: String? = null,
    maxTokens: Int? = null,
    temperature: Double? = null,
    tools: List<String> = emptyList(),
    safetyCheck: Boolean = true,
    title: Boolean = false,
    /**
     * pro 的 Anthropic 标准服务端搜索工具：非空时写入
     * `{"type":"web_search_20250305","name":"web_search","max_uses":N}`。
     * flash 的 DeepSeek 扩展工具（[tools]）与标准工具不同时出现。
     */
    webSearchMaxUses: Int? = null,
): JsonObject = buildJsonObject {
    put("model", model.wire)
    // Anthropic 兼容 Messages 默认 stream=false（返回普通 JSON），必须显式要求事件流
    put("stream", true)
    put("system", system)
    put("messages", JsonArray(messages))
    put(
        "thinking",
        buildJsonObject { put("type", if (thinking) "enabled" else "disabled") },
    )
    if (thinking && !effort.isNullOrBlank()) {
        put("output_config", buildJsonObject { put("effort", effort) })
    }
    maxTokens?.let { put("max_tokens", it) }
    if (!thinking && temperature != null) put("temperature", temperature)
    if (tools.isNotEmpty()) {
        put(
            "tools",
            buildJsonArray {
                tools.forEach { name ->
                    add(
                        buildJsonObject {
                            put("type", name)
                            put("name", name)
                        }
                    )
                }
            },
        )
    }
    if (webSearchMaxUses != null) {
        put(
            "tools",
            buildJsonArray {
                add(
                    buildJsonObject {
                        put("type", "web_search_20250305")
                        put("name", "web_search")
                        put("max_uses", webSearchMaxUses)
                    }
                )
            },
        )
    }
    if (safetyCheck) put("safety_check", buildJsonObject { put("level", "high") })
    if (title) put("title", buildJsonObject { put("enabled", true) })
}

/** 只取事件里可能出现的对象/数组，避免一个坏帧中断整条流。 */
internal fun JsonElement?.asObjectOrNull(): JsonObject? = this as? JsonObject

internal fun JsonElement?.asArrayOrNull(): JsonArray? = this as? JsonArray

internal fun JsonObject.stringOrNull(name: String): String? =
    (get(name) as? JsonPrimitive)?.contentOrNull

internal fun JsonObject.primitiveOrNull(name: String): JsonPrimitive? =
    get(name) as? JsonPrimitive

internal fun JsonNull.isNull(): Boolean = this === JsonNull

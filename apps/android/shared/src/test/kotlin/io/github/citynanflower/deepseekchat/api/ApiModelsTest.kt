package io.github.citynanflower.deepseekchat.api

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiModelsTest {
    @Test
    fun `thinking request carries effort and omits temperature`() {
        val body = buildMessageRequest(
            model = ChatModel.Pro,
            system = "system",
            messages = listOf(userMessageParam("hi")),
            thinking = true,
            effort = "high",
            maxTokens = 32768,
            temperature = 0.9,
            tools = listOf("deepseek_read_url", "deepseek_web_search"),
            safetyCheck = true,
            title = true,
        )
        assertEquals("deepseek-v4-pro", body["model"]?.jsonPrimitive?.content)
        assertEquals("enabled", body["thinking"]?.jsonObject?.get("type")?.jsonPrimitive?.content)
        assertEquals("high", body["output_config"]?.jsonObject?.get("effort")?.jsonPrimitive?.content)
        assertFalse(body.containsKey("temperature"))
        assertTrue(body.containsKey("safety_check"))
        assertTrue(body.containsKey("title"))
        assertEquals(2, body["tools"]!!.let { (it as kotlinx.serialization.json.JsonArray).size })
    }

    @Test
    fun `non thinking request keeps temperature and omits effort`() {
        val body = buildMessageRequest(
            model = ChatModel.Flash,
            system = "system",
            messages = listOf(userMessageParam("hi")),
            thinking = false,
            effort = "high",
            temperature = 1.0,
            tools = emptyList(),
            safetyCheck = false,
            title = false,
        )
        assertEquals("disabled", body["thinking"]?.jsonObject?.get("type")?.jsonPrimitive?.content)
        assertFalse(body.containsKey("output_config"))
        assertEquals(1.0, body["temperature"]?.jsonPrimitive?.content?.toDouble() ?: 0.0, 0.0001)
        assertFalse(body.containsKey("tools"))
        assertFalse(body.containsKey("safety_check"))
        assertFalse(body.containsKey("title"))
    }

    @Test
    fun `pro standard web search declares web_search_20250305`() {
        val body = buildMessageRequest(
            model = ChatModel.Pro,
            system = "system",
            messages = listOf(userMessageParam("hi")),
            thinking = true,
            effort = "high",
            webSearchMaxUses = 5,
            safetyCheck = false,
            title = false,
        )
        val tool = (body["tools"] as kotlinx.serialization.json.JsonArray).single().jsonObject
        assertEquals("web_search_20250305", tool["type"]?.jsonPrimitive?.content)
        assertEquals("web_search", tool["name"]?.jsonPrimitive?.content)
        assertEquals("5", tool["max_uses"]?.jsonPrimitive?.content)
        // 服务端限制：标准搜索不能与 safety_check / title 同请求
        assertFalse(body.containsKey("safety_check"))
        assertFalse(body.containsKey("title"))
    }

    @Test
    fun `usage total matches official accumulated token usage`() {
        val usage = MessageUsage(
            inputTokens = 100,
            cacheCreationInputTokens = 20,
            cacheReadInputTokens = 30,
            outputTokens = 50,
        )
        assertEquals(200, usage.total)
    }

    @Test
    fun `assistant history is sent as text block array`() {
        val message = assistantMessageParam("hello")
        assertEquals("assistant", message["role"]?.jsonPrimitive?.content)
        val content = message["content"] as kotlinx.serialization.json.JsonArray
        assertEquals("text", content.single().jsonObject["type"]?.jsonPrimitive?.content)
        assertEquals("hello", content.single().jsonObject["text"]?.jsonPrimitive?.content)
    }
}

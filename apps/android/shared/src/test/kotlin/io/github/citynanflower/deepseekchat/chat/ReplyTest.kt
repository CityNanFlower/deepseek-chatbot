package io.github.citynanflower.deepseekchat.chat

import io.github.citynanflower.deepseekchat.local.LocalMessage
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyTest {
    private fun assistant(
        status: String,
        stopReason: String? = null,
        text: String = "正文",
        prefix: Boolean = true,
        refusal: Boolean = false,
    ): LocalMessage = LocalMessage(
        id = "assistant",
        role = "assistant",
        createdAt = 0,
        prefix = prefix,
        status = status,
        stopReason = if (refusal) "refusal" else stopReason,
        blocks = listOf(
            buildJsonObject {
                put("type", "text")
                put("text", text)
            },
        ),
    )

    @Test
    fun `continue is offered only for stopped or max_tokens replies with text`() {
        assertTrue(canContinueReply(assistant("stopped")))
        assertTrue(canContinueReply(assistant("done", stopReason = "max_tokens")))
        // 正常结束不该出现「继续生成」
        assertFalse(canContinueReply(assistant("done", stopReason = "end_turn")))
        assertFalse(canContinueReply(assistant("done")))
        // 思考阶段就停止：没有可续写的前缀
        assertFalse(canContinueReply(assistant("stopped", text = "")))
        // 拒绝与带模板的错误回答不续写
        assertFalse(canContinueReply(assistant("stopped", refusal = true)))
        assertFalse(canContinueReply(assistant("stopped", prefix = false)))
    }

    @Test
    fun `pro requests omit latest_reminder while flash keeps it`() {
        val question = LocalMessage(
            id = "user",
            role = "user",
            createdAt = 0,
            content = "today?",
            latestReminder = "2026-11-28,Saturday,,App,English",
        )
        val forPro = toRequestMessages(
            history = emptyList(),
            question = question,
            supportsLatestReminder = false,
        )
        assertTrue(forPro.none { it["role"]?.jsonPrimitive?.content == "latest_reminder" })

        val forFlash = toRequestMessages(
            history = emptyList(),
            question = question,
            supportsLatestReminder = true,
        )
        assertEquals("latest_reminder", forFlash.first()["role"]?.jsonPrimitive?.content)
    }
}
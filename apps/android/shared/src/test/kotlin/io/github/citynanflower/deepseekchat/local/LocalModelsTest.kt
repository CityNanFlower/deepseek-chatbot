package io.github.citynanflower.deepseekchat.local

import io.github.citynanflower.deepseekchat.archive.PortableMessage
import io.github.citynanflower.deepseekchat.archive.PortableSession
import io.github.citynanflower.deepseekchat.archive.responseFragment
import io.github.citynanflower.deepseekchat.archive.thinkFragment
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalModelsTest {
    private fun user(id: String, parent: String?, text: String, child: String? = null) = LocalMessage(
        id = id,
        parentId = parent,
        role = "user",
        createdAt = 1_700_000_000_000,
        selectedChildId = child,
        content = text,
    )

    private fun assistant(
        id: String,
        parent: String?,
        text: String,
        thinking: String? = null,
        child: String? = null,
    ) = LocalMessage(
        id = id,
        parentId = parent,
        role = "assistant",
        createdAt = 1_700_000_001_000,
        selectedChildId = child,
        status = "done",
        prefix = false,
        blocks = buildList {
            if (thinking != null) {
                add(
                    buildJsonObject {
                        put("type", "thinking")
                        put("thinking", thinking)
                    }
                )
            }
            add(
                buildJsonObject {
                    put("type", "text")
                    put("text", text)
                }
            )
        },
    )

    @Test
    fun roundTripKeepsBranchAndExtension() {
        val session = LocalSession(
            id = "s1",
            title = "标题",
            createdAt = 1_700_000_000_000,
            updatedAt = 1_700_000_100_000,
            pinned = true,
            modeId = "create",
            createModel = "deepseek-v4-pro",
            preset = LocalPreset("p1", "预设", "你是写手"),
            genreId = "novel",
            temperature = 0.9,
            memory = "用户喜欢短句",
            messages = listOf(
                user("1", null, "第一问", child = "2"),
                assistant("2", "1", "第一答", thinking = "想一想", child = "3"),
                user("3", "2", "第二问", child = "4"),
                assistant("4", "3", "第二答A"),
                assistant("5", "3", "第二答B"),
            ),
            rootMessageId = "1",
        )

        val portable = session.toPortable()
        assertEquals(1, portable.extension?.version ?: 0)
        assertEquals(5, portable.messages.size)
        val restored = portable.toLocal()
        assertEquals("s1", restored.id)
        assertEquals("标题", restored.title)
        assertTrue(restored.pinned)
        assertEquals("create", restored.modeId)
        assertEquals("deepseek-v4-pro", restored.createModel)
        assertEquals("novel", restored.genreId)
        assertEquals(0.9, restored.temperature ?: 0.0, 0.0001)
        assertEquals("用户喜欢短句", restored.memory)
        assertEquals(5, restored.messages.size)
        assertEquals("1", restored.rootMessageId)
        val visible = restored.visibleMessages()
        assertEquals(listOf("1", "2", "3", "4"), visible.map { it.id })
        assertEquals("第一答", restored.messages.first { it.id == "2" }.blocks
            .first { it.str("type") == "text" }?.str("text"))
        assertNotNull(restored.messages.first { it.id == "2" }.blocks
            .firstOrNull { it.str("type") == "thinking" })
    }

    @Test
    fun importedUserFragmentsAndToolsAreVisible() {
        val portable = PortableSession(
            id = "official",
            title = null,
            current_message_id = 2,
            inserted_at = "2026-01-01T00:00:00.000Z",
            updated_at = "2026-01-01T00:00:01.000Z",
            messages = listOf(
                PortableMessage(
                    id = 1,
                    role = "USER",
                    status = "FINISHED",
                    inserted_at = "2026-01-01T00:00:00.000Z",
                    fragments = listOf(
                        buildJsonObject {
                            put("type", "REQUEST")
                            put("content", "你好")
                        }
                    ),
                ),
                PortableMessage(
                    id = 2,
                    parent_id = 1,
                    role = "ASSISTANT",
                    status = "FINISHED",
                    inserted_at = "2026-01-01T00:00:01.000Z",
                    fragments = listOf(thinkFragment("想"), responseFragment("你好呀")),
                ),
            ),
        )
        val local = portable.toLocal()
        assertEquals("", local.title)
        assertEquals("chat", local.modeId)
        assertEquals(2, local.messages.size)
        assertEquals("你好", local.messages[0].content)
        assertEquals("你好呀", local.messages[1].blocks.first { it.str("type") == "text" }?.str("text"))
        assertEquals(listOf("1", "2"), local.visibleMessages().map { it.id })
    }
}

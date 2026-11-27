package io.github.citynanflower.deepseekchat.archive

import io.github.citynanflower.deepseekchat.chat.toRequestMessages
import io.github.citynanflower.deepseekchat.local.LocalMessage
import io.github.citynanflower.deepseekchat.local.str
import io.github.citynanflower.deepseekchat.local.toLocal
import io.github.citynanflower.deepseekchat.local.visibleMessages
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * 归档 golden fixtures 共同验收（契约：docs/archive-portable-v3.md §6）。
 * fixtures 由 contracts/tools/make_fixtures.py 生成；Web 端在 F 组平移时读取同一批文件。
 */
class PortableFixturesTest {
    private val fixtures: File by lazy {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            val candidate = File(dir, "contracts/fixtures")
            if (candidate.isDirectory) return@lazy candidate
            dir = dir.parentFile
        }
        error("contracts/fixtures not found from ${System.getProperty("user.dir")}")
    }

    private fun fixture(name: String): File = File(fixtures, name)

    private fun read(name: String): PortableBundle = PortableArchive.readZip(fixture(name))

    @Test
    fun `official v3 sample imports sessions images and tool blocks`() {
        val bundle = read("official-v3-sample.zip")
        assertEquals(1, bundle.sessions.size)
        val session = bundle.sessions.single()
        assertEquals("官方样例", session.title)
        assertEquals(2, session.messages.size)
        assertEquals(102, session.current_message_id)
        assertEquals(1, bundle.images.size)

        val local = session.toLocal()
        assertEquals("chat", local.modeId)
        assertEquals(2, local.visibleMessages().size)
        val assistant = local.visibleMessages().last()
        val types = assistant.blocks.mapNotNull { it.str("type") }
        assertTrue("工具块要保留给来源面板: $types", types.contains("server_tool_use"))
        assertTrue(types.contains("web_search_tool_result"))
        assertTrue(types.contains("thinking"))
    }

    @Test
    fun `imported tool session can start a new turn without replaying tool blocks`() {
        val local = read("official-v3-sample.zip").sessions.single().toLocal()
        val question = LocalMessage(id = "q", role = "user", createdAt = 0, content = "再补充一点")
        val messages = toRequestMessages(
            history = local.visibleMessages(),
            question = question,
            supportsLatestReminder = false,
        )
        val assistant = messages.first { it.str("role") == "assistant" }
        val content = assistant["content"] as JsonArray
        val types = content.mapNotNull { it.jsonObject["type"]?.jsonPrimitive?.content }
        assertFalse("历史工具块不能回传: $types", types.contains("server_tool_use"))
        assertFalse(types.contains("web_search_tool_result"))
        assertTrue(content.any { it.jsonObject["text"]?.jsonPrimitive?.content?.contains("示例内容") == true })
    }

    @Test
    fun `portable extension and pinned survive import`() {
        val session = read("web-portable-v3.zip").sessions.single()
        val extension = session.extension
        assertNotNull(extension)
        assertEquals("expert", extension!!.mode_id)
        assertEquals("deepseek-v4-pro", extension.create_model)
        assertEquals("预设A", extension.preset?.name)
        assertEquals("novel", extension.genre_id)
        assertEquals(0.92, extension.temperature!!, 0.0001)
        assertEquals("长期记忆示例", extension.memory)
        assertTrue(session.pinned)

        val local = session.toLocal()
        assertEquals("expert", local.modeId)
        assertEquals("deepseek-v4-pro", local.createModel)
        assertEquals("长期记忆示例", local.memory)
        assertTrue(local.pinned)
    }

    @Test
    fun `legacy v4 top level extension is read`() {
        val session = read("legacy-v4.zip").sessions.single()
        val extension = session.extension
        assertNotNull(extension)
        assertEquals("create", extension!!.mode_id)
        assertEquals("deepseek-flash", extension.create_model)
        assertEquals("旧预设", extension.preset?.name)
        assertEquals("你是旧预设", extension.preset?.system)
        assertEquals("poetry", extension.genre_id)
        assertEquals(0.88, extension.temperature!!, 0.0001)
        assertEquals("旧版记忆", extension.memory)
    }

    @Test
    fun `write read round trip keeps sessions and extension`() {
        val original = read("web-portable-v3.zip")
        val buffer = java.io.ByteArrayOutputStream()
        PortableArchive.write(original, buffer)
        val restored = PortableArchive.read(buffer.toByteArray().inputStream())
        assertEquals(original.sessions.size, restored.sessions.size)
        val a = original.sessions.single()
        val b = restored.sessions.single()
        assertEquals(a.id, b.id)
        assertEquals(a.title, b.title)
        assertEquals(a.current_message_id, b.current_message_id)
        assertEquals(a.extension?.mode_id, b.extension?.mode_id)
        assertEquals(a.extension?.memory, b.extension?.memory)
        assertEquals(a.messages.size, b.messages.size)
    }

    @Test
    fun `broken fixtures fail with archive errors`() {
        val cases = mapOf(
            "broken-missing-manifest.zip" to "manifest",
            "broken-version.zip" to "版本",
            "broken-path-traversal.zip" to "路径",
            "broken-id-mismatch.zip" to "不一致",
            "broken-missing-current.zip" to "current_message_id",
        )
        for ((name, expected) in cases) {
            try {
                read(name)
                fail("$name should fail")
            } catch (error: PortableArchive.ArchiveException) {
                assertTrue(
                    "$name message=${error.message}",
                    error.message.orEmpty().contains(expected),
                )
            }
        }
    }
}
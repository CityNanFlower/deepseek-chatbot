package io.github.citynanflower.deepseekchat.archive

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class PortableArchiveTest {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    @Test
    fun `round trip keeps official fields and extension`() {
        val now = nowIso()
        val session = PortableSession(
            id = "session-1",
            title = "测试会话",
            pinned = true,
            current_message_id = 3,
            inserted_at = now,
            updated_at = now,
            messages = listOf(
                PortableMessage(
                    id = 1,
                    parent_id = null,
                    role = "USER",
                    status = "FINISHED",
                    inserted_at = now,
                    fragments = listOf(requestFragment("你好")),
                ),
                PortableMessage(
                    id = 2,
                    parent_id = 1,
                    role = "ASSISTANT",
                    status = "FINISHED",
                    thinking_enabled = true,
                    search_enabled = false,
                    accumulated_token_usage = 120,
                    inserted_at = now,
                    fragments = listOf(
                        thinkFragment("思考一下", 1.2),
                        responseFragment("你好，有什么可以帮你？"),
                    ),
                ),
                PortableMessage(
                    id = 3,
                    parent_id = 2,
                    role = "USER",
                    status = "FINISHED",
                    inserted_at = now,
                    fragments = listOf(requestFragment("继续")),
                ),
            ),
            extension = PortableExtension(
                mode_id = "create",
                create_model = "deepseek-flash",
                preset = PortablePreset(id = "p1", name = "大肥鱼", system = "你是小说家"),
                genre_id = "novel",
                temperature = 0.9,
                memory = "用户喜欢科幻",
                pinned = true,
            ),
        )
        val bundle = PortableBundle(
            sessions = listOf(session),
            index = listOf(
                PortableIndexEntry(
                    id = session.id,
                    title = session.title,
                    message_count = session.messages.size,
                    inserted_at = now,
                    updated_at = now,
                )
            ),
            images = emptyMap(),
        )
        val bytes = ByteArrayOutputStream().also { PortableArchive.write(bundle, it) }.toByteArray()

        // manifest 必须是 v3，且扩展不写顶层
        val sessionJson = readZipEntry(bytes, "chat_sessions/session-1.json")!!
        val root = json.parseToJsonElement(sessionJson).jsonObject
        assertEquals("3", readZipEntry(bytes, "manifest.json")!!.let {
            json.parseToJsonElement(it).jsonObject["export_format_version"]!!.jsonPrimitive.content
        })
        assertTrue(root.containsKey(EXTENSION_KEY))
        assertNull(root["mode_id"])

        val decoded = PortableArchive.read(ByteArrayInputStream(bytes))
        val restored = decoded.sessions.single()
        assertEquals("测试会话", restored.title)
        assertEquals(true, restored.pinned)
        assertEquals(3, restored.visibleMessages().size)
        assertEquals("create", restored.extension?.mode_id)
        assertEquals("大肥鱼", restored.extension?.preset?.name)
        assertEquals(0.9, restored.extension?.temperature ?: 0.0, 0.0001)
        assertEquals("用户喜欢科幻", restored.extension?.memory)
        assertEquals("你好，有什么可以帮你？", restored.messages[1].responseText())
        assertEquals("思考一下", restored.messages[1].thinkingText())
    }

    @Test
    fun `official v3 without extension imports`() {
        val bytes = buildZip(
            manifest = 3,
            sessionJson = """
                {
                  "id":"official-1","title":"官方会话","pinned":false,
                  "current_message_id":2,"inserted_at":"2026-11-17T00:00:00.000Z",
                  "updated_at":"2026-11-17T00:00:01.000Z",
                  "messages":[
                    {"id":1,"parent_id":null,"role":"USER","status":"FINISHED","thinking_enabled":false,"search_enabled":false,"accumulated_token_usage":0,"inserted_at":"2026-11-17T00:00:00.000Z","fragments":[{"type":"REQUEST","content":"hi"}]},
                    {"id":2,"parent_id":1,"role":"ASSISTANT","status":"FINISHED","thinking_enabled":false,"search_enabled":false,"accumulated_token_usage":10,"inserted_at":"2026-11-17T00:00:01.000Z","fragments":[{"type":"RESPONSE","content":"hello"}]}
                  ]
                }
            """.trimIndent(),
        )
        val decoded = PortableArchive.read(ByteArrayInputStream(bytes)).sessions.single()
        assertEquals("官方会话", decoded.title)
        assertNull(decoded.extension)
        assertEquals("hello", decoded.messages[1].responseText())
    }

    @Test
    fun `legacy v4 top-level extension is read`() {
        val bytes = buildZip(
            manifest = 4,
            sessionJson = """
                {
                  "id":"legacy-1","title":"旧版","pinned":false,
                  "current_message_id":1,"inserted_at":"2026-11-17T00:00:00.000Z",
                  "updated_at":"2026-11-17T00:00:01.000Z",
                  "mode_id":"create","create_model":"deepseek-flash",
                  "preset_name":"大肥鱼","preset_system":"你是小说家",
                  "genre_id":"novel","temperature":0.88,"memory":"旧记忆",
                  "messages":[
                    {"id":1,"parent_id":null,"role":"USER","status":"FINISHED","thinking_enabled":false,"search_enabled":false,"accumulated_token_usage":0,"inserted_at":"2026-11-17T00:00:00.000Z","fragments":[{"type":"REQUEST","content":"hi"}]}
                  ]
                }
            """.trimIndent(),
        )
        val decoded = PortableArchive.read(ByteArrayInputStream(bytes)).sessions.single()
        assertEquals("create", decoded.extension?.mode_id)
        assertEquals("大肥鱼", decoded.extension?.preset?.name)
        assertEquals(0.88, decoded.extension?.temperature ?: 0.0, 0.0001)
        assertEquals("旧记忆", decoded.extension?.memory)
    }

    @Test(expected = PortableArchive.ArchiveException::class)
    fun `rejects path traversal`() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("../evil.json"))
            zip.write("{}".toByteArray())
            zip.closeEntry()
        }
        PortableArchive.read(ByteArrayInputStream(out.toByteArray()))
    }

    private fun readZipEntry(bytes: ByteArray, name: String): String? {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: return null
                val data = zip.readBytes().decodeToString()
                if (entry.name == name) return data
                zip.closeEntry()
            }
        }
    }

    private fun buildZip(manifest: Int, sessionJson: String): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun put(name: String, text: String) {
                val bytes = text.encodeToByteArray()
                val entry = ZipEntry(name)
                entry.size = bytes.size.toLong()
                entry.compressedSize = bytes.size.toLong()
                val crc = java.util.zip.CRC32().also { it.update(bytes) }
                entry.crc = crc.value
                zip.putNextEntry(entry)
                zip.write(bytes)
                zip.closeEntry()
            }
            zip.setMethod(ZipOutputStream.STORED)
            put("manifest.json", """{"export_format_version":$manifest}""")
            put("chat_sessions/${if (manifest == 4) "legacy-1" else "official-1"}.json", sessionJson)
            put(
                "chat_session_index.json",
                """[{"id":"x","title":null,"pinned":false,"message_count":1,"inserted_at":"2026-11-17T00:00:00.000Z","updated_at":"2026-11-17T00:00:00.000Z"}]""",
            )
        }
        return out.toByteArray()
    }
}

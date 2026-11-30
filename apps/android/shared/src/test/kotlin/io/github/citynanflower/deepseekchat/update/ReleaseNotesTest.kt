package io.github.citynanflower.deepseekchat.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {

    private val body = """
        intro
        <!-- lang:zh -->
        ## 新增功能
        - 自动检查更新
        ## 体验优化
        - 朗读缓存
        <!-- /lang:zh -->

        <!-- lang:en -->
        ## New features
        - Automatic updates
        ## Improvements
        - Read-aloud cache
        <!-- /lang:en -->
        outro
    """.trimIndent()

    @Test
    fun picksChineseSection() {
        val notes = localizedReleaseNotes(body, "zh")
        assertTrue(notes.contains("## 新增功能"))
        assertTrue(notes.contains("## 体验优化"))
        assertTrue(!notes.contains("New features"))
        assertTrue(!notes.contains("intro"))
    }

    @Test
    fun picksEnglishSection() {
        val notes = localizedReleaseNotes(body, "en")
        assertTrue(notes.contains("## New features"))
        assertTrue(notes.contains("## Improvements"))
        assertTrue(!notes.contains("新增功能"))
    }

    @Test
    fun fallsBackToOtherLanguageWhenMissing() {
        val onlyZh = "<!-- lang:zh -->\n## 新增功能\n- A\n<!-- /lang:zh -->"
        assertEquals("## 新增功能\n- A", localizedReleaseNotes(onlyZh, "en"))
    }

    @Test
    fun keepsPlainBodyForOldReleases() {
        val plain = "## 更新\n- 内容"
        assertEquals(plain, localizedReleaseNotes(plain, "en"))
    }

    @Test
    fun handlesLanguageTagCaseInsensitively() {
        val mixed = "<!-- LANG:EN -->\n## Improvements\n- A\n<!-- /LANG:EN -->"
        assertTrue(localizedReleaseNotes(mixed, "en").contains("## Improvements"))
    }
}

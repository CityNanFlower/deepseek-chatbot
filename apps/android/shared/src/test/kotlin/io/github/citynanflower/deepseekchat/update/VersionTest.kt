package io.github.citynanflower.deepseekchat.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    @Test
    fun newerPatchAndMinorAndMajor() {
        assertTrue(isNewerVersion("0.1.1", "0.1.0"))
        assertTrue(isNewerVersion("0.2.0", "0.1.9"))
        assertTrue(isNewerVersion("1.0.0", "0.9.9"))
        assertFalse(isNewerVersion("0.1.0", "0.1.0"))
        assertFalse(isNewerVersion("0.1.0", "0.1.1"))
    }

    @Test
    fun vPrefixAndWhitespace() {
        assertTrue(isNewerVersion("v0.2.0", "0.1.0"))
        assertTrue(isNewerVersion("  v0.2.0  ", "0.1.0"))
    }

    @Test
    fun prereleaseOrdering() {
        assertTrue(isNewerVersion("0.2.0", "0.2.0-rc.1"))
        assertTrue(isNewerVersion("0.2.0-rc.1", "0.2.0-beta.1"))
        assertTrue(isNewerVersion("0.2.0-beta.1", "0.2.0-alpha.2"))
        assertTrue(isNewerVersion("0.2.0-alpha.2", "0.2.0-alpha.1"))
        assertFalse(isNewerVersion("0.2.0-alpha.1", "0.2.0-alpha.2"))
        assertFalse(isNewerVersion("0.2.0-rc.1", "0.2.0"))
    }

    @Test
    fun debugSuffixIsPrerelease() {
        // debug 包 versionName 为 0.1.0-debug：同版本正式版应视为更新
        assertTrue(isNewerVersion("0.1.0", "0.1.0-debug"))
        assertFalse(isNewerVersion("0.1.0-debug", "0.1.0"))
    }

    @Test
    fun malformedVersionDoesNotNotify() {
        assertFalse(isNewerVersion("latest", "0.1.0"))
        assertFalse(isNewerVersion("0.1.0", "dev"))
        assertFalse(isNewerVersion("", "0.1.0"))
    }
}

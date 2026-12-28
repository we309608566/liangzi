package com.ybmir2.preview.logic

import org.junit.Assert.fail
import org.junit.Test

class AssetFileNameTest {
    @Test fun acceptsWilAndWixCaseInsensitively() {
        AssetFileName.requireSupported("Hum.WIL")
        AssetFileName.requireSupported("Magic.wix")
    }

    @Test fun rejectsBlankNames() {
        assertRejected("")
        assertRejected("   ")
    }

    @Test fun rejectsPathTraversalAndSeparators() {
        assertRejected("../Hum.wil")
        assertRejected("folder/Hum.wil")
        assertRejected("folder\\\\Hum.wil")
        assertRejected(".")
        assertRejected("..")
    }

    @Test fun rejectsUnsupportedExtensions() {
        assertRejected("Hum.png")
        assertRejected("Hum")
    }

    private fun assertRejected(name: String) {
        try {
            AssetFileName.requireSupported(name)
            fail("Expected '$name' to be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected validation failure.
        }
    }
}

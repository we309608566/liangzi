package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class OriginalAnimConfigTest {
    @Test fun preservesConfiguredHumAndMagicGroupRanges() {
        val hum = OriginalAnimConfig.groupsForLibrary("Hum.wil")
        assertEquals(12, hum.size)
        assertEquals(0, hum.first().startIndex)
        assertEquals(6, hum[1].startIndex)
        assertEquals(48, hum[8].startIndex)
        assertEquals(65, hum.last().startIndex)
        assertEquals(8, hum.last().frameCount)

        val effects = OriginalAnimConfig.groupsForLibrary("Prguse.wil")
        assertEquals(16, effects.size)
        assertEquals(0, effects.first().startIndex)
        assertEquals(130, effects.last().startIndex)
        assertEquals(9, effects.last().frameCount)
    }
}

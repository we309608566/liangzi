package com.ybmir2.preview.logic

import org.junit.Assert.*
import org.junit.Test

class HumBubbleShieldResolverTest {
    @Test fun inactiveStateDoesNotDrawBubble() {
        assertNull(HumBubbleShieldResolver.resolve(false, false, 0, 0))
    }

    @Test fun struckActionUsesThreeStruckFrames() {
        for (frame in 0..2) {
            val ref = HumBubbleShieldResolver.resolve(true, true, frame, 8)!!
            assertEquals(3900 + frame, ref.frameIndex)
            assertEquals("WMagicImages", ref.libraryKey)
        }
    }

    @Test fun otherStatesUseGeneralThreeFrameCycle() {
        for (count in 0..5) {
            val ref = HumBubbleShieldResolver.resolve(true, false, 0, count)!!
            assertEquals(3890 + count % 3, ref.frameIndex)
        }
        val afterStruckWindow = HumBubbleShieldResolver.resolve(true, true, 3, 4)!!
        assertEquals(3891, afterStruckWindow.frameIndex)
    }
}

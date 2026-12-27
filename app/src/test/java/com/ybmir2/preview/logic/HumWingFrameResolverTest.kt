package com.ybmir2.preview.logic

import org.junit.Assert.*
import org.junit.Test

class HumWingFrameResolverTest {
    @Test fun directionalWingFramesUseEightFrameStrideBeforeActorFrame64() {
        val ref = HumWingFrameResolver.resolve(2, 3, 20, 5)!!
        assertEquals("WHumWingImages", ref.libraryKey)
        assertEquals(600 + 3 * 8 + 5, ref.frameIndex)
        assertEquals(HumWingFrameResolver.Placement.BEHIND_ACTOR, ref.placement)
    }
    @Test fun wingFrameUsesActorFrameAtAndAfter64() {
        val ref = HumWingFrameResolver.resolve(3, 7, 80, 0)!!
        assertEquals(1200 + 80, ref.frameIndex)
        assertEquals(HumWingFrameResolver.Placement.FRONT_ACTOR, ref.placement)
    }
    @Test fun feature50UsesEffectLibraryAndSpecialOffsetAndClock() {
        val ref = HumWingFrameResolver.resolve(50, 2, 536, 19)!!
        assertEquals("WEffectImg", ref.libraryKey)
        assertEquals(371, ref.frameIndex)
        assertEquals(HumWingFrameResolver.Placement.SPECIAL_EFFECT_OVERLAY, ref.placement)
        assertEquals(100, ref.frameTimeMs)
        assertNull(HumWingFrameResolver.resolve(50, 2, 537, 0))
        assertNull(HumWingFrameResolver.resolve(50, 2, 536, 20))
    }
    @Test fun invalidFeatureDirectionAndFrameAreRejected() {
        assertNull(HumWingFrameResolver.resolve(0, 0, 0, 0))
        assertNull(HumWingFrameResolver.resolve(1, 8, 0, 0))
        assertNull(HumWingFrameResolver.resolve(1, 0, 600, 0))
        assertNull(HumWingFrameResolver.resolve(1, 0, 0, 8))
    }
}

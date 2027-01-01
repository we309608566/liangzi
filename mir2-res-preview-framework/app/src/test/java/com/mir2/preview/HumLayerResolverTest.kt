package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HumLayerResolverTest {
    @Test
    fun resolvesDressBodyFrameFromTheOriginal600FrameSlot() {
        assertEquals(1200 + 317, HumLayerResolver.bodyFrameIndex(2, 317, 24))
        assertEquals(14395, HumLayerResolver.bodyFrameIndex(23, 595, 24))
        assertNull(HumLayerResolver.bodyFrameIndex(24, 0, 24))
        assertNull(HumLayerResolver.bodyFrameIndex(0, 600, 24))
    }

    @Test
    fun resolvesHairFrameByStyleSexAndCurrentHumFrame() {
        assertEquals(1200 + 317, HumLayerResolver.hairFrameIndex(1, 0, 317, 3))
        assertEquals(1800 + 317, HumLayerResolver.hairFrameIndex(1, 1, 317, 3))
        assertEquals(2400 + 595, HumLayerResolver.hairFrameIndex(2, 0, 595, 3))
        assertEquals(3000 + 595, HumLayerResolver.hairFrameIndex(2, 1, 595, 3))
    }

    @Test
    fun hairStyleZeroMeansNoHairAndInvalidInputsAreRejected() {
        assertNull(HumLayerResolver.hairFrameIndex(0, 0, 0, 3))
        assertNull(HumLayerResolver.hairFrameIndex(3, 0, 0, 3))
        assertNull(HumLayerResolver.hairFrameIndex(1, 2, 0, 3))
        assertNull(HumLayerResolver.hairFrameIndex(1, 0, 600, 3))
    }
}

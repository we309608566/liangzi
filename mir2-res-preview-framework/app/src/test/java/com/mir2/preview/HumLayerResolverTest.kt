package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HumLayerResolverTest {
    @Test
    fun resolvesBodyFramesInsideTheVerifiedFirstHumLibrary() {
        assertEquals(1200 + 317, HumLayerResolver.bodyFrameIndex(2, 317, 24))
        assertEquals(14395, HumLayerResolver.bodyFrameIndex(23, 595, 24))
        assertNull(HumLayerResolver.bodyFrameIndex(24, 0, 24))
        assertNull(HumLayerResolver.bodyFrameIndex(0, 600, 24))
        assertNull(HumLayerResolver.bodyFrameIndex(24, 0, 200))
    }

    @Test
    fun resolvesHairByThePrimary920FrameFeatureStrideWithoutSexBias() {
        assertEquals(920 + 317, HumLayerResolver.hairFrameIndex(1, 317, 3))
        assertEquals(1840 + 595, HumLayerResolver.hairFrameIndex(2, 595, 3))
        assertEquals(0, HumLayerResolver.hairFrameIndex(0, 0, 3))
        assertNull(HumLayerResolver.hairFrameIndex(3, 0, 3))
        assertNull(HumLayerResolver.hairFrameIndex(1, 600, 3))
    }
}

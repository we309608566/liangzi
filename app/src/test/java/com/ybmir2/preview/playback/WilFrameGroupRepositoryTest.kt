package com.ybmir2.preview.playback

import com.ybmir2.preview.index.NativeFrame
import org.junit.Assert.*
import org.junit.Test

class WilFrameGroupRepositoryTest {
    private class FakeDecoder(
        private val count: Int = 100,
        private val failAt: Int? = null,
        private val bytesPerFrame: Int = 4
    ) : WilFrameDecoder {
        val decoded = mutableListOf<Int>()

        override fun frameCount(wilPath: String, wixPath: String): Int = count

        override fun decodeFrame(wilPath: String, wixPath: String, rawIndex: Int): NativeFrame? {
            decoded += rawIndex
            if (rawIndex == failAt) return null
            return NativeFrame(1, 1, rawIndex, -rawIndex, ByteArray(bytesPerFrame) { rawIndex.toByte() })
        }
    }

    @Test fun decodesOnlyExplicitNonContiguousIndicesAndDeduplicatesRepeatedRawIndex() {
        val decoder = FakeDecoder()
        val repository = WilFrameGroupRepository("Hum.wil", "Hum.wix", decoder = decoder)
        val action = MirActionSpec(listOf(7, 2, 7, 19), frameDelayMs = 80, loop = true)
        try {
            assertTrue(repository.preloadActionGroup(0, action).get())
            assertEquals(listOf(7, 2, 19), decoder.decoded)
            val first = repository.frameForAction(action, 7)
            assertNotNull(first)
            assertSame(first, repository.frameForAction(action, 7))
            assertNotNull(repository.frameForAction(action, 2))
            assertNotNull(repository.frameForAction(action, 19))
            assertNull(repository.frameForAction(action, 8))
        } finally {
            repository.close()
        }
    }

    @Test fun repeatedPreloadReusesCachedActionWithoutDecodingAgain() {
        val decoder = FakeDecoder()
        val repository = WilFrameGroupRepository("Hum.wil", "Hum.wix", decoder = decoder)
        val action = MirActionSpec(listOf(4, 9, 15), frameDelayMs = 80, loop = true)
        try {
            assertTrue(repository.preloadActionGroup(1, action).get())
            assertTrue(repository.preloadActionGroup(1, action).get())
            assertEquals(listOf(4, 9, 15), decoder.decoded)
            assertEquals(12L, repository.memoryBytes())
        } finally {
            repository.close()
        }
    }

    @Test fun sameFramesWithDifferentBlendModesDecodeAndReturnDistinctSprites() {
        val decoder = FakeDecoder()
        val repository = WilFrameGroupRepository("Hum.wil", "Hum.wix", decoder = decoder)
        val action = MirActionSpec(listOf(4, 9), frameDelayMs = 80, loop = true)
        try {
            assertTrue(repository.preloadActionGroup(1, action, blendMode = 0).get())
            assertTrue(repository.preloadActionGroup(1, action, blendMode = 1).get())
            val normal = repository.frameForAction(action, 4, blendMode = 0)
            val additive = repository.frameForAction(action, 4, blendMode = 1)
            assertNotNull(normal)
            assertNotNull(additive)
            assertNotSame(normal, additive)
            assertEquals(0, normal!!.blendMode)
            assertEquals(1, additive!!.blendMode)
            assertEquals(listOf(4, 9, 4, 9), decoder.decoded)
        } finally {
            repository.close()
        }
    }

    @Test fun actionRenderMetadataIsPreservedAndPartOfCacheIdentity() {
        val decoder = FakeDecoder()
        val repository = WilFrameGroupRepository("Hum.wil", "Hum.wix", decoder = decoder)
        val action = MirActionSpec(listOf(4, 9), frameDelayMs = 80, loop = true)
        try {
            assertTrue(repository.preloadActionGroup(1, action, blendMode = 0, layer = 3, hotspotOffsetX = 12, hotspotOffsetY = -7).get())
            val sprite = repository.frameForAction(action, 4, blendMode = 0, layer = 3, hotspotOffsetX = 12, hotspotOffsetY = -7)
            assertNotNull(sprite)
            assertEquals(3, sprite!!.layer)
            assertEquals(12, sprite.hotspotOffsetX)
            assertEquals(-7, sprite.hotspotOffsetY)
            assertNull(repository.frameForAction(action, 4, blendMode = 0, layer = 3, hotspotOffsetX = 0, hotspotOffsetY = 0))
        } finally {
            repository.close()
        }
    }

    @Test fun rejectsOutOfRangeIndexBeforeCallingDecoder() {
        val decoder = FakeDecoder(count = 10)
        val repository = WilFrameGroupRepository("Hum.wil", "Hum.wix", decoder = decoder)
        try {
            val action = MirActionSpec(listOf(2, 10), frameDelayMs = 80, loop = true)
            assertFalse(repository.preloadActionGroup(0, action).get())
            assertTrue(decoder.decoded.isEmpty())
            assertNull(repository.frameForAction(action, 2))
        } finally {
            repository.close()
        }
    }

    @Test fun decodeFailureDoesNotPublishPartialActionGroup() {
        val decoder = FakeDecoder(failAt = 3)
        val released = mutableListOf<com.ybmir2.preview.renderer.GLSprite>()
        val repository = WilFrameGroupRepository(
            "Hum.wil", "Hum.wix",
            onSpritesEvicted = { released += it },
            decoder = decoder
        )
        try {
            val action = MirActionSpec(listOf(1, 3, 5), frameDelayMs = 80, loop = true)
            assertFalse(repository.preloadActionGroup(0, action).get())
            assertNull(repository.frameForAction(action, 1))
            assertNull(repository.frameForAction(action, 3))
            assertEquals(1, released.size)
            assertEquals(4L, released.single().byteWeight)
        } finally {
            repository.close()
        }
    }

    @Test fun repeatedFrameReferencesAreCountedOnceAgainstMemoryBudget() {
        val decoder = FakeDecoder(bytesPerFrame = 4)
        val repository = WilFrameGroupRepository(
            "Hum.wil", "Hum.wix",
            cacheBudgetBytes = 4,
            decoder = decoder
        )
        try {
            val action = MirActionSpec(listOf(6, 6, 6), frameDelayMs = 80, loop = true)
            assertTrue(repository.preloadActionGroup(0, action).get())
            assertEquals(listOf(6), decoder.decoded)
            assertEquals(4L, repository.memoryBytes())
        } finally {
            repository.close()
        }
    }

    @Test fun rejectsUniqueFramesThatExceedConfiguredBudget() {
        val decoder = FakeDecoder(bytesPerFrame = 4)
        val released = mutableListOf<com.ybmir2.preview.renderer.GLSprite>()
        val repository = WilFrameGroupRepository(
            "Hum.wil", "Hum.wix",
            onSpritesEvicted = { released += it },
            cacheBudgetBytes = 7,
            decoder = decoder
        )
        try {
            val action = MirActionSpec(listOf(6, 8), frameDelayMs = 80, loop = true)
            assertFalse(repository.preloadActionGroup(0, action).get())
            assertEquals(listOf(6, 8), decoder.decoded)
            assertEquals(0L, repository.memoryBytes())
            assertNull(repository.frameForAction(action, 6))
            assertEquals(2, released.size)
            assertEquals(8L, released.sumOf { it.byteWeight })
        } finally {
            repository.close()
        }
    }
}

package com.ybmir2.preview.playback

import com.ybmir2.preview.resource.FrameGroupDef
import com.ybmir2.preview.resource.SpriteFrame
import com.ybmir2.preview.resource.SpriteSession
import org.junit.Assert.*
import org.junit.Test

class AnimationGroupFrameCacheTest {
    private class FakeSession : SpriteSession() {
        var decoded = 0
        override fun decodeFrame(wilKey: String, frameIndex: Int, maxBytes: Long): SpriteFrame? {
            decoded++
            return SpriteFrame(8, 8, ByteArray(8 * 8 * 4))
        }
    }
    @Test fun defaultBudgetIs32MiB() {
        assertEquals(32L * 1024 * 1024, AnimationGroupFrameCache(FakeSession()).getBudget())
    }
    @Test fun fiveGroupWindowAndBudget() {
        val session = FakeSession()
        val cache = AnimationGroupFrameCache(session, 32 * 1024L)
        val groups = (0..8).map { FrameGroupDef(it, "g$it", "a.wil", it * 2, 2, 100, 0) }
        cache.setCenterGroupIndex(groups, 4)
        assertEquals(10, session.decoded)
        assertTrue(cache.getUsedBytes() <= cache.getBudget())
    }
    @Test fun repeatedWindowDoesNotDecodeAgain() {
        val session = FakeSession()
        val cache = AnimationGroupFrameCache(session)
        val groups = listOf(FrameGroupDef(0, "g", "a.wil", 0, 2, 100, 0))
        cache.setCenterGroupIndex(groups, 0)
        cache.setCenterGroupIndex(groups, 0)
        assertEquals(2, session.decoded)
    }
    @Test fun frameReferenceCountIsBalanced() {
        val frame = SpriteFrame(4, 4, ByteArray(64))
        frame.retain(); assertEquals(1, frame.refCount)
        frame.release(); assertEquals(0, frame.refCount)
    }
}

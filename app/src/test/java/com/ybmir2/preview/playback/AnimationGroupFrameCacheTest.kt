package com.ybmir2.preview.playback

import com.ybmir2.preview.resource.FrameGroupDef
import com.ybmir2.preview.resource.SpriteFrame
import com.ybmir2.preview.resource.SpriteSession
import org.junit.Assert.*
import org.junit.Test

class AnimationGroupFrameCacheTest {
    private class FakeSession : SpriteSession() {
        var decoded = 0
        var released = 0
        var failAtFrameIndex: Int? = null
        var ignoreBudget = false
        override fun decodeFrame(wilKey: String, frameIndex: Int, maxBytes: Long): SpriteFrame? {
            decoded++
            if (frameIndex == failAtFrameIndex) return null
            val frame = SpriteFrame(8, 8, ByteArray(8 * 8 * 4))
            return if (ignoreBudget) frame else frame.takeIf { it.byteSize() <= maxBytes }
        }
        override fun releaseFrame(frame: SpriteFrame) { released++ }
    }

    @Test fun defaultBudgetIs32MiB() {
        assertEquals(32L * 1024 * 1024, AnimationGroupFrameCache(FakeSession()).getBudget())
    }

    @Test fun cacheRejectsAndReleasesDecoderFrameLargerThanRemainingBudget() {
        val session = FakeSession().apply { ignoreBudget = true }
        val frameBytes = 8L * 8L * 4L
        val warnings = mutableListOf<String>()
        val cache = AnimationGroupFrameCache(session, frameBytes - 1) { warnings += it }
        val groups = listOf(FrameGroupDef(0, "g", "a.wil", 0, 1, 100, 0))

        cache.setCenterGroupIndex(groups, 0)

        assertEquals(1, session.decoded)
        assertEquals(1, session.released)
        assertEquals(0L, cache.getUsedBytes())
        assertNull(cache.acquireFrame("a.wil", 0))
        // A null decode cannot distinguish an invalid frame from a decoder-side size rejection.
        assertTrue(warnings.any { it.contains("frame exceeds remaining cache budget") })
        assertTrue(warnings.any { it.contains("decoded frame exceeds current free budget") })
    }

    @Test fun fiveGroupWindowAndBudget() {
        val session = FakeSession()
        val cache = AnimationGroupFrameCache(session, 32 * 1024L)
        val groups = (0..8).map { FrameGroupDef(it, "g$it", "a.wil", it * 2, 2, 100, 0) }
        cache.setCenterGroupIndex(groups, 4)
        assertEquals(10, session.decoded)
        assertTrue(cache.getUsedBytes() <= cache.getBudget())
    }

    @Test fun oversizedWindowLoadsMissingFramesLazilyWithLruEviction() {
        val session = FakeSession()
        val frameBytes = 8L * 8L * 4L
        val cache = AnimationGroupFrameCache(session, frameBytes * 2)
        val groups = (0..3).map { FrameGroupDef(it, "g$it", "a.wil", it, 1, 100, 0) }

        cache.setCenterGroupIndex(groups, 0)
        assertEquals(2, session.decoded)
        assertEquals(frameBytes * 2, cache.getUsedBytes())

        // Touch frame 0 so frame 1 becomes the least-recently-used entry.
        val current = cache.acquireFrame("a.wil", 0)
        assertNotNull(current)
        cache.releaseFrame("a.wil", 0)

        val lazy = cache.acquireFrame("a.wil", 2)
        assertNotNull("frame outside the eager prefix should decode on demand", lazy)
        assertEquals(3, session.decoded)
        assertEquals(frameBytes * 2, cache.getUsedBytes())
        assertNotNull("recently used frame 0 must survive LRU eviction", cache.acquireFrame("a.wil", 0))
        cache.releaseFrame("a.wil", 0)
        cache.releaseFrame("a.wil", 2)
        assertTrue(cache.getUsedBytes() <= cache.getBudget())
    }

    @Test fun sharedFramesAcrossGroupsAreDecodedAndCountedOnce() {
        val session = FakeSession()
        val cache = AnimationGroupFrameCache(session)
        val groups = listOf(
            FrameGroupDef(0, "first", "a.wil", 0, 2, 100, 0),
            FrameGroupDef(1, "second", "a.wil", 1, 2, 100, 0)
        )

        cache.setCenterGroupIndex(groups, 0)

        assertEquals(3, session.decoded)
        assertEquals(3L * 8L * 8L * 4L, cache.getUsedBytes())
    }

    @Test fun explicitCompositionMembersJoinWindowWithoutBypassingBudget() {
        val session = FakeSession()
        val frameBytes = 8L * 8L * 4L
        val cache = AnimationGroupFrameCache(session, frameBytes * 5)
        val groups = (0..8).map { FrameGroupDef(it, "g$it", "a.wil", it, 1, 100, 0) }

        cache.setCenterGroupIndex(groups, 0, setOf(8))

        assertTrue(cache.getUsedBytes() <= cache.getBudget())
        assertNotNull("distant explicit composition member must be active", cache.acquireFrame("a.wil", 8))
        cache.releaseFrame("a.wil", 8)
        assertTrue(cache.getUsedBytes() <= cache.getBudget())
        assertNull("unrelated group outside center window and explicit members stays inactive",
            cache.acquireFrame("a.wil", 5))
    }

    @Test fun failedRawIndexDoesNotPreventLaterFramesFromPreloading() {
        val session = FakeSession().apply { failAtFrameIndex = 1 }
        val warnings = mutableListOf<String>()
        val cache = AnimationGroupFrameCache(session, warningLogger = { warnings += it })
        val groups = listOf(FrameGroupDef(0, "g", "a.wil", 0, 3, 100, 0))

        cache.setCenterGroupIndex(groups, 0)

        assertEquals(2, session.decoded)
        assertEquals(2L * 8L * 8L * 4L, cache.getUsedBytes())
        assertNotNull("raw frame after the invalid entry should still be preloaded", cache.acquireFrame("a.wil", 2))
        cache.releaseFrame("a.wil", 2)
        assertTrue(warnings.any { it.contains("preload skipped unavailable frame") })
    }

    @Test fun repeatedWindowDoesNotDecodeAgain() {
        val session = FakeSession()
        val cache = AnimationGroupFrameCache(session)
        val groups = listOf(FrameGroupDef(0, "g", "a.wil", 0, 2, 100, 0))
        cache.setCenterGroupIndex(groups, 0)
        cache.setCenterGroupIndex(groups, 0)
        assertEquals(2, session.decoded)
    }

    @Test fun fullBudgetWindowCanSlideByEvictingObsoleteUnleasedFrames() {
        val session = FakeSession()
        val frameBytes = 8L * 8L * 4L
        val cache = AnimationGroupFrameCache(session, frameBytes * 5)
        val groups = (0..6).map { FrameGroupDef(it, "g$it", "a.wil", it, 1, 100, 0) }

        cache.setCenterGroupIndex(groups, 2)
        assertEquals(frameBytes * 5, cache.getUsedBytes())
        assertEquals(5, session.decoded)

        cache.setCenterGroupIndex(groups, 3)
        assertEquals(6, session.decoded)
        assertEquals(frameBytes * 5, cache.getUsedBytes())
        assertTrue(cache.getUsedBytes() <= cache.getBudget())
        assertNull(cache.acquireFrame("a.wil", 0))
        val loadedFive = cache.acquireFrame("a.wil", 5)
        assertNotNull(loadedFive)
        cache.releaseFrame("a.wil", 5)
    }

    @Test fun failedPreloadKeepsAlreadyLoadedFramesWithinBudgetAndReportsPartialRetention() {
        val session = FakeSession()
        val frameBytes = 8L * 8L * 4L
        val warnings = mutableListOf<String>()
        val cache = AnimationGroupFrameCache(session, frameBytes * 6) { warnings += it }
        val groups = (0..6).map { FrameGroupDef(it, "g$it", "a.wil", it, 1, 100, 0) }

        cache.setCenterGroupIndex(groups, 2)
        assertEquals(frameBytes * 5, cache.getUsedBytes())

        session.failAtFrameIndex = 5
        cache.setCenterGroupIndex(groups, 3)

        assertEquals(frameBytes * 4, cache.getUsedBytes())
        assertTrue(cache.getUsedBytes() <= cache.getBudget())
        assertNull(cache.acquireFrame("a.wil", 0))
        for (index in 1..4) {
            val retained = cache.acquireFrame("a.wil", index)
            assertNotNull("previously loaded frame $index should remain available", retained)
            cache.releaseFrame("a.wil", index)
        }
        assertNull(cache.acquireFrame("a.wil", 5))
        assertEquals(0, warnings.count { it.contains("remaining frames will be decoded lazily") })
        assertTrue(warnings.any { it.contains("decode unavailable") })
    }

    @Test fun failedPreloadStillReleasesLeaseOutsideRequestedWindowWhenReturned() {
        val session = FakeSession()
        val frameBytes = 8L * 8L * 4L
        val cache = AnimationGroupFrameCache(session, frameBytes * 6) { }
        val groups = (0..6).map { FrameGroupDef(it, "g$it", "a.wil", it, 1, 100, 0) }

        cache.setCenterGroupIndex(groups, 2)
        val obsolete = cache.acquireFrame("a.wil", 0)
        assertNotNull(obsolete)
        session.failAtFrameIndex = 5

        cache.setCenterGroupIndex(groups, 3)
        assertEquals(frameBytes * 5, cache.getUsedBytes())
        assertEquals(1, obsolete!!.refCount)

        cache.releaseFrame("a.wil", 0)

        assertEquals(0, obsolete.refCount)
        assertEquals(frameBytes * 4, cache.getUsedBytes())
        assertEquals(1, session.released)
        assertNull(cache.acquireFrame("a.wil", 0))
    }

    @Test fun leasedOldFramePreventsOverBudgetSlideAndSurvives() {
        val session = FakeSession()
        val frameBytes = 8L * 8L * 4L
        val cache = AnimationGroupFrameCache(session, frameBytes * 5) { }
        val groups = (0..6).map { FrameGroupDef(it, "g$it", "a.wil", it, 1, 100, 0) }

        cache.setCenterGroupIndex(groups, 2)
        val leased = cache.acquireFrame("a.wil", 0)
        assertNotNull(leased)
        cache.setCenterGroupIndex(groups, 3)
        assertEquals(frameBytes * 5, cache.getUsedBytes())
        assertEquals(1, leased!!.refCount)
        // Existing lease is pinned; an unleased LRU entry may be evicted to load frame 5.
        assertNull(cache.acquireFrame("a.wil", 0))
        val loadedFiveDuringLease = cache.acquireFrame("a.wil", 5)
        assertNotNull(loadedFiveDuringLease)
        cache.releaseFrame("a.wil", 5)

        cache.releaseFrame("a.wil", 0)
        cache.setCenterGroupIndex(groups, 3)
        assertEquals(frameBytes * 5, cache.getUsedBytes())
        val loadedFive = cache.acquireFrame("a.wil", 5)
        assertNotNull(loadedFive)
        cache.releaseFrame("a.wil", 5)
        assertTrue(cache.getUsedBytes() <= cache.getBudget())
    }

    @Test fun obsoleteLeaseIsReleasedWhenReturnedAfterSuccessfulWindowSlide() {
        val session = FakeSession()
        val frameBytes = 8L * 8L * 4L
        val cache = AnimationGroupFrameCache(session, frameBytes * 6)
        val groups = (0..6).map { FrameGroupDef(it, "g$it", "a.wil", it, 1, 100, 0) }

        cache.setCenterGroupIndex(groups, 2)
        val oldFrame = cache.acquireFrame("a.wil", 0)
        assertNotNull(oldFrame)

        cache.setCenterGroupIndex(groups, 3)
        assertEquals(frameBytes * 6, cache.getUsedBytes())
        assertEquals(0, session.released)

        cache.releaseFrame("a.wil", 0)

        assertEquals(1, session.released)
        assertEquals(frameBytes * 5, cache.getUsedBytes())
        assertNull(cache.acquireFrame("a.wil", 0))
    }

    @Test fun emptyWindowReleasesOutstandingLeaseWhenReturned() {
        val session = FakeSession()
        val cache = AnimationGroupFrameCache(session)
        val groups = listOf(FrameGroupDef(0, "g", "a.wil", 0, 1, 100, 0))
        cache.setCenterGroupIndex(groups, 0)
        val frame = cache.acquireFrame("a.wil", 0)
        assertNotNull(frame)

        cache.setCenterGroupIndex(emptyList(), 0)
        assertEquals(frame!!.byteSize(), cache.getUsedBytes())
        assertEquals(0, session.released)
        // The old consumer may finish, but a cleared window grants no new leases.
        assertNull(cache.acquireFrame("a.wil", 0))
        assertEquals(1, frame.refCount)

        cache.releaseFrame("a.wil", 0)
        assertEquals(0L, cache.getUsedBytes())
        assertEquals(1, session.released)
    }

    @Test fun clearAllDefersReleaseUntilOutstandingLeaseReturns() {
        val session = FakeSession()
        val cache = AnimationGroupFrameCache(session)
        val groups = listOf(FrameGroupDef(0, "g", "a.wil", 0, 1, 100, 0))
        cache.setCenterGroupIndex(groups, 0)

        val frame = cache.acquireFrame("a.wil", 0)
        assertNotNull(frame)
        assertEquals(frame!!.byteSize(), cache.getUsedBytes())
        cache.clearAll()

        assertNull(cache.acquireFrame("a.wil", 0))
        assertEquals(1, frame!!.refCount)
        assertEquals(0, session.released)
        cache.releaseFrame("a.wil", 0)
        assertEquals(0, frame.refCount)
        assertEquals(1, session.released)
        assertEquals(0L, cache.getUsedBytes())
    }

    @Test fun unmatchedReleaseDoesNotUnderflowOrEvictCachedFrame() {
        val session = FakeSession()
        val warnings = mutableListOf<String>()
        val cache = AnimationGroupFrameCache(session, warningLogger = { warnings += it })
        val groups = listOf(FrameGroupDef(0, "g", "a.wil", 0, 1, 100, 0))

        cache.setCenterGroupIndex(groups, 0)
        val bytesBefore = cache.getUsedBytes()

        cache.releaseFrame("a.wil", 0)

        assertEquals(bytesBefore, cache.getUsedBytes())
        assertEquals(0, session.released)
        assertEquals(1, warnings.size)
        val frame = cache.acquireFrame("a.wil", 0)
        assertNotNull(frame)
        assertEquals(1, frame!!.refCount)
        cache.releaseFrame("a.wil", 0)
        assertEquals(0, frame.refCount)
        assertEquals(bytesBefore, cache.getUsedBytes())
    }

    @Test fun frameReferenceCountIsBalanced() {
        val frame = SpriteFrame(4, 4, ByteArray(64))
        frame.retain()
        assertEquals(1, frame.refCount)
        frame.release()
        assertEquals(0, frame.refCount)
    }
}

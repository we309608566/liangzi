package com.ybmir2.preview.playback

import com.ybmir2.preview.resource.FrameGroupDef
import com.ybmir2.preview.resource.FramePlayMode
import org.junit.Assert.assertEquals
import org.junit.Test

class AnimPlayerTest {
    private fun player(frameCount: Int = 4, intervalMs: Int = 100) =
        AnimPlayer(FrameGroupDef(0, "idle", "Hum.wil", 20, frameCount, intervalMs, 1))

    @Test fun oneShotStopsAtLastFrameUntilReset() {
        val player = AnimPlayer(FrameGroupDef(0, "cast", "Magic.wil", 5, 3, 100, 2, FramePlayMode.ONCE))
        player.tick(0L)
        player.tick(500L)
        assertEquals(7, player.getCurrentGlobalFrameIndex())
        assertEquals(true, player.isFinished)
        player.tick(900L)
        assertEquals(7, player.getCurrentGlobalFrameIndex())
        player.reset()
        assertEquals(false, player.isFinished)
        assertEquals(5, player.getCurrentGlobalFrameIndex())
    }
    @Test fun firstTickOnlyInitializesClock() {
        val player = player()
        player.tick(1_000L)
        assertEquals(20, player.getCurrentGlobalFrameIndex())
    }

    @Test fun zeroTimestampIsAValidClockStart() {
        val player = player()
        player.tick(0L)
        player.tick(100L)
        assertEquals(21, player.getCurrentGlobalFrameIndex())
    }

    @Test fun advancesOnlyAfterFullFrameInterval() {
        val player = player()
        player.tick(1_000L)
        player.tick(1_099L)
        assertEquals(20, player.getCurrentGlobalFrameIndex())
        player.tick(1_100L)
        assertEquals(21, player.getCurrentGlobalFrameIndex())
    }

    @Test fun catchesUpAndWrapsWithinGroup() {
        val player = player(frameCount = 3)
        player.tick(1_000L)
        player.tick(1_550L)
        assertEquals(22, player.getCurrentGlobalFrameIndex())
    }

    @Test fun veryLargeElapsedTimeDoesNotOverflowFrameArithmetic() {
        val player = player()
        player.tick(0L)
        player.tick(Long.MAX_VALUE)
        assertEquals(22, player.getCurrentGlobalFrameIndex())
    }

    @Test fun hugeElapsedTimeAfterPriorAdvanceDoesNotOverflowOffsetAddition() {
        val player = player(frameCount = 7, intervalMs = 1)
        player.tick(0L)
        player.tick(3L)
        assertEquals(23, player.getCurrentGlobalFrameIndex())
        player.tick(Long.MAX_VALUE)
        assertEquals(20, player.getCurrentGlobalFrameIndex())
    }

    @Test fun resetRestartsAtFirstFrameAndReinitializesClock() {
        val player = player()
        player.tick(1_000L)
        player.tick(1_200L)
        assertEquals(22, player.getCurrentGlobalFrameIndex())
        player.reset()
        assertEquals(20, player.getCurrentGlobalFrameIndex())
        player.tick(5_000L)
        assertEquals(20, player.getCurrentGlobalFrameIndex())
    }

    @Test fun ignoresClockMovingBackwards() {
        val player = player()
        player.tick(2_000L)
        player.tick(1_000L)
        assertEquals(20, player.getCurrentGlobalFrameIndex())
    }
}

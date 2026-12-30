package com.ybmir2.preview.playback

import org.junit.Assert.*
import org.junit.Test

class MirActionPlayerTest {
    @Test fun mapsDirectionBlocksUsingFrameCountPlusSkip() {
        val action = MirActionSpec(
            startRawIndex = 200, frameCount = 6, skip = 2,
            frameDelayMs = 85, directionCount = 8
        )
        assertEquals(200, action.rawFrameIndex(0, 0))
        assertEquals(205, action.rawFrameIndex(0, 5))
        assertEquals(208, action.rawFrameIndex(1, 0))
        assertEquals(256, action.rawFrameIndex(7, 0))
    }

    @Test fun advancesAtConfiguredDelayAndLoops() {
        val player = MirActionPlayer(MirActionSpec(64, 6, 2, 90, directionCount = 8))
        assertEquals(0, player.tick(89))
        assertEquals(1, player.tick(1))
        assertEquals(0, player.tick(450))
    }

    @Test fun nonLoopingActionStopsOnLastFrame() {
        val player = MirActionPlayer(
            MirActionSpec(536, 4, 4, 120, directionCount = 8, loop = false)
        )
        assertEquals(3, player.tick(480))
        assertFalse(player.playing)
        assertEquals(3, player.currentFrame)
    }

    @Test fun speedIsClampedAndSharedFrameCanDriveMultipleLayers() {
        val player = MirActionPlayer(
            MirActionSpec(392, 6, 2, 60, directionCount = 8), initialSpeed = 9f
        )
        assertEquals(4f, player.speed)
        assertEquals(4, player.tick(60))
        assertEquals(412, player.rawFrameIndex(2))
    }

    @Test fun rejectsInvalidActionRanges() {
        assertThrows(IllegalArgumentException::class.java) {
            MirActionSpec(-1, 4, 4, 100, directionCount = 8)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MirActionSpec(0, 0, 0, 100, directionCount = 8)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MirActionSpec(0, 4, -1, 100, directionCount = 8)
        }
    }
}

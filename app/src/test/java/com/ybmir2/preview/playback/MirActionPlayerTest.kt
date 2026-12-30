package com.ybmir2.preview.playback

import org.junit.Assert.*
import org.junit.Test

class MirActionPlayerTest {
    @Test fun playsOnlyTheExplicitFrameSequence() {
        val action = MirActionSpec(listOf(200, 207, 202, 900), frameDelayMs = 85, loop = true)
        val player = MirActionPlayer(action)
        assertEquals(200, player.rawFrameIndex())
        assertEquals(0, player.tick(84))
        assertEquals(1, player.tick(1))
        assertEquals(207, player.rawFrameIndex())
        assertEquals(3, player.tick(170))
        assertEquals(900, player.rawFrameIndex())
        assertEquals(0, player.tick(85))
        assertEquals(200, player.rawFrameIndex())
    }

    @Test fun advancesAtConfiguredDelayAndLoops() {
        val player = MirActionPlayer(MirActionSpec(listOf(4, 8, 12), 90, true))
        assertEquals(0, player.tick(89))
        assertEquals(1, player.tick(1))
        assertEquals(0, player.tick(180))
    }

    @Test fun nonLoopingActionStopsOnLastFrame() {
        val player = MirActionPlayer(MirActionSpec(listOf(536, 100, 24), 120, false))
        assertEquals(2, player.tick(360))
        assertFalse(player.playing)
        assertEquals(24, player.rawFrameIndex())
    }

    @Test fun speedIsClamped() {
        val player = MirActionPlayer(MirActionSpec(listOf(392, 5, 900, 2, 412), 60, true), initialSpeed = 9f)
        assertEquals(4f, player.speed)
        assertEquals(4, player.tick(60))
        assertEquals(412, player.rawFrameIndex())
    }

    @Test fun frameSequenceIsDefensivelyCopiedAndUnmodifiable() {
        val source = mutableListOf(10, 30, 20)
        val action = MirActionSpec(source, frameDelayMs = 100, loop = true)
        source[0] = 999
        assertEquals(listOf(10, 30, 20), action.frameIndices)
        @Suppress("UNCHECKED_CAST")
        val exposed = action.frameIndices as MutableList<Int>
        assertThrows(UnsupportedOperationException::class.java) { exposed[0] = 7 }
        assertEquals(10, action.rawFrameIndex(0))
    }

    @Test fun rejectsInvalidSequences() {
        assertThrows(IllegalArgumentException::class.java) { MirActionSpec(emptyList(), 100, true) }
        assertThrows(IllegalArgumentException::class.java) { MirActionSpec(listOf(-1, 2), 100, true) }
        assertThrows(IllegalArgumentException::class.java) { MirActionSpec(listOf(1), 0, true) }
    }
}

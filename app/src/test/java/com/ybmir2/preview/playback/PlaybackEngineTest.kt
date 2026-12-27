package com.ybmir2.preview.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackEngineTest {
    @Test fun advancesFramesAndRetainsPartialFrameTime() {
        val groups = listOf(PlaybackGroupTiming(frameCount = 4, frameDurationMs = 100))
        val result = PlaybackEngine.advance(PlaybackCursor(0), 250, groups,
            PlaybackSettings(loopCurrentGroup = false))
        assertEquals(2, result.frameIndex)
        assertEquals(50.0, result.elapsedInFrameMs, 0.001)
        assertTrue(result.isPlaying)
    }

    @Test fun speedDoublesPlaybackRate() {
        val groups = listOf(PlaybackGroupTiming(frameCount = 4, frameDurationMs = 100))
        val result = PlaybackEngine.advance(PlaybackCursor(0), 100, groups,
            PlaybackSettings(speed = 2f, loopCurrentGroup = false))
        assertEquals(2, result.frameIndex)
        assertEquals(0.0, result.elapsedInFrameMs, 0.001)
    }

    @Test fun loopsCurrentGroupWhenEnabled() {
        val groups = listOf(PlaybackGroupTiming(frameCount = 2, frameDurationMs = 50))
        val result = PlaybackEngine.advance(PlaybackCursor(0, frameIndex = 1), 120, groups,
            PlaybackSettings(loopCurrentGroup = true))
        assertEquals(1, result.frameIndex)
        assertEquals(20.0, result.elapsedInFrameMs, 0.001)
        assertTrue(result.isPlaying)
    }

    @Test fun automaticallyMovesToNextGroupWhenLoopIsDisabled() {
        val groups = listOf(
            PlaybackGroupTiming(frameCount = 2, frameDurationMs = 50),
            PlaybackGroupTiming(frameCount = 3, frameDurationMs = 80)
        )
        val result = PlaybackEngine.advance(PlaybackCursor(0, frameIndex = 1), 70, groups,
            PlaybackSettings(loopCurrentGroup = false, autoNextGroup = true))
        assertEquals(1, result.groupIndex)
        assertEquals(0, result.frameIndex)
        assertEquals(20.0, result.elapsedInFrameMs, 0.001)
    }

    @Test fun stopsAtLastFrameWhenNeitherLoopNorAutoNextIsEnabled() {
        val groups = listOf(PlaybackGroupTiming(frameCount = 2, frameDurationMs = 50))
        val result = PlaybackEngine.advance(PlaybackCursor(0, frameIndex = 1), 60, groups,
            PlaybackSettings(loopCurrentGroup = false, autoNextGroup = false))
        assertEquals(1, result.frameIndex)
        assertFalse(result.isPlaying)
    }

    @Test fun autoNextStopsAtFinalGroup() {
        val groups = listOf(PlaybackGroupTiming(frameCount = 1, frameDurationMs = 50))
        val result = PlaybackEngine.advance(PlaybackCursor(0), 100, groups,
            PlaybackSettings(loopCurrentGroup = false, autoNextGroup = true))
        assertEquals(0, result.groupIndex)
        assertEquals(0, result.frameIndex)
        assertFalse(result.isPlaying)
    }
    @Test fun honorsConfiguredGroupLoopFlagWhenGlobalLoopIsEnabled() {
        val groups = listOf(
            PlaybackGroupTiming(frameCount = 2, frameDurationMs = 50, loop = false),
            PlaybackGroupTiming(frameCount = 2, frameDurationMs = 50, loop = true)
        )
        val next = PlaybackEngine.advance(
            PlaybackCursor(groupIndex = 0, frameIndex = 1),
            elapsedMs = 50,
            groups = groups,
            settings = PlaybackSettings(loopCurrentGroup = true, autoNextGroup = true)
        )
        assertEquals(1, next.groupIndex)
        assertEquals(0, next.frameIndex)
        assertTrue(next.isPlaying)
    }


    @Test fun catchesUpAcrossHugeLoopingElapsedTimeWithoutFrameByFrameIteration() {
        val groups = listOf(PlaybackGroupTiming(frameCount = 3, frameDurationMs = 10))
        val result = PlaybackEngine.advance(
            PlaybackCursor(0),
            1_000_000_000_000L,
            groups,
            PlaybackSettings(loopCurrentGroup = true)
        )

        assertEquals(1, result.frameIndex)
        assertEquals(0.0, result.elapsedInFrameMs, 0.001)
        assertTrue(result.isPlaying)
    }

    @Test fun catchesUpAcrossGroupsAndStopsAtFinalFrame() {
        val groups = listOf(
            PlaybackGroupTiming(frameCount = 2, frameDurationMs = 10, loop = false),
            PlaybackGroupTiming(frameCount = 3, frameDurationMs = 20, loop = false)
        )
        val result = PlaybackEngine.advance(
            PlaybackCursor(0),
            1_000_000_000_000L,
            groups,
            PlaybackSettings(loopCurrentGroup = false, autoNextGroup = true)
        )

        assertEquals(1, result.groupIndex)
        assertEquals(2, result.frameIndex)
        assertFalse(result.isPlaying)
    }

}

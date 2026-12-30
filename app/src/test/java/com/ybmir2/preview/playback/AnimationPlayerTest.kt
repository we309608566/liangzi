package com.ybmir2.preview.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AnimationPlayerTest {
    @Test fun advancesLoopsAndPauses() {
        val player = AnimationPlayer(frameCount = 3, frameDelayMs = 100, loopEnabled = true)
        assertEquals(1, player.tick(100))
        assertEquals(0, player.tick(200))
        player.playing = false
        assertEquals(0, player.tick(500))
    }

    @Test fun nonLoopingPlaybackStopsOnLastFrame() {
        val player = AnimationPlayer(frameCount = 2, frameDelayMs = 50, loopEnabled = false)
        assertEquals(1, player.tick(100))
        assertFalse(player.playing)
        assertEquals(1, player.currentFrame)
    }
}

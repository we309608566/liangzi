package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MagicEntityTest {
    private fun definition(
        frameCount: Int = 3,
        frameTimeMs: Int = 80,
        loop: Boolean = false
    ) = MagicDef(
        magicId = 51,
        name = "test",
        wilAssetKey = "Magic2",
        startIndex = 64,
        frameCount = frameCount,
        frameTimeMs = frameTimeMs,
        loop = loop,
        layer = 4
    )

    @Test fun startsAtTheFirstConfiguredSprite() {
        val entity = MagicEntity(definition(), 400, 300)
        assertEquals(0, entity.currentFrame)
        assertEquals(64, entity.getCurrentSpriteIndex())
        assertFalse(entity.finished)
        assertEquals(400, entity.x)
        assertEquals(300, entity.y)
    }

    @Test fun advancesOnlyAfterConfiguredFrameInterval() {
        val entity = MagicEntity(definition(), 0, 0)
        entity.tick(1000L)
        entity.tick(1079L)
        assertEquals(0, entity.currentFrame)
        entity.tick(1080L)
        assertEquals(1, entity.currentFrame)
        assertEquals(65, entity.getCurrentSpriteIndex())
    }

    @Test fun timestampZeroIsAValidFirstTick() {
        val entity = MagicEntity(definition(), 0, 0)
        entity.tick(0L)
        entity.tick(80L)
        assertEquals(1, entity.currentFrame)
    }

    @Test fun nonLoopingAnimationRemainsAliveForFinalFrameIntervalThenFinishes() {
        val entity = MagicEntity(definition(frameCount = 2), 0, 0)
        entity.tick(1000L)
        entity.tick(1080L)
        assertEquals(1, entity.currentFrame)
        assertEquals(65, entity.getCurrentSpriteIndex())
        assertFalse(entity.finished)
        entity.tick(1160L)
        assertEquals(1, entity.currentFrame)
        assertTrue(entity.finished)
    }

    @Test fun loopingAnimationWrapsToFirstFrame() {
        val entity = MagicEntity(definition(frameCount = 2, loop = true), 0, 0)
        entity.tick(1000L)
        entity.tick(1080L)
        assertEquals(1, entity.currentFrame)
        entity.tick(1160L)
        assertEquals(0, entity.currentFrame)
        assertFalse(entity.finished)
    }

    @Test fun delayedTickDoesNotSkipConfiguredFrames() {
        val entity = MagicEntity(definition(frameCount = 4), 0, 0)
        entity.tick(1000L)
        entity.tick(1400L)
        assertEquals(1, entity.currentFrame)
        assertEquals(65, entity.getCurrentSpriteIndex())
    }

    @Test fun finishedEntityDoesNotAdvanceAgain() {
        val entity = MagicEntity(definition(frameCount = 1), 0, 0)
        entity.tick(1000L)
        entity.tick(1080L)
        assertTrue(entity.finished)
        entity.tick(2000L)
        assertEquals(0, entity.currentFrame)
    }
}

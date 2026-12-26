package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionSequenceBuilderTest {
    @Test fun monsterUsesEightDirectionStartFrameSkipFormula() {
        val def = DirectionalActionDef(
            name = "稻草人攻击",
            start = 100,
            frameCount = 5,
            skipCount = 2,
            frameTimeMs = 120,
            loop = false
        )

        val direction0 = ActionSequenceBuilder.directional(def, 0)
        val direction3 = ActionSequenceBuilder.directional(def, 3)
        val direction7 = ActionSequenceBuilder.directional(def, 7)

        assertEquals(listOf(100, 101, 102, 103, 104), direction0.spriteIndices)
        assertEquals(listOf(121, 122, 123, 124, 125), direction3.spriteIndices)
        assertEquals(listOf(149, 150, 151, 152, 153), direction7.spriteIndices)
        assertEquals(3, direction3.direction)
        assertEquals(120, direction3.frameTimeMs)
        assertFalse(direction3.loop)
    }

    @Test fun humanKeepsUseTickAndActionTiming() {
        val def = DirectionalActionDef(
            name = "人物施法",
            start = 20,
            frameCount = 4,
            skipCount = 1,
            frameTimeMs = 85,
            loop = true,
            usesTick = true
        )

        val sequence = ActionSequenceBuilder.human(def, 2)

        assertEquals(listOf(30, 31, 32, 33), sequence.spriteIndices)
        assertTrue(sequence.usesTick)
        assertTrue(sequence.loop)
        assertEquals(85, sequence.frameTimeMs)
    }

    @Test fun magicUsesOneContinuousRangeAndRetainsRenderMetadata() {
        val def = MagicEffectDef(
            name = "雷电术",
            start = 500,
            frameCount = 8,
            frameTimeMs = 70,
            loop = false,
            layer = 2,
            attachmentMode = "target"
        )

        val sequence = ActionSequenceBuilder.magic(def)

        assertEquals((500..507).toList(), sequence.spriteIndices)
        assertEquals(2, sequence.layer)
        assertEquals("target", sequence.attachmentMode)
        assertFalse(sequence.loop)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDirectionOutsideEightWayRange() {
        ActionSequenceBuilder.directional(
            DirectionalActionDef("待机", 0, 4, 0, 100, true),
            8
        )
    }
}

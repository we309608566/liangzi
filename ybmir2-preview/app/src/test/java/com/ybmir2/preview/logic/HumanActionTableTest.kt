package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HumanActionTableTest {
    @Test fun preservesDelphiHumanActionParameters() {
        val actions = HumanActionTable.actions
        assertEquals(14, actions.size)

        val walk = actions.first { it.name == "行走" }
        assertEquals(64, walk.start)
        assertEquals(6, walk.frameCount)
        assertEquals(2, walk.skipCount)
        assertEquals(90, walk.frameTimeMs)
        assertEquals(2, walk.usesTick)

        val spell = actions.first { it.name == "施法" }
        assertEquals(392, spell.start)
        assertEquals(6, spell.frameCount)
        assertEquals(2, spell.skipCount)
        assertEquals(60, spell.frameTimeMs)
        assertTrue(!spell.usesTick)
    }

    @Test fun expandsEachBuiltInHumanActionToEightDirections() {
        val sequences = HumanActionTable.buildAllDirections()
        assertEquals(14 * 8, sequences.size)

        val walkNorth = sequences.first { it.name == "行走 方向0" }
        val walkDirection7 = sequences.first { it.name == "行走 方向7" }
        assertEquals((64..69).toList(), walkNorth.spriteIndices)
        assertEquals((120..125).toList(), walkDirection7.spriteIndices)
        assertEquals(2, walkNorth.usesTick)
    }
}

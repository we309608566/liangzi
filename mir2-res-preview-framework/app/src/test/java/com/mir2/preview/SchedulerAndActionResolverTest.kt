package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SchedulerAndActionResolverTest {
    @Test
    fun schedulerSendsBusinessOnlySelectEntityCommand() {
        val commands = mutableListOf<GameCommand>()
        val scheduler = GameScheduler { commands.add(it) }
        val client = PreviewClientState()

        scheduler.selectEntity(27)
        assertEquals(GameCommand.SelectEntity(27), commands.single())
        client.receive(commands.single())
        assertEquals(27, client.selectedEntityRowIndex)
        assertTrue(commands.single() is GameCommand.SelectEntity)
    }

    @Test
    fun humActionFramesAreResolvedOnClientFromVerifiedConstants() {
        assertEquals(ActionFrameSpec(0, 4, 200L, 8), MirActionResolver.resolve(HumAction.STAND))
        assertEquals(ActionFrameSpec(64, 6, 120L, 8), MirActionResolver.resolve(HumAction.WALK))
        assertEquals(ActionFrameSpec(64, 6, 72L, 8), MirActionResolver.resolve(HumAction.RUN))
        assertEquals(1200 + 64 + 7 * 8 + 5, MirActionResolver.humFrameIndex(HumAction.WALK, 7, 5))
        assertNull(MirActionResolver.humFrameIndex(HumAction.WALK, 8, 0))
    }
}

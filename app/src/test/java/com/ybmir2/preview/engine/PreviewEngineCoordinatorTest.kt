package com.ybmir2.preview.engine

import com.ybmir2.preview.engine.scheduler.PreviewAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PreviewEngineCoordinatorTest {
    @Test
    fun schedulerCommandsReachClientActorWithoutLosingAppearance() {
        PreviewEngineCoordinator().use { engine ->
            val spawned = engine.spawn(isPlayer = false, appr = 35, direction = 1)
            assertNotNull(engine.actorState(spawned.uid))

            val turned = engine.turn(spawned.uid, 3)
            assertNotNull(turned)
            val afterTurn = engine.actorState(spawned.uid)
            assertNotNull(afterTurn)
            assertEquals(35, afterTurn!!.appr)
            assertEquals(3, afterTurn.direction)

            engine.act(spawned.uid, PreviewAction.ATTACK)
            val afterAction = engine.actorState(spawned.uid)
            assertNotNull(afterAction)
            assertEquals(35, afterAction!!.appr)
            assertEquals(3, afterAction.direction)
            assertEquals(PreviewAction.ATTACK, afterAction.action)
        }
    }
}

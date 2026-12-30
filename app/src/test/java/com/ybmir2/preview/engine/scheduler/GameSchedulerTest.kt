package com.ybmir2.preview.engine.scheduler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GameSchedulerTest {
    @Test
    fun directionUpdatePreservesActorIdentityAndAppearance() {
        val commands = mutableListOf<ActorCommand>()
        val scheduler = GameScheduler(commands::add)
        val spawned = scheduler.spawnActor(isPlayer = false, appr = 35, direction = 1)

        val turned = scheduler.changeDirection(spawned.uid, 3)

        assertNotNull(turned)
        assertEquals(spawned.uid, turned!!.uid)
        assertEquals(35, turned.appr)
        assertEquals(3, turned.direction)
        assertEquals(PreviewAction.IDLE, turned.action)
        assertEquals(2, commands.size)
        assertEquals(35, commands.last().state.appr)
    }

    @Test
    fun monsterDirectionIsClampedToFourIndicesWithoutMappingOrderAssumption() {
        val scheduler = GameScheduler {}
        val spawned = scheduler.spawnActor(isPlayer = false, appr = 35, direction = 7)
        assertEquals(3, spawned.direction)

        val turned = scheduler.changeDirection(spawned.uid, 6)
        assertNotNull(turned)
        assertEquals(3, turned!!.direction)

        val attacking = scheduler.sendAction(spawned.uid, PreviewAction.ATTACK, direction = 5)
        assertNotNull(attacking)
        assertEquals(3, attacking!!.direction)
    }

    @Test
    fun playerDirectionRetainsEightIndexRange() {
        val scheduler = GameScheduler {}
        val spawned = scheduler.spawnActor(isPlayer = true, appr = 0, direction = 7)
        assertEquals(7, spawned.direction)
        assertEquals(7, scheduler.changeDirection(spawned.uid, 9)!!.direction)
    }

    @Test
    fun actionUpdatePreservesAppearanceAndDirection() {
        val scheduler = GameScheduler {}
        val spawned = scheduler.spawnActor(isPlayer = true, appr = 0, direction = 6)

        val attacking = scheduler.sendAction(spawned.uid, PreviewAction.ATTACK)

        assertNotNull(attacking)
        assertEquals(0, attacking!!.appr)
        assertEquals(6, attacking.direction)
        assertEquals(PreviewAction.ATTACK, attacking.action)
    }

    @Test
    fun unknownActorDoesNotProduceCommand() {
        val commands = mutableListOf<ActorCommand>()
        val scheduler = GameScheduler(commands::add)

        assertNull(scheduler.changeDirection(1234L, 2))
        assertNull(scheduler.sendAction(1234L, PreviewAction.WALK))
        assertEquals(0, commands.size)
    }
}

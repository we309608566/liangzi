package com.mir2.preview

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SchedulerAndActionResolverTest {
    @Test
    fun schedulerSpawnsAndSelectsEntityUsingOnlyUidAndAppearance() {
        val commands = mutableListOf<GameCommand>()
        val scheduler = GameScheduler { commands.add(it) }
        val client = PreviewClientState()

        scheduler.spawnEntity(uid = 28L, appearance = 3000)
        scheduler.selectEntity(28L)
        assertEquals(GameCommand.SpawnEntity(28L, 3000), commands[0])
        assertEquals(GameCommand.SelectEntity(28L), commands[1])
        client.receive(commands[0])
        client.receive(commands[1])
        assertEquals(3000, client.appearanceFor(28L))
        assertEquals(28L, client.selectedEntityUid)
        assertEquals(27, client.selectedEntityRowIndex)
        assertTrue(commands.all { it !is GameCommand.PlayAction && it !is GameCommand.PlayMonsterAction })
    }

    @Test
    fun movementCommandsCarryOnlyDirectionAndRunIntent() {
        val commands = mutableListOf<GameCommand>()
        val scheduler = GameScheduler { commands.add(it) }
        val client = PreviewClientState()

        scheduler.moveHum(direction = 5, running = true)
        assertEquals(GameCommand.MoveHum(5, true), commands.single())
        client.receive(commands.single())
        assertEquals(5, client.humDirection)
        assertEquals(HumAction.RUN, client.selectedAction)

        client.receive(GameCommand.SpawnEntity(9L, 30))
        client.receive(GameCommand.SelectEntity(9L))
        scheduler.moveMonster(uid = 9L, direction = 3)
        assertEquals(GameCommand.MoveMonster(9L, 3), commands.last())
        client.receive(commands.last())
        assertEquals(3, client.monsterDirection)
        assertEquals(MonsterAction.WALK, client.selectedMonsterAction)
    }

    @Test
    fun semanticEntityStatesResolveToClientOwnedActions() {
        val client = PreviewClientState()
        client.receive(GameCommand.SetEntityState(0L, EntityKind.HUM, EntityState.ATTACKING))
        assertEquals(HumAction.HIT, client.selectedAction)
        client.receive(GameCommand.SpawnEntity(4L, 30))
        client.receive(GameCommand.SelectEntity(4L))
        client.receive(GameCommand.SetEntityState(4L, EntityKind.MONSTER, EntityState.DYING))
        assertEquals(MonsterAction.DIE, client.selectedMonsterAction)
        client.receive(GameCommand.SetEntityState(4L, EntityKind.MONSTER, EntityState.DEAD))
        assertEquals(MonsterAction.DIE_FINAL, client.selectedMonsterAction)
        client.receive(GameCommand.SetEntityState(4L, EntityKind.MONSTER, EntityState.SKELETON))
        assertEquals(MonsterAction.DEATH, client.selectedMonsterAction)
        client.receive(GameCommand.SetEntityState(4L, EntityKind.MONSTER, EntityState.RUNNING))
        assertNull(client.selectedMonsterAction)
    }

    @Test
    fun schedulerSendsSemanticPlayActionWithoutFrameIndices() {
        val commands = mutableListOf<GameCommand>()
        val scheduler = GameScheduler { commands.add(it) }
        val client = PreviewClientState()

        scheduler.playAction(HumAction.HEAVY_HIT)
        assertEquals(GameCommand.PlayAction(HumAction.HEAVY_HIT), commands.single())
        client.receive(commands.single())
        assertEquals(HumAction.HEAVY_HIT, client.selectedAction)
    }

    @Test
    fun schedulerSendsOriginalHumDirectionAsBusinessCommand() {
        val commands = mutableListOf<GameCommand>()
        val scheduler = GameScheduler { commands.add(it) }
        val client = PreviewClientState()

        scheduler.setHumDirection(-1)
        scheduler.setHumDirection(6)
        scheduler.setHumDirection(9)
        assertEquals(GameCommand.SetHumDirection(0), commands[0])
        assertEquals(GameCommand.SetHumDirection(6), commands[1])
        assertEquals(GameCommand.SetHumDirection(7), commands[2])
        client.receive(commands[1])
        assertEquals(6, client.humDirection)
    }

    @Test
    fun schedulerSendsMonsterActionIntentWithoutFrameOrTimingData() {
        val commands = mutableListOf<GameCommand>()
        val scheduler = GameScheduler { commands.add(it) }
        val client = PreviewClientState()

        scheduler.playMonsterAction(MonsterAction.WALK)
        assertEquals(GameCommand.PlayMonsterAction(MonsterAction.WALK), commands.single())
        client.receive(commands.single())
        assertEquals(MonsterAction.WALK, client.selectedMonsterAction)
    }

    @Test
    fun anniversaryAndroidPortDefinesHumIdleWalkAndRunTimingAndFrameIndices() {
        val stand = MirActionResolver.resolve(HumAction.STAND)!!
        val walk = MirActionResolver.resolve(HumAction.WALK)!!
        val run = MirActionResolver.resolve(HumAction.RUN)!!

        assertEquals(0, stand.startOffset)
        assertEquals(4, stand.frameCount)
        assertEquals(200L, stand.frameTimeMs)
        assertEquals(4, stand.skip)
        assertEquals(ActionSource.ANDROID_PORT_SOURCE, stand.source)

        assertEquals(64, walk.startOffset)
        assertEquals(6, walk.frameCount)
        assertEquals(120L, walk.frameTimeMs)
        assertEquals(2, walk.skip)
        assertEquals(ActionSource.ANDROID_PORT_SOURCE, walk.source)

        assertEquals(64, run.startOffset)
        assertEquals(6, run.frameCount)
        assertEquals(72L, run.frameTimeMs)
        assertEquals(2, run.skip)
        assertEquals(ActionSource.ANDROID_PORT_SOURCE, run.source)
        assertEquals(64 + 7 * 8 + 5, MirActionResolver.humFrameIndex(HumAction.WALK, 7, 5))
        assertEquals(64 + 7 * 8 + 5, MirActionResolver.humFrameIndex(HumAction.RUN, 7, 5))
        assertNull(MirActionResolver.humFrameIndex(HumAction.WALK, 8, 0))
    }

    @Test
    fun additionalHumActionsUseOriginalClientHaTable() {
        val hit = MirActionResolver.resolve(HumAction.HIT)!!
        val spell = MirActionResolver.resolve(HumAction.SPELL)!!
        val death = MirActionResolver.resolve(HumAction.DIE)!!

        assertEquals(200, hit.startOffset)
        assertEquals(6, hit.frameCount)
        assertEquals(85L, hit.frameTimeMs)
        assertEquals(2, hit.skip)
        assertEquals(ActionSource.ORIGINAL_CLIENT_SOURCE, hit.source)
        val rushLeft = MirActionResolver.resolve(HumAction.RUSH_LEFT)!!
        val rushRight = MirActionResolver.resolve(HumAction.RUSH_RIGHT)!!
        val warMode = MirActionResolver.resolve(HumAction.WAR_MODE)!!
        val heavyHit = MirActionResolver.resolve(HumAction.HEAVY_HIT)!!
        val bigHit = MirActionResolver.resolve(HumAction.BIG_HIT)!!
        val sit = MirActionResolver.resolve(HumAction.SITDOWN)!!
        val struck = MirActionResolver.resolve(HumAction.STRUCK)!!

        assertEquals(128, rushLeft.startOffset)
        assertEquals(3, rushLeft.frameCount)
        assertEquals(5, rushLeft.skip)
        assertEquals(120L, rushLeft.frameTimeMs)
        assertEquals(3, rushLeft.useTick)
        assertEquals(ActionSource.ORIGINAL_CLIENT_SOURCE, rushLeft.source)
        assertEquals(131, rushRight.startOffset)
        assertEquals(1, warMode.frameCount)
        assertEquals(192, warMode.startOffset)
        assertEquals(264, heavyHit.startOffset)
        assertEquals(90L, heavyHit.frameTimeMs)
        assertEquals(328, bigHit.startOffset)
        assertEquals(8, bigHit.frameCount)
        assertEquals(456, sit.startOffset)
        assertEquals(2, sit.frameCount)
        assertEquals(472, struck.startOffset)
        assertEquals(3, struck.frameCount)
        assertEquals(70L, struck.frameTimeMs) // HA table value; runtime overrides it by level.
        assertTrue(struck.requiresCharacterLevel)
        assertNull(MirActionResolver.resolveFrameTimeMs(HumAction.STRUCK))
        assertEquals(195L, MirActionResolver.resolveFrameTimeMs(HumAction.STRUCK, 1))
        assertEquals(80L, MirActionResolver.resolveFrameTimeMs(HumAction.STRUCK, 24))
        assertEquals(80L, MirActionResolver.resolveFrameTimeMs(HumAction.STRUCK, 40))
        assertNull(MirActionResolver.resolveFrameTimeMs(HumAction.STRUCK, -1))
        assertEquals(60L, MirActionResolver.resolveFrameTimeMs(HumAction.SPELL))

        assertEquals(ActionSource.ORIGINAL_CLIENT_SOURCE, spell.source)
        assertEquals(392, spell.startOffset)
        assertEquals(6, spell.frameCount)
        assertEquals(60L, spell.frameTimeMs)
        assertEquals(2, spell.skip)

        assertEquals(ActionSource.ORIGINAL_CLIENT_SOURCE, death.source)
        assertEquals(536, death.startOffset)
        assertEquals(4, death.frameCount)
        assertEquals(120L, death.frameTimeMs)
        assertEquals(4, death.skip)
        assertEquals(200 + 7 * 8 + 5, MirActionResolver.humFrameIndex(HumAction.HIT, 7, 5))
    }
    @Test
    fun schedulerClampsLocalMonsterDirectionToUserLockedFourValueRange() {
        val commands = mutableListOf<GameCommand>()
        val scheduler = GameScheduler { commands.add(it) }
        val client = PreviewClientState()

        scheduler.setMonsterDirection(-4)
        for (direction in 0..7) scheduler.setMonsterDirection(direction)
        scheduler.setMonsterDirection(9)
        assertEquals(GameCommand.SetMonsterDirection(0), commands.first())
        assertEquals(GameCommand.SetMonsterDirection(0), commands[1])
        assertEquals(GameCommand.SetMonsterDirection(3), commands[4])
        assertEquals(GameCommand.SetMonsterDirection(3), commands[8])
        assertEquals(GameCommand.SetMonsterDirection(3), commands.last())
        client.receive(commands[8])
        assertEquals(3, client.monsterDirection)

        // The local simulation's 0..3 value passes through unchanged as the slot.
        val preview = MonsterPreviewResolver.resolve(10, 30, MonsterAction.WALK, client.monsterDirection)!!
        assertEquals(3, preview.directionSlot)
        assertEquals(88, preview.frameStart)
    }

    @Test
    fun clearsOldFixedMagicEntitiesWhenPlaybackIsStopped() {
        val client = PreviewClientState()
        client.receive(GameCommand.SpawnFixedMagicEffect(2, 0, 0), nowMs = 100L)
        assertEquals(1, client.activeMagicFramesAt(100L).size)
        client.clearMagicEffects()
        assertTrue(client.activeMagicFramesAt(101L).isEmpty())
    }

    @Test
    fun schedulerSendsFixedMagicIntentAndClientResolvesLocalFrames() {
        val commands = mutableListOf<GameCommand>()
        val scheduler = GameScheduler { commands.add(it) }
        val client = PreviewClientState()

        scheduler.spawnFixedMagicEffect(effectType = 2, mapX = 30, mapY = 45)
        assertEquals(GameCommand.SpawnFixedMagicEffect(2, 30, 45), commands.single())
        client.receive(commands.single(), nowMs = 1000L)

        val entity = client.activeMagicEntities.single()
        assertEquals(MagicLibrary.MAGIC2, entity.spec.library)
        assertEquals(670, entity.frameIndexAt(1000L))
        assertEquals(30, entity.mapX)
        assertEquals(45, entity.mapY)

        assertTrue(client.activeMagicFramesAt(999L).isEmpty())
        assertEquals(1, client.activeMagicEntities.size)
        assertEquals(670, client.activeMagicFramesAt(1150L).single().frameIndex)
        assertEquals(671, client.activeMagicFramesAt(1151L).single().frameIndex)
        assertEquals(671, client.activeMagicFramesAt(1301L).single().frameIndex)
        assertEquals(672, client.activeMagicFramesAt(1302L).single().frameIndex)
        var now = 1302L
        for (expected in 673..679) {
            now += 151L
            assertEquals(expected, client.activeMagicFramesAt(now).single().frameIndex)
        }
        now += 151L
        assertTrue(client.activeMagicFramesAt(now).isEmpty())
        assertTrue(client.activeMagicEntities.isEmpty())
    }

    @Test
    fun onlyIdleWalkAndRunAreContinuousLoops() {
        assertTrue(MirActionResolver.resolve(HumAction.STAND)!!.loops)
        assertTrue(MirActionResolver.resolve(HumAction.WALK)!!.loops)
        assertTrue(MirActionResolver.resolve(HumAction.RUN)!!.loops)
        listOf(
            HumAction.RUSH_LEFT, HumAction.RUSH_RIGHT, HumAction.WAR_MODE,
            HumAction.HIT, HumAction.HEAVY_HIT, HumAction.BIG_HIT,
            HumAction.SPELL, HumAction.SITDOWN, HumAction.STRUCK, HumAction.DIE
        ).forEach { action ->
            assertFalse("$action must complete once", MirActionResolver.resolve(action)!!.loops)
        }
    }

}

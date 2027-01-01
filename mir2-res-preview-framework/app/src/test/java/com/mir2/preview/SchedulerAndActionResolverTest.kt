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
        assertEquals(90L, walk.frameTimeMs)
        assertEquals(2, walk.skip)
        assertEquals(ActionSource.ANDROID_PORT_SOURCE, walk.source)

        assertEquals(128, run.startOffset)
        assertEquals(6, run.frameCount)
        assertEquals(120L, run.frameTimeMs)
        assertEquals(2, run.skip)
        assertEquals(ActionSource.ANDROID_PORT_SOURCE, run.source)
        assertEquals(64 + 7 * 8 + 5, MirActionResolver.humFrameIndex(HumAction.WALK, 7, 5))
        assertEquals(128 + 7 * 8 + 5, MirActionResolver.humFrameIndex(HumAction.RUN, 7, 5))
        assertNull(MirActionResolver.humFrameIndex(HumAction.WALK, 8, 0))
    }

    @Test
    fun additionalHumActionsRemainOriginalClientFallbacks() {
        val hit = MirActionResolver.resolve(HumAction.HIT)!!
        val spell = MirActionResolver.resolve(HumAction.SPELL)!!
        val death = MirActionResolver.resolve(HumAction.DIE)!!

        assertEquals(200, hit.startOffset)
        assertEquals(6, hit.frameCount)
        assertEquals(85L, hit.frameTimeMs)
        assertEquals(2, hit.skip)
        assertEquals(ActionSource.AUXILIARY_REFERENCE_SOURCE, hit.source)

        assertEquals(ActionSource.AUXILIARY_REFERENCE_SOURCE, spell.source)
        assertEquals(392, spell.startOffset)
        assertEquals(6, spell.frameCount)
        assertEquals(60L, spell.frameTimeMs)
        assertEquals(2, spell.skip)

        assertEquals(ActionSource.AUXILIARY_REFERENCE_SOURCE, death.source)
        assertEquals(536, death.startOffset)
        assertEquals(4, death.frameCount)
        assertEquals(120L, death.frameTimeMs)
        assertEquals(4, death.skip)
        assertEquals(200 + 7 * 8 + 5, MirActionResolver.humFrameIndex(HumAction.HIT, 7, 5))
    }
    @Test
    fun schedulerClampsMonsterDirectionToZeroThroughThreeWithoutMappingIt() {
        val commands = mutableListOf<GameCommand>()
        val scheduler = GameScheduler { commands.add(it) }
        val client = PreviewClientState()

        scheduler.setMonsterDirection(-4)
        scheduler.setMonsterDirection(7)
        assertEquals(GameCommand.SetMonsterDirection(0), commands[0])
        assertEquals(GameCommand.SetMonsterDirection(3), commands[1])
        client.receive(commands[1])
        assertEquals(3, client.monsterDirection)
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

}

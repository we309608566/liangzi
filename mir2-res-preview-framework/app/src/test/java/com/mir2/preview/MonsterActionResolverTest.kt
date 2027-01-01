package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonsterActionResolverTest {
    @Test
    fun resolvesDirectRaceTablesFromOriginalClientGetRaceByPm() {
        assertEquals(9, MonsterActionResolver.resolve(9, 0)!!.tableId)
        assertEquals(10, MonsterActionResolver.resolve(10, 0)!!.tableId)
        assertEquals(14, MonsterActionResolver.resolve(13, 0)!!.tableId)
        assertEquals(25, MonsterActionResolver.resolve(33, 0)!!.tableId)
        assertEquals(70, MonsterActionResolver.resolve(33, 0)!!.actions[MonsterAction.WALK]!!.start)
        assertEquals(10, MonsterActionResolver.resolve(33, 0)!!.actions[MonsterAction.WALK]!!.frame)
        assertEquals(45, MonsterActionResolver.resolve(87, 0)!!.tableId)
        assertEquals(30, MonsterActionResolver.resolve(90, 0)!!.tableId)
        assertNull(MonsterActionResolver.resolve(101, 0))
    }

    @Test
    fun appliesOnlyOriginalRace50AppearanceOverrides() {
        assertEquals(36, MonsterActionResolver.resolve(50, 23)!!.tableId)
        assertEquals(37, MonsterActionResolver.resolve(50, 24)!!.tableId)
        assertEquals(35, MonsterActionResolver.resolve(50, 26)!!.tableId)
        assertEquals(41, MonsterActionResolver.resolve(50, 35)!!.tableId)
        assertEquals(46, MonsterActionResolver.resolve(50, 42)!!.tableId)
        assertEquals(41, MonsterActionResolver.resolve(50, 52)!!.tableId)
        assertEquals(35, MonsterActionResolver.resolve(50, 88)!!.tableId)

        // These overrides exist only in the auxiliary copy and are not applied.
        assertEquals(19, MonsterActionResolver.resolve(19, 258)!!.tableId)
        assertEquals(19, MonsterActionResolver.resolve(19, 252)!!.tableId)
        assertEquals(14, MonsterActionResolver.resolve(23, 810)!!.tableId)
        assertEquals(19, MonsterActionResolver.resolve(45, 523)!!.tableId)
        assertEquals(22, MonsterActionResolver.resolve(47, 221)!!.tableId)
        assertEquals(45, MonsterActionResolver.resolve(85, 1200)!!.tableId)
        assertEquals(45, MonsterActionResolver.resolve(86, 223)!!.tableId)
    }

    @Test
    fun keepsUnmappedRacesAndUnverifiedDirectionSlotsExplicit() {
        assertNull(MonsterActionResolver.resolve(102, 0))
        val set = MonsterActionResolver.resolve(10, 0)!!
        assertNull(MonsterActionResolver.frameIndex(set, MonsterAction.WALK, -1, 0))
        assertNull(MonsterActionResolver.frameIndex(set, MonsterAction.WALK, 8, 0))
        assertNull(MonsterActionResolver.frameIndex(set, MonsterAction.WALK, 0, 10))
        assertEquals(64 + 3 * 8 + 5, MonsterActionResolver.frameIndex(set, MonsterAction.WALK, 3, 5))

        // SM_SKELETON uses ActDeath.start + direction, not the generic direction stride.
        val deathSet = MonsterActionResolver.resolve(13, 0)!! // MA14
        assertEquals(343, MonsterActionResolver.frameIndex(deathSet, MonsterAction.DEATH, 3, 0))
        assertEquals(352, MonsterActionResolver.frameIndex(deathSet, MonsterAction.DEATH, 3, 9))
        // SM_DEATH sets startFrame=endFrame; it shows the last ActDie frame.
        assertEquals(299, MonsterActionResolver.frameIndex(deathSet, MonsterAction.DIE_FINAL, 3, 0))
        assertTrue(MonsterActionResolver.supportedTableIds().contains(46))
        val ma19 = MonsterActionResolver.resolve(19, 0)!!
        assertEquals(0, ma19.actions[MonsterAction.CRITICAL]!!.frame)
        assertTrue(MonsterAction.CRITICAL !in MonsterActionResolver.playableActions(ma19))
        val tableWithCritical = MonsterActionResolver.resolve(34, 0)!!
        assertTrue(tableWithCritical.actions[MonsterAction.CRITICAL]!!.frame > 0)
        assertTrue(MonsterAction.CRITICAL !in MonsterActionResolver.playableActions(tableWithCritical))
        assertTrue(MonsterAction.DIE_FINAL in MonsterActionResolver.playableActions(tableWithCritical))
        val oneFrameSkeleton = MonsterActionResolver.resolve(10, 0)!!
        assertTrue(MonsterAction.DEATH in MonsterActionResolver.playableActions(oneFrameSkeleton))
        assertEquals(275, MonsterActionResolver.frameIndex(oneFrameSkeleton, MonsterAction.DEATH, 3, 0))
        assertEquals(38, MonsterActionResolver.definedTableIds().size)
        assertEquals(36, MonsterActionResolver.supportedTableIds().size)
        assertTrue(MonsterActionResolver.supportedTableIds().all { it in MonsterActionResolver.definedTableIds() })
    }
}

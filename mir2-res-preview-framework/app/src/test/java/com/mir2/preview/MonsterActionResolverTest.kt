package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonsterActionResolverTest {
    @Test
    fun resolvesRaceToOriginalMonsterActionTable() {
        val race9 = MonsterActionResolver.resolve(9, 0)!!
        assertEquals(9, race9.tableId)
        assertEquals(1, race9.actions[MonsterAction.STAND]!!.frame)
        assertEquals(7, race9.actions[MonsterAction.STAND]!!.skip)

        val race33 = MonsterActionResolver.resolve(33, 0)!!
        assertEquals(25, race33.tableId)
        assertEquals(70, race33.actions[MonsterAction.WALK]!!.start)
        assertEquals(10, race33.actions[MonsterAction.WALK]!!.frame)
    }

    @Test
    fun resolvesRace50ByAppearanceUsingOriginalCaseTable() {
        assertEquals(36, MonsterActionResolver.resolve(50, 23)!!.tableId)
        assertEquals(37, MonsterActionResolver.resolve(50, 24)!!.tableId)
        assertEquals(35, MonsterActionResolver.resolve(50, 26)!!.tableId)
        assertEquals(41, MonsterActionResolver.resolve(50, 35)!!.tableId)
        assertEquals(46, MonsterActionResolver.resolve(50, 42)!!.tableId)
        assertEquals(35, MonsterActionResolver.resolve(50, 999)!!.tableId)
    }

    @Test
    fun unknownRaceRemainsUnmappedAndDirectionSlotIsNotGuessed() {
        assertNull(MonsterActionResolver.resolve(101, 0))
        val set = MonsterActionResolver.resolve(10, 0)!!
        assertNull(MonsterActionResolver.frameIndex(set, MonsterAction.WALK, -1, 0))
        assertNull(MonsterActionResolver.frameIndex(set, MonsterAction.WALK, 8, 0))
        assertNull(MonsterActionResolver.frameIndex(set, MonsterAction.WALK, 0, 10))
        assertEquals(10 + 3 * 10 + 5, MonsterActionResolver.frameIndex(set, MonsterAction.WALK, 3, 5))
    }
}

package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonsterActionResolverTest {
    @Test
    fun resolvesDirectRaceTablesFromPrimaryAnniversarySource() {
        val race9 = MonsterActionResolver.resolve(9, 0)!!
        assertEquals(9, race9.tableId)
        assertEquals(1, race9.actions[MonsterAction.STAND]!!.frame)
        assertEquals(7, race9.actions[MonsterAction.STAND]!!.skip)

        val race13 = MonsterActionResolver.resolve(13, 0)!!
        assertEquals(13, race13.tableId)

        val race33 = MonsterActionResolver.resolve(33, 0)!!
        assertEquals(25, race33.tableId)
        assertEquals(70, race33.actions[MonsterAction.WALK]!!.start)
        assertEquals(10, race33.actions[MonsterAction.WALK]!!.frame)

        val race101 = MonsterActionResolver.resolve(101, 0)!!
        assertEquals(112, race101.tableId)
    }

    @Test
    fun resolvesAppearanceOverridesAndFallbacksExactly() {
        assertEquals(111, MonsterActionResolver.resolve(10, 264)!!.tableId)
        assertEquals(64, MonsterActionResolver.resolve(19, 258)!!.tableId)
        assertEquals(110, MonsterActionResolver.resolve(19, 252)!!.tableId)
        assertEquals(119, MonsterActionResolver.resolve(23, 810)!!.tableId)
        assertEquals(87, MonsterActionResolver.resolve(45, 523)!!.tableId)
        assertEquals(56, MonsterActionResolver.resolve(47, 221)!!.tableId)
        assertEquals(115, MonsterActionResolver.resolve(47, 334)!!.tableId)
        assertEquals(35, MonsterActionResolver.resolve(50, 26)!!.tableId)
        assertEquals(41, MonsterActionResolver.resolve(50, 35)!!.tableId)
        assertEquals(46, MonsterActionResolver.resolve(50, 42)!!.tableId)
        assertEquals(49, MonsterActionResolver.resolve(50, 88)!!.tableId)
        assertEquals(35, MonsterActionResolver.resolve(50, 999)!!.tableId)
        assertEquals(118, MonsterActionResolver.resolve(85, 1200)!!.tableId)
        assertEquals(59, MonsterActionResolver.resolve(86, 223)!!.tableId)
    }

    @Test
    fun keepsUnmappedRacesAndUnverifiedDirectionSlotsExplicit() {
        assertNull(MonsterActionResolver.resolve(102, 0))
        val set = MonsterActionResolver.resolve(10, 0)!!
        assertNull(MonsterActionResolver.frameIndex(set, MonsterAction.WALK, -1, 0))
        assertNull(MonsterActionResolver.frameIndex(set, MonsterAction.WALK, 8, 0))
        assertNull(MonsterActionResolver.frameIndex(set, MonsterAction.WALK, 0, 10))
        assertEquals(64 + 3 * 8 + 5, MonsterActionResolver.frameIndex(set, MonsterAction.WALK, 3, 5))
        assertTrue(MonsterActionResolver.supportedTableIds().contains(119))
        assertTrue(MonsterActionResolver.supportedTableIds().size >= 100)
    }
}

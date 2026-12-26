package com.ybmir2.preview.logic

import org.junit.Assert.*
import org.junit.Test

class HumWeaponBreakClockTest {
    @Test fun startActivatesFrameZeroWithoutResettingTheOriginalClock() {
        val started = HumWeaponBreakClock.start(
            HumWeaponBreakClock.State(active = false, currentFrame = 4, lastAdvanceAtMs = 900L)
        )
        assertTrue(started.active)
        assertEquals(0, started.currentFrame)
        assertEquals(900L, started.lastAdvanceAtMs)
        assertEquals(0, HumWeaponBreakClock.visibleFrame(started))
    }

    @Test fun advancesOnlyAfterStrictlyMoreThan120Milliseconds() {
        val started = HumWeaponBreakClock.start(HumWeaponBreakClock.State())
        assertEquals(started, HumWeaponBreakClock.tick(started, 120L))
        val advanced = HumWeaponBreakClock.tick(started, 121L)
        assertEquals(1, advanced.currentFrame)
        assertEquals(121L, advanced.lastAdvanceAtMs)
    }

    @Test fun fiveAdvancesDisableTheOverlay() {
        var state = HumWeaponBreakClock.start(HumWeaponBreakClock.State())
        for (now in listOf(121L, 242L, 363L, 484L)) {
            state = HumWeaponBreakClock.tick(state, now)
            assertTrue(state.active)
        }
        state = HumWeaponBreakClock.tick(state, 605L)
        assertFalse(state.active)
        assertEquals(5, state.currentFrame)
        assertNull(HumWeaponBreakClock.visibleFrame(state))
    }

    @Test fun reactivationKeepsThePreviousRunTickValue() {
        var state = HumWeaponBreakClock.start(HumWeaponBreakClock.State())
        state = HumWeaponBreakClock.tick(state, 121L)
        state = HumWeaponBreakClock.tick(state, 242L)
        state = HumWeaponBreakClock.tick(state, 363L)
        state = HumWeaponBreakClock.tick(state, 484L)
        state = HumWeaponBreakClock.tick(state, 605L)
        val restarted = HumWeaponBreakClock.start(state)
        assertEquals(605L, restarted.lastAdvanceAtMs)
        assertEquals(restarted, HumWeaponBreakClock.tick(restarted, 725L))
        assertEquals(1, HumWeaponBreakClock.tick(restarted, 726L).currentFrame)
    }

    @Test fun inactiveClockDoesNotAdvance() {
        val state = HumWeaponBreakClock.State()
        assertEquals(state, HumWeaponBreakClock.tick(state, 10_000L))
        assertNull(HumWeaponBreakClock.visibleFrame(state))
    }
}

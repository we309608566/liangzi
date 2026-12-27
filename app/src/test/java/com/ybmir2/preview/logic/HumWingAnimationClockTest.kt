package com.ybmir2.preview.logic

import org.junit.Assert.*
import org.junit.Test

class HumWingAnimationClockTest {
    @Test fun ordinaryWingUsesActorFrameIntervalAndStrictGreaterThan() {
        val initial = HumWingAnimationClock.State(frame = 0, lastTickMs = 100L)
        assertEquals(initial, HumWingAnimationClock.tick(initial, 2, 20, 90, 190L))
        val advanced = HumWingAnimationClock.tick(initial, 2, 20, 90, 191L)
        assertEquals(1, advanced.frame)
        assertEquals(191L, advanced.lastTickMs)
    }

    @Test fun ordinaryWingWrapsEightFramesAndStopsAdvancingAtActorFrame64() {
        val last = HumWingAnimationClock.State(frame = 7, lastTickMs = 100L)
        val wrapped = HumWingAnimationClock.tick(last, 2, 63, 90, 191L)
        assertEquals(0, wrapped.frame)
        assertEquals(last, HumWingAnimationClock.tick(last, 2, 64, 90, 191L))
    }

    @Test fun feature50UsesIndependent100msClockAndTogglesAtWrap() {
        val initial = HumWingAnimationClock.State(frame = 0, lastTickMs = 100L)
        assertEquals(initial, HumWingAnimationClock.tick(initial, 50, 536, 90, 200L))
        val advanced = HumWingAnimationClock.tick(initial, 50, 536, 90, 201L)
        assertEquals(1, advanced.frame)
        var state = advanced.copy(frame = 19)
        state = HumWingAnimationClock.tick(state, 50, 536, 90, 302L)
        assertEquals(0, state.frame)
        assertTrue(state.alternateFlag)
        assertEquals(state, HumWingAnimationClock.tick(state, 50, 537, 90, 500L))
    }

    @Test fun noEffectDoesNotAdvanceClock() {
        val initial = HumWingAnimationClock.State(frame = 4, lastTickMs = 10L)
        assertEquals(initial, HumWingAnimationClock.tick(initial, 0, 0, 100, 500L))
    }
}

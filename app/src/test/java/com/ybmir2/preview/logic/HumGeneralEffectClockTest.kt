package com.ybmir2.preview.logic

import org.junit.Assert.*
import org.junit.Test

class HumGeneralEffectClockTest {
    @Test fun advancesOnlyAfterStrictlyMoreThan120Ms() {
        val initial = HumGeneralEffectClock.State(generalAnimationCount = 8, bubbleStruck = 2, lastTickMs = 100L)
        assertEquals(initial, HumGeneralEffectClock.tick(initial, 220L))
        val next = HumGeneralEffectClock.tick(initial, 221L)
        assertEquals(9, next.generalAnimationCount)
        assertEquals(3, next.bubbleStruck)
        assertEquals(221L, next.lastTickMs)
    }

    @Test fun struckEntryResetsBubbleCounterButKeepsGeneralCounter() {
        val initial = HumGeneralEffectClock.State(generalAnimationCount = 42, bubbleStruck = 7, lastTickMs = 10L)
        val entered = HumGeneralEffectClock.beginStruck(initial, 500L)
        assertEquals(42, entered.generalAnimationCount)
        assertEquals(0, entered.bubbleStruck)
        assertEquals(500L, entered.lastTickMs)
    }

    @Test fun generalCounterWrapsAfterOneHundredThousand() {
        val initial = HumGeneralEffectClock.State(generalAnimationCount = 100000, bubbleStruck = 0, lastTickMs = 0L)
        val next = HumGeneralEffectClock.tick(initial, 121L)
        assertEquals(0, next.generalAnimationCount)
        assertEquals(1, next.bubbleStruck)
    }
}

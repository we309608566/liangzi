package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HumSpellCastRuntimeTest {
    @Test fun beginsWithDelphiEffectSpecificFrameCount() {
        val runtime = HumSpellCastRuntime()
        val state = runtime.beginCast(26)
        assertTrue(state.active)
        assertEquals(26, state.effectNumber)
        assertEquals(20, state.spellFrameCount)
        assertEquals(0, state.currentEffectFrame)
        assertEquals(0, state.serverMagicCode)
    }

    @Test fun dispatchesServerMagicOnlyAtTheSourceDefinedLaunchFrame() {
        val runtime = HumSpellCastRuntime()
        runtime.beginCast(1)
        repeat(9) { assertNull(runtime.onEffectFrameAdvanced().launchMagicCode) }
        assertEquals(9, runtime.snapshot().currentEffectFrame)
        val event = runtime.onServerMagicResult(731)
        assertEquals(731, event.launchMagicCode)
        assertEquals(0, event.snapshot.serverMagicCode)
        assertNull(runtime.onEffectFrameAdvanced().launchMagicCode)
    }

    @Test fun serverResultMayArriveBeforeTheLaunchFrame() {
        val runtime = HumSpellCastRuntime()
        runtime.beginCast(22)
        assertNull(runtime.onServerMagicResult(42).launchMagicCode)
        repeat(8) { assertNull(runtime.onEffectFrameAdvanced().launchMagicCode) }
        assertEquals(42, runtime.onEffectFrameAdvanced().launchMagicCode)
        assertEquals(0, runtime.snapshot().serverMagicCode)
    }

    @Test fun repeatedServerResultCannotDispatchTwice() {
        val runtime = HumSpellCastRuntime()
        runtime.beginCast(1)
        runtime.onServerMagicResult(99)
        repeat(9) { runtime.onEffectFrameAdvanced() }
        assertNull(runtime.onServerMagicResult(99).launchMagicCode)
    }

    @Test fun sourceClockWaitsAtFrameCountMinusTwoUntilServerResult() {
        val runtime = HumSpellCastRuntime()
        runtime.beginCast(1, 100, 109, 100L, 0L, true)
        repeat(8) { index -> assertTrue(runtime.onActorTick((index + 1) * 101L).actorFrameAdvanced) }
        assertEquals(8, runtime.snapshot().currentEffectFrame)
        val waiting = runtime.onActorTick(909L)
        assertFalse(waiting.actorFrameAdvanced)
        assertEquals(8, waiting.snapshot.currentEffectFrame)
        runtime.onServerMagicResult(731, 910L)
        val launch = runtime.onActorTick(1011L)
        assertEquals(9, launch.snapshot.currentEffectFrame)
        assertEquals(731, launch.launchMagicCode)
        assertEquals(0, launch.snapshot.serverMagicCode)
        assertTrue(launch.snapshot.launchDispatched)
    }

    @Test fun localPlayerTimeoutIsStrictlyGreaterThanThreeSeconds() {
        val runtime = HumSpellCastRuntime()
        runtime.beginCast(1, 0, 20, 100L, 0L, true)
        repeat(8) { index -> runtime.onActorTick((index + 1) * 101L) }
        val atBoundary = runtime.onActorTick(3000L)
        assertFalse(atBoundary.timedOut)
        assertFalse(atBoundary.actorFrameAdvanced)
        val afterBoundary = runtime.onActorTick(3001L)
        assertTrue(afterBoundary.timedOut)
        assertTrue(afterBoundary.actorFrameAdvanced)
        assertEquals(0, afterBoundary.snapshot.serverMagicCode)
        assertTrue(afterBoundary.snapshot.timedOut)
    }

    @Test fun remoteActorTimeoutIsStrictlyGreaterThanTwoSeconds() {
        val runtime = HumSpellCastRuntime()
        runtime.beginCast(1, 0, 20, 180L, 0L, false)
        repeat(8) { index -> runtime.onActorTick((index + 1) * 101L) }
        val atBoundary = runtime.onActorTick(2000L)
        assertFalse(atBoundary.timedOut)
        val afterBoundary = runtime.onActorTick(2001L)
        assertTrue(afterBoundary.timedOut)
        assertTrue(afterBoundary.actorFrameAdvanced)
    }

    @Test fun negativeServerCodeKeepsActorAtWaitGateUntilTimeout() {
        val runtime = HumSpellCastRuntime()
        runtime.beginCast(1, 0, 20, 100L, 0L, true)
        repeat(8) { index -> runtime.onActorTick((index + 1) * 101L) }
        runtime.onServerMagicResult(-1, 900L)
        val waiting = runtime.onActorTick(909L)
        assertFalse(waiting.actorFrameAdvanced)
        assertEquals(-1, waiting.snapshot.serverMagicCode)
    }

    @Test fun remoteActorUsesDelphiEighteenSpeedFactor() {
        val runtime = HumSpellCastRuntime()
        runtime.beginCast(1, 0, 20, 180L, 0L, false)
        assertFalse(runtime.onActorTick(100L).actorFrameAdvanced)
        assertTrue(runtime.onActorTick(101L).actorFrameAdvanced)
    }


    @Test fun actorAnimationContinuesAfterOneShotMagicDispatch() {
        val runtime = HumSpellCastRuntime()
        runtime.beginCast(1, 0, 20, 100L, 0L, true)
        runtime.onServerMagicResult(731, 1L)
        repeat(9) { index -> runtime.onActorTick((index + 1) * 101L) }
        assertTrue(runtime.snapshot().launchDispatched)
        val before = runtime.snapshot().currentActorFrame
        val next = runtime.onActorTick(1010L)
        assertTrue(next.actorFrameAdvanced)
        assertEquals(before + 1, next.snapshot.currentActorFrame)
        assertNull(next.launchMagicCode)
    }

    @Test fun sourceResultArrivingAfterTimeoutIsIgnored() {
        val runtime = HumSpellCastRuntime()
        runtime.beginCast(1, 0, 20, 100L, 0L, true)
        val late = runtime.onServerMagicResult(731, 3001L)
        assertTrue(late.timedOut)
        assertEquals(0, late.snapshot.serverMagicCode)
        assertNull(late.launchMagicCode)
        val later = runtime.onServerMagicResult(731, 3100L)
        assertEquals(0, later.snapshot.serverMagicCode)
        assertTrue(later.snapshot.timedOut)
    }

    @Test fun sourceClockAdvancesOntoInclusiveActorEndFrameAndThenStops() {
        val runtime = HumSpellCastRuntime()
        runtime.beginCast(1, 4, 6, 100L, 0L, true)
        assertTrue(runtime.onActorTick(101L).actorFrameAdvanced)
        assertEquals(5, runtime.snapshot().currentActorFrame)
        assertTrue(runtime.onActorTick(202L).actorFrameAdvanced)
        assertEquals(6, runtime.snapshot().currentActorFrame)
        val finished = runtime.onActorTick(303L)
        assertFalse(finished.actorFrameAdvanced)
        assertEquals(6, finished.snapshot.currentActorFrame)
    }

    @Test fun sourceClockEndsAttachedOverlayAfterInclusiveActorEndFrame() {
        val runtime = HumSpellCastRuntime()
        runtime.beginCast(1, 4, 5, 100L, 0L, true)
        assertTrue(runtime.onActorTick(101L).actorFrameAdvanced)
        assertEquals(5, runtime.snapshot().currentActorFrame)
        assertTrue(runtime.snapshot().active)
        val ended = runtime.onActorTick(202L)
        assertTrue(ended.actorActionEnded)
        assertFalse(ended.snapshot.active)
        assertEquals(5, ended.snapshot.currentActorFrame)
    }

    @Test fun finishAndResetClearCastState() {
        val runtime = HumSpellCastRuntime()
        runtime.beginCast(43)
        runtime.onServerMagicResult(5)
        val state = runtime.finishCast()
        assertFalse(state.active)
        assertEquals(0, state.effectNumber)
        assertEquals(0, state.currentEffectFrame)
        assertEquals(0, state.serverMagicCode)
        assertFalse(runtime.reset().active)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidEffectNumber() {
        HumSpellCastRuntime().beginCast(0)
    }
}

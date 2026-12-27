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
        repeat(8) {
            assertNull(runtime.onEffectFrameAdvanced().launchMagicCode)
        }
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
        repeat(8) {
            assertNull(runtime.onEffectFrameAdvanced().launchMagicCode)
        }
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

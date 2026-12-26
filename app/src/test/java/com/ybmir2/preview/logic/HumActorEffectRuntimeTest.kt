package com.ybmir2.preview.logic

import org.junit.Assert.*
import org.junit.Test

class HumActorEffectRuntimeTest {
    @Test fun hitOverlayRequiresAnExplicitAttackEvent() {
        val runtime = HumActorEffectRuntime()
        assertNull(runtime.sceneInput(0).hitAction)

        runtime.beginHitAction(HumActorEffectSceneBuilder.HitAction.FIRE_HIT)
        assertEquals(HumActorEffectSceneBuilder.HitAction.FIRE_HIT, runtime.sceneInput(0).hitAction)
        assertEquals(0, runtime.sceneInput(0).actionFrameOffset)
    }

    @Test fun hitFrameOffsetFollowsActorActionAndClearsWhenActionEnds() {
        val runtime = HumActorEffectRuntime()
        runtime.beginHitAction(HumActorEffectSceneBuilder.HitAction.CRUSH_HIT)
        runtime.updateHitActionFrame(3)
        assertEquals(3, runtime.sceneInput(5).actionFrameOffset)

        runtime.finishHitAction()
        assertNull(runtime.sceneInput(5).hitAction)
        assertEquals(0, runtime.sceneInput(5).actionFrameOffset)
    }

    @Test fun weaponBreakIsDrivenOnlyByItsExplicitEventAndClock() {
        val runtime = HumActorEffectRuntime()
        assertNull(runtime.sceneInput(2).weaponBreakFrame)

        runtime.triggerWeaponBreak()
        assertEquals(0, runtime.sceneInput(2).weaponBreakFrame)

        runtime.tick(120L)
        assertEquals(0, runtime.sceneInput(2).weaponBreakFrame)
        runtime.tick(121L)
        assertEquals(1, runtime.sceneInput(2).weaponBreakFrame)
    }

    @Test fun weaponBreakDisappearsAfterFiveClockAdvances() {
        val runtime = HumActorEffectRuntime()
        runtime.triggerWeaponBreak()
        for (now in listOf(121L, 242L, 363L, 484L)) {
            runtime.tick(now)
            assertNotNull(runtime.sceneInput(0).weaponBreakFrame)
        }
        runtime.tick(605L)
        assertNull(runtime.sceneInput(0).weaponBreakFrame)
    }

    @Test fun hitAndWeaponBreakCanBeActiveAtTheSameTime() {
        val runtime = HumActorEffectRuntime()
        runtime.beginHitAction(HumActorEffectSceneBuilder.HitAction.POWER_HIT)
        runtime.updateHitActionFrame(2)
        runtime.triggerWeaponBreak()
        val input = runtime.sceneInput(7)

        assertEquals(HumActorEffectSceneBuilder.HitAction.POWER_HIT, input.hitAction)
        assertEquals(2, input.actionFrameOffset)
        assertEquals(0, input.weaponBreakFrame)
    }
}

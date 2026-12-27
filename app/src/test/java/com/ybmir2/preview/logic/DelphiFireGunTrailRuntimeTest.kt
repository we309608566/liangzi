package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DelphiFireGunTrailRuntimeTest {
    private fun tick(runtime: DelphiFireGunTrailRuntime, time: Long, rx: Int = 10, ry: Int = 10, casterX: Int = 10, casterY: Int = 10, x: Int = time.toInt(), y: Int = 200) =
        runtime.tick(time, rx, ry, casterX, casterY, x, y)

    @Test fun sixNodeTrailAdvancesOnlyAfterStrictlyMoreThanFiftyMilliseconds() {
        val runtime = DelphiFireGunTrailRuntime(createdAtMs = 1_000L)
        assertEquals(0, tick(runtime, 1_050L).nodes[0].fireNumber)
        val first = tick(runtime, 1_051L)
        assertEquals(6, first.nodes.size)
        assertEquals(1, first.nodes[0].fireNumber)
        assertEquals(1_051, first.nodes[0].x)
        val second = tick(runtime, 1_102L)
        assertEquals(1, second.nodes[0].fireNumber)
        assertEquals(2, second.nodes[1].fireNumber)
    }

    @Test fun emissionLimitUsesStrictGreaterThanEightHundredMilliseconds() {
        val runtime = DelphiFireGunTrailRuntime(createdAtMs = 2_000L)
        assertFalse(tick(runtime, 2_800L).outOfOil)
        val stopped = tick(runtime, 2_851L)
        assertTrue(stopped.outOfOil)
        assertEquals(1, stopped.nodes[0].fireNumber)
    }

    @Test fun casterDistanceStopsEmissionWithoutDiscardingExistingTrail() {
        val runtime = DelphiFireGunTrailRuntime(createdAtMs = 0L)
        tick(runtime, 51L)
        val stopped = tick(runtime, 102L, rx = 15, casterX = 10)
        assertTrue(stopped.outOfOil)
        assertEquals(1, stopped.nodes[0].fireNumber)
    }

    @Test fun visibleFramesAreFireNumberMinusOneAndOnlyNumbersOneThroughSix() {
        val runtime = DelphiFireGunTrailRuntime(createdAtMs = 0L)
        tick(runtime, 51L)
        val visible = runtime.visibleNodes()
        // Delphi increments FireNodes[i] in place while iterating downwards,
        // then copies it to i+1. The first emission therefore fills all six
        // slots with FireNumber=1, not only slot zero.
        assertEquals(6, visible.size)
        assertTrue(visible.all { it.second == 0 && it.first.fireNumber == 1 })
    }

    @Test fun trailEventuallyFinishesAfterEmissionStopsAndNodesAgeOut() {
        val runtime = DelphiFireGunTrailRuntime(createdAtMs = 0L)
        tick(runtime, 51L, rx = 15, casterX = 10)
        var time = 102L
        repeat(12) { tick(runtime, time, rx = 15, casterX = 10); time += 51L }
        assertTrue(runtime.snapshot().finished)
    }
}

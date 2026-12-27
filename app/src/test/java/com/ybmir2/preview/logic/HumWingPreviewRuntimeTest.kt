package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class HumWingPreviewRuntimeTest {
    @Test fun seedUsesOneSharedActorCreationTickOrigin() {
        val runtime = HumWingPreviewRuntime()
        runtime.seed(1_000L)
        assertEquals(0, runtime.snapshot().frame)
        assertEquals(1_000L, runtime.snapshot().lastTickMs)

        runtime.tick(1, actorFrame = 0, actorFrameTimeMs = 90, nowMs = 1_091L)
        assertEquals(1, runtime.snapshot().frame)
        assertEquals(1_091L, runtime.snapshot().lastTickMs)

        // The clock uses a strict greater-than comparison: 1 ms is not enough.
        runtime.tick(1, actorFrame = 0, actorFrameTimeMs = 90, nowMs = 1_092L)
        assertEquals(1, runtime.snapshot().frame)
        runtime.tick(1, actorFrame = 0, actorFrameTimeMs = 90, nowMs = 1_182L)
        assertEquals(2, runtime.snapshot().frame)
        assertEquals(1_182L, runtime.snapshot().lastTickMs)
    }

    @Test fun actionFrameChangesDoNotResetSharedWingClock() {
        val runtime = HumWingPreviewRuntime()
        runtime.seed(2_000L)
        runtime.tick(1, actorFrame = 0, actorFrameTimeMs = 90, nowMs = 2_091L)
        val tickAfterFirstFrame = runtime.snapshot().lastTickMs

        runtime.tick(1, actorFrame = 64, actorFrameTimeMs = 90, nowMs = 2_500L)
        runtime.tick(1, actorFrame = 0, actorFrameTimeMs = 90, nowMs = 2_501L)
        assertEquals(tickAfterFirstFrame, 2_091L)
        assertEquals(2_501L, runtime.snapshot().lastTickMs)
        assertEquals(2, runtime.snapshot().frame)
    }

    @Test fun specialFeatureUsesTheSameClockAndTogglesAlternateFlagOnWrap() {
        val runtime = HumWingPreviewRuntime()
        runtime.seed(0L)
        repeat(20) { index ->
            runtime.tick(50, actorFrame = 100, actorFrameTimeMs = 90, nowMs = (index + 1) * 101L)
        }
        assertEquals(0, runtime.snapshot().frame)
        assertEquals(true, runtime.snapshot().alternateFlag)
    }
}

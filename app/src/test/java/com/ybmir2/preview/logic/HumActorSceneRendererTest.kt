package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class HumActorSceneRendererTest {
    @Test fun emptyMagicDrawListReleasesEveryPreviouslyPinnedFrame() {
        val oldFrames = setOf(
            HumActorSceneRenderer.FrameKey(4, 100),
            HumActorSceneRenderer.FrameKey(5, 200)
        )
        val next = HumActorSceneRenderer.nextPinnedMagicFrames(
            previous = oldFrames,
            requested = emptySet(),
            loaded = emptySet()
        )
        assertEquals(emptySet<HumActorSceneRenderer.FrameKey>(), next)
        assertEquals(oldFrames, oldFrames - next)
    }

    @Test fun keepsStillRequestedFramesAndAddsNewlyLoadedFrames() {
        val retained = HumActorSceneRenderer.FrameKey(4, 100)
        val removed = HumActorSceneRenderer.FrameKey(4, 101)
        val loaded = HumActorSceneRenderer.FrameKey(5, 200)
        val next = HumActorSceneRenderer.nextPinnedMagicFrames(
            previous = setOf(retained, removed),
            requested = setOf(retained),
            loaded = setOf(loaded)
        )
        assertEquals(setOf(retained, loaded), next)
        assertEquals(setOf(removed), setOf(retained, removed) - next)
    }
}

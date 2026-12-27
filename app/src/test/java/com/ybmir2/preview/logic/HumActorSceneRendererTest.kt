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

    @Test fun magicDrawCoordinatesApplySceneAnchorAndHalfCellExactlyOnce() {
        val resolved = HumActorSceneRenderer.ResolvedMagicDrawCommand(
            drawCommand = MagicDrawCmd(
                assetKey = "Magic",
                spriteIndex = 930,
                drawX = 100,
                drawY = 80,
                layer = 3
            ),
            libraryId = 7
        )

        val combined = HumActorSceneRenderer.buildCombinedDrawList(
            actorParts = emptyList(),
            magicCommands = listOf(resolved),
            anchorX = 20f,
            anchorY = 30f
        )

        assertEquals(1, combined.size)
        assertEquals(56f, combined.single().offsetX, 0f) // 100 - 20 - 24
        assertEquals(34f, combined.single().offsetY, 0f) // 80 - 30 - 16
        assertEquals(7, combined.single().libraryId)
        assertEquals(930, combined.single().spriteIndex)
    }

    @Test fun combinedMagicCommandsAreOrderedByLayerThenWorldY() {
        fun resolved(frame: Int, x: Int, y: Int, layer: Int) =
            HumActorSceneRenderer.ResolvedMagicDrawCommand(
                MagicDrawCmd("Magic", frame, x, y, layer),
                libraryId = 2
            )

        val combined = HumActorSceneRenderer.buildCombinedDrawList(
            actorParts = emptyList(),
            magicCommands = listOf(
                resolved(frame = 1, x = 10, y = 20, layer = 4),
                resolved(frame = 2, x = 30, y = 60, layer = 3),
                resolved(frame = 3, x = 40, y = 10, layer = 3)
            ),
            anchorX = 0f,
            anchorY = 0f
        )

        assertEquals(listOf(3, 2, 1), combined.map { it.spriteIndex })
        assertEquals(listOf(3, 3, 4), combined.map { it.layerOrder })
        assertEquals(listOf(10f, 60f, 20f), combined.map { it.sortY })
    }

}

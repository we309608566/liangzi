package com.ybmir2.preview.logic

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class MagicDrawListTest {
    @After fun cleanup() = MagicEntityManager.clear()

    private fun def(id: Int, layer: Int, key: String = "Magic") = MagicDef(
        magicId = id,
        name = "magic-$id",
        wilAssetKey = key,
        startIndex = id * 10,
        frameCount = 2,
        frameTimeMs = 50,
        loop = true,
        layer = layer
    )

    @Test fun collectionCarriesAssetKeyAndSortsMagicByLayerThenYThenX() {
        MagicEntityManager.add(MagicEntity(def(1, 3), 100, 40))
        MagicEntityManager.add(MagicEntity(def(2, 1, "Magic2"), 50, 90))
        MagicEntityManager.add(MagicEntity(def(3, 3), 20, 10))
        val commands = HumActorSceneRenderer.collectMagicDrawList()

        assertEquals(listOf(2, 3, 1), commands.map { it.spriteIndex / 10 })
        assertEquals("Magic2", commands.first().assetKey)
        assertEquals(50, commands.first().drawX)
        assertEquals(90, commands.first().drawY)
    }

    @Test fun combinedSceneSortsActorAndMagicByLayerThenY() {
        val actor = HumActorSceneBuilder.Part(
            libraryId = 1,
            libraryKey = "WHumImg",
            frameIndex = 7,
            layer = HumLayerComposition.Layer.BODY
        )
        val magic = listOf(
            HumActorSceneRenderer.ResolvedMagicDrawCommand(
                MagicDrawCmd("Magic", 20, 400, 500, 0), 4
            ),
            HumActorSceneRenderer.ResolvedMagicDrawCommand(
                MagicDrawCmd("Magic2", 21, 400, 200, 1), 5
            ),
            HumActorSceneRenderer.ResolvedMagicDrawCommand(
                MagicDrawCmd("Magic", 22, 400, 400, 1), 4
            )
        )

        val drawList = HumActorSceneRenderer.buildCombinedDrawList(
            actorParts = listOf(actor),
            magicCommands = magic,
            anchorX = 100f,
            anchorY = 300f
        )

        assertEquals(listOf(0, 1, 1, 1), drawList.map { it.layerOrder })
        assertEquals(listOf(500f, 200f, 300f, 400f), drawList.map { it.sortY })
        assertEquals(276f, drawList.first().offsetX)
        assertEquals(184f, drawList.first().offsetY)
    }
}

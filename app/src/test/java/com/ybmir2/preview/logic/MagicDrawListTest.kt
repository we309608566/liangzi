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

    @Test fun collectionCarriesAssetKeyAndSortsByLayerThenYThenX() {
        MagicEntityManager.add(MagicEntity(def(1, 3), 100, 40))
        MagicEntityManager.add(MagicEntity(def(2, 1, "Magic2"), 50, 90))
        MagicEntityManager.add(MagicEntity(def(3, 3), 20, 10))
        val commands = HumActorSceneRenderer.collectMagicDrawList()

        assertEquals(listOf(2, 3, 1), commands.map { it.spriteIndex / 10 })
        assertEquals("Magic2", commands.first().assetKey)
        assertEquals(50, commands.first().drawX)
        assertEquals(90, commands.first().drawY)
    }

    @Test fun magicOffsetsUseDelphiCellCenterAndWILHotOffsets() {
        val command = MagicDrawCmd(
            assetKey = "Magic",
            spriteIndex = 12,
            drawX = 400,
            drawY = 300,
            layer = 1
        )
        assertEquals(
            listOf(376f, 284f),
            HumActorSceneRenderer.buildMagicOffsets(listOf(command), 0f, 0f).toList()
        )
    }
}

package com.ybmir2.preview.logic

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MagicEntityManagerTest {
    @After fun cleanup() {
        MagicEntityManager.clear()
        MagicResourceLookup.clear()
    }

    private fun definition(id: Int, layer: Int, x: Int, y: Int) = MagicDef(
        magicId = id,
        name = "magic-$id",
        startIndex = 100 + id,
        frameCount = 2,
        frameTimeMs = 50,
        loop = false,
        layer = layer,
        x = x,
        y = y
    )

    @Test fun createMagicUsesVerifiedDefinitionAndOverridesOnlyPosition() {
        val original = definition(51, 4, 10, 20)
        MagicResourceLookup.register(original)
        val entity = MagicEntityManager.createMagic(51, 400, 300)

        assertEquals(400, entity.def.x)
        assertEquals(300, entity.def.y)
        assertEquals(original.startIndex, entity.def.startIndex)
        assertEquals(original.frameCount, entity.def.frameCount)
        assertEquals(1, MagicEntityManager.size())
    }

    @Test fun renderListIsOrderedByLayerThenYThenX() {
        MagicEntityManager.add(MagicEntity(definition(1, 4, 50, 30)))
        MagicEntityManager.add(MagicEntity(definition(2, 2, 90, 90)))
        MagicEntityManager.add(MagicEntity(definition(3, 4, 20, 10)))
        val ordered = MagicEntityManager.getRenderList()

        assertEquals(listOf(2, 3, 1), ordered.map { it.def.magicId })
    }

    @Test fun tickRemovesFinishedEntities() {
        MagicEntityManager.add(MagicEntity(definition(1, 1, 0, 0)))
        MagicEntityManager.tick(1000L)
        MagicEntityManager.tick(1050L)
        MagicEntityManager.tick(1100L)

        assertTrue(MagicEntityManager.getRenderList().isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun unknownMagicIdIsNotGuessed() {
        MagicEntityManager.createMagic(999, 0, 0)
    }
}

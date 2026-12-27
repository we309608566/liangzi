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

    private fun definition(id: Int, layer: Int) = MagicDef(
        magicId = id,
        name = "magic-$id",
        wilAssetKey = if (id == 1) "Magic" else "Magic2",
        startIndex = 100 + id,
        frameCount = 2,
        frameTimeMs = 50,
        loop = false,
        layer = layer
    )

    @Test fun createMagicKeepsDefinitionAndUsesInstancePosition() {
        val original = definition(51, 4)
        MagicResourceLookup.registerTestDef(original)
        val entity = MagicEntityManager.createMagic(51, 400, 300)

        assertEquals(400, entity.x)
        assertEquals(300, entity.y)
        assertEquals(original, entity.def)
        assertEquals(1, MagicEntityManager.size())
    }

    @Test fun renderListIsLifecycleSnapshotInInsertionOrder() {
        val first = MagicEntity(definition(1, 4), 50, 30)
        val second = MagicEntity(definition(2, 2), 90, 90)
        val third = MagicEntity(definition(3, 4), 20, 10)
        MagicEntityManager.add(first)
        MagicEntityManager.add(second)
        MagicEntityManager.add(third)

        assertEquals(listOf(first, second, third), MagicEntityManager.getRenderList())
    }

    @Test fun tickRemovesFinishedEntities() {
        MagicEntityManager.add(MagicEntity(definition(1, 1), 0, 0))
        MagicEntityManager.tick(1000L)
        MagicEntityManager.tick(1050L)
        MagicEntityManager.tick(1100L)
        assertTrue(MagicEntityManager.getRenderList().isEmpty())
    }

    @Test(expected = NoSuchElementException::class)
    fun unknownMagicIdIsNotGuessed() {
        MagicEntityManager.createMagic(999, 0, 0)
    }
}

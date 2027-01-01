package com.mir2.preview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeaponLayerOrderTest {
    @Test
    fun preservesOriginalSexAndFrameSpecificWeaponOrder() {
        assertEquals(WeaponDrawLayer.BEHIND_BODY, WeaponLayerOrder.layer(0, 0))
        assertEquals(WeaponDrawLayer.FRONT_OF_HAIR, WeaponLayerOrder.layer(0, 8))
        assertEquals(WeaponDrawLayer.BEHIND_BODY, WeaponLayerOrder.layer(0, 192))
        assertEquals(WeaponDrawLayer.FRONT_OF_HAIR, WeaponLayerOrder.layer(1, 192))
        assertEquals(WeaponDrawLayer.FRONT_OF_HAIR, WeaponLayerOrder.layer(1, 8))
    }

    @Test
    fun rejectsInvalidSexAndFrameIndexes() {
        assertNull(WeaponLayerOrder.layer(-1, 0))
        assertNull(WeaponLayerOrder.layer(2, 0))
        assertNull(WeaponLayerOrder.layer(0, -1))
        assertNull(WeaponLayerOrder.layer(1, 600))
    }
}

package com.ybmir2.preview.index

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class AnimIndexLoaderTest {
    @Test fun parsesConfiguredGroup() {
        val group = AnimIndexLoader().parseRow("ice_roar,magic,magic.wil,128,22,false,additive,冰咆哮")
        assertNotNull(group)
        assertEquals("ice_roar", group!!.name)
        assertEquals(128, group.startRawIndex)
        assertEquals(22, group.frameCount)
        assertEquals("additive", group.blendMode)
    }

    @Test fun rejectsInvalidIndexAndFrameCount() {
        assertEquals(null, AnimIndexLoader().parseRow("broken,magic,magic.wil,-1,0,false,normal,bad"))
    }
}

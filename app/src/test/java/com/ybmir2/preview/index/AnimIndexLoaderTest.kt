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
        assertEquals(null, group.frameDelayMs)
    }

    @Test fun parsesExplicitActionTimingAndDirectionLayout() {
        val group = AnimIndexLoader().parseRow("hum_idle,body,Hum.wil,0,4,true,normal,idle,120,4,8")
        assertNotNull(group)
        assertEquals(120, group!!.frameDelayMs)
        assertEquals(4, group.skip)
        assertEquals(8, group.directionCount)
    }

    @Test fun rejectsInvalidIndexAndFrameCount() {
        assertEquals(null, AnimIndexLoader().parseRow("broken,magic,magic.wil,-1,0,false,normal,bad"))
    }

    @Test fun rejectsInvalidOptionalActionParameters() {
        assertEquals(null, AnimIndexLoader().parseRow("broken,body,Hum.wil,0,4,true,normal,idle,0,4,8"))
        assertEquals(null, AnimIndexLoader().parseRow("broken,body,Hum.wil,0,4,true,normal,idle,120,-1,8"))
    }
}

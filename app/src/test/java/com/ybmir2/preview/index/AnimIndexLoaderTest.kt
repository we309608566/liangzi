package com.ybmir2.preview.index

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimIndexLoaderTest {
    @Test
    fun doesNotReadLegacyCsvAnimationIndex() {
        val root = createTempDir(prefix = "ybmir2-client-")
        try {
            val legacy = File(root, "preview_config/anim_group.csv")
            legacy.parentFile?.mkdirs()
            legacy.writeText("name,type,wil,start,count,loop,blend,comment\nhum,body,Hum.wil,0,4,true,normal,idle")
            assertTrue(AnimIndexLoader().loadAllGroups(root).isEmpty())
        } finally {
            root.deleteRecursively()
        }
    }
}

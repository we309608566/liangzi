package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HumBubbleShieldSceneBuilderTest {
    private val base = HumActorSceneBuilder.Result(
        parts = listOf(HumActorSceneBuilder.Part(
            libraryId = 1,
            libraryKey = "WHumImg",
            frameIndex = 10,
            layer = HumLayerComposition.Layer.BODY
        )),
        missingLibraryKeys = emptySet()
    )

    @Test fun activeShieldAppendsMagicFrameAfterBaseActor() {
        val scene = HumBubbleShieldSceneBuilder.append(
            base,
            HumBubbleShieldSceneBuilder.Input(2, true, false, 0, 4),
            mapOf("WMagicImages" to 4)
        )
        assertEquals(listOf(
            HumLayerComposition.Layer.BODY,
            HumLayerComposition.Layer.BUBBLE_SHIELD
        ), scene.parts.map { it.layer })
        assertEquals(3891, scene.parts.last().frameIndex)
        assertEquals(4, scene.parts.last().libraryId)
    }

    @Test fun missingOptionalMagicLibraryDoesNotRemoveActor() {
        val scene = HumBubbleShieldSceneBuilder.append(
            base,
            HumBubbleShieldSceneBuilder.Input(0, true, true, 2, 9),
            emptyMap()
        )
        assertEquals(base.parts, scene.parts)
        assertTrue("WMagicImages" in scene.missingLibraryKeys)
    }

    @Test fun disabledShieldDoesNotAppendPart() {
        val scene = HumBubbleShieldSceneBuilder.append(
            base,
            HumBubbleShieldSceneBuilder.Input(0, false, false, 0, 0),
            mapOf("WMagicImages" to 4)
        )
        assertEquals(base, scene)
    }
}

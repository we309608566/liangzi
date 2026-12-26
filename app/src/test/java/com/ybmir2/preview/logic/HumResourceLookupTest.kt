package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HumResourceLookupTest {
    @Test fun builtInBodyUsesDressOffsetAndCurrentActionFrame() {
        assertEquals(
            HumResourceLookup.FrameRef("WHumImg", 3 * 600 + 27),
            HumResourceLookup.body(dress = 3, sex = 1, currentFrame = 27)
        )
    }

    @Test fun externalBodyUsesSexLocalFrameAndResolvedWilPath() {
        assertEquals(
            HumResourceLookup.FrameRef(
                "HumExternal:50",
                600 + 27,
                "Graphics/Human/50.wil"
            ),
            HumResourceLookup.body(dress = 101, sex = 1, currentFrame = 27)
        )
    }

    @Test fun builtInWeaponUsesWeaponOffsetAndCurrentActionFrame() {
        assertEquals(
            HumResourceLookup.FrameRef("WWeapon", 4 * 600 + 18),
            HumResourceLookup.weapon(weapon = 4, sex = 0, currentFrame = 18)
        )
    }

    @Test fun externalWeaponUsesSexLocalFrameAndResolvedWilPath() {
        assertEquals(
            HumResourceLookup.FrameRef(
                "WeaponExternal:100",
                600 + 18,
                "Graphics/Weapon/100.wil"
            ),
            HumResourceLookup.weapon(weapon = 201, sex = 1, currentFrame = 18)
        )
    }

    @Test fun hairUsesSharedLibraryAndClampedTwoSexVariantOffset() {
        assertEquals(
            HumResourceLookup.FrameRef("WHairImg", 600 * (2 + 1) + 42),
            HumResourceLookup.hair(
                hairFeature = 1,
                sex = 1,
                currentFrame = 42,
                hairImageCount = 3600
            )
        )
    }

    @Test fun baseHairVariantAndMissingHairLibraryProduceNoHairLayer() {
        assertNull(HumResourceLookup.hair(0, 0, 12, 3600))
        assertNull(HumResourceLookup.hair(1, 0, 12, 0))
    }
}

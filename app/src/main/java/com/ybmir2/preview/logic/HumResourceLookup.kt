package com.ybmir2.preview.logic

/**
 * Source-backed Hum part-to-WIL frame lookup rules from Delphi ClMain.pas
 * and THumActor.LoadSurface / feature initialization in Actor.pas.
 *
 * The returned library key identifies a resource library, not a global WIL index.
 * External paths are relative to the original client graphics directory.
 */
object HumResourceLookup {
    const val HUMAN_FRAME = 600

    data class FrameRef(
        val libraryKey: String,
        val frameIndex: Int,
        val externalWilPath: String? = null
    )

    fun body(dress: Int, sex: Int, currentFrame: Int): FrameRef {
        val fileIndex = (dress - sex) / 2
        return if (fileIndex < 50) {
            FrameRef("WHumImg", HUMAN_FRAME * dress + currentFrame)
        } else {
            FrameRef(
                "HumExternal:$fileIndex",
                HUMAN_FRAME * sex + currentFrame,
                "Graphics/Human/$fileIndex.wil"
            )
        }
    }

    fun weapon(weapon: Int, sex: Int, currentFrame: Int): FrameRef {
        val fileIndex = (weapon - sex) / 2
        return if (fileIndex < 100) {
            FrameRef("WWeapon", HUMAN_FRAME * weapon + currentFrame)
        } else {
            FrameRef(
                "WeaponExternal:$fileIndex",
                HUMAN_FRAME * sex + currentFrame,
                "Graphics/Weapon/$fileIndex.wil"
            )
        }
    }

    /**
     * hairFeature is the decoded HAIRfeature value. hairImageCount is the
     * image count of the original shared hair WIL library.
     */
    fun hair(
        hairFeature: Int,
        sex: Int,
        currentFrame: Int,
        hairImageCount: Int
    ): FrameRef? {
        if (hairImageCount <= 0) return null
        val hairCount = hairImageCount / HUMAN_FRAME / 2
        if (hairCount <= 0) return null
        val clampedHair = hairFeature.coerceAtMost(hairCount - 1)
        val hairVariant = clampedHair * 2
        if (hairVariant <= 1) return null
        val offset = HUMAN_FRAME * (hairVariant + sex)
        return FrameRef("WHairImg", offset + currentFrame)
    }
}

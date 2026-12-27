package com.ybmir2.preview.logic

/** Appends Delphi's Magic.wil bubble-defence pass after wings and before hit overlays. */
object HumBubbleShieldSceneBuilder {
    data class Input(
        val direction: Int,
        val shieldActive: Boolean,
        val currentActionIsStruck: Boolean,
        val currentBubbleStruck: Int,
        val generalAnimationCount: Int
    )

    fun append(
        base: HumActorSceneBuilder.Result,
        input: Input,
        libraryIds: Map<String, Int>
    ): HumActorSceneBuilder.Result {
        val ref = HumBubbleShieldResolver.resolve(
            stateActive = input.shieldActive,
            currentActionIsStruck = input.currentActionIsStruck,
            currentBubbleStruck = input.currentBubbleStruck,
            generalAnimationCount = input.generalAnimationCount
        ) ?: return base

        val libraryId = libraryIds[ref.libraryKey]
        if (libraryId == null || libraryId < 0) {
            return base.copy(missingLibraryKeys = base.missingLibraryKeys + ref.libraryKey)
        }

        val part = HumActorSceneBuilder.Part(
            libraryId = libraryId,
            libraryKey = ref.libraryKey,
            frameIndex = ref.frameIndex,
            layer = HumLayerComposition.Layer.BUBBLE_SHIELD
        )
        return HumActorSceneBuilder.Result(base.parts + part, base.missingLibraryKeys)
    }
}

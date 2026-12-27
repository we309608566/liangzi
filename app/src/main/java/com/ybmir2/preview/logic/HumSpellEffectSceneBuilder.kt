package com.ybmir2.preview.logic

/** Adds the actor-attached casting sprite at the exact DrawChr pass position. */
object HumSpellEffectSceneBuilder {
    fun append(
        base: HumActorSceneBuilder.Result,
        effectNumber: Int,
        currentEffectFrame: Int,
        worldX: Int?,
        worldY: Int?,
        libraryIds: Map<String, Int>
    ): HumActorSceneBuilder.Result {
        val ref = HumSpellEffectResolver.resolve(
            effectNumber = effectNumber,
            currentEffectFrame = currentEffectFrame,
            worldX = worldX,
            worldY = worldY
        ) ?: return base

        val libraryId = libraryIds[ref.libraryKey]
        if (libraryId == null || libraryId < 0) {
            return base.copy(missingLibraryKeys = base.missingLibraryKeys + ref.libraryKey)
        }

        val part = HumActorSceneBuilder.Part(
            libraryId = libraryId,
            libraryKey = ref.libraryKey,
            frameIndex = ref.frameIndex,
            layer = HumLayerComposition.Layer.SPELL_CAST_EFFECT
        )
        return HumActorSceneBuilder.Result(base.parts + part, base.missingLibraryKeys)
    }
}

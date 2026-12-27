package com.ybmir2.preview.logic

/**
 * Reproduces the wing draw branches in THumActor.DrawChr.
 *
 * The caller supplies the same per-call flags that Delphi passes to DrawChr.
 * This builder does not infer actor state, effect-feature activation, or
 * whether the main-self/focus-target branches are active.
 */
object HumWingSceneBuilder {
    data class Input(
        val effectFeature: Int,
        val direction: Int,
        val currentFrame: Int,
        val wingFrame: Int,
        val actorFrameTimeMs: Int,
        val isMainSelf: Boolean,
        val hasFocusOrMagicTarget: Boolean,
        val blend: Boolean,
        val boFlag: Boolean
    )

    fun append(
        base: HumActorSceneBuilder.Result,
        input: Input,
        libraryIds: Map<String, Int>
    ): HumActorSceneBuilder.Result {
        val ref = HumWingFrameResolver.resolve(
            effectFeature = input.effectFeature,
            direction = input.direction,
            currentFrame = input.currentFrame,
            wingFrame = input.wingFrame
        ) ?: return base

        // Feature 50 is the unconditional post-base blended pass in DrawChr.
        val layer = when (ref.placement) {
            HumWingFrameResolver.Placement.SPECIAL_EFFECT_OVERLAY ->
                HumLayerComposition.Layer.WING_SPECIAL_EFFECT_OVERLAY
            HumWingFrameResolver.Placement.BEHIND_ACTOR ->
                HumLayerComposition.Layer.WING_BEHIND_ACTOR
            HumWingFrameResolver.Placement.FRONT_ACTOR ->
                HumLayerComposition.Layer.WING_FRONT_ACTOR
        }

        if (!shouldDraw(input, ref.placement)) return base

        val libraryId = libraryIds[ref.libraryKey]
        if (libraryId == null || libraryId < 0) {
            return base.copy(missingLibraryKeys = base.missingLibraryKeys + ref.libraryKey)
        }

        val part = HumActorSceneBuilder.Part(
            libraryId = libraryId,
            libraryKey = ref.libraryKey,
            frameIndex = ref.frameIndex,
            layer = layer
        )

        // Directions 3..5 are emitted before the base weapon/body/hair list.
        // Other ordinary wings and feature 50 are emitted after that list.
        val parts = if (layer == HumLayerComposition.Layer.WING_BEHIND_ACTOR) {
            listOf(part) + base.parts
        } else {
            base.parts + part
        }
        return HumActorSceneBuilder.Result(parts, base.missingLibraryKeys)
    }

    private fun shouldDraw(
        input: Input,
        placement: HumWingFrameResolver.Placement
    ): Boolean {
        if (placement == HumWingFrameResolver.Placement.SPECIAL_EFFECT_OVERLAY) {
            return true
        }
        if (input.isMainSelf) return input.blend

        return if (placement == HumWingFrameResolver.Placement.BEHIND_ACTOR) {
            input.boFlag || (input.hasFocusOrMagicTarget && input.blend && !input.boFlag)
        } else {
            input.boFlag || (input.hasFocusOrMagicTarget && !input.boFlag)
        }
    }
}

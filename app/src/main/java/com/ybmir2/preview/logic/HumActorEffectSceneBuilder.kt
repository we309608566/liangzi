package com.ybmir2.preview.logic

/**
 * Appends the two Hum-specific overlay passes in the order used by
 * THumActor.DrawChr. This builder does not invent activation: a caller must
 * supply the hit action or active weapon-break frame from actor state.
 */
object HumActorEffectSceneBuilder {
    enum class HitAction(val effectNumber: Int) {
        POWER_HIT(1),
        LONG_HIT(2),
        WIDE_HIT(3),
        FIRE_HIT(4),
        CRUSH_HIT(6),
        TWIN_HIT(7)
    }

    data class Input(
        val direction: Int,
        val hitAction: HitAction? = null,
        val actionFrameOffset: Int = 0,
        /** Null means DoWeaponBreakEffect is not currently active. */
        val weaponBreakFrame: Int? = null
    )

    /**
     * Hit overlay is appended first, weapon-break overlay second, matching
     * Actor.pas DrawChr lines 3938-3960. Both use the shared actor origin;
     * decoded Delphi px/py offsets are applied by the native renderer.
     */
    fun append(
        base: HumActorSceneBuilder.Result,
        input: Input,
        libraryIds: Map<String, Int>
    ): HumActorSceneBuilder.Result {
        val refs = mutableListOf<Pair<HumLayerComposition.Layer, HumEffectFrameResolver.FrameRef>>()

        input.hitAction?.let { action ->
            HumEffectFrameResolver.hit(
                hitEffectNumber = action.effectNumber,
                direction = input.direction,
                actionFrameOffset = input.actionFrameOffset
            )?.let { refs += HumLayerComposition.Layer.HIT_EFFECT to it }
        }

        input.weaponBreakFrame?.let { frame ->
            HumEffectFrameResolver.weaponBreak(input.direction, frame)?.let {
                refs += HumLayerComposition.Layer.WEAPON_BREAK_EFFECT to it
            }
        }

        val missing = base.missingLibraryKeys.toMutableSet()
        val effectParts = refs.mapNotNull { (layer, ref) ->
            val id = libraryIds[ref.libraryKey]
            if (id == null || id < 0) {
                missing += ref.libraryKey
                null
            } else {
                HumActorSceneBuilder.Part(
                    libraryId = id,
                    libraryKey = ref.libraryKey,
                    frameIndex = ref.frameIndex,
                    layer = layer
                )
            }
        }
        return HumActorSceneBuilder.Result(base.parts + effectParts, missing)
    }
}

package com.ybmir2.preview.logic

/**
 * Reproduces the base Hum body-part ordering visible in Delphi THumActor.DrawChr.
 *
 * Delphi's WORDER[sex, currentFrame] selects whether the weapon is behind (0)
 * or in front (1) of the body/hair. Unknown values deliberately omit the weapon
 * instead of guessing an ordering.
 *
 * Hit and weapon-break effects are separate passes appended after the base
 * actor parts by HumActorEffectSceneBuilder.
 */
object HumLayerComposition {
    enum class Layer {
        BACK_WEAPON,
        BODY,
        HAIR,
        FRONT_WEAPON,
        WEAPON_GLIMMER,
        HIT_EFFECT,
        WEAPON_BREAK_EFFECT,
        WING_BEHIND_ACTOR,
        WING_FRONT_ACTOR,
        WING_SPECIAL_EFFECT_OVERLAY,
        BUBBLE_SHIELD,
        SPELL_CAST_EFFECT
    }

    data class Input(
        val bodyPresent: Boolean,
        val hairPresent: Boolean,
        val weaponPresent: Boolean,
        val weaponHidden: Boolean,
        val weaponOrder: Int?,
        val weaponGlimmerPresent: Boolean = false
    )

    /** Resolve weapon depth from Delphi WORDER[sex, currentFrame]. */
    fun resolveForFrame(
        sex: Int, currentFrame: Int, bodyPresent: Boolean, hairPresent: Boolean,
        weaponPresent: Boolean, weaponHidden: Boolean, weaponGlimmerPresent: Boolean = false
    ): List<Layer> = resolve(
        Input(bodyPresent, hairPresent, weaponPresent, weaponHidden,
            WorderTable.order(sex, currentFrame), weaponGlimmerPresent)
    )

    fun resolve(input: Input): List<Layer> {
        val hasWeapon = input.weaponPresent && !input.weaponHidden &&
            input.weaponOrder in setOf(0, 1)
        val result = mutableListOf<Layer>()

        fun addWeapon(layer: Layer) {
            result += layer
            if (input.weaponGlimmerPresent) result += Layer.WEAPON_GLIMMER
        }

        if (hasWeapon && input.weaponOrder == 0) addWeapon(Layer.BACK_WEAPON)
        if (input.bodyPresent) result += Layer.BODY
        if (input.hairPresent) result += Layer.HAIR
        if (hasWeapon && input.weaponOrder == 1) addWeapon(Layer.FRONT_WEAPON)

        return result
    }
}

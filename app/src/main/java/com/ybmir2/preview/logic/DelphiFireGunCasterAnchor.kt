package com.ybmir2.preview.logic

/**
 * Delphi TMagicEff captures FireMyselfX/Y once at construction, then DrawEff
 * subtracts the caster's current pixel position minus that original anchor.
 * This is caster-relative displacement, not camera scrolling.
 */
data class DelphiFireGunCasterDisplacement(val x: Int, val y: Int)

data class DelphiFireGunCasterAnchor(
    val fireMyselfX: Int,
    val fireMyselfY: Int
) {
    fun displacement(
        casterRx: Int,
        casterRy: Int,
        casterShiftX: Int,
        casterShiftY: Int
    ) = DelphiFireGunCasterDisplacement(
        x = casterRx * UNIT_X + casterShiftX - fireMyselfX,
        y = casterRy * UNIT_Y + casterShiftY - fireMyselfY
    )

    companion object {
        private const val UNIT_X = 48
        private const val UNIT_Y = 32

        fun capture(
            casterRx: Int,
            casterRy: Int,
            casterShiftX: Int,
            casterShiftY: Int
        ) = DelphiFireGunCasterAnchor(
            fireMyselfX = casterRx * UNIT_X + casterShiftX,
            fireMyselfY = casterRy * UNIT_Y + casterShiftY
        )
    }
}

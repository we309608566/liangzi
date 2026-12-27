package com.ybmir2.preview.logic

/**
 * Literal active-code projection of EffectBase, HitEffectBase and
 * GetEffectBase() from lzxsz/MIR2 GameOfMir/Client/magiceff.pas
 * at commit 98711dad31567d9a7e272956f6c5a2487000848.
 *
 * Indices are zero-based: PlayScn.NewMagic passes magnumb - 1.
 * This table is resource-base selection only; it does not invent frame
 * counts, frame delays, loop rules, or scene passes.
 */
data class DelphiMagicResourceSelection(
    val libraryKey: String,
    /** Null means the source branch leaves the base at its initial zero. */
    val frameBase: Int?,
    /** True when the source computes the base from world coordinates. */
    val coordinateDependent: Boolean = false
)

object DelphiMagicEffectMap {
    private val effectBase = intArrayOf(
        0, 200, 400, 600, 0, 900, 920, 940, 20, 940,
        940, 940, 0, 1380, 1500, 1520, 940, 1560, 1590, 1620,
        1650, 1680, 0, 0, 0, 3960, 1790, 0, 3880, 3920,
        3840, 0, 40, 130, 160, 190, 0, 210, 400, 600,
        1500, 650, 710, 740, 910, 940, 990, 1040, 1110
    )

    private val hitEffectBase = intArrayOf(800, 1410, 1700, 3480, 3390, 40, 220, 740)

    private val magic2Indexes = setOf(
        8, 27, 33, 34, 35, 37, 38, 39, 41, 42, 43, 44, 45, 46, 47, 48
    )

    fun effectBaseAt(index: Int): Int? = effectBase.getOrNull(index)

    fun hitEffectBaseAt(index: Int): Int? = hitEffectBase.getOrNull(index)

    fun resolve(
        effectIndex: Int,
        magicType: Int,
        worldX: Int? = null,
        worldY: Int? = null
    ): DelphiMagicResourceSelection? {
        if (effectIndex < 0) return null
        return when (magicType) {
            0 -> when (effectIndex) {
                in magic2Indexes -> DelphiMagicResourceSelection(
                    "Magic2", effectBase.getOrNull(effectIndex)
                )
                31 -> DelphiMagicResourceSelection("Mon21", effectBase[31])
                36 -> DelphiMagicResourceSelection("Mon22", effectBase[36])
                80 -> {
                    val x = worldX ?: return DelphiMagicResourceSelection("Dragon", null, true)
                    DelphiMagicResourceSelection("Dragon", if (x >= 84) 130 else 140, true)
                }
                81 -> {
                    val x = worldX ?: return DelphiMagicResourceSelection("Dragon", null, true)
                    val y = worldY ?: return DelphiMagicResourceSelection("Dragon", null, true)
                    DelphiMagicResourceSelection("Dragon", if (x >= 78 && y >= 48) 150 else 160, true)
                }
                82 -> DelphiMagicResourceSelection("Dragon", 180, true)
                89 -> DelphiMagicResourceSelection("Dragon", 350)
                else -> DelphiMagicResourceSelection("Magic", effectBase.getOrNull(effectIndex))
            }
            1 -> DelphiMagicResourceSelection(
                libraryKey = if (effectIndex >= 5) "Magic2" else "Magic",
                frameBase = hitEffectBase.getOrNull(effectIndex)
            )
            else -> null
        }
    }
}

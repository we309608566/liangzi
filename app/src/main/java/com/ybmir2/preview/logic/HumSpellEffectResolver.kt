package com.ybmir2.preview.logic

/**
 * Source-derived GetEffectBase(effectNumber - 1, 0) mapping for THumActor's
 * spell-cast overlay in the pinned Delphi client.
 *
 * This is deliberately separate from the general Magic effect system: it
 * resolves the Hum actor's attached casting sprite only. The caller supplies
 * the actor's world tile when a Dragon effect selects a coordinate-dependent
 * base frame.
 */
object HumSpellEffectResolver {
    private val effectBases = intArrayOf(
        0, 200, 400, 600, 0, 900, 920, 940, 20, 940,
        940, 940, 0, 1380, 1500, 1520, 940, 1560, 1590, 1620,
        1650, 1680, 0, 0, 0, 3960, 1790, 0, 3880, 3920,
        3840, 0, 40, 130, 160, 190, 0, 210, 400, 600,
        1500, 650, 710, 740, 910, 940, 990, 1040, 1110
    )

    private val magic2EffectIndices = setOf(
        8, 27, 33, 34, 35, 37, 38, 39, 41, 42, 43, 44, 45, 46, 47, 48
    )

    data class FrameRef(
        val libraryKey: String,
        val frameIndex: Int,
        val spellFrameCount: Int
    )

    /** THumActor.CalcActorFrame's effect-number-specific spell frame counts. */
    fun spellFrameCount(effectNumber: Int): Int = when (effectNumber) {
        22 -> 10
        26 -> 20
        35 -> 15
        43 -> 20
        else -> 10 // DEFSPELLFRAME
    }

    /**
     * Mirrors GetEffectBase(magic.EffectNumber - 1, 0), then DrawChr adds
     * m_nCurEffFrame. Returns null for an invalid frame or missing coordinates
     * required by a source-defined Dragon branch; it never guesses a base.
     */
    fun resolve(
        effectNumber: Int,
        currentEffectFrame: Int,
        worldX: Int? = null,
        worldY: Int? = null
    ): FrameRef? {
        if (effectNumber !in 1..90) return null
        val frameCount = spellFrameCount(effectNumber)
        if (currentEffectFrame !in 0 until frameCount) return null

        val magicIndex = effectNumber - 1
        val libraryKey: String
        val base: Int

        when {
            magicIndex == 31 -> {
                libraryKey = "WMon21Img"
                base = effectBases[magicIndex]
            }
            magicIndex == 36 -> {
                libraryKey = "WMon22Img"
                base = effectBases[magicIndex]
            }
            magicIndex in 80..82 || magicIndex == 89 -> {
                libraryKey = "WDragonImg"
                base = when (magicIndex) {
                    80 -> {
                        val x = worldX ?: return null
                        if (x >= 84) 130 else 140
                    }
                    81 -> {
                        val x = worldX ?: return null
                        val y = worldY ?: return null
                        if (x >= 78 && y >= 48) 150 else 160
                    }
                    82 -> 180
                    else -> 350 // magicIndex == 89
                }
            }
            magicIndex in magic2EffectIndices -> {
                libraryKey = "WMagic2Images"
                base = effectBases[magicIndex]
            }
            else -> {
                libraryKey = "WMagicImages"
                base = effectBases.getOrElse(magicIndex) { 0 }
            }
        }

        return FrameRef(libraryKey, base + currentEffectFrame, frameCount)
    }
}

package com.mir2.preview

enum class MagicLibrary { MAGIC, MAGIC2, MONSTER14, MONSTER12 }
enum class MagicEffectType(val value: Int) { NORMAL(0), HIT(1) }

data class MagicEffectBase(
    val library: MagicLibrary,
    val frameStart: Int,
    val source: ActionSource
)

/**
 * Pinned original-client GetEffectBase(mag, mtype) lookup.
 * This returns only the library and starting frame; it does not invent frame count,
 * timing, layer, target tracking, or flight behavior.
 */
object MagicEffectResolver {
    private val effectBase = intArrayOf(
        0, 200, 400, 600, 0, 900, 920, 940, 20, 940,
        940, 940, 0, 1380, 1500, 1520, 940, 1560, 1590, 1620,
        1650, 1680, 0, 0, 0, 3960, 1790, 0, 3880, 3920, 3840
    )
    private val hitEffectBase = intArrayOf(800, 1410, 1700, 3480, 3390)
    private val magic2EffectIds = setOf(
        8, 27, 33, 34, 35, 37, 38, 39, 41, 42, 43, 44, 45, 46, 47, 48
    )

    fun resolve(mag: Int, mtype: Int): MagicEffectBase? {
        if (mag < 0) return null
        return when (mtype) {
            MagicEffectType.NORMAL.value -> MagicEffectBase(
                library = if (mag in magic2EffectIds) MagicLibrary.MAGIC2 else MagicLibrary.MAGIC,
                frameStart = effectBase.getOrNull(mag) ?: 0,
                source = ActionSource.ORIGINAL_DELPHI_BASELINE
            )
            MagicEffectType.HIT.value -> MagicEffectBase(
                library = if (mag >= hitEffectBase.size) MagicLibrary.MAGIC2 else MagicLibrary.MAGIC,
                frameStart = hitEffectBase.getOrNull(mag) ?: 0,
                source = ActionSource.ORIGINAL_DELPHI_BASELINE
            )
            else -> null
        }
    }
}

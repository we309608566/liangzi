package com.mir2.preview

enum class MagicLibrary {
    MAGIC, MAGIC2, MAGIC4, MAGIC5, MAGIC6, MAGIC7, MAGIC10, MAGIC99, MAIN99,
    CBO_EFFECT, DRAGON, MONSTER21, MONSTER22, MONSTER34, MONSTER14, MONSTER12
}

/** Original GetEffectBase supports only mtype 0 and 1 in the active client code. */
enum class MagicEffectType(val value: Int) { NORMAL(0), HIT(1), CBO(2) }

data class MagicEffectBase(
    val library: MagicLibrary,
    val frameStart: Int,
    val source: ActionSource
)

/**
 * Exact active GetEffectBase(mag, mtype) dispatch from the second-priority
 * original client repository lzxsz/MIR2, GameOfMir/MirClient/magiceff.pas,
 * pinned commit 98711dad31567d9a7e272956f6c5a2487000848.
 *
 * Only the active 1.5–1.76 EffectBase[0..30] and HitEffectBase[0..4] arrays
 * are used. The extended 1.80 table and the Dragon/Monster-specific branches
 * are commented out in this source revision and are not enabled here.
 * mtype 2 has no GetEffectBase branch and therefore returns null.
 *
 * This resolver returns only a library and base frame. The original effect
 * classes own timing, movement, repetition, collision and draw positioning;
 * those are not inferred or synthesized here.
 */
object MagicEffectResolver {
    private val effectBase = intArrayOf(
        0, 200, 400, 600, 0, 900, 920, 940, 20, 940,
        940, 940, 0, 1380, 1500, 1520, 940, 1560, 1590, 1620,
        1650, 1680, 0, 0, 0, 3960, 1790, 0, 3880, 3920, 3840
    )
    private val hitEffectBase = intArrayOf(800, 1410, 1700, 3480, 3390)

    fun resolve(mag: Int, mtype: Int): MagicEffectBase? {
        if (mag < 0) return null
        val source = ActionSource.ORIGINAL_CLIENT_SOURCE
        return when (mtype) {
            MagicEffectType.NORMAL.value -> {
                val useMagic2 = mag == 8 || mag == 27 ||
                    mag in 33..35 || mag in 37..39 || mag in 41..48
                // The original active GetEffectBase selects Magic2 for these
                // ranges, but its 1.80 extended EffectBase table is commented out.
                // idx is initialized to zero and remains zero for 33..48.
                val frame = effectBase.getOrNull(mag) ?: if (useMagic2) 0 else return null
                MagicEffectBase(if (useMagic2) MagicLibrary.MAGIC2 else MagicLibrary.MAGIC, frame, source)
            }
            MagicEffectType.HIT.value -> {
                val frame = hitEffectBase.getOrNull(mag) ?: 0
                val library = if (mag >= 5) MagicLibrary.MAGIC2 else MagicLibrary.MAGIC
                MagicEffectBase(library, frame, source)
            }
            else -> null
        }
    }
}

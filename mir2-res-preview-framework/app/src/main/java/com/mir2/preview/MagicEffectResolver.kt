package com.mir2.preview

enum class MagicLibrary {
    MAGIC, MAGIC2, MAGIC4, MAGIC5, MAGIC6, MAGIC7, MAGIC10, MAGIC99, MAIN99,
    CBO_EFFECT, DRAGON, MONSTER21, MONSTER22, MONSTER34, MONSTER14, MONSTER12
}
enum class MagicEffectType(val value: Int) { NORMAL(0), HIT(1), CBO(2) }

data class MagicEffectContext(
    val magic7Initialized: Boolean = false,
    val playerX: Int? = null,
    val playerY: Int? = null
)

data class MagicEffectBase(
    val library: MagicLibrary,
    val frameStart: Int,
    val source: ActionSource
)

/**
 * Exact GetEffectBase(mag, mtype) dispatch from `we309608566/mir2-applem2`, `GameOfMir/MirClient/magiceff.pas`, commit `357777f8aaa35f3fb519d33e0105e5d6299e0ef1`.
 * Dynamic map-coordinate branches return null until their required coordinates
 * are supplied. This resolves only library and base frame; no timing, frame count,
 * movement, collision, target tracking or layer is inferred.
 */
object MagicEffectResolver {
    private val effectBase = intArrayOf(
        0, 200, 400, 568, 0, 900, 920, 940, 20, 120,
        940, 940, 0, 1380, 1500, 1520, 940, 1560, 1590, 640,
        1650, 1680, 0, 0, 0, 3960, 1790, 0, 0, 3920,
        3840, 0, 0, 130, 160, 190, 0, 210, 400,
        600, 1500, 650, 710, 740, 910, 940, 568, 1040, 630,
        0, 790, 840, 810, 870, 1110, 740, 650, 360, 588
    )
    private val hitEffectBase = intArrayOf(800, 1410, 40, 0, 3390, 310, 660, 740, 510)

    private fun base(index: Int): Int = effectBase.getOrNull(index) ?: 0

    fun resolve(mag: Int, mtype: Int, context: MagicEffectContext = MagicEffectContext()): MagicEffectBase? {
        if (mag < 0) return null
        val source = ActionSource.ANNIVERSARY_CLIENT_SOURCE
        return when (mtype) {
            MagicEffectType.NORMAL.value -> when {
                mag in listOf(27, 34, 35, 37, 38, 39, 41, 42, 43, 44, 45, 47, 54, 55, 56) ->
                    MagicEffectBase(MagicLibrary.MAGIC2, base(mag), source)
                mag == 8 -> if (context.magic7Initialized) {
                    MagicEffectBase(MagicLibrary.MAGIC7, 0, source)
                } else {
                    MagicEffectBase(MagicLibrary.MAGIC2, base(mag), source)
                }
                mag == 57 -> MagicEffectBase(MagicLibrary.MAGIC10, 360, source)
                mag == 48 -> MagicEffectBase(MagicLibrary.MAGIC6, 630, source)
                mag == 33 -> MagicEffectBase(MagicLibrary.MAGIC6, 80, source)
                mag == 31 -> MagicEffectBase(MagicLibrary.MONSTER21, base(mag), source)
                mag == 36 -> MagicEffectBase(MagicLibrary.MONSTER22, base(mag), source)
                mag == 80 -> context.playerX?.let {
                    MagicEffectBase(MagicLibrary.DRAGON, if (it >= 84) 130 else 140, source)
                }
                mag == 81 -> if (context.playerX != null && context.playerY != null) {
                    MagicEffectBase(
                        MagicLibrary.DRAGON,
                        if (context.playerX >= 78 && context.playerY >= 48) 150 else 160,
                        source
                    )
                } else null
                mag == 82 -> MagicEffectBase(MagicLibrary.DRAGON, 180, source)
                mag == 89 -> MagicEffectBase(MagicLibrary.DRAGON, 350, source)
                mag == 100 || mag == 101 -> MagicEffectBase(MagicLibrary.MAGIC99, 588, source)
                mag in listOf(28, 10, 11, 3, 19, 46, 50, 51, 52, 53) ->
                    MagicEffectBase(MagicLibrary.MAGIC99, base(mag), source)
                mag == 9 || mag == 58 -> MagicEffectBase(MagicLibrary.MAGIC6, base(9), source)
                mag == 49 -> MagicEffectBase(MagicLibrary.CBO_EFFECT, 3990, source)
                mag == 69 -> MagicEffectBase(MagicLibrary.MAGIC10, 200, source)
                mag == 70 -> MagicEffectBase(MagicLibrary.MAGIC10, 60, source)
                mag == 71 -> MagicEffectBase(MagicLibrary.MAGIC10, 0, source)
                mag == 113 -> MagicEffectBase(MagicLibrary.CBO_EFFECT, 1040, source)
                mag == 114 -> MagicEffectBase(MagicLibrary.CBO_EFFECT, 640, source)
                mag == 115 -> MagicEffectBase(MagicLibrary.CBO_EFFECT, 1280, source)
                mag == 116 -> MagicEffectBase(MagicLibrary.CBO_EFFECT, 800, source)
                mag == 117 -> MagicEffectBase(MagicLibrary.CBO_EFFECT, 1200, source)
                mag == 118 -> MagicEffectBase(MagicLibrary.CBO_EFFECT, 1440, source)
                mag == 119 -> MagicEffectBase(MagicLibrary.CBO_EFFECT, 1600, source)
                mag == 120 -> MagicEffectBase(MagicLibrary.CBO_EFFECT, 1760, source)
                mag == 122 -> MagicEffectBase(MagicLibrary.CBO_EFFECT, 720, source)
                mag == 123 -> MagicEffectBase(MagicLibrary.MAGIC2, 1370, source)
                else -> MagicEffectBase(MagicLibrary.MAGIC, base(mag), source)
            }
            MagicEffectType.HIT.value -> {
                val start = hitEffectBase.getOrNull(mag) ?: 0
                when (mag) {
                    1 -> if (context.magic7Initialized) MagicEffectBase(MagicLibrary.MAGIC7, 140, source)
                        else MagicEffectBase(MagicLibrary.MAGIC, start, source)
                    2 -> if (context.magic7Initialized) MagicEffectBase(MagicLibrary.MAGIC7, 310, source)
                        else MagicEffectBase(MagicLibrary.MAGIC2, start, source)
                    3, 8 -> MagicEffectBase(MagicLibrary.MAGIC6, start, source)
                    5 -> MagicEffectBase(MagicLibrary.MAGIC4, start, source)
                    6 -> MagicEffectBase(MagicLibrary.MAGIC99, start, source)
                    7, in 9..15 -> MagicEffectBase(MagicLibrary.MAGIC2, start, source)
                    16 -> MagicEffectBase(MagicLibrary.MAGIC5, 470, source)
                    17 -> MagicEffectBase(MagicLibrary.MAGIC5, 630, source)
                    18 -> MagicEffectBase(MagicLibrary.MAIN99, 1530, source)
                    else -> MagicEffectBase(MagicLibrary.MAGIC, start, source)
                }
            }
            MagicEffectType.CBO.value -> if (mag == 8) {
                MagicEffectBase(MagicLibrary.MAGIC6, 510, source)
            } else {
                val index = when (mag) {
                    0 -> 160
                    1 -> 80
                    2 -> 316
                    3 -> 560
                    4 -> 0
                    else -> 0
                }
                MagicEffectBase(MagicLibrary.CBO_EFFECT, index, source)
            }
            else -> null
        }
    }
}

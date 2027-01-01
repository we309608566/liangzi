package com.mir2.preview

data class MonsterAssetRequest(
    val appearance: Int,
    val unitIndex: Int,
    val libraryName: String?,
    val relativeWilPath: String,
    val frameOffset: Int,
    val source: ActionSource
)

/**
 * Active TActor.LoadSurface -> MShare.GetMonImg(nAppr) + GetOffset(nAppr) mapping.
 * The library file names and per-appearance frame offsets are source-derived;
 * no RaceImg-based guesses or external action tables are used.
 */
object MonsterAssetResolver {
    fun resolve(appearance: Int): MonsterAssetRequest? {
        if (appearance < 0) return null
        var unitIndex = if (appearance < 1000) appearance / 10 else appearance
        if (unitIndex !in 0..9999) unitIndex = 0
        // Active TActor.LoadSurface calls MShare.GetMonImg, not the unused
        // aGetMonImg helper. Preserve GetMonImg's Dragon/Effect/custom branches.
        val libraryName = when {
            unitIndex == 80 -> "Dragon"
            unitIndex == 90 -> "Effect"
            unitIndex >= 1000 -> null // custom Graphics/Monster file, outside Data scan
            else -> "Mon${unitIndex + 1}"
        }
        val relativePath = when {
            unitIndex >= 1000 -> "Graphics/Monster/$unitIndex.wil"
            else -> "Data/$libraryName.wil"
        }
        return MonsterAssetRequest(
            appearance = appearance,
            unitIndex = unitIndex,
            libraryName = libraryName,
            relativeWilPath = relativePath,
            frameOffset = getOffset(appearance),
            source = ActionSource.ORIGINAL_DELPHI_BASELINE
        )
    }

    fun getOffset(appearance: Int): Int {
        if (appearance < 0 || appearance >= 1000) return 0
        val race = appearance / 10
        val position = appearance % 10
        return when (race) {
            0 -> position * 280
            1 -> position * 230
            2, 3, in 7..12 -> position * 360
            4 -> if (position == 1) 600 else position * 360
            5 -> position * 430
            6 -> position * 440
            13 -> when (position) {
                0 -> 0
                1 -> 360
                2 -> 440
                3 -> 550
                else -> position * 360
            }
            14, 15, 16 -> position * 360
            17 -> if (position == 2) 920 else position * 350
            18 -> intArrayOf(0, 520, 950).getOrElse(position) { 0 }
            19 -> intArrayOf(0, 370, 810, 1250, 1630, 2010, 2390).getOrElse(position) { 0 }
            20 -> intArrayOf(0, 360, 720, 1080, 1440, 1800, 2350, 3060).getOrElse(position) { 0 }
            21 -> intArrayOf(0, 460, 820, 1180, 1540, 1900, 2440, 2570, 2700).getOrElse(position) { 0 }
            22 -> intArrayOf(0, 430, 1290, 1810).getOrElse(position) { 0 }
            23 -> intArrayOf(0, 440, 820, 1360, 1420, 1450, 1560, 1670, 2270, 2700)[position]
            24 -> intArrayOf(0, 350, 700, 1050, 1650, 3100, 3450, 3880, 4230, 4580)[position]
            25 -> intArrayOf(0, 350, 700, 1050, 1400, 1750, 2180, 2530, 3000, 3810)[position]
            26 -> intArrayOf(0, 370, 720, 1080, 1430, 1780, 2290, 2720, 3150, 4000)[position]
            27 -> intArrayOf(0, 350, 700, 1210, 1720, 2170, 2250, 2720).getOrElse(position) { 0 }
            80 -> intArrayOf(0, 80, 300, 301, 302, 320, 321, 322, 321).getOrElse(position) { 0 }
            90 -> intArrayOf(80, 168, 184, 200).getOrElse(position) { 0 }
            else -> 0
        }
    }
}

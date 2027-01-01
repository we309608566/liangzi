package com.mir2.preview

data class MonsterAssetRequest(
    val appearance: Int,
    /** Original MShare.GetMonImg nUnit after its 0..9999 bounds check. */
    val unitIndex: Int,
    val libraryName: String,
    val relativeWilPath: String,
    val frameOffset: Int,
    val source: ActionSource
)

/**
 * Exact original MShare.GetMonImg(Appr) file dispatch and Actor.GetOffset(Appr)
 * from lzxsz/MIR2, pinned commit 98711dad31567d9a7e272956f6c5a2487000848.
 * File patterns are defined in Share.pas; the dynamic array bound is declared
 * in MShare.pas as g_WMonImagesArr[0..9999].
 */
object MonsterAssetResolver {
    fun resolve(appearance: Int): MonsterAssetRequest {
        var unit = if (appearance < 1000) appearance / 10 else appearance
        if (unit !in 0..9999) unit = 0

        val libraryName: String
        val relativePath: String
        when {
            unit == 80 -> {
                libraryName = "Dragon"
                relativePath = "Data/Dragon.wil"
            }
            unit == 90 -> {
                libraryName = "Effect"
                relativePath = "Data/Effect.wil"
            }
            unit >= 1000 -> {
                libraryName = unit.toString()
                relativePath = "Graphics/Monster/$unit.wil"
            }
            else -> {
                libraryName = "Mon${unit + 1}"
                relativePath = "Data/$libraryName.wil"
            }
        }
        return MonsterAssetRequest(
            appearance = appearance,
            unitIndex = unit,
            libraryName = libraryName,
            relativeWilPath = relativePath,
            frameOffset = getOffset(appearance),
            source = ActionSource.ORIGINAL_CLIENT_SOURCE
        )
    }

    /** Exact original Actor.GetOffset(Appr); Appr>=1000 exits with zero. */
    fun getOffset(appearance: Int): Int {
        if (appearance < 0 || appearance >= 1000) return 0
        val race = appearance / 10
        val pos = appearance % 10
        return when (race) {
            0 -> pos * 280
            1 -> pos * 230
            2, 3, in 7..12 -> pos * 360
            4 -> if (pos == 1) 600 else pos * 360
            5 -> pos * 430
            6 -> pos * 440
            13 -> intArrayOf(0, 360, 440, 550).getOrElse(pos) { pos * 360 }
            14, 15, 16 -> pos * 360
            17 -> if (pos == 2) 920 else pos * 350
            18 -> intArrayOf(0, 520, 950).getOrElse(pos) { 0 }
            19 -> intArrayOf(0, 370, 810, 1250, 1630, 2010, 2390).getOrElse(pos) { 0 }
            20 -> intArrayOf(0, 360, 720, 1080, 1440, 1800, 2350, 3060).getOrElse(pos) { 0 }
            21 -> intArrayOf(0, 460, 820, 1180, 1540, 1900, 2440, 2570, 2700).getOrElse(pos) { 0 }
            22 -> intArrayOf(0, 430, 1290, 1810).getOrElse(pos) { 0 }
            23 -> intArrayOf(0, 440, 820, 1360, 1420, 1450, 1560, 1670, 2270, 2700)[pos]
            24 -> intArrayOf(0, 350, 700, 1050, 1650, 3100, 3450, 3880, 4230, 4580)[pos]
            25 -> intArrayOf(0, 350, 700, 1050, 1400, 1750, 2180, 2530, 3000, 3810)[pos]
            26 -> intArrayOf(0, 370, 720, 1080, 1430, 1780, 2290, 2720, 3150, 4000)[pos]
            27 -> intArrayOf(0, 350, 700, 1210, 1720, 2170, 2250, 2720).getOrElse(pos) { 0 }
            80 -> intArrayOf(0, 80, 300, 301, 302, 320, 321, 322, 321).getOrElse(pos) { 0 }
            90 -> intArrayOf(80, 168, 184, 200).getOrElse(pos) { 0 }
            else -> 0
        }
    }
}

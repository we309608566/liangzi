package com.mir2.preview

data class MonsterAssetRequest(
    val appearance: Int,
    /** nUnit = Appr div 10 + 1, as observed in the additional reference MShare.GetMonImg. */
    val unitIndex: Int,
    val libraryName: String,
    val relativeWilPath: String,
    val frameOffset: Int,
    val source: ActionSource
)

/**
 * Provisional MShare.GetMonImg(Appr) component dispatch and Actor.GetOffset(Appr)
 * logic from the auxiliary repository mir2-applem2, commit 357777f8aaa35f3fb519d33e0105e5d6299e0ef1.
 * Not verified against the required highest-priority 10th-anniversary migration source.
 * Only file stems present in the inspected Data inventory are opened directly.
 * Other component names stay symbolic; no Graphics/Monster fallback is invented.
 */
object MonsterAssetResolver {
    fun resolve(appearance: Int): MonsterAssetRequest? {
        if (appearance !in 0..65535) return null
        val unit = appearance / 10 + 1
        val position = appearance % 10
        val (libraryName, relativePath) = when {
            unit in 111..151 -> "@g_WRideImages" to "g_WRideImages (filename unresolved)"
            unit == 81 && position in 0..2 -> "@g_WDragonImages" to "g_WDragonImages (filename unresolved)"
            unit == 81 && position == 8 -> "@g_WNpcs[1]" to "g_WNpcs[1] (filename unresolved)"
            unit == 81 -> "@g_WNpcs[0]" to "g_WNpcs[0] (filename unresolved)"
            unit == 82 -> "@g_WKuLouImages" to "g_WKuLouImages (filename unresolved)"
            unit == 91 && position in 0..3 -> "Effect" to "Data/Effect.wil"
            unit == 91 -> "@g_WMons[34]" to "g_WMons[34] (filename unresolved)"
            unit in setOf(1, 2, 3, 10) -> "Mon$unit" to "Data/Mon$unit.wil"
            else -> "@g_WMons[$unit]" to "g_WMons[$unit] (filename unresolved; MONSCOUNT/file binding not verified)"
        }
        return MonsterAssetRequest(
            appearance = appearance,
            unitIndex = unit,
            libraryName = libraryName,
            relativeWilPath = relativePath,
            frameOffset = getOffset(appearance),
            source = ActionSource.SECONDARY_REFERENCE_SOURCE
        )
    }

    /** Exact Actor.GetOffset(Appr) table from the additional reference source, including late-race cases. */
    fun getOffset(appearance: Int): Int {
        if (appearance !in 0..65535) return 0
        val race = appearance / 10
        val pos = appearance % 10
        return when (race) {
            0 -> pos * 280
            1 -> pos * 230
            2, 3, in 7..12 -> pos * 360
            4 -> if (pos == 1) 600 else pos * 360
            5 -> pos * 430
            6 -> pos * 440
            13 -> intArrayOf(0, 360, 440, 550).getOrNull(pos) ?: pos * 360
            14, 15, 16 -> pos * 360
            17 -> if (pos == 2) 1280 else pos * 350
            18 -> intArrayOf(0, 520, 950, 0, 1574, 1934, 2294, 2654, 3014, 0)[pos]
            19 -> intArrayOf(0, 370, 810, 1250, 1630, 2010, 2390, 0, 0, 0)[pos]
            20 -> intArrayOf(0, 360, 720, 1080, 1440, 1800, 2350, 3060, 0, 0)[pos]
            21 -> intArrayOf(0, 460, 820, 1180, 1540, 1900, 2440, 2570, 2700, 2700)[pos]
            22 -> intArrayOf(0, 430, 1290, 1810).getOrNull(pos) ?: pos * 360
            23 -> intArrayOf(0, 680, 1180, 1770, 2610, 2950, 3290, 3750, 4460, 4810)[pos]
            24 -> intArrayOf(0, 510, 1020, 1090).getOrNull(pos) ?: pos * 350
            25 -> intArrayOf(0, 510, 1020, 1370, 1720, 2070, 2740, 3780, 3820, 4170)[pos]
            26 -> intArrayOf(0, 340, 680, 1190, 2100, 2440, 2540, 3570).getOrNull(pos) ?: 0
            27 -> intArrayOf(0, 350, 780, 1130, 1560, 1910).getOrNull(pos) ?: 0
            28 -> intArrayOf(0, 600).getOrNull(pos) ?: 0
            29 -> intArrayOf(0, 360, 720).getOrNull(pos) ?: 0
            32 -> intArrayOf(0, 440, 820, 1360, 1710, 1730, 2590, 3500, 3930, 4440)[pos]
            33 -> intArrayOf(4, 720, 1160, 1170, 1824, 2540, 2900, 0, 0, 0)[pos]
            50 -> intArrayOf(0, 690, 1320, 1670, 2380, 2830, 3300, 3970, 0, 0)[pos]
            51 -> intArrayOf(0, 440, 880, 1900, 2480, 2560, 3370, 3870, 5030, 5640)[pos]
            52 -> intArrayOf(0, 400, 750, 1110, 1530, 2640, 3080, 3460, 4000, 4060)[pos]
            53 -> intArrayOf(0, 340, 680, 1030, 1380, 1980, 3430, 3780, 0, 0)[pos]
            54 -> intArrayOf(0, 350, 700, 1070, 1430, 1890, 2820, 3840, 4770, 5870)[pos]
            55 -> intArrayOf(0, 880, 1740, 2600, 3460, 3670, 4180, 4640, 5310, 5900)[pos]
            56 -> intArrayOf(0, 460, 1060, 1420, 2020, 2550, 3070, 3590, 4110, 4720)[pos]
            80 -> intArrayOf(0, 300, 320, 3060, 3120, 3180, 3240, 4030, 966, 0)[pos]
            81 -> pos * 360
            90 -> intArrayOf(80, 168, 184, 200, 1770, 1780, 1790, 0, 0, 0)[pos]
            100 -> intArrayOf(3060, 3120, 3180, 3240, 4030, 0, 0, 0, 0, 0)[pos]
            in 110..150 -> pos * 600
            else -> pos * 360
        }
    }
}

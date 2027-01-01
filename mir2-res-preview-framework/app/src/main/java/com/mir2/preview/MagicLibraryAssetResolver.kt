package com.mir2.preview

/**
 * Exact DFM-bound component names. WMon12Img and WMon14Img are mapped only
 * because the pinned original ClMain.dfm explicitly stores Data/Mon12.wil and
 * Data/Mon14.wil; all unrelated components remain symbolic.
 */
object MagicLibraryAssetResolver {
    fun dataLibraryName(library: MagicLibrary): String = when (library) {
        MagicLibrary.MAGIC -> "Magic"
        MagicLibrary.MAGIC2 -> "Magic2"
        MagicLibrary.MONSTER14 -> "Mon14"
        MagicLibrary.MONSTER12 -> "Mon12"
        MagicLibrary.DRAGON -> "@g_WDragonImages"
        MagicLibrary.MONSTER21 -> "@g_WMons[21]"
        MagicLibrary.MONSTER22 -> "@g_WMons[22]"
        MagicLibrary.MONSTER34 -> "@g_WMons[34]"
        MagicLibrary.MAGIC4 -> "@g_WMagic4Images"
        MagicLibrary.MAGIC5 -> "@g_WMagic5Images"
        MagicLibrary.MAGIC6 -> "@g_WMagic6Images"
        MagicLibrary.MAGIC7 -> "@g_WMagic7Images"
        MagicLibrary.MAGIC10 -> "@g_WMagic10Images"
        MagicLibrary.MAGIC99 -> "@g_WMagic99Images"
        MagicLibrary.MAIN99 -> "@g_WMain99Images"
        MagicLibrary.CBO_EFFECT -> "@g_WcboEffectImages"
    }
}

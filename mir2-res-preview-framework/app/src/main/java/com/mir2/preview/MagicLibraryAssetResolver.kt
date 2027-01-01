package com.mir2.preview

/** Source component keys. Only the Data filenames already observed in client inventory are plain names. */
object MagicLibraryAssetResolver {
    fun dataLibraryName(library: MagicLibrary): String = when (library) {
        MagicLibrary.MAGIC -> "Magic"
        MagicLibrary.MAGIC2 -> "Magic2"
        MagicLibrary.MONSTER14 -> "Mon14"
        MagicLibrary.MONSTER12 -> "Mon12"
        MagicLibrary.DRAGON -> "Dragon"
        MagicLibrary.MONSTER21 -> "Mon21"
        MagicLibrary.MONSTER22 -> "Mon22"
        MagicLibrary.MONSTER34 -> "Mon34"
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

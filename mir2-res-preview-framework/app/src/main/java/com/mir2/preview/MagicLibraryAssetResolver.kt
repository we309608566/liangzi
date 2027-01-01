package com.mir2.preview

/** Data-root filenames verified in the high-priority anniversary Android client repository. */
object MagicLibraryAssetResolver {
    fun dataLibraryName(library: MagicLibrary): String = when (library) {
        MagicLibrary.MAGIC -> "Magic"
        MagicLibrary.MAGIC2 -> "Magic2"
        MagicLibrary.MONSTER14 -> "Mon14"
        MagicLibrary.MONSTER12 -> "Mon12"
    }
}

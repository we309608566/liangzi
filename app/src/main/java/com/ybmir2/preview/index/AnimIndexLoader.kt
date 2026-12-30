package com.ybmir2.preview.index

import java.io.File

class AnimIndexLoader {
    companion object {
        @Volatile private var nativeLoaded = false
        @Synchronized private fun ensureNativeLoaded() {
            if (!nativeLoaded) {
                System.loadLibrary("ybmir2native")
                nativeLoaded = true
            }
        }
    }

    private external fun nativeLoadMapping(baseDir: String): Boolean
    private external fun nativeFeedMagic(effectId: Int): String?
    private external fun nativeFeedMonster(apprId: Int): String?

    fun loadMapping(baseDir: String): Boolean {
        ensureNativeLoaded()
        return nativeLoadMapping(baseDir)
    }

    fun feedMagic(effectId: Int): ProtoAnimResult? {
        ensureNativeLoaded()
        return ProtoAnimResult.parseNative(nativeFeedMagic(effectId))
    }

    fun feedMonster(apprId: Int): ProtoAnimResult? {
        ensureNativeLoaded()
        return ProtoAnimResult.parseNative(nativeFeedMonster(apprId))
    }

    /**
     * CSV-based preview indexes are intentionally unsupported. Frame groups must be
     * resolved from the built-in appearance mapping and validated WIL/WIX metadata.
     */
    fun loadAllGroups(baseDir: File): List<AnimGroup> = emptyList()

}

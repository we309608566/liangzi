package com.ybmir2.preview.logic

/**
 * Mirrors GetEffectBase(mag, mtype=0/1) in the pinned Delphi client.
 *
 * The input is the zero-based effect index passed by PlayScn.NewMagic
 * (magnumb - 1), not the server's one-based Effect value and not a WIL frame.
 * This selects a library only; the effect-specific NewMagic branch may
 * override the frame base and animation timing afterwards.
 */
object DelphiMagicLibrarySelector {
    private val magic2EffectIndexes = setOf(8,  27,  33, 34, 35, 37, 38, 39, 41, 42, 43, 44, 45, 46, 47, 48)

    /** Returns "Magic" or "Magic2", or null for unsupported magic types. */
    fun select(effectIndex: Int, magicType: Int): String? {
        if (effectIndex < 0) return null
        return when (magicType) {
            0 -> if (effectIndex in magic2EffectIndexes) "Magic2" else "Magic"
            1 -> if (effectIndex >= 5) "Magic2" else "Magic"
            else -> null
        }
    }
}

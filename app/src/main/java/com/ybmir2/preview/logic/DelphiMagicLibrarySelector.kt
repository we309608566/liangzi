package com.ybmir2.preview.logic

/**
 * Mirrors the active GetEffectBase(mag, mtype) library-selection branches
 * in the pinned Delphi client. Input is zero-based EffectNumber - 1.
 *
 * Special Mon21/Mon22/Dragon branches are retained; they are not silently
 * mislabeled as Magic. For coordinate-dependent Dragon effects, this method
 * reports the selected library; use DelphiMagicEffectMap.resolve when the
 * actual frame base is also required.
 */
object DelphiMagicLibrarySelector {
    fun select(effectIndex: Int, magicType: Int): String? =
        DelphiMagicEffectMap.resolve(effectIndex, magicType)?.libraryKey
}

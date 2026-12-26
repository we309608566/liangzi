package com.dongyimanhuang.engine.debug

import android.util.Log
import com.dongyimanhuang.engine.wil.WilLibraryScanner
import com.dongyimanhuang.engine.wil.WilNativeHelper
import java.util.Locale

object LibraryDiagnostics {
    private const val TAG = "Mir2Diagnostics"

    /** Run on a worker thread. Only returns pairs accepted by native layout/index checks. */
    fun scanAndCount(root: String): Map<String, Int> {
        val entries = WilLibraryScanner(root).scan()
        Log.i(TAG, "Data scan root=$root/Data pairedLibraries=${entries.size}")
        if (entries.isEmpty()) {
            Log.w(TAG, "No paired WIL/WIX libraries found under $root/Data")
            return emptyMap()
        }
        val seen = mutableSetOf<String>()
        val counts = linkedMapOf<String, Int>()
        for (entry in entries) {
            val key = entry.stem.lowercase(Locale.ROOT)
            if (!seen.add(key)) {
                Log.w(TAG, "duplicate library stem=${entry.stem}; native lookup selects first matching pair")
                continue
            }
            val count = WilNativeHelper.imageCount(entry.stem)
            Log.i(TAG, "library=${entry.stem} frames=$count wil=${entry.wilFile.absolutePath} wix=${entry.wixFile.absolutePath}")
            if (count > 0) counts[key] = count
            else Log.w(TAG, "paired files rejected by native WIL/WIX layout validation: ${entry.stem}")
        }
        Log.i(TAG, "native-readable libraries=${counts.size}/${entries.size}")
        return counts
    }
}

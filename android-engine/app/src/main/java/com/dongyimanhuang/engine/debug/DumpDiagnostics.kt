package com.dongyimanhuang.engine.debug

import android.util.Log
import com.dongyimanhuang.engine.wil.WilFrameInfo
import com.dongyimanhuang.engine.wil.WilLibraryEntry
import com.dongyimanhuang.engine.wil.WilNativeHelper

/**
 * Dumps paired library names and contiguous runs of valid WIL frame records.
 * A run is split only by an invalid/missing index, not by frame dimensions:
 * dimensions may legitimately vary between frames of one animation.
 */
object DumpDiagnostics {
    private const val TAG = "MirDump"

    fun libraries(entries: List<WilLibraryEntry>, count: (String) -> Int) {
        Log.i(TAG, "===== paired libraries: ${entries.size} =====")
        entries.forEachIndexed { index, entry ->
            val frames = runCatching { count(entry.stem) }
                .onFailure { Log.w(TAG, "count failed: ${entry.stem}", it) }
                .getOrDefault(0)
            Log.i(TAG, "LIB[${index + 1}/${entries.size}] stem=${entry.stem} frames=$frames wil=${entry.wilFile.absolutePath} wix=${entry.wixFile.absolutePath}")
        }
        Log.i(TAG, "===== paired library list end =====")
    }

    fun frameSegments(lib: String) {
        val rows = WilNativeHelper.loadIndexInfo(lib).values.sortedBy { it.index }
        if (rows.isEmpty()) {
            Log.w(TAG, "SEGMENTS library=$lib metadata empty")
            return
        }

        Log.i(TAG, "SEGMENTS library=$lib validRows=${rows.size}")
        var first: WilFrameInfo? = null
        var previous: WilFrameInfo? = null
        var minWidth = Int.MAX_VALUE
        var maxWidth = 0
        var minHeight = Int.MAX_VALUE
        var maxHeight = 0

        fun flush() {
            val start = first ?: return
            val end = previous ?: return
            val count = end.index - start.index + 1
            Log.i(TAG, "SEGMENT library=$lib start=${start.index} end=${end.index} count=$count width=$minWidth..$maxWidth height=$minHeight..$maxHeight")
        }

        for (row in rows) {
            val prev = previous
            if (prev == null || row.index != prev.index + 1) {
                if (prev != null) flush()
                first = row
                minWidth = row.width
                maxWidth = row.width
                minHeight = row.height
                maxHeight = row.height
            } else {
                minWidth = minOf(minWidth, row.width)
                maxWidth = maxOf(maxWidth, row.width)
                minHeight = minOf(minHeight, row.height)
                maxHeight = maxOf(maxHeight, row.height)
            }
            previous = row
        }
        flush()
        Log.i(TAG, "===== segment scan end library=$lib =====")
    }
}

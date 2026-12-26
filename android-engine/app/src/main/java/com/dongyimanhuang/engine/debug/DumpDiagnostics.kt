package com.dongyimanhuang.engine.debug

import android.util.Log
import com.dongyimanhuang.engine.wil.WilFrameInfo
import com.dongyimanhuang.engine.wil.WilLibraryEntry
import com.dongyimanhuang.engine.wil.WilNativeHelper

/**
 * Emits asset facts from the installed WIL/WIX files.
 *
 * nativeGetWilIndexInfo currently exposes a bounded preview (up to 250 rows),
 * so Hum segments below describe only the returned index window, not the
 * complete 14,400-frame library.
 */
object DumpDiagnostics {
    private const val TAG = "MirDump"

    fun libraries(entries: List<WilLibraryEntry>, count: (String) -> Int) {
        Log.i(TAG, "===== paired libraries: ${entries.size} =====")
        entries.forEach { entry ->
            val frames = runCatching { count(entry.stem) }
                .onFailure { Log.w(TAG, "count failed: ${entry.stem}", it) }
                .getOrDefault(0)
            Log.i(TAG, "LIB stem=${entry.stem} frames=$frames wil=${entry.wilFile.absolutePath} wix=${entry.wixFile.absolutePath}")
        }
        Log.i(TAG, "===== paired library list end =====")
    }

    fun humSegments(lib: String) {
        val rows = WilNativeHelper.loadIndexInfo(lib).values.sortedBy { it.index }
        if (rows.isEmpty()) {
            Log.w(TAG, "Hum index metadata empty for $lib")
            return
        }
        Log.i(TAG, "Hum metadata rows=${rows.size}; native index preview is bounded to the first 250 records")
        var first: WilFrameInfo? = null
        var previous: WilFrameInfo? = null

        fun flush() {
            val start = first ?: return
            val end = previous ?: return
            Log.i(TAG, "HUM_SEGMENT ${start.index}..${end.index} ${start.width}x${start.height}")
        }

        for (row in rows) {
            val prev = previous
            if (prev == null) {
                first = row
            } else if (row.index != prev.index + 1 ||
                row.width != prev.width || row.height != prev.height) {
                flush()
                first = row
            }
            previous = row
        }
        flush()
        Log.i(TAG, "===== Hum segment preview end =====")
    }
}

package com.dongyimanhuang.engine.debug

import android.util.Log
import com.dongyimanhuang.engine.wil.WilFrameInfo
import com.dongyimanhuang.engine.wil.WilLibraryEntry
import com.dongyimanhuang.engine.wil.WilNativeHelper

/**
 * Dumps paired library names and contiguous runs of valid WIL frame records.
 * The same report is kept in memory so it can be copied from the preview screen
 * on a phone without requiring ADB/logcat access.
 */
object DumpDiagnostics {
    private const val TAG = "MirDump"
    private val report = StringBuilder()

    @Synchronized
    fun reset() {
        report.setLength(0)
        report.append("Mir2 WIL/WIX diagnostics\n")
        report.append("Tag: ").append(TAG).append('\n')
    }

    @Synchronized
    fun snapshot(): String = report.toString()

    @Synchronized
    private fun record(level: String, message: String, error: Throwable? = null) {
        report.append(level).append(' ').append(message).append('\n')
        when (level) {
            "W" -> if (error == null) Log.w(TAG, message) else Log.w(TAG, message, error)
            else -> if (error == null) Log.i(TAG, message) else Log.i(TAG, message, error)
        }
    }

    fun libraries(entries: List<WilLibraryEntry>, count: (String) -> Int) {
        record("I", "===== paired libraries: ${entries.size} =====")
        entries.forEachIndexed { index, entry ->
            val frames = runCatching { count(entry.stem) }
                .onFailure { record("W", "count failed: ${entry.stem}: ${it.message}") }
                .getOrDefault(0)
            record("I", "LIB[${index + 1}/${entries.size}] stem=${entry.stem} frames=$frames wil=${entry.wilFile.absolutePath} wix=${entry.wixFile.absolutePath}")
        }
        record("I", "===== paired library list end =====")
    }

    fun recordMonsterCandidates(libraries: List<String>) {
        record("I", "===== candidate monster/object libraries: ${libraries.size} =====")
        libraries.forEach { record("I", "MONSTER_CANDIDATE library=$it") }
        if (libraries.isEmpty()) record("W", "No candidate monster/object library matched the configured prefixes")
    }

    fun recordSkillCandidates(libraries: List<String>) {
        record("I", "===== candidate skill/effect libraries: ${libraries.size} =====")
        libraries.forEach { record("I", "SKILL_CANDIDATE library=$it") }
        if (libraries.isEmpty()) record("W", "No candidate skill/effect library matched the configured prefixes")
    }

    /**
     * Summarize the raw WIX index rows without using the strict renderer loader.
     * A row is metadata-valid when the index offset exists and its native record
     * header reports positive dimensions. Pixel payload validity is intentionally
     * not inferred here; that remains a separate decode test.
     */
    fun rawFrameSegments(lib: String, rows: List<WilFrameInfo>, total: Int) {
        val validRows = rows.filter { it.offset > 0 && it.width > 0 && it.height > 0 }
        val invalid = total - validRows.size
        record("I", "RAW_SEGMENTS library=$lib total=$total returned=${rows.size} metadataValid=${validRows.size} invalid=${invalid.coerceAtLeast(0)}")
        if (validRows.isEmpty()) {
            record("W", "RAW_SEGMENTS library=$lib no positive-offset frame records")
            return
        }
        var first: WilFrameInfo? = null
        var previous: WilFrameInfo? = null
        var minWidth = Int.MAX_VALUE
        var maxWidth = 0
        var minHeight = Int.MAX_VALUE
        var maxHeight = 0
        var segments = 0

        fun flush() {
            val start = first ?: return
            val end = previous ?: return
            segments++
            record("I", "RAW_SEGMENT library=$lib start=${start.index} end=${end.index} count=${end.index - start.index + 1} width=$minWidth..$maxWidth height=$minHeight..$maxHeight")
        }

        for (row in rows) {
            val valid = row.offset > 0 && row.width > 0 && row.height > 0
            if (!valid) {
                if (previous != null) flush()
                first = null
                previous = null
                minWidth = Int.MAX_VALUE
                maxWidth = 0
                minHeight = Int.MAX_VALUE
                maxHeight = 0
                continue
            }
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
        if (previous != null) flush()
        record("I", "RAW_SEGMENTS_END library=$lib segments=$segments")
    }

    fun rawFrameDimensions(lib: String, rows: List<WilFrameInfo>, total: Int) {
        val valid = rows.count { it.width > 0 && it.height > 0 }
        val invalid = rows.size - valid
        record("I", "===== NATIVE RAW DIMENSIONS library=$lib total=$total returned=${rows.size} valid=$valid invalid=$invalid =====")
        rows.forEach { row ->
            record("I", "NATIVE_FRAME library=$lib index=${row.index} offset=${row.offset} width=${row.width} height=${row.height} px=${row.px} py=${row.py} recordSize=${row.recordSize}")
        }
        record("I", "===== NATIVE RAW DIMENSIONS END library=$lib =====")
    }
    fun frameSegments(lib: String) {
        val rows = WilNativeHelper.loadIndexInfo(lib).values.sortedBy { it.index }
        if (rows.isEmpty()) {
            record("W", "SEGMENTS library=$lib metadata empty")
            return
        }

        record("I", "SEGMENTS library=$lib validRows=${rows.size}")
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
            record("I", "SEGMENT library=$lib start=${start.index} end=${end.index} count=$count width=$minWidth..$maxWidth height=$minHeight..$maxHeight")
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
        record("I", "===== segment scan end library=$lib =====")
    }
}

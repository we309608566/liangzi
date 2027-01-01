package com.mir2.preview

import java.io.File
import java.util.LinkedHashMap

/**
 * Small access-order pool of open WIL/WIX readers. Animation frames from the
 * same library reuse one parsed WIX index and one RandomAccessFile instead of
 * reopening and sorting the entire offset table on every cache miss.
 *
 * The pool is bounded to four open library pairs to keep file descriptors under
 * control when Hum, Hair, Weapon and a temporary effect library are active.
 */
internal class WilLibraryHandleCache(
    private val maxOpenLibraries: Int
) : AutoCloseable {
    private data class Key(
        val wilPath: String,
        val wilLength: Long,
        val wilModified: Long,
        val wixPath: String,
        val wixLength: Long,
        val wixModified: Long,
        val maxFrameBytes: Long
    )

    private val libraries = object : LinkedHashMap<Key, WilLibrary>(16, 0.75f, true) {}
    private var closed = false

    init {
        require(maxOpenLibraries > 0) { "maxOpenLibraries must be positive" }
    }

    @Synchronized
    fun <T> withLibrary(
        wil: File,
        wix: File,
        maxFrameBytes: Long = WilLibrary.DEFAULT_MAX_FRAME_BYTES,
        block: (WilLibrary) -> T
    ): T {
        check(!closed) { "WIL library handle cache is closed" }
        val key = Key(
            wil.absolutePath, wil.length(), wil.lastModified(),
            wix.absolutePath, wix.length(), wix.lastModified(), maxFrameBytes
        )
        val library = libraries[key] ?: WilLibrary(wil, wix, maxFrameBytes).also {
            libraries[key] = it
            while (libraries.size > maxOpenLibraries) {
                val eldest = libraries.entries.iterator().next()
                libraries.remove(eldest.key)
                eldest.value.close()
            }
        }
        return block(library)
    }

    @Synchronized
    fun size(): Int = libraries.size

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        libraries.values.forEach { it.close() }
        libraries.clear()
    }
}

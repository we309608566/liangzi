package com.mir2.preview

import android.graphics.Bitmap
import java.util.LinkedHashMap

/**
 * Access-order decoded-frame cache with a strict byte budget.
 * Cached bitmaps are never handed to the renderer: callers receive a private copy
 * so the GL upload thread can recycle its copy without invalidating cache entries.
 */
internal class BitmapFrameCache(
    private val maxBytes: Long = DEFAULT_MAX_BYTES
) : AutoCloseable {
    companion object {
        const val DEFAULT_MAX_BYTES = 32L * 1024L * 1024L
    }

    private data class Entry(
        val bitmap: Bitmap,
        val info: WilLibrary.FrameInfo,
        val bytes: Long
    )

    private val entries = object : LinkedHashMap<String, Entry>(16, 0.75f, true) {}
    private var usedBytes = 0L

    init {
        require(maxBytes > 0L) { "maxBytes must be positive" }
    }

    @Synchronized
    fun getOrLoadCopy(
        key: String,
        loader: () -> Pair<Bitmap, WilLibrary.FrameInfo>
    ): Pair<Bitmap, WilLibrary.FrameInfo> {
        entries[key]?.let { cached ->
            val copy = cached.bitmap.copy(Bitmap.Config.ARGB_8888, false)
                ?: error("Unable to copy cached bitmap")
            return copy to cached.info
        }

        val (decoded, info) = loader()
        val weight = decoded.allocationByteCount.toLong()
        if (weight > maxBytes) return decoded to info

        val copy = decoded.copy(Bitmap.Config.ARGB_8888, false)
        if (copy == null) {
            decoded.recycle()
            error("Unable to create renderer bitmap copy")
        }

        entries.put(key, Entry(decoded, info, weight))?.let { old ->
            usedBytes -= old.bytes
            if (!old.bitmap.isRecycled) old.bitmap.recycle()
        }
        usedBytes += weight

        val iterator = entries.entries.iterator()
        while (usedBytes > maxBytes && iterator.hasNext()) {
            val eldest = iterator.next().value
            iterator.remove()
            usedBytes -= eldest.bytes
            if (!eldest.bitmap.isRecycled) eldest.bitmap.recycle()
        }
        return copy to info
    }

    @Synchronized
    fun bytesUsed(): Long = usedBytes

    @Synchronized
    fun entryCount(): Int = entries.size

    @Synchronized
    override fun close() {
        entries.values.forEach { if (!it.bitmap.isRecycled) it.bitmap.recycle() }
        entries.clear()
        usedBytes = 0L
    }
}

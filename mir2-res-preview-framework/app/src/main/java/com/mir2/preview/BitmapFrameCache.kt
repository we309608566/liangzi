package com.mir2.preview

import android.graphics.Bitmap

/**
 * Decoded-frame cache with a strict byte budget. Cached bitmaps are never handed
 * to the renderer: callers receive private copies that the GL thread may recycle.
 */
internal class BitmapFrameCache(
    private val maxBytes: Long = DEFAULT_MAX_BYTES
) : AutoCloseable {
    companion object {
        const val DEFAULT_MAX_BYTES = 32L * 1024L * 1024L
    }

    private data class Entry(
        val bitmap: Bitmap,
        val info: WilLibrary.FrameInfo
    )

    @Volatile private var closed = false

    private val cache = ByteBudgetLruCache<String, Entry>(
        maxBytes = maxBytes,
        weightOf = { it.bitmap.allocationByteCount.toLong() },
        onEvict = { if (!it.bitmap.isRecycled) it.bitmap.recycle() }
    )

    init { require(maxBytes > 0L) { "maxBytes must be positive" } }

    @Synchronized
    fun getOrLoadCopy(
        key: String,
        loader: () -> Pair<Bitmap, WilLibrary.FrameInfo>
    ): Pair<Bitmap, WilLibrary.FrameInfo> {
        check(!closed) { "Frame cache is closed" }
        cache.get(key)?.let { cached ->
            val copy = cached.bitmap.copy(Bitmap.Config.ARGB_8888, false)
                ?: error("Unable to copy cached bitmap")
            return copy to cached.info
        }

        val (decoded, info) = loader()
        val copy = decoded.copy(Bitmap.Config.ARGB_8888, false)
        if (copy == null) {
            decoded.recycle()
            error("Unable to create renderer bitmap copy")
        }

        if (decoded.allocationByteCount.toLong() <= maxBytes) {
            if (!cache.put(key, Entry(decoded, info))) {
                decoded.recycle()
            }
        } else {
            // Oversized frames bypass the cache; ownership transfers to the renderer.
            decoded.recycle()
            return copy to info
        }
        return copy to info
    }

    @Synchronized
    fun bytesUsed(): Long = cache.bytesUsed()

    @Synchronized
    fun entryCount(): Int = cache.size()

    @Synchronized
    @Synchronized
    override fun close() {
        closed = true
        cache.close()
    }
}

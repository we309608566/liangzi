package com.dongyimanhuang.engine.wil

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import com.dongyimanhuang.engine.MainActivity
import java.util.LinkedHashMap
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

object WilNativeHelper {
    const val rootPath = "/storage/emulated/0/mir2"
    private val mainHandler = Handler(Looper.getMainLooper())
    // Bound both active decoders and queued work so rapid page changes cannot
    // create an unbounded backlog of obsolete frame requests.
    private val executor = ThreadPoolExecutor(
        2, 2, 0L, TimeUnit.MILLISECONDS, ArrayBlockingQueue(64)
    )
    private val cache = object : LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean = size > 8
    }

    fun decodeFrameAsync(libName: String, frameIndex: Int, callback: (Bitmap?) -> Unit) {
        val key = libName.lowercase() + ":" + frameIndex
        synchronized(cache) {
            cache[key]?.let { bitmap ->
                mainHandler.post { callback(bitmap) }
                return
            }
        }
        try {
            executor.execute {
                // NativeEngine expects a library stem ("Hum"), not a filename ("Hum.wil").
                // Keep the public AnimGroup values exactly as supplied, including ".wil".
                val libraryStem = libName.substringBeforeLast('.', libName)
                val bitmap = try {
                    val packed = MainActivity.decodeWilImageNative(rootPath, libraryStem, frameIndex)
                    if (packed != null && packed.size >= 3 &&
                        packed[0] in 1..8192 && packed[1] in 1..8192 &&
                        packed[0].toLong() * packed[1].toLong() <= 4L * 1024L * 1024L &&
                        packed.size.toLong() == 2L + packed[0].toLong() * packed[1].toLong()) {
                        Bitmap.createBitmap(packed, 2, packed[0], packed[0], packed[1], Bitmap.Config.ARGB_8888)
                    } else null
                } catch (_: Throwable) {
                    null
                }
                if (bitmap != null) synchronized(cache) { cache[key] = bitmap }
                mainHandler.post { callback(bitmap) }
            }
        } catch (_: RejectedExecutionException) {
            // Always complete the request on the UI thread, even when saturated.
            mainHandler.post { callback(null) }
        }
    }
}

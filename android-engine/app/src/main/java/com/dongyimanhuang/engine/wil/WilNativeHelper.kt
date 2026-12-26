package com.dongyimanhuang.engine.wil

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.dongyimanhuang.engine.MainActivity
import java.util.LinkedHashMap
import java.util.Locale
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

object WilNativeHelper {
    const val rootPath = "/storage/emulated/0/mir2"
    private val dataRootPath = "$rootPath/Data"
    private const val TAG = "WilNative"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val frameCounts = ConcurrentHashMap<String, Int>()
    private val executor = ThreadPoolExecutor(2, 2, 0L, TimeUnit.MILLISECONDS, ArrayBlockingQueue(64))
    private val cache = object : LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean = size > 8
    }

    private fun stem(fileName: String): String = fileName.substringBeforeLast('.', fileName)

    /** Calls the existing MainActivity JNI export; zero means native layout validation failed. */
    fun imageCount(libFileName: String): Int {
        val libraryStem = stem(libFileName)
        return try {
            MainActivity.getWilImageCountNative(dataRootPath, libraryStem).also { count ->
                Log.i(TAG, "imageCount library=$libraryStem count=$count")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "imageCount failed: $libraryStem", t)
            0
        }
    }

    fun setKnownFrameCounts(counts: Map<String, Int>) {
        frameCounts.clear()
        counts.forEach { (name, count) -> frameCounts[name.lowercase(Locale.ROOT)] = count }
    }

    fun decodeFrameAsync(libFileName: String, frameIndex: Int, callback: (Bitmap?) -> Unit) {
        val libraryStem = stem(libFileName)
        val normalized = libraryStem.lowercase(Locale.ROOT)
        val knownCount = frameCounts[normalized]
        if (frameIndex < 0 || (knownCount != null && frameIndex >= knownCount)) {
            Log.w(TAG, "frame out of range: $libraryStem@$frameIndex count=$knownCount")
            mainHandler.post { callback(null) }
            return
        }
        val key = normalized + ":" + frameIndex
        synchronized(cache) {
            cache[key]?.let { bitmap ->
                mainHandler.post { callback(bitmap) }
                return
            }
        }
        try {
            executor.execute {
                val bitmap = try {
                    // Restrict lookup to Data so another same-named file cannot shadow this pair.
                    val packed = MainActivity.decodeWilImageNative(dataRootPath, libraryStem, frameIndex)
                    if (packed != null && packed.size >= 3 &&
                        packed[0] in 1..8192 && packed[1] in 1..8192 &&
                        packed[0].toLong() * packed[1].toLong() <= 4L * 1024L * 1024L &&
                        packed.size.toLong() == 2L + packed[0].toLong() * packed[1].toLong()) {
                        Bitmap.createBitmap(packed, 2, packed[0], packed[0], packed[1], Bitmap.Config.ARGB_8888)
                    } else {
                        Log.w(TAG, "native decode returned empty: $libraryStem@$frameIndex")
                        null
                    }
                } catch (t: Throwable) {
                    Log.e(TAG, "native decode failed: $libraryStem@$frameIndex", t)
                    null
                }
                if (bitmap != null) synchronized(cache) { cache[key] = bitmap }
                mainHandler.post { callback(bitmap) }
            }
        } catch (t: RejectedExecutionException) {
            Log.w(TAG, "decode queue full: $libraryStem@$frameIndex")
            mainHandler.post { callback(null) }
        }
    }
}

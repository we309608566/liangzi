package com.ybmir2.preview.playback

import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * Main-thread playback ticker for an explicitly configured animation catalog.
 * It advances only from monotonic elapsed time and never guesses frame groups.
 */
class AndroidPlaybackDriver(
    private val catalog: AnimationGroupCatalog,
    private val onCursorChanged: (PlaybackCursor) -> Unit,
    initialSettings: PlaybackSettings = PlaybackSettings(),
    initialGroup: Int = 0,
    private val handler: Handler = Handler(Looper.getMainLooper())
) : AutoCloseable {
    private var settings = initialSettings
    private var cursor = PlaybackCursor(initialGroup, isPlaying = false)
    private var lastTickMs = 0L
    private var closed = false

    init {
        require(catalog.groups.isNotEmpty()) { "Playback catalog must contain at least one group" }
        require(initialGroup in catalog.groups.indices) { "Initial playback group is out of range" }
        catalog.frameIndex(initialGroup, cursor.frameIndex)
    }

    private val tick = object : Runnable {
        override fun run() {
            synchronized(this@AndroidPlaybackDriver) {
                if (closed || !cursor.isPlaying) return
                val now = SystemClock.uptimeMillis()
                val elapsed = (now - lastTickMs).coerceAtLeast(0L)
                lastTickMs = now
                cursor = PlaybackEngine.advance(cursor, elapsed, catalog.timings(), settings)
                onCursorChanged(cursor)
                if (!closed && cursor.isPlaying) handler.postDelayed(this, FRAME_INTERVAL_MS)
            }
        }
    }

    @Synchronized
    fun currentCursor(): PlaybackCursor = cursor

    @Synchronized
    fun currentFrameIndex(): Int = catalog.frameIndex(cursor.groupIndex, cursor.frameIndex)

    @Synchronized
    fun start() {
        check(!closed) { "Playback driver is closed" }
        if (cursor.isPlaying) return
        cursor = cursor.copy(isPlaying = true)
        lastTickMs = SystemClock.uptimeMillis()
        onCursorChanged(cursor)
        if (closed || !cursor.isPlaying) return
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, FRAME_INTERVAL_MS)
    }

    @Synchronized
    fun pause() {
        if (closed || !cursor.isPlaying) return
        handler.removeCallbacks(tick)
        cursor = cursor.copy(isPlaying = false)
        onCursorChanged(cursor)
    }

    @Synchronized
    fun seek(groupIndex: Int, localFrameIndex: Int) {
        check(!closed) { "Playback driver is closed" }
        catalog.frameIndex(groupIndex, localFrameIndex)
        cursor = PlaybackCursor(groupIndex, localFrameIndex, 0.0, cursor.isPlaying)
        lastTickMs = SystemClock.uptimeMillis()
        onCursorChanged(cursor)
    }

    @Synchronized
    fun updateSettings(newSettings: PlaybackSettings) {
        check(!closed) { "Playback driver is closed" }
        settings = newSettings
    }

    @Synchronized
    override fun close() {
        if (closed) return
        handler.removeCallbacks(tick)
        cursor = cursor.copy(isPlaying = false)
        closed = true
    }

    companion object {
        private const val FRAME_INTERVAL_MS = 16L
    }
}

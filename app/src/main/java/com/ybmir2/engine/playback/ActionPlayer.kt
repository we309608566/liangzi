package com.ybmir2.engine.playback

import android.os.Handler
import android.os.Looper

class ActionPlayer(
    private val frames: IntArray,
    private val tickMs: Int,
    private val loop: Boolean,
    private val onFrame: (Int) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private var position = 0
    var running = false
        private set

    fun play() {
        if (frames.isEmpty() || running) return
        running = true
        onFrame(frames[position])
        scheduleNext()
    }

    fun pause() {
        running = false
        handler.removeCallbacks(tick)
    }

    fun stop() {
        pause()
        position = 0
    }

    private val tick: Runnable = Runnable {
        if (!running) return@Runnable
        position++
        if (position >= frames.size) {
            if (loop) position = 0 else {
                position = frames.lastIndex
                running = false
                onFrame(frames[position])
                return@Runnable
            }
        }
        onFrame(frames[position])
        scheduleNext()
    }

    private fun scheduleNext() {
        if (running) handler.postDelayed(tick, tickMs.toLong())
    }
}

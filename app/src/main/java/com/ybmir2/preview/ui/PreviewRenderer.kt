package com.ybmir2.preview.ui

import com.ybmir2.preview.playback.AnimPlayer
import com.ybmir2.preview.playback.AnimationGroupFrameCache

class PreviewRenderer(private val cache: AnimationGroupFrameCache) {
    var player: AnimPlayer? = null
    fun draw(nowMs: Long) {
        val p = player ?: return
        p.tick(nowMs)
        val group = p.group
        val frameIndex = p.getCurrentGlobalFrameIndex()
        if (cache.acquireFrame(group.wilKey, frameIndex) == null) return
        try {
            // Rendering is intentionally a no-op until decoded RGBA frames exist.
            // Keep the acquired index stable so release always matches this exact lease.
        } finally {
            cache.releaseFrame(group.wilKey, frameIndex)
        }
    }
}

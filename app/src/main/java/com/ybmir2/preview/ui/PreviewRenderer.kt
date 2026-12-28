package com.ybmir2.preview.ui

import com.ybmir2.preview.playback.AnimPlayer
import com.ybmir2.preview.playback.AnimationGroupFrameCache

class PreviewRenderer(private val cache: AnimationGroupFrameCache) {
    var player: AnimPlayer? = null
    fun draw(nowMs: Long) {
        val p = player ?: return
        p.tick(nowMs)
        val group = p.group
        val frame = cache.acquireFrame(group.wilKey, p.getCurrentGlobalFrameIndex()) ?: return
        try {
            // Rendering is intentionally a no-op until decoded RGBA frames exist.
        } finally {
            cache.releaseFrame(group.wilKey, p.getCurrentGlobalFrameIndex())
        }
    }
}

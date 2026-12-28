package com.ybmir2.preview.resource

import java.util.Locale

open class SpriteSession {
    fun makeFrameKey(wilKey: String, frameIndex: Int): String {
        require(frameIndex >= 0)
        return "${wilKey.lowercase(Locale.ROOT)}:$frameIndex"
    }
    /** maxBytes is checked by a real decoder before allocating the RGBA pixel buffer. */
    open fun decodeFrame(wilKey: String, frameIndex: Int, maxBytes: Long): SpriteFrame? = null
    open fun releaseFrame(frame: SpriteFrame) = Unit
}

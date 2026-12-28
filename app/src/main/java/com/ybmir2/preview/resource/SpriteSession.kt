package com.ybmir2.preview.resource

open class SpriteSession {
    fun makeFrameKey(wilKey: String, frameIndex: Int): String {
        require(frameIndex >= 0)
        return "${wilKey.lowercase()}:$frameIndex"
    }
    /** Decoder stub: real WIL/WIX parsing is deliberately not claimed yet. */
    open fun decodeFrame(wilKey: String, frameIndex: Int): SpriteFrame? = null
    open fun releaseFrame(frame: SpriteFrame) = Unit
}

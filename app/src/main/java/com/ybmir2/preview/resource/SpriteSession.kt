package com.ybmir2.preview.resource
/** Decoder boundary; the baseline intentionally decodes no real WIL frames. */
open class SpriteSession {
 fun makeFrameKey(wilKey: String, frameIndex: Int): String = "$wilKey:$frameIndex"
 open fun decodeFrame(wilKey: String, frameIndex: Int): SpriteFrame? = null
 open fun releaseFrame(frame: SpriteFrame) { /* no native allocation in stub */ }
}

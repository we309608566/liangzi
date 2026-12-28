package com.ybmir2.preview.resource
/** Decoder boundary; the baseline intentionally decodes no real WIL frames. */
open class SpriteSession {
 fun makeFrameKey(wilKey: String, frameIndex: Int): String = "$wilKey:$frameIndex"
 /**
  * Decoder must inspect frame dimensions/index metadata before allocating pixel storage and
  * return null when the RGBA-equivalent frame weight exceeds maxBytes.
  */
 open fun decodeFrame(wilKey: String, frameIndex: Int, maxBytes: Long): SpriteFrame? = null
 open fun releaseFrame(frame: SpriteFrame) { /* no native allocation in stub */ }
}

package com.ybmir2.preview.resource
/** Result distinguishes an absent frame from a valid frame that cannot fit the remaining budget. */
sealed class FrameDecodeResult {
 data class Ready(val frame: SpriteFrame) : FrameDecodeResult()
 object Missing : FrameDecodeResult()
 object OverBudget : FrameDecodeResult()
}
/** Decoder boundary; the baseline intentionally decodes no real WIL frames. */
open class SpriteSession {
 fun makeFrameKey(wilKey: String, frameIndex: Int): String = "$wilKey:$frameIndex"
 /**
  * Inspect frame dimensions/index metadata before allocating pixels. Return OverBudget without
  * allocating the pixel buffer when the frame exceeds maxBytes.
  */
 open fun decodeFrame(wilKey: String, frameIndex: Int, maxBytes: Long): FrameDecodeResult =
  FrameDecodeResult.Missing
 open fun releaseFrame(frame: SpriteFrame) { /* no native allocation in stub */ }
}

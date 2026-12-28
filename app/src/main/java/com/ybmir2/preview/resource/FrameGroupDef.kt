package com.ybmir2.preview.resource
data class FrameGroupDef(
 val index: Int, val name: String, val wilKey: String, val startFrame: Int,
 val totalFrame: Int, val intervalMs: Int, val layer: Int
) {
 init {
  require(startFrame >= 0)
  require(totalFrame >= 0)
  require(startFrame.toLong() + totalFrame.toLong() <= Int.MAX_VALUE.toLong()) {
   "Frame range exceeds the supported integer index space"
  }
  require(intervalMs >= 0)
 }
}

package com.ybmir2.preview.resource
class SpriteFrame(val width: Int, val height: Int, val pixels: ByteArray) {
 var refCount: Int = 0
  private set
 init {
  require(width >= 0 && height >= 0)
  val bytes = width.toLong() * height.toLong() * 4L
  require(bytes <= Int.MAX_VALUE.toLong())
  require(pixels.size.toLong() <= bytes || bytes == 0L)
 }
 @Synchronized fun retain() { check(refCount < Int.MAX_VALUE); refCount++ }
 @Synchronized fun release() { check(refCount > 0) { "Frame reference count underflow" }; refCount-- }
 fun byteSize(): Long = width.toLong() * height.toLong() * 4L
}

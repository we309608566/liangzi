package com.ybmir2.preview.resource

/**
 * RGBA frame. The accounted byte weight is required to equal the backing pixel array,
 * so the cache cannot undercount memory due to malformed dimensions or buffer lengths.
 */
class SpriteFrame(
 val width: Int,
 val height: Int,
 val pixels: ByteArray
) {
 private val rgbaByteSize: Long = run {
  require(width >= 0 && height >= 0) { "Frame dimensions must be non-negative" }
  val bytes = try {
   Math.multiplyExact(Math.multiplyExact(width.toLong(), height.toLong()), 4L)
  } catch (e: ArithmeticException) {
   throw IllegalArgumentException("Frame dimensions overflow RGBA byte size", e)
  }
  require(bytes <= Int.MAX_VALUE.toLong()) { "Frame is too large for a single ByteArray" }
  require(pixels.size.toLong() == bytes) { "RGBA pixel buffer size does not match dimensions" }
  bytes
 }

 @Volatile
 var refCount: Int = 0
  private set

 @Synchronized fun retain() {
  check(refCount < Int.MAX_VALUE) { "Frame reference count overflow" }
  refCount++
 }

 @Synchronized fun release() {
  check(refCount > 0) { "Frame reference count underflow" }
  refCount--
 }

 fun byteSize(): Long = rgbaByteSize
}

package com.ybmir2.preview.resource

class SpriteFrame(
    val width: Int,
    val height: Int,
    val pixels: ByteArray,
    val hotX: Int = 0,
    val hotY: Int = 0
) {
    init {
        require(width > 0 && height > 0) { "SpriteFrame dimensions must be positive" }
        val expected = Math.multiplyExact(Math.multiplyExact(width.toLong(), height.toLong()), 4L)
        require(expected <= Int.MAX_VALUE && pixels.size.toLong() == expected) {
            "RGBA pixel buffer size does not match frame dimensions"
        }
    }

    @Volatile
    var refCount: Int = 0
        private set

    @Synchronized
    fun retain() {
        check(refCount < Int.MAX_VALUE) { "SpriteFrame reference count overflow" }
        refCount++
    }

    @Synchronized
    fun release() {
        check(refCount > 0) { "SpriteFrame reference count underflow" }
        refCount--
    }

    fun byteSize(): Long = width.toLong() * height.toLong() * 4L
}

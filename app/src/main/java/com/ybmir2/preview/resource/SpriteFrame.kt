package com.ybmir2.preview.resource

class SpriteFrame(\n    val width: Int,\n    val height: Int,\n    val pixels: ByteArray,\n    val hotX: Int = 0,\n    val hotY: Int = 0\n) {
    init {
        require(width > 0 && height > 0) { "SpriteFrame dimensions must be positive" }
        val expected = Math.multiplyExact(Math.multiplyExact(width.toLong(), height.toLong()), 4L)
        require(expected <= Int.MAX_VALUE && pixels.size.toLong() == expected)
    }
    @Volatile var refCount: Int = 0
        private set
    @Synchronized fun retain() {
        check(refCount < Int.MAX_VALUE) { "SpriteFrame reference count overflow" }
        refCount++
    }
    @Synchronized fun release() {
        check(refCount > 0) { "SpriteFrame reference count underflow" }
        refCount--
    }
    fun byteSize(): Long = width.toLong() * height.toLong() * 4L
}

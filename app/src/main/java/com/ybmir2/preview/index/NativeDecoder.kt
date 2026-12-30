package com.ybmir2.preview.index

object NativeDecoder {
    init { System.loadLibrary("ybmir2native") }
    private external fun nativeDetectVariant(path: String): Int

    fun detectVariant(path: String): Variant = when (nativeDetectVariant(path)) {
        1 -> Variant.LEGACY
        2 -> Variant.WILI
        else -> Variant.UNKNOWN
    }

    enum class Variant { UNKNOWN, LEGACY, WILI }
}

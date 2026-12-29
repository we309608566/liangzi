package com.ybmir2.preview.jni

object NativeSpriteBridge {
    init { System.loadLibrary("ybmir2preview") }

    external fun nativeVersion(): Int

    /** The native parser duplicates fd; the caller remains responsible for closing it. */
    external fun nativeOpenWilFd(fd: Int, wilLength: Long, wixOffsets: LongArray): Boolean
    external fun nativeFrameCount(): Int

    /** Returns 16 bytes of little-endian width/height/hotX/hotY followed by 8-bit indices. */
    external fun nativeDecodeIndexedFrame(index: Int): ByteArray?

    /** Returns the embedded 256-entry BGRA/RGBQUAD palette without assigning alpha semantics. */
    external fun nativePaletteBgra(): ByteArray?
}

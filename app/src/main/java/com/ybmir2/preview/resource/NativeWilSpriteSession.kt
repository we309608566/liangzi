package com.ybmir2.preview.resource

import com.ybmir2.preview.jni.NativeSpriteBridge
import com.ybmir2.preview.logic.SafAssetFileManager
import java.util.Locale

/**
 * Serial-thread adapter from the verified WIL/WIX reader to the RGBA frame cache.
 * The native parser owns one active WIL at a time, so callers must serialize decodeFrame.
 */
class NativeWilSpriteSession(
    private val assets: SafAssetFileManager
) : SpriteSession() {
    private var activeWil: String? = null
    private var activePalette: ByteArray? = null

    @Synchronized
    override fun decodeFrame(wilKey: String, frameIndex: Int, maxBytes: Long): SpriteFrame? {
        require(frameIndex >= 0 && maxBytes >= 0L)
        val normalized = wilKey.lowercase(Locale.ROOT)
        if (activeWil != normalized) {
            val verification = assets.verifyWixIndex(wilKey) ?: return null
            val descriptor = assets.openWilFileDescriptor(wilKey) ?: return null
            val opened = descriptor.use {
                NativeSpriteBridge.nativeOpenWilFd(it.fd, verification.wilLength, verification.rawOffsets)
            }
            if (!opened) return null
            activePalette = NativeSpriteBridge.nativePaletteBgra() ?: return null
            activeWil = normalized
        }
        val palette = activePalette ?: return null
        val raw = NativeSpriteBridge.nativeDecodeIndexedFrame(frameIndex) ?: return null
        if (raw.size < 16) return null
        val header = java.nio.ByteBuffer.wrap(raw, 0, 16).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val width = header.int
        val height = header.int
        val hotX = header.int
        val hotY = header.int
        if (width <= 0 || height <= 0) return null
        val rgbaBytes = runCatching {
            Math.multiplyExact(Math.multiplyExact(width.toLong(), height.toLong()), 4L)
        }.getOrNull() ?: return null
        if (rgbaBytes > maxBytes || rgbaBytes > Int.MAX_VALUE) return null
        val converted = runCatching { IndexedFrameConverter.toRgba(raw, palette) }.getOrNull() ?: return null
        return SpriteFrame(converted.width, converted.height, converted.rgba, converted.hotX, converted.hotY)
    }

    @Synchronized
    override fun releaseFrame(frame: SpriteFrame) = Unit
}

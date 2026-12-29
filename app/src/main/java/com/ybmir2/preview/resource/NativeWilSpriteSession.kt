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
    private var activeEntries: List<ObservedWixIndexReader.FrameEntry> = emptyList()
    private var activeRawToValidIndex: Map<Int, Int> = emptyMap()

    @Synchronized
    override fun decodeFrame(wilKey: String, frameIndex: Int, maxBytes: Long): SpriteFrame? {
        require(frameIndex >= 0 && maxBytes >= 0L)
        val normalized = wilKey.lowercase(Locale.ROOT)
        if (activeWil != normalized) {
            val verification = assets.verifyWixIndex(wilKey) ?: run {
                android.util.Log.e("Mir2Preview", "[PAIR_FAIL] wil=$wilKey reason=${assets.lastOpenError}")
                return null
            }
            val wixName = wilKey.substringBeforeLast('.', wilKey) + ".wix"
            android.util.Log.i("Mir2Preview", "[WIX_CHECK] name=$wilKey variant=LEGACY totalEntry=${verification.totalEntryCount} validEntry=${verification.rawOffsets.size} rejected=${verification.rejectedEntryIndices.size}")
            android.util.Log.i("Mir2Preview", "[INDEX_MAP_READY] wil=$wilKey entries=${verification.entries.size} groupIndex=rawIndex nativeIndex=validIndex")
            val descriptor = assets.openWilFileDescriptor(wilKey) ?: run {
                android.util.Log.e("Mir2Preview", "[PAIR_FAIL] wil=$wilKey wix=$wixName reason=${assets.lastOpenError}")
                return null
            }
            val opened = descriptor.use {
                NativeSpriteBridge.nativeOpenWilFd(it.fd, verification.wilLength, verification.rawOffsets)
            }
            if (!opened) {
                android.util.Log.e("Mir2Preview", "[PAIR_FAIL] wil=$wilKey wix=$wixName nativeOpen=false")
                return null
            }
            android.util.Log.i("Mir2Preview", "[PAIR_OK] wil=$wilKey wix=$wixName length=${verification.wilLength}")
            val embeddedPalette = NativeSpriteBridge.nativePaletteBgra() ?: run {
                android.util.Log.e("Mir2Preview", "[PALETTE_FAIL] wil=$wilKey embedded palette unavailable")
                return null
            }
            val externalPalette = assets.readOptionalPalette(wilKey)
            activePalette = if (externalPalette != null && externalPalette.size == 768) {
                ByteArray(1024).also { bgra ->
                    for (i in 0 until 256) {
                        val rgb = i * 3
                        val quad = i * 4
                        bgra[quad] = externalPalette[rgb + 2]
                        bgra[quad + 1] = externalPalette[rgb + 1]
                        bgra[quad + 2] = externalPalette[rgb]
                        bgra[quad + 3] = 0
                    }
                }.also {
                    android.util.Log.i("Mir2Preview", "[PAL_OK] wil=$wilKey source=same-name-pal bytes=768")
                }
            } else {
                android.util.Log.i("Mir2Preview", "[PAL_FALLBACK] wil=$wilKey source=embedded-wil-palette")
                embeddedPalette
            }
            activeEntries = verification.entries
            activeRawToValidIndex = verification.entries.associate { it.rawIndex to it.validIndex }
            activeWil = normalized
        }
        val palette = activePalette ?: return null
        // Animation-group frame numbers are positions in the original WIX (rawIndex).
        // Native receives only the compact, validated offset-table index (validIndex).
        val validIndex = activeRawToValidIndex[frameIndex]
        if (validIndex == null) {
            android.util.Log.e("Mir2Preview", "[INDEX_MAP_MISS] wil=$wilKey rawIndex=$frameIndex reason=no validated WIX entry")
            return null
        }
        val mapping = activeEntries.getOrNull(validIndex)
        if (mapping == null || mapping.rawIndex != frameIndex || mapping.validIndex != validIndex) {
            android.util.Log.e("Mir2Preview", "[INDEX_MAP_CORRUPT] wil=$wilKey rawIndex=$frameIndex validIndex=$validIndex")
            return null
        }
        android.util.Log.d("Mir2Preview", "[INDEX_MAP] wil=$wilKey rawIndex=${mapping.rawIndex} validIndex=${mapping.validIndex} offset=${mapping.offset}")
        val raw = NativeSpriteBridge.nativeDecodeIndexedFrame(validIndex) ?: run {
            android.util.Log.e("Mir2Preview", "[FRAME_FAIL] wil=$wilKey rawIndex=${mapping.rawIndex} validIndex=${mapping.validIndex} offset=${mapping.offset} native frame read failed")
            return null
        }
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
        val converted = runCatching { IndexedFrameConverter.toRgba(raw, palette) }.getOrElse {
            android.util.Log.e("Mir2Preview", "[PALETTE_FAIL] wil=$wilKey index=$frameIndex", it)
            return null
        }
        android.util.Log.i("Mir2Preview", "[DECODE_OK] wil=$wilKey index=$frameIndex width=$width height=$height hotX=$hotX hotY=$hotY indexedBytes=${raw.size - 16}")
        return SpriteFrame(converted.width, converted.height, converted.rgba, converted.hotX, converted.hotY)
    }

    @Synchronized
    override fun releaseFrame(frame: SpriteFrame) = Unit
}

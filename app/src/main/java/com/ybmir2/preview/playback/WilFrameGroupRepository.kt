package com.ybmir2.preview.playback

import com.ybmir2.preview.index.NativeDecoder
import com.ybmir2.preview.index.NativeFrame
import com.ybmir2.preview.renderer.GLSprite
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Small seam around JNI so frame-order and cache behavior can be tested without Android native assets. */
interface WilFrameDecoder {
    fun frameCount(wilPath: String, wixPath: String): Int
    fun decodeFrame(wilPath: String, wixPath: String, rawIndex: Int): NativeFrame?
}

private object NativeWilFrameDecoder : WilFrameDecoder {
    override fun frameCount(wilPath: String, wixPath: String): Int =
        NativeDecoder.frameCount(wilPath, wixPath)

    override fun decodeFrame(wilPath: String, wixPath: String, rawIndex: Int): NativeFrame? =
        NativeDecoder.decodeFrame(wilPath, wixPath, rawIndex)
}

/** Decodes exactly the table-listed frames; no contiguous range or stride is inferred. */
class WilFrameGroupRepository(
    private val wilPath: String,
    private val wixPath: String,
    private val onSpritesEvicted: (List<GLSprite>) -> Unit = {},
    private val cacheBudgetBytes: Long = GroupResourceCache.DEFAULT_BUDGET_BYTES,
    private val decoder: WilFrameDecoder = NativeWilFrameDecoder
) : AutoCloseable {
    private val cache = GroupResourceCache(
        budgetBytes = cacheBudgetBytes,
        onSpritesEvicted = onSpritesEvicted
    )
    private val io: ExecutorService = Executors.newSingleThreadExecutor()

    init {
        require(cacheBudgetBytes > 0) { "cacheBudgetBytes must be positive" }
    }

    fun matches(candidateWilPath: String, candidateWixPath: String): Boolean =
        wilPath == candidateWilPath && wixPath == candidateWixPath

    fun frameCount(): Int = decoder.frameCount(wilPath, wixPath)

    fun preloadActionGroup(
        groupIndex: Int,
        action: MirActionSpec,
        blendMode: Int = 0,
        layer: Int = 0,
        hotspotOffsetX: Int = 0,
        hotspotOffsetY: Int = 0
    ): CompletableFuture<Boolean> =
        CompletableFuture.supplyAsync({
            if (groupIndex < 0 || action.frameIndices.isEmpty()) return@supplyAsync false
            val count = frameCount()
            if (action.frameIndices.any { it !in 0 until count }) return@supplyAsync false
            cache.moveWindowTo(groupIndex)
            val key = cacheKey(action, blendMode, layer, hotspotOffsetX, hotspotOffsetY)
            if (cache.get(key) != null) return@supplyAsync true

            // Decode each unique raw index once; repeated entries share the same bitmap.
            val decodedByIndex = LinkedHashMap<Int, GLSprite>()
            for (rawIndex in action.frameIndices.distinct()) {
                val decoded = decoder.decodeFrame(wilPath, wixPath, rawIndex)
                if (decoded == null) {
                    releaseUncached(decodedByIndex.values)
                    return@supplyAsync false
                }
                val sprite = GLSprite(decoded.rgba, decoded.width, decoded.height, decoded.hotX, decoded.hotY, blendMode, layer, hotspotOffsetX, hotspotOffsetY)
                decodedByIndex[rawIndex] = sprite
                if (decodedByIndex.values.sumOf { it.byteWeight } > cacheBudgetBytes) {
                    releaseUncached(decodedByIndex.values)
                    return@supplyAsync false
                }
            }
            val orderedFrames = action.frameIndices.map { decodedByIndex[it] ?: run {
                releaseUncached(decodedByIndex.values)
                return@supplyAsync false
            } }
            val cached = cache.tryPut(groupIndex, key, orderedFrames)
            if (!cached) releaseUncached(decodedByIndex.values)
            cached
        }, io)

    /** Releases decoded sprites that never became cache-owned resources. */
    private fun releaseUncached(sprites: Collection<GLSprite>) {
        if (sprites.isNotEmpty()) onSpritesEvicted(sprites.distinctBy { System.identityHashCode(it) })
    }

    fun frameForAction(
        action: MirActionSpec,
        rawFrameIndex: Int,
        blendMode: Int = 0,
        layer: Int = 0,
        hotspotOffsetX: Int = 0,
        hotspotOffsetY: Int = 0
    ): GLSprite? {
        val position = action.frameIndices.indexOf(rawFrameIndex)
        if (position < 0) return null
        return cache.get(cacheKey(action, blendMode, layer, hotspotOffsetX, hotspotOffsetY))?.getOrNull(position)
    }

    private fun cacheKey(
        action: MirActionSpec,
        blendMode: Int,
        layer: Int,
        hotspotOffsetX: Int,
        hotspotOffsetY: Int
    ) = GroupCacheKey(
        wilPath, action.frameIndices.first(), action.frameIndices,
        blendMode, layer, hotspotOffsetX, hotspotOffsetY
    )

    fun moveWindowTo(groupIndex: Int) = cache.moveWindowTo(groupIndex)
    fun memoryBytes(): Long = cache.memoryBytes()

    override fun close() {
        io.shutdownNow()
        cache.clear()
    }
}

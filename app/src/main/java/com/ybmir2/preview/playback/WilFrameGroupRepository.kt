package com.ybmir2.preview.playback

import com.ybmir2.preview.index.NativeDecoder
import com.ybmir2.preview.renderer.GLSprite
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Background WIL decoder; GL rendering reads cached sprites and never performs file I/O. */
class WilFrameGroupRepository(
    private val wilPath: String,
    private val wixPath: String,
    private val onSpritesEvicted: (List<GLSprite>) -> Unit = {}
) : AutoCloseable {
    private val cache = GroupResourceCache(onSpritesEvicted = onSpritesEvicted)
    private val io: ExecutorService = Executors.newSingleThreadExecutor()

    fun matches(candidateWilPath: String, candidateWixPath: String): Boolean =
        wilPath == candidateWilPath && wixPath == candidateWixPath

    fun frameCount(): Int = NativeDecoder.frameCount(wilPath, wixPath)

    fun preloadActionGroup(groupIndex: Int, action: MirActionSpec, blendMode: Int = 0): CompletableFuture<Boolean> =
        CompletableFuture.supplyAsync({
            if (groupIndex < 0) return@supplyAsync false
            val total = action.directionCount.toLong() * action.directionStride.toLong()
            val endExclusive = action.startRawIndex.toLong() + total
            if (endExclusive > frameCount().toLong() || total <= 0L || total > Int.MAX_VALUE.toLong()) {
                return@supplyAsync false
            }
            cache.moveWindowTo(groupIndex)
            val sprites = ArrayList<GLSprite>(total.toInt())
            var bytes = 0L
            for (rawIndex in action.startRawIndex until endExclusive.toInt()) {
                val decoded = NativeDecoder.decodeFrame(wilPath, wixPath, rawIndex) ?: return@supplyAsync false
                val sprite = GLSprite(decoded.rgba, decoded.width, decoded.height, decoded.hotX, decoded.hotY, blendMode)
                bytes += sprite.byteWeight
                if (bytes > GroupResourceCache.DEFAULT_BUDGET_BYTES) return@supplyAsync false
                sprites += sprite
            }
            cache.tryPut(groupIndex, GroupCacheKey(wilPath, action.startRawIndex), sprites)
        }, io)

    fun frameForAction(action: MirActionSpec, rawFrameIndex: Int): GLSprite? {
        if (rawFrameIndex < action.startRawIndex) return null
        val offset = rawFrameIndex - action.startRawIndex
        val group = cache.get(GroupCacheKey(wilPath, action.startRawIndex)) ?: return null
        return group.getOrNull(offset)
    }

    fun moveWindowTo(groupIndex: Int) = cache.moveWindowTo(groupIndex)
    fun memoryBytes(): Long = cache.memoryBytes()

    override fun close() {
        io.shutdownNow()
        cache.clear()
    }
}

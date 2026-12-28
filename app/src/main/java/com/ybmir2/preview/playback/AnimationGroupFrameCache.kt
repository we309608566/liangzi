package com.ybmir2.preview.playback

import com.ybmir2.preview.cache.CacheBudgetExceededException
import com.ybmir2.preview.cache.GroupResourceCache

/**
 * Caches decoded frames for the five-group business window around the selected
 * group. The memory budget is a hard safety limit, not a replacement for that
 * window: when the complete window does not fit, the previous committed
 * window stays intact and the requested frame is decoded on demand, uncached.
 *
 * Frame resources are immutable decoded WIL index data in this app. A caller
 * holding the returned value keeps it strongly reachable for its decode/render
 * operation; releasing a cache entry cannot recycle that caller-held object.
 * Android Bitmaps are separately owned/recycled by MirSceneView.
 */
class AnimationGroupFrameCache<V : Any>(
    private val catalog: AnimationGroupCatalog,
    private val acquireFrame: (Int) -> V,
    releaseFrame: (V) -> Unit,
    maxCachedWeightBytes: Long = DEFAULT_MEMORY_BUDGET_BYTES,
    frameWeightBytes: (V) -> Long = { 1L }
) : AutoCloseable {
    private val resources = GroupResourceCache(
        acquire = acquireFrame,
        release = releaseFrame,
        maxWeight = maxCachedWeightBytes,
        weigher = frameWeightBytes
    )
    private var closed = false
    private var currentCenterGroup: Int? = null
    private var lastBudgetRejectedGroup: Int? = null

    init {
        require(maxCachedWeightBytes >= 0L) { "Animation frame cache budget cannot be negative" }
    }

    /** Attempts to preload every unique frame in the five-group window. */
    @Synchronized
    fun prepareGroup(groupIndex: Int): List<Int> {
        check(!closed) { "Animation frame cache is closed" }
        require(groupIndex in catalog.groups.indices) { "Animation group is out of range" }
        lastBudgetRejectedGroup = null
        val window = resources.moveTo(groupIndex, catalog.groups.size) { index ->
            catalog.frameIndicesForGroup(index)
        }
        currentCenterGroup = groupIndex
        return window
    }

    /**
     * Returns a cached frame when available. If the full five-group window
     * exceeds the budget, returns this requested frame via one-off decoding;
     * it is deliberately not inserted into the cache and the old window stays.
     */
    @Synchronized
    fun frame(groupIndex: Int, localFrameIndex: Int): V {
        check(!closed) { "Animation frame cache is closed" }
        val frameIndex = catalog.frameIndex(groupIndex, localFrameIndex)

        // Recenter for every selected group, even when that group is already
        // inside the previous window. Otherwise moving from center 0 to 1
        // would incorrectly keep the old {0,1,2} window instead of {0..3}.
        if (currentCenterGroup != groupIndex && lastBudgetRejectedGroup != groupIndex) {
            try {
                prepareGroup(groupIndex)
            } catch (error: CacheBudgetExceededException) {
                lastBudgetRejectedGroup = groupIndex
            }
        }

        // A failed recenter must not decode a duplicate when the requested
        // frame is already present in the previous committed window.
        return resources.get(frameIndex) ?: acquireFrame(frameIndex)
    }

    @Synchronized fun cachedGroups(): Set<Int> = resources.cachedGroups()
    @Synchronized fun cachedKeys(): Set<Int> = resources.cachedKeys()
    @Synchronized fun referenceCount(frameIndex: Int): Int = resources.referenceCount(frameIndex)
    @Synchronized fun currentWeightBytes(): Long = resources.currentWeight()
    fun memoryBudgetBytes(): Long = resources.budget()

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        currentCenterGroup = null
        lastBudgetRejectedGroup = null
        resources.close()
    }

    companion object {
        const val DEFAULT_MEMORY_BUDGET_BYTES = 32L * 1024L * 1024L
    }
}

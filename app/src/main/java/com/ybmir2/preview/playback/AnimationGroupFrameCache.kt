package com.ybmir2.preview.playback

import com.ybmir2.preview.cache.GroupResourceCache

/**
 * Connects verified animation-group membership to decoded frame resources.
 * The caller supplies decode/release operations so Android Bitmap ownership
 * can be handled by the UI layer while JVM tests use simple values.
 */
class AnimationGroupFrameCache<V : Any>(
    private val catalog: AnimationGroupCatalog,
    acquireFrame: (Int) -> V,
    releaseFrame: (V) -> Unit
) : AutoCloseable {
    private val resources = GroupResourceCache<Int, V>(acquireFrame, releaseFrame)
    private var closed = false

    @Synchronized
    fun prepareGroup(groupIndex: Int): List<Int> {
        check(!closed) { "Animation frame cache is closed" }
        require(groupIndex in catalog.groups.indices) { "Animation group is out of range" }
        return resources.moveTo(groupIndex, catalog.groups.size) { index ->
            catalog.frameIndicesForGroup(index)
        }
    }

    @Synchronized
    fun frame(groupIndex: Int, localFrameIndex: Int): V {
        check(!closed) { "Animation frame cache is closed" }
        val frameIndex = catalog.frameIndex(groupIndex, localFrameIndex)
        if (groupIndex !in resources.cachedGroups()) prepareGroup(groupIndex)
        return resources.get(frameIndex)
            ?: error("Frame $frameIndex was not acquired for animation group $groupIndex")
    }

    @Synchronized
    fun cachedGroups(): Set<Int> = resources.cachedGroups()

    @Synchronized
    fun referenceCount(frameIndex: Int): Int = resources.referenceCount(frameIndex)

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        resources.close()
    }
}

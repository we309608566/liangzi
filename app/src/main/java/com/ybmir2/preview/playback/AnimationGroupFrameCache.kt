package com.ybmir2.preview.playback

import android.util.Log
import com.ybmir2.preview.resource.FrameGroupDef
import com.ybmir2.preview.resource.SpriteFrame
import com.ybmir2.preview.resource.SpriteSession
import kotlin.math.max
import kotlin.math.min

/** Five-group sliding window with a hard decoded-RGBA memory cap and lazy LRU loading. */
class AnimationGroupFrameCache(
    private val session: SpriteSession,
    private val memoryBudgetBytes: Long = DEFAULT_MEMORY_BUDGET_BYTES,
    private val warningLogger: (String) -> Unit = { Log.w(TAG, it) }
) {
    private data class Source(val wilKey: String, val frameIndex: Int)
    private data class Entry(val frame: SpriteFrame, val bytes: Long)

    // LinkedHashMap insertion order is used as LRU order: hits move entries to the tail.
    private val loaded = linkedMapOf<String, Entry>()
    private var sources = emptyMap<String, Source>()
    private var activeFrameKeys = emptySet<String>()
    private var usedBytes = 0L
    private var closed = false

    init { require(memoryBudgetBytes >= 0L) }

    @Synchronized
    fun setCenterGroupIndex(groups: List<FrameGroupDef>, centerIdx: Int, additionalGroupIndices: Set<Int> = emptySet()) {
        check(!closed) { "cache is closed" }
        if (groups.isEmpty()) { clearWindow(); return }
        require(centerIdx in groups.indices)
        require(additionalGroupIndices.all { it in groups.indices })
        // Keep the normal center ±2 sliding window and explicitly pin composition members.
        // The same 32 MiB budget applies to the union; distant layers cannot bypass the cap.
        val target = ((max(0, centerIdx - 2)..min(groups.lastIndex, centerIdx + 2)).toSet() + additionalGroupIndices)
        val required = linkedMapOf<String, Source>()
        target.forEach { idx ->
            val group = groups[idx]
            val end = Math.addExact(group.startFrame, group.totalFrame)
            for (frameIndex in group.startFrame until end) {
                val key = session.makeFrameKey(group.wilKey, frameIndex)
                required.putIfAbsent(key, Source(group.wilKey, frameIndex))
            }
        }
        sources = required
        activeFrameKeys = required.keys
        evictObsolete()

        // Best-effort preload: commit each successful frame immediately. A large frame group
        // therefore retains a useful prefix instead of rolling back the entire five-group set.
        for ((key, source) in required) {
            if (loaded.containsKey(key)) continue
            val remaining = memoryBudgetBytes - usedBytes
            if (remaining <= 0L) break
            val frame = session.decodeFrame(source.wilKey, source.frameIndex, remaining)
            if (frame == null) {
                // A missing/filtered raw WIX entry must not block later valid frames in this group.
                warningLogger("preload skipped unavailable frame; continuing with later raw indices: $key")
                continue
            }
            val bytes = frame.byteSize()
            if (bytes > remaining) {
                session.releaseFrame(frame)
                warningLogger("frame exceeds remaining cache budget: $key")
                break
            }
            loaded[key] = Entry(frame, bytes)
            usedBytes = Math.addExact(usedBytes, bytes)
        }
        check(usedBytes in 0L..memoryBudgetBytes) { "resident memory budget invariant violated" }
    }

    @Synchronized
    fun acquireFrame(wilKey: String, frameIndex: Int): SpriteFrame? {
        if (closed) return null
        val key = session.makeFrameKey(wilKey, frameIndex)
        if (key !in activeFrameKeys) return null
        loaded[key]?.let { entry ->
            entry.frame.retain()
            touch(key, entry)
            return entry.frame
        }

        val source = sources[key] ?: return null
        // Free least-recently-used unleased frames until the decoder can use the full
        // remaining budget. Leased frames are pinned and are never invalidated underneath GL.
        while (true) {
            val remaining = memoryBudgetBytes - usedBytes
            if (remaining > 0L) {
                val frame = session.decodeFrame(source.wilKey, source.frameIndex, remaining)
                if (frame == null) {
                    // Null can mean corrupt/missing data OR that this frame is larger than
                    // the supplied allowance. Do not evict unrelated cached frames blindly.
                    warningLogger("frame decode unavailable within current free budget: $key")
                    return null
                }
                val bytes = frame.byteSize()
                if (bytes <= remaining) {
                    frame.retain()
                    loaded[key] = Entry(frame, bytes)
                    usedBytes = Math.addExact(usedBytes, bytes)
                    check(usedBytes <= memoryBudgetBytes)
                    return frame
                }
                session.releaseFrame(frame)
                warningLogger("decoded frame exceeds current free budget: $key")
                return null
            }
            if (!evictOneUnleased(exceptKey = key)) {
                warningLogger("frame unavailable: memory budget exhausted by pinned or oversized frames: $key")
                return null
            }
        }
    }

    @Synchronized
    fun releaseFrame(wilKey: String, frameIndex: Int) {
        val key = session.makeFrameKey(wilKey, frameIndex)
        val entry = loaded[key] ?: return
        if (entry.frame.refCount == 0) {
            warningLogger("ignored release without matching acquire")
            return
        }
        entry.frame.release()
        if ((closed || key !in activeFrameKeys) && entry.frame.refCount == 0) removeEntry(key, entry)
    }

    private fun touch(key: String, entry: Entry) {
        loaded.remove(key)
        loaded[key] = entry
    }

    private fun evictOneUnleased(exceptKey: String? = null): Boolean {
        val iterator = loaded.entries.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            if (item.key != exceptKey && item.value.frame.refCount == 0) {
                val entry = item.value
                iterator.remove()
                usedBytes -= entry.bytes
                session.releaseFrame(entry.frame)
                return true
            }
        }
        return false
    }

    private fun evictObsolete() {
        val iterator = loaded.entries.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            if (item.key !in activeFrameKeys && item.value.frame.refCount == 0) {
                val entry = item.value
                iterator.remove()
                usedBytes -= entry.bytes
                session.releaseFrame(entry.frame)
            }
        }
    }

    private fun removeEntry(key: String, entry: Entry) {
        if (loaded.remove(key) != null) {
            usedBytes -= entry.bytes
            session.releaseFrame(entry.frame)
        }
    }

    @Synchronized fun getUsedBytes(): Long = usedBytes
    fun getBudget(): Long = memoryBudgetBytes

    @Synchronized
    fun clearAll() {
        closed = true
        activeFrameKeys = emptySet()
        sources = emptyMap()
        evictObsolete()
    }

    private fun clearWindow() {
        activeFrameKeys = emptySet()
        sources = emptyMap()
        evictObsolete()
    }

    companion object {
        const val DEFAULT_MEMORY_BUDGET_BYTES = 32L * 1024L * 1024L
        private const val TAG = "AnimGroupCache"
    }
}

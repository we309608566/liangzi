package com.ybmir2.preview.playback

import android.util.Log
import com.ybmir2.preview.resource.FrameGroupDef
import com.ybmir2.preview.resource.SpriteFrame
import com.ybmir2.preview.resource.SpriteSession
import kotlin.math.max
import kotlin.math.min

/** Five-group sliding window with a hard decoded-RGBA memory cap. */
class AnimationGroupFrameCache(
    private val session: SpriteSession,
    private val memoryBudgetBytes: Long = DEFAULT_MEMORY_BUDGET_BYTES
) {
    private data class Entry(val frame: SpriteFrame, val bytes: Long)
    private val loaded = linkedMapOf<String, Entry>()
    private var window = emptySet<Int>()
    private var usedBytes = 0L
    private var closed = false

    init { require(memoryBudgetBytes >= 0L) }

    @Synchronized
    fun setCenterGroupIndex(groups: List<FrameGroupDef>, centerIdx: Int) {
        check(!closed) { "cache is closed" }
        if (groups.isEmpty()) { clearWindow(); return }
        require(centerIdx in groups.indices)
        val target = (max(0, centerIdx - 2)..min(groups.lastIndex, centerIdx + 2)).toSet()
        val required = linkedSetOf<Pair<String, Int>>()
        target.forEach { idx ->
            val g = groups[idx]
            for (frameIndex in g.startFrame until Math.addExact(g.startFrame, g.totalFrame)) {
                required += session.makeFrameKey(g.wilKey, frameIndex) to frameIndex
            }
        }
        val needed = required.map { it.first }.toSet()
        val candidates = linkedMapOf<String, Entry>()
        var candidateBytes = 0L
        try {
            for ((key, frameIndex) in required) {
                if (loaded.containsKey(key)) continue
                val wil = groups[target.first()].wilKey.let { _ ->
                    // key is canonicalized by SpriteSession; recover the group owning this frame.
                    target.asSequence().map { groups[it] }.first { g ->
                        frameIndex >= g.startFrame && frameIndex < g.startFrame + g.totalFrame &&
                            session.makeFrameKey(g.wilKey, frameIndex) == key
                    }.wilKey
                }
                val remaining = memoryBudgetBytes - usedBytes - candidateBytes
                if (remaining <= 0L) throw IllegalStateException("no remaining cache budget")
                val frame = session.decodeFrame(wil, frameIndex, remaining)
                    ?: throw IllegalStateException("required frame decode failed or exceeded budget: $key")
                val bytes = frame.byteSize()
                if (bytes > memoryBudgetBytes || candidateBytes > memoryBudgetBytes - bytes) {
                    session.releaseFrame(frame)
                    throw IllegalStateException("frame cache budget exceeded")
                }
                candidates[key] = Entry(frame, bytes)
                candidateBytes += bytes
            }
        } catch (e: Exception) {
            candidates.values.forEach { session.releaseFrame(it.frame) }
            Log.w(TAG, "preload transaction rolled back: ${e.message}")
            return
        }

        val pinnedOld = loaded.filter { (key, entry) -> key !in needed && entry.frame.refCount > 0 }
        val retainedBytes = pinnedOld.values.sumOf { it.bytes }
        val existingNeededBytes = loaded.filterKeys { it in needed }.values.sumOf { it.bytes }
        if (retainedBytes + existingNeededBytes + candidateBytes > memoryBudgetBytes) {
            candidates.values.forEach { session.releaseFrame(it.frame) }
            Log.w(TAG, "preload transaction exceeds resident memory budget")
            return
        }

        val iterator = loaded.iterator()
        while (iterator.hasNext()) {
            val (key, entry) = iterator.next()
            if (key !in needed && entry.frame.refCount == 0) {
                iterator.remove()
                usedBytes -= entry.bytes
                session.releaseFrame(entry.frame)
            }
        }
        candidates.forEach { (key, entry) -> loaded[key] = entry; usedBytes += entry.bytes }
        window = target
        check(usedBytes <= memoryBudgetBytes) { "resident memory budget invariant violated" }
    }

    @Synchronized fun acquireFrame(wilKey: String, frameIndex: Int): SpriteFrame? {
        if (closed) return null
        return loaded[session.makeFrameKey(wilKey, frameIndex)]?.frame?.also { it.retain() }
    }

    @Synchronized fun releaseFrame(wilKey: String, frameIndex: Int) {
        val entry = loaded[session.makeFrameKey(wilKey, frameIndex)] ?: return
        if (entry.frame.refCount == 0) {
            Log.w(TAG, "ignored release without matching acquire")
            return
        }
        entry.frame.release()
        if (closed && entry.frame.refCount == 0) {
            loaded.entries.removeAll { it.value === entry }
            usedBytes -= entry.bytes
            session.releaseFrame(entry.frame)
        }
    }

    @Synchronized fun getUsedBytes(): Long = usedBytes
    fun getBudget(): Long = memoryBudgetBytes

    @Synchronized fun clearAll() {
        closed = true
        val it = loaded.iterator()
        while (it.hasNext()) {
            val (_, entry) = it.next()
            if (entry.frame.refCount == 0) {
                it.remove(); usedBytes -= entry.bytes; session.releaseFrame(entry.frame)
            }
        }
        window = emptySet()
    }

    private fun clearWindow() {
        val it = loaded.iterator()
        while (it.hasNext()) {
            val (_, entry) = it.next()
            if (entry.frame.refCount == 0) {
                it.remove(); usedBytes -= entry.bytes; session.releaseFrame(entry.frame)
            }
        }
        window = emptySet()
    }

    companion object { const val DEFAULT_MEMORY_BUDGET_BYTES = 32L * 1024L * 1024L; private const val TAG = "AnimGroupCache" }
}

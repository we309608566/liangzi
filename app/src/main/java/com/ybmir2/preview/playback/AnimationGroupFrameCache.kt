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
    private val memoryBudgetBytes: Long = DEFAULT_MEMORY_BUDGET_BYTES,
    private val warningLogger: (String) -> Unit = { Log.w(TAG, it) }
) {
    private data class Entry(val frame: SpriteFrame, val bytes: Long)
    private val loaded = linkedMapOf<String, Entry>()
    private var activeFrameKeys = emptySet<String>()
    private var usedBytes = 0L
    private var closed = false

    init { require(memoryBudgetBytes >= 0L) }

    @Synchronized
    fun setCenterGroupIndex(groups: List<FrameGroupDef>, centerIdx: Int) {
        check(!closed) { "cache is closed" }
        if (groups.isEmpty()) { clearWindow(); return }
        require(centerIdx in groups.indices)

        val target = (max(0, centerIdx - 2)..min(groups.lastIndex, centerIdx + 2)).toSet()
        val required = linkedMapOf<String, Pair<String, Int>>()
        target.forEach { idx ->
            val group = groups[idx]
            val end = Math.addExact(group.startFrame, group.totalFrame)
            for (frameIndex in group.startFrame until end) {
                val key = session.makeFrameKey(group.wilKey, frameIndex)
                required.putIfAbsent(key, group.wilKey to frameIndex)
            }
        }
        val needed = required.keys
        // The requested window becomes authoritative even if decoding later fails.
        // This ensures leases for frames outside the new window are reclaimed on return.
        activeFrameKeys = needed

        // Reclaim obsolete, unleased frames before decoding replacements. This lets a full
        // 32 MiB window slide without temporarily exceeding the hard resident-memory cap.
        val iterator = loaded.iterator()
        while (iterator.hasNext()) {
            val (key, entry) = iterator.next()
            if (key !in needed && entry.frame.refCount == 0) {
                iterator.remove()
                usedBytes -= entry.bytes
                session.releaseFrame(entry.frame)
            }
        }

        val candidates = linkedMapOf<String, Entry>()
        var candidateBytes = 0L
        try {
            for ((key, source) in required) {
                if (loaded.containsKey(key)) continue
                // Subtract only after proving the resident and staged totals fit. This
                // avoids signed Long underflow for extreme caller-supplied budgets/state.
                if (usedBytes > memoryBudgetBytes ||
                    candidateBytes > memoryBudgetBytes - usedBytes
                ) {
                    throw IllegalStateException("no remaining cache budget")
                }
                val remaining = memoryBudgetBytes - usedBytes - candidateBytes
                if (remaining <= 0L) throw IllegalStateException("no remaining cache budget")
                val (wilKey, frameIndex) = source
                val frame = session.decodeFrame(wilKey, frameIndex, remaining)
                    ?: throw IllegalStateException("required frame decode failed or exceeded budget: $key")
                val bytes = frame.byteSize()
                if (bytes > remaining) {
                    session.releaseFrame(frame)
                    throw IllegalStateException("frame exceeds remaining cache budget: $key")
                }
                candidates[key] = Entry(frame, bytes)
                candidateBytes = Math.addExact(candidateBytes, bytes)
            }
        } catch (e: Exception) {
            candidates.values.forEach { session.releaseFrame(it.frame) }
            warningLogger("preload stopped; already-retained frames remain valid: ${e.message}")
            return
        }

        if (usedBytes > memoryBudgetBytes ||
            candidateBytes > memoryBudgetBytes - usedBytes
        ) {
            candidates.values.forEach { session.releaseFrame(it.frame) }
            warningLogger("preload exceeds resident memory budget")
            return
        }
        candidates.forEach { (key, entry) ->
            loaded[key] = entry
            usedBytes = Math.addExact(usedBytes, entry.bytes)
        }
        check(usedBytes <= memoryBudgetBytes) { "resident memory budget invariant violated" }
    }

    @Synchronized fun acquireFrame(wilKey: String, frameIndex: Int): SpriteFrame? {
        if (closed) return null
        val key = session.makeFrameKey(wilKey, frameIndex)
        // An outstanding lease keeps an obsolete frame alive for its current consumer,
        // but the frame must not be handed to new consumers outside the active window.
        if (key !in activeFrameKeys) return null
        return loaded[key]?.frame?.also { it.retain() }
    }

    @Synchronized fun releaseFrame(wilKey: String, frameIndex: Int) {
        val entry = loaded[session.makeFrameKey(wilKey, frameIndex)] ?: return
        if (entry.frame.refCount == 0) {
            warningLogger("ignored release without matching acquire")
            return
        }
        entry.frame.release()
        if ((closed || keyFor(wilKey, frameIndex) !in activeFrameKeys) && entry.frame.refCount == 0) {
            loaded.entries.removeAll { it.value === entry }
            usedBytes -= entry.bytes
            session.releaseFrame(entry.frame)
        }
    }

    private fun keyFor(wilKey: String, frameIndex: Int): String =
        session.makeFrameKey(wilKey, frameIndex)

    @Synchronized fun getUsedBytes(): Long = usedBytes
    fun getBudget(): Long = memoryBudgetBytes

    @Synchronized fun clearAll() {
        closed = true
        val it = loaded.iterator()
        while (it.hasNext()) {
            val (_, entry) = it.next()
            if (entry.frame.refCount == 0) {
                it.remove()
                usedBytes -= entry.bytes
                session.releaseFrame(entry.frame)
            }
        }
        activeFrameKeys = emptySet()
    }

    private fun clearWindow() {
        val it = loaded.iterator()
        while (it.hasNext()) {
            val (_, entry) = it.next()
            if (entry.frame.refCount == 0) {
                it.remove()
                usedBytes -= entry.bytes
                session.releaseFrame(entry.frame)
            }
        }
        activeFrameKeys = emptySet()
    }

    companion object {
        const val DEFAULT_MEMORY_BUDGET_BYTES = 32L * 1024L * 1024L
        private const val TAG = "AnimGroupCache"
    }
}

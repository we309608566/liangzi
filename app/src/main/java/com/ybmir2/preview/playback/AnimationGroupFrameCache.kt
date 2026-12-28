package com.ybmir2.preview.playback
import android.util.Log
import com.ybmir2.preview.resource.FrameDecodeResult
import com.ybmir2.preview.resource.FrameGroupDef
import com.ybmir2.preview.resource.SpriteFrame
import com.ybmir2.preview.resource.SpriteSession

/** Five-group transactional cache with a hard RGBA-equivalent memory ceiling. */
class AnimationGroupFrameCache(
 private val session: SpriteSession,
 private val memoryBudgetBytes: Long = DEFAULT_MEMORY_BUDGET_BYTES
) : AutoCloseable {
 private data class Entry(val frame: SpriteFrame, val bytes: Long, var inWindow: Boolean)
 private val entries = LinkedHashMap<String, Entry>()
 private var windowGroupIndices: Set<Int> = emptySet()
 private var currentUsedBytes = 0L
 private var closed = false
 init { require(memoryBudgetBytes >= 0L) }

 /** False means preload was rejected; the previously committed window is unchanged. */
 @Synchronized
 fun setCenterGroupIndex(groups: List<FrameGroupDef>, centerIdx: Int): Boolean {
  check(!closed)
  if (groups.isEmpty()) {
   windowGroupIndices = emptySet()
   entries.values.forEach { it.inWindow = false }
   evictOutside(emptySet())
   return true
  }
  require(centerIdx in groups.indices)
  val first = (centerIdx - 2).coerceAtLeast(0)
  val last = (centerIdx + 2).coerceAtMost(groups.lastIndex)
  val targetGroups = (first..last).toSet()
  val targetKeys = LinkedHashSet<String>()
  targetGroups.forEach { idx ->
   val g = groups[idx]
   for (n in g.startFrame until g.startFrame + g.totalFrame) targetKeys += session.makeFrameKey(g.wilKey, n)
  }

  // Count every currently resident frame during staging. Frames outside the next window
  // cannot be evicted until commit, otherwise a rejected preload could not restore the old
  // window. Excluding them here would let the decoder allocate above the physical cache cap.
  val residentBytes = entries.values.fold(0L) { total, entry -> checkedAdd(total, entry.bytes) }
  if (residentBytes > memoryBudgetBytes) {
   Log.w(TAG, "preload rejected; resident frames already exceed budget")
   return false
  }
  val availableBytes = memoryBudgetBytes - residentBytes
  val candidates = LinkedHashMap<String, SpriteFrame>()
  var candidateBytes = 0L
  try {
   for (key in targetKeys) {
    if (entries.containsKey(key)) continue
    val split = key.lastIndexOf(':')
    val remainingBytes = availableBytes - candidateBytes
    if (remainingBytes == 0L) {
     candidates.values.forEach(::safeRelease)
     Log.w(TAG, "preload rejected; no budget remains for required frames")
     return false
    }
    val decoded = session.decodeFrame(key.substring(0, split), key.substring(split + 1).toInt(), remainingBytes)
    val frame = when (decoded) {
     is FrameDecodeResult.Ready -> decoded.frame
     FrameDecodeResult.Missing -> {
      candidates.values.forEach(::safeRelease)
      Log.w(TAG, "preload rejected; a required animation frame is missing")
      return false
     }
     FrameDecodeResult.OverBudget -> {
      candidates.values.forEach(::safeRelease)
      Log.w(TAG, "preload rejected; decoder reported frame exceeds remaining budget")
      return false
     }
    }
    val frameBytes = frame.byteSize()
    if (frameBytes > availableBytes - candidateBytes) {
     safeRelease(frame)
     candidates.values.forEach(::safeRelease)
     Log.w(TAG, "preload rejected before exceeding memory budget; old window preserved")
     return false
    }
    candidateBytes = checkedAdd(candidateBytes, frameBytes)
    candidates[key] = frame
   }
  } catch (t: Throwable) {
   candidates.values.forEach(::safeRelease)
   throw t
  }
  entries.forEach { (key, entry) -> entry.inWindow = key in targetKeys }
  candidates.forEach { (key, frame) -> entries[key] = Entry(frame, frame.byteSize(), true) }
  windowGroupIndices = targetGroups
  evictOutside(targetKeys)
  currentUsedBytes = entries.values.sumOf { it.bytes }
  return true
 }

 @Synchronized fun acquireFrame(wilKey: String, frameIndex: Int): SpriteFrame? {
  check(!closed)
  return entries[session.makeFrameKey(wilKey, frameIndex)]?.frame?.also { it.retain() }
 }
 @Synchronized fun releaseFrame(wilKey: String, frameIndex: Int) {
  val key = session.makeFrameKey(wilKey, frameIndex)
  val entry = entries[key] ?: return
  // Ignore an unmatched release rather than allowing a caller bug to underflow the
  // shared frame reference count or prematurely invalidate another renderer's lease.
  if (entry.frame.refCount == 0) {
   Log.w(TAG, "ignored release without a matching acquire: $key")
   return
  }
  entry.frame.release()
  if (!entry.inWindow && entry.frame.refCount == 0) {
   entries.remove(key); safeRelease(entry.frame); currentUsedBytes -= entry.bytes
  }
 }
 @Synchronized fun getUsedBytes(): Long = currentUsedBytes
 fun getBudget(): Long = memoryBudgetBytes
 @Synchronized fun cachedGroupIndices(): Set<Int> = windowGroupIndices.toSet()
 @Synchronized fun cachedFrameKeys(): Set<String> = entries.keys.toSet()

 @Synchronized fun clearAll() {
  if (closed) return
  windowGroupIndices = emptySet()
  entries.values.forEach { it.inWindow = false }
  evictOutside(emptySet())
  currentUsedBytes = entries.values.sumOf { it.bytes }
 }
 @Synchronized override fun close() {
  if (closed) return
  clearAll()
  closed = true
 }
 private fun evictOutside(target: Set<String>) {
  val obsolete = entries.entries.filter { it.key !in target && it.value.frame.refCount == 0 }
  obsolete.forEach { (key, entry) -> entries.remove(key); safeRelease(entry.frame) }
  currentUsedBytes = entries.values.sumOf { it.bytes }
 }
 private fun checkedAdd(a: Long, b: Long): Long {
  if (b > Long.MAX_VALUE - a) throw ArithmeticException("cache weight overflow")
  return a + b
 }
 private fun safeRelease(frame: SpriteFrame) {
  try { session.releaseFrame(frame) } catch (e: RuntimeException) { Log.e(TAG, "release failed", e) }
 }
 companion object {
  private const val TAG = "AnimGroupCache"
  const val DEFAULT_MEMORY_BUDGET_BYTES = 32L * 1024L * 1024L
 }
}

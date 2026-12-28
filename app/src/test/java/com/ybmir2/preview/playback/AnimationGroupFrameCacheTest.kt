package com.ybmir2.preview.playback
import com.ybmir2.preview.resource.FrameDecodeResult
import com.ybmir2.preview.resource.FrameGroupDef
import com.ybmir2.preview.resource.SpriteFrame
import com.ybmir2.preview.resource.SpriteSession
import org.junit.Assert.*
import org.junit.Test
class AnimationGroupFrameCacheTest {
 private class FakeSession : SpriteSession() {
  val released = mutableListOf<SpriteFrame>()
  val decodeLimits = mutableListOf<Long>()
  var missingWilKey: String? = null
  override fun decodeFrame(wilKey: String, frameIndex: Int, maxBytes: Long): FrameDecodeResult {
   decodeLimits += maxBytes
   if (wilKey == missingWilKey) return FrameDecodeResult.Missing
   return if (16L <= maxBytes) FrameDecodeResult.Ready(SpriteFrame(2, 2, ByteArray(16)))
   else FrameDecodeResult.OverBudget
  }
  override fun releaseFrame(frame: SpriteFrame) { released += frame }
 }
 private fun groups(n: Int, frameCount: (Int) -> Int = { 1 }) =
  (0 until n).map { FrameGroupDef(it, "g$it", "wil$it", 0, frameCount(it), 100, 0) }

 @Test(expected = IllegalArgumentException::class)
 fun frameGroupRejectsOverflowingFrameRange() {
  FrameGroupDef(0, "bad", "bad.wil", Int.MAX_VALUE - 1, 4, 100, 0)
 }
 @Test fun refCountAcquireRelease() {
  val frame = SpriteFrame(4, 4, ByteArray(64))
  assertEquals(0, frame.refCount); frame.retain(); assertEquals(1, frame.refCount)
  frame.release(); assertEquals(0, frame.refCount)
 }
 @Test(expected = IllegalArgumentException::class)
 fun spriteFrameRejectsMismatchedPixelBuffer() {
  SpriteFrame(4, 4, ByteArray(16))
 }
 @Test(expected = IllegalArgumentException::class)
 fun spriteFrameRejectsOverflowingDimensions() {
  SpriteFrame(Int.MAX_VALUE, Int.MAX_VALUE, ByteArray(0))
 }
 @Test fun defaultBudgetIs32MiB() {
  val cache = AnimationGroupFrameCache(FakeSession())
  assertEquals(32L * 1024L * 1024L, cache.getBudget()); cache.close()
 }
 @Test fun fiveGroupWindow() {
  val cache = AnimationGroupFrameCache(FakeSession())
  assertTrue(cache.setCenterGroupIndex(groups(8), 3))
  assertEquals(setOf(1, 2, 3, 4, 5), cache.cachedGroupIndices()); cache.close()
 }
 @Test fun budgetRejectionPreservesPreviousWindow() {
  val session = FakeSession(); val cache = AnimationGroupFrameCache(session, 64L)
  val defs = groups(8) { if (it == 3) 1 else 0 }
  assertTrue(cache.setCenterGroupIndex(defs, 1)) // groups 0..3: one decoded frame = 16 bytes
  val oldKeys = cache.cachedFrameKeys()
  assertFalse(cache.setCenterGroupIndex(groups(8), 5)) // five decoded frames exceed budget
  assertEquals(oldKeys, cache.cachedFrameKeys())
  assertEquals(setOf(0, 1, 2, 3), cache.cachedGroupIndices())
  assertEquals(16L, cache.getUsedBytes())
  assertEquals(3, session.released.size)
  cache.close()
 }
 @Test fun missingRequiredFrameRejectsAndPreservesCommittedWindow() {
  val session = FakeSession()
  val cache = AnimationGroupFrameCache(session, 1024L)
  val defs = groups(8)
  assertTrue(cache.setCenterGroupIndex(defs, 1))
  val oldKeys = cache.cachedFrameKeys()
  val oldGroups = cache.cachedGroupIndices()
  val oldBytes = cache.getUsedBytes()
  session.missingWilKey = "wil5"
  assertFalse(cache.setCenterGroupIndex(defs, 6))
  assertEquals(oldKeys, cache.cachedFrameKeys())
  assertEquals(oldGroups, cache.cachedGroupIndices())
  assertEquals(oldBytes, cache.getUsedBytes())
  // The successfully decoded candidate frames are rolled back on the missing frame.
  assertEquals(1, session.released.size)
  cache.close()
 }
 @Test fun decoderReceivesRemainingBudgetBeforeAllocating() {
  val session = FakeSession()
  val cache = AnimationGroupFrameCache(session, 32L)
  assertTrue(cache.setCenterGroupIndex(groups(2), 0))
  assertEquals(32L, cache.getUsedBytes())
  assertEquals(listOf(32L, 16L), session.decodeLimits)
  cache.close()
 }
 @Test fun stagingCountsOldFramesUntilTransactionalCommit() {
  val session = FakeSession()
  val cache = AnimationGroupFrameCache(session, 16L)
  val defs = groups(8) { if (it == 0 || it == 5) 1 else 0 }
  assertTrue(cache.setCenterGroupIndex(defs, 0))
  val oldKeys = cache.cachedFrameKeys()
  // The old frame is still resident while the new window is staged. Reject rather than
  // transiently allocating a second 16-byte frame above the 16-byte hard limit.
  assertFalse(cache.setCenterGroupIndex(defs, 5))
  assertEquals(oldKeys, cache.cachedFrameKeys())
  assertEquals(setOf(0, 1, 2), cache.cachedGroupIndices())
  assertEquals(16L, cache.getUsedBytes())
  assertEquals(listOf(16L), session.decodeLimits)
  cache.close()
 }
 @Test fun activeFrameIsPinnedAfterLeavingWindow() {
  val session = FakeSession(); val cache = AnimationGroupFrameCache(session, 1024L)
  val defs = groups(8); assertTrue(cache.setCenterGroupIndex(defs, 1))
  val held = cache.acquireFrame("wil0", 0)!!
  assertTrue(cache.setCenterGroupIndex(defs, 6))
  assertTrue(cache.cachedFrameKeys().contains("wil0:0"))
  assertEquals(1, held.refCount)
  cache.releaseFrame("wil0", 0)
  assertFalse(cache.cachedFrameKeys().contains("wil0:0"))
  assertEquals(0, held.refCount); cache.close()
 }
 @Test fun clearPreservesActiveLeaseUntilRelease() {
  val cache = AnimationGroupFrameCache(FakeSession())
  cache.setCenterGroupIndex(groups(2), 0)
  val held = cache.acquireFrame("wil0", 0)!!
  cache.clearAll(); assertEquals(1, held.refCount)
  assertEquals(16L, cache.getUsedBytes())
  cache.releaseFrame("wil0", 0); assertEquals(0L, cache.getUsedBytes()); cache.close()
 }
}

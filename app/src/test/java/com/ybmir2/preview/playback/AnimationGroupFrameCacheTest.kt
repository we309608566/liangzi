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
  var decodeCalls = 0
  var missingWilKey: String? = null
  override fun decodeFrame(wilKey: String, frameIndex: Int, maxBytes: Long): FrameDecodeResult {
   decodeCalls++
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
 @Test fun repeatedSameWindowDoesNotDecodeOrLeakReferences() {
  val session = FakeSession()
  val cache = AnimationGroupFrameCache(session)
  val defs = groups(4)
  assertTrue(cache.setCenterGroupIndex(defs, 1))
  val callsAfterFirstLoad = session.decodeCalls
  val bytesAfterFirstLoad = cache.getUsedBytes()
  assertTrue(cache.setCenterGroupIndex(defs, 1))
  assertEquals(callsAfterFirstLoad, session.decodeCalls)
  assertEquals(bytesAfterFirstLoad, cache.getUsedBytes())
  assertTrue(cache.cachedFrameKeys().containsAll((0..3).map { "wil$it:0" }))
  cache.close()
  assertEquals(4, session.released.size)
 }
 @Test fun unmatchedReleaseDoesNotUnderflowOrEvictWindowFrame() {
  val session = FakeSession()
  val cache = AnimationGroupFrameCache(session)
  assertTrue(cache.setCenterGroupIndex(groups(2), 0))
  val frame = cache.acquireFrame("wil0", 0)!!
  cache.releaseFrame("wil0", 0)
  assertEquals(0, frame.refCount)
  cache.releaseFrame("wil0", 0) // unmatched duplicate release is ignored
  assertEquals(0, frame.refCount)
  assertTrue(cache.cachedFrameKeys().contains("wil0:0"))
  assertEquals(32L, cache.getUsedBytes())
  cache.close()
  assertEquals(2, session.released.size)
 }
 @Test fun budgetRejectionPreservesPreviousWindow() {
  val session = FakeSession(); val cache = AnimationGroupFrameCache(session, 64L)
  val defs = groups(8) { if (it == 3) 1 else 0 }
  assertTrue(cache.setCenterGroupIndex(defs, 1))
  val oldKeys = cache.cachedFrameKeys()
  assertFalse(cache.setCenterGroupIndex(groups(8), 5))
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

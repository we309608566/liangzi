package com.ybmir2.preview.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class DelphiProjectileRuntimeTest {
    private fun ground(
        start: DelphiProjectilePoint = DelphiProjectilePoint(0, 0),
        target: DelphiProjectilePoint = DelphiProjectilePoint(100, 0),
        initialFrames: Int = 3,
        explosionFrames: Int = 2
    ) = DelphiProjectileRuntime(
        start = start,
        target = target,
        initialFrameBase = 1160,
        initialLibraryKey = "Magic",
        initialFrameCount = initialFrames,
        explosionFrameBase = 1320,
        explosionFrameCount = explosionFrames,
        frameTimeMs = 50,
        targetMode = DelphiMagicTargetMode.GROUND_MAP_EFFECT,
        initialDirection16 = 0
    )

    @Test
    fun fixedGroundProjectileUsesDelphi900PixelPerSecondVector() {
        val runtime = ground(target = DelphiProjectilePoint(900, 0))
        assertEquals(0, runtime.tick(1_000L).x)
        val halfway = runtime.tick(1_900L)
        assertEquals(500, halfway.x)
        assertEquals(DelphiProjectilePhase.FLYING, halfway.phase)
        assertEquals(1161, halfway.spriteIndex)
    }

    @Test
    fun groundProjectileSwitchesToExplosionWhenWithinFifteenPixels() {
        val runtime = ground()
        runtime.tick(1_000L)
        val impact = runtime.tick(1_200L)
        assertEquals(DelphiProjectilePhase.EXPLODING, impact.phase)
        assertEquals(1320, impact.spriteIndex)
        assertEquals(111, impact.x)
    }

    @Test
    fun groundProjectileAlsoDetectsPassingTheTarget() {
        val runtime = ground(target = DelphiProjectilePoint(100, 0))
        runtime.tick(1_000L)
        runtime.tick(1_400L)
        assertEquals(DelphiProjectilePhase.EXPLODING, runtime.tick(1_800L).phase)
    }

    @Test
    fun trackedProjectileMovesIncrementallyAndFollowsUpdatedTarget() {
        val runtime = DelphiProjectileRuntime(
            start = DelphiProjectilePoint(0, 0),
            target = DelphiProjectilePoint(100, 0),
            initialFrameBase = 1160,
            initialLibraryKey = "Magic",
            initialFrameCount = 3,
            explosionFrameBase = 1360,
            explosionFrameCount = 10,
            frameTimeMs = 50,
            targetMode = DelphiMagicTargetMode.TRACK_ACTOR,
            initialDirection16 = 0
        )
        runtime.tick(0L, DelphiProjectilePoint(100, 0))
        val first = runtime.tick(50L, DelphiProjectilePoint(120, 0), directionToTarget16 = 0)
        assertEquals(36, first.x)
        assertEquals(DelphiProjectilePhase.FLYING, first.phase)
        val second = runtime.tick(100L, DelphiProjectilePoint(120, 0), directionToTarget16 = 0)
        assertEquals(DelphiProjectilePhase.FLYING, second.phase)
        val impact = runtime.tick(150L, DelphiProjectilePoint(120, 0), directionToTarget16 = 0)
        assertEquals(DelphiProjectilePhase.EXPLODING, impact.phase)
        assertEquals(120, impact.x)
        assertEquals(1360, impact.spriteIndex)
    }

    @Test
    fun directionWrapFromZeroToFifteenIsNotTreatedAsPassing() {
        val runtime = DelphiProjectileRuntime(
            start = DelphiProjectilePoint(0, 0),
            target = DelphiProjectilePoint(500, 0),
            initialFrameBase = 1160,
            initialLibraryKey = "Magic",
            initialFrameCount = 3,
            explosionFrameBase = 1360,
            explosionFrameCount = 10,
            targetMode = DelphiMagicTargetMode.TRACK_ACTOR,
            initialDirection16 = 0
        )
        runtime.tick(0L, DelphiProjectilePoint(500, 0))
        val snapshot = runtime.tick(100L, DelphiProjectilePoint(500, 0), directionToTarget16 = 15)
        assertEquals(DelphiProjectilePhase.FLYING, snapshot.phase)
        assertEquals(15, snapshot.direction16)
    }

    @Test
    fun explosionHoldsItsLastFrameThenFinishes() {
        val runtime = ground(explosionFrames = 2)
        runtime.tick(1_000L)
        val impact = runtime.tick(1_200L)
        assertEquals(DelphiProjectilePhase.EXPLODING, impact.phase)
        val lastFrame = runtime.tick(1_251L)
        assertEquals(1, lastFrame.frame)
        assertEquals(1321, lastFrame.spriteIndex)
        val finished = runtime.tick(1_302L)
        assertEquals(DelphiProjectilePhase.FINISHED, finished.phase)
        assertEquals(1321, finished.spriteIndex)
    }

    @Test
    fun dispatchFactorySwitchesGroundExplosionToMagic2WhenSpecified() {
        val dispatch = DelphiMagicDispatchTable.resolve(9, 46)!!
        val runtime = DelphiProjectileRuntime.fromDispatch(
            dispatch,
            start = DelphiProjectilePoint(0, 0),
            target = DelphiProjectilePoint(100, 0),
            initialDirection16 = 0
        )!!
        assertEquals("Magic", runtime.tick(1_000L).libraryKey)
        val impact = runtime.tick(1_200L)
        assertEquals(DelphiProjectilePhase.EXPLODING, impact.phase)
        assertEquals("Magic2", impact.libraryKey)
        assertEquals(950, impact.spriteIndex)
    }

    @Test
    fun dispatchFactoryRejectsRowsWithoutCompleteProjectileFrameMetadata() {
        val incomplete = DelphiMagicDispatchTable.resolve(9, 20)!!
        assertEquals(
            null,
            DelphiProjectileRuntime.fromDispatch(
                incomplete,
                DelphiProjectilePoint(0, 0),
                DelphiProjectilePoint(100, 0),
                initialDirection16 = 0
            )
        )
    }

    @Test
    fun frameClockUsesStrictlyGreaterThanDelphiInterval() {
        val runtime = ground(target = DelphiProjectilePoint(900, 0))
        runtime.tick(0L)
        assertEquals(0, runtime.tick(50L).frame)
        assertEquals(1, runtime.tick(51L).frame)
    }
}

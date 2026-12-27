package com.ybmir2.preview.logic

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.rint

/**
 * Deterministic movement/phase model for the Delphi TMagicEff projectile path
 * used by TExploBujaukEffect and TBujaukGroundEffect.
 *
 * Coordinates are screen-space pixels supplied by the caller. Actor tracking
 * requires the caller to provide the actor's current screen position per tick.
 * Sprite drawing, sound, collision with map geometry and actor ownership remain
 * outside this pure runtime.
 */
enum class DelphiProjectilePhase {
    FLYING,
    EXPLODING,
    FINISHED
}

data class DelphiProjectilePoint(val x: Int, val y: Int)

data class DelphiProjectileSnapshot(
    val phase: DelphiProjectilePhase,
    val x: Int,
    val y: Int,
    val frame: Int,
    val spriteIndex: Int,
    val libraryKey: String,
    val direction16: Int
)

class DelphiProjectileRuntime(
    start: DelphiProjectilePoint,
    target: DelphiProjectilePoint,
    private val initialFrameBase: Int,
    private val initialLibraryKey: String,
    private val initialFrameCount: Int,
    private val explosionFrameBase: Int,
    private val explosionLibraryKey: String = initialLibraryKey,
    private val explosionFrameCount: Int,
    private val frameTimeMs: Int = 50,
    private val targetMode: DelphiMagicTargetMode,
    initialDirection16: Int
) {
    private var startTimeMs: Long? = null
    private var lastMotionTimeMs: Long? = null
    private var lastFrameTimeMs: Long? = null
    private var x = start.x.toDouble()
    private var y = start.y.toDouble()
    private var targetX = target.x
    private var targetY = target.y
    private var firedisX: Int
    private var firedisY: Int
    private var previousDistanceX = 99_999
    private var previousDistanceY = 99_999
    private var oldDirection16 = initialDirection16 and 15
    private var frame = 0

    var phase: DelphiProjectilePhase = DelphiProjectilePhase.FLYING
        private set

    init {
        require(initialFrameCount > 0)
        require(explosionFrameCount > 0)
        require(frameTimeMs > 0)
        require(targetMode == DelphiMagicTargetMode.TRACK_ACTOR ||
            targetMode == DelphiMagicTargetMode.GROUND_MAP_EFFECT)
        val deltaX = target.x - start.x
        val deltaY = target.y - start.y
        val divisor = max(abs(deltaX), abs(deltaY)).coerceAtLeast(1)
        firedisX = delphiRound(deltaX * (500.0 / divisor))
        firedisY = delphiRound(deltaY * (500.0 / divisor))
    }

    fun tick(
        nowMs: Long,
        trackedTarget: DelphiProjectilePoint? = null,
        directionToTarget16: Int? = null
    ): DelphiProjectileSnapshot {
        if (phase == DelphiProjectilePhase.FINISHED) return snapshot()
        if (startTimeMs == null) {
            startTimeMs = nowMs
            lastMotionTimeMs = nowMs
            lastFrameTimeMs = nowMs
            return snapshot()
        }

        advanceFrameClock(nowMs)
        if (phase == DelphiProjectilePhase.FINISHED) return snapshot()

        if (phase == DelphiProjectilePhase.FLYING) {
            when (targetMode) {
                DelphiMagicTargetMode.TRACK_ACTOR -> {
                    val target = trackedTarget ?: return snapshot()
                    targetX = target.x
                    targetY = target.y
                    val elapsed = (nowMs - (lastMotionTimeMs ?: nowMs)).coerceAtLeast(0L)
                    lastMotionTimeMs = nowMs
                    updateTrackedVelocity()
                    x += (firedisX / 700.0) * elapsed
                    y += (firedisY / 700.0) * elapsed
                    val dx = abs(targetX - x.toInt())
                    val dy = abs(targetY - y.toInt())
                    val direction = (directionToTarget16 ?: oldDirection16) and 15
                    val passedDirection = crossedDirection(oldDirection16, direction)
                    if ((dx <= 15 && dy <= 15) ||
                        (dx >= previousDistanceX && dy >= previousDistanceY) ||
                        passedDirection
                    ) {
                        beginExplosion()
                        x = targetX.toDouble()
                        y = targetY.toDouble()
                    } else {
                        previousDistanceX = dx
                        previousDistanceY = dy
                    }
                    oldDirection16 = direction
                }
                DelphiMagicTargetMode.GROUND_MAP_EFFECT -> {
                    val elapsed = (nowMs - (startTimeMs ?: nowMs)).coerceAtLeast(0L)
                    x = (initialX + (initialVelocityX / 900.0) * elapsed)
                    y = (initialY + (initialVelocityY / 900.0) * elapsed)
                    val dx = abs(targetX - x.toInt())
                    val dy = abs(targetY - y.toInt())
                    if ((dx <= 15 && dy <= 15) ||
                        (dx >= previousDistanceX && dy >= previousDistanceY)
                    ) beginExplosion()
                    else {
                        previousDistanceX = dx
                        previousDistanceY = dy
                    }
                }
                else -> Unit
            }
        }
        return snapshot()
    }

    private val initialX = x
    private val initialY = y
    private val initialVelocityX = firedisX
    private val initialVelocityY = firedisY

    companion object {
        /** Build only when the dispatch row contains every required source-backed phase field. */
        fun fromDispatch(
            dispatch: DelphiMagicDispatch,
            start: DelphiProjectilePoint,
            target: DelphiProjectilePoint,
            initialDirection16: Int
        ): DelphiProjectileRuntime? {
            if (dispatch.runtimeKind != DelphiMagicRuntimeKind.EXPLO_BUJAUK &&
                dispatch.runtimeKind != DelphiMagicRuntimeKind.BUJAUK_GROUND
            ) return null
            val initialBase = dispatch.initialFrameBase ?: return null
            val initialLibrary = dispatch.libraryKey ?: return null
            val initialCount = dispatch.initialFrameCount ?: return null
            val explosionBase = dispatch.explosionFrameBase ?: return null
            val explosionCount = dispatch.explosionFrameCount ?: return null
            val frameTime = dispatch.frameTimeMs ?: return null
            if (dispatch.targetMode != DelphiMagicTargetMode.TRACK_ACTOR &&
                dispatch.targetMode != DelphiMagicTargetMode.GROUND_MAP_EFFECT
            ) return null
            return DelphiProjectileRuntime(
                start = start,
                target = target,
                initialFrameBase = initialBase,
                initialLibraryKey = initialLibrary,
                initialFrameCount = initialCount,
                explosionFrameBase = explosionBase,
                explosionLibraryKey = dispatch.explosionLibraryKey ?: initialLibrary,
                explosionFrameCount = explosionCount,
                frameTimeMs = frameTime,
                targetMode = dispatch.targetMode,
                initialDirection16 = initialDirection16
            )
        }
    }

    private fun updateTrackedVelocity() {
        val dx = targetX - x.toInt()
        val dy = targetY - y.toInt()
        val divisor = max(abs(dx), abs(dy)).coerceAtLeast(1)
        val nextX = delphiRound(dx * (500.0 / divisor))
        val nextY = delphiRound(dy * (500.0 / divisor))
        firedisX = approachByTenth(firedisX, nextX)
        firedisY = approachByTenth(firedisY, nextY)
    }

    private fun advanceFrameClock(nowMs: Long) {
        val previous = lastFrameTimeMs ?: nowMs
        if (nowMs - previous <= frameTimeMs) return
        lastFrameTimeMs = nowMs
        val count = if (phase == DelphiProjectilePhase.FLYING) initialFrameCount else explosionFrameCount
        if (phase == DelphiProjectilePhase.FLYING) {
            frame = (frame + 1) % count
        } else {
            if (frame + 1 >= count) {
                frame = count - 1
                phase = DelphiProjectilePhase.FINISHED
            } else {
                frame++
            }
        }
    }

    private fun beginExplosion() {
        if (phase != DelphiProjectilePhase.FLYING) return
        phase = DelphiProjectilePhase.EXPLODING
        frame = 0
    }

    private fun crossedDirection(oldDirection: Int, newDirection: Int): Boolean {
        if (abs(oldDirection - newDirection) < 2) return false
        return !((oldDirection == 0 && newDirection == 15) ||
            (oldDirection == 15 && newDirection == 0))
    }

    private fun snapshot(): DelphiProjectileSnapshot {
        val flying = phase == DelphiProjectilePhase.FLYING
        val base = if (flying) initialFrameBase else explosionFrameBase
        val library = if (flying) initialLibraryKey else explosionLibraryKey
        return DelphiProjectileSnapshot(
            phase = phase,
            x = delphiRound(x),
            y = delphiRound(y),
            frame = frame,
            spriteIndex = base + frame,
            libraryKey = library,
            direction16 = oldDirection16
        )
    }

    private fun approachByTenth(current: Int, target: Int): Int {
        return when {
            current < target -> current + max(1, (target - current) / 10)
            current > target -> current - max(1, (current - target) / 10)
            else -> current
        }
    }

    private fun delphiRound(value: Double): Int = rint(value).toInt()
}

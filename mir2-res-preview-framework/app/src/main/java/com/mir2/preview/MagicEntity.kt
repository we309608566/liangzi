package com.mir2.preview

data class FixedMagicEffectSpec(
    val library: MagicLibrary,
    val frameStart: Int,
    val frameCount: Int,
    val frameTimeMs: Long,
    val alphaBlend: Boolean,
    val source: ActionSource,
    /** Original actor/effect draw offset relative to the actor tile origin. */
    val drawOffsetX: Int = 0,
    val drawOffsetY: Int = 0
)

data class MagicEntity(
    val spec: FixedMagicEffectSpec,
    val mapX: Int,
    val mapY: Int,
    val startTimeMs: Long
) {
    private var currentFrameOffset = 0
    private var lastFrameAtMs = startTimeMs

    /** One-shot frame index from the original stateful GetTickCount clock. */
    @Synchronized
    fun frameIndexAt(nowMs: Long, speedScale: Float = 1f): Int? {
        if (nowMs < startTimeMs || spec.frameTimeMs <= 0L || spec.frameCount <= 0 ||
            !speedScale.isFinite() || speedScale <= 0f) return null
        val effectiveFrameTimeMs = maxOf(1L, (spec.frameTimeMs / speedScale).toLong())
        if (OriginalFrameClock.isFrameDue(nowMs, lastFrameAtMs, effectiveFrameTimeMs)) {
            // TNormalDrawEffect.Run advances one frame and resets steptime to now.
            lastFrameAtMs = nowMs
            currentFrameOffset++
        }
        if (currentFrameOffset >= spec.frameCount) return null
        return spec.frameStart + currentFrameOffset
    }

    @Synchronized
    fun resetClock(nowMs: Long) {
        lastFrameAtMs = nowMs
    }
}

/**
 * Fixed-position TNormalDrawEffect call sites from the second-priority original
 * lzxsz/MIR2 source: ClMain.pas:6696-6710 and AxeMon.pas:1824-1828,
 * pinned commit 98711dad31567d9a7e272956f6c5a2487000848.
 * No flight, movement, collision, target tracking, or server-provided frame data.
 */
object FixedMagicEffectResolver {
    fun resolveClMainType(type: Int): FixedMagicEffectSpec? {
        val source = ActionSource.ORIGINAL_CLIENT_SOURCE
        return when (type) {
            0, 1 -> FixedMagicEffectSpec(MagicLibrary.MONSTER14, 410, 6, 120L, false, source, drawOffsetX = -24, drawOffsetY = -16)
            2 -> FixedMagicEffectSpec(MagicLibrary.MAGIC2, 670, 10, 150L, false, source, drawOffsetX = -24, drawOffsetY = -16)
            3 -> FixedMagicEffectSpec(MagicLibrary.MAGIC2, 690, 10, 150L, false, source, drawOffsetX = -24, drawOffsetY = -16)
            else -> null
        }
    }

    /** AxeMon's original fixed-position death effect; timing is supplied by its actor. */
    fun resolveMonsterDeath(frameTimeMs: Long): FixedMagicEffectSpec? {
        if (frameTimeMs <= 0L) return null
        return FixedMagicEffectSpec(
            library = MagicLibrary.MONSTER12,
            frameStart = 1420,
            frameCount = 20,
            frameTimeMs = frameTimeMs,
            alphaBlend = true,
            source = ActionSource.ORIGINAL_CLIENT_SOURCE,
            // TNormalDrawEffect uses the same tile-center anchor in both Draw and DrawBlend branches.
            drawOffsetX = -24,
            drawOffsetY = -16
        )
    }
}

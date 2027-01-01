package com.mir2.preview

data class FixedMagicEffectSpec(
    val library: MagicLibrary,
    val frameStart: Int,
    val frameCount: Int,
    val frameTimeMs: Long,
    val alphaBlend: Boolean,
    val source: ActionSource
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
    fun frameIndexAt(nowMs: Long): Int? {
        if (nowMs < startTimeMs || spec.frameTimeMs <= 0L || spec.frameCount <= 0) return null
        if (OriginalFrameClock.isFrameDue(nowMs, lastFrameAtMs, spec.frameTimeMs)) {
            // TNormalDrawEffect.Run advances one frame and resets steptime to now.
            lastFrameAtMs = nowMs
            currentFrameOffset++
        }
        if (currentFrameOffset >= spec.frameCount) return null
        return spec.frameStart + currentFrameOffset
    }
}

/**
 * Fixed-position TNormalDrawEffect call sites from mir2-applem2 ClMain/AxeMon.pas,
 * commit 357777f8aaa35f3fb519d33e0105e5d6299e0ef1.
 * No flight, movement, collision, target tracking, or server-provided frame data.
 */
object FixedMagicEffectResolver {
    fun resolveClMainType(type: Int): FixedMagicEffectSpec? {
        val source = ActionSource.ANNIVERSARY_CLIENT_SOURCE
        return when (type) {
            1 -> FixedMagicEffectSpec(MagicLibrary.MONSTER14, 410, 6, 120L, false, source)
            2 -> FixedMagicEffectSpec(MagicLibrary.MAGIC2, 670, 10, 150L, false, source)
            3 -> FixedMagicEffectSpec(MagicLibrary.MAGIC2, 690, 10, 150L, false, source)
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
            source = ActionSource.ANNIVERSARY_CLIENT_SOURCE
        )
    }
}

package com.ybmir2.preview.logic

/**
 * Source-derived frame addressing for the two Hum-specific effects implemented
 * directly by THumActor in the pinned Delphi client source.
 *
 * Resource keys deliberately match the Delphi shared-library names; the caller
 * must bind them to the corresponding Data/Magic.wil or Data/Magic2.wil library.
 */
object HumEffectFrameResolver {
    const val WEAPON_BREAK_BASE = 3750
    const val WEAPON_BREAK_FRAME_COUNT = 5
    const val WEAPON_BREAK_FRAME_TIME_MS = 120

    private val hitEffectBases = intArrayOf(800, 1410, 1700, 3480, 3390)

    enum class FrameClock { ACTOR_ACTION, INDEPENDENT }

    data class FrameRef(
        val libraryKey: String,
        val frameIndex: Int,
        val frameClock: FrameClock,
        val frameTimeMs: Int?,
    )

    /**
     * THumActor.Run advances this effect every 120ms and stops after five frames.
     * THumActor.DrawChr addresses Magic.wil at 3750 + dir*10 + currentEffectFrame.
     */
    fun weaponBreak(direction: Int, currentEffectFrame: Int): FrameRef? {
        if (direction !in 0..7 || currentEffectFrame !in 0 until WEAPON_BREAK_FRAME_COUNT) {
            return null
        }
        return FrameRef(
            libraryKey = "WMagicImages",
            frameIndex = WEAPON_BREAK_BASE + direction * 10 + currentEffectFrame,
            frameClock = FrameClock.INDEPENDENT,
            frameTimeMs = WEAPON_BREAK_FRAME_TIME_MS
        )
    }

    /**
     * TActor.DrawChr calls GetEffectBase(number - 1, 1), then adds
     * direction*10 + (currentFrame - actionStartFrame).
     * Active Delphi HitEffectBase has five entries; hit numbers 6 and 7
     * select Magic2 with base index zero in GetEffectBase.
     */
    fun hit(
        hitEffectNumber: Int,
        direction: Int,
        actionFrameOffset: Int
    ): FrameRef? {
        if (hitEffectNumber !in 1..7 || direction !in 0..7 || actionFrameOffset !in 0..9) {
            return null
        }
        val zeroBased = hitEffectNumber - 1
        val usesMagic2 = zeroBased >= hitEffectBases.size
        val base = if (usesMagic2) 0 else hitEffectBases[zeroBased]
        return FrameRef(
            libraryKey = if (usesMagic2) "WMagic2Images" else "WMagicImages",
            frameIndex = base + direction * 10 + actionFrameOffset,
            frameClock = FrameClock.ACTOR_ACTION,
            frameTimeMs = null
        )
    }
}

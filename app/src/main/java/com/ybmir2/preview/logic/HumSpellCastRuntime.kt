package com.ybmir2.preview.logic

/**
 * Event-driven state for Delphi THumActor's attached spell-cast overlay.
 *
 * This runtime deliberately does not create projectile/explosion entities.
 * The caller reports actor effect-frame advances and server magic results;
 * when the source-defined launch gate is reached it returns the server code
 * as an event for a separate PlayScene.NewMagic-style runtime.
 */
class HumSpellCastRuntime {
    data class Snapshot(
        val active: Boolean = false,
        val effectNumber: Int = 0,
        val spellFrameCount: Int = 0,
        val currentEffectFrame: Int = 0,
        val serverMagicCode: Int = 0,
        val launchDispatched: Boolean = false
    )

    data class Event(
        val snapshot: Snapshot,
        /** Non-zero only once, at currentEffectFrame == spellFrameCount - 1. */
        val launchMagicCode: Int? = null
    )

    @Volatile
    private var current = Snapshot()

    @Synchronized
    fun snapshot(): Snapshot = current

    /** Begins an attached cast overlay using the Delphi effect-number frame count. */
    @Synchronized
    fun beginCast(effectNumber: Int): Snapshot {
        val frameCount = HumSpellEffectResolver.spellFrameCount(effectNumber)
        require(effectNumber in 1..90) { "Invalid Delphi spell effect number: $effectNumber" }
        current = Snapshot(
            active = true,
            effectNumber = effectNumber,
            spellFrameCount = frameCount,
            currentEffectFrame = 0,
            serverMagicCode = 0
        )
        return current
    }

    /**
     * Called only when the actor's source-driven cast cursor advances.
     * It never derives advancement from wall-clock/FPS.
     */
    @Synchronized
    fun onEffectFrameAdvanced(): Event {
        if (!current.active) return Event(current)
        val nextFrame = (current.currentEffectFrame + 1).coerceAtMost(current.spellFrameCount - 1)
        current = current.copy(currentEffectFrame = nextFrame)
        return dispatchIfReady()
    }

    /** Supplies the asynchronous server result without conflating it with the overlay sprite. */
    @Synchronized
    fun onServerMagicResult(serverMagicCode: Int): Event {
        if (!current.active || current.launchDispatched || serverMagicCode <= 0) return Event(current)
        current = current.copy(serverMagicCode = serverMagicCode)
        return dispatchIfReady()
    }

    private fun dispatchIfReady(): Event {
        if (!current.active || current.launchDispatched ||
            current.currentEffectFrame != current.spellFrameCount - 1 ||
            current.serverMagicCode <= 0
        ) return Event(current)

        val code = current.serverMagicCode
        current = current.copy(serverMagicCode = 0, launchDispatched = true)
        return Event(current, launchMagicCode = code)
    }

    @Synchronized
    fun finishCast(): Snapshot {
        current = Snapshot()
        return current
    }

    @Synchronized
    fun reset(): Snapshot = finishCast()
}

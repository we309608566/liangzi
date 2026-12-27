package com.ybmir2.preview.logic

/**
 * Preview-owned subset of THumActor's bubble-defence state.
 *
 * The general counter follows the actor's shared 120 ms Run clock even while
 * the shield overlay is switched off. A struck action resets only the struck
 * counter and tick origin, never the general animation counter.
 */
class HumBubbleShieldRuntime {
    data class Snapshot(
        val shieldActive: Boolean = false,
        val currentActionIsStruck: Boolean = false,
        val clock: HumGeneralEffectClock.State = HumGeneralEffectClock.State()
    )

    @Volatile
    private var current = Snapshot()

    @Synchronized
    fun seed(nowMs: Long) {
        current = Snapshot(clock = HumGeneralEffectClock.State(lastTickMs = nowMs))
    }

    @Synchronized
    fun setShieldActive(active: Boolean) {
        current = current.copy(shieldActive = active)
    }

    @Synchronized
    fun beginStruck(nowMs: Long) {
        current = current.copy(
            currentActionIsStruck = true,
            clock = HumGeneralEffectClock.beginStruck(current.clock, nowMs)
        )
    }

    @Synchronized
    fun finishStruck() {
        current = current.copy(currentActionIsStruck = false)
    }

    @Synchronized
    fun tick(nowMs: Long): Snapshot {
        current = current.copy(clock = HumGeneralEffectClock.tick(current.clock, nowMs))
        return current
    }

    fun snapshot(): Snapshot = current

    val hasActiveShield: Boolean
        get() = snapshot().shieldActive

    fun sceneInput(direction: Int): HumBubbleShieldSceneBuilder.Input {
        val state = snapshot()
        return HumBubbleShieldSceneBuilder.Input(
            direction = direction,
            shieldActive = state.shieldActive,
            currentActionIsStruck = state.currentActionIsStruck,
            currentBubbleStruck = state.clock.bubbleStruck,
            generalAnimationCount = state.clock.generalAnimationCount
        )
    }

    @Synchronized
    fun reset() {
        current = Snapshot()
    }
}

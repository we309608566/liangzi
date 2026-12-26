package com.ybmir2.preview.logic

/**
 * Event-driven Hum effect state.
 *
 * The caller must report the same actor events that Delphi reports: an attack
 * action entering one of the hit-effect branches, its action-frame offset, the
 * action ending, and DoWeaponBreakEffect. This class never infers an effect
 * from a UI label or from the selected WIL index.
 */
class HumActorEffectRuntime {
    data class Snapshot(
        val hitAction: HumActorEffectSceneBuilder.HitAction? = null,
        val actionFrameOffset: Int = 0,
        val weaponBreakClock: HumWeaponBreakClock.State = HumWeaponBreakClock.State()
    )

    @Volatile
    private var current = Snapshot()

    @Synchronized
    fun snapshot(): Snapshot = current

    /** Call when Delphi CalcActorFrame enters a supported hit-effect branch. */
    @Synchronized
    fun beginHitAction(action: HumActorEffectSceneBuilder.HitAction) {
        current = current.copy(hitAction = action, actionFrameOffset = 0)
    }

    /** Supply currentFrame - actionStartFrame from the actor's active action. */
    @Synchronized
    fun updateHitActionFrame(actionFrameOffset: Int) {
        if (current.hitAction == null) return
        current = current.copy(actionFrameOffset = actionFrameOffset.coerceAtLeast(0))
    }

    /** Call when the actor leaves/completes the hit action. */
    @Synchronized
    fun finishHitAction() {
        current = current.copy(hitAction = null, actionFrameOffset = 0)
    }

    /** Mirrors the explicit DoWeaponBreakEffect event. */
    @Synchronized
    fun triggerWeaponBreak() {
        current = current.copy(
            weaponBreakClock = HumWeaponBreakClock.start(current.weaponBreakClock)
        )
    }

    /** Call with monotonic milliseconds from the render/update loop. */
    @Synchronized
    fun tick(nowMs: Long) {
        current = current.copy(
            weaponBreakClock = HumWeaponBreakClock.tick(current.weaponBreakClock, nowMs)
        )
    }

    val hasActiveEffect: Boolean
        get() {
            val state = snapshot()
            return state.hitAction != null || state.weaponBreakClock.active
        }

    @Synchronized
    fun reset() {
        current = Snapshot()
    }

    fun sceneInput(direction: Int): HumActorEffectSceneBuilder.Input {
        val state = snapshot()
        return HumActorEffectSceneBuilder.Input(
            direction = direction,
            hitAction = state.hitAction,
            actionFrameOffset = state.actionFrameOffset,
            weaponBreakFrame = HumWeaponBreakClock.visibleFrame(state.weaponBreakClock)
        )
    }
}

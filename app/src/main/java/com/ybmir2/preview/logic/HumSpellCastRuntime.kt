package com.ybmir2.preview.logic

/**
 * Event-driven state for Delphi THumActor's attached spell-cast overlay.
 *
 * The manual diagnostic API is kept for the preview controls. The source-clock
 * API (onActorTick / onServerMagicResult(code, nowMs)) models Run's frame gate,
 * server wait point, and role-specific timeout without creating Magic entities.
 */
class HumSpellCastRuntime {
    data class Snapshot(
        val active: Boolean = false,
        val effectNumber: Int = 0,
        val spellFrameCount: Int = 0,
        val currentEffectFrame: Int = 0,
        val serverMagicCode: Int = 0,
        val launchDispatched: Boolean = false,
        val currentActorFrame: Int = 0,
        val actorEndFrame: Int = Int.MAX_VALUE,
        val frameIntervalMs: Long = 200L,
        val lastActorFrameTickMs: Long = 0L,
        val waitMagicRequestMs: Long = 0L,
        val isMainSelf: Boolean = true,
        val timedOut: Boolean = false
    )

    data class Event(
        val snapshot: Snapshot,
        val launchMagicCode: Int? = null,
        val actorFrameAdvanced: Boolean = false,
        val timedOut: Boolean = false,
        val actorActionEnded: Boolean = false
    )

    @Volatile
    private var current = Snapshot()

    @Synchronized
    fun snapshot(): Snapshot = current

    /** Begins a manual preview cast, preserving the original diagnostic API. */
    @Synchronized
    fun beginCast(effectNumber: Int): Snapshot {
        beginCast(effectNumber, 0, Int.MAX_VALUE, 200L, 0L, true)
        current = current.copy(serverMagicCode = 0)
        return current
    }

    /**
     * Begins a source-clock cast. The timeout clock starts at the supplied
     * actor-start timestamp, matching Delphi's m_dwWaitMagicRequest.
     */
    @Synchronized
    fun beginCast(
        effectNumber: Int,
        actorStartFrame: Int,
        actorEndFrame: Int,
        frameIntervalMs: Long,
        nowMs: Long,
        isMainSelf: Boolean
    ): Snapshot {
        require(effectNumber in 1..90) { "Invalid Delphi spell effect number: $effectNumber" }
        require(actorStartFrame <= actorEndFrame) { "Actor start frame must not exceed end frame" }
        require(frameIntervalMs > 0L) { "Frame interval must be positive" }
        current = Snapshot(
            active = true,
            effectNumber = effectNumber,
            spellFrameCount = HumSpellEffectResolver.spellFrameCount(effectNumber),
            currentEffectFrame = 0,
            serverMagicCode = -1,
            currentActorFrame = actorStartFrame,
            actorEndFrame = actorEndFrame,
            frameIntervalMs = frameIntervalMs,
            lastActorFrameTickMs = nowMs,
            waitMagicRequestMs = nowMs,
            isMainSelf = isMainSelf
        )
        return current
    }

    /** Manual diagnostic input; not a substitute for actor-clock progression. */
    @Synchronized
    fun onEffectFrameAdvanced(): Event {
        if (!current.active) return Event(current)
        current = current.copy(
            currentEffectFrame = (current.currentEffectFrame + 1)
                .coerceAtMost(current.spellFrameCount - 1)
        )
        return dispatchIfReady()
    }

    /** Legacy manual diagnostic result input; may dispatch at the launch frame. */
    @Synchronized
    fun onServerMagicResult(serverMagicCode: Int): Event {
        if (!current.active || current.launchDispatched || serverMagicCode <= 0) return Event(current)
        current = current.copy(serverMagicCode = serverMagicCode)
        return dispatchIfReady()
    }

    /**
     * Source-faithful asynchronous result input. Negative codes remain pending
     * because Delphi's wait gate requires ServerMagicCode >= 0.
     */
    @Synchronized
    fun onServerMagicResult(serverMagicCode: Int, nowMs: Long): Event {
        if (!current.active || current.launchDispatched || current.timedOut) return Event(current)
        val timeoutMs = if (current.isMainSelf) 3000L else 2000L
        if (nowMs - current.waitMagicRequestMs > timeoutMs) {
            current = current.copy(serverMagicCode = 0, timedOut = true)
            return Event(current, timedOut = true)
        }
        current = current.copy(serverMagicCode = serverMagicCode)
        return Event(current)
    }

    /**
     * Advances one eligible Delphi actor Run frame. Call on actor clock ticks.
     * Applies strict > timing, remote-actor Round(frameTime / 1.8), the wait
     * gate at spellFrameCount-2, and the 2s/3s MagicTimeOut behavior.
     */
    @Synchronized
    fun onActorTick(nowMs: Long): Event {
        if (!current.active) return Event(current)

        val actorFrameInterval = if (current.isMainSelf) current.frameIntervalMs
            else Math.round(current.frameIntervalMs / 1.8)
        if (nowMs - current.lastActorFrameTickMs <= actorFrameInterval) return Event(current)
        if (current.currentActorFrame >= current.actorEndFrame) {
            current = current.copy(active = false)
            return Event(current, actorActionEnded = true)
        }

        val timeoutMs = if (current.isMainSelf) 3000L else 2000L
        val didTimeout = nowMs - current.waitMagicRequestMs > timeoutMs
        val code = if (didTimeout) 0 else current.serverMagicCode
        val atWaitGate = current.currentEffectFrame == current.spellFrameCount - 2 || didTimeout

        if (atWaitGate && code < 0 && !didTimeout) return Event(current)

        // actorEndFrame is inclusive: advance onto the final action frame,
        // then the guard at the top of this method stops further clock ticks.
        val nextActorFrame = current.currentActorFrame + 1
        current = current.copy(
            currentActorFrame = nextActorFrame,
            currentEffectFrame = (current.currentEffectFrame + 1)
                .coerceAtMost(current.spellFrameCount - 1),
            serverMagicCode = code,
            lastActorFrameTickMs = nowMs,
            timedOut = current.timedOut || didTimeout
        )

        if (current.currentEffectFrame == current.spellFrameCount - 1 &&
            current.serverMagicCode > 0 && !current.launchDispatched
        ) {
            val launchCode = current.serverMagicCode
            current = current.copy(serverMagicCode = 0, launchDispatched = true)
            return Event(current, launchMagicCode = launchCode, actorFrameAdvanced = true, timedOut = didTimeout)
        }
        return Event(current, actorFrameAdvanced = true, timedOut = didTimeout)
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

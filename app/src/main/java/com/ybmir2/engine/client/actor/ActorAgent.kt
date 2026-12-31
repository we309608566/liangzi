package com.ybmir2.engine.client.actor

import com.ybmir2.engine.client.action.ActionDefine
import com.ybmir2.engine.client.action.MirActionResolver
import com.ybmir2.engine.playback.ActionPlayer

class ActorAgent(val uid: Long, val isPlayer: Boolean, var appr: Int,  @Volatile var x: Float = 0f, @Volatile var y: Float = 0f) {
    var dir: Int = 0
        private set
    @Volatile var currentFrame: Int? = null
        private set
    private var player: ActionPlayer? = null
    private var activeAction: ActionDefine = ActionDefine.IDLE

    fun applyAction(action: ActionDefine, newDir: Int) {
        val spec = MirActionResolver.spec(isPlayer, action) ?: return
        val frames = MirActionResolver.resolve(isPlayer, action, newDir) ?: return
        activeAction = action
        dir = newDir
        player?.stop()
        currentFrame = null
        player = ActionPlayer(frames, spec.tickMs, spec.loop) { currentFrame = it }.also { it.play() }
    }

    /** Direction changes select a new local frame sequence for the current action. */
    fun setDirection(newDir: Int) {
        if (newDir != dir) applyAction(activeAction, newDir)
    }

    fun stop() { player?.stop(); player = null }
}

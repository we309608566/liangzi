package com.ybmir2.engine.client.actor

import com.ybmir2.engine.client.action.ActionDefine
import com.ybmir2.engine.client.action.MirActionResolver
import com.ybmir2.engine.playback.ActionPlayer

class ActorAgent(val uid: Long, val isPlayer: Boolean, var appr: Int, var x: Float = 0f, var y: Float = 0f) {
    var dir: Int = 0
        private set
    var currentFrame: Int? = null
        private set
    private var player: ActionPlayer? = null

    fun applyAction(action: ActionDefine, newDir: Int) {
        val spec = MirActionResolver.spec(isPlayer, action) ?: return
        val frames = MirActionResolver.resolve(isPlayer, action, newDir) ?: return
        dir = newDir
        player?.stop()
        player = ActionPlayer(frames, spec.tickMs, spec.loop) { currentFrame = it }.also { it.play() }
    }

    fun setDirection(newDir: Int) { dir = newDir }
    fun stop() { player?.stop() }
}

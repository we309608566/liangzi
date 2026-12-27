package com.ybmir2.preview.logic

/**
 * One fixed-position Magic animation instance.
 * No movement, target tracking, collision, direction, projectile state or
 * recursive child creation is part of this runtime.
 */
class MagicEntity(
    val def: MagicDef,
    val x: Int,
    val y: Int
) {
    var currentFrame: Int = 0
        private set

    var lastTickMs: Long? = null
        private set

    var finished: Boolean = false
        private set

    fun tick(nowMs: Long) {
        if (finished) return

        val previousTick = lastTickMs
        if (previousTick == null) {
            lastTickMs = nowMs
            return
        }

        if (nowMs - previousTick < def.frameTimeMs) return

        // Advance at most one frame per eligible tick; late calls never skip frames.
        lastTickMs = nowMs
        val nextFrame = currentFrame + 1
        if (nextFrame >= def.frameCount) {
            if (def.loop) {
                currentFrame = 0
            } else {
                currentFrame = def.frameCount - 1
                finished = true
            }
        } else {
            currentFrame = nextFrame
        }
    }

    fun getCurrentSpriteIndex(): Int = def.startIndex + currentFrame
}

package com.ybmir2.preview.logic

/**
 * One fixed-position Magic animation instance.
 *
 * This runtime intentionally has no movement, target tracking, collision,
 * direction calculation, projectile state, or recursive child creation.
 */
class MagicEntity(
    val def: MagicDef
) {
    var currentFrame: Int = 0
        private set

    var lastTickMs: Long = 0L
        private set

    var finished: Boolean = false
        private set

    fun tick(nowMs: Long) {
        if (finished) return

        if (lastTickMs == 0L) {
            lastTickMs = nowMs
            return
        }

        val delta = nowMs - lastTickMs
        if (delta < def.frameTimeMs) return

        // Match the requested one-frame-per-eligible-tick progression.
        // Do not silently skip frames when the caller arrives late.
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

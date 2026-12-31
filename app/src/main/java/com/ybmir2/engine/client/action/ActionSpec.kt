package com.ybmir2.engine.client.action

data class ActionSpec(
    val startFrame: Int,
    val frameCount: Int,
    val tickMs: Int,
    val loop: Boolean,
    val dirStep: Int
) {
    init {
        require(startFrame >= 0 && frameCount > 0 && tickMs > 0 && dirStep > 0)
    }
}

package com.dongyimanhuang.engine.anim

object HumAddressing {
    const val DIR_COUNT = 8
    const val DIR_STRIDE = 8
    data class Segment(val start: Int, val count: Int, val loop: Boolean)

    fun segment(action: HumAction, direction: Int): Segment {
        require(direction in 0 until DIR_COUNT)
        return when (action) {
            HumAction.Stand -> Segment(direction * 8, 4, true)
            HumAction.Walk -> Segment(64 + direction * 8, 6, true)
            HumAction.Run -> Segment(128 + direction * 8, 6, true)
        }
    }
}

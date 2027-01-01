package com.mir2.preview

enum class HumAction {
    STAND,
    WALK,
    RUN
}

data class ActionFrameSpec(
    val startOffset: Int,
    val frameCount: Int,
    val frameTimeMs: Long,
    /** Unused slots between this direction's frames and the next 8-slot direction block. */
    val skip: Int
) {
    val directionStride: Int get() = frameCount + skip
}

/**
 * Client-side action constants verified against the top-priority 10th-anniversary
 * Android port. The scheduler never supplies frame indices.
 *
 * Evidence:
 * - MirMapRenderer.drawPlayer(): Hum base 1200, direction stride 8, walk offset 64.
 * - VirtualJoystick.WalkRunState: walk 6x120ms, run 6x72ms.
 * - MirMapRenderer.drawPlayer(): each direction occupies an 8-slot WIL block,
 *   so skip is 8-frameCount (stand=4, walk/run=2).
 * Source commit: we309608566/mir2 @ 1e306daad5c380ed41c20e3cb40b6f80bf9091c6.
 */
object MirActionResolver {
    private val specs = mapOf(
        HumAction.STAND to ActionFrameSpec(startOffset = 0, frameCount = 4, frameTimeMs = 200L, skip = 4),
        HumAction.WALK to ActionFrameSpec(startOffset = 64, frameCount = 6, frameTimeMs = 120L, skip = 2),
        HumAction.RUN to ActionFrameSpec(startOffset = 64, frameCount = 6, frameTimeMs = 72L, skip = 2)
    )

    fun resolve(action: HumAction): ActionFrameSpec? = specs[action]

    fun humFrameIndex(action: HumAction, direction: Int, frameInAction: Int): Int? {
        val spec = resolve(action) ?: return null
        if (direction !in 0..7 || frameInAction !in 0 until spec.frameCount) return null
        return 1200 + spec.startOffset + direction * spec.directionStride + frameInAction
    }
}

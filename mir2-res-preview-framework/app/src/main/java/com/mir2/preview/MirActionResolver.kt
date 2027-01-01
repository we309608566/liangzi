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
    val directionStride: Int = 8
)

/**
 * Client-side action constants verified against the top-priority 10th-anniversary
 * Android port. The scheduler never supplies frame indices.
 *
 * Evidence:
 * - MirMapRenderer.drawPlayer(): Hum base 1200, direction stride 8, walk offset 64.
 * - VirtualJoystick.WalkRunState: stand 4x200ms, walk 6x120ms, run 6x72ms.
 * Source commit: we309608566/mir2 @ 1e306daad5c380ed41c20e3cb40b6f80bf9091c6.
 */
object MirActionResolver {
    private val specs = mapOf(
        HumAction.STAND to ActionFrameSpec(startOffset = 0, frameCount = 4, frameTimeMs = 200L),
        HumAction.WALK to ActionFrameSpec(startOffset = 64, frameCount = 6, frameTimeMs = 120L),
        HumAction.RUN to ActionFrameSpec(startOffset = 64, frameCount = 6, frameTimeMs = 72L)
    )

    fun resolve(action: HumAction): ActionFrameSpec? = specs[action]

    fun humFrameIndex(action: HumAction, direction: Int, frameInAction: Int): Int? {
        val spec = resolve(action) ?: return null
        if (direction !in 0..7 || frameInAction !in 0 until spec.frameCount) return null
        return 1200 + spec.startOffset + direction * spec.directionStride + frameInAction
    }
}

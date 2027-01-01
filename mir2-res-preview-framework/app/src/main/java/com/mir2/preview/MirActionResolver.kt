package com.mir2.preview

enum class HumAction(val label: String) {
    STAND("待机"),
    WALK("行走"),
    RUN("跑步"),
    RUSH_LEFT("左冲"),
    RUSH_RIGHT("右冲"),
    WAR_MODE("战斗姿态"),
    HIT("普通攻击"),
    HEAVY_HIT("重击"),
    BIG_HIT("强击"),
    SPELL("施法"),
    SITDOWN("坐下"),
    STRUCK("受击"),
    DIE("死亡")
}

enum class ActionSource {
    ANNIVERSARY_CLIENT_SOURCE,
    ANNIVERSARY_ANDROID_PORT,
    ORIGINAL_DELPHI_BASELINE
}

data class ActionFrameSpec(
    val startOffset: Int,
    val frameCount: Int,
    val frameTimeMs: Long,
    val skip: Int,
    val useTick: Int?,
    val source: ActionSource
) {
    val directionStride: Int get() = frameCount + skip
}

data class ResolvedHumAction(val action: HumAction, val spec: ActionFrameSpec)

/**
 * Hum action constants and execution values from the highest-priority client
 * migration source: we309608566/mir2-applem2, Actor.pas, pinned commit
 * 357777f8aaa35f3fb519d33e0105e5d6299e0ef1.
 *
 * The frame index returned here is relative to one 600-frame dress set.
 * GetWHumImg adds 600 * dress separately. No extra 1200-frame base is applied.
 * ActFireHitReady is declared but its execution branch is commented out.
 */
object MirActionResolver {
    private val specs = linkedMapOf(
        HumAction.STAND to ActionFrameSpec(0, 4, 200L, 4, 0, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
        HumAction.WALK to ActionFrameSpec(64, 6, 90L, 2, 2, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
        HumAction.RUN to ActionFrameSpec(128, 6, 120L, 2, 3, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
        HumAction.RUSH_LEFT to ActionFrameSpec(128, 3, 120L, 5, 3, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
        HumAction.RUSH_RIGHT to ActionFrameSpec(131, 3, 120L, 5, 3, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
        HumAction.WAR_MODE to ActionFrameSpec(192, 1, 200L, 0, 0, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
        HumAction.HIT to ActionFrameSpec(200, 6, 85L, 2, 0, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
        HumAction.HEAVY_HIT to ActionFrameSpec(264, 6, 90L, 2, 0, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
        HumAction.BIG_HIT to ActionFrameSpec(328, 8, 70L, 0, 0, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
        HumAction.SPELL to ActionFrameSpec(392, 6, 60L, 2, 0, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
        HumAction.SITDOWN to ActionFrameSpec(456, 2, 300L, 0, 0, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
        HumAction.STRUCK to ActionFrameSpec(472, 3, 70L, 5, 0, ActionSource.ANNIVERSARY_CLIENT_SOURCE),
        HumAction.DIE to ActionFrameSpec(536, 4, 120L, 4, 0, ActionSource.ANNIVERSARY_CLIENT_SOURCE)
    )

    val allActions: List<ResolvedHumAction>
        get() = specs.map { (action, spec) -> ResolvedHumAction(action, spec) }

    fun resolve(action: HumAction): ActionFrameSpec? = specs[action]

    /** Returns the frame within a 600-frame dress set, not an absolute WIL index. */
    fun humFrameIndex(action: HumAction, direction: Int, frameInAction: Int): Int? {
        val spec = resolve(action) ?: return null
        if (direction !in 0..7 || frameInAction !in 0 until spec.frameCount) return null
        return spec.startOffset + direction * spec.directionStride + frameInAction
    }
}

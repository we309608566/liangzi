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
    ANDROID_PORT_SOURCE,
    ORIGINAL_CLIENT_SOURCE,
    AUXILIARY_REFERENCE_SOURCE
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
 * Hum action constants follow the user-locked source priority.
 *
 * Highest-priority 10th-anniversary Android client port source (we309608566/mir2-debug, commit a74dd05f):
 * - NativeEngine.cpp: drawActor() uses idle direction*8+frame, walk
 *   64+direction*8+frame and run 128+direction*8+frame.
 * - NativeEngine.cpp: beginStep() uses 90 ms walk and 120 ms run intervals;
 *   updateActor() uses a 200 ms idle interval. Each action has six frames.
 *
 * Actions not implemented by that Android port remain explicit fallbacks from
 * the auxiliary reference repository (we309608566/mir2-applem2, pinned commit
 * 357777f8aaa35f3fb519d33e0105e5d6299e0ef1). The reference repository's version authenticity is not asserted; these
 * fallback records do not override the three Android-port actions above. ActFireHitReady is not exposed because
 * its execution branch is commented out in the source.
 *
 * Returned frame indices are relative to one 600-frame dress set;
 * GetWHumImg adds 600*dress separately.
 */
object MirActionResolver {
    private val specs = linkedMapOf(
        HumAction.STAND to ActionFrameSpec(0, 4, 200L, 4, null, ActionSource.ANDROID_PORT_SOURCE),
        HumAction.WALK to ActionFrameSpec(64, 6, 90L, 2, null, ActionSource.ANDROID_PORT_SOURCE),
        HumAction.RUN to ActionFrameSpec(128, 6, 120L, 2, null, ActionSource.ANDROID_PORT_SOURCE),
        HumAction.RUSH_LEFT to ActionFrameSpec(128, 3, 120L, 5, 3, ActionSource.AUXILIARY_REFERENCE_SOURCE),
        HumAction.RUSH_RIGHT to ActionFrameSpec(131, 3, 120L, 5, 3, ActionSource.AUXILIARY_REFERENCE_SOURCE),
        HumAction.WAR_MODE to ActionFrameSpec(192, 1, 200L, 0, 0, ActionSource.AUXILIARY_REFERENCE_SOURCE),
        HumAction.HIT to ActionFrameSpec(200, 6, 85L, 2, 0, ActionSource.AUXILIARY_REFERENCE_SOURCE),
        HumAction.HEAVY_HIT to ActionFrameSpec(264, 6, 90L, 2, 0, ActionSource.AUXILIARY_REFERENCE_SOURCE),
        HumAction.BIG_HIT to ActionFrameSpec(328, 8, 70L, 0, 0, ActionSource.AUXILIARY_REFERENCE_SOURCE),
        HumAction.SPELL to ActionFrameSpec(392, 6, 60L, 2, 0, ActionSource.AUXILIARY_REFERENCE_SOURCE),
        HumAction.SITDOWN to ActionFrameSpec(456, 2, 300L, 0, 0, ActionSource.AUXILIARY_REFERENCE_SOURCE),
        HumAction.STRUCK to ActionFrameSpec(472, 3, 70L, 5, 0, ActionSource.AUXILIARY_REFERENCE_SOURCE),
        HumAction.DIE to ActionFrameSpec(536, 4, 120L, 4, 0, ActionSource.AUXILIARY_REFERENCE_SOURCE)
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

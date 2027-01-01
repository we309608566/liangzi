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
    val source: ActionSource,
    val requiresCharacterLevel: Boolean = false,
    /** Continuous locomotion/idle loops; original action commands are one-shot. */
    val loops: Boolean = false
) {
    val directionStride: Int get() = frameCount + skip
}

data class ResolvedHumAction(val action: HumAction, val spec: ActionFrameSpec)

/**
 * Hum action constants follow the user-locked source priority.
 *
 * Highest-priority 10th-anniversary Android client port source `we309608566/mir2`,
 * branch `android-client-rebuild`, pinned commit
 * `01043bc8557d29cdc2fb4d520bdaf6c7e752e160`:
 * - MirMapRenderer.kt: idle uses direction*8+frame; walk and run both use
 *   64+direction*8+frame, with six frames per direction.
 * - VirtualJoystick.kt: animation frame interval is 120 ms walking and 72 ms
 *   running; the movement step interval is independently 240/125 ms.
 *   MirMapRenderer advances animation from elapsed time and idle uses 200 ms.
 *
 * Actions not implemented by that Android port use the second-priority original
 * client's HA table in lzxsz/MIR2, GameOfMir/MirClient/Actor.pas, pinned commit
 * 98711dad31567d9a7e272956f6c5a2487000848. Stand/Walk/Run remain sourced from
 * the higher-priority Android port. ActFireHitReady is not exposed because its
 * SM_READYFIREHIT execution branch is commented out in the original Actor.pas.
 *
 * Returned frame indices are relative to one 600-frame dress set;
 * GetWHumImg adds 600*dress separately.
 */
object MirActionResolver {
    private val specs = linkedMapOf(
        HumAction.STAND to ActionFrameSpec(0, 4, 200L, 4, null, ActionSource.ANDROID_PORT_SOURCE, loops = true),
        HumAction.WALK to ActionFrameSpec(64, 6, 120L, 2, null, ActionSource.ANDROID_PORT_SOURCE, loops = true),
        HumAction.RUN to ActionFrameSpec(64, 6, 72L, 2, null, ActionSource.ANDROID_PORT_SOURCE, loops = true),
        HumAction.RUSH_LEFT to ActionFrameSpec(128, 3, 120L, 5, 3, ActionSource.ORIGINAL_CLIENT_SOURCE),
        HumAction.RUSH_RIGHT to ActionFrameSpec(131, 3, 120L, 5, 3, ActionSource.ORIGINAL_CLIENT_SOURCE),
        HumAction.WAR_MODE to ActionFrameSpec(192, 1, 200L, 0, 0, ActionSource.ORIGINAL_CLIENT_SOURCE),
        HumAction.HIT to ActionFrameSpec(200, 6, 85L, 2, 0, ActionSource.ORIGINAL_CLIENT_SOURCE),
        HumAction.HEAVY_HIT to ActionFrameSpec(264, 6, 90L, 2, 0, ActionSource.ORIGINAL_CLIENT_SOURCE),
        HumAction.BIG_HIT to ActionFrameSpec(328, 8, 70L, 0, 0, ActionSource.ORIGINAL_CLIENT_SOURCE),
        HumAction.SPELL to ActionFrameSpec(392, 6, 60L, 2, 0, ActionSource.ORIGINAL_CLIENT_SOURCE),
        HumAction.SITDOWN to ActionFrameSpec(456, 2, 300L, 0, 0, ActionSource.ORIGINAL_CLIENT_SOURCE),
        HumAction.STRUCK to ActionFrameSpec(472, 3, 70L, 5, 0, ActionSource.ORIGINAL_CLIENT_SOURCE, requiresCharacterLevel = true),
        HumAction.DIE to ActionFrameSpec(536, 4, 120L, 4, 0, ActionSource.ORIGINAL_CLIENT_SOURCE)
    )

    val allActions: List<ResolvedHumAction>
        get() = specs.map { (action, spec) -> ResolvedHumAction(action, spec) }

    fun resolve(action: HumAction): ActionFrameSpec? = specs[action]

    /**
     * Original Actor.pas overrides HA.ActStruck.ftime with max(80, 200 - Level*5)
     * when SM_STRUCK arrives. No level is guessed; the action remains blocked until
     * a non-negative character level is supplied.
     */
    fun resolveFrameTimeMs(action: HumAction, characterLevel: Int? = null): Long? {
        val spec = resolve(action) ?: return null
        if (!spec.requiresCharacterLevel) return spec.frameTimeMs.takeIf { it > 0L }
        val level = characterLevel?.takeIf { it >= 0 } ?: return null
        return maxOf(80L, 200L - level.toLong() * 5L)
    }

    /** Returns the frame within a 600-frame dress set, not an absolute WIL index. */
    fun humFrameIndex(action: HumAction, direction: Int, frameInAction: Int): Int? {
        val spec = resolve(action) ?: return null
        if (direction !in 0..7 || frameInAction !in 0 until spec.frameCount) return null
        return spec.startOffset + direction * spec.directionStride + frameInAction
    }
}

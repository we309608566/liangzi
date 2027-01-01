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
    ANNIVERSARY_ANDROID_PORT,
    ORIGINAL_DELPHI_BASELINE
}

data class ActionFrameSpec(
    val startOffset: Int,
    val frameCount: Int,
    val frameTimeMs: Long,
    /** Unused slots between this direction's frames and the next direction block. */
    val skip: Int,
    /** Original Delphi movement tick count; null where the Android port does not expose it. */
    val useTick: Int?,
    val source: ActionSource
) {
    val directionStride: Int get() = frameCount + skip
}

data class ResolvedHumAction(val action: HumAction, val spec: ActionFrameSpec)

/**
 * Client-side action constants. The simulated server sends HumAction only;
 * the client resolves frame indices and timing locally.
 *
 * Evidence priority:
 * 1. Anniversary Android port: MirMapRenderer.drawPlayer() and
 *    VirtualJoystick.WalkRunState in we309608566/mir2.
 * 2. Original Delphi baseline: GameOfMir/MirClient/Actor.pas at
 *    lzxsz/MIR2 commit 98711dad31567d9a7e272956f6c5a2487000848.
 *
 * The three actions implemented by the Android port retain its values even
 * where they differ from the Delphi baseline. Additional actions are marked
 * ORIGINAL_DELPHI_BASELINE so they are not mistaken for port-verified values.
 * ActFireHitReady is declared in the Delphi table but its execution branch is
 * commented out in this source revision, so it is deliberately not exposed.
 */
object MirActionResolver {
    private val specs = linkedMapOf(
        HumAction.STAND to ActionFrameSpec(0, 4, 200L, 4, null, ActionSource.ANNIVERSARY_ANDROID_PORT),
        HumAction.WALK to ActionFrameSpec(64, 6, 120L, 2, null, ActionSource.ANNIVERSARY_ANDROID_PORT),
        HumAction.RUN to ActionFrameSpec(64, 6, 72L, 2, null, ActionSource.ANNIVERSARY_ANDROID_PORT),

        HumAction.RUSH_LEFT to ActionFrameSpec(128, 3, 120L, 5, 3, ActionSource.ORIGINAL_DELPHI_BASELINE),
        HumAction.RUSH_RIGHT to ActionFrameSpec(131, 3, 120L, 5, 3, ActionSource.ORIGINAL_DELPHI_BASELINE),
        HumAction.WAR_MODE to ActionFrameSpec(192, 1, 200L, 0, 0, ActionSource.ORIGINAL_DELPHI_BASELINE),
        HumAction.HIT to ActionFrameSpec(200, 6, 85L, 2, 0, ActionSource.ORIGINAL_DELPHI_BASELINE),
        HumAction.HEAVY_HIT to ActionFrameSpec(264, 6, 90L, 2, 0, ActionSource.ORIGINAL_DELPHI_BASELINE),
        HumAction.BIG_HIT to ActionFrameSpec(328, 8, 70L, 0, 0, ActionSource.ORIGINAL_DELPHI_BASELINE),
        HumAction.SPELL to ActionFrameSpec(392, 6, 60L, 2, 0, ActionSource.ORIGINAL_DELPHI_BASELINE),
        HumAction.SITDOWN to ActionFrameSpec(456, 2, 300L, 0, 0, ActionSource.ORIGINAL_DELPHI_BASELINE),
        HumAction.STRUCK to ActionFrameSpec(472, 3, 70L, 5, 0, ActionSource.ORIGINAL_DELPHI_BASELINE),
        HumAction.DIE to ActionFrameSpec(536, 4, 120L, 4, 0, ActionSource.ORIGINAL_DELPHI_BASELINE)
    )

    val allActions: List<ResolvedHumAction>
        get() = specs.map { (action, spec) -> ResolvedHumAction(action, spec) }

    fun resolve(action: HumAction): ActionFrameSpec? = specs[action]

    fun humFrameIndex(action: HumAction, direction: Int, frameInAction: Int): Int? {
        val spec = resolve(action) ?: return null
        if (direction !in 0..7 || frameInAction !in 0 until spec.frameCount) return null
        return 1200 + spec.startOffset + direction * spec.directionStride + frameInAction
    }
}

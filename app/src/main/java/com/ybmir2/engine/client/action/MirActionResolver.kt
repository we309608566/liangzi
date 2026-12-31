package com.ybmir2.engine.client.action

/**
 * Built-in structural placeholder only. Numeric values are unverified against
 * the target 10th-anniversary client and must not be treated as authoritative.
 */
object MirActionResolver {
    private val playerTable = mapOf(
        ActionDefine.IDLE to ActionSpec(0, 4, 150, true, 4),
        ActionDefine.WALK to ActionSpec(10, 4, 120, true, 4),
        ActionDefine.ATTACK to ActionSpec(20, 5, 180, false, 5),
        ActionDefine.DEATH to ActionSpec(30, 6, 200, false, 6)
    )
    private val monsterTable = mapOf(
        ActionDefine.IDLE to ActionSpec(0, 4, 150, true, 4),
        ActionDefine.WALK to ActionSpec(10, 4, 120, true, 4),
        ActionDefine.ATTACK to ActionSpec(20, 5, 180, false, 5),
        ActionDefine.DEATH to ActionSpec(30, 6, 200, false, 6)
    )

    fun spec(isPlayer: Boolean, action: ActionDefine): ActionSpec? =
        (if (isPlayer) playerTable else monsterTable)[action]

    fun resolve(isPlayer: Boolean, action: ActionDefine, dir: Int): IntArray? {
        val spec = spec(isPlayer, action) ?: return null
        val maxDir = if (isPlayer) 7 else 3
        if (dir !in 0..maxDir) return null
        return IntArray(spec.frameCount) { i -> spec.startFrame + dir * spec.dirStep + i }
    }
}

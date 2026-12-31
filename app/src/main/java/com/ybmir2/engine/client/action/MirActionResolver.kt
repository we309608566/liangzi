package com.ybmir2.engine.client.action

/**
 * Action frame layout is intentionally unavailable until verified against
 * original 10th-anniversary client samples. Never synthesize frame indices
 * from guessed offsets or timing values.
 */
object MirActionResolver {
    fun isDirectionValid(isPlayer: Boolean, dir: Int): Boolean =
        dir >= 0 && dir <= (if (isPlayer) 7 else 3)

    /** Returns null while no authoritative action layout has been validated. */
    fun spec(isPlayer: Boolean, action: ActionDefine): ActionSpec? = null

    /** No frame sequence is emitted until the original action table is verified. */
    fun resolve(isPlayer: Boolean, action: ActionDefine, dir: Int): IntArray? {
        if (!isDirectionValid(isPlayer, dir)) return null
        return null
    }
}

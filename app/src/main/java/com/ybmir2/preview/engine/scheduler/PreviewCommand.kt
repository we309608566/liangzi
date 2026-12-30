package com.ybmir2.preview.engine.scheduler

/**
 * Semantic control request for the local preview engine.
 *
 * Direction is deliberately represented as an unmodified source value here.
 * The verified action definition, not the entity category, determines the
 * valid direction count and any original-client direction remapping.
 */
enum class PreviewAction {
    IDLE, WALK, ATTACK
}

data class ActorState(
    val uid: Long,
    val isPlayer: Boolean,
    val appr: Int,
    val direction: Int,
    val action: PreviewAction
)

data class ActorCommand(
    val sequence: Long,
    val state: ActorState
)

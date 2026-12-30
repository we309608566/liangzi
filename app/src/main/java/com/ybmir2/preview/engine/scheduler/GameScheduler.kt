package com.ybmir2.preview.engine.scheduler

/**
 * In-process command scheduler standing in for the server-side command
 * producer during asset playback tests. It performs no combat or world logic.
 */
class GameScheduler(
    private val publish: (ActorCommand) -> Unit
) {
    private val actors = LinkedHashMap<Long, ActorState>()
    private var nextUid = 999L
    private var nextSequence = 0L

    @Synchronized
    fun spawnActor(isPlayer: Boolean, appr: Int, direction: Int = 0): ActorState {
        require(appr >= 0) { "appr must not be negative" }
        require(direction in 0..7) { "direction must be in 0..7; action metadata validates its range" }
        val state = ActorState(++nextUid, isPlayer, appr, direction, PreviewAction.IDLE)
        actors[state.uid] = state
        emit(state)
        return state
    }

    @Synchronized
    fun changeDirection(uid: Long, direction: Int): ActorState? {
        require(direction in 0..7) { "direction must be in 0..7" }
        val previous = actors[uid] ?: return null
        val updated = previous.copy(direction = direction)
        actors[uid] = updated
        emit(updated)
        return updated
    }

    @Synchronized
    fun sendAction(uid: Long, action: PreviewAction, direction: Int? = null): ActorState? {
        val previous = actors[uid] ?: return null
        val nextDirection = direction ?: previous.direction
        require(nextDirection in 0..7) { "direction must be in 0..7" }
        val updated = previous.copy(direction = nextDirection, action = action)
        actors[uid] = updated
        emit(updated)
        return updated
    }

    @Synchronized
    fun actor(uid: Long): ActorState? = actors[uid]

    @Synchronized
    fun removeActor(uid: Long): Boolean = actors.remove(uid) != null

    @Synchronized
    fun clear() = actors.clear()

    private fun emit(state: ActorState) {
        publish(ActorCommand(++nextSequence, state))
    }
}

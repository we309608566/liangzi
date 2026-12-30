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
        val state = ActorState(
            ++nextUid, isPlayer, appr, normalizeDirection(isPlayer, direction), PreviewAction.IDLE
        )
        actors[state.uid] = state
        emit(state)
        return state
    }

    @Synchronized
    fun changeDirection(uid: Long, direction: Int): ActorState? {
        val previous = actors[uid] ?: return null
        val updated = previous.copy(
            direction = normalizeDirection(previous.isPlayer, direction)
        )
        actors[uid] = updated
        emit(updated)
        return updated
    }

    @Synchronized
    fun sendAction(uid: Long, action: PreviewAction, direction: Int? = null): ActorState? {
        val previous = actors[uid] ?: return null
        val nextDirection = direction?.let {
            normalizeDirection(previous.isPlayer, it)
        } ?: previous.direction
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

    private fun normalizeDirection(isPlayer: Boolean, direction: Int): Int {
        // 【方位映射待原版样本确认】：仅限制编号范围，不推断编号对应的方位顺序。
        return if (isPlayer) direction.coerceIn(0, 7) else direction.coerceIn(0, 3)
    }

    private fun emit(state: ActorState) {
        publish(ActorCommand(++nextSequence, state))
    }
}

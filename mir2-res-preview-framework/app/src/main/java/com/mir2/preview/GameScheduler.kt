package com.mir2.preview

/** Business command boundary: no sprite index, frame index, timing or WIL data is carried. */
sealed interface GameCommand {
    data class SelectEntity(val tableRowIndex: Int) : GameCommand
    data class PlayAction(val action: HumAction) : GameCommand
    data class SetMonsterDirection(val direction: Int) : GameCommand
}

/** Local simulated server scheduler. It emits business intent only. */
class GameScheduler(private val dispatchToClient: (GameCommand) -> Unit) {
    fun selectEntity(tableRowIndex: Int) {
        require(tableRowIndex >= 0) { "tableRowIndex must be non-negative" }
        dispatchToClient(GameCommand.SelectEntity(tableRowIndex))
    }

    /** Send semantic action intent only; the client resolves its local frame sequence. */
    fun playAction(action: HumAction) {
        dispatchToClient(GameCommand.PlayAction(action))
    }

    /** Preserve the original 0..3 monster direction domain; mapping order is unresolved. */
    fun setMonsterDirection(direction: Int) {
        dispatchToClient(GameCommand.SetMonsterDirection(direction.coerceIn(0, 3)))
    }
}

/** Local client-side command receiver; asset/action resolution remains client-owned. */
class PreviewClientState {
    var selectedEntityRowIndex: Int? = null
        private set
    var selectedAction: HumAction? = null
        private set
    var monsterDirection: Int = 0
        private set

    fun receive(command: GameCommand) {
        when (command) {
            is GameCommand.SelectEntity -> selectedEntityRowIndex = command.tableRowIndex
            is GameCommand.PlayAction -> selectedAction = command.action
            is GameCommand.SetMonsterDirection -> monsterDirection = command.direction
        }
    }
}

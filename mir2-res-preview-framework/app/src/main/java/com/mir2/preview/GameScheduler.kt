package com.mir2.preview

/** Business command boundary: no sprite index, frame index, timing or WIL data is carried. */
sealed interface GameCommand {
    data class SelectEntity(val tableRowIndex: Int) : GameCommand
}

/** Local simulated server scheduler. It emits business intent only. */
class GameScheduler(private val dispatchToClient: (GameCommand) -> Unit) {
    fun selectEntity(tableRowIndex: Int) {
        require(tableRowIndex >= 0) { "tableRowIndex must be non-negative" }
        dispatchToClient(GameCommand.SelectEntity(tableRowIndex))
    }
}

/** Local client-side command receiver; asset/action resolution remains client-owned. */
class PreviewClientState {
    var selectedEntityRowIndex: Int? = null
        private set

    fun receive(command: GameCommand) {
        when (command) {
            is GameCommand.SelectEntity -> selectedEntityRowIndex = command.tableRowIndex
        }
    }
}

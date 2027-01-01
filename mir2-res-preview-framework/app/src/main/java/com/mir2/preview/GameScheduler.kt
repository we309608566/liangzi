package com.mir2.preview

/** Business command boundary: no sprite index, frame index, timing or WIL data is carried. */
sealed interface GameCommand {
    data class SelectEntity(val tableRowIndex: Int) : GameCommand
    data class PlayAction(val action: HumAction) : GameCommand
    data class SetHumDirection(val direction: Int) : GameCommand
    data class PlayMonsterAction(val action: MonsterAction) : GameCommand
    data class SetMonsterDirection(val direction: Int) : GameCommand
    data class SpawnFixedMagicEffect(val effectType: Int, val mapX: Int, val mapY: Int) : GameCommand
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

    /** Hum actor direction is the original 0..7 domain; no frame data is included. */
    fun setHumDirection(direction: Int) {
        dispatchToClient(GameCommand.SetHumDirection(direction.coerceIn(0, 7)))
    }

    /** Send monster action intent only; the client resolves MA start/frame/skip/ftime. */
    fun playMonsterAction(action: MonsterAction) {
        dispatchToClient(GameCommand.PlayMonsterAction(action))
    }

    /** Local simulator follows the user-locked 0..3 input range; this is not proof of the real server's full direction domain. */
    fun setMonsterDirection(direction: Int) {
        dispatchToClient(GameCommand.SetMonsterDirection(direction.coerceIn(0, 3)))
    }

    /** Send effect intent and map position only; the client resolves its local effect sequence. */
    fun spawnFixedMagicEffect(effectType: Int, mapX: Int, mapY: Int) {
        require(effectType >= 0) { "effectType must be non-negative" }
        dispatchToClient(GameCommand.SpawnFixedMagicEffect(effectType, mapX, mapY))
    }
}

/** Local client-side command receiver; asset/action resolution remains client-owned. */
data class ActiveMagicFrame(val entity: MagicEntity, val frameIndex: Int)

class PreviewClientState {
    var selectedEntityRowIndex: Int? = null
        private set
    var selectedAction: HumAction? = null
        private set
    var humDirection: Int = 0
        private set
    var selectedMonsterAction: MonsterAction? = null
        private set
    var monsterDirection: Int = 0
        private set
    private val magicEntities = mutableListOf<MagicEntity>()
    val activeMagicEntities: List<MagicEntity>
        get() = magicEntities.toList()

    fun clearMagicEffects() {
        magicEntities.clear()
    }

    fun receive(command: GameCommand, nowMs: Long = 0L) {
        when (command) {
            is GameCommand.SelectEntity -> selectedEntityRowIndex = command.tableRowIndex
            is GameCommand.PlayAction -> selectedAction = command.action
            is GameCommand.SetHumDirection -> humDirection = command.direction
            is GameCommand.PlayMonsterAction -> selectedMonsterAction = command.action
            is GameCommand.SetMonsterDirection -> monsterDirection = command.direction
            is GameCommand.SpawnFixedMagicEffect -> {
                val spec = FixedMagicEffectResolver.resolveClMainType(command.effectType)
                if (spec != null) magicEntities.add(MagicEntity(spec, command.mapX, command.mapY, nowMs))
            }
        }
    }

    /** Return current one-shot frames and discard effects only after their start time and end. */
    fun activeMagicFramesAt(nowMs: Long, speedScale: Float = 1f): List<ActiveMagicFrame> {
        val active = mutableListOf<ActiveMagicFrame>()
        val iterator = magicEntities.iterator()
        while (iterator.hasNext()) {
            val entity = iterator.next()
            val frame = entity.frameIndexAt(nowMs, speedScale)
            if (frame != null) {
                active.add(ActiveMagicFrame(entity, frame))
            } else if (nowMs >= entity.startTimeMs) {
                iterator.remove()
            }
        }
        return active
    }
}

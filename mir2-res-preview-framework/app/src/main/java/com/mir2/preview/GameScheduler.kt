package com.mir2.preview

/** Business command boundary: no sprite index, frame index, timing or WIL data is carried. */
enum class EntityKind { HUM, MONSTER }
enum class EntityState { IDLE, MOVING, RUNNING, ATTACKING, STRUCK, DYING, DEAD, SKELETON }

sealed interface GameCommand {
    data class SpawnEntity(val uid: Long, val appearance: Int) : GameCommand
    data class SelectEntity(val uid: Long) : GameCommand
    data class MoveHum(val direction: Int, val running: Boolean) : GameCommand
    data class MoveMonster(val uid: Long, val direction: Int) : GameCommand
    data class SetEntityState(val uid: Long, val kind: EntityKind, val state: EntityState) : GameCommand
    data class PlayAction(val action: HumAction) : GameCommand
    data class SetHumDirection(val direction: Int) : GameCommand
    data class PlayMonsterAction(val action: MonsterAction) : GameCommand
    data class SetMonsterDirection(val direction: Int) : GameCommand
    data class SpawnFixedMagicEffect(val effectType: Int, val mapX: Int, val mapY: Int) : GameCommand
}

/** Local simulated server scheduler. It emits business intent only. */
class GameScheduler(private val dispatchToClient: (GameCommand) -> Unit) {
    /** Spawn carries only a local UID and original Appr; the client resolves Race/name from its DB catalog. */
    fun spawnEntity(uid: Long, appearance: Int) {
        require(uid > 0L) { "uid must be positive" }
        dispatchToClient(GameCommand.SpawnEntity(uid, appearance))
    }

    /** Select a locally spawned entity by UID; no sprite or frame metadata is sent. */
    fun selectEntity(uid: Long) {
        require(uid > 0L) { "uid must be positive" }
        dispatchToClient(GameCommand.SelectEntity(uid))
    }

    /** Movement is a business intent; client-owned action tables resolve Walk/Run frames. */
    fun moveHum(direction: Int, running: Boolean) {
        dispatchToClient(GameCommand.MoveHum(direction.coerceIn(0, 7), running))
    }

    /** Ordinary monster movement uses the original MA Walk action; no Run action is inferred. */
    fun moveMonster(uid: Long, direction: Int) {
        require(uid > 0L) { "uid must be positive" }
        dispatchToClient(GameCommand.MoveMonster(uid, direction.coerceIn(0, 3)))
    }

    /** Entity state is semantic; the client maps it to its locally verified action definition. */
    fun setEntityState(uid: Long, kind: EntityKind, state: EntityState) {
        require(if (kind == EntityKind.HUM) uid >= 0L else uid > 0L) { "invalid entity uid" }
        dispatchToClient(GameCommand.SetEntityState(uid, kind, state))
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
    private val spawnedEntities = linkedMapOf<Long, Int>()
    var selectedEntityUid: Long? = null
        private set
    var selectedEntityRowIndex: Int? = null
        private set
    fun appearanceFor(uid: Long): Int? = spawnedEntities[uid]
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
            is GameCommand.SpawnEntity -> spawnedEntities[command.uid] = command.appearance
            is GameCommand.SelectEntity -> {
                selectedEntityUid = command.uid
                selectedEntityRowIndex = (command.uid - 1L).takeIf { it <= Int.MAX_VALUE }?.toInt()
            }
            is GameCommand.MoveHum -> {
                humDirection = command.direction
                selectedAction = if (command.running) HumAction.RUN else HumAction.WALK
            }
            is GameCommand.MoveMonster -> {
                if (selectedEntityUid == command.uid) {
                    monsterDirection = command.direction
                    selectedMonsterAction = MonsterAction.WALK
                }
            }
            is GameCommand.SetEntityState -> {
                when (command.kind) {
                    EntityKind.HUM -> {
                        if (command.uid == 0L) selectedAction = when (command.state) {
                            EntityState.IDLE -> HumAction.STAND
                            EntityState.MOVING -> HumAction.WALK
                            EntityState.RUNNING -> HumAction.RUN
                            EntityState.ATTACKING -> HumAction.HIT
                            EntityState.STRUCK -> HumAction.STRUCK
                            EntityState.DYING, EntityState.DEAD -> HumAction.DIE
                            EntityState.SKELETON -> null
                        }
                    }
                    EntityKind.MONSTER -> {
                        if (selectedEntityUid == command.uid) selectedMonsterAction = when (command.state) {
                            EntityState.IDLE -> MonsterAction.STAND
                            EntityState.MOVING -> MonsterAction.WALK
                            EntityState.RUNNING -> null
                            EntityState.ATTACKING -> MonsterAction.ATTACK
                            EntityState.STRUCK -> MonsterAction.STRUCK
                            EntityState.DYING -> MonsterAction.DIE
                            EntityState.DEAD -> MonsterAction.DIE_FINAL
                            EntityState.SKELETON -> MonsterAction.DEATH
                        }
                    }
                }
            }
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

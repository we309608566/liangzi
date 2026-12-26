package com.dongyimanhuang.engine.anim

/** Monster frame layout supplied by the target client configuration. */
data class MonsterActionLayout(
    val standFramesPerDirection: Int,
    val walkFramesPerDirection: Int,
    val attackFramesPerDirection: Int,
    val dieFramesPerDirection: Int,
    val directionCount: Int = 8
) {
    init {
        require(directionCount > 0)
        require(standFramesPerDirection > 0)
        require(walkFramesPerDirection > 0)
        require(attackFramesPerDirection > 0)
        require(dieFramesPerDirection > 0)
    }

    fun totalBlockFrames(): Int = directionCount * (
        standFramesPerDirection + walkFramesPerDirection +
            attackFramesPerDirection + dieFramesPerDirection
        )
}

data class MonsterAnimationKey(val monsterId: Int, val action: MonsterAction, val direction: Int)
enum class MonsterAction { STAND, WALK, ATTACK, DIE }

/**
 * One monster entry mapped to its own MonXX library. Each action occupies
 * directionCount consecutive direction slices within the monster's block.
 */
data class MonsterAnimationDefinition(
    val monsterId: Int,
    val name: String,
    val library: String,
    val baseSpriteIndex: Int,
    val layout: MonsterActionLayout
) {
    init {
        require(monsterId >= 0)
        require(name.isNotBlank())
        require(library.isNotBlank())
        require(baseSpriteIndex >= 0)
    }

    fun resolve(key: MonsterAnimationKey): AnimGroup {
        require(key.monsterId == monsterId) { "monster ID mismatch" }
        require(key.direction in 0 until layout.directionCount) { "invalid direction" }

        val standBlock = layout.standFramesPerDirection * layout.directionCount
        val walkBlock = layout.walkFramesPerDirection * layout.directionCount
        val attackBlock = layout.attackFramesPerDirection * layout.directionCount

        val actionBase: Int
        val frames: Int
        val loop: Boolean
        when (key.action) {
            MonsterAction.STAND -> {
                actionBase = baseSpriteIndex
                frames = layout.standFramesPerDirection
                loop = true
            }
            MonsterAction.WALK -> {
                actionBase = baseSpriteIndex + standBlock
                frames = layout.walkFramesPerDirection
                loop = true
            }
            MonsterAction.ATTACK -> {
                actionBase = baseSpriteIndex + standBlock + walkBlock
                frames = layout.attackFramesPerDirection
                loop = false
            }
            MonsterAction.DIE -> {
                actionBase = baseSpriteIndex + standBlock + walkBlock + attackBlock
                frames = layout.dieFramesPerDirection
                loop = false
            }
        }

        val start = actionBase + key.direction * frames
        return AnimGroup(
            library,
            name + " " + key.action.name + " dir" + key.direction,
            start,
            frames,
            loop
        )
    }

    fun allDirectionGroups(action: MonsterAction): List<AnimGroup> =
        (0 until layout.directionCount).map { direction ->
            resolve(MonsterAnimationKey(monsterId, action, direction))
        }
}

/** Field names are injected from a verified Monster.ini schema; no guessed keys. */
data class MonsterIniFieldMap(
    val id: String,
    val name: String,
    val library: String,
    val baseIndex: String,
    val standFrames: String,
    val walkFrames: String,
    val attackFrames: String,
    val dieFrames: String
) {
    fun read(section: IniSection, directionCount: Int = 8): MonsterAnimationDefinition? {
        val idValue = section.value(id)?.toIntOrNull() ?: return null
        val nameValue = section.value(name)?.takeIf { it.isNotBlank() } ?: return null
        val libraryValue = section.value(library)?.takeIf { it.isNotBlank() } ?: return null
        val base = section.value(baseIndex)?.toIntOrNull() ?: return null
        val stand = section.value(standFrames)?.toIntOrNull() ?: return null
        val walk = section.value(walkFrames)?.toIntOrNull() ?: return null
        val attack = section.value(attackFrames)?.toIntOrNull() ?: return null
        val die = section.value(dieFrames)?.toIntOrNull() ?: return null
        val layout = runCatching {
            MonsterActionLayout(stand, walk, attack, die, directionCount)
        }.getOrNull() ?: return null
        return runCatching {
            MonsterAnimationDefinition(idValue, nameValue, libraryValue, base, layout)
        }.getOrNull()
    }
}

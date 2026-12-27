package com.ybmir2.preview.logic

/** Maps the UI's semantic action/direction controls onto the flattened playable group list. */
object ActionGroupSelection {
    fun actionNames(groups: List<AnimGroupDef>): List<String> {
        val directional = groups.any { it.direction != null }
        return groups.map { actionName(it, directional) }.distinct()
    }

    fun findGroup(
        groups: List<AnimGroupDef>,
        actionName: String,
        direction: Int?
    ): AnimGroupDef? {
        val directional = groups.any { it.direction != null }
        return groups.firstOrNull {
            actionName(it, directional) == actionName &&
                (!directional || it.direction == direction)
        }
    }

    fun previousActionIndex(
        actionNames: List<String>,
        activeGroup: AnimGroupDef?,
        directional: Boolean
    ): Int? {
        if (actionNames.isEmpty()) return null
        val currentName = activeGroup?.let { actionName(it, directional) }
        val currentIndex = actionNames.indexOf(currentName).coerceAtLeast(0)
        return (currentIndex - 1 + actionNames.size) % actionNames.size
    }

    fun nextActionIndex(
        actionNames: List<String>,
        activeGroup: AnimGroupDef?,
        directional: Boolean
    ): Int? {
        if (actionNames.isEmpty()) return null
        val currentName = activeGroup?.let { actionName(it, directional) }
        val currentIndex = actionNames.indexOf(currentName).coerceAtLeast(0)
        return (currentIndex + 1) % actionNames.size
    }

    private fun actionName(group: AnimGroupDef, directional: Boolean): String =
        if (directional) group.name.substringBeforeLast(" 方向") else group.name
}

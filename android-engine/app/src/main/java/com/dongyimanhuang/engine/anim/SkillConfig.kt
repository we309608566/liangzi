package com.dongyimanhuang.engine.anim

/**
 * Skill effects are one-shot groups. Offsets/lengths are data in this table;
 * update this table when verified against the installed Prguse.wil/.wix.
 */
object SkillConfig {
    val list = listOf(
        AnimGroup("Prguse", "刺杀剑术", 0, 8, false),
        AnimGroup("Prguse", "烈火剑法", 10, 12, false),
        AnimGroup("Prguse", "冰咆哮", 25, 15, false)
    )
}

package com.dongyimanhuang.engine.anim

/**
 * Monster frame-block table.
 *
 * blockStart and the four action lengths are configuration data, not decoder
 * assumptions. The values below are the initial values supplied for this
 * preview build; replace only this table when the local asset scan/source
 * inspection establishes different offsets or lengths.
 *
 * Action blocks are laid out consecutively:
 * stand -> walk -> attack -> death.
 */
data class MonsterDefine(
    val name: String,
    val lib: String,
    val blockStart: Int,
    val stand: Int,
    val walk: Int,
    val attack: Int,
    val death: Int
) {
    fun totalFrames(): Int = stand + walk + attack + death
}

object MonsterConfig {
    val list = listOf(
        MonsterDefine("稻草人", "Mon", 0, 4, 6, 5, 6),
        MonsterDefine("多钩猫", "Mon", 25, 4, 6, 5, 6),
        MonsterDefine("钉耙猫", "Mon", 50, 4, 6, 5, 6),
        MonsterDefine("半兽人", "Mon", 80, 4, 6, 7, 6),
        MonsterDefine("祖玛教主（示例）", "Mon", 130, 5, 6, 10, 8)
    )

    fun buildMonsterGroups(define: MonsterDefine): List<AnimGroup> {
        require(define.blockStart >= 0)
        require(listOf(define.stand, define.walk, define.attack, define.death).all { it > 0 })
        var cursor = define.blockStart
        return buildList {
            add(AnimGroup(define.lib, "${define.name}-待机", cursor, define.stand, true))
            cursor += define.stand
            add(AnimGroup(define.lib, "${define.name}-行走", cursor, define.walk, true))
            cursor += define.walk
            add(AnimGroup(define.lib, "${define.name}-攻击", cursor, define.attack, false))
            cursor += define.attack
            add(AnimGroup(define.lib, "${define.name}-死亡", cursor, define.death, false))
        }
    }
}

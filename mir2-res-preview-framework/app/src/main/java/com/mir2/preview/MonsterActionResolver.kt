package com.mir2.preview

enum class MonsterAction(val label: String) {
    STAND("待机"),
    WALK("行走"),
    ATTACK("攻击"),
    CRITICAL("暴击（原版无调用分支）"),
    STRUCK("受击"),
    DIE("完整死亡动画（SM_NOWDEATH）"),
    DIE_FINAL("死亡定格（SM_DEATH）"),
    DEATH("骨架动作（SM_SKELETON）")
}

data class MonsterActionSpec(
    val start: Int,
    val frame: Int,
    val skip: Int,
    val ftimeMs: Long,
    val useTick: Int
) {
    val directionStride: Int get() = frame + skip
}

data class MonsterActionSet(
    val race: Int,
    val appearance: Int,
    val tableId: Int,
    val actions: Map<MonsterAction, MonsterActionSpec>
)

/**
 * MA table records were transcribed from the auxiliary mir2-applem2 copy,
 * then all 38 table definitions present in the second-priority original
 * lzxsz/MIR2 Actor.pas were compared field-by-field (ActStand through ActDeath)
 * and matched exactly. Runtime Race/Appr dispatch below is ported only from
 * the original lzxsz/MIR2 GetRaceByPM implementation; auxiliary-only overrides
 * are intentionally disabled.
 * Additional ActAttack2..ActAttack5 fields are retained in source but are not
 * exposed by this seven-action preview UI.
 */
object MonsterActionResolver {
    private data class AppearanceRule(val first: Int, val last: Int, val table: Int) {
        fun matches(value: Int) = value in first..last
    }
    private data class AppearanceOverride(val rules: List<AppearanceRule>, val fallbackTable: Int?)

    private val tables: Map<Int, Map<MonsterAction, MonsterActionSpec>> = mapOf(
        9 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 1, 7, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(64, 6, 2, 120L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(64, 6, 2, 150L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(64, 6, 2, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 1, 7, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 1, 7, 0L, 0)
        ),
        10 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 4, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(64, 6, 2, 120L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(128, 4, 4, 150L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(192, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(208, 4, 4, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(272, 1, 0, 0L, 0)
        ),
        11 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 120L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 0L, 0)
        ),
        12 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 4, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(64, 6, 2, 120L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(128, 6, 2, 150L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(192, 2, 0, 150L, 0),
            MonsterAction.DIE to MonsterActionSpec(208, 4, 4, 160L, 0),
            MonsterAction.DEATH to MonsterActionSpec(272, 1, 0, 0L, 0)
        ),
        13 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(10, 8, 2, 160L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(30, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(110, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(130, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(20, 9, 0, 150L, 0)
        ),
        14 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 10, 0, 100L, 0)
        ),
        15 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(1, 1, 0, 100L, 0)
        ),
        16 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 160L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 4, 6, 160L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 1, 0, 160L, 0)
        ),
        17 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 60L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 100L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 140L, 0)
        ),
        19 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 140L, 0)
        ),
        20 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 100L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 10, 0, 170L, 0)
        ),
        21 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(10, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(20, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(30, 10, 0, 160L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        22 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(80, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(160, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(240, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(320, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(340, 10, 0, 160L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 6, 4, 170L, 0)
        ),
        23 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(20, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(100, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(180, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(260, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(280, 10, 0, 160L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 20, 0, 100L, 0)
        ),
        24 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(240, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(320, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(340, 10, 0, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(420, 1, 0, 140L, 0)
        ),
        25 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(70, 10, 0, 200L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(20, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(10, 6, 4, 120L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(50, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(60, 10, 0, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(80, 10, 0, 200L, 3)
        ),
        26 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 1, 7, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 160L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(56, 6, 2, 500L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(64, 6, 2, 500L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 4, 4, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(24, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 150L, 0)
        ),
        27 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 1, 7, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 160L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(0, 0, 0, 250L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 250L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 0, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 150L, 0)
        ),
        28 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(80, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(160, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(0, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 10, 0, 100L, 0)
        ),
        29 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(80, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(160, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(240, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 10, 0, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(320, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(340, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 10, 0, 100L, 0)
        ),
        30 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 10, 0, 200L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(10, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(10, 6, 4, 120L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(20, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(30, 20, 0, 150L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 10, 0, 200L, 3)
        ),
        31 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 10, 0, 200L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(10, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 6, 4, 120L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 2, 8, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(20, 10, 0, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 10, 0, 200L, 3)
        ),
        32 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 1, 9, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 6, 4, 200L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(0, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 6, 4, 120L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 2, 8, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(80, 10, 0, 80L, 0),
            MonsterAction.DEATH to MonsterActionSpec(80, 10, 0, 200L, 3)
        ),
        33 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 200L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 120L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 10, 0, 200L, 0)
        ),
        34 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 200L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(320, 6, 4, 120L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(400, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(420, 20, 0, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(420, 20, 0, 200L, 0)
        ),
        35 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(30, 10, 0, 150L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 1, 9, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        36 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(30, 20, 0, 150L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 1, 9, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        37 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(30, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(30, 4, 6, 150L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 1, 9, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        38 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(80, 6, 4, 150L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        39 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 300L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(10, 6, 4, 150L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(20, 2, 0, 150L, 0),
            MonsterAction.DIE to MonsterActionSpec(30, 10, 0, 80L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        40 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 250L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 210L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 110L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(580, 20, 0, 135L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 120L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 20, 0, 130L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 20, 0, 130L, 0)
        ),
        41 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        42 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(10, 8, 2, 160L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(30, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(30, 10, 0, 150L, 0)
        ),
        43 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 160L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(160, 6, 4, 160L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 150L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 10, 0, 100L, 0)
        ),
        44 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 10, 0, 300L, 0),
            MonsterAction.WALK to MonsterActionSpec(10, 6, 4, 150L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(20, 6, 4, 150L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(40, 10, 0, 150L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(40, 2, 8, 150L, 0),
            MonsterAction.DIE to MonsterActionSpec(30, 6, 4, 150L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        45 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 10, 0, 300L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 10, 0, 300L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(10, 10, 0, 300L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(10, 10, 0, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 1, 9, 300L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 1, 9, 300L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 1, 9, 300L, 0)
        ),
        46 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 20, 0, 100L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        47 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 200L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(260, 6, 4, 120L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(524, 6, 0, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(524, 6, 0, 200L, 0)
        ),
        48 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 12, 0, 180L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        49 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 400L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        50 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 6, 4, 300L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        51 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 8, 2, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        52 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 20, 0, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        53 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 10, 0, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 200L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(10, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(10, 6, 4, 120L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(44, 6, 0, 40L, 0),
            MonsterAction.DIE to MonsterActionSpec(50, 20, 0, 70L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 10, 0, 200L, 3)
        ),
        54 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 120L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 8, 2, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 80L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 10, 0, 200L, 0)
        ),
        55 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 120L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 10, 0, 72L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 80L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 10, 0, 200L, 0)
        ),
        56 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 160L, 0),
            MonsterAction.DEATH to MonsterActionSpec(420, 6, 4, 170L, 0)
        ),
        57 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 120L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 7, 3, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 80L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 10, 0, 200L, 0)
        ),
        58 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 160L, 0),
            MonsterAction.DEATH to MonsterActionSpec(420, 4, 6, 170L, 0)
        ),
        59 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 120L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(340, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 80L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 10, 0, 200L, 0)
        ),
        60 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 120L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 10, 0, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 80L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 10, 0, 200L, 0)
        ),
        61 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 120L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 10, 0, 80L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 120L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 80L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 9, 1, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 9, 1, 200L, 0)
        ),
        62 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 160L, 0),
            MonsterAction.DEATH to MonsterActionSpec(660, 10, 0, 80L, 0)
        ),
        63 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(420, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 160L, 0),
            MonsterAction.DEATH to MonsterActionSpec(664, 6, 4, 120L, 0)
        ),
        64 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 7, 3, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 140L, 0)
        ),
        65 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 10, 0, 80L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 9, 1, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 140L, 0)
        ),
        66 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 12, 0, 120L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        67 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 120L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 4, 6, 120L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(0, 4, 6, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 4, 6, 120L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 4, 6, 120L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 4, 6, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 4, 6, 120L, 0)
        ),
        68 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 2, 0, 120L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        69 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 10, 0, 120L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        70 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 2, 8, 120L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 2, 8, 120L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(0, 2, 8, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 2, 8, 120L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 2, 8, 120L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 2, 8, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 2, 8, 120L, 0)
        ),
        71 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 8, 2, 140L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 7, 3, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(420, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 3, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(520, 20, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(520, 20, 0, 120L, 0)
        ),
        72 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 8, 2, 140L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 7, 3, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(350, 7, 3, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 3, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(270, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(270, 10, 0, 120L, 0)
        ),
        73 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 140L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 10, 0, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 10, 0, 120L, 0)
        ),
        74 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 140L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 10, 0, 60L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 10, 0, 120L, 0)
        ),
        75 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 8, 2, 120L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(240, 6, 4, 80L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(240, 6, 4, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(160, 3, 7, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(320, 6, 4, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(320, 6, 4, 120L, 0)
        ),
        76 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 140L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 80L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 8, 2, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 8, 2, 120L, 0)
        ),
        77 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 140L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 8, 2, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 8, 2, 120L, 0)
        ),
        78 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 140L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 8, 2, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 8, 2, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 8, 2, 120L, 0)
        ),
        79 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 140L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 7, 3, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 8, 2, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 8, 2, 120L, 0)
        ),
        80 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 140L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(10, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(40, 10, 0, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(20, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(30, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(30, 10, 0, 120L, 0)
        ),
        81 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 140L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 80L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(420, 20, 0, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 20, 0, 60L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 20, 0, 60L, 0)
        ),
        82 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 120L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 10, 0, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 10, 0, 120L, 0)
        ),
        83 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 120L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 120L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 10, 0, 120L, 0)
        ),
        84 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 120L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 8, 2, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 8, 2, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 8, 2, 120L, 0)
        ),
        85 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 120L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 8, 2, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 3, 7, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(320, 4, 6, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(320, 4, 6, 120L, 0)
        ),
        86 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 8, 2, 80L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 8, 2, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 3, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(270, 5, 5, 100L, 0),
            MonsterAction.DEATH to MonsterActionSpec(270, 5, 5, 100L, 0)
        ),
        87 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 120L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(160, 10, 0, 60L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 8, 2, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 3, 7, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(320, 4, 6, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(320, 4, 6, 120L, 0)
        ),
        88 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 6, 4, 120L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 120L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(400, 5, 5, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(160, 8, 2, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 3, 7, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(320, 9, 1, 100L, 0),
            MonsterAction.DEATH to MonsterActionSpec(320, 9, 1, 100L, 0)
        ),
        89 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 10, 0, 140L, 0)
        ),
        90 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 10, 0, 80L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 10, 0, 140L, 0)
        ),
        91 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 8, 2, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 140L, 0)
        ),
        92 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 8, 2, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 140L, 0)
        ),
        93 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 8, 2, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 140L, 0)
        ),
        94 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 7, 3, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 8, 2, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 140L, 0)
        ),
        95 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 6, 4, 130L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 10, 0, 60L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(350, 7, 3, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 3, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(270, 7, 3, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(270, 7, 3, 200L, 0)
        ),
        96 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 8, 2, 80L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 7, 3, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(270, 10, 0, 60L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 3, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(510, 10, 0, 100L, 0),
            MonsterAction.DEATH to MonsterActionSpec(510, 10, 0, 100L, 0)
        ),
        97 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 130L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 8, 2, 80L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(350, 8, 2, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 3, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(270, 10, 0, 180L, 0),
            MonsterAction.DEATH to MonsterActionSpec(270, 10, 0, 180L, 0)
        ),
        98 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 6, 4, 130L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 10, 0, 60L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(350, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 3, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(270, 10, 0, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(270, 10, 0, 200L, 0)
        ),
        99 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 6, 4, 130L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 100L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(350, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 3, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(270, 9, 1, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(270, 9, 1, 200L, 0)
        ),
        100 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 6, 4, 130L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 100L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 7, 3, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(350, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 3, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(270, 9, 1, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(270, 9, 1, 200L, 0)
        ),
        101 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 6, 4, 130L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 100L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 7, 3, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(350, 9, 1, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 3, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(270, 8, 2, 200L, 0),
            MonsterAction.DEATH to MonsterActionSpec(270, 8, 2, 200L, 0)
        ),
        102 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 6, 4, 130L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 10, 0, 60L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 7, 3, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(430, 6, 4, 160L, 3),
            MonsterAction.STRUCK to MonsterActionSpec(240, 3, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(270, 10, 0, 150L, 0),
            MonsterAction.DEATH to MonsterActionSpec(270, 10, 0, 150L, 0)
        ),
        103 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 6, 4, 130L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 8, 2, 100L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 10, 0, 80L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(400, 10, 0, 80L, 3),
            MonsterAction.STRUCK to MonsterActionSpec(240, 4, 6, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(320, 10, 0, 150L, 0),
            MonsterAction.DEATH to MonsterActionSpec(320, 10, 0, 150L, 0)
        ),
        104 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 100L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 100L, 3),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 150L, 0),
            MonsterAction.DEATH to MonsterActionSpec(260, 10, 0, 150L, 0)
        ),
        105 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 100L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 8, 2, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 140L, 0)
        ),
        106 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 100L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 4, 6, 140L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 8, 2, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 140L, 0)
        ),
        107 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(10, 6, 4, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(20, 5, 5, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(20, 5, 5, 140L, 0)
        ),
        108 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 100L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 4, 6, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 4, 6, 140L, 0)
        ),
        109 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 100L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 8, 2, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 8, 2, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 140L, 0)
        ),
        110 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 8, 2, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 140L, 0)
        ),
        111 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 120L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 120L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 4, 6, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 0L, 0)
        ),
        112 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 2, 0, 200L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(30, 6, 0, 120L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(10, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(20, 8, 0, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(20, 1, 0, 0L, 0)
        ),
        113 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 8, 2, 90L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 140L, 0)
        ),
        114 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 10, 0, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 10, 0, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 1, 0, 140L, 0)
        ),
        115 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(16, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(96, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(176, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 10, 0, 80L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(256, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(276, 6, 4, 180L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 6, 4, 140L, 0)
        ),
        116 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(10, 10, 0, 150L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 1, 9, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        117 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 10, 0, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.ATTACK to MonsterActionSpec(10, 10, 0, 150L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(0, 1, 9, 0L, 0),
            MonsterAction.DIE to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.DEATH to MonsterActionSpec(0, 0, 0, 0L, 0)
        ),
        118 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(320, 4, 4, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(384, 8, 0, 80L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(340, 6, 4, 100L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(448, 3, 5, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(512, 8, 0, 140L, 0),
            MonsterAction.DEATH to MonsterActionSpec(512, 8, 0, 140L, 0)
        ),
        119 to mapOf(
            MonsterAction.STAND to MonsterActionSpec(0, 4, 6, 200L, 0),
            MonsterAction.WALK to MonsterActionSpec(80, 6, 4, 160L, 3),
            MonsterAction.ATTACK to MonsterActionSpec(160, 6, 4, 100L, 0),
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
            MonsterAction.STRUCK to MonsterActionSpec(240, 2, 0, 100L, 0),
            MonsterAction.DIE to MonsterActionSpec(260, 6, 4, 120L, 0),
            MonsterAction.DEATH to MonsterActionSpec(340, 6, 4, 100L, 0)
        )
    )

    // Exact dispatch from the second-priority original client repository
    // lzxsz/MIR2, GameOfMir/MirClient/Actor.pas:GetRaceByPM at pinned commit
    // 98711dad31567d9a7e272956f6c5a2487000848. The MA table records for all
    // 38 table IDs used by this dispatch were compared with the auxiliary
    // mir2-applem2 copy and all seven common action records matched exactly.
    private val originalRaceToTable: Map<Int, Int> = mapOf(
        9 to 9, 10 to 10, 11 to 11, 12 to 12,
        13 to 14, 14 to 14, 15 to 15, 16 to 16,
        17 to 14, 18 to 14, 19 to 19, 20 to 19, 21 to 19,
        22 to 15, 23 to 14, 24 to 12,
        30 to 17, 31 to 17, 32 to 24, 33 to 25, 34 to 30,
        35 to 31, 36 to 32, 37 to 19, 40 to 19,
        41 to 20, 42 to 20, 43 to 21, 45 to 19,
        47 to 22, 48 to 23, 49 to 23,
        52 to 19, 53 to 19, 54 to 28, 55 to 29,
        60 to 33, 61 to 33, 62 to 33, 63 to 34,
        64 to 19, 65 to 19, 66 to 19, 67 to 19, 68 to 19, 69 to 19,
        70 to 33, 71 to 33, 72 to 33, 73 to 19, 74 to 19,
        75 to 39, 76 to 38, 77 to 39, 78 to 40, 79 to 19,
        80 to 42, 81 to 43, 83 to 44,
        84 to 45, 85 to 45, 86 to 45, 87 to 45, 88 to 45, 89 to 45,
        90 to 30, 98 to 27, 99 to 26
    )

    // GetRaceByPM has one Appr-specific branch: Race 50. Every other race
    // uses the direct table above; auxiliary-only overrides are not applied.
    private val race50AppearanceToTable: Map<Int, Int> = buildMap {
        listOf(23).forEach { put(it, 36) }
        listOf(24, 25, 27, 32).forEach { put(it, 37) }
        listOf(26, 28, 29, 30, 31, 33, 34, 51).forEach { put(it, 35) }
        (35..41).forEach { put(it, 41) }
        (42..47).forEach { put(it, 46) }
        listOf(48, 49, 50, 52, 53).forEach { put(it, 41) }
    }

    fun resolve(race: Int, appearance: Int): MonsterActionSet? {
        if (appearance !in 0..65535) return null
        val tableId = if (race == 50) {
            race50AppearanceToTable[appearance] ?: 35
        } else {
            originalRaceToTable[race]
        } ?: return null
        val actions = tables[tableId] ?: return null
        return MonsterActionSet(race, appearance, tableId, actions)
    }

    /** directionSlot must already be a verified original 0..7 slot. */
    fun frameIndex(
        actionSet: MonsterActionSet,
        action: MonsterAction,
        directionSlot: Int,
        frameInAction: Int
    ): Int? {
        if (directionSlot !in 0..7) return null
        val sourceAction = if (action == MonsterAction.DIE_FINAL) MonsterAction.DIE else action
        val spec = actionSet.actions[sourceAction] ?: return null
        if (spec.frame <= 0) return null
        if (action == MonsterAction.DIE_FINAL) {
            if (frameInAction != 0) return null
            // SM_DEATH sets startFrame=endFrame: show the final ActDie frame only.
            return spec.start + directionSlot * spec.directionStride + spec.frame - 1
        }
        if (frameInAction !in 0 until spec.frame) return null
        // Original Actor.pas: SM_SKELETON (ActDeath) addresses start + dir,
        // unlike SM_TURN/WALK/HIT/STRUCK/SM_NOWDEATH which use frame+skip stride.
        val directionBase = if (action == MonsterAction.DEATH) {
            spec.start + directionSlot
        } else {
            spec.start + directionSlot * spec.directionStride
        }
        return directionBase + frameInAction
    }

    /**
     * ActCritical is retained in the raw MA table records, but the original
     * Actor.pas has no runtime branch that selects it. Do not expose it as a
     * playable business action until a primary/second-priority dispatch is found.
     */
    fun playableActions(actionSet: MonsterActionSet): List<MonsterAction> {
        val playable = actionSet.actions.filter { (action, spec) ->
            action != MonsterAction.CRITICAL && spec.frame > 0 && spec.ftimeMs > 0L
        }.keys.toMutableList()
        if (MonsterAction.DIE in playable) {
            playable.add(playable.indexOf(MonsterAction.DIE) + 1, MonsterAction.DIE_FINAL)
        }
        return playable
    }

    fun supportedTableIds(): Set<Int> = (originalRaceToTable.values + race50AppearanceToTable.values + 35).toSet()
}

package com.mir2.preview

enum class MonsterAction { STAND, WALK, ATTACK, CRITICAL, STRUCK, DIE, DEATH }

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
 * Provisional MA action records and Race/Appr dispatch from the auxiliary
 * we309608566/mir2-applem2 repository, GameOfMir/MirClient/Actor.pas, commit
 * 357777f8aaa35f3fb519d33e0105e5d6299e0ef1. This is not the user-required
 * highest-priority 10th-anniversary migration repository. Keep source marked
 * secondary until the same records are verified against the priority source.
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

    private val raceToTable: Map<Int, Int> = mapOf(
        9 to 9,
        11 to 11,
        12 to 12,
        13 to 13,
        14 to 14,
        15 to 15,
        16 to 16,
        17 to 14,
        18 to 14,
        20 to 19,
        21 to 19,
        22 to 15,
        24 to 12,
        25 to 67,
        26 to 70,
        30 to 17,
        31 to 17,
        32 to 24,
        33 to 25,
        34 to 30,
        35 to 31,
        36 to 32,
        37 to 19,
        40 to 19,
        41 to 20,
        42 to 20,
        43 to 21,
        44 to 19,
        48 to 23,
        49 to 23,
        52 to 19,
        53 to 19,
        54 to 28,
        55 to 29,
        60 to 33,
        61 to 33,
        62 to 33,
        63 to 34,
        64 to 19,
        65 to 19,
        66 to 19,
        67 to 19,
        68 to 19,
        69 to 19,
        70 to 33,
        71 to 33,
        72 to 33,
        73 to 19,
        74 to 19,
        75 to 39,
        76 to 38,
        77 to 39,
        78 to 40,
        79 to 19,
        80 to 42,
        81 to 43,
        83 to 44,
        84 to 45,
        87 to 107,
        88 to 45,
        89 to 45,
        90 to 53,
        91 to 54,
        92 to 80,
        98 to 27,
        99 to 26,
        100 to 19,
        101 to 112
    )

    private val appearanceOverrides: Map<Int, AppearanceOverride> = mapOf(
        10 to AppearanceOverride(
            rules = listOf(
                AppearanceRule(264, 264, 111)
            ),
            fallbackTable = 10
        ),
        19 to AppearanceOverride(
            rules = listOf(
                AppearanceRule(258, 258, 64),
                AppearanceRule(251, 251, 65),
                AppearanceRule(252, 254, 110),
                AppearanceRule(507, 507, 75),
                AppearanceRule(520, 520, 85),
                AppearanceRule(522, 522, 86),
                AppearanceRule(540, 541, 91)
            ),
            fallbackTable = 19
        ),
        23 to AppearanceOverride(
            rules = listOf(
                AppearanceRule(810, 819, 119)
            ),
            fallbackTable = 14
        ),
        45 to AppearanceOverride(
            rules = listOf(
                AppearanceRule(523, 523, 87)
            ),
            fallbackTable = 19
        ),
        47 to AppearanceOverride(
            rules = listOf(
                AppearanceRule(221, 221, 56),
                AppearanceRule(233, 233, 56),
                AppearanceRule(232, 232, 58),
                AppearanceRule(263, 263, 62),
                AppearanceRule(330, 330, 115),
                AppearanceRule(334, 334, 115)
            ),
            fallbackTable = 22
        ),
        50 to AppearanceOverride(
            rules = listOf(
                AppearanceRule(23, 23, 36),
                AppearanceRule(24, 24, 37),
                AppearanceRule(25, 25, 37),
                AppearanceRule(26, 26, 35),
                AppearanceRule(27, 27, 37),
                AppearanceRule(28, 28, 35),
                AppearanceRule(29, 29, 35),
                AppearanceRule(30, 30, 35),
                AppearanceRule(31, 31, 35),
                AppearanceRule(32, 32, 37),
                AppearanceRule(33, 33, 35),
                AppearanceRule(34, 34, 35),
                AppearanceRule(35, 35, 41),
                AppearanceRule(36, 36, 41),
                AppearanceRule(37, 37, 41),
                AppearanceRule(38, 38, 41),
                AppearanceRule(39, 39, 41),
                AppearanceRule(40, 40, 41),
                AppearanceRule(41, 41, 41),
                AppearanceRule(42, 42, 46),
                AppearanceRule(43, 43, 46),
                AppearanceRule(44, 44, 46),
                AppearanceRule(45, 45, 46),
                AppearanceRule(46, 46, 46),
                AppearanceRule(47, 47, 46),
                AppearanceRule(48, 48, 41),
                AppearanceRule(49, 49, 41),
                AppearanceRule(50, 50, 41),
                AppearanceRule(51, 51, 35),
                AppearanceRule(52, 52, 41),
                AppearanceRule(53, 53, 41),
                AppearanceRule(67, 69, 116),
                AppearanceRule(79, 79, 116),
                AppearanceRule(76, 76, 117),
                AppearanceRule(125, 125, 48),
                AppearanceRule(83, 83, 49),
                AppearanceRule(88, 90, 49),
                AppearanceRule(94, 94, 49),
                AppearanceRule(126, 142, 49),
                AppearanceRule(146, 152, 49),
                AppearanceRule(156, 156, 49),
                AppearanceRule(162, 162, 49),
                AppearanceRule(164, 166, 49),
                AppearanceRule(169, 175, 49),
                AppearanceRule(177, 177, 49),
                AppearanceRule(178, 178, 49),
                AppearanceRule(180, 180, 49),
                AppearanceRule(143, 143, 50),
                AppearanceRule(144, 144, 51),
                AppearanceRule(82, 82, 52),
                AppearanceRule(145, 145, 52),
                AppearanceRule(160, 160, 52),
                AppearanceRule(153, 153, 66),
                AppearanceRule(154, 155, 53),
                AppearanceRule(157, 159, 68),
                AppearanceRule(161, 161, 68),
                AppearanceRule(163, 163, 68),
                AppearanceRule(176, 176, 68),
                AppearanceRule(179, 179, 68),
                AppearanceRule(167, 167, 69),
                AppearanceRule(168, 168, 69)
            ),
            fallbackTable = 35
        ),
        85 to AppearanceOverride(
            rules = listOf(
                AppearanceRule(241, 241, 57),
                AppearanceRule(243, 243, 113),
                AppearanceRule(250, 250, 60),
                AppearanceRule(251, 251, 61),
                AppearanceRule(255, 255, 109),
                AppearanceRule(262, 262, 63),
                AppearanceRule(281, 281, 19),
                AppearanceRule(331, 331, 114),
                AppearanceRule(332, 332, 114),
                AppearanceRule(500, 500, 71),
                AppearanceRule(501, 501, 72),
                AppearanceRule(503, 503, 19),
                AppearanceRule(504, 504, 73),
                AppearanceRule(505, 505, 74),
                AppearanceRule(506, 506, 74),
                AppearanceRule(510, 510, 76),
                AppearanceRule(511, 511, 77),
                AppearanceRule(512, 512, 78),
                AppearanceRule(513, 513, 79),
                AppearanceRule(515, 515, 81),
                AppearanceRule(516, 516, 82),
                AppearanceRule(517, 517, 83),
                AppearanceRule(518, 518, 84),
                AppearanceRule(524, 524, 88),
                AppearanceRule(525, 525, 19),
                AppearanceRule(526, 526, 19),
                AppearanceRule(320, 320, 19),
                AppearanceRule(321, 321, 19),
                AppearanceRule(527, 527, 89),
                AppearanceRule(322, 322, 89),
                AppearanceRule(534, 534, 19),
                AppearanceRule(280, 280, 19),
                AppearanceRule(535, 535, 90),
                AppearanceRule(542, 542, 91),
                AppearanceRule(543, 543, 91),
                AppearanceRule(544, 544, 92),
                AppearanceRule(545, 548, 19),
                AppearanceRule(549, 549, 93),
                AppearanceRule(555, 555, 94),
                AppearanceRule(556, 556, 105),
                AppearanceRule(557, 557, 105),
                AppearanceRule(558, 558, 106),
                AppearanceRule(560, 560, 95),
                AppearanceRule(561, 561, 96),
                AppearanceRule(562, 562, 97),
                AppearanceRule(563, 563, 97),
                AppearanceRule(564, 564, 98),
                AppearanceRule(565, 565, 99),
                AppearanceRule(566, 566, 100),
                AppearanceRule(567, 567, 101),
                AppearanceRule(568, 568, 102),
                AppearanceRule(569, 569, 103),
                AppearanceRule(559, 559, 104),
                AppearanceRule(550, 553, 108),
                AppearanceRule(1100, 1509, 118)
            ),
            fallbackTable = 55
        ),
        86 to AppearanceOverride(
            rules = listOf(
                AppearanceRule(223, 223, 59),
                AppearanceRule(231, 231, 59)
            ),
            fallbackTable = 59
        )
    )

    fun resolve(race: Int, appearance: Int): MonsterActionSet? {
        if (appearance !in 0..65535) return null
        val override = appearanceOverrides[race]
        val tableId = if (override != null) {
            override.rules.firstOrNull { it.matches(appearance) }?.table ?: override.fallbackTable
        } else {
            raceToTable[race]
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
        val spec = actionSet.actions[action] ?: return null
        if (spec.frame <= 0 || frameInAction !in 0 until spec.frame) return null
        return spec.start + directionSlot * spec.directionStride + frameInAction
    }

    fun supportedTableIds(): Set<Int> = tables.keys
}

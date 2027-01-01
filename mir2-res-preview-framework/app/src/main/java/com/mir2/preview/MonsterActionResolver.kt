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
 * Original-client monster action mapping, used only where the anniversary Android
 * port has no corresponding monster action table. Inputs follow GetRaceByPM(race, Appr).
 * Source: lzxsz/MIR2 GameOfMir/MirClient/Actor.pas,
 * commit 98711dad31567d9a7e272956f6c5a2487000848.
 *
 * Direction conversion from server-facing values to the original 8-slot direction
 * index is intentionally not performed here. Callers must not pass an unverified
 * 0..3 direction directly as an 8-way slot.
 */
object MonsterActionResolver {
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
            MonsterAction.CRITICAL to MonsterActionSpec(0, 0, 0, 0L, 0),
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
        )
    )

    private val raceToTable = mapOf(
        9 to 9,
        10 to 10,
        11 to 11,
        12 to 12,
        13 to 14,
        14 to 14,
        15 to 15,
        16 to 16,
        17 to 14,
        18 to 14,
        19 to 19,
        20 to 19,
        21 to 19,
        22 to 15,
        23 to 14,
        24 to 12,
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
        45 to 19,
        47 to 22,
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
        85 to 45,
        86 to 45,
        87 to 45,
        88 to 45,
        89 to 45,
        90 to 30,
        98 to 27,
        99 to 26
    )

    private val race50AppearanceToTable = mapOf(
        23 to 36,
        24 to 37,
        25 to 37,
        26 to 35,
        27 to 37,
        28 to 35,
        29 to 35,
        30 to 35,
        31 to 35,
        32 to 37,
        33 to 35,
        34 to 35,
        35 to 41,
        36 to 41,
        37 to 41,
        38 to 41,
        39 to 41,
        40 to 41,
        41 to 41,
        42 to 46,
        43 to 46,
        44 to 46,
        45 to 46,
        46 to 46,
        47 to 46,
        48 to 41,
        49 to 41,
        50 to 41,
        51 to 35,
        52 to 41,
        53 to 41
    )

    fun resolve(race: Int, appearance: Int): MonsterActionSet? {
        val tableId = if (race == 50) race50AppearanceToTable[appearance] ?: 35
            else raceToTable[race] ?: return null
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
}

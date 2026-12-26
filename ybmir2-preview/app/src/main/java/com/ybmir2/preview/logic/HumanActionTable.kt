package com.ybmir2.preview.logic

/**
 * Built-in Hum action table transcribed from Delphi
 * GameOfMir/MirClient/Actor.pas at commit
 * 98711dad31567d9a7e272956f6c5a2487000848.
 *
 * Values are kept verbatim: start, frame, skip, ftime, usetick.
 * Actor.pas does not declare per-action loop flags; loop defaults are therefore
 * false here (not source-derived), and the preview UI may explicitly enable looping.
 * Directional sequences are generated separately by ActionSequenceBuilder.
 */
object HumanActionTable {
    val actions: List<DirectionalActionDef> = listOf(
        DirectionalActionDef("站立", 0, 4, 4, 200, false, usesTick = 0),
        DirectionalActionDef("行走", 64, 6, 2, 90, false, usesTick = 2),
        DirectionalActionDef("跑步", 128, 6, 2, 120, false, usesTick = 3),
        DirectionalActionDef("左冲", 128, 3, 5, 120, false, usesTick = 3),
        DirectionalActionDef("右冲", 131, 3, 5, 120, false, usesTick = 3),
        DirectionalActionDef("战斗姿态", 192, 1, 0, 200, false, usesTick = 0),
        DirectionalActionDef("普通攻击", 200, 6, 2, 85, false, usesTick = 0),
        DirectionalActionDef("重击", 264, 6, 2, 90, false, usesTick = 0),
        DirectionalActionDef("强力攻击", 328, 8, 0, 70, false, usesTick = 0),
        DirectionalActionDef("烈火蓄力", 192, 6, 4, 70, false, usesTick = 0),
        DirectionalActionDef("施法", 392, 6, 2, 60, false, usesTick = 0),
        DirectionalActionDef("坐下", 456, 2, 0, 300, false, usesTick = 0),
        DirectionalActionDef("受击", 472, 3, 5, 70, false, usesTick = 0),
        DirectionalActionDef("死亡", 536, 4, 4, 120, false, usesTick = 0)
    )

    fun buildAllDirections(): List<BuiltActionSequence> =
        ActionSequenceBuilder.allDirections(actions)
}

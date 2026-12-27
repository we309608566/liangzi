package com.ybmir2.preview.logic

/**
 * Source-backed routing metadata for the non-static branches of
 * TPlayScene.NewMagic in lzxsz/MIR2 @ 98711dad31567d9a7e272956f6c5a2487000848.
 *
 * This is deliberately a dispatch description, not a playable animation:
 * movement, target tracking, hit transitions, constructor clocks and draw
 * passes must be implemented from the corresponding Delphi subclasses.
 */
enum class DelphiMagicRuntimeKind {
    NO_EFFECT,
    FIRE_GUN,
    THUNDER,
    LIGHTING_THUNDER,
    EXPLO_BUJAUK,
    BUJAUK_GROUND,
    MONSTER_TARGET_EFFECT,
    FLYING_BUG
}

enum class DelphiMagicTargetMode {
    NONE,
    FIXED_MAP_POINT,
    TRACK_ACTOR,
    PROJECTILE_TRACK_ACTOR,
    GROUND_MAP_EFFECT
}

data class DelphiMagicDispatch(
    val effectType: Int,
    val effectNumber: Int?,
    val runtimeKind: DelphiMagicRuntimeKind,
    val libraryKey: String?,
    val initialFrameBase: Int?,
    val explosionFrameBase: Int? = null,
    val explosionLibraryKey: String? = null,
    /** Frames in the initial projectile/primary phase, when explicitly set by the source. */
    val initialFrameCount: Int? = null,
    /** Frames in the fixed explosion/impact phase, when explicitly set by the source. */
    val explosionFrameCount: Int? = null,
    val frameTimeMs: Int? = null,
    val trailNodeCount: Int? = null,
    /** Fire-gun emission stops after this interval; trail fade-out continues afterward. */
    val emissionDurationMs: Int? = null,
    val targetMode: DelphiMagicTargetMode,
    val light: Int? = null
)

object DelphiMagicDispatchTable {
    // Ordinals follow the TMagicType declaration in magiceff.pas:
    // mtFireWind=4, mtFireGun=5, mtLightingThunder=6, mtThunder=7,
    // mtExploBujauk=8, mtBujaukGroundEffect=9, mt13=13, mt14=14, mt15=15.
    private const val MT_FIRE_WIND = 4
    private const val MT_FIRE_GUN = 5
    private const val MT_LIGHTING_THUNDER = 6
    private const val MT_THUNDER = 7
    private const val MT_EXPLO_BUJAUK = 8
    private const val MT_BUJAUK_GROUND = 9
    private const val MT_MONSTER_EFFECT = 13
    private const val MT_THUNDER_ALT = 14
    private const val MT_FLYING_BUG = 15

    fun resolve(effectType: Int, effectNumber: Int): DelphiMagicDispatch? {
        if (effectNumber < 0) return null
        return when (effectType) {
            MT_FIRE_WIND -> DelphiMagicDispatch(
                effectType, effectNumber, DelphiMagicRuntimeKind.NO_EFFECT,
                null, null, targetMode = DelphiMagicTargetMode.NONE
            )
            MT_FIRE_GUN -> DelphiMagicDispatch(
                effectType, effectNumber, DelphiMagicRuntimeKind.FIRE_GUN,
                "Magic", 930, frameTimeMs = 50, trailNodeCount = 6,
                emissionDurationMs = 800,
                targetMode = DelphiMagicTargetMode.FIXED_MAP_POINT
            )
            MT_THUNDER -> DelphiMagicDispatch(
                effectType, effectNumber, DelphiMagicRuntimeKind.THUNDER,
                "Magic2", 10, explosionFrameCount = 6, frameTimeMs = 50,
                targetMode = DelphiMagicTargetMode.FIXED_MAP_POINT
            )
            MT_LIGHTING_THUNDER -> DelphiMagicDispatch(
                effectType, effectNumber, DelphiMagicRuntimeKind.LIGHTING_THUNDER,
                "Magic", 970, explosionFrameCount = 10, frameTimeMs = 50,
                targetMode = DelphiMagicTargetMode.TRACK_ACTOR
            )
            MT_EXPLO_BUJAUK -> when (effectNumber) {
                10 -> DelphiMagicDispatch(
                    effectType, effectNumber, DelphiMagicRuntimeKind.EXPLO_BUJAUK,
                    "Magic", 1160, explosionFrameBase = 1360,
                    initialFrameCount = 3, explosionFrameCount = 10, frameTimeMs = 50,
                    targetMode = DelphiMagicTargetMode.TRACK_ACTOR
                )
                17 -> DelphiMagicDispatch(
                    effectType, effectNumber, DelphiMagicRuntimeKind.EXPLO_BUJAUK,
                    "Magic", 1160, explosionFrameBase = 1540,
                    initialFrameCount = 3, explosionFrameCount = 10, frameTimeMs = 50,
                    targetMode = DelphiMagicTargetMode.TRACK_ACTOR
                )
                else -> null
            }
            MT_BUJAUK_GROUND -> when (effectNumber) {
                11, 12 -> DelphiMagicDispatch(
                    effectType, effectNumber, DelphiMagicRuntimeKind.BUJAUK_GROUND,
                    "Magic", 1160, initialFrameCount = 3, explosionFrameCount = 16, frameTimeMs = 50,
                    explosionFrameBase = if (effectNumber == 11) 1320 else 1340,
                    explosionLibraryKey = "Magic",
                    targetMode = DelphiMagicTargetMode.GROUND_MAP_EFFECT
                )
                46 -> DelphiMagicDispatch(
                    effectType, effectNumber, DelphiMagicRuntimeKind.BUJAUK_GROUND,
                    "Magic", 1160, initialFrameCount = 3, explosionFrameCount = 24, frameTimeMs = 50,
                    // DrawEff calls GetEffectBase(45, 0), switching the explosion to Magic2.
                    explosionFrameBase = 950,
                    explosionLibraryKey = "Magic2",
                    targetMode = DelphiMagicTargetMode.GROUND_MAP_EFFECT
                )
                else -> DelphiMagicDispatch(
                    effectType, effectNumber, DelphiMagicRuntimeKind.BUJAUK_GROUND,
                    "Magic", 1160,
                    targetMode = DelphiMagicTargetMode.GROUND_MAP_EFFECT
                )
            }
            MT_MONSTER_EFFECT -> when (effectNumber) {
                32 -> DelphiMagicDispatch(
                    effectType, effectNumber, DelphiMagicRuntimeKind.MONSTER_TARGET_EFFECT,
                    "Mon21", 3580, initialFrameCount = 20, frameTimeMs = 20, light = 3,
                    targetMode = DelphiMagicTargetMode.TRACK_ACTOR
                )
                37 -> DelphiMagicDispatch(
                    effectType, effectNumber, DelphiMagicRuntimeKind.MONSTER_TARGET_EFFECT,
                    "Mon22", 3520, initialFrameCount = 20, frameTimeMs = 20, light = 5,
                    targetMode = DelphiMagicTargetMode.TRACK_ACTOR
                )
                else -> null
            }
            MT_THUNDER_ALT -> DelphiMagicDispatch(
                effectType, effectNumber, DelphiMagicRuntimeKind.THUNDER,
                "Magic2", 140, explosionFrameCount = 10, frameTimeMs = 50,
                targetMode = DelphiMagicTargetMode.FIXED_MAP_POINT
            )
            MT_FLYING_BUG -> DelphiMagicDispatch(
                effectType, effectNumber, DelphiMagicRuntimeKind.FLYING_BUG,
                "Magic", null,
                targetMode = DelphiMagicTargetMode.PROJECTILE_TRACK_ACTOR
            )
            else -> null
        }
    }
}

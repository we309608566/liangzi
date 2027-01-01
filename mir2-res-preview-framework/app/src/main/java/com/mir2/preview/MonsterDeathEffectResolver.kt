package com.mir2.preview

data class MonsterDeathEffect(
    val effect: FixedMagicEffectSpec,
    val actorRace: Int
)

/**
 * Actor-class-specific death overlays from the original client:
 * PlayScn.NewActor maps Race 36 to TExplosionSpider and Race 37 to TFlyingSpider.
 * TExplosionSpider loads WMon14Img frame 730 + effectOffset and uses the
 * current ActDie frame count/time. TFlyingSpider creates a fixed-position
 * WMon12Img effect at frame 1420, 20 frames, using the current ActDie ftime.
 */
object MonsterDeathEffectResolver {
    fun resolve(race: Int, dieAction: MonsterActionSpec?): MonsterDeathEffect? {
        if (dieAction == null || dieAction.frame <= 0 || dieAction.ftimeMs <= 0L) return null
        val source = ActionSource.ORIGINAL_CLIENT_SOURCE
        val effect = when (race) {
            // AxeMon.TExplosionSpider.LoadSurface / CalcActorFrame.
            36 -> FixedMagicEffectSpec(
                library = MagicLibrary.MONSTER14,
                frameStart = 730,
                frameCount = dieAction.frame,
                frameTimeMs = dieAction.ftimeMs,
                alphaBlend = true,
                source = source
            )
            // AxeMon.TFlyingSpider.CalcActorFrame creates TNormalDrawEffect(..., True).
            // TNormalDrawEffect.DrawEff subtracts UNITX/2=24 and UNITY/2=16.
            37 -> FixedMagicEffectSpec(
                library = MagicLibrary.MONSTER12,
                frameStart = 1420,
                frameCount = 20,
                frameTimeMs = dieAction.ftimeMs,
                alphaBlend = true,
                source = source,
                drawOffsetX = -24,
                drawOffsetY = -16
            )
            else -> return null
        }
        return MonsterDeathEffect(effect, race)
    }
}

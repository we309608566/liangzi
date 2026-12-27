package com.ybmir2.preview.logic

/**
 * Projection of one row from the server-side Paradox Magic table.
 *
 * `magicId` identifies the server skill; `effectType` and `effectNumber`
 * select the client effect implementation. `delayMs` is the server skill
 * cooldown/delay field and must not be used as an animation frame interval.
 */
data class ServerMagicRecord(
    val magicId: Int,
    val name: String,
    val effectType: Int,
    val effectNumber: Int,
    val delayMs: Int
)

/**
 * A fixed-position animation mapping confirmed by the pinned Delphi client's
 * active NewMagic/TMagicEff branches. The caller supplies EffectType and
 * EffectNumber from an imported server record; this catalog does not claim
 * that every possible pair is present in a particular Magic.DB deployment.
 *
 * `layer` is intentionally absent: the source evidence gathered so far does
 * not establish a numeric mapping into this previewer's internal layer order.
 */
data class MagicAnimationMapping(
    val effectType: Int,
    val effectNumber: Int,
    val wilAssetKey: String,
    val startIndex: Int,
    val frameCount: Int,
    val frameTimeMs: Int,
    val loop: Boolean = false
) {
    init {
        require(effectType >= 0)
        require(effectNumber >= 0)
        require(wilAssetKey.isNotBlank())
        require(startIndex >= 0)
        require(frameCount > 0)
        require(frameTimeMs > 0)
    }
}

/**
 * Narrow, evidence-backed subset of the original Magic effect table.
 *
 * Sources:
 * - we309608566/mir2: mirserver/Mud2/DB/Magic.DB (Magic table rows)
 * - lzxsz/MIR2 @ 98711dad31567d9a7e272956f6c5a2487000848:
 *   GameOfMir/Client/PlayScn.pas, TPlayScene.NewMagic
 *   GameOfMir/Client/magiceff.pas, GetEffectBase / TMagicEff.Create / TThuderEffect
 *
 * Only branches whose active code fixes the effect at the requested map
 * coordinate are included. Target-following and moving effects are excluded.
 */
object MagicAnimationCatalog {
    private const val MT_EXPLOSION = 2
    private const val MT_THUNDER = 7

    private fun explosionLibrary(effectNumber: Int): String {
        // NewMagic passes magnumb - 1 to GetEffectBase(mag, 0, ...).
        return checkNotNull(DelphiMagicLibrarySelector.select(effectNumber - 1, 0))
    }

    private val mappings = listOf(
        // NewMagic mtExplosion: TargetActor := nil; library selected by GetEffectBase.
        MagicAnimationMapping(MT_EXPLOSION, 21, explosionLibrary(21), 1660, 20, 80),
        MagicAnimationMapping(MT_EXPLOSION, 27, explosionLibrary(27), 1800, 10, 80),
        MagicAnimationMapping(MT_EXPLOSION, 31, explosionLibrary(31), 3850, 20, 80),

        // Effect 45/47: NewMagic overrides the frame base; GetEffectBase
        // selects Magic2 for indexes 44/46 (EffectNumber - 1).
        MagicAnimationMapping(MT_EXPLOSION, 45, explosionLibrary(45), 920, 20, 100),
        MagicAnimationMapping(MT_EXPLOSION, 47, explosionLibrary(47), 1010, 20, 100),
        // Additional fixed-coordinate cases from NewMagic's active mtExplosion branches.
        MagicAnimationMapping(MT_EXPLOSION, 40, explosionLibrary(40), 620, 20, 100),
        MagicAnimationMapping(MT_EXPLOSION, 48, explosionLibrary(48), 1060, 40, 50),
        MagicAnimationMapping(MT_EXPLOSION, 49, explosionLibrary(49), 1110, 10, 100),

        // mtThunder creates TThuderEffect at the supplied map coordinate,
        // sets six frames, and explicitly selects g_WMagic2Images.
        MagicAnimationMapping(MT_THUNDER, 9, "Magic2", 10, 6, 50)
    )

    private val byEffect = mappings.associateBy { it.effectType to it.effectNumber }

    /** Resolves by the server's effect pair, never by MagID or Delay. */
    fun resolve(record: ServerMagicRecord): MagicAnimationMapping? {
        if (record.magicId <= 0 || record.name.isBlank()) return null
        return byEffect[record.effectType to record.effectNumber]
    }

    /**
     * Builds an isolated-canvas preview definition only for fixed-position
     * effects with verified frame metadata. Layer 0 is a neutral isolated
     * preview sort key, not a claim about Delphi's in-world layer number.
     */
    fun toPreviewDef(record: ServerMagicRecord): MagicDef? {
        val mapping = resolve(record) ?: return null
        return MagicDef(
            magicId = record.magicId,
            name = record.name,
            wilAssetKey = mapping.wilAssetKey,
            startIndex = mapping.startIndex,
            frameCount = mapping.frameCount,
            frameTimeMs = mapping.frameTimeMs,
            loop = mapping.loop,
            layer = 0
        )
    }

    fun all(): List<MagicAnimationMapping> = mappings.toList()
}

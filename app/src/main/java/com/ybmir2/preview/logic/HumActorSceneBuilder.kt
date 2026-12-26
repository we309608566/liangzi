package com.ybmir2.preview.logic

/**
 * Builds the base body/hair/weapon draw list for one Hum actor.
 *
 * This class does not guess which on-disk WIL file corresponds to a Delphi
 * global library. The caller supplies an explicit libraryKey -> native ID map.
 * A missing key is reported and never silently redirected to another library.
 */
object HumActorSceneBuilder {
    data class Actor(
        val dress: Int,
        val sex: Int,
        val currentFrame: Int,
        val weapon: Int,
        val hairFeature: Int,
        val hairImageCount: Int,
        val weaponHidden: Boolean = false,
        val weaponGlimmerPresent: Boolean = false
    )

    data class Part(
        val libraryId: Int,
        val libraryKey: String,
        val frameIndex: Int,
        val layer: HumLayerComposition.Layer
    )

    data class Result(
        val parts: List<Part>,
        val missingLibraryKeys: Set<String>
    )

    fun build(actor: Actor, libraryIds: Map<String, Int>): Result {
        val body = HumResourceLookup.body(actor.dress, actor.sex, actor.currentFrame)
        val hair = HumResourceLookup.hair(
            actor.hairFeature, actor.sex, actor.currentFrame, actor.hairImageCount
        )
        val weapon = if (actor.weapon >= 2 && !actor.weaponHidden) {
            HumResourceLookup.weapon(actor.weapon, actor.sex, actor.currentFrame)
        } else null

        val layers = HumLayerComposition.resolveForFrame(
            sex = actor.sex,
            currentFrame = actor.currentFrame,
            bodyPresent = true,
            hairPresent = hair != null,
            weaponPresent = weapon != null,
            weaponHidden = actor.weaponHidden,
            weaponGlimmerPresent = actor.weaponGlimmerPresent
        )

        val refs = mutableMapOf<HumLayerComposition.Layer, HumResourceLookup.FrameRef>()
        refs[HumLayerComposition.Layer.BODY] = body
        if (hair != null) refs[HumLayerComposition.Layer.HAIR] = hair
        if (weapon != null) {
            val weaponLayer = if (WorderTable.order(actor.sex, actor.currentFrame) == 0) {
                HumLayerComposition.Layer.BACK_WEAPON
            } else {
                HumLayerComposition.Layer.FRONT_WEAPON
            }
            refs[weaponLayer] = weapon
            if (actor.weaponGlimmerPresent) refs[HumLayerComposition.Layer.WEAPON_GLIMMER] = weapon
        }

        val missing = linkedSetOf<String>()
        val parts = mutableListOf<Part>()
        for (layer in layers) {
            val ref = refs[layer] ?: continue
            val libraryId = libraryIds[ref.libraryKey]
            if (libraryId == null || libraryId < 0) {
                missing += ref.libraryKey
            } else {
                parts += Part(libraryId, ref.libraryKey, ref.frameIndex, layer)
            }
        }
        return Result(parts, missing)
    }
}

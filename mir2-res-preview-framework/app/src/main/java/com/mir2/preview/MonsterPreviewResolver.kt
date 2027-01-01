package com.mir2.preview

data class MonsterPreviewSpec(
    val race: Int,
    val appearance: Int,
    val libraryName: String,
    val action: MonsterAction,
    val directionSlot: Int,
    val frameStart: Int,
    val frameCount: Int,
    val frameTimeMs: Long,
    val source: ActionSource
)

/** Combines the original Race->MA and Appr->WIL/offset lookups for local playback. */
object MonsterPreviewResolver {
    fun resolve(
        race: Int,
        appearance: Int,
        action: MonsterAction,
        directionSlot: Int
    ): MonsterPreviewSpec? {
        // Race 50 is handled by TNpcActor/GetNpcOffset, not the monster body path.
        if (race == 50 || directionSlot !in 0..7) return null
        val asset = MonsterAssetResolver.resolve(appearance) ?: return null
        val libraryName = asset.libraryName ?: "Monster${asset.unitIndex}"
        val actionSet = MonsterActionResolver.resolve(race, appearance) ?: return null
        val actionSpec = actionSet.actions[action] ?: return null
        if (actionSpec.frame <= 0 || actionSpec.ftimeMs <= 0L) return null
        val relativeStart = MonsterActionResolver.frameIndex(actionSet, action, directionSlot, 0) ?: return null
        return MonsterPreviewSpec(
            race = race,
            appearance = appearance,
            libraryName = libraryName,
            action = action,
            directionSlot = directionSlot,
            frameStart = asset.frameOffset + relativeStart,
            frameCount = actionSpec.frame,
            frameTimeMs = actionSpec.ftimeMs,
            source = ActionSource.ANNIVERSARY_CLIENT_SOURCE
        )
    }
}

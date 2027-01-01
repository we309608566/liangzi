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
    val actionSource: ActionSource,
    val assetSource: ActionSource
)

/** Combines original-client Race->MA and Appr->component/offset lookups for local playback. */
object MonsterPreviewResolver {
    fun resolve(
        race: Int,
        appearance: Int,
        action: MonsterAction,
        directionSlot: Int
    ): MonsterPreviewSpec? {
        if (race == 50 || directionSlot !in 0..7) return null
        val asset = MonsterAssetResolver.resolve(appearance) ?: return null
        val libraryName = asset.libraryName ?: return null
        val actionSet = MonsterActionResolver.resolve(race, appearance) ?: return null
        val sourceAction = if (action == MonsterAction.DIE_FINAL) MonsterAction.DIE else action
        val actionSpec = actionSet.actions[sourceAction] ?: return null
        val immediateSingleSkeleton = action == MonsterAction.DEATH &&
            actionSpec.frame == 1 && actionSpec.ftimeMs == 0L
        if (actionSpec.frame <= 0 || (actionSpec.ftimeMs <= 0L && !immediateSingleSkeleton)) return null
        val relativeStart = MonsterActionResolver.frameIndex(actionSet, action, directionSlot, 0) ?: return null
        return MonsterPreviewSpec(
            race = race,
            appearance = appearance,
            libraryName = libraryName,
            action = action,
            directionSlot = directionSlot,
            frameStart = asset.frameOffset + relativeStart,
            frameCount = if (action == MonsterAction.DIE_FINAL || immediateSingleSkeleton) 1 else actionSpec.frame,
            frameTimeMs = actionSpec.ftimeMs,
            actionSource = ActionSource.ORIGINAL_CLIENT_SOURCE,
            assetSource = asset.source
        )
    }
}

package com.ybmir2.preview.logic

import com.ybmir2.preview.jni.NativeSpriteBridge

/** Independent Magic draw command; assetKey is resolved by the sprite library registry. */
data class MagicDrawCmd(
    val assetKey: String,
    val spriteIndex: Int,
    val drawX: Int,
    val drawY: Int,
    val layer: Int
)

/**
 * Thin JNI adapter for HumActorSceneBuilder output.
 *
 * Magic collection is deliberately separate from the Hum part list: Magic is a
 * scene entity, not a HumSpellCastRuntime attachment.
 */
object HumActorSceneRenderer {
    // Delphi Grobal2.pas: UNITX=48, UNITY=32, HALFX=24, HALFY=16.
    private const val MAGIC_HALF_UNIT_X = 24f
    private const val MAGIC_HALF_UNIT_Y = 16f

    private data class FrameKey(val libraryId: Int, val frameIndex: Int)

    private var pinnedFrames: Set<FrameKey> = emptySet()
    private var pinnedMagicFrames: Set<FrameKey> = emptySet()

    fun invalidate() {
        pinnedFrames = emptySet()
        pinnedMagicFrames = emptySet()
    }

    fun canRender(scene: HumActorSceneBuilder.Result): Boolean =
        scene.parts.any { it.layer == HumLayerComposition.Layer.BODY }

    /** Collect all independent Magic entities and order them at scene level. */
    fun collectMagicDrawList(): List<MagicDrawCmd> =
        MagicEntityManager.getRenderList()
            .map { entity ->
                MagicDrawCmd(
                    assetKey = entity.def.wilAssetKey,
                    spriteIndex = entity.getCurrentSpriteIndex(),
                    drawX = entity.x,
                    drawY = entity.y,
                    layer = entity.def.layer
                )
            }
            .sortedWith(compareBy<MagicDrawCmd> { it.layer }.thenBy { it.drawY }.thenBy { it.drawX })

    internal fun buildMagicOffsets(
        commands: List<MagicDrawCmd>,
        anchorX: Float,
        anchorY: Float
    ): FloatArray = FloatArray(commands.size * 2) { index ->
        val cmd = commands[index / 2]
        if (index % 2 == 0) cmd.drawX - anchorX - MAGIC_HALF_UNIT_X
        else cmd.drawY - anchorY - MAGIC_HALF_UNIT_Y
    }

    private fun releaseFrames(frames: Set<FrameKey>) {
        for ((libraryId, entries) in frames.groupBy { it.libraryId }) {
            NativeSpriteBridge.nativeReleaseLibraryFrames(
                libraryId, entries.map { it.frameIndex }.toIntArray()
            )
        }
    }

    fun render(
        scene: HumActorSceneBuilder.Result,
        anchorX: Float,
        anchorY: Float
    ): Boolean {
        if (!canRender(scene)) {
            releaseFrames(pinnedFrames)
            pinnedFrames = emptySet()
            releaseFrames(pinnedMagicFrames)
            pinnedMagicFrames = emptySet()
            return false
        }

        val requested = scene.parts.mapTo(linkedSetOf()) {
            FrameKey(it.libraryId, it.frameIndex)
        }
        val toLoad = requested - pinnedFrames
        val loaded = linkedSetOf<FrameKey>()
        for ((libraryId, entries) in toLoad.groupBy { it.libraryId }) {
            val frames = entries.map { it.frameIndex }.toIntArray()
            if (NativeSpriteBridge.nativePreloadLibraryFrames(libraryId, frames)) {
                loaded.addAll(entries)
            }
        }

        val nextPinned = pinnedFrames.intersect(requested) + loaded
        releaseFrames(pinnedFrames - nextPinned)
        pinnedFrames = nextPinned

        val parts = scene.parts
        val actorRendered = NativeSpriteBridge.nativeRenderLibraryScene(
            libraryIds = parts.map { it.libraryId }.toIntArray(),
            frameIndices = parts.map { it.frameIndex }.toIntArray(),
            offsetsXY = FloatArray(parts.size * 2),
            anchorX = anchorX,
            anchorY = anchorY
        )
        if (!actorRendered) return false
        renderMagicPass(collectMagicDrawList(), anchorX, anchorY)
        return true
    }

    /** Draw Magic entities on an otherwise empty preview canvas. */
    fun renderMagicOnly(anchorX: Float, anchorY: Float) {
        NativeSpriteBridge.nativeClear()
        renderMagicPass(collectMagicDrawList(), anchorX, anchorY)
    }

    /**
     * Independent scene pass. Commands are pre-sorted by layer/Y/X in Kotlin.
     * It is deliberately not appended to the Hum part array or spell runtime.
     */
    private fun renderMagicPass(
        commands: List<MagicDrawCmd>,
        anchorX: Float,
        anchorY: Float
    ) {
        val resolved = commands.mapNotNull { cmd ->
            val libraryId = HumLibraryRegistry.resolveMagicAssetKey(cmd.assetKey) ?: return@mapNotNull null
            Triple(cmd, libraryId, FrameKey(libraryId, cmd.spriteIndex))
        }
        val requested = resolved.mapTo(linkedSetOf()) { it.third }
        val toLoad = requested - pinnedMagicFrames
        val loaded = linkedSetOf<FrameKey>()
        for ((libraryId, entries) in toLoad.groupBy { it.libraryId }) {
            if (NativeSpriteBridge.nativePreloadLibraryFrames(
                    libraryId, entries.map { it.frameIndex }.toIntArray()
                )
            ) loaded.addAll(entries)
        }
        val nextPinned = pinnedMagicFrames.intersect(requested) + loaded
        releaseFrames(pinnedMagicFrames - nextPinned)
        pinnedMagicFrames = nextPinned

        val drawable = resolved.filter { it.third in pinnedMagicFrames }
        if (drawable.isEmpty()) return
        NativeSpriteBridge.nativeRenderMagicScene(
            libraryIds = drawable.map { it.second }.toIntArray(),
            frameIndices = drawable.map { it.first.spriteIndex }.toIntArray(),
            offsetsXY = buildMagicOffsets(
                drawable.map { it.first }, anchorX, anchorY
            ),
            anchorX = anchorX,
            anchorY = anchorY
        )
    }
}

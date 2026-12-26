package com.ybmir2.preview.logic

import com.ybmir2.preview.jni.NativeSpriteBridge

/**
 * Thin JNI adapter for HumActorSceneBuilder output.
 *
 * render() is called only from GLSurfaceView's renderer thread. It pins the
 * actor's current body-part textures for the duration of that frame and releases
 * the previous frame's pins after the new set has been prepared.
 */
object HumActorSceneRenderer {
    private data class FrameKey(val libraryId: Int, val frameIndex: Int)

    private var pinnedFrames: Set<FrameKey> = emptySet()

    /** Call after the GL canvas has discarded all textures (surface/context reset). */
    fun invalidate() {
        pinnedFrames = emptySet()
    }

    /** A base body is mandatory; unavailable optional parts do not suppress it. */
    fun canRender(scene: HumActorSceneBuilder.Result): Boolean =
        scene.parts.any { it.layer == HumLayerComposition.Layer.BODY }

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
        return NativeSpriteBridge.nativeRenderLibraryScene(
            libraryIds = parts.map { it.libraryId }.toIntArray(),
            frameIndices = parts.map { it.frameIndex }.toIntArray(),
            offsetsXY = FloatArray(parts.size * 2),
            anchorX = anchorX,
            anchorY = anchorY
        )
    }
}

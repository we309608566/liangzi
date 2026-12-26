package com.ybmir2.preview.logic

import com.ybmir2.preview.jni.NativeSpriteBridge

/**
 * Thin JNI adapter for HumActorSceneBuilder output.
 *
 * Call render only from GLSurfaceView's renderer thread. Library parsers must
 * already be opened with the IDs carried by the scene parts.
 */
object HumActorSceneRenderer {
    fun render(
        scene: HumActorSceneBuilder.Result,
        anchorX: Float,
        anchorY: Float
    ): Boolean {
        if (scene.parts.isEmpty() || scene.missingLibraryKeys.isNotEmpty()) return false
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

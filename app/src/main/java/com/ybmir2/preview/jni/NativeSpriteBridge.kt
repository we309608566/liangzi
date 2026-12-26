package com.ybmir2.preview.jni

object NativeSpriteBridge {
    init { System.loadLibrary("ybmir2preview") }
    external fun nativeOpen(wilPath: String, wixPath: String): Boolean
    external fun nativeImageCount(): Int
    external fun nativeLastError(): String
    external fun nativeDecodeAndRender(index: Int, anchorX: Float, anchorY: Float): Boolean
    external fun nativeRenderScene(frameIndices: IntArray, offsetsXY: FloatArray, anchorX: Float, anchorY: Float): Boolean
    external fun nativePreloadFrames(indices: IntArray): Boolean
    external fun nativeReleaseFrames(indices: IntArray)
    external fun nativeSurfaceCreated()
    external fun nativeSurfaceChanged(width: Int, height: Int)
    external fun nativeResetTextures()
    external fun nativeClear()
}

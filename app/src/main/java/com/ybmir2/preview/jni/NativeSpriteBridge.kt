package com.ybmir2.preview.jni

object NativeSpriteBridge {
    init { System.loadLibrary("ybmir2preview") }
    external fun nativeOpen(wilPath: String, wixPath: String): Boolean
    external fun nativeImageCount(): Int
    external fun nativeOpenLibrary(libraryId: Int, wilPath: String, wixPath: String): Boolean
    external fun nativeLibraryImageCount(libraryId: Int): Int
    external fun nativeCloseLibrary(libraryId: Int)
    external fun nativeReleaseLibraryTextures(libraryId: Int)
    external fun nativePreloadLibraryFrames(libraryId: Int, indices: IntArray): Boolean
    external fun nativeReleaseLibraryFrames(libraryId: Int, indices: IntArray)
    external fun nativeRenderLibraryScene(libraryIds: IntArray, frameIndices: IntArray, offsetsXY: FloatArray, anchorX: Float, anchorY: Float): Boolean
    external fun nativeRenderMagicScene(libraryIds: IntArray, frameIndices: IntArray, offsetsXY: FloatArray, anchorX: Float, anchorY: Float): Boolean
    external fun nativeRenderCombinedScene(libraryIds: IntArray, frameIndices: IntArray, offsetsXY: FloatArray, layerOrders: IntArray, sortYs: FloatArray, anchorX: Float, anchorY: Float): Boolean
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

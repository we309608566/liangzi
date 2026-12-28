package com.ybmir2.preview.jni

object NativeSpriteBridge {
    init { System.loadLibrary("ybmir2preview") }
    external fun nativeVersion(): Int
}

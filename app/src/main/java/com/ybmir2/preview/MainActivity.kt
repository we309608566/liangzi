package com.ybmir2.preview
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.ybmir2.preview.jni.NativeSpriteBridge
class MainActivity : AppCompatActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  setContentView(R.layout.activity_main)
  NativeSpriteBridge.nativeVersion()
 }
}

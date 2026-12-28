package com.ybmir2.preview

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.ybmir2.preview.jni.NativeSpriteBridge
import com.ybmir2.preview.logic.AssetFileManager
import com.ybmir2.preview.resource.FrameGroupIndex

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        val native = runCatching { NativeSpriteBridge.nativeVersion() }.getOrDefault(-1)
        val files = AssetFileManager().listWilFiles()
        val status = if (files.isEmpty()) "未找到 WIL 文件：/storage/emulated/0/mir2/data/"
            else "发现 ${files.size} 个 WIL 文件；帧组映射尚未核验，暂不生成虚假动画组。"
        findViewById<TextView>(R.id.statusText)?.text = "Native: $native\n$status"
        // The parser and renderer are stubs in this baseline; no real sprite playback is claimed.
        files.forEach { FrameGroupIndex.buildIndexForWil(it) }
    }
}

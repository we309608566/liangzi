package com.mir2.preview
import android.app.Activity
import android.os.Bundle
import android.os.Environment
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.TextView
class MainActivity : Activity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val view = TextView(this).apply { textSize=16f; setPadding(24,32,24,24) }
  setContentView(view)
  if (android.os.Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
   view.text = "请授予全部文件访问权限，以扫描 /storage/emulated/0/mir2/Data"
   startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + packageName)))
  } else {
   val data = java.io.File("/storage/emulated/0/mir2/Data")
   val dbs = listOf("Monster.DB","Magic.DB").filter { java.io.File(data,it).isFile }
   view.text = "Mir2 资源预览器\nData目录：" + (if (data.isDirectory) "存在" else "不存在") +
    "\n可选服务端DBF：" + (if (dbs.isEmpty()) "未发现，跳过" else dbs.joinToString()) +
    "\n\nWIL、动作时序和渲染模块尚未实现；未知原版规则不会猜测。"
  }
 }
}

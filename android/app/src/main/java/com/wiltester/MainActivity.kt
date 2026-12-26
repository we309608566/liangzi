package com.wiltester

import android.app.Activity
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.MotionEvent
import android.util.TypedValue
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import com.wiltester.mobile.EbitenView
import go.Seq
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

class MainActivity : Activity() {
    private var gameView: EbitenView? = null
    private var importStatusView: TextView? = null
    private val pickResourcesRequest = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Seq.setContext(applicationContext)
        createGameView()
    }

    private fun createGameView() {
        if (gameView != null || isFinishing) return
        val view = EbitenView(this)
        gameView = view
        val root = FrameLayout(this)
        root.addView(view, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        val importButton = TextView(this).apply {
            text = "选择 WIL/WIX"
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setBackgroundColor(android.graphics.Color.rgb(65, 72, 82))
            isClickable = true
            setOnClickListener { openResourcePicker() }
        }
        val importParams = FrameLayout.LayoutParams(112, 42, Gravity.TOP or Gravity.LEFT)
        importParams.leftMargin = 12
        importParams.topMargin = 12
        root.addView(importButton, importParams)
        val statusView = TextView(this).apply {
            text = "请选择成对的 .wil 和 .wix 文件"
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(android.graphics.Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setBackgroundColor(android.graphics.Color.rgb(38, 43, 50))
            setPadding(8, 0, 8, 0)
        }
        val statusParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, 32, Gravity.TOP or Gravity.RIGHT
        )
        statusParams.topMargin = 16
        statusParams.rightMargin = 12
        importStatusView = statusView
        root.addView(statusView, statusParams)
        addChineseControls(root, view)
        setContentView(root)
    }

    private fun openResourcePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("*/*"))
        }
        startActivityForResult(intent, pickResourcesRequest)
    }

    @Deprecated("Deprecated in Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != pickResourcesRequest || resultCode != RESULT_OK || data == null) return
        val selected = LinkedHashSet<Uri>()
        data.data?.let { selected.add(it) }
        data.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) selected.add(clip.getItemAt(i).uri)
        }
        if (selected.isEmpty()) {
            Toast.makeText(this, "没有选择文件", Toast.LENGTH_SHORT).show()
            return
        }
        importStatusView?.text = "正在导入 ${selected.size} 个文件…"
        Thread {
            val result = importSelectedFiles(selected.toList())
            runOnUiThread {
                importStatusView?.text = result
                Toast.makeText(this, result, Toast.LENGTH_LONG).show()
                // Only rescan after a successful import. A failed/cancelled import
                // must not trigger a misleading scan of the previous resource set.
                if (result.startsWith("已导入 ")) {
                    gameView?.let { dispatchGameTap(it, 30f, 29f) }
                }
            }
        }.start()
    }

    private fun importSelectedFiles(uris: List<Uri>): String {
        val externalRoot = getExternalFilesDir(null) ?: return "无法访问应用专属存储目录"
        val parent = File(externalRoot, "wiltester-resources")
        val staging = File(externalRoot, "wiltester-resources-importing")
        staging.deleteRecursively()
        if (!staging.mkdirs() && !staging.isDirectory) return "无法创建素材缓存目录"
        var copied = 0
        val names = HashSet<String>()
        try {
            for (uri in uris) {
                val name = queryDisplayName(uri) ?: continue
                val lower = name.lowercase(Locale.ROOT)
                if (!lower.endsWith(".wil") && !lower.endsWith(".wix")) continue
                val safeName = File(name).name
                if (!names.add(safeName.lowercase(Locale.ROOT))) {
                    return "文件名重复：$safeName，请分批选择不同目录中的素材"
                }
                val input = contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("无法读取 $safeName")
                input.use { source ->
                    FileOutputStream(File(staging, safeName)).use { output -> source.copyTo(output) }
                }
                copied++
            }
            if (copied == 0) return "未找到 .wil 或 .wix 文件"
            val hasWil = staging.listFiles()?.any { it.extension.equals("wil", true) } == true
            val hasWix = staging.listFiles()?.any { it.extension.equals("wix", true) } == true
            if (!hasWil || !hasWix) return "请选择至少一个 WIL 和一个 WIX 文件"
            // Replace the previous import transactionally: preserve the last
            // working resource set until the new staging directory is in place.
            val backup = File(externalRoot, "wiltester-resources-previous")
            backup.deleteRecursively()
            val hadPrevious = parent.exists()
            if (hadPrevious && !parent.renameTo(backup)) {
                throw IllegalStateException("无法暂存上一组素材")
            }
            if (!staging.renameTo(parent)) {
                if (hadPrevious) backup.renameTo(parent)
                throw IllegalStateException("无法提交素材缓存")
            }
            backup.deleteRecursively()
            return "已导入 $copied 个文件，正在扫描配对库"
        } catch (error: Exception) {
            return "素材导入失败：${error.message ?: error.javaClass.simpleName}"
        } finally {
            if (staging.exists()) staging.deleteRecursively()
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        var cursor: Cursor? = null
        return try {
            cursor = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
            } else null
        } finally {
            cursor?.close()
        }
    }

    private fun addChineseControls(root: FrameLayout, view: EbitenView) {
        val playback = arrayOf("上一帧", "下一帧", "复位", "播放", "循环", "速度+")
        val layers = arrayOf("加层", "删层", "帧-", "帧+", "层-", "层+")
        val libraries = arrayOf("库-", "库+", "速-", "速+", "起点+", "终点-")
        addControlRow(root, view, playback, 92)
        addControlRow(root, view, layers, 132)
        addControlRow(root, view, libraries, 172)
    }

    private fun addControlRow(root: FrameLayout, view: EbitenView, labels: Array<String>, top: Int) {
        labels.forEachIndexed { index, label ->
            if (label.isBlank()) return@forEachIndexed
            val left = 12 + index * 58
            val button = TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                setTextColor(android.graphics.Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 5f)
                includeFontPadding = false
                setBackgroundColor(android.graphics.Color.rgb(65, 72, 82))
                isClickable = true
                isFocusable = true
                setOnClickListener { dispatchGameTap(view, left + 27f, top + 17f) }
            }
            val params = FrameLayout.LayoutParams(54, 34, Gravity.TOP or Gravity.LEFT)
            params.leftMargin = left
            params.topMargin = top
            root.addView(button, params)
        }
    }

    private fun dispatchGameTap(view: EbitenView, x: Float, y: Float) {
        val downTime = android.os.SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
        view.dispatchTouchEvent(down)
        down.recycle()
        view.postDelayed({
            val upTime = android.os.SystemClock.uptimeMillis()
            val up = MotionEvent.obtain(downTime, upTime, MotionEvent.ACTION_UP, x, y, 0)
            view.dispatchTouchEvent(up)
            up.recycle()
        }, 80L)
    }

    override fun onPause() {
        gameView?.suspendGame()
        super.onPause()
    }

    override fun onDestroy() {
        gameView = null
        importStatusView = null
        super.onDestroy()
    }
}

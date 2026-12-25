package com.wiltester

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.util.TypedValue
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import com.wiltester.mobile.EbitenView
import go.Seq

class MainActivity : Activity() {
    private var gameView: EbitenView? = null
    private var container: FrameLayout? = null
    private var permissionDialogVisible = false
    private var openedStorageSettings = false
    private var permissionStatusView: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        Seq.setContext(applicationContext)
        ensureStorageAccess()
    }

    private fun hasStorageAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= 30) {
            Environment.isExternalStorageManager()
        } else {
            checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun ensureStorageAccess() {
        if (hasStorageAccess()) {
            createGameView()
            return
        }
        if (Build.VERSION.SDK_INT >= 30) {
            showAllFilesAccessDialog()
        } else {
            val permissions = mutableListOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            if (Build.VERSION.SDK_INT <= 28) permissions.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            requestPermissions(permissions.toTypedArray(), 4101)
        }
    }

    private fun showAllFilesAccessDialog() {
        if (permissionDialogVisible || isFinishing) return
        permissionDialogVisible = true
        AlertDialog.Builder(this)
            .setTitle("需要文件访问权限")
            .setMessage("wiltester 需要读取 /mir/Data/ 中的 WIL 和 WIX 素材文件。请在系统页面开启“允许访问所有文件”。")
            .setPositiveButton("去授权") { _, _ ->
                permissionDialogVisible = false
                openAllFilesSettings()
            }
            .setNegativeButton("暂不") { _, _ ->
                permissionDialogVisible = false
                createGameView()
            }
            .setOnCancelListener {
                permissionDialogVisible = false
                createGameView()
            }
            .show()
    }

    private fun openAllFilesSettings() {
        openedStorageSettings = true
        try {
            startActivity(Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:$packageName")
            ))
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            } catch (_: Exception) {
                openedStorageSettings = false
                Toast.makeText(this, "系统未提供文件管理授权页面，请到系统设置中的应用权限手动开启", Toast.LENGTH_LONG).show()
                showAppDetailsFallback()
            }
        }
    }

    private fun showAppDetailsFallback() {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        } catch (_: Exception) {
            createGameView()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 4101) {
            if (hasStorageAccess()) {
                createGameView()
            } else {
                Toast.makeText(this, "未获得文件读取权限，无法加载 WIL/WIX 素材", Toast.LENGTH_LONG).show()
                createGameView()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        gameView?.resumeGame()
        if (openedStorageSettings) {
            openedStorageSettings = false
            if (hasStorageAccess()) {
                permissionStatusView?.text = "已授权"
                createGameView()
                Toast.makeText(this, "文件访问权限已开启", Toast.LENGTH_SHORT).show()
            } else {
                AlertDialog.Builder(this)
                    .setTitle("尚未获得文件管理权限")
                    .setMessage("未开启权限前，无法读取 /mir/Data/ 中的 WIL/WIX 素材。你可以重新打开系统授权页，或暂时进入程序。")
                    .setPositiveButton("重新授权") { _, _ -> openAllFilesSettings() }
                    .setNegativeButton("暂时进入") { _, _ -> createGameView() }
                    .show()
            }
        }
    }

    private fun createGameView() {
        if (gameView != null || isFinishing) return
        val view = EbitenView(this)
        gameView = view
        val root = FrameLayout(this)
        container = root
        root.addView(view, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        addChineseControls(root, view)
        permissionStatusView = TextView(this).apply {
            text = if (hasStorageAccess()) "已授权" else "文件授权"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 5f)
            setBackgroundColor(Color.rgb(65, 72, 82))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (hasStorageAccess()) {
                    permissionStatusView?.text = "文件权限：已开"
                    Toast.makeText(this@MainActivity, "已获得文件管理权限", Toast.LENGTH_SHORT).show()
                } else {
                    showAllFilesAccessDialog()
                }
            }
        }
        val permissionParams = FrameLayout.LayoutParams(92, 38, Gravity.TOP or Gravity.RIGHT)
        permissionParams.topMargin = 12
        permissionParams.rightMargin = 12
        permissionStatusView?.let { root.addView(it, permissionParams) }
        setContentView(root)
    }

    private fun addChineseControls(root: FrameLayout, view: EbitenView) {
        val playback = arrayOf("上一帧", "下一帧", "复位", "播放", "循环", "速度+")
        val layers = arrayOf("加层", "删层", "帧-", "帧+", "层-", "层+")
        val libraries = arrayOf("库-", "库+", "速-", "速+", "起点-", "终点+")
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
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 5f)
                includeFontPadding = false
                setBackgroundColor(Color.rgb(65, 72, 82))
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
        container = null
        permissionStatusView = null
        super.onDestroy()
    }
}

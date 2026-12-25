package com.wiltester

import android.app.Activity
import android.os.Bundle
import android.content.pm.ActivityInfo
import android.widget.FrameLayout
import com.wiltester.mobile.EbitenView
import go.Seq

class MainActivity : Activity() {
    private var gameView: EbitenView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

        // Ebitengine v2.8.0 requires the gomobile context to be set
        // before constructing EbitenView.
        Seq.setContext(applicationContext)

        val view = EbitenView(this)
        gameView = view
        val container = FrameLayout(this)
        container.addView(view, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        setContentView(container)
    }

    override fun onResume() {
        super.onResume()
        gameView?.resumeGame()
    }

    override fun onPause() {
        gameView?.suspendGame()
        super.onPause()
    }

    override fun onDestroy() {
        gameView = null
        super.onDestroy()
    }
}

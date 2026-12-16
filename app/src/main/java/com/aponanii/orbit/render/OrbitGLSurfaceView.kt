package com.aponanii.orbit.render

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import com.aponanii.orbit.engine.CoreEngine
import com.aponanii.orbit.platform.TouchInputController

/**
 * Surface OpenGL ES 3.0 dédiée au rendu natif 60/120 FPS d'ORBIT,
 * branchée directement au contrôleur tactile multi-touch sans latence.
 */
@SuppressLint("ViewConstructor")
class OrbitGLSurfaceView(
    context: Context,
    engine: CoreEngine,
    private val touchController: TouchInputController
) : GLSurfaceView(context) {

    val orbitRenderer: OrbitGLRenderer

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        preserveEGLContextOnPause = true
        orbitRenderer = OrbitGLRenderer(engine)
        setRenderer(orbitRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        return touchController.onTouchEvent(event, height)
    }

    override fun onPause() {
        touchController.resetPointers()
        super.onPause()
    }
}

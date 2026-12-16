package com.aponanii.orbit.render

import android.content.Context
import android.opengl.GLSurfaceView

/**
 * Surface OpenGL ES 3.0 dédiée au rendu natif 60/120 FPS d'ORBIT.
 */
class OrbitGLSurfaceView(context: Context) : GLSurfaceView(context) {

    val orbitRenderer: OrbitGLRenderer

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        preserveEGLContextOnPause = true
        orbitRenderer = OrbitGLRenderer()
        setRenderer(orbitRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}

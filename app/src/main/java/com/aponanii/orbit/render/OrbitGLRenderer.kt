package com.aponanii.orbit.render

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.os.SystemClock
import kotlin.math.sin
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Squelette du moteur de rendu OpenGL ES 3.0 natif (Phase 1).
 * Les pipelines 3D (orbites, cœur vivant, vaisseaux, météores, particules, biomes)
 * et 2D seront branchés dans les phases 2 et 4.
 */
class OrbitGLRenderer : GLSurfaceView.Renderer {

    private var startTimeMs: Long = 0L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        startTimeMs = SystemClock.elapsedRealtime()
        GLES30.glClearColor(0.024f, 0.047f, 0.122f, 1.0f) // #060C1F
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width.coerceAtLeast(1), height.coerceAtLeast(1))
    }

    override fun onDrawFrame(gl: GL10?) {
        val elapsedSec = (SystemClock.elapsedRealtime() - startTimeMs) / 1000.0
        val pulse = (sin(elapsedSec * 1.4) * 0.5 + 0.5).toFloat()
        val r = 0.024f + pulse * 0.014f
        val g = 0.047f + pulse * 0.022f
        val b = 0.122f + pulse * 0.045f
        GLES30.glClearColor(r, g, b, 1.0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
    }
}

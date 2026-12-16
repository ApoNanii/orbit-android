package com.aponanii.orbit.render

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import com.aponanii.orbit.engine.CoreEngine
import com.aponanii.orbit.engine.RenderMode
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Chef d'orchestre OpenGL ES 3.0 hébergeant les deux pipelines natifs (3D et 2D)
 * avec bascule instantanée sans recréer le contexte OpenGL.
 */
class OrbitGLRenderer(
    private val engine: CoreEngine,
    val floatingTexts: FloatingTextBuffer = FloatingTextBuffer()
) : GLSurfaceView.Renderer {

    private val renderer3D = Renderer3D()
    private val renderer2D = Renderer2D()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        renderer3D.initGl()
        renderer2D.initGl()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, w, h)
        renderer3D.resize(w, h)
        renderer2D.resize(w, h)
    }

    override fun onDrawFrame(gl: GL10?) {
        val snap = engine.stepFrame(System.nanoTime())
        val quality = engine.profile.quality
        if (engine.profile.renderMode == RenderMode.MODE_3D) {
            renderer3D.render(snap, quality, floatingTexts)
        } else {
            renderer2D.render(snap, quality, floatingTexts)
        }
    }
}

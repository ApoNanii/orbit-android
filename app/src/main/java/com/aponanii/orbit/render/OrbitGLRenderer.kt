package com.aponanii.orbit.render

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.aponanii.orbit.engine.CoreEngine
import com.aponanii.orbit.engine.GameState
import com.aponanii.orbit.engine.OrbitConfig
import com.aponanii.orbit.engine.OrbitMath
import com.aponanii.orbit.engine.RenderSnapshot
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Moteur de rendu OpenGL ES 3.0 connecté à la boucle fixe 60 Hz avec interpolation.
 * Zéro allocation mémoire par frame (matrices et buffers pré-alloués).
 * Le pipeline 3D complet (caméra perspective, maillages 3D, biomes, rayons, textes)
 * sera construit sur cette base en Phase 4.
 */
class OrbitGLRenderer(
    private val engine: CoreEngine
) : GLSurfaceView.Renderer {

    private var programId = 0
    private var uMvpLoc = -1
    private var uColorLoc = -1
    private var aPosLoc = -1

    private var surfaceWidth = 1
    private var surfaceHeight = 1
    private var halfWorldW = 240f
    private var halfWorldH = 400f

    private val projMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private val ringSegs = 72
    private val discSegs = 28

    // Buffers GPU pré-alloués
    private val unitRingBuf: FloatBuffer = buildUnitRingBuffer(ringSegs)
    private val unitDiscBuf: FloatBuffer = buildUnitDiscBuffer(discSegs)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.024f, 0.047f, 0.122f, 1.0f) // #060C1F
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        programId = createProgram(VERT_SHADER, FRAG_SHADER)
        uMvpLoc = GLES30.glGetUniformLocation(programId, "uMvp")
        uColorLoc = GLES30.glGetUniformLocation(programId, "uColor")
        aPosLoc = GLES30.glGetAttribLocation(programId, "aPos")
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)

        // Adapte l'espace logique 460x460 à l'écran (format portrait optimisé)
        val minDim = min(surfaceWidth.toFloat(), surfaceHeight.toFloat())
        val scale = minDim / OrbitConfig.LOGIC_SIZE
        halfWorldW = (surfaceWidth * 0.5f) / scale
        halfWorldH = (surfaceHeight * 0.5f) / scale
    }

    override fun onDrawFrame(gl: GL10?) {
        val snap = engine.stepFrame(System.nanoTime())
        renderScene(snap)
    }

    private fun renderScene(snap: RenderSnapshot) {
        GLES30.glClearColor(0.024f, 0.047f, 0.122f, 1.0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

        if (programId == 0) return

        // Projection orthographique centrée + tremblement éventuel
        var shakeX = 0f
        var shakeY = 0f
        if (snap.shakeTime > 0f && !snap.reducedMotion) {
            val k = (snap.shakeTime / 0.28f).coerceAtMost(1f) * snap.shakeMag
            shakeX = (Random.nextFloat() * 2f - 1f) * k
            shakeY = (Random.nextFloat() * 2f - 1f) * k
        }

        // L'axe Y logique du jeu pointe vers le bas (comme Canvas), donc top = -halfWorldH, bottom = +halfWorldH
        Matrix.orthoM(
            projMatrix,
            0,
            -halfWorldW - shakeX,
            halfWorldW - shakeX,
            halfWorldH - shakeY,
            -halfWorldH - shakeY,
            -1f,
            1f
        )

        GLES30.glUseProgram(programId)
        GLES30.glEnableVertexAttribArray(aPosLoc)

        val world = snap.world
        val p = world.player
        val alpha = snap.alpha

        val pAngle = OrbitMath.lerpAngle(p.prevAngle, p.angle, alpha)
        val pRad = OrbitMath.lerp(p.prevR, p.r, alpha)

        // 1. Étoiles de fond avec parallaxe douce
        val parallaxA = if (snap.reducedMotion) 0f else pAngle * 0.16f
        val ox = if (snap.reducedMotion) 0f else cos(parallaxA) * 16f
        val oy = if (snap.reducedMotion) 0f else sin(parallaxA) * 16f
        val stars = world.bgStars
        for (i in stars.indices) {
            val s = stars[i]
            val tw = if (snap.reducedMotion) 0.45f else 0.25f + 0.35f * (0.5f + 0.5f * sin(snap.ambientTime * 2.2f + s.twinkle))
            val sx = s.nx * halfWorldW - ox * s.z
            val sy = s.ny * halfWorldH - oy * s.z
            drawDisc(sx, sy, s.r * 1.15f, 0.84f, 0.90f, 1.0f, tw)
        }

        // 2. Les 3 orbites concentriques
        for (o in 0..2) {
            val active = p.orbit == o
            GLES30.glLineWidth(if (active) 5.0f else 2.5f)
            drawRing(
                0f,
                0f,
                OrbitConfig.ORBIT_RADII[o],
                0.0f,
                0.90f,
                1.0f,
                if (active) 0.92f else 0.24f
            )
        }

        // 3. Cœur central vivant
        val pulse = (if (snap.reducedMotion) 1f else 1f + sin(snap.ambientTime * 3.4f) * 0.07f) +
            world.coreReact.pulse * 0.22f
        drawDisc(0f, 0f, OrbitConfig.CORE_RADIUS * 2.2f * pulse, 0.0f, 0.90f, 1.0f, 0.16f)
        drawDisc(0f, 0f, OrbitConfig.CORE_RADIUS * 1.25f * pulse, 0.0f, 0.90f, 1.0f, 0.32f)
        GLES30.glLineWidth(3.5f)
        drawRing(0f, 0f, OrbitConfig.CORE_RADIUS * 1.38f * pulse, 0.0f, 0.94f, 1.0f, 0.78f)
        drawDisc(0f, 0f, OrbitConfig.CORE_RADIUS * 0.56f * pulse, 1f, 1f, 1f, 1f)

        // 4. Onde de choc (Surcharge / EMP)
        if (world.wave.active) {
            val ratio = (world.wave.life / world.wave.maxLife).coerceIn(0f, 1f)
            val col = world.wave.colorArgb
            val cr = ((col ushr 16) and 0xFF) / 255f
            val cg = ((col ushr 8) and 0xFF) / 255f
            val cb = (col and 0xFF) / 255f
            GLES30.glLineWidth(8.0f)
            drawRing(world.wave.x, world.wave.y, world.wave.r, cr, cg, cb, ratio * 0.85f)
        }

        // 5. Traînée & Vaisseau interpolé
        if (snap.state != GameState.GAMEOVER) {
            val isOver = p.overdrive > 0f
            val mainR = if (isOver) 1.0f else 0.0f
            val mainG = if (isOver) 0.90f else 0.94f
            val mainB = if (isOver) 0.0f else 1.0f

            if (!snap.reducedMotion) {
                val len = OrbitConfig.TRAIL_LEN
                for (i in 0 until len) {
                    val idx = (world.trailHead - i + len) % len
                    val pt = world.trail[idx]
                    if (!pt.valid) continue
                    val f = 1f - i.toFloat() / len
                    drawDisc(
                        pt.x,
                        pt.y,
                        OrbitConfig.PLAYER_RADIUS * f * 0.82f,
                        mainR,
                        mainG,
                        mainB,
                        f * (if (isOver) 0.48f else 0.28f)
                    )
                }
            }

            val px = cos(pAngle) * pRad
            val py = sin(pAngle) * pRad

            if (isOver) {
                drawDisc(px, py, OrbitConfig.PLAYER_RADIUS * 2.4f, 0.0f, 0.94f, 1.0f, 0.24f)
                GLES30.glLineWidth(5.0f)
                drawRing(px, py, OrbitConfig.PLAYER_RADIUS + 11f, 1.0f, 0.90f, 0.0f, 0.95f)
            } else {
                drawDisc(px, py, OrbitConfig.PLAYER_RADIUS * 1.75f, mainR, mainG, mainB, 0.24f)
            }

            drawDisc(px, py, OrbitConfig.PLAYER_RADIUS, mainR, mainG, mainB, 1.0f)
            GLES30.glLineWidth(2.5f)
            drawRing(px, py, OrbitConfig.PLAYER_RADIUS * 1.22f, 1f, 1f, 1f, 0.65f)
            drawDisc(px, py, OrbitConfig.PLAYER_RADIUS * 0.46f, 1f, 1f, 1f, 1f)
        }

        // 6. Particules poolées
        val particles = world.particles
        for (i in particles.indices) {
            val pt = particles[i]
            if (!pt.active) continue
            val ratio = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            val col = pt.colorArgb
            val cr = ((col ushr 16) and 0xFF) / 255f
            val cg = ((col ushr 8) and 0xFF) / 255f
            val cb = (col and 0xFF) / 255f
            drawDisc(pt.x, pt.y, pt.r * (0.5f + 0.5f * ratio), cr, cg, cb, ratio)
        }

        GLES30.glDisableVertexAttribArray(aPosLoc)
    }

    private fun drawRing(cx: Float, cy: Float, radius: Float, r: Float, g: Float, b: Float, a: Float) {
        setTransform(cx, cy, radius)
        GLES30.glUniform4f(uColorLoc, r, g, b, a)
        GLES30.glVertexAttribPointer(aPosLoc, 2, GLES30.GL_FLOAT, false, 0, unitRingBuf)
        GLES30.glDrawArrays(GLES30.GL_LINE_LOOP, 0, ringSegs)
    }

    private fun drawDisc(cx: Float, cy: Float, radius: Float, r: Float, g: Float, b: Float, a: Float) {
        setTransform(cx, cy, radius)
        GLES30.glUniform4f(uColorLoc, r, g, b, a)
        GLES30.glVertexAttribPointer(aPosLoc, 2, GLES30.GL_FLOAT, false, 0, unitDiscBuf)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_FAN, 0, discSegs + 2)
    }

    private fun setTransform(cx: Float, cy: Float, scale: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, cx, cy, 0f)
        Matrix.scaleM(modelMatrix, 0, scale, scale, 1f)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
    }

    private fun buildUnitRingBuffer(segments: Int): FloatBuffer {
        val data = FloatArray(segments * 2)
        for (i in 0 until segments) {
            val ang = (OrbitMath.TAU_F * i) / segments
            data[i * 2] = cos(ang)
            data[i * 2 + 1] = sin(ang)
        }
        return ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }
    }

    private fun buildUnitDiscBuffer(segments: Int): FloatBuffer {
        val data = FloatArray((segments + 2) * 2)
        data[0] = 0f
        data[1] = 0f
        for (i in 0..segments) {
            val ang = (OrbitMath.TAU_F * i) / segments
            data[(i + 1) * 2] = cos(ang)
            data[(i + 1) * 2 + 1] = sin(ang)
        }
        return ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }
    }

    private fun createProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERT_SHADER = """#version 300 es
            uniform mat4 uMvp;
            in vec2 aPos;
            void main() {
                gl_Position = uMvp * vec4(aPos, 0.0, 1.0);
            }
        """

        private const val FRAG_SHADER = """#version 300 es
            precision mediump float;
            uniform vec4 uColor;
            out vec4 fragColor;
            void main() {
                fragColor = uColor;
            }
        """
    }
}

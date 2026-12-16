package com.aponanii.orbit.render

import android.opengl.GLES30
import android.opengl.Matrix
import com.aponanii.orbit.engine.GameState
import com.aponanii.orbit.engine.ObstacleKind
import com.aponanii.orbit.engine.OrbitCatalog
import com.aponanii.orbit.engine.OrbitConfig
import com.aponanii.orbit.engine.OrbitMath
import com.aponanii.orbit.engine.QualityPreset
import com.aponanii.orbit.engine.RenderSnapshot
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Moteur de rendu 2D néon accéléré GPU (OpenGL ES 3.0) :
 * mode léger et ultra-lisible reproduisant les 5 skins 2D, nébuleuse de fond,
 * cœur géométrique évolutif, obstacles, rayons balayés, particules et textes flottants.
 */
class Renderer2D {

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
    private val arcSegs = 24

    private val unitRingBuf: FloatBuffer = buildUnitRingBuffer(ringSegs)
    private val unitDiscBuf: FloatBuffer = buildPolygonBuffer(discSegs)
    private val unitTriBuf: FloatBuffer = buildPolygonBuffer(3)
    private val unitDiamondBuf: FloatBuffer = buildPolygonBuffer(4)
    private val unitPentBuf: FloatBuffer = buildPolygonBuffer(5)
    private val unitHexBuf: FloatBuffer = buildPolygonBuffer(6)
    private val unitOctBuf: FloatBuffer = buildPolygonBuffer(8)
    private val deltaShipBuf: FloatBuffer = buildDeltaShipBuffer()

    private val dynamicArcData = FloatArray((arcSegs + 1) * 2)
    private val dynamicArcBuf: FloatBuffer = ByteBuffer.allocateDirect(dynamicArcData.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val lineData = FloatArray(4)
    private val lineBuf: FloatBuffer = ByteBuffer.allocateDirect(lineData.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()

    fun initGl() {
        programId = createProgram(VERT_SHADER, FRAG_SHADER)
        uMvpLoc = GLES30.glGetUniformLocation(programId, "uMvp")
        uColorLoc = GLES30.glGetUniformLocation(programId, "uColor")
        aPosLoc = GLES30.glGetAttribLocation(programId, "aPos")
    }

    private var isLandscape = false
    private var curMenuShiftX = 0f

    fun resize(width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        isLandscape = surfaceWidth > surfaceHeight
        val minDim = min(surfaceWidth.toFloat(), surfaceHeight.toFloat())
        val logicFit = if (isLandscape) OrbitConfig.LOGIC_SIZE * 1.08f else OrbitConfig.LOGIC_SIZE
        val scale = minDim / logicFit
        halfWorldW = (surfaceWidth * 0.5f) / scale
        halfWorldH = (surfaceHeight * 0.5f) / scale
    }

    fun render(snap: RenderSnapshot, quality: QualityPreset, floatsOut: FloatingTextBuffer) {
        if (programId == 0) return

        val theme = OrbitCatalog.findTheme(snap.themeId)
        val bgArgb = if (snap.themeId == "auto") snap.chapter.bg0Argb else theme.bg0Argb
        val orbitArgb = if (snap.themeId == "auto") snap.chapter.orbitArgb else theme.orbitArgb
        val nebAArgb = if (snap.themeId == "auto") snap.chapter.nebulaAArgb else theme.orbitArgb
        val nebBArgb = if (snap.themeId == "auto") snap.chapter.nebulaBArgb else 0xFFB86BFF.toInt()
        val skin = OrbitCatalog.findSkin(snap.skinId)

        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glClearColor(red(bgArgb), green(bgArgb), blue(bgArgb), 1.0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

        val targetShiftX = if (snap.state == GameState.MENU && isLandscape) halfWorldW * 0.42f else 0f
        curMenuShiftX += (targetShiftX - curMenuShiftX) * 0.14f

        var shakeX = 0f
        var shakeY = 0f
        if (snap.shakeTime > 0f && !snap.reducedMotion) {
            val k = (snap.shakeTime / 0.28f).coerceAtMost(1f) * snap.shakeMag
            shakeX = (Random.nextFloat() * 2f - 1f) * k
            shakeY = (Random.nextFloat() * 2f - 1f) * k
        }

        val camShiftX = shakeX - curMenuShiftX
        Matrix.orthoM(
            projMatrix, 0,
            -halfWorldW - camShiftX, halfWorldW - camShiftX,
            halfWorldH - shakeY, -halfWorldH - shakeY,
            -1f, 1f
        )

        GLES30.glUseProgram(programId)
        GLES30.glEnableVertexAttribArray(aPosLoc)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)

        val world = snap.world
        val p = world.player
        val alpha = snap.alpha
        val pAngle = OrbitMath.lerpAngle(p.prevAngle, p.angle, alpha)
        val pRad = OrbitMath.lerp(p.prevR, p.r, alpha)

        // Nébuleuse douce 2D
        if (quality.nebulaEnabled) {
            drawDisc(-halfWorldW * 0.42f, -halfWorldH * 0.36f, halfWorldW * 0.95f, nebAArgb, 0.11f)
            drawDisc(halfWorldW * 0.46f, halfWorldH * 0.38f, halfWorldW * 1.05f, nebBArgb, 0.10f)
        }

        // Étoiles de fond
        val parallaxA = if (snap.reducedMotion) 0f else pAngle * 0.16f
        val ox = if (snap.reducedMotion) 0f else cos(parallaxA) * 16f
        val oy = if (snap.reducedMotion) 0f else sin(parallaxA) * 16f
        val starCol = if (p.slow > 0f) 0xFFA8D4FF.toInt() else 0xFFD6E4FF.toInt()
        for (i in world.bgStars.indices) {
            val s = world.bgStars[i]
            val tw = if (snap.reducedMotion) 0.45f else 0.25f + 0.35f * (0.5f + 0.5f * sin(snap.ambientTime * 2.2f + s.twinkle))
            drawDisc(s.nx * halfWorldW - ox * s.z, s.ny * halfWorldH - oy * s.z, s.r * 1.15f, starCol, tw)
        }

        // Les 3 orbites concentriques
        for (o in 0..2) {
            val active = p.orbit == o
            GLES30.glLineWidth(if (active) 5.0f else 2.5f)
            drawRing(0f, 0f, OrbitConfig.ORBIT_RADII[o], orbitArgb, if (active) 0.92f else 0.24f)
        }

        // Rayons balayés
        for (i in world.beams.indices) {
            val b = world.beams[i]
            if (!b.active) continue
            val r = OrbitConfig.ORBIT_RADII[b.orbitIdx]
            if (b.telegraph > 0f) {
                val blink = if (snap.reducedMotion) 0.65f else 0.30f + 0.58f * abs(sin(snap.ambientTime * 16f))
                GLES30.glLineWidth(7.0f)
                drawArc(r, b.angle - b.arc, b.angle + b.arc, OrbitConfig.COL_BEAM, blink)
                GLES30.glLineWidth(2.5f)
                drawSegment(0f, 0f, cos(b.angle) * r, sin(b.angle) * r, OrbitConfig.COL_BEAM, blink * 0.45f)
            } else {
                GLES30.glLineWidth(22.0f)
                drawArc(r, b.angle - b.arc, b.angle + b.arc, OrbitConfig.COL_BEAM, 0.35f)
                GLES30.glLineWidth(11.0f)
                drawArc(r, b.angle - b.arc, b.angle + b.arc, OrbitConfig.COL_BEAM, 0.95f)
                GLES30.glLineWidth(4.0f)
                drawArc(r, b.angle - b.arc, b.angle + b.arc, OrbitConfig.COL_CORE, 0.95f)
            }
        }

        // Cœur central vivant + pétales Boss
        val boss = world.boss
        val tierCol = if (boss.active) OrbitConfig.COL_PINK else OrbitCatalog.TIER_COLS[(snap.chapterNum - 1).coerceIn(0, 9)]
        val coreFlash = boss.active && boss.hitFlash > 0f
        val pulse = (if (snap.reducedMotion) 1f else 1f + sin(snap.ambientTime * (3.2f + snap.chapterNum * 0.25f)) * 0.07f) +
            world.coreReact.pulse * 0.22f
        drawDisc(0f, 0f, OrbitConfig.CORE_RADIUS * (if (boss.active) 2.7f else 2.2f) * pulse, tierCol, 0.18f)
        drawDisc(0f, 0f, OrbitConfig.CORE_RADIUS * 1.25f * pulse, tierCol, 0.34f)
        GLES30.glLineWidth(if (boss.active) 5.0f else 3.5f)
        drawRing(0f, 0f, OrbitConfig.CORE_RADIUS * 1.38f * pulse, if (coreFlash) OrbitConfig.COL_CORE else tierCol, 0.85f)
        val polySides = if (boss.active) (if (boss.tier >= 100) 8 else 6) else min(8, 3 + (snap.chapterNum - 1) / 2)
        val polyBuf = when {
            polySides <= 3 -> unitTriBuf
            polySides == 4 -> unitDiamondBuf
            polySides == 5 -> unitPentBuf
            polySides == 6 -> unitHexBuf
            else -> unitOctBuf
        }
        drawPoly(0f, 0f, OrbitConfig.CORE_RADIUS * 0.85f * pulse, world.coreReact.ringSpin * 0.55f, polyBuf, polySides, if (coreFlash) OrbitConfig.COL_CORE else tierCol, 0.55f)
        drawDisc(0f, 0f, OrbitConfig.CORE_RADIUS * 0.52f * pulse, if (coreFlash) OrbitConfig.COL_GOLD else OrbitConfig.COL_CORE, 1f)

        if (boss.active && boss.maxHp > 0) {
            for (i in 0 until boss.maxHp) {
                val a = boss.angle + (OrbitMath.TAU_F * i) / boss.maxHp
                val alive = i < boss.hp
                drawDisc(
                    cos(a) * (OrbitConfig.CORE_RADIUS + 18f),
                    sin(a) * (OrbitConfig.CORE_RADIUS + 18f),
                    if (alive) 5.5f else 3.2f,
                    if (alive) OrbitConfig.COL_GOLD else 0xFFFFFFFF.toInt(),
                    if (alive) 1f else 0.18f
                )
            }
        }

        // Onde de choc
        if (world.wave.active) {
            val ratio = (world.wave.life / world.wave.maxLife).coerceIn(0f, 1f)
            GLES30.glLineWidth(14.0f)
            drawRing(world.wave.x, world.wave.y, (world.wave.r * 0.92f).coerceAtLeast(2f), world.wave.colorArgb, ratio * 0.24f)
            GLES30.glLineWidth(7.0f)
            drawRing(world.wave.x, world.wave.y, world.wave.r, world.wave.colorArgb, ratio)
        }

        // Étoile
        val star = world.starItem
        if (star.active) {
            val sr = OrbitMath.lerp(star.prevR, star.r, alpha)
            val sa = OrbitMath.lerpAngle(star.prevA, star.a, alpha)
            val sx = cos(sa) * sr
            val sy = sin(sa) * sr
            val col = if (star.isBossCore) 0xFFFFF066.toInt() else OrbitConfig.COL_GOLD
            drawDisc(sx, sy, OrbitConfig.STAR_RADIUS * (if (star.isBossCore) 2.1f else 1.7f), col, 0.24f)
            val rot = if (snap.reducedMotion) 0f else snap.ambientTime * 3.2f
            drawPoly(sx, sy, OrbitConfig.STAR_RADIUS, rot, unitDiamondBuf, 4, col, 1f)
            drawPoly(sx, sy, OrbitConfig.STAR_RADIUS * 0.72f, rot + OrbitMath.PI_F * 0.25f, unitDiamondBuf, 4, OrbitConfig.COL_CORE, 0.92f)
        }

        // Pouvoir
        val pw = world.powerItem
        if (pw.active) {
            val pr = OrbitMath.lerp(pw.prevR, pw.r, alpha)
            val pa = OrbitMath.lerpAngle(pw.prevA, pw.a, alpha)
            val pwx = cos(pa) * pr
            val pwy = sin(pa) * pr
            val col = pw.type.colorArgb
            drawDisc(pwx, pwy, OrbitConfig.POWER_RADIUS * 1.6f, col, 0.22f)
            GLES30.glLineWidth(4.5f)
            drawRing(pwx, pwy, OrbitConfig.POWER_RADIUS, col, 0.95f)
            drawPoly(pwx, pwy, OrbitConfig.POWER_RADIUS * 0.62f, snap.ambientTime * 2.4f, unitHexBuf, 6, col, 1f)
        }

        // Obstacles
        for (i in world.obstacles.indices) {
            val m = world.obstacles[i]
            if (!m.active) continue
            val mr = OrbitMath.lerp(m.prevR, m.r, alpha)
            val ma = OrbitMath.lerpAngle(m.prevA, m.a, alpha)
            val mx = cos(ma) * mr
            val my = sin(ma) * mr
            val fade = ((OrbitConfig.SPAWN_RADIUS - mr) / 36f + 0.35f).coerceIn(0.35f, 1f)
            val pulsarScale = if (m.isPulsar && !snap.reducedMotion) 0.76f + 0.38f * abs(sin(snap.ambientTime * 11f + i)) else 1f
            val rDraw = m.rad * pulsarScale

            val mainCol = when (m.kind) {
                ObstacleKind.SPLITTER, ObstacleKind.SHARD -> OrbitConfig.COL_SPLIT
                ObstacleKind.MAGNETIC -> OrbitConfig.COL_MAG
                else -> if (p.slow > 0f) OrbitConfig.COL_ICE else OrbitConfig.COL_PINK
            }

            GLES30.glLineWidth(rDraw * 0.9f)
            drawSegment(mx, my, cos(ma - m.va * 0.08f) * (mr + 18f), sin(ma - m.va * 0.08f) * (mr + 18f), mainCol, fade * 0.38f)

            when (m.kind) {
                ObstacleKind.SPLITTER -> {
                    drawPoly(mx, my, rDraw * 1.08f, snap.ambientTime * 3.5f, unitHexBuf, 6, mainCol, fade)
                    drawPoly(mx, my, rDraw * 0.52f, -snap.ambientTime * 3.5f, unitTriBuf, 3, 0xFFFFE6B3.toInt(), fade)
                }
                ObstacleKind.MAGNETIC -> {
                    drawPoly(mx, my, rDraw * 1.15f, ma + OrbitMath.PI_F * 0.25f, unitDiamondBuf, 4, mainCol, fade)
                    GLES30.glLineWidth(2.5f)
                    drawRing(mx, my, rDraw * 1.38f, mainCol, fade * 0.6f)
                    drawDisc(mx, my, rDraw * 0.38f, 0xFFF4E0FF.toInt(), fade)
                }
                ObstacleKind.SHARD -> drawPoly(mx, my, rDraw * 1.2f, ma + snap.ambientTime * 6f, unitTriBuf, 3, mainCol, fade)
                else -> {
                    drawDisc(mx, my, rDraw, mainCol, fade)
                    if (m.holdR > 0f && m.r <= m.holdR + 4f && m.holdT > 0f) {
                        GLES30.glLineWidth(3.0f)
                        drawRing(mx, my, rDraw + 4.5f, 0xFFFFD6EA.toInt(), fade * 0.9f)
                    }
                    drawDisc(mx, my, rDraw * 0.42f, if (p.slow > 0f) 0xFFCCE7FF.toInt() else 0xFFFFD6EA.toInt(), fade)
                }
            }
        }

        // Traînée & Vaisseau 2D (5 skins distincts)
        if (snap.state != GameState.GAMEOVER) {
            val isOver = p.overdrive > 0f
            val shipCol = if (isOver) OrbitConfig.COL_GOLD else skin.colorArgb
            val accCol = if (isOver) OrbitConfig.COL_CORE else skin.accentArgb

            if (!snap.reducedMotion) {
                val len = OrbitConfig.TRAIL_LEN
                for (i in 0 until len) {
                    val pt = world.trail[(world.trailHead - i + len) % len]
                    if (!pt.valid) continue
                    val f = 1f - i.toFloat() / len
                    drawDisc(pt.x, pt.y, OrbitConfig.PLAYER_RADIUS * f * 0.82f, shipCol, f * (if (isOver) 0.48f else 0.28f))
                }
            }

            val px = cos(pAngle) * pRad
            val py = sin(pAngle) * pRad
            val tangent = pAngle + if (snap.orbitDir < 0) -OrbitMath.PI_F * 0.5f else OrbitMath.PI_F * 0.5f

            if (p.magnet > 0f) {
                GLES30.glLineWidth(3.2f)
                drawRing(px, py, OrbitConfig.PLAYER_RADIUS + 13f + if (snap.reducedMotion) 0f else sin(snap.ambientTime * 8f) * 3f, OrbitConfig.COL_VIOLET, 0.85f)
            }
            if (p.shield > 0f && !(p.shield < 2f && !snap.reducedMotion && sin(snap.ambientTime * 18f) < 0f)) {
                GLES30.glLineWidth(5.0f)
                drawRing(px, py, OrbitConfig.PLAYER_RADIUS + 7f, OrbitConfig.COL_MINT, 0.95f)
            }
            if (isOver) {
                drawDisc(px, py, OrbitConfig.PLAYER_RADIUS * 2.4f, OrbitConfig.COL_CYAN, 0.24f)
                GLES30.glLineWidth(5.0f)
                drawRing(px, py, OrbitConfig.PLAYER_RADIUS + 11f, OrbitConfig.COL_GOLD, 0.95f)
            } else {
                drawDisc(px, py, OrbitConfig.PLAYER_RADIUS * 1.75f, shipCol, 0.24f)
            }

            when (skin.id) {
                "delta" -> {
                    setTransform(px, py, OrbitConfig.PLAYER_RADIUS, tangent)
                    setColor(shipCol, 1f)
                    GLES30.glVertexAttribPointer(aPosLoc, 2, GLES30.GL_FLOAT, false, 0, deltaShipBuf)
                    GLES30.glDrawArrays(GLES30.GL_TRIANGLE_FAN, 0, 6)
                    drawDisc(px + cos(tangent) * 2.5f, py + sin(tangent) * 2.5f, OrbitConfig.PLAYER_RADIUS * 0.34f, accCol, 1f)
                }
                "prism" -> {
                    drawPoly(px, py, OrbitConfig.PLAYER_RADIUS * 1.25f, tangent, unitDiamondBuf, 4, shipCol, 1f)
                    drawPoly(px, py, OrbitConfig.PLAYER_RADIUS * 0.56f, tangent + OrbitMath.PI_F * 0.25f, unitDiamondBuf, 4, accCol, 1f)
                    val satA = if (snap.reducedMotion) 0f else snap.ambientTime * 3.2f
                    drawDisc(px + cos(satA) * OrbitConfig.PLAYER_RADIUS * 1.5f, py + sin(satA) * OrbitConfig.PLAYER_RADIUS * 1.5f, 3f, accCol, 1f)
                    drawDisc(px - cos(satA) * OrbitConfig.PLAYER_RADIUS * 1.5f, py - sin(satA) * OrbitConfig.PLAYER_RADIUS * 1.5f, 3f, accCol, 1f)
                }
                "nova" -> {
                    GLES30.glLineWidth(5.0f)
                    drawRing(px, py, OrbitConfig.PLAYER_RADIUS * 1.12f, shipCol, 1f)
                    GLES30.glLineWidth(3.0f)
                    drawRing(px, py, OrbitConfig.PLAYER_RADIUS * 0.76f, accCol, 1f)
                    drawDisc(px, py, OrbitConfig.PLAYER_RADIUS * 0.45f, OrbitConfig.COL_CORE, 1f)
                }
                "omega" -> {
                    val rot = if (snap.reducedMotion) 0f else snap.ambientTime * 2.4f
                    drawPoly(px, py, OrbitConfig.PLAYER_RADIUS * 1.1f, rot, unitHexBuf, 6, shipCol, 1f)
                    GLES30.glLineWidth(3.0f)
                    drawRing(px, py, OrbitConfig.PLAYER_RADIUS * 1.38f, accCol, 1f)
                    for (i in 0..3) {
                        val a = rot + i * OrbitMath.PI_F * 0.5f
                        drawDisc(px + cos(a) * OrbitConfig.PLAYER_RADIUS * 1.48f, py + sin(a) * OrbitConfig.PLAYER_RADIUS * 1.48f, 2.8f, 0xFFFFF2A6.toInt(), 1f)
                    }
                    drawDisc(px, py, OrbitConfig.PLAYER_RADIUS * 0.44f, OrbitConfig.COL_CORE, 1f)
                }
                else -> {
                    drawDisc(px, py, OrbitConfig.PLAYER_RADIUS, shipCol, 1f)
                    GLES30.glLineWidth(2.5f)
                    drawRing(px, py, OrbitConfig.PLAYER_RADIUS * 1.22f, OrbitConfig.COL_CORE, 0.65f)
                    drawDisc(px, py, OrbitConfig.PLAYER_RADIUS * 0.46f, accCol, 1f)
                }
            }
        }

        // Particules
        val pLimit = (world.particles.size * quality.particlesMult).toInt().coerceAtLeast(1)
        for (i in 0 until pLimit) {
            val pt = world.particles[i]
            if (!pt.active) continue
            val ratio = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            drawDisc(pt.x, pt.y, pt.r * (0.5f + 0.5f * ratio), pt.colorArgb, ratio)
        }

        GLES30.glDisableVertexAttribArray(aPosLoc)

        // Projection 2D -> écran pour textes flottants
        floatsOut.beginFrame()
        for (i in world.floats.indices) {
            val f = world.floats[i]
            if (!f.active) continue
            val ratio = (f.life / f.maxLife).coerceIn(0f, 1f)
            val sx = ((f.x + camShiftX + halfWorldW) / (2f * halfWorldW)) * surfaceWidth
            val sy = ((f.y + shakeY + halfWorldH) / (2f * halfWorldH)) * surfaceHeight
            floatsOut.push(sx, sy, f.text, f.colorArgb, f.scale, min(1f, ratio * 1.45f))
        }
        floatsOut.commitFrame()
    }

    private fun drawRing(cx: Float, cy: Float, radius: Float, argb: Int, alpha: Float) {
        setTransform(cx, cy, radius, 0f)
        setColor(argb, alpha)
        GLES30.glVertexAttribPointer(aPosLoc, 2, GLES30.GL_FLOAT, false, 0, unitRingBuf)
        GLES30.glDrawArrays(GLES30.GL_LINE_LOOP, 0, ringSegs)
    }

    private fun drawDisc(cx: Float, cy: Float, radius: Float, argb: Int, alpha: Float) {
        setTransform(cx, cy, radius, 0f)
        setColor(argb, alpha)
        GLES30.glVertexAttribPointer(aPosLoc, 2, GLES30.GL_FLOAT, false, 0, unitDiscBuf)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_FAN, 0, discSegs + 2)
    }

    private fun drawPoly(cx: Float, cy: Float, radius: Float, rotRad: Float, buf: FloatBuffer, sides: Int, argb: Int, alpha: Float) {
        setTransform(cx, cy, radius, rotRad)
        setColor(argb, alpha)
        GLES30.glVertexAttribPointer(aPosLoc, 2, GLES30.GL_FLOAT, false, 0, buf)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_FAN, 0, sides + 2)
    }

    private fun drawArc(radius: Float, startA: Float, endA: Float, argb: Int, alpha: Float) {
        val span = endA - startA
        for (i in 0..arcSegs) {
            val a = startA + (span * i) / arcSegs
            dynamicArcData[i * 2] = cos(a) * radius
            dynamicArcData[i * 2 + 1] = sin(a) * radius
        }
        dynamicArcBuf.position(0)
        dynamicArcBuf.put(dynamicArcData)
        dynamicArcBuf.position(0)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        setColor(argb, alpha)
        GLES30.glVertexAttribPointer(aPosLoc, 2, GLES30.GL_FLOAT, false, 0, dynamicArcBuf)
        GLES30.glDrawArrays(GLES30.GL_LINE_STRIP, 0, arcSegs + 1)
    }

    private fun drawSegment(x1: Float, y1: Float, x2: Float, y2: Float, argb: Int, alpha: Float) {
        lineData[0] = x1; lineData[1] = y1; lineData[2] = x2; lineData[3] = y2
        lineBuf.position(0)
        lineBuf.put(lineData)
        lineBuf.position(0)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        setColor(argb, alpha)
        GLES30.glVertexAttribPointer(aPosLoc, 2, GLES30.GL_FLOAT, false, 0, lineBuf)
        GLES30.glDrawArrays(GLES30.GL_LINES, 0, 2)
    }

    private fun setColor(argb: Int, alpha: Float) {
        GLES30.glUniform4f(uColorLoc, red(argb), green(argb), blue(argb), alpha)
    }

    private fun red(argb: Int): Float = ((argb ushr 16) and 0xFF) / 255f
    private fun green(argb: Int): Float = ((argb ushr 8) and 0xFF) / 255f
    private fun blue(argb: Int): Float = (argb and 0xFF) / 255f

    private fun setTransform(cx: Float, cy: Float, scale: Float, rotRad: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, cx, cy, 0f)
        if (rotRad != 0f) Matrix.rotateM(modelMatrix, 0, rotRad * (180f / OrbitMath.PI_F), 0f, 0f, 1f)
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
        return toFloatBuffer(data)
    }

    private fun buildPolygonBuffer(sides: Int): FloatBuffer {
        val data = FloatArray((sides + 2) * 2)
        data[0] = 0f; data[1] = 0f
        for (i in 0..sides) {
            val ang = (OrbitMath.TAU_F * i) / sides
            data[(i + 1) * 2] = cos(ang)
            data[(i + 1) * 2 + 1] = sin(ang)
        }
        return toFloatBuffer(data)
    }

    private fun buildDeltaShipBuffer(): FloatBuffer {
        val data = floatArrayOf(
            0f, 0f,
            1.4f, 0f,
            -0.95f, -0.92f,
            -0.48f, 0f,
            -0.95f, 0.92f,
            1.4f, 0f
        )
        return toFloatBuffer(data)
    }

    private fun toFloatBuffer(data: FloatArray): FloatBuffer {
        return ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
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

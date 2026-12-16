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
import java.nio.ShortBuffer
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Moteur de rendu 3D complet en OpenGL ES 3.0 :
 * - Éclairage directionnel + lumière du cœur + lumière du vaisseau + brouillard exponentiel + tone mapping
 * - 5 vaisseaux 3D distincts (Orbe, Delta, Prisme, Nova, Oméga) + auras + banking
 * - Cœur vivant évolutif (cage wireframe, anneaux, halo additif, pétales de PV Boss)
 * - 3 orbites toriques lumineuses + grille polaire + biomes (720 étoiles 3D, nébuleuses, poussière)
 * - Obstacles 3D, rubans laser balayés, particules octaédriques, traînées et ondes de choc
 */
class Renderer3D {

    private val scaleS = 0.05f // R_OUTER 190 -> 9.5 unités 3D
    private val camera = Camera3D()

    private var surfaceW = 1
    private var surfaceH = 1

    // Programmes GLSL
    private var litProgram = 0
    private var pointProgram = 0
    private var glowProgram = 0

    // Locations shader 3D éclairé
    private var litPosLoc = -1
    private var litNormLoc = -1
    private var litMvpLoc = -1
    private var litModelLoc = -1
    private var litBaseColLoc = -1
    private var litEmissiveColLoc = -1
    private var litAlphaLoc = -1
    private var litUnlitLoc = -1
    private var litCoreLightColLoc = -1
    private var litPlayerPosLoc = -1
    private var litPlayerColLoc = -1
    private var litFogColLoc = -1
    private var litCamPosLoc = -1

    // Locations shader étoiles / poussière
    private var ptPosLoc = -1
    private var ptColLoc = -1
    private var ptMvpLoc = -1
    private var ptSizeLoc = -1
    private var ptAlphaLoc = -1
    private var ptTintLoc = -1

    // Locations shader nébuleuses / halo additif
    private var glowPosLoc = -1
    private var glowUvLoc = -1
    private var glowMvpLoc = -1
    private var glowColALoc = -1
    private var glowColBLoc = -1
    private var glowAlphaLoc = -1
    private var glowOrganicLoc = -1

    // Maillages 3D pré-générés
    private lateinit var meshSphereLow: Mesh3D
    private lateinit var meshSphereMed: Mesh3D
    private lateinit var meshOcta: Mesh3D
    private lateinit var meshTetra: Mesh3D
    private lateinit var meshIco: Mesh3D
    private lateinit var meshTorusKnot: Mesh3D
    private lateinit var meshCone4: Mesh3D
    private lateinit var meshCone8: Mesh3D
    private lateinit var meshBox: Mesh3D
    private lateinit var meshTorusUnit: Mesh3D
    private lateinit var meshTorusThin: Mesh3D
    private lateinit var meshWaveDisc: Mesh3D
    private lateinit var meshPolarGrid: Mesh3D
    private lateinit var orbitMeshes: Array<Mesh3D>
    private lateinit var coreCageMeshes: Array<Mesh3D>
    private lateinit var shieldWireMesh: Mesh3D

    // Champ d'étoiles 3D et poussière cosmique (VBOs dédiés)
    private var starVbo = 0
    private val maxStars = 720
    private var dustVbo = 0
    private val dustCount = 140

    // Quad billboard (pos + uv) pour halos et nébuleuses
    private val quadBuf: FloatBuffer = createBillboardQuadBuffer()

    // Buffers dynamiques pré-alloués pour les rubans laser et lignes de visée
    private val beamSegs = 24
    private val beamVertData = FloatArray((beamSegs + 1) * 2 * 6)
    private val beamVertBuf: FloatBuffer = ByteBuffer.allocateDirect(beamVertData.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val beamIndexBuf: ShortBuffer = createBeamIndexBuffer(beamSegs)
    private val beamLineData = FloatArray(12)
    private val beamLineBuf: FloatBuffer = ByteBuffer.allocateDirect(beamLineData.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()

    // Matrices réutilisées (zéro allocation)
    private val modelM = FloatArray(16)
    private val subModelM = FloatArray(16)
    private val shipBaseM = FloatArray(16)
    private val mvpM = FloatArray(16)
    private val projOut = FloatArray(2)

    fun initGl() {
        litProgram = createProgram(LIT_VERT, LIT_FRAG)
        litPosLoc = GLES30.glGetAttribLocation(litProgram, "aPos")
        litNormLoc = GLES30.glGetAttribLocation(litProgram, "aNorm")
        litMvpLoc = GLES30.glGetUniformLocation(litProgram, "uMvp")
        litModelLoc = GLES30.glGetUniformLocation(litProgram, "uModel")
        litBaseColLoc = GLES30.glGetUniformLocation(litProgram, "uBaseColor")
        litEmissiveColLoc = GLES30.glGetUniformLocation(litProgram, "uEmissive")
        litAlphaLoc = GLES30.glGetUniformLocation(litProgram, "uAlpha")
        litUnlitLoc = GLES30.glGetUniformLocation(litProgram, "uUnlit")
        litCoreLightColLoc = GLES30.glGetUniformLocation(litProgram, "uCoreLightCol")
        litPlayerPosLoc = GLES30.glGetUniformLocation(litProgram, "uPlayerPos")
        litPlayerColLoc = GLES30.glGetUniformLocation(litProgram, "uPlayerCol")
        litFogColLoc = GLES30.glGetUniformLocation(litProgram, "uFogColor")
        litCamPosLoc = GLES30.glGetUniformLocation(litProgram, "uCamPos")

        pointProgram = createProgram(POINT_VERT, POINT_FRAG)
        ptPosLoc = GLES30.glGetAttribLocation(pointProgram, "aPos")
        ptColLoc = GLES30.glGetAttribLocation(pointProgram, "aCol")
        ptMvpLoc = GLES30.glGetUniformLocation(pointProgram, "uMvp")
        ptSizeLoc = GLES30.glGetUniformLocation(pointProgram, "uSize")
        ptAlphaLoc = GLES30.glGetUniformLocation(pointProgram, "uAlpha")
        ptTintLoc = GLES30.glGetUniformLocation(pointProgram, "uTint")

        glowProgram = createProgram(GLOW_VERT, GLOW_FRAG)
        glowPosLoc = GLES30.glGetAttribLocation(glowProgram, "aPos")
        glowUvLoc = GLES30.glGetAttribLocation(glowProgram, "aUv")
        glowMvpLoc = GLES30.glGetUniformLocation(glowProgram, "uMvp")
        glowColALoc = GLES30.glGetUniformLocation(glowProgram, "uColA")
        glowColBLoc = GLES30.glGetUniformLocation(glowProgram, "uColB")
        glowAlphaLoc = GLES30.glGetUniformLocation(glowProgram, "uAlpha")
        glowOrganicLoc = GLES30.glGetUniformLocation(glowProgram, "uOrganic")

        // Construction & upload GPU des maillages
        meshSphereLow = MeshBuilder3D.createSphere(1f, 8, 12).apply { uploadToGpu() }
        meshSphereMed = MeshBuilder3D.createSphere(1f, 14, 20).apply { uploadToGpu() }
        meshOcta = MeshBuilder3D.createOctahedron(1f).apply { uploadToGpu() }
        meshTetra = MeshBuilder3D.createTetrahedron(1f).apply { uploadToGpu() }
        meshIco = MeshBuilder3D.createIcosahedron(1f).apply { uploadToGpu() }
        meshTorusKnot = MeshBuilder3D.createTorusKnot(0.62f, 0.20f, 32, 6).apply { uploadToGpu() }
        meshCone4 = MeshBuilder3D.createCone(1f, 2f, 4).apply { uploadToGpu() }
        meshCone8 = MeshBuilder3D.createCone(1f, 2f, 8).apply { uploadToGpu() }
        meshBox = MeshBuilder3D.createBox(1f, 1f, 1f).apply { uploadToGpu() }
        meshTorusUnit = MeshBuilder3D.createTorusXZ(1f, 0.065f, 44, 8).apply { uploadToGpu() }
        meshTorusThin = MeshBuilder3D.createTorusXZ(1f, 0.036f, 40, 8).apply { uploadToGpu() }
        meshWaveDisc = MeshBuilder3D.createFlatRingXZ(0.68f, 1.0f, 44).apply { uploadToGpu() }
        meshPolarGrid = MeshBuilder3D.createPolarGridXZ(OrbitConfig.ORBIT_RADII[2] * scaleS + 1.4f, 12, 3, 64).apply { uploadToGpu() }

        orbitMeshes = Array(3) { o ->
            MeshBuilder3D.createTorusXZ(OrbitConfig.ORBIT_RADII[o] * scaleS, 0.055f, 80, 10).apply { uploadToGpu() }
        }

        coreCageMeshes = arrayOf(
            MeshBuilder3D.toWireframe(MeshBuilder3D.createTetrahedron(1f)).apply { uploadToGpu() },
            MeshBuilder3D.toWireframe(MeshBuilder3D.createOctahedron(1f)).apply { uploadToGpu() },
            MeshBuilder3D.toWireframe(MeshBuilder3D.createIcosahedron(1f)).apply { uploadToGpu() }
        )
        shieldWireMesh = MeshBuilder3D.toWireframe(MeshBuilder3D.createSphere(1f, 10, 14)).apply { uploadToGpu() }

        buildStarfieldVbo()
        buildDustVbo()
    }

    fun resize(width: Int, height: Int) {
        surfaceW = width.coerceAtLeast(1)
        surfaceH = height.coerceAtLeast(1)
        camera.resize(surfaceW, surfaceH)
    }

    fun render(snap: RenderSnapshot, quality: QualityPreset, floatsOut: FloatingTextBuffer) {
        if (litProgram == 0) return

        val theme = OrbitCatalog.findTheme(snap.themeId)
        val bgArgb = if (snap.themeId == "auto") snap.chapter.bg0Argb else theme.bg0Argb
        val orbitArgb = if (snap.themeId == "auto") snap.chapter.orbitArgb else theme.orbitArgb
        val nebAArgb = if (snap.themeId == "auto") snap.chapter.nebulaAArgb else theme.orbitArgb
        val nebBArgb = if (snap.themeId == "auto") snap.chapter.nebulaBArgb else 0xFFB86BFF.toInt()
        val accentArgb = if (snap.themeId == "auto") snap.chapter.accentArgb else theme.orbitArgb
        val skin = OrbitCatalog.findSkin(snap.skinId)

        val world = snap.world
        val p = world.player
        val alpha = snap.alpha
        val pAngle = OrbitMath.lerpAngle(p.prevAngle, p.angle, alpha)
        val pRad = OrbitMath.lerp(p.prevR, p.r, alpha)
        val px = cos(pAngle) * pRad * scaleS
        val pz = sin(pAngle) * pRad * scaleS

        // 1. Mise à jour caméra 3D
        camera.update(
            px = px,
            pz = pz,
            player = p,
            state = snap.state,
            bossActive = world.boss.active,
            shakeTime = snap.shakeTime,
            shakeMag = snap.shakeMag,
            reducedMotion = snap.reducedMotion
        )

        // 2. Effacement fond + profondeur
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(true)
        GLES30.glClearColor(red(bgArgb), green(bgArgb), blue(bgArgb), 1.0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 3. Biome de fond : Étoiles 3D, Nébuleuses additives, Poussière cosmique
        drawBackdrop(snap, quality, nebAArgb, nebBArgb, accentArgb)

        // 4. Activation du shader 3D éclairé
        GLES30.glUseProgram(litProgram)
        GLES30.glEnableVertexAttribArray(litPosLoc)
        GLES30.glEnableVertexAttribArray(litNormLoc)

        val boss = world.boss
        val tierCol = if (boss.active) OrbitConfig.COL_PINK else OrbitCatalog.TIER_COLS[(snap.chapterNum - 1).coerceIn(0, 9)]
        GLES30.glUniform3f(litCoreLightColLoc, red(tierCol), green(tierCol), blue(tierCol))
        GLES30.glUniform3f(litPlayerPosLoc, px, 1.0f, pz)
        val pLightCol = if (p.overdrive > 0f) OrbitConfig.COL_GOLD else skin.colorArgb
        GLES30.glUniform3f(litPlayerColLoc, red(pLightCol), green(pLightCol), blue(pLightCol))
        GLES30.glUniform3f(litFogColLoc, red(bgArgb), green(bgArgb), blue(bgArgb))
        GLES30.glUniform3f(litCamPosLoc, camera.camX, camera.camY, camera.camZ)

        // 5. Grille polaire & 3 orbites toriques
        GLES30.glDepthMask(false)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        Matrix.setIdentityM(modelM, 0)
        Matrix.translateM(modelM, 0, 0f, -0.32f, 0f)
        GLES30.glLineWidth(1.5f)
        drawMesh(meshPolarGrid, modelM, 0xFF1B2B55.toInt(), 0xFF132042.toInt(), 0.28f, unlit = true)

        GLES30.glDepthMask(true)
        for (o in 0..2) {
            val active = p.orbit == o
            Matrix.setIdentityM(modelM, 0)
            Matrix.scaleM(modelM, 0, 1f, if (active) 1.55f else 0.85f, 1f)
            drawMesh(
                orbitMeshes[o],
                modelM,
                orbitArgb,
                orbitArgb,
                alpha = if (active) 0.92f else 0.28f,
                unlit = false,
                emissiveBoost = if (active) 0.95f else 0.35f
            )
        }

        // 6. Cœur central vivant & Pétales de PV du Boss
        drawLivingCore(snap, tierCol)

        // 7. Étoile 3D & Pouvoir 3D
        drawCollectibles(snap, alpha)

        // 8. Obstacles 3D
        drawObstacles(snap, alpha, p.slow > 0f)

        // 9. Vaisseau 3D du joueur (5 skins + banking + auras)
        val showPlayer = snap.state != GameState.GAMEOVER
        if (showPlayer) {
            drawPlayerShip(snap, px, pz, pAngle, skin)
        }

        // 10. Pass additif transparent (traînées, rayons laser, onde de choc, particules, halo du cœur)
        GLES30.glDepthMask(false)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)

        if (showPlayer && !snap.reducedMotion) {
            drawPlayerTrail(world, if (p.overdrive > 0f) OrbitConfig.COL_GOLD else skin.colorArgb)
        }
        drawMeteorTrails(world, alpha, p.slow > 0f, snap.reducedMotion)
        drawSweeperBeams(world, snap.ambientTime, snap.reducedMotion)
        drawShockwave(world)
        drawParticles(world, quality)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
        GLES30.glDisableVertexAttribArray(litPosLoc)
        GLES30.glDisableVertexAttribArray(litNormLoc)

        // Halo additif du cœur central (billboard face caméra)
        val corePulse = (if (snap.reducedMotion) 1f else 1f + sin(snap.ambientTime * (3.2f + snap.chapterNum * 0.25f)) * 0.07f) +
            world.coreReact.pulse * 0.24f
        val haloCol = if (boss.active && boss.hitFlash > 0f) OrbitConfig.COL_GOLD else tierCol
        drawGlowBillboard(0f, 0.1f, 0f, (if (boss.active) 7.2f else 5.4f) * corePulse, 0xFFFFFFFF.toInt(), haloCol, 0.72f, organic = false)

        GLES30.glDepthMask(true)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        // 11. Projection des textes flottants 3D -> 2D
        projectFloatingTexts(world, floatsOut)
    }

    private fun drawBackdrop(
        snap: RenderSnapshot,
        quality: QualityPreset,
        nebA: Int,
        nebB: Int,
        accent: Int
    ) {
        GLES30.glDepthMask(false)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)

        // Nébuleuses douces organiques (désactivées en qualité Basse)
        if (quality.nebulaEnabled) {
            val t = if (snap.reducedMotion) 0f else snap.ambientTime
            drawGlowBillboard(-19f + sin(t * 0.14f) * 2.2f, -14f, -18f, 48f, nebA, nebB, 0.36f, organic = true)
            drawGlowBillboard(21f, -16f, 13f + cos(t * 0.12f) * 2.4f, 52f, nebB, accent, 0.34f, organic = true)
            drawGlowBillboard(2f, -20f, -24f, 56f, accent, nebA, 0.22f, organic = true)
        }

        // Champ d'étoiles 3D
        GLES30.glUseProgram(pointProgram)
        GLES30.glEnableVertexAttribArray(ptPosLoc)
        GLES30.glEnableVertexAttribArray(ptColLoc)

        val t = if (snap.reducedMotion) 0f else snap.ambientTime
        Matrix.setIdentityM(modelM, 0)
        Matrix.rotateM(modelM, 0, t * 1.4f, 0f, 1f, 0f)
        Matrix.rotateM(modelM, 0, sin(t * 0.08f) * 3f, 1f, 0f, 0f)
        Matrix.multiplyMM(mvpM, 0, camera.viewProjMatrix, 0, modelM, 0)
        GLES30.glUniformMatrix4fv(ptMvpLoc, 1, false, mvpM, 0)
        GLES30.glUniform1f(ptSizeLoc, 4.2f)
        GLES30.glUniform1f(ptAlphaLoc, 0.85f)
        GLES30.glUniform3f(ptTintLoc, 1f, 1f, 1f)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, starVbo)
        GLES30.glVertexAttribPointer(ptPosLoc, 3, GLES30.GL_FLOAT, false, 6 * 4, 0)
        GLES30.glVertexAttribPointer(ptColLoc, 3, GLES30.GL_FLOAT, false, 6 * 4, 3 * 4)
        GLES30.glDrawArrays(GLES30.GL_POINTS, 0, min(maxStars, quality.starCount))

        // Poussière cosmique flottante (qualité Moyenne / Haute)
        if (quality != QualityPreset.LOW) {
            Matrix.setIdentityM(modelM, 0)
            Matrix.rotateM(modelM, 0, -t * 3.4f, 0f, 1f, 0f)
            Matrix.multiplyMM(mvpM, 0, camera.viewProjMatrix, 0, modelM, 0)
            GLES30.glUniformMatrix4fv(ptMvpLoc, 1, false, mvpM, 0)
            GLES30.glUniform1f(ptSizeLoc, 3.0f)
            GLES30.glUniform1f(ptAlphaLoc, 0.45f)
            GLES30.glUniform3f(ptTintLoc, red(accent), green(accent), blue(accent))

            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, dustVbo)
            GLES30.glVertexAttribPointer(ptPosLoc, 3, GLES30.GL_FLOAT, false, 6 * 4, 0)
            GLES30.glVertexAttribPointer(ptColLoc, 3, GLES30.GL_FLOAT, false, 6 * 4, 3 * 4)
            GLES30.glDrawArrays(GLES30.GL_POINTS, 0, dustCount)
        }

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glDisableVertexAttribArray(ptPosLoc)
        GLES30.glDisableVertexAttribArray(ptColLoc)
        GLES30.glDepthMask(true)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun drawLivingCore(snap: RenderSnapshot, tierCol: Int) {
        val boss = snap.world.boss
        val react = snap.world.coreReact
        val pulse = (if (snap.reducedMotion) 1f else 1f + sin(snap.ambientTime * (3.2f + snap.chapterNum * 0.25f)) * 0.07f) +
            react.pulse * 0.24f
        val isFlash = boss.active && boss.hitFlash > 0f
        val coreR = OrbitConfig.CORE_RADIUS * scaleS

        // Noyau blanc interne
        Matrix.setIdentityM(modelM, 0)
        Matrix.scaleM(modelM, 0, coreR * 0.52f * pulse, coreR * 0.52f * pulse, coreR * 0.52f * pulse)
        drawMesh(meshSphereMed, modelM, if (isFlash) OrbitConfig.COL_GOLD else OrbitConfig.COL_CORE, OrbitConfig.COL_CORE, 1f, unlit = true)

        // Cage polyédrique wireframe évolutive
        val cageIdx = ((snap.chapterNum - 1) / 3).coerceIn(0, coreCageMeshes.lastIndex)
        val cageScale = coreR * 0.94f * pulse * if (boss.active) 1.28f else 1f
        Matrix.setIdentityM(modelM, 0)
        if (!snap.reducedMotion) {
            Matrix.rotateM(modelM, 0, react.ringSpin * 46f, 0f, 1f, 0f)
            Matrix.rotateM(modelM, 0, react.ringSpin * 26f, 1f, 0f, 0f)
        }
        Matrix.scaleM(modelM, 0, cageScale, cageScale, cageScale)
        GLES30.glLineWidth(if (boss.active) 3.2f else 2.2f)
        val cageCol = if (isFlash) OrbitConfig.COL_CORE else tierCol
        drawMesh(coreCageMeshes[cageIdx], modelM, cageCol, cageCol, 0.9f, unlit = true)

        // Double anneau gyroscopique du cœur
        Matrix.setIdentityM(modelM, 0)
        if (!snap.reducedMotion) {
            Matrix.rotateM(modelM, 0, 90f + sin(snap.ambientTime * 1.4f) * 26f, 1f, 0f, 0f)
            Matrix.rotateM(modelM, 0, react.ringSpin * 57f, 0f, 0f, 1f)
        }
        Matrix.scaleM(modelM, 0, coreR * 1.32f, coreR * 1.32f, coreR * 1.32f)
        drawMesh(meshTorusThin, modelM, cageCol, cageCol, 0.78f, unlit = true)

        Matrix.setIdentityM(modelM, 0)
        Matrix.rotateM(modelM, 0, 60f, 1f, 0f, 0f)
        if (!snap.reducedMotion) {
            Matrix.rotateM(modelM, 0, -react.ringSpin * 66f, 0f, 1f, 0f)
        }
        Matrix.scaleM(modelM, 0, coreR * 1.62f, coreR * 1.62f, coreR * 1.62f)
        drawMesh(meshTorusThin, modelM, cageCol, cageCol, 0.62f, unlit = true)

        // Pétales de PV du Boss (octaèdres dorés orbitaux)
        if (boss.active && boss.maxHp > 0) {
            val pr = (OrbitConfig.CORE_RADIUS + 22f) * scaleS
            for (i in 0 until boss.maxHp) {
                val a = boss.angle + (OrbitMath.TAU_F * i) / boss.maxHp
                val alive = i < boss.hp
                val sc = if (alive) 0.28f else 0.13f
                Matrix.setIdentityM(modelM, 0)
                Matrix.translateM(modelM, 0, cos(a) * pr, 0.45f + sin(snap.ambientTime * 4f + i) * 0.16f, sin(a) * pr)
                Matrix.rotateM(modelM, 0, (snap.ambientTime * 2.5f + i) * 57f, 0f, 1f, 0f)
                Matrix.scaleM(modelM, 0, sc, sc, sc)
                drawMesh(
                    meshOcta,
                    modelM,
                    if (alive) OrbitConfig.COL_GOLD else 0xFF333A55.toInt(),
                    if (alive) 0xFFFFAA00.toInt() else 0xFF111420.toInt(),
                    1f,
                    unlit = false,
                    emissiveBoost = if (alive) 0.9f else 0.1f
                )
            }
        }
    }

    private fun drawCollectibles(snap: RenderSnapshot, alpha: Float) {
        val star = snap.world.starItem
        if (star.active) {
            val sr = OrbitMath.lerp(star.prevR, star.r, alpha) * scaleS
            val sa = OrbitMath.lerpAngle(star.prevA, star.a, alpha)
            val bob = if (snap.reducedMotion) 0f else sin(snap.ambientTime * 5f) * 0.14f
            val sc = OrbitConfig.STAR_RADIUS * scaleS * (if (star.isBossCore) 1.38f else 1.05f)

            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, cos(sa) * sr, 0.34f + bob, sin(sa) * sr)
            if (!snap.reducedMotion) {
                Matrix.rotateM(modelM, 0, snap.ambientTime * 195f, 0f, 1f, 0f)
                Matrix.rotateM(modelM, 0, snap.ambientTime * 105f, 1f, 0f, 0f)
            }
            Matrix.scaleM(modelM, 0, sc, sc, sc)
            drawMesh(meshOcta, modelM, OrbitConfig.COL_GOLD, 0xFFFFBB00.toInt(), 1f, unlit = false, emissiveBoost = 0.95f)

            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, cos(sa) * sr, 0.34f + bob, sin(sa) * sr)
            Matrix.scaleM(modelM, 0, sc * 1.42f, sc * 1.42f, sc * 1.42f)
            drawMesh(meshTorusThin, modelM, 0xFFFFF3A0.toInt(), 0xFFFFF3A0.toInt(), 0.7f, unlit = true)
        }

        val pw = snap.world.powerItem
        if (pw.active) {
            val pr = OrbitMath.lerp(pw.prevR, pw.r, alpha) * scaleS
            val pa = OrbitMath.lerpAngle(pw.prevA, pw.a, alpha)
            val bob = if (snap.reducedMotion) 0f else sin(snap.ambientTime * 4.5f) * 0.14f
            val col = pw.type.colorArgb
            val sc = OrbitConfig.POWER_RADIUS * scaleS * 0.92f

            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, cos(pa) * pr, 0.36f + bob, sin(pa) * pr)
            if (!snap.reducedMotion) {
                Matrix.rotateM(modelM, 0, snap.ambientTime * 160f, 0f, 1f, 0f)
            }
            Matrix.scaleM(modelM, 0, sc, sc, sc)
            drawMesh(meshIco, modelM, col, col, 1f, unlit = false, emissiveBoost = 0.85f)

            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, cos(pa) * pr, 0.36f + bob, sin(pa) * pr)
            if (!snap.reducedMotion) {
                Matrix.rotateM(modelM, 0, snap.ambientTime * 125f, 1f, 0f, 0f)
            }
            Matrix.scaleM(modelM, 0, sc * 1.45f, sc * 1.45f, sc * 1.45f)
            drawMesh(meshTorusThin, modelM, col, col, 0.82f, unlit = true)
        }
    }

    private fun drawObstacles(snap: RenderSnapshot, alpha: Float, isSlow: Boolean) {
        val obstacles = snap.world.obstacles
        for (i in obstacles.indices) {
            val m = obstacles[i]
            if (!m.active) continue
            val mr = OrbitMath.lerp(m.prevR, m.r, alpha) * scaleS
            val ma = OrbitMath.lerpAngle(m.prevA, m.a, alpha)
            val mx = cos(ma) * mr
            val mz = sin(ma) * mr

            val pulsarScale = if (m.isPulsar && !snap.reducedMotion) {
                0.74f + 0.42f * abs(sin(snap.ambientTime * 11f + i))
            } else 1f
            val sc = m.rad * scaleS * pulsarScale

            val mesh: Mesh3D
            val baseCol: Int
            val emCol: Int
            when (m.kind) {
                ObstacleKind.SPLITTER -> {
                    mesh = meshOcta
                    baseCol = OrbitConfig.COL_SPLIT
                    emCol = 0xFFCC4400.toInt()
                }
                ObstacleKind.SHARD -> {
                    mesh = meshTetra
                    baseCol = 0xFFFFAA44.toInt()
                    emCol = 0xFFFF5500.toInt()
                }
                ObstacleKind.MAGNETIC -> {
                    mesh = meshTorusKnot
                    baseCol = OrbitConfig.COL_MAG
                    emCol = 0xFF7A22DD.toInt()
                }
                else -> {
                    mesh = meshIco
                    baseCol = if (isSlow) 0xFF7CC4FF.toInt() else OrbitConfig.COL_PINK
                    emCol = if (isSlow) 0xFF2266CC.toInt() else 0xFFB81058.toInt()
                }
            }

            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, mx, 0.24f, mz)
            if (!snap.reducedMotion) {
                val rx = snap.ambientTime * (if (m.kind == ObstacleKind.SHARD) 340f else 135f) + i * 35f
                val ry = snap.ambientTime * (if (m.kind == ObstacleKind.SPLITTER) 240f else 110f) + i * 24f
                Matrix.rotateM(modelM, 0, rx, 1f, 0f, 0f)
                Matrix.rotateM(modelM, 0, ry, 0f, 1f, 0f)
            }
            Matrix.scaleM(modelM, 0, sc, sc, sc)
            drawMesh(mesh, modelM, baseCol, emCol, 1f, unlit = false, emissiveBoost = 0.85f)

            // Anneau Halte
            if (m.holdR > 0f && m.r <= m.holdR + 4f && m.holdT > 0f) {
                Matrix.setIdentityM(modelM, 0)
                Matrix.translateM(modelM, 0, mx, 0.24f, mz)
                Matrix.scaleM(modelM, 0, sc * 1.48f, sc * 1.48f, sc * 1.48f)
                drawMesh(meshTorusUnit, modelM, 0xFFFFD6EA.toInt(), 0xFFFFD6EA.toInt(), 0.82f, unlit = true)
            }
        }
    }

    private fun drawPlayerShip(snap: RenderSnapshot, px: Float, pz: Float, pAngle: Float, skin: com.aponanii.orbit.engine.SkinDef) {
        val p = snap.world.player
        val pr = OrbitConfig.PLAYER_RADIUS * scaleS
        val t = snap.ambientTime
        val dirOffset = if (snap.orbitDir < 0) 180f else 0f
        val tangentYDeg = -(pAngle * 180f / OrbitMath.PI_F) + dirOffset
        val bankSign = if (snap.orbitDir < 0) -1f else 1f
        val bankDeg = if (!snap.reducedMotion && p.transT < 1f) {
            (if (p.toR > p.fromR) -28f else 28f) * bankSign * sin(p.transT * OrbitMath.PI_F)
        } else 0f

        Matrix.setIdentityM(shipBaseM, 0)
        Matrix.translateM(shipBaseM, 0, px, 0.28f, pz)
        Matrix.rotateM(shipBaseM, 0, tangentYDeg, 0f, 1f, 0f)
        Matrix.rotateM(shipBaseM, 0, bankDeg, 0f, 0f, 1f)

        val mainCol = if (p.overdrive > 0f) OrbitConfig.COL_GOLD else skin.colorArgb
        val accCol = if (p.overdrive > 0f) OrbitConfig.COL_CORE else skin.accentArgb

        when (skin.id) {
            "delta" -> {
                // Nez fuselé
                drawShipPart(shipBaseM, meshCone4, 0f, 0f, 0f, 90f, 0f, 0f, pr * 0.72f, pr * 1.32f, pr * 0.72f, mainCol, mainCol, false, 0.7f)
                // Ailes
                drawShipPart(shipBaseM, meshBox, 0f, 0f, -pr * 0.35f, 0f, 0f, 0f, pr * 2.65f, pr * 0.16f, pr * 0.92f, mainCol, mainCol, false, 0.65f)
                // Ailerons gauche & droite
                drawShipPart(shipBaseM, meshBox, -pr * 1.25f, pr * 0.16f, -pr * 0.48f, 0f, 0f, 16f, pr * 0.16f, pr * 0.65f, pr * 0.60f, mainCol, mainCol, false, 0.65f)
                drawShipPart(shipBaseM, meshBox, pr * 1.25f, pr * 0.16f, -pr * 0.48f, 0f, 0f, -16f, pr * 0.16f, pr * 0.65f, pr * 0.60f, mainCol, mainCol, false, 0.65f)
                // Cockpit
                drawShipPart(shipBaseM, meshSphereLow, 0f, pr * 0.24f, pr * 0.18f, 0f, 0f, 0f, pr * 0.36f, pr * 0.36f, pr * 0.36f, accCol, accCol, true, 1f)
                // Flamme réacteur
                val fl = if (snap.reducedMotion) 1f else 0.85f + sin(t * 24f) * 0.25f
                drawShipPart(shipBaseM, meshCone8, 0f, 0f, -pr * 1.25f, -90f, 0f, 0f, pr * 0.34f, pr * 0.48f * fl, pr * 0.34f, 0xFFB8FFF0.toInt(), 0xFFB8FFF0.toInt(), true, 1f)
            }
            "prism" -> {
                drawShipPart(shipBaseM, meshOcta, 0f, 0f, 0f, 0f, t * 90f, 0f, pr * 1.18f, pr * 1.18f, pr * 1.18f, mainCol, 0xFFFFAA00.toInt(), false, 0.9f)
                val satA = if (snap.reducedMotion) 0f else t * 2.8f
                val sx = cos(satA) * pr * 1.65f
                val sz = sin(satA) * pr * 1.65f
                drawShipPart(shipBaseM, meshOcta, sx, 0f, sz, 0f, 0f, 0f, pr * 0.34f, pr * 0.34f, pr * 0.34f, accCol, accCol, true, 1f)
                drawShipPart(shipBaseM, meshOcta, -sx, 0f, -sz, 0f, 0f, 0f, pr * 0.34f, pr * 0.34f, pr * 0.34f, accCol, accCol, true, 1f)
            }
            "nova" -> {
                val rDeg = if (snap.reducedMotion) 0f else t * 145f
                drawShipPart(shipBaseM, meshTorusUnit, 0f, 0f, 0f, rDeg * 0.6f, rDeg, 0f, pr * 1.12f, pr * 1.12f, pr * 1.12f, mainCol, 0xFFA844FF.toInt(), false, 0.95f)
                drawShipPart(shipBaseM, meshTorusUnit, 0f, 0f, 0f, rDeg * 0.6f + 90f, rDeg + 90f, 0f, pr * 1.12f, pr * 1.12f, pr * 1.12f, mainCol, 0xFFA844FF.toInt(), false, 0.95f)
                drawShipPart(shipBaseM, meshSphereLow, 0f, 0f, 0f, 0f, 0f, 0f, pr * 0.48f, pr * 0.48f, pr * 0.48f, 0xFFFF9BE8.toInt(), 0xFFFF9BE8.toInt(), true, 1f)
            }
            "omega" -> {
                drawShipPart(shipBaseM, meshIco, 0f, 0f, 0f, 0f, t * 70f, 0f, pr * 0.94f, pr * 0.94f, pr * 0.94f, mainCol, 0xFFFF8800.toInt(), false, 0.95f)
                val crownSpin = if (snap.reducedMotion) 0f else t * 150f
                drawShipPart(shipBaseM, meshTorusUnit, 0f, 0f, 0f, 20f, crownSpin, 0f, pr * 1.44f, pr * 1.44f, pr * 1.44f, OrbitConfig.COL_CORE, OrbitConfig.COL_CORE, true, 1f)
                for (i in 0..3) {
                    val a = crownSpin * (OrbitMath.PI_F / 180f) + i * OrbitMath.PI_F * 0.5f
                    drawShipPart(
                        shipBaseM, meshOcta,
                        cos(a) * pr * 1.55f, 0f, sin(a) * pr * 1.55f,
                        0f, 0f, 0f, pr * 0.24f, pr * 0.24f, pr * 0.24f,
                        0xFFFFF2A6.toInt(), 0xFFFFF2A6.toInt(), true, 1f
                    )
                }
            }
            else -> {
                // Orbe Cyan classique
                drawShipPart(shipBaseM, meshSphereMed, 0f, 0f, 0f, 0f, 0f, 0f, pr * 0.92f, pr * 0.92f, pr * 0.92f, mainCol, mainCol, false, 0.85f)
                drawShipPart(shipBaseM, meshSphereLow, 0f, 0f, 0f, 0f, 0f, 0f, pr * 0.42f, pr * 0.42f, pr * 0.42f, OrbitConfig.COL_CORE, OrbitConfig.COL_CORE, true, 1f)
                val gRot = if (snap.reducedMotion) 0f else t * 160f
                drawShipPart(shipBaseM, meshTorusThin, 0f, 0f, 0f, 75f + gRot * 0.4f, gRot, 0f, pr * 1.28f, pr * 1.28f, pr * 1.28f, OrbitConfig.COL_CORE, OrbitConfig.COL_CORE, true, 0.88f)
            }
        }

        // Auras (Bouclier, Aimant, Surcharge)
        GLES30.glDepthMask(false)
        if (p.shield > 0f && !(p.shield < 2f && !snap.reducedMotion && sin(t * 18f) < 0f)) {
            GLES30.glLineWidth(2.0f)
            drawShipPart(shipBaseM, shieldWireMesh, 0f, 0f, 0f, 0f, t * 80f, 0f, pr * 1.68f, pr * 1.68f, pr * 1.68f, OrbitConfig.COL_MINT, OrbitConfig.COL_MINT, true, 0.55f)
        }
        if (p.magnet > 0f) {
            val ms = 1f + if (snap.reducedMotion) 0f else sin(t * 8f) * 0.14f
            drawShipPart(shipBaseM, meshTorusThin, 0f, 0f, 0f, 0f, 0f, 0f, pr * 2.1f * ms, pr * 2.1f * ms, pr * 2.1f * ms, OrbitConfig.COL_VIOLET, OrbitConfig.COL_VIOLET, true, 0.82f)
        }
        if (p.overdrive > 0f) {
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            val os = 1f + if (snap.reducedMotion) 0f else sin(t * 16f) * 0.16f
            drawShipPart(shipBaseM, meshSphereLow, 0f, 0f, 0f, 0f, 0f, 0f, pr * 2.25f * os, pr * 2.25f * os, pr * 2.25f * os, OrbitConfig.COL_GOLD, OrbitConfig.COL_GOLD, true, 0.36f)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        }
        GLES30.glDepthMask(true)
    }

    private fun drawShipPart(
        parentM: FloatArray,
        mesh: Mesh3D,
        tx: Float, ty: Float, tz: Float,
        rxDeg: Float, ryDeg: Float, rzDeg: Float,
        sx: Float, sy: Float, sz: Float,
        col: Int, emCol: Int,
        unlit: Boolean,
        alphaOrBoost: Float
    ) {
        Matrix.setIdentityM(subModelM, 0)
        Matrix.translateM(subModelM, 0, tx, ty, tz)
        if (ryDeg != 0f) Matrix.rotateM(subModelM, 0, ryDeg, 0f, 1f, 0f)
        if (rxDeg != 0f) Matrix.rotateM(subModelM, 0, rxDeg, 1f, 0f, 0f)
        if (rzDeg != 0f) Matrix.rotateM(subModelM, 0, rzDeg, 0f, 0f, 1f)
        Matrix.scaleM(subModelM, 0, sx, sy, sz)
        Matrix.multiplyMM(modelM, 0, parentM, 0, subModelM, 0)
        drawMesh(
            mesh,
            modelM,
            col,
            emCol,
            alpha = if (unlit) alphaOrBoost else 1f,
            unlit = unlit,
            emissiveBoost = if (unlit) 1f else alphaOrBoost
        )
    }

    private fun drawPlayerTrail(world: com.aponanii.orbit.engine.WorldState, col: Int) {
        val len = OrbitConfig.TRAIL_LEN
        val baseR = OrbitConfig.PLAYER_RADIUS * scaleS * 0.72f
        for (i in 0 until len) {
            val pt = world.trail[(world.trailHead - i + len) % len]
            if (!pt.valid) continue
            val f = 1f - i.toFloat() / len
            val sc = baseR * f * 0.92f
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, pt.x * scaleS, 0.22f, pt.y * scaleS)
            Matrix.scaleM(modelM, 0, sc, sc, sc)
            drawMesh(meshSphereLow, modelM, col, col, f * 0.42f, unlit = true)
        }
    }

    private fun drawMeteorTrails(world: com.aponanii.orbit.engine.WorldState, alpha: Float, isSlow: Boolean, reducedMotion: Boolean) {
        if (reducedMotion) return
        val obs = world.obstacles
        for (i in obs.indices) {
            val m = obs[i]
            if (!m.active) continue
            val mr = (OrbitMath.lerp(m.prevR, m.r, alpha) + 12f) * scaleS
            val ma = OrbitMath.lerpAngle(m.prevA, m.a, alpha) - m.va * 0.05f
            val sc = m.rad * scaleS * 0.52f
            val col = when (m.kind) {
                ObstacleKind.SPLITTER, ObstacleKind.SHARD -> OrbitConfig.COL_SPLIT
                ObstacleKind.MAGNETIC -> OrbitConfig.COL_MAG
                else -> if (isSlow) OrbitConfig.COL_ICE else OrbitConfig.COL_PINK
            }
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, cos(ma) * mr, 0.20f, sin(ma) * mr)
            Matrix.scaleM(modelM, 0, sc, sc, sc)
            drawMesh(meshSphereLow, modelM, col, col, 0.34f, unlit = true)
        }
    }

    private fun drawSweeperBeams(world: com.aponanii.orbit.engine.WorldState, ambientTime: Float, reducedMotion: Boolean) {
        val beams = world.beams
        Matrix.setIdentityM(modelM, 0)
        Matrix.multiplyMM(mvpM, 0, camera.viewProjMatrix, 0, modelM, 0)
        GLES30.glUniformMatrix4fv(litMvpLoc, 1, false, mvpM, 0)
        GLES30.glUniformMatrix4fv(litModelLoc, 1, false, modelM, 0)
        GLES30.glUniform1f(litUnlitLoc, 1f)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)

        for (i in beams.indices) {
            val b = beams[i]
            if (!b.active) continue
            val r3d = OrbitConfig.ORBIT_RADII[b.orbitIdx] * scaleS
            val isTel = b.telegraph > 0f
            val width = if (isTel) 0.16f else 0.36f
            val col = if (isTel) 0xFFFF6699.toInt() else 0xFFFF2A78.toInt()
            val alpha = if (isTel) {
                if (reducedMotion) 0.55f else 0.22f + 0.52f * abs(sin(ambientTime * 16f))
            } else 0.90f

            val rIn = r3d - width
            val rOut = r3d + width
            var ptr = 0
            for (s in 0..beamSegs) {
                val frac = s.toFloat() / beamSegs
                val ang = b.angle - b.arc + frac * b.arc * 2f
                val ca = cos(ang)
                val sa = sin(ang)
                beamVertData[ptr++] = ca * rIn; beamVertData[ptr++] = 0.08f; beamVertData[ptr++] = sa * rIn
                beamVertData[ptr++] = 0f; beamVertData[ptr++] = 1f; beamVertData[ptr++] = 0f
                beamVertData[ptr++] = ca * rOut; beamVertData[ptr++] = 0.08f; beamVertData[ptr++] = sa * rOut
                beamVertData[ptr++] = 0f; beamVertData[ptr++] = 1f; beamVertData[ptr++] = 0f
            }
            beamVertBuf.position(0)
            beamVertBuf.put(beamVertData)
            beamVertBuf.position(0)

            GLES30.glUniform3f(litBaseColLoc, red(col), green(col), blue(col))
            GLES30.glUniform3f(litEmissiveColLoc, red(col), green(col), blue(col))
            GLES30.glUniform1f(litAlphaLoc, alpha)

            GLES30.glVertexAttribPointer(litPosLoc, 3, GLES30.GL_FLOAT, false, 6 * 4, beamVertBuf)
            beamVertBuf.position(3)
            GLES30.glVertexAttribPointer(litNormLoc, 3, GLES30.GL_FLOAT, false, 6 * 4, beamVertBuf)
            beamVertBuf.position(0)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, beamSegs * 6, GLES30.GL_UNSIGNED_SHORT, beamIndexBuf)

            if (isTel) {
                beamLineData[0] = 0f; beamLineData[1] = 0.1f; beamLineData[2] = 0f
                beamLineData[3] = 0f; beamLineData[4] = 1f; beamLineData[5] = 0f
                beamLineData[6] = cos(b.angle) * r3d; beamLineData[7] = 0.1f; beamLineData[8] = sin(b.angle) * r3d
                beamLineData[9] = 0f; beamLineData[10] = 1f; beamLineData[11] = 0f
                beamLineBuf.position(0)
                beamLineBuf.put(beamLineData)
                beamLineBuf.position(0)
                GLES30.glLineWidth(2.5f)
                GLES30.glUniform1f(litAlphaLoc, alpha * 0.7f)
                GLES30.glVertexAttribPointer(litPosLoc, 3, GLES30.GL_FLOAT, false, 6 * 4, beamLineBuf)
                GLES30.glDrawArrays(GLES30.GL_LINES, 0, 2)
            }
        }
    }

    private fun drawShockwave(world: com.aponanii.orbit.engine.WorldState) {
        val wv = world.wave
        if (!wv.active) return
        val ratio = (wv.life / wv.maxLife).coerceIn(0f, 1f)
        val sc = (wv.r * scaleS).coerceAtLeast(0.2f)

        Matrix.setIdentityM(modelM, 0)
        Matrix.translateM(modelM, 0, wv.x * scaleS, 0.15f, wv.y * scaleS)
        Matrix.scaleM(modelM, 0, sc, sc, sc)
        drawMesh(meshTorusUnit, modelM, wv.colorArgb, wv.colorArgb, ratio * 0.9f, unlit = true)

        Matrix.setIdentityM(modelM, 0)
        Matrix.translateM(modelM, 0, wv.x * scaleS, 0.12f, wv.y * scaleS)
        Matrix.scaleM(modelM, 0, sc, 1f, sc)
        drawMesh(meshWaveDisc, modelM, wv.colorArgb, wv.colorArgb, ratio * 0.28f, unlit = true)
    }

    private fun drawParticles(world: com.aponanii.orbit.engine.WorldState, quality: QualityPreset) {
        val particles = world.particles
        val limit = (particles.size * quality.particlesMult).toInt().coerceAtLeast(1)
        for (i in 0 until limit) {
            val pt = particles[i]
            if (!pt.active) continue
            val ratio = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            val sc = ratio * pt.r * 0.075f
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, pt.x * scaleS, 0.28f + (1f - ratio) * 0.65f, pt.y * scaleS)
            Matrix.scaleM(modelM, 0, sc, sc, sc)
            drawMesh(meshOcta, modelM, pt.colorArgb, pt.colorArgb, ratio * 0.92f, unlit = true)
        }
    }

    private fun drawGlowBillboard(
        wx: Float, wy: Float, wz: Float,
        size: Float,
        colA: Int, colB: Int,
        alpha: Float,
        organic: Boolean
    ) {
        // Orientation face caméra à partir de la transposée de la partie rotation de viewMatrix
        val vm = camera.viewMatrix
        modelM[0] = vm[0] * size; modelM[1] = vm[4] * size; modelM[2] = vm[8] * size; modelM[3] = 0f
        modelM[4] = vm[1] * size; modelM[5] = vm[5] * size; modelM[6] = vm[9] * size; modelM[7] = 0f
        modelM[8] = vm[2] * size; modelM[9] = vm[6] * size; modelM[10] = vm[10] * size; modelM[11] = 0f
        modelM[12] = wx; modelM[13] = wy; modelM[14] = wz; modelM[15] = 1f

        Matrix.multiplyMM(mvpM, 0, camera.viewProjMatrix, 0, modelM, 0)

        GLES30.glUseProgram(glowProgram)
        GLES30.glEnableVertexAttribArray(glowPosLoc)
        GLES30.glEnableVertexAttribArray(glowUvLoc)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)

        GLES30.glUniformMatrix4fv(glowMvpLoc, 1, false, mvpM, 0)
        GLES30.glUniform3f(glowColALoc, red(colA), green(colA), blue(colA))
        GLES30.glUniform3f(glowColBLoc, red(colB), green(colB), blue(colB))
        GLES30.glUniform1f(glowAlphaLoc, alpha)
        GLES30.glUniform1f(glowOrganicLoc, if (organic) 1f else 0f)

        quadBuf.position(0)
        GLES30.glVertexAttribPointer(glowPosLoc, 3, GLES30.GL_FLOAT, false, 5 * 4, quadBuf)
        quadBuf.position(3)
        GLES30.glVertexAttribPointer(glowUvLoc, 2, GLES30.GL_FLOAT, false, 5 * 4, quadBuf)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        GLES30.glDisableVertexAttribArray(glowPosLoc)
        GLES30.glDisableVertexAttribArray(glowUvLoc)
    }

    private fun projectFloatingTexts(world: com.aponanii.orbit.engine.WorldState, floatsOut: FloatingTextBuffer) {
        floatsOut.beginFrame()
        val floats = world.floats
        for (i in floats.indices) {
            val f = floats[i]
            if (!f.active) continue
            val ratio = (f.life / f.maxLife).coerceIn(0f, 1f)
            if (camera.projectToScreen(f.x * scaleS, 0.9f + (1f - ratio) * 1.4f, f.y * scaleS, projOut)) {
                floatsOut.push(projOut[0], projOut[1], f.text, f.colorArgb, f.scale, min(1f, ratio * 1.45f))
            }
        }
        floatsOut.commitFrame()
    }

    private fun drawMesh(
        mesh: Mesh3D,
        model: FloatArray,
        baseCol: Int,
        emissiveCol: Int,
        alpha: Float,
        unlit: Boolean,
        emissiveBoost: Float = 0.7f
    ) {
        Matrix.multiplyMM(mvpM, 0, camera.viewProjMatrix, 0, model, 0)
        GLES30.glUniformMatrix4fv(litMvpLoc, 1, false, mvpM, 0)
        GLES30.glUniformMatrix4fv(litModelLoc, 1, false, model, 0)
        GLES30.glUniform3f(litBaseColLoc, red(baseCol), green(baseCol), blue(baseCol))
        GLES30.glUniform3f(litEmissiveColLoc, red(emissiveCol) * emissiveBoost, green(emissiveCol) * emissiveBoost, blue(emissiveCol) * emissiveBoost)
        GLES30.glUniform1f(litAlphaLoc, alpha)
        GLES30.glUniform1f(litUnlitLoc, if (unlit) 1f else 0f)
        mesh.draw(litPosLoc, litNormLoc)
    }

    private fun buildStarfieldVbo() {
        val data = FloatArray(maxStars * 6)
        val rng = Random(42)
        var p = 0
        for (i in 0 until maxStars) {
            val r = 38f + rng.nextFloat() * 88f
            val theta = rng.nextFloat() * OrbitMath.TAU_F
            val phi = acos(2f * rng.nextFloat() - 1f)
            data[p++] = r * sin(phi) * cos(theta)
            data[p++] = r * cos(phi) * 0.72f - 8f
            data[p++] = r * sin(phi) * sin(theta)

            // Palette stellaire bleu-blanc-violet douce
            val hue = rng.nextFloat()
            data[p++] = 0.72f + hue * 0.26f
            data[p++] = 0.80f + (1f - hue) * 0.18f
            data[p++] = 0.96f
        }
        starVbo = uploadFloatArrayVbo(data)
    }

    private fun buildDustVbo() {
        val data = FloatArray(dustCount * 6)
        val rng = Random(99)
        var p = 0
        for (i in 0 until dustCount) {
            val r = 4f + rng.nextFloat() * 14f
            val a = rng.nextFloat() * OrbitMath.TAU_F
            data[p++] = cos(a) * r
            data[p++] = -2.2f + rng.nextFloat() * 4.4f
            data[p++] = sin(a) * r
            data[p++] = 1f
            data[p++] = 1f
            data[p++] = 1f
        }
        dustVbo = uploadFloatArrayVbo(data)
    }

    private fun uploadFloatArrayVbo(data: FloatArray): Int {
        val ids = IntArray(1)
        GLES30.glGenBuffers(1, ids, 0)
        val buf = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(data)
        buf.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, buf, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        return ids[0]
    }

    private fun createBillboardQuadBuffer(): FloatBuffer {
        val quad = floatArrayOf(
            -0.5f, -0.5f, 0f, 0f, 0f,
             0.5f, -0.5f, 0f, 1f, 0f,
            -0.5f,  0.5f, 0f, 0f, 1f,
             0.5f,  0.5f, 0f, 1f, 1f
        )
        return ByteBuffer.allocateDirect(quad.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(quad)
            position(0)
        }
    }

    private fun createBeamIndexBuffer(segs: Int): ShortBuffer {
        val inds = ShortArray(segs * 6)
        var p = 0
        for (s in 0 until segs) {
            val a = (s * 2).toShort()
            val b = (a + 1).toShort()
            val c = (a + 2).toShort()
            val d = (a + 3).toShort()
            inds[p++] = a; inds[p++] = b; inds[p++] = c
            inds[p++] = b; inds[p++] = d; inds[p++] = c
        }
        return ByteBuffer.allocateDirect(inds.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().apply {
            put(inds)
            position(0)
        }
    }

    private fun red(argb: Int): Float = ((argb ushr 16) and 0xFF) / 255f
    private fun green(argb: Int): Float = ((argb ushr 8) and 0xFF) / 255f
    private fun blue(argb: Int): Float = (argb and 0xFF) / 255f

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
        private const val LIT_VERT = """#version 300 es
            uniform mat4 uMvp;
            uniform mat4 uModel;
            in vec3 aPos;
            in vec3 aNorm;
            out vec3 vWorldPos;
            out vec3 vNormal;
            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize(mat3(uModel) * aNorm);
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val LIT_FRAG = """#version 300 es
            precision mediump float;
            uniform vec3 uBaseColor;
            uniform vec3 uEmissive;
            uniform float uAlpha;
            uniform float uUnlit;
            uniform vec3 uCoreLightCol;
            uniform vec3 uPlayerPos;
            uniform vec3 uPlayerCol;
            uniform vec3 uFogColor;
            uniform vec3 uCamPos;
            in vec3 vWorldPos;
            in vec3 vNormal;
            out vec4 fragColor;
            void main() {
                vec3 col;
                if (uUnlit > 0.5) {
                    col = uBaseColor;
                } else {
                    vec3 N = normalize(vNormal);
                    vec3 V = normalize(uCamPos - vWorldPos);
                    vec3 dirL = normalize(vec3(12.0, 26.0, 16.0));
                    float diffDir = max(dot(N, dirL), 0.0);
                    vec3 H = normalize(dirL + V);
                    float spec = pow(max(dot(N, H), 0.0), 24.0) * 0.45;

                    // Lumière ponctuelle du cœur central
                    vec3 toCore = vec3(0.0, 1.2, 0.0) - vWorldPos;
                    float dCore = length(toCore);
                    float attCore = 1.0 / (1.0 + 0.045 * dCore * dCore);
                    float diffCore = max(dot(N, normalize(toCore)), 0.0) * attCore * 1.45;

                    // Lumière ponctuelle du vaisseau
                    vec3 toP = uPlayerPos - vWorldPos;
                    float dP = length(toP);
                    float attP = 1.0 / (1.0 + 0.16 * dP * dP);
                    float diffP = max(dot(N, normalize(toP)), 0.0) * attP * 0.95;

                    vec3 ambient = uBaseColor * vec3(0.42, 0.48, 0.64);
                    col = ambient
                        + uBaseColor * (diffDir * 0.85)
                        + vec3(0.85, 0.92, 1.0) * spec
                        + uBaseColor * uCoreLightCol * diffCore
                        + uBaseColor * uPlayerCol * diffP
                        + uEmissive * 0.65;

                    // Tone mapping filmic léger
                    col = (col * 1.15) / (col + vec3(0.85));
                }

                // Brouillard spatial exponentiel
                float dist = length(uCamPos - vWorldPos);
                float fog = clamp(exp(-pow(dist * 0.011, 2.0)), 0.0, 1.0);
                col = mix(uFogColor, col, fog);
                fragColor = vec4(col, uAlpha);
            }
        """

        private const val POINT_VERT = """#version 300 es
            uniform mat4 uMvp;
            uniform float uSize;
            in vec3 aPos;
            in vec3 aCol;
            out vec3 vCol;
            void main() {
                vCol = aCol;
                gl_Position = uMvp * vec4(aPos, 1.0);
                gl_PointSize = uSize;
            }
        """

        private const val POINT_FRAG = """#version 300 es
            precision mediump float;
            uniform float uAlpha;
            uniform vec3 uTint;
            in vec3 vCol;
            out vec4 fragColor;
            void main() {
                vec2 c = gl_PointCoord - vec2(0.5);
                float d = dot(c, c);
                if (d > 0.25) discard;
                float soft = smoothstep(0.25, 0.02, d);
                fragColor = vec4(vCol * uTint, soft * uAlpha);
            }
        """

        private const val GLOW_VERT = """#version 300 es
            uniform mat4 uMvp;
            in vec3 aPos;
            in vec2 aUv;
            out vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val GLOW_FRAG = """#version 300 es
            precision mediump float;
            uniform vec3 uColA;
            uniform vec3 uColB;
            uniform float uAlpha;
            uniform float uOrganic;
            in vec2 vUv;
            out vec4 fragColor;
            void main() {
                vec2 p = vUv - vec2(0.5);
                float d0 = length(p) * 2.0;
                float g = smoothstep(1.0, 0.0, d0);
                if (uOrganic > 0.5) {
                    float l1 = smoothstep(0.58, 0.0, length(p - vec2(-0.14, -0.08)));
                    float l2 = smoothstep(0.62, 0.0, length(p - vec2(0.15, 0.11)));
                    float l3 = smoothstep(0.46, 0.0, length(p - vec2(0.0, -0.18)));
                    g = clamp(g * 0.65 + (l1 + l2 + l3) * 0.32, 0.0, 1.0);
                }
                vec3 col = mix(uColB, uColA, g);
                fragColor = vec4(col, g * g * uAlpha);
            }
        """
    }
}

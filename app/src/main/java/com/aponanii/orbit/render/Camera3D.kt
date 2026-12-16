package com.aponanii.orbit.render

import android.opengl.Matrix
import com.aponanii.orbit.engine.GameState
import com.aponanii.orbit.engine.OrbitMath
import com.aponanii.orbit.engine.WorldState
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan
import kotlin.random.Random

/**
 * Caméra 3D perspective dynamique adaptée à tous les ratios :
 * - Smartphones portrait (18:9 à 21:9)
 * - Tablettes paysage (4:3, 3:2, 16:10, 16:9) avec recentrage fluide de l'arène dans le Hub split-screen.
 */
class Camera3D {

    val projMatrix = FloatArray(16)
    val viewMatrix = FloatArray(16)
    val viewProjMatrix = FloatArray(16)

    var camX: Float = 0f
        private set
    var camY: Float = 20f
        private set
    var camZ: Float = 16f
        private set
    var baseCamDist: Float = 26f
        private set
    var isLandscape: Boolean = false
        private set

    private var viewportW = 1
    private var viewportH = 1
    private var aspectRatio = 1f
    private var curZoom = 1.0f
    private var curTiltX = 0f
    private var curMenuShiftX = 0f
    private val fovDeg = 46f

    private val tmpVec = FloatArray(4)
    private val tmpOut = FloatArray(4)

    fun resize(width: Int, height: Int) {
        viewportW = max(1, width)
        viewportH = max(1, height)
        aspectRatio = viewportW.toFloat() / viewportH.toFloat()
        isLandscape = aspectRatio > 1.05f
        Matrix.perspectiveM(projMatrix, 0, fovDeg, aspectRatio, 0.5f, 240f)

        val halfV = (fovDeg * OrbitMath.PI_F / 180f) * 0.5f
        val halfH = atan(tan(halfV) * aspectRatio)
        // En paysage tablette, donne une marge verticale confortable pour l'orbite externe + HUD
        val radiusNeeded = if (isLandscape) 12.1f else 11.4f
        val dV = radiusNeeded / sin(halfV)
        val dH = radiusNeeded / sin(halfH)
        baseCamDist = max(dV, dH) * (if (isLandscape) 1.06f else 1.04f)
    }

    fun update(
        px: Float,
        pz: Float,
        player: WorldState.PlayerState,
        state: GameState,
        bossActive: Boolean,
        shakeTime: Float,
        shakeMag: Float,
        reducedMotion: Boolean
    ) {
        val targetZoom = when {
            state == GameState.MENU && isLandscape -> 1.06f
            player.overdrive > 0f -> 0.94f
            bossActive -> 1.03f
            else -> 1.0f
        }
        curZoom += (targetZoom - curZoom) * 0.1f

        // En mode Menu sur tablette paysage, décale la cible vers la droite pour centrer la scène 3D dans la zone gauche
        val targetMenuShiftX = if (state == GameState.MENU && isLandscape) {
            (aspectRatio * 3.4f).coerceIn(3.2f, 6.2f)
        } else {
            0f
        }
        curMenuShiftX += (targetMenuShiftX - curMenuShiftX) * 0.12f

        val targetTilt = if (!reducedMotion && player.transT < 1f) {
            (if (player.toR > player.fromR) 0.03f else -0.03f) * sin(player.transT * OrbitMath.PI_F)
        } else 0f
        curTiltX += (targetTilt - curTiltX) * 0.16f

        val dist = baseCamDist * curZoom
        val elev = 0.94f + curTiltX
        var cx = curMenuShiftX + if (reducedMotion) 0f else px * 0.08f
        var cy = dist * sin(elev)
        var cz = dist * cos(elev) + if (reducedMotion) 0f else pz * 0.06f

        if (shakeTime > 0f && !reducedMotion) {
            val k = min(1f, shakeTime / 0.28f) * shakeMag * 0.045f
            cx += (Random.nextFloat() - 0.5f) * 2f * k
            cy += (Random.nextFloat() - 0.5f) * 2f * k
            cz += (Random.nextFloat() - 0.5f) * 2f * k
        }

        camX = cx
        camY = cy
        camZ = cz

        Matrix.setLookAtM(viewMatrix, 0, cx, cy, cz, curMenuShiftX, 0f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(viewProjMatrix, 0, projMatrix, 0, viewMatrix, 0)
    }

    fun projectToScreen(wx: Float, wy: Float, wz: Float, outXY: FloatArray): Boolean {
        tmpVec[0] = wx
        tmpVec[1] = wy
        tmpVec[2] = wz
        tmpVec[3] = 1f
        Matrix.multiplyMV(tmpOut, 0, viewProjMatrix, 0, tmpVec, 0)
        val w = tmpOut[3]
        if (w <= 0.0001f) return false
        val ndcX = tmpOut[0] / w
        val ndcY = tmpOut[1] / w
        val ndcZ = tmpOut[2] / w
        if (ndcZ > 1f || ndcZ < -1f) return false
        outXY[0] = (ndcX * 0.5f + 0.5f) * viewportW
        outXY[1] = (-ndcY * 0.5f + 0.5f) * viewportH
        return true
    }
}

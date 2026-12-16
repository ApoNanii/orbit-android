package com.aponanii.orbit.render

import com.aponanii.orbit.engine.OrbitConfig

/**
 * Tampon léger sans allocation pour projeter les textes flottants (3D ou 2D)
 * du thread OpenGL vers l'overlay typographique haute netteté.
 */
class FloatingTextBuffer(capacity: Int = OrbitConfig.POOL_FLOATS) {

    class ProjectedFloat(
        var x: Float = 0f,
        var y: Float = 0f,
        var text: String = "",
        var colorArgb: Int = OrbitConfig.COL_GOLD,
        var scale: Float = 1f,
        var alpha: Float = 1f
    )

    private val backBuf = Array(capacity) { ProjectedFloat() }
    private val frontBuf = Array(capacity) { ProjectedFloat() }
    private var backCount = 0
    private var frontCount = 0

    @Volatile
    var version: Long = 0L
        private set

    fun beginFrame() {
        backCount = 0
    }

    fun push(x: Float, y: Float, text: String, colorArgb: Int, scale: Float, alpha: Float) {
        if (backCount >= backBuf.size) return
        val slot = backBuf[backCount++]
        slot.x = x
        slot.y = y
        slot.text = text
        slot.colorArgb = colorArgb
        slot.scale = scale
        slot.alpha = alpha
    }

    @Synchronized
    fun commitFrame() {
        val hadPrev = frontCount > 0
        frontCount = backCount
        for (i in 0 until backCount) {
            val s = backBuf[i]
            val d = frontBuf[i]
            d.x = s.x
            d.y = s.y
            d.text = s.text
            d.colorArgb = s.colorArgb
            d.scale = s.scale
            d.alpha = s.alpha
        }
        if (backCount > 0 || hadPrev) {
            version++
        }
    }

    @Synchronized
    fun forEachVisible(block: (ProjectedFloat) -> Unit) {
        for (i in 0 until frontCount) {
            block(frontBuf[i])
        }
    }
}

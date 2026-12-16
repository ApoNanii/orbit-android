package com.aponanii.orbit.engine

import kotlin.math.PI
import kotlin.math.abs

/**
 * Fonctions mathématiques angulaires et géométriques sans allocation.
 */
object OrbitMath {
    const val PI_F: Float = PI.toFloat()
    const val TAU_F: Float = (PI * 2.0).toFloat()

    fun wrapAngle(a: Float): Float {
        var r = a % TAU_F
        if (r < 0f) r += TAU_F
        return r
    }

    fun angleDist(a: Float, b: Float): Float {
        val d = abs(wrapAngle(a - b))
        return if (d > PI_F) TAU_F - d else d
    }

    fun signedAngleDiff(target: Float, source: Float): Float {
        val d = wrapAngle(target - source)
        return if (d > PI_F) d - TAU_F else d
    }

    fun distSq(ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = ax - bx
        val dy = ay - by
        return dx * dx + dy * dy
    }

    fun hitCircle(ax: Float, ay: Float, bx: Float, by: Float, radius: Float): Boolean {
        return distSq(ax, ay, bx, by) <= radius * radius
    }

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun lerpAngle(prevAngle: Float, currAngle: Float, alpha: Float): Float {
        return prevAngle + signedAngleDiff(currAngle, prevAngle) * alpha
    }

    fun easeOutCubic(t: Float): Float {
        val inv = 1f - t.coerceIn(0f, 1f)
        return 1f - inv * inv * inv
    }
}

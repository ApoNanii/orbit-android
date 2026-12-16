package com.aponanii.orbit

import com.aponanii.orbit.engine.OrbitMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbitMathTest {

    @Test
    fun wrapAngleNormalizesNegativeAndOverflowAngles() {
        assertEquals(0f, OrbitMath.wrapAngle(0f), 1e-4f)
        assertEquals(OrbitMath.PI_F, OrbitMath.wrapAngle(-OrbitMath.PI_F), 1e-4f)
        assertEquals(0.5f, OrbitMath.wrapAngle(OrbitMath.TAU_F + 0.5f), 1e-4f)
    }

    @Test
    fun signedAngleDiffTakesShortestPathAcrossSeam() {
        val diffPos = OrbitMath.signedAngleDiff(0.1f, OrbitMath.TAU_F - 0.1f)
        assertEquals(0.2f, diffPos, 1e-4f)

        val diffNeg = OrbitMath.signedAngleDiff(OrbitMath.TAU_F - 0.1f, 0.1f)
        assertEquals(-0.2f, diffNeg, 1e-4f)
    }

    @Test
    fun angleDistIsSymmetricAndBoundedByPi() {
        assertEquals(0.4f, OrbitMath.angleDist(0.2f, OrbitMath.TAU_F - 0.2f), 1e-4f)
        assertTrue(OrbitMath.angleDist(0f, 3.1f) <= OrbitMath.PI_F)
    }

    @Test
    fun hitCircleDetectsBoundaryAccurately() {
        assertTrue(OrbitMath.hitCircle(0f, 0f, 3f, 4f, 5f))
        assertFalse(OrbitMath.hitCircle(0f, 0f, 3f, 4f, 4.99f))
    }

    @Test
    fun easeOutCubicStartsAtZeroEndsAtOne() {
        assertEquals(0f, OrbitMath.easeOutCubic(0f), 1e-5f)
        assertEquals(1f, OrbitMath.easeOutCubic(1f), 1e-5f)
        assertTrue(OrbitMath.easeOutCubic(0.5f) > 0.8f)
    }
}

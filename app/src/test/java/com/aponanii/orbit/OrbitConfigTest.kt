package com.aponanii.orbit

import com.aponanii.orbit.engine.OrbitConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbitConfigTest {

    @Test
    fun orbitsAreStrictlyIncreasing() {
        assertEquals(3, OrbitConfig.ORBIT_RADII.size)
        assertTrue(OrbitConfig.ORBIT_RADII[0] > OrbitConfig.CORE_RADIUS)
        assertTrue(OrbitConfig.ORBIT_RADII[1] > OrbitConfig.ORBIT_RADII[0])
        assertTrue(OrbitConfig.ORBIT_RADII[2] > OrbitConfig.ORBIT_RADII[1])
    }

    @Test
    fun campaignHasHundredLevelsAndTenChapters() {
        assertEquals(100, OrbitConfig.TOTAL_LEVELS)
        assertEquals(10, OrbitConfig.TOTAL_CHAPTERS)
    }
}

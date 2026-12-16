package com.aponanii.orbit

import com.aponanii.orbit.engine.OrbitConfig
import com.aponanii.orbit.engine.WorldState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WorldStatePoolTest {

    @Test
    fun obstaclePoolReusesSlotsWithoutExceedingCapacity() {
        val world = WorldState()
        for (i in 0 until OrbitConfig.POOL_OBSTACLES) {
            val slot = world.allocObstacle()
            assertNotNull("Le slot $i devrait être disponible", slot)
            slot!!.active = true
        }
        assertNull(world.allocObstacle())

        world.obstacles[0].active = false
        val reused = world.allocObstacle()
        assertNotNull(reused)
    }

    @Test
    fun particleBurstRespectsPoolLimitAndReducedMotion() {
        val world = WorldState()
        world.spawnBurst(0f, 0f, OrbitConfig.COL_CYAN, 20, 100f, reducedMotion = true)
        assertEquals(0, world.particles.count { it.active })

        world.spawnBurst(0f, 0f, OrbitConfig.COL_CYAN, 200, 100f, reducedMotion = false)
        assertEquals(OrbitConfig.POOL_PARTICLES, world.particles.count { it.active })

        world.resetForRun()
        assertEquals(0, world.particles.count { it.active })
    }
}

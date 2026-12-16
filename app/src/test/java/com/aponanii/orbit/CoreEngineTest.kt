package com.aponanii.orbit

import com.aponanii.orbit.engine.CommandQueue
import com.aponanii.orbit.engine.CoreEngine
import com.aponanii.orbit.engine.GameState
import com.aponanii.orbit.engine.HapticFeedbackSink
import com.aponanii.orbit.engine.OrbitConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreEngineTest {

    private class CountingHaptics : HapticFeedbackSink {
        var orbitShifts = 0
        var overdrives = 0
        override fun onOrbitShift() { orbitShifts++ }
        override fun onStarCollect() = Unit
        override fun onNearMiss() = Unit
        override fun onEmp() = Unit
        override fun onOverdrive() { overdrives++ }
        override fun onShieldBreak() = Unit
        override fun onBossHit() = Unit
        override fun onGameOver() = Unit
    }

    @Test
    fun fixedStepLoopInterpolatesAndClampsHugeDeltas() {
        val engine = CoreEngine()
        val snapHalf = engine.stepDelta(OrbitConfig.FIXED_STEP_SEC * 0.5f)
        assertEquals(0.5f, snapHalf.alpha, 0.02f)
        assertEquals(0f, engine.elapsed, 1e-5f)

        val snapOne = engine.stepDelta(OrbitConfig.FIXED_STEP_SEC * 0.5f)
        assertEquals(OrbitConfig.FIXED_STEP_SEC, engine.elapsed, 1e-4f)
        assertTrue(snapOne.alpha < 0.05f)

        // Un delta énorme (ex. 5 s de gel) est borné à MAX_DELTA_SEC (max 4 ticks)
        val before = engine.elapsed
        engine.stepDelta(5.0f)
        assertTrue(engine.elapsed - before <= OrbitConfig.MAX_DELTA_SEC + 1e-4f)
    }

    @Test
    fun orbitShiftClampsToThreeOrbitsAndTriggersHaptics() {
        val haptics = CountingHaptics()
        val engine = CoreEngine(haptics = haptics)

        assertEquals(1, engine.world.player.orbit)
        engine.commands.enqueue(CommandQueue.CMD_SHIFT_OUT)
        engine.commands.enqueue(CommandQueue.CMD_SHIFT_OUT) // Doit rester bloqué à l'orbite 2
        engine.stepDelta(OrbitConfig.FIXED_STEP_SEC)

        assertEquals(2, engine.world.player.orbit)
        assertEquals(1, haptics.orbitShifts)

        // Avance suffisamment pour terminer la transition vers ORBIT_RADII[2]
        repeat(15) { engine.stepDelta(OrbitConfig.FIXED_STEP_SEC) }
        assertEquals(OrbitConfig.ORBIT_RADII[2], engine.world.player.r, 0.5f)
    }

    @Test
    fun overdriveRequiresFullChargeAndActivatesWaveAndHaptics() {
        val haptics = CountingHaptics()
        val engine = CoreEngine(haptics = haptics)

        engine.triggerOverdrive()
        assertEquals(0f, engine.world.player.overdrive, 1e-4f)
        assertEquals(0, haptics.overdrives)

        engine.addOverdriveCharge(100f)
        engine.commands.enqueue(CommandQueue.CMD_TRIGGER_OVERDRIVE)
        engine.stepDelta(OrbitConfig.FIXED_STEP_SEC)

        assertTrue(engine.world.player.overdrive > 0f)
        assertTrue(engine.world.wave.active)
        assertEquals(1, haptics.overdrives)
    }

    @Test
    fun appBackgroundAutomaticallyPausesActiveGame() {
        val engine = CoreEngine()
        assertEquals(GameState.PLAYING, engine.state)

        engine.onAppBackgrounded()
        engine.stepDelta(OrbitConfig.FIXED_STEP_SEC)
        assertEquals(GameState.PAUSED, engine.state)

        val frozenElapsed = engine.elapsed
        repeat(10) { engine.stepDelta(OrbitConfig.FIXED_STEP_SEC) }
        assertEquals(frozenElapsed, engine.elapsed, 1e-5f)
    }
}

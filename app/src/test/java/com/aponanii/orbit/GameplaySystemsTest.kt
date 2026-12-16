package com.aponanii.orbit

import com.aponanii.orbit.engine.BossSystem
import com.aponanii.orbit.engine.CoreEngine
import com.aponanii.orbit.engine.DynamicEventId
import com.aponanii.orbit.engine.EventsSystem
import com.aponanii.orbit.engine.GameState
import com.aponanii.orbit.engine.ObstacleKind
import com.aponanii.orbit.engine.OrbitConfig
import com.aponanii.orbit.engine.PlayerProfile
import com.aponanii.orbit.engine.PlayMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class GameplaySystemsTest {

    @Test
    fun starCollectionBuildsComboAndWinsStarLevel() {
        val profile = PlayerProfile()
        val engine = CoreEngine(profile = profile, initialState = GameState.MENU)
        engine.startCampaignLevel(1)

        val target = engine.spec.goalTarget
        assertTrue(target >= 7)

        for (i in 1..target) {
            val p = engine.world.player
            val star = engine.world.starItem
            star.active = true
            star.pulled = false
            star.isBossCore = false
            star.r = p.r
            star.prevR = p.r
            star.a = p.angle
            star.prevA = p.angle
            engine.stepDelta(OrbitConfig.FIXED_STEP_SEC)
        }

        assertEquals(GameState.VICTORY, engine.state)
        assertEquals(2, profile.highestUnlocked)
        assertTrue((profile.levelStars[1] ?: 0) >= 2)
        assertTrue(engine.score > 0)
    }

    @Test
    fun shieldAbsorbsFirstHitThenUnshieldedHitCausesGameOver() {
        val engine = CoreEngine(initialState = GameState.MENU)
        engine.startCampaignLevel(1)

        val p = engine.world.player
        p.shield = 5f
        val px = cos(p.angle) * p.r
        val py = sin(p.angle) * p.r

        // Premier choc : absorbé par le bouclier
        val obs1 = engine.world.allocObstacle()!!
        obs1.active = true
        obs1.kind = ObstacleKind.NORMAL
        obs1.r = p.r
        obs1.prevR = p.r
        obs1.a = p.angle
        obs1.prevA = p.angle
        obs1.vr = 0f
        obs1.va = 0f
        obs1.rad = 12f
        engine.stepDelta(OrbitConfig.FIXED_STEP_SEC)

        assertEquals(GameState.PLAYING, engine.state)
        assertEquals(0f, p.shield, 1e-4f)
        assertTrue(p.invuln > 0f)
        assertEquals(1, engine.shieldsBroken)

        // Laisse passer le hit-stop (0,04s) puis expire l'invulnérabilité avant le second choc fatal
        repeat(4) { engine.stepDelta(OrbitConfig.FIXED_STEP_SEC) }
        p.invuln = 0f
        val obs2 = engine.world.allocObstacle()!!
        obs2.active = true
        obs2.kind = ObstacleKind.NORMAL
        obs2.r = p.r
        obs2.prevR = p.r
        obs2.a = p.angle
        obs2.prevA = p.angle
        obs2.vr = 0f
        obs2.va = 0f
        obs2.rad = 12f
        engine.stepDelta(OrbitConfig.FIXED_STEP_SEC)

        assertEquals(GameState.GAMEOVER, engine.state)
        assertNotNull(engine.hudState.value.endSummary)
        assertFalse(engine.hudState.value.endSummary!!.victory)
    }

    @Test
    fun splitterSplitsIntoTwoShardsAndEmpClearsAllThreats() {
        val engine = CoreEngine(initialState = GameState.MENU)
        engine.startCampaignLevel(1)

        val spl = engine.world.allocObstacle()!!
        spl.active = true
        spl.kind = ObstacleKind.SPLITTER
        spl.r = 160f
        spl.prevR = 160f
        spl.a = 0f
        spl.prevA = 0f
        spl.vr = 90f
        spl.va = 0f
        spl.rad = 14.5f
        spl.splitR = 165f
        spl.didSplit = false

        engine.stepDelta(OrbitConfig.FIXED_STEP_SEC)

        assertFalse(spl.active)
        val activeShards = engine.world.obstacles.count { it.active && it.kind == ObstacleKind.SHARD }
        assertEquals(2, activeShards)

        engine.triggerEmp(0f, 0f)
        assertEquals(0, engine.world.obstacles.count { it.active })
        assertTrue(engine.score >= OrbitConfig.EMP_BASE_PTS + 2 * OrbitConfig.EMP_PER_ENTITY_PTS)
    }

    @Test
    fun bossTransitionsToPhaseTwoAndVictoryOnDefeat() {
        val profile = PlayerProfile()
        profile.highestUnlocked = 10
        val engine = CoreEngine(profile = profile, initialState = GameState.MENU)
        engine.startCampaignLevel(10)

        assertTrue(engine.world.boss.active)
        assertEquals(4, engine.world.boss.maxHp)
        assertEquals(1, engine.world.boss.phase)

        BossSystem.damageBoss(engine, 1)
        assertEquals(3, engine.world.boss.hp)
        assertEquals(1, engine.world.boss.phase)

        // À 2/4 PV (<= 50%), passage en Phase 2 enragée
        BossSystem.damageBoss(engine, 1)
        assertEquals(2, engine.world.boss.hp)
        assertEquals(2, engine.world.boss.phase)

        BossSystem.damageBoss(engine, 2)
        assertFalse(engine.world.boss.active)
        assertEquals(GameState.VICTORY, engine.state)
        assertTrue(profile.unlockedAch.contains("lvl_10"))
    }

    @Test
    fun dynamicEventsAndDailyChallengeWorkProperly() {
        val engine = CoreEngine(initialState = GameState.MENU)
        engine.startDailyChallenge("2026-12-16")
        assertEquals(PlayMode.DAILY, engine.playMode)
        assertNotNull(engine.dailyInfo)

        val initialDir = engine.orbitDir
        EventsSystem.triggerDynamicEvent(engine, DynamicEventId.REVERSE)
        assertEquals(-initialDir, engine.orbitDir)

        EventsSystem.triggerDynamicEvent(engine, DynamicEventId.SOLAR)
        assertEquals(1.5f, EventsSystem.scoreMult(engine), 1e-4f)
        assertEquals(1.22f, EventsSystem.meteorSpeedMult(engine), 1e-4f)
    }

    @Test
    fun fairnessRejectsCandidateThatBlocksAllThreeOrbits() {
        val engine = CoreEngine(initialState = GameState.MENU)
        engine.startCampaignLevel(60)

        // Deux rayons bloquent les orbites 0 et 1
        val b0 = engine.world.allocBeam()!!
        b0.active = true
        b0.orbitIdx = 0
        val b1 = engine.world.allocBeam()!!
        b1.active = true
        b1.orbitIdx = 1

        // Un candidat météore qui traverse l'orbite 2 doit être jugé injuste (masque 1|2|4 == 7)
        val cand = engine.world.allocObstacle()!!
        cand.r = OrbitConfig.ORBIT_RADII[2] + 30f
        cand.vr = 90f
        cand.va = 0f
        cand.rad = 14f
        cand.a = 0f

        assertFalse(engine.spawner.isSpawnFair3Orbits(engine.world, cand))
    }
}

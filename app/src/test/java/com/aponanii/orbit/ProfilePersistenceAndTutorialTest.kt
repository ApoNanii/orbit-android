package com.aponanii.orbit

import com.aponanii.orbit.engine.CommandQueue
import com.aponanii.orbit.engine.ControlMode
import com.aponanii.orbit.engine.CoreEngine
import com.aponanii.orbit.engine.GameState
import com.aponanii.orbit.engine.OrbitConfig
import com.aponanii.orbit.engine.PlayerProfile
import com.aponanii.orbit.engine.ProfileJsonCodec
import com.aponanii.orbit.engine.QualityPreset
import com.aponanii.orbit.engine.RenderMode
import com.aponanii.orbit.engine.SwipeSensitivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilePersistenceAndTutorialTest {

    @Test
    fun profileJsonCodecRoundTripsEveryFieldAndRecoversFromCorruption() {
        val original = PlayerProfile().apply {
            highestUnlocked = 42
            selectedLevel = 37
            levelStars[1] = 3
            levelStars[10] = 2
            levelBest[1] = 540
            endlessBest = 1280
            gems = 395
            winStreak = 4
            bestStreak = 7
            totalNearMisses = 63
            totalStarsCollected = 210
            muted = true
            musicVol = 0.45f
            sfxVol = 0.90f
            hapticsEnabled = false
            controlMode = ControlMode.TAP_ZONES
            swipeSensitivity = SwipeSensitivity.HIGH
            highContrast = true
            tutorialDone = true
            renderMode = RenderMode.MODE_2D
            quality = QualityPreset.HIGH
            ownedSkins.add("delta")
            skinId = "delta"
            ownedThemes.add("eclipse")
            themeId = "eclipse"
            unlockedAch.add("lvl_10")
            claimedAch.add("lvl_10")
            lastDailyGiftDate = "2026-12-16"
            dailyBestDate = "2026-12-16"
            dailyBestScore = 880
            upgrades["shieldDur"] = 3
            upgrades["overdriveRate"] = 2
        }

        val json = ProfileJsonCodec.encode(original)
        val restored = ProfileJsonCodec.decode(json)

        assertEquals(42, restored.highestUnlocked)
        assertEquals(37, restored.selectedLevel)
        assertEquals(3, restored.levelStars[1])
        assertEquals(2, restored.levelStars[10])
        assertEquals(540, restored.levelBest[1])
        assertEquals(1280, restored.endlessBest)
        assertEquals(395, restored.gems)
        assertEquals(4, restored.winStreak)
        assertEquals(7, restored.bestStreak)
        assertEquals(63, restored.totalNearMisses)
        assertEquals(210, restored.totalStarsCollected)
        assertTrue(restored.muted)
        assertEquals(0.45f, restored.musicVol, 1e-3f)
        assertEquals(0.90f, restored.sfxVol, 1e-3f)
        assertFalse(restored.hapticsEnabled)
        assertEquals(ControlMode.TAP_ZONES, restored.controlMode)
        assertEquals(SwipeSensitivity.HIGH, restored.swipeSensitivity)
        assertTrue(restored.highContrast)
        assertTrue(restored.tutorialDone)
        assertEquals(RenderMode.MODE_2D, restored.renderMode)
        assertEquals(QualityPreset.HIGH, restored.quality)
        assertEquals("delta", restored.skinId)
        assertEquals("eclipse", restored.themeId)
        assertTrue(restored.unlockedAch.contains("lvl_10"))
        assertTrue(restored.claimedAch.contains("lvl_10"))
        assertEquals("2026-12-16", restored.lastDailyGiftDate)
        assertEquals(880, restored.dailyBestScore)
        assertEquals(3, restored.getUpgradeLevel("shieldDur"))
        assertEquals(2, restored.getUpgradeLevel("overdriveRate"))

        // Récupération propre sur JSON corrompu
        val fallback = ProfileJsonCodec.decode("{corrupted:::[")
        assertEquals(1, fallback.highestUnlocked)
        assertEquals(40, fallback.gems)
        assertEquals("orb", fallback.skinId)
    }

    @Test
    fun interactiveTutorialProgressesAcrossAllThreeStepsAndCanReplay() {
        val profile = PlayerProfile()
        val engine = CoreEngine(profile = profile, initialState = GameState.MENU)
        assertEquals(0, engine.hudState.value.tutorialStep)

        engine.startCampaignLevel(1)
        assertEquals(1, engine.hudState.value.tutorialStep)

        // Étape 1 -> 2 : changement d'orbite
        engine.shiftOrbit(1)
        engine.stepDelta(OrbitConfig.FIXED_STEP_SEC)
        assertEquals(2, engine.hudState.value.tutorialStep)

        // Étape 2 -> 3 : collecte d'une étoile
        val p = engine.world.player
        val star = engine.world.starItem
        star.active = true
        star.r = p.r
        star.prevR = p.r
        star.a = p.angle
        star.prevA = p.angle
        engine.stepDelta(OrbitConfig.FIXED_STEP_SEC)
        assertEquals(3, engine.hudState.value.tutorialStep)

        // Étape 3 -> terminé : déclenchement Surcharge
        engine.addOverdriveCharge(100f)
        engine.triggerOverdrive()
        assertEquals(0, engine.hudState.value.tutorialStep)
        assertTrue(profile.tutorialDone)

        // Rejouer le tutoriel depuis les paramètres
        engine.commands.enqueue(CommandQueue.CMD_REPLAY_TUTORIAL)
        engine.stepDelta(OrbitConfig.FIXED_STEP_SEC)
        assertFalse(profile.tutorialDone)
        assertEquals(1, engine.hudState.value.tutorialStep)
    }
}

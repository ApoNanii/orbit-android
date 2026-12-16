package com.aponanii.orbit

import com.aponanii.orbit.engine.ChapterGimmick
import com.aponanii.orbit.engine.LevelGoalType
import com.aponanii.orbit.engine.OrbitCatalog
import com.aponanii.orbit.engine.PlayerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelsAndCatalogTest {

    @Test
    fun allHundredLevelsGenerateValidSpecsAndProgression() {
        assertEquals(10, OrbitCatalog.CHAPTERS.size)
        assertEquals(10, OrbitCatalog.ACHIEVEMENTS.size)
        assertEquals(5, OrbitCatalog.SKINS.size)
        assertEquals(5, OrbitCatalog.THEMES.size)
        assertEquals(5, OrbitCatalog.UPGRADES.size)

        for (lvl in 1..100) {
            val spec = OrbitCatalog.getLevelSpec(lvl)
            assertEquals(lvl, spec.num)
            assertTrue(spec.goalTarget > 0)
            assertTrue(spec.spawnInterval >= 0.42f)
            assertEquals((lvl - 1) / 10, spec.chapterIdx)

            val stage = ((lvl - 1) % 10) + 1
            if (stage == 5) {
                assertTrue(spec.isMiniBoss)
                assertTrue(spec.isBoss)
                assertEquals(LevelGoalType.BOSS, spec.goalType)
            } else if (stage == 10) {
                assertFalse(spec.isMiniBoss)
                assertTrue(spec.isBoss)
                assertEquals(LevelGoalType.BOSS, spec.goalType)
            } else if (stage == 4 || stage == 8) {
                assertEquals(LevelGoalType.SURVIVE, spec.goalType)
            } else if (stage == 6 && spec.chapterIdx >= 1) {
                assertEquals(LevelGoalType.NEARMISS, spec.goalType)
            } else {
                assertEquals(LevelGoalType.STARS, spec.goalType)
            }
        }
    }

    @Test
    fun chapterTenDisablesShieldOnEvenLevels() {
        val lvl92 = OrbitCatalog.getLevelSpec(92)
        val lvl93 = OrbitCatalog.getLevelSpec(93)
        assertEquals(ChapterGimmick.OMEGA, lvl92.chapter.gimmick)
        assertFalse(lvl92.allowShield)
        assertTrue(lvl93.allowShield)
    }

    @Test
    fun shopUpgradesSkinsAndDailyGiftUpdateProfileSafely() {
        val profile = PlayerProfile()
        profile.gems = 500

        val shieldUpg = OrbitCatalog.UPGRADES.first { it.id == "shieldDur" }
        assertTrue(profile.tryBuyUpgrade(shieldUpg))
        assertEquals(1, profile.getUpgradeLevel("shieldDur"))
        assertEquals(450, profile.gems)

        val deltaSkin = OrbitCatalog.findSkin("delta")
        assertTrue(profile.tryEquipOrBuySkin(deltaSkin))
        assertEquals("delta", profile.skinId)
        assertTrue(profile.ownedSkins.contains("delta"))

        assertTrue(profile.tryClaimDailyGift("2026-12-16"))
        assertFalse(profile.tryClaimDailyGift("2026-12-16"))
    }
}

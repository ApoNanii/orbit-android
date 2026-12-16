package com.aponanii.orbit

import com.aponanii.orbit.engine.DailyChallenge
import com.aponanii.orbit.engine.SeededRng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyChallengeTest {

    @Test
    fun dailySeedAndSequenceAreStrictlyDeterministic() {
        val infoA = DailyChallenge.getDailyChallengeInfo("2026-12-16")
        val infoB = DailyChallenge.getDailyChallengeInfo("2026-12-16")
        val infoNext = DailyChallenge.getDailyChallengeInfo("2026-12-17")

        assertEquals(infoA.seed, infoB.seed)
        assertEquals(infoA.chapter.id, infoB.chapter.id)
        assertEquals(infoA.baseLvl, infoB.baseLvl)
        assertNotEquals(infoA.seed, infoNext.seed)
        assertTrue(infoA.baseLvl in 22..85)

        val rng1 = SeededRng(infoA.seed)
        val rng2 = SeededRng(infoA.seed)
        repeat(20) {
            val v1 = rng1.nextFloat()
            val v2 = rng2.nextFloat()
            assertEquals(v1, v2, 0f)
            assertTrue(v1 in 0f..1f)
        }
    }
}

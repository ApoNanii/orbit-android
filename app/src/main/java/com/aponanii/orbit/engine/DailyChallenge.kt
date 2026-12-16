package com.aponanii.orbit.engine

import java.util.Calendar
import kotlin.math.floor

interface FloatRng {
    fun nextFloat(): Float

    fun nextInt(bound: Int): Int {
        if (bound <= 1) return 0
        return floor(nextFloat() * bound).toInt().coerceIn(0, bound - 1)
    }

    object System : FloatRng {
        override fun nextFloat(): Float = kotlin.random.Random.nextFloat()
    }
}

/**
 * PRNG déterministe rapide (Mulberry32) identique à la version web,
 * garantissant exactement le même Défi du Jour à tous les joueurs.
 */
class SeededRng(seed: UInt) : FloatRng {
    private var state: Int = seed.toInt()

    override fun nextFloat(): Float {
        state = state + 0x6D2B79F5
        var t = (state xor (state ushr 15)) * (1 or state)
        t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
        val u = (t xor (t ushr 14)).toUInt()
        return u.toDouble().toFloat() / 4294967296f
    }
}

data class DailyChallengeInfo(
    val dateKey: String,
    val seed: UInt,
    val chapter: ChapterDef,
    val baseLvl: Int,
    val spec: LevelSpec,
    val title: String
)

object DailyChallenge {

    fun getTodayDateKey(): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return "%04d-%02d-%02d".format(year, month, day)
    }

    fun hashDateToSeed(dateKey: String): UInt {
        var h = 2166136261u
        for (i in dateKey.indices) {
            h = h xor dateKey[i].code.toUInt()
            h = (h * 16777619u)
        }
        return h
    }

    fun getDailyChallengeInfo(dateKey: String = getTodayDateKey()): DailyChallengeInfo {
        val seed = hashDateToSeed(dateKey)
        val rng = SeededRng(seed)
        val chapterIdx = rng.nextInt(OrbitCatalog.CHAPTERS.size)
        val chapter = OrbitCatalog.CHAPTERS[chapterIdx]
        val baseLvl = (chapterIdx * 10 + 5).coerceIn(22, 85)
        val spec = OrbitCatalog.getLevelSpec(baseLvl)

        return DailyChallengeInfo(
            dateKey = dateKey,
            seed = seed,
            chapter = chapter,
            baseLvl = baseLvl,
            spec = spec,
            title = "Défi • ${chapter.name}"
        )
    }
}

package com.aponanii.orbit.engine

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ChapterGimmick {
    NONE,
    HOLD,
    SPLITTER,
    MAGNETIC,
    REVERSE,
    BEAMS,
    PULSAR,
    SURGE,
    CHAOS,
    OMEGA
}

enum class LevelGoalType {
    STARS,
    SURVIVE,
    NEARMISS,
    BOSS
}

data class ChapterDef(
    val id: Int,
    val name: String,
    val difficulty: String,
    val subtitle: String,
    val gimmick: ChapterGimmick,
    val gimmickLabel: String,
    val bg0Argb: Int,
    val orbitArgb: Int,
    val accentArgb: Int,
    val nebulaAArgb: Int,
    val nebulaBArgb: Int,
    val bossName: String
)

data class LevelSpec(
    val num: Int,
    val chapterIdx: Int,
    val stageInChapter: Int,
    val chapter: ChapterDef,
    val isBoss: Boolean,
    val isMiniBoss: Boolean,
    val goalType: LevelGoalType,
    val goalTarget: Int,
    val goalText: String,
    val omegaMult: Float,
    val meteorSpeedMult: Float,
    val spawnInterval: Float,
    val allowHold: Boolean,
    val allowSplitter: Boolean,
    val allowMagnetic: Boolean,
    val allowReverse: Boolean,
    val allowBeams: Boolean,
    val allowPulsar: Boolean,
    val allowSurge: Boolean,
    val allowTwins: Boolean,
    val allowShield: Boolean,
    val baseGems: Int,
    val star2Combo: Int,
    val star3Score: Int
)

data class AchievementDef(
    val id: String,
    val ico: String,
    val title: String,
    val desc: String,
    val reward: Int
)

data class SkinDef(
    val id: String,
    val name: String,
    val colorArgb: Int,
    val accentArgb: Int,
    val cost: Int,
    val desc: String
)

data class ThemeDef(
    val id: String,
    val name: String,
    val bg0Argb: Int,
    val orbitArgb: Int,
    val cost: Int,
    val desc: String
)

data class UpgradeDef(
    val id: String,
    val name: String,
    val ico: String,
    val desc: String,
    val maxLvl: Int,
    val baseCost: Int,
    val costStep: Int,
    val perLvl: Float
)

/**
 * Catalogue complet des 10 chapitres (100 niveaux), succès, vaisseaux, ambiances et améliorations.
 */
object OrbitCatalog {

    val TIER_COLS = intArrayOf(
        0xFF00E5FF.toInt(),
        0xFF2EF2B8.toInt(),
        0xFFFFB02E.toInt(),
        0xFFB97AFF.toInt(),
        0xFFFF4DB8.toInt(),
        0xFFFF3D6E.toInt(),
        0xFF5CB8FF.toInt(),
        0xFFFF7733.toInt(),
        0xFF64F4FF.toInt(),
        0xFFFFD740.toInt()
    )

    val CHAPTERS: List<ChapterDef> = listOf(
        ChapterDef(
            id = 1,
            name = "Éveil Orbital",
            difficulty = "Débutant",
            subtitle = "Maîtrisez les 3 orbites et les frôlements.",
            gimmick = ChapterGimmick.NONE,
            gimmickLabel = "Initiation",
            bg0Argb = 0xFF060C1F.toInt(),
            orbitArgb = 0xFF00E5FF.toInt(),
            accentArgb = 0xFF38F8FF.toInt(),
            nebulaAArgb = 0xFF00C8FF.toInt(),
            nebulaBArgb = 0xFF4F7CFF.toInt(),
            bossName = "SENTINELLE I"
        ),
        ChapterDef(
            id = 2,
            name = "Ceinture de Dérive",
            difficulty = "Facile",
            subtitle = "Météores stationnaires qui verrouillent une orbite.",
            gimmick = ChapterGimmick.HOLD,
            gimmickLabel = "Météores Halte",
            bg0Argb = 0xFF041417.toInt(),
            orbitArgb = 0xFF2EF2B8.toInt(),
            accentArgb = 0xFF6BFFD4.toInt(),
            nebulaAArgb = 0xFF10E8A8.toInt(),
            nebulaBArgb = 0xFF0099FF.toInt(),
            bossName = "GARDIEN ÉMERAUDE"
        ),
        ChapterDef(
            id = 3,
            name = "Faille Solaire",
            difficulty = "Intermédiaire",
            subtitle = "Les météores diviseurs éclatent en 2 éclats à mi-course.",
            gimmick = ChapterGimmick.SPLITTER,
            gimmickLabel = "Diviseurs",
            bg0Argb = 0xFF160908.toInt(),
            orbitArgb = 0xFFFFB02E.toInt(),
            accentArgb = 0xFFFFE066.toInt(),
            nebulaAArgb = 0xFFFF8822.toInt(),
            nebulaBArgb = 0xFFFF3366.toInt(),
            bossName = "TITAN SOLAIRE"
        ),
        ChapterDef(
            id = 4,
            name = "Champs Magnétiques",
            difficulty = "Intermédiaire+",
            subtitle = "Météores courbes attirés par votre vaisseau.",
            gimmick = ChapterGimmick.MAGNETIC,
            gimmickLabel = "Trajectoires Courbes",
            bg0Argb = 0xFF0D0720.toInt(),
            orbitArgb = 0xFFB97AFF.toInt(),
            accentArgb = 0xFFE0B3FF.toInt(),
            nebulaAArgb = 0xFF9B4DFF.toInt(),
            nebulaBArgb = 0xFF00D4FF.toInt(),
            bossName = "MAGNÉTO-CŒUR"
        ),
        ChapterDef(
            id = 5,
            name = "Inversion de Phase",
            difficulty = "Avancé",
            subtitle = "Le sens de rotation de votre vaisseau s’inverse en plein vol !",
            gimmick = ChapterGimmick.REVERSE,
            gimmickLabel = "⟳ Inversion",
            bg0Argb = 0xFF180519.toInt(),
            orbitArgb = 0xFFFF4DB8.toInt(),
            accentArgb = 0xFFFF8CD4.toInt(),
            nebulaAArgb = 0xFFFF2A9D.toInt(),
            nebulaBArgb = 0xFF7A3CFF.toInt(),
            bossName = "MIROIR ASTRAL"
        ),
        ChapterDef(
            id = 6,
            name = "Horizon Laser",
            difficulty = "Avancé+",
            subtitle = "Rayons balayés télégraphiés sur les orbites.",
            gimmick = ChapterGimmick.BEAMS,
            gimmickLabel = "Rayons Balayés",
            bg0Argb = 0xFF19050E.toInt(),
            orbitArgb = 0xFFFF3D6E.toInt(),
            accentArgb = 0xFFFF85A6.toInt(),
            nebulaAArgb = 0xFFFF2255.toInt(),
            nebulaBArgb = 0xFFFF7733.toInt(),
            bossName = "FAISCEAU ÉCARLATE"
        ),
        ChapterDef(
            id = 7,
            name = "Nébuleuse Fantôme",
            difficulty = "Difficile",
            subtitle = "Météores pulsars clignotants et cadence nerveuse.",
            gimmick = ChapterGimmick.PULSAR,
            gimmickLabel = "Météores Pulsars",
            bg0Argb = 0xFF040E1D.toInt(),
            orbitArgb = 0xFF5CB8FF.toInt(),
            accentArgb = 0xFFB8E2FF.toInt(),
            nebulaAArgb = 0xFF2B95FF.toInt(),
            nebulaBArgb = 0xFF6D5CFF.toInt(),
            bossName = "SPECTRE POLAIRE"
        ),
        ChapterDef(
            id = 8,
            name = "Tempête Gravitationnelle",
            difficulty = "Très Difficile",
            subtitle = "Flux de vitesse variable : accélération et freinage orbitaux.",
            gimmick = ChapterGimmick.SURGE,
            gimmickLabel = "Flux de Vitesse",
            bg0Argb = 0xFF16080D.toInt(),
            orbitArgb = 0xFFFF7733.toInt(),
            accentArgb = 0xFFFFBB66.toInt(),
            nebulaAArgb = 0xFFFF5511.toInt(),
            nebulaBArgb = 0xFFAA22FF.toInt(),
            bossName = "VORTEX SUPRÊME"
        ),
        ChapterDef(
            id = 9,
            name = "Cataclysme Quantique",
            difficulty = "Expert",
            subtitle = "Inversions, rayons, diviseurs et magnétiques combinés.",
            gimmick = ChapterGimmick.CHAOS,
            gimmickLabel = "Multi-Menaces",
            bg0Argb = 0xFF0A061C.toInt(),
            orbitArgb = 0xFF64F4FF.toInt(),
            accentArgb = 0xFFFFFFFF.toInt(),
            nebulaAArgb = 0xFF00F0FF.toInt(),
            nebulaBArgb = 0xFFFF2A85.toInt(),
            bossName = "ARCHONTE QUANTIQUE"
        ),
        ChapterDef(
            id = 10,
            name = "Singularité Oméga",
            difficulty = "Maître",
            subtitle = "L’épreuve ultime. Sans bouclier sur les niveaux pairs.",
            gimmick = ChapterGimmick.OMEGA,
            gimmickLabel = "Ultime • Sans Filet",
            bg0Argb = 0xFF090412.toInt(),
            orbitArgb = 0xFFFFD740.toInt(),
            accentArgb = 0xFFFFF2A6.toInt(),
            nebulaAArgb = 0xFFFFB800.toInt(),
            nebulaBArgb = 0xFFC840FF.toInt(),
            bossName = "SINGULARITÉ OMÉGA"
        )
    )

    val ACHIEVEMENTS: List<AchievementDef> = listOf(
        AchievementDef("lvl_10", "🚀", "Chapitre 1 validé", "Vaincre le Boss du niveau 10.", 60),
        AchievementDef("lvl_30", "☀️", "Maître Solaire", "Atteindre le niveau 31.", 120),
        AchievementDef("lvl_50", "🪞", "Demi-Parcours", "Vaincre le Boss du niveau 50.", 200),
        AchievementDef("lvl_100", "👑", "Légende d’ORBIT", "Terminer les 100 niveaux !", 500),
        AchievementDef("stars_30", "⭐", "Chasseur d’Étoiles", "Cumuler 30 ★ en campagne.", 80),
        AchievementDef("stars_150", "🌟", "Constellation", "Cumuler 150 ★ en campagne.", 250),
        AchievementDef("near_miss_10", "⚡", "Funambule", "Réaliser 8 frôlements en un niveau.", 90),
        AchievementDef("near_miss_total", "🌀", "Maître du Frôlement", "Cumuler 50 frôlements au total.", 150),
        AchievementDef("combo_8", "🔥", "Combo x8", "Atteindre le multiplicateur maximal x8.", 75),
        AchievementDef("streak_5", "💎", "Inarrêtable", "Enchaîner 5 victoires d’affilée.", 100)
    )

    val SKINS: List<SkinDef> = listOf(
        SkinDef("orb", "Orbe Cyan", 0xFF00F0FF.toInt(), 0xFFFFFFFF.toInt(), 0, "Sphère plasma équilibrée"),
        SkinDef("delta", "Chasseur Delta", 0xFF4DFFB8.toInt(), 0xFFD8FFF0.toInt(), 80, "Chasseur 3D à ailes inclinées"),
        SkinDef("prism", "Prisme Solaire", 0xFFFFE600.toInt(), 0xFFFFF7B2.toInt(), 180, "Cristal octaédrique doré"),
        SkinDef("nova", "Spectre Nova", 0xFFC56BFF.toInt(), 0xFFFF7AD9.toInt(), 320, "Double tore énergétique"),
        SkinDef("omega", "Couronne Oméga", 0xFFFFAE33.toInt(), 0xFFFFFFFF.toInt(), 550, "Vaisseau royal légendaire")
    )

    val THEMES: List<ThemeDef> = listOf(
        ThemeDef("auto", "Chapitres (Auto)", 0xFF060C1F.toInt(), 0xFF00E5FF.toInt(), 0, "S’adapte aux 10 chapitres"),
        ThemeDef("cyber", "Néon Cyber", 0xFF040612.toInt(), 0xFF00F0FF.toInt(), 100, "Bleu nuit & cyan électrique"),
        ThemeDef("eclipse", "Éclipse Solaire", 0xFF10060C.toInt(), 0xFFFFAA33.toInt(), 200, "Ambre ardent & pourpre"),
        ThemeDef("aurora", "Aurore Boréale", 0xFF040F12.toInt(), 0xFF4DFFB8.toInt(), 300, "Émeraude & azur polaire"),
        ThemeDef("singularity", "Singularité", 0xFF090414.toInt(), 0xFFD07AFF.toInt(), 450, "Ultraviolet & or astral")
    )

    val UPGRADES: List<UpgradeDef> = listOf(
        UpgradeDef("shieldDur", "Bouclier Renforcé", "🛡️", "+1,2s de durée par niveau", 5, 50, 45, 1.2f),
        UpgradeDef("magnetPower", "Aimant Orbital", "🧲", "+35 portée & +1,2s par niveau", 5, 55, 50, 1.2f),
        UpgradeDef("overdriveRate", "Charge Surcharge", "⚡", "+14% vitesse de charge par niveau", 5, 65, 55, 0.14f),
        UpgradeDef("nearMissBonus", "Maître Frôlement", "🌀", "+20% points de frôlement par niveau", 5, 60, 50, 0.20f),
        UpgradeDef("slowDur", "Chrono Étendu", "⏳", "+1,0s de ralenti par niveau", 5, 50, 45, 1.0f)
    )

    fun getChapterForLevel(levelNum: Int): ChapterDef {
        val idx = ((levelNum - 1) / 10).coerceIn(0, CHAPTERS.lastIndex)
        return CHAPTERS[idx]
    }

    fun getLevelSpec(levelNum: Int): LevelSpec {
        val num = levelNum.coerceIn(1, OrbitConfig.TOTAL_LEVELS)
        val chapterIdx = (num - 1) / 10
        val stageInChapter = ((num - 1) % 10) + 1
        val chapter = CHAPTERS[chapterIdx]
        val progress = (num - 1) / 99f
        val isMiniBoss = stageInChapter == 5
        val isBoss = stageInChapter == 10 || isMiniBoss

        val goalType: LevelGoalType
        val goalTarget: Int
        val goalText: String

        when {
            isMiniBoss -> {
                goalType = LevelGoalType.BOSS
                goalTarget = 2 + floor(chapterIdx * 0.35f).toInt()
                goalText = "Mini-Boss • ${chapter.bossName}"
            }
            isBoss -> {
                goalType = LevelGoalType.BOSS
                goalTarget = 4 + floor(chapterIdx * 0.55f).toInt()
                goalText = "Vaincre ${chapter.bossName}"
            }
            stageInChapter == 4 || stageInChapter == 8 -> {
                goalType = LevelGoalType.SURVIVE
                goalTarget = 24 + chapterIdx * 2 + if (stageInChapter == 8) 6 else 0
                goalText = "Survivre ${goalTarget}s"
            }
            stageInChapter == 6 && chapterIdx >= 1 -> {
                goalType = LevelGoalType.NEARMISS
                goalTarget = 3 + floor(chapterIdx * 0.65f).toInt()
                goalText = "$goalTarget frôlements"
            }
            else -> {
                goalType = LevelGoalType.STARS
                goalTarget = 7 + floor(chapterIdx * 1.1f).toInt() + floor(stageInChapter * 0.7f).toInt()
                goalText = "Collecter $goalTarget étoiles"
            }
        }

        val omegaMult = 0.74f + progress * 0.76f + (stageInChapter - 1) * 0.015f
        val meteorSpeedMult = 0.68f + progress * 0.88f + if (isBoss) 0.08f else 0f
        val spawnInterval = max(0.42f, 1.58f - progress * 1.04f - (stageInChapter - 1) * 0.015f)

        val allowHold = num >= 11
        val allowSplitter = num >= 21
        val allowMagnetic = num >= 31
        val allowReverse = chapter.gimmick == ChapterGimmick.REVERSE ||
            chapter.gimmick == ChapterGimmick.CHAOS ||
            chapter.gimmick == ChapterGimmick.OMEGA
        val allowBeams = num >= 51 || (isBoss && num >= 30)
        val allowPulsar = chapter.gimmick == ChapterGimmick.PULSAR ||
            chapter.gimmick == ChapterGimmick.CHAOS ||
            chapter.gimmick == ChapterGimmick.OMEGA
        val allowSurge = chapter.gimmick == ChapterGimmick.SURGE ||
            chapter.gimmick == ChapterGimmick.CHAOS ||
            chapter.gimmick == ChapterGimmick.OMEGA
        val allowTwins = num >= 45
        val allowShield = !(chapter.gimmick == ChapterGimmick.OMEGA && num % 2 == 0)

        val baseGems = 15 + chapterIdx * 6 + if (isBoss) 40 else stageInChapter * 2
        val star2Combo = min(8, 2 + floor(chapterIdx * 0.6f).toInt())
        val star3Score = ((120 + num * 14) * if (isBoss) 1.4f else 1f).roundToInt()

        return LevelSpec(
            num = num,
            chapterIdx = chapterIdx,
            stageInChapter = stageInChapter,
            chapter = chapter,
            isBoss = isBoss,
            isMiniBoss = isMiniBoss,
            goalType = goalType,
            goalTarget = goalTarget,
            goalText = goalText,
            omegaMult = omegaMult,
            meteorSpeedMult = meteorSpeedMult,
            spawnInterval = spawnInterval,
            allowHold = allowHold,
            allowSplitter = allowSplitter,
            allowMagnetic = allowMagnetic,
            allowReverse = allowReverse,
            allowBeams = allowBeams,
            allowPulsar = allowPulsar,
            allowSurge = allowSurge,
            allowTwins = allowTwins,
            allowShield = allowShield,
            baseGems = baseGems,
            star2Combo = star2Combo,
            star3Score = star3Score
        )
    }

    fun findSkin(id: String): SkinDef = SKINS.firstOrNull { it.id == id } ?: SKINS[0]

    fun findTheme(id: String): ThemeDef = THEMES.firstOrNull { it.id == id } ?: THEMES[0]

    fun findAchievement(id: String): AchievementDef? = ACHIEVEMENTS.firstOrNull { it.id == id }

    fun getUpgradeCost(upg: UpgradeDef, currentLvl: Int): Int = upg.baseCost + currentLvl * upg.costStep
}

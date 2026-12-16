package com.aponanii.orbit.engine

/**
 * Profil joueur local persistant (campagne 100 niveaux, records, économie, boutique, réglages).
 */
class PlayerProfile {
    var highestUnlocked: Int = 1
    var selectedLevel: Int = 1
    val levelStars: MutableMap<Int, Int> = HashMap()
    val levelBest: MutableMap<Int, Int> = HashMap()

    var endlessBest: Int = 0
    var gems: Int = 40 // Cadeau de bienvenue
    var winStreak: Int = 0
    var bestStreak: Int = 0
    var totalNearMisses: Int = 0
    var totalStarsCollected: Int = 0

    var muted: Boolean = false
    var musicVol: Float = 0.70f
    var sfxVol: Float = 0.85f
    var hapticsEnabled: Boolean = true
    var controlMode: ControlMode = ControlMode.HYBRID
    var swipeSensitivity: SwipeSensitivity = SwipeSensitivity.NORMAL
    var highContrast: Boolean = false
    var tutorialDone: Boolean = false
    var renderMode: RenderMode = RenderMode.MODE_3D
    var quality: QualityPreset = QualityPreset.MEDIUM

    var skinId: String = "orb"
    var themeId: String = "auto"
    val ownedSkins: MutableSet<String> = linkedSetOf("orb")
    val ownedThemes: MutableSet<String> = linkedSetOf("auto")
    val unlockedAch: MutableSet<String> = linkedSetOf()
    val claimedAch: MutableSet<String> = linkedSetOf()

    var lastDailyGiftDate: String = ""
    var dailyBestDate: String = ""
    var dailyBestScore: Int = 0

    val upgrades: MutableMap<String, Int> = mutableMapOf(
        "shieldDur" to 0,
        "magnetPower" to 0,
        "overdriveRate" to 0,
        "nearMissBonus" to 0,
        "slowDur" to 0
    )

    fun getUpgradeLevel(id: String): Int = (upgrades[id] ?: 0).coerceIn(0, 5)

    fun getTotalCampaignStars(): Int {
        var total = 0
        for (v in levelStars.values) total += v
        return total
    }

    fun tryBuyUpgrade(upg: UpgradeDef): Boolean {
        val lvl = getUpgradeLevel(upg.id)
        if (lvl >= upg.maxLvl) return false
        val cost = OrbitCatalog.getUpgradeCost(upg, lvl)
        if (gems < cost) return false
        gems -= cost
        upgrades[upg.id] = lvl + 1
        return true
    }

    fun tryEquipOrBuySkin(skin: SkinDef): Boolean {
        if (ownedSkins.contains(skin.id)) {
            skinId = skin.id
            return true
        }
        if (gems < skin.cost) return false
        gems -= skin.cost
        ownedSkins.add(skin.id)
        skinId = skin.id
        return true
    }

    fun tryEquipOrBuyTheme(theme: ThemeDef): Boolean {
        if (ownedThemes.contains(theme.id)) {
            themeId = theme.id
            return true
        }
        if (gems < theme.cost) return false
        gems -= theme.cost
        ownedThemes.add(theme.id)
        themeId = theme.id
        return true
    }

    fun tryClaimAchievement(ach: AchievementDef): Boolean {
        if (!unlockedAch.contains(ach.id) || claimedAch.contains(ach.id)) return false
        claimedAch.add(ach.id)
        gems += ach.reward
        return true
    }

    fun tryClaimDailyGift(todayKey: String): Boolean {
        if (lastDailyGiftDate == todayKey) return false
        lastDailyGiftDate = todayKey
        gems += 50
        return true
    }

    fun sanitize() {
        ownedSkins.add("orb")
        ownedThemes.add("auto")
        if (!ownedSkins.contains(skinId) || OrbitCatalog.SKINS.none { it.id == skinId }) {
            skinId = "orb"
        }
        if (!ownedThemes.contains(themeId) || OrbitCatalog.THEMES.none { it.id == themeId }) {
            themeId = "auto"
        }
        highestUnlocked = highestUnlocked.coerceIn(1, OrbitConfig.TOTAL_LEVELS)
        selectedLevel = selectedLevel.coerceIn(1, highestUnlocked)
        musicVol = musicVol.coerceIn(0f, 1f)
        sfxVol = sfxVol.coerceIn(0f, 1f)
    }
}

interface ProfileStore {
    fun load(): PlayerProfile
    fun save(profile: PlayerProfile)

    object InMemory : ProfileStore {
        private var cached: PlayerProfile = PlayerProfile()
        override fun load(): PlayerProfile = cached
        override fun save(profile: PlayerProfile) {
            cached = profile
        }
    }
}

package com.aponanii.orbit.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class RunEndSummary(
    val victory: Boolean,
    val playMode: PlayMode,
    val levelNum: Int,
    val chapterName: String,
    val starsEarned: Int,
    val gemsEarned: Int,
    val streak: Int,
    val score: Int,
    val best: Int,
    val isNewRecord: Boolean,
    val elapsedSec: Float,
    val maxCombo: Int,
    val nearMisses: Int,
    val starsCollected: Int,
    val hasNext: Boolean
)

data class ToastNotification(
    val id: Long,
    val icon: String,
    val title: String,
    val subtitle: String
)

/**
 * Snapshot léger destiné à l'interface Compose (émis uniquement sur changement discret).
 */
data class EngineHudSnapshot(
    val state: GameState = GameState.PLAYING,
    val playMode: PlayMode = PlayMode.CAMPAIGN,
    val levelNum: Int = 1,
    val lvlLabel: String = "Niv. 1/100",
    val gimmickLabel: String = "Initiation",
    val subMeta: String = "★ 0/8",
    val progressPct: Int = 0,
    val isBossBar: Boolean = false,
    val score: Int = 0,
    val combo: Int = 1,
    val orbit: Int = 1,
    val orbitDir: Int = 1,
    val shieldSec: Int = 0,
    val shieldWarn: Boolean = false,
    val magnetSec: Int = 0,
    val slowSec: Int = 0,
    val slowWarn: Boolean = false,
    val overdrivePct: Int = 0,
    val overdriveActive: Boolean = false,
    val bannerText: String = "",
    val bannerIsBoss: Boolean = false,
    val tutorialStep: Int = 0, // 0: inactif, 1: orbite, 2: étoile/frôlement, 3: surcharge
    val endSummary: RunEndSummary? = null,
    val latestToast: ToastNotification? = null,
    val fps: Int = 60
)

/**
 * Paramètres de rendu réutilisés à chaque frame (zéro allocation).
 */
class RenderSnapshot(val world: WorldState) {
    var state: GameState = GameState.PLAYING
    var chapterNum: Int = 1
    var chapter: ChapterDef = OrbitCatalog.CHAPTERS[0]
    var alpha: Float = 1f
    var ambientTime: Float = 0f
    var shakeTime: Float = 0f
    var shakeMag: Float = 0f
    var reducedMotion: Boolean = false
    var skinId: String = "orb"
    var themeId: String = "auto"
    var orbitDir: Int = 1
}

/**
 * Moteur de jeu complet d'ORBIT natif Android :
 * - Boucle fixe 60 Hz avec interpolation et pools zéro-GC
 * - Campagne 100 niveaux (10 chapitres), Mini-Boss & Boss à 2 phases
 * - Mode Infini & Défi du Jour (graine déterministe)
 * - 5 types d'obstacles + rayons balayés + 4 pouvoirs + 4 événements dynamiques
 */
class CoreEngine(
    val profile: PlayerProfile = PlayerProfile(),
    private val profileStore: ProfileStore = ProfileStore.InMemory,
    val audio: AudioFeedbackSink = AudioFeedbackSink.NoOp,
    val haptics: HapticFeedbackSink = HapticFeedbackSink.NoOp,
    initialState: GameState = GameState.PLAYING
) {
    val world = WorldState()
    val commands = CommandQueue()
    val spawner = SpawnerSystem()
    val renderSnapshot = RenderSnapshot(world)

    var state: GameState = initialState
        private set
    var playMode: PlayMode = PlayMode.CAMPAIGN
        private set
    var currentLevelNum: Int = profile.selectedLevel.coerceIn(1, OrbitConfig.TOTAL_LEVELS)
        private set
    var spec: LevelSpec = OrbitCatalog.getLevelSpec(currentLevelNum)
        private set
    var dailyInfo: DailyChallengeInfo? = null
        private set
    var rng: FloatRng = FloatRng.System
        internal set

    var reducedMotion: Boolean = false
    var orbitDir: Int = 1
        internal set

    // État de la manche
    var score: Int = 0
        private set
    var combo: Int = 1
        private set
    var maxCombo: Int = 1
        private set
    var streak: Int = 0
        private set
    var misses: Int = 0
        private set
    var starsCollected: Int = 0
        private set
    var nearMisses: Int = 0
        private set
    var shieldsBroken: Int = 0
        private set
    var elapsed: Float = 0f
        private set
    var ambientTime: Float = 0f
        private set

    // Timers internes
    private var endlessSpecLvl: Int = -1
    private var spawnTimer: Float = 0.65f
    private var beamTimer: Float = 4.2f
    internal var powerCooldown: Float = 6.5f
    internal var starCooldown: Float = 0.25f
    internal var reverseTimer: Float = 10f
    internal var eventTimer: Float = 15f
    internal var hasActiveEvent: Boolean = false
    internal val activeEvent = ActiveRunEvent()

    private var warnTickShield: Float = 0f
    private var warnTickSlow: Float = 0f
    var shakeTime: Float = 0f
        private set
    var shakeMag: Float = 0f
        private set
    var hitStop: Float = 0f
        private set

    private var bannerTime: Float = 0f
    private var bannerText: String = ""
    private var bannerIsBoss: Boolean = false
    var tutorialStep: Int = 0
        private set
    private var lastEndSummary: RunEndSummary? = null
    private var toastSeq: Long = 0L
    private var latestToast: ToastNotification? = null

    private var accumulator: Float = 0f
    private var lastFrameNanos: Long = 0L
    private var fpsFrameCount: Int = 0
    private var fpsTimerSec: Float = 0f
    private var currentFps: Int = 60

    private val _hudState = MutableStateFlow(EngineHudSnapshot())
    val hudState: StateFlow<EngineHudSnapshot> = _hudState.asStateFlow()

    init {
        profile.sanitize()
        currentLevelNum = profile.selectedLevel
        spec = OrbitCatalog.getLevelSpec(currentLevelNum)
        if (state == GameState.PLAYING) {
            resetRun()
        } else {
            world.resetForRun()
            emitHudIfChanged(force = true)
        }
    }

    fun saveProfileNow() {
        profileStore.save(profile)
    }

    fun finishTutorial() {
        tutorialStep = 0
        profile.tutorialDone = true
        profileStore.save(profile)
        emitHudIfChanged(force = true)
    }

    fun replayTutorial() {
        profile.tutorialDone = false
        tutorialStep = 0
        profileStore.save(profile)
        startCampaignLevel(1)
    }

    fun onAppBackgrounded() {
        commands.enqueue(CommandQueue.CMD_PAUSE)
    }

    fun resetClock() {
        lastFrameNanos = 0L
        accumulator = 0f
    }

    fun selectLevel(levelNum: Int) {
        val clamped = levelNum.coerceIn(1, profile.highestUnlocked)
        currentLevelNum = clamped
        profile.selectedLevel = clamped
        spec = OrbitCatalog.getLevelSpec(clamped)
        profileStore.save(profile)
        emitHudIfChanged(force = true)
    }

    fun startCampaignLevel(levelNum: Int) {
        playMode = PlayMode.CAMPAIGN
        selectLevel(levelNum)
        resetRun()
        setState(GameState.PLAYING)
    }

    fun startEndless() {
        playMode = PlayMode.ENDLESS
        endlessSpecLvl = profile.highestUnlocked.coerceIn(15, OrbitConfig.TOTAL_LEVELS)
        spec = OrbitCatalog.getLevelSpec(endlessSpecLvl)
        resetRun()
        setState(GameState.PLAYING)
    }

    fun startDailyChallenge(dateKey: String = DailyChallenge.getTodayDateKey()) {
        playMode = PlayMode.DAILY
        val info = DailyChallenge.getDailyChallengeInfo(dateKey)
        dailyInfo = info
        spec = info.spec
        resetRun()
        setState(GameState.PLAYING)
    }

    fun getOmega(): Float {
        var base = if (playMode == PlayMode.ENDLESS || playMode == PlayMode.DAILY) {
            OrbitConfig.BASE_OMEGA * (0.95f + min(0.85f, elapsed / 120f))
        } else {
            OrbitConfig.BASE_OMEGA * spec.omegaMult
        }
        if (spec.allowSurge) {
            base *= 1.0f + sin(elapsed * 0.95f) * 0.24f
        }
        return base * orbitDir
    }

    fun resetRun() {
        when (playMode) {
            PlayMode.CAMPAIGN -> {
                rng = FloatRng.System
                spec = OrbitCatalog.getLevelSpec(currentLevelNum)
            }
            PlayMode.DAILY -> {
                val info = dailyInfo ?: DailyChallenge.getDailyChallengeInfo()
                dailyInfo = info
                rng = SeededRng(info.seed)
                spec = info.spec
            }
            PlayMode.ENDLESS -> {
                rng = FloatRng.System
                endlessSpecLvl = 15
                spec = OrbitCatalog.getLevelSpec(15)
            }
        }

        score = 0
        combo = 1
        maxCombo = 1
        streak = 0
        misses = 0
        starsCollected = 0
        nearMisses = 0
        shieldsBroken = 0
        elapsed = 0f
        hitStop = 0f
        lastEndSummary = null
        EventsSystem.resetRunEvents(this)

        spawnTimer = 0.65f
        beamTimer = 4.2f
        powerCooldown = 6.5f
        starCooldown = 0.25f
        shakeTime = 0f
        shakeMag = 0f
        bannerTime = 0f
        bannerText = ""
        bannerIsBoss = false
        warnTickShield = 0f
        warnTickSlow = 0f
        accumulator = 0f

        world.resetForRun()

        val chNum = spec.chapterIdx + 1
        audio.setCombo(1)
        audio.setMusicState(chNum, playMode == PlayMode.CAMPAIGN && spec.isBoss)

        when {
            playMode == PlayMode.CAMPAIGN && spec.isBoss -> BossSystem.initBoss(this)
            playMode == PlayMode.CAMPAIGN -> showBanner("NIVEAU ${spec.num} • ${spec.goalText}", isBoss = false, durationSec = 1.9f)
            playMode == PlayMode.DAILY -> showBanner("📅 DÉFI DU JOUR • ${spec.chapter.name}", isBoss = false, durationSec = 2.1f)
            else -> showBanner("MODE INFINI", isBoss = false, durationSec = 1.8f)
        }

        emitHudIfChanged(force = true)
    }

    fun setState(next: GameState) {
        val prev = state
        state = next
        accumulator = 0f

        when (next) {
            GameState.PLAYING -> {
                if (prev == GameState.MENU || prev == GameState.GAMEOVER || prev == GameState.VICTORY) {
                    resetRun()
                }
                if (!profile.tutorialDone && tutorialStep == 0) {
                    tutorialStep = 1
                }
                audio.startMusic()
            }
            GameState.PAUSED -> {
                audio.stopMusic()
            }
            GameState.MENU -> {
                audio.stopMusic()
                hideBanner()
                world.boss.active = false
                spec = OrbitCatalog.getLevelSpec(profile.selectedLevel)
            }
            GameState.GAMEOVER -> handleGameOver()
            GameState.VICTORY -> handleVictory()
        }
        emitHudIfChanged(force = true)
    }

    private fun handleGameOver() {
        audio.stopMusic()
        hideBanner()
        profile.winStreak = 0

        val gemsEarned = max(4, (starsCollected * 1.2f + nearMisses * 2f).toInt())
        profile.gems += gemsEarned

        val best: Int
        var isNewRecord = false
        when {
            playMode == PlayMode.DAILY && dailyInfo != null -> {
                val info = dailyInfo!!
                val prevDaily = if (profile.dailyBestDate == info.dateKey) profile.dailyBestScore else 0
                if (score > prevDaily) {
                    profile.dailyBestDate = info.dateKey
                    profile.dailyBestScore = score
                    isNewRecord = true
                }
                best = profile.dailyBestScore
            }
            playMode == PlayMode.ENDLESS -> {
                if (score > profile.endlessBest) {
                    profile.endlessBest = score
                    isNewRecord = true
                }
                best = profile.endlessBest
            }
            else -> {
                val prevBest = profile.levelBest[spec.num] ?: 0
                if (score > prevBest) {
                    profile.levelBest[spec.num] = score
                    isNewRecord = true
                }
                best = profile.levelBest[spec.num] ?: score
            }
        }

        profileStore.save(profile)
        audio.playGameOver()
        haptics.onGameOver()

        lastEndSummary = RunEndSummary(
            victory = false,
            playMode = playMode,
            levelNum = spec.num,
            chapterName = spec.chapter.name,
            starsEarned = 0,
            gemsEarned = gemsEarned,
            streak = 0,
            score = score,
            best = best,
            isNewRecord = isNewRecord,
            elapsedSec = elapsed,
            maxCombo = maxCombo,
            nearMisses = nearMisses,
            starsCollected = starsCollected,
            hasNext = false
        )
    }

    private fun handleVictory() {
        audio.stopMusic()
        hideBanner()

        var starsEarned = 1
        if (shieldsBroken == 0 || maxCombo >= spec.star2Combo) starsEarned = 2
        if (shieldsBroken == 0 && (score >= spec.star3Score || nearMisses >= 3 || maxCombo >= spec.star2Combo + 1)) {
            starsEarned = 3
        }

        val prevStars = profile.levelStars[spec.num] ?: 0
        if (starsEarned > prevStars) profile.levelStars[spec.num] = starsEarned

        var isNewRecord = false
        val prevBest = profile.levelBest[spec.num] ?: 0
        if (score > prevBest) {
            profile.levelBest[spec.num] = score
            isNewRecord = true
        }

        if (spec.num >= profile.highestUnlocked && spec.num < OrbitConfig.TOTAL_LEVELS) {
            profile.highestUnlocked = spec.num + 1
        }
        if (spec.num < OrbitConfig.TOTAL_LEVELS) {
            profile.selectedLevel = min(profile.highestUnlocked, spec.num + 1)
        }

        profile.winStreak += 1
        if (profile.winStreak > profile.bestStreak) profile.bestStreak = profile.winStreak
        val streakMult = 1f + min(0.75f, (profile.winStreak - 1) * 0.15f)
        val starBonus = when (starsEarned) {
            3 -> 20
            2 -> 10
            else -> 0
        }
        val gemsEarned = ((spec.baseGems + starBonus + nearMisses * 2) * streakMult).roundToInt()
        profile.gems += gemsEarned

        if (spec.num >= 10) unlockAchievement("lvl_10")
        if (spec.num >= 30) unlockAchievement("lvl_30")
        if (spec.num >= 50) unlockAchievement("lvl_50")
        if (spec.num >= 100) unlockAchievement("lvl_100")
        if (profile.winStreak >= 5) unlockAchievement("streak_5")
        val totalCampaignStars = profile.getTotalCampaignStars()
        if (totalCampaignStars >= 30) unlockAchievement("stars_30")
        if (totalCampaignStars >= 150) unlockAchievement("stars_150")

        profileStore.save(profile)
        audio.playVictory()
        haptics.onOverdrive()

        lastEndSummary = RunEndSummary(
            victory = true,
            playMode = playMode,
            levelNum = spec.num,
            chapterName = spec.chapter.name,
            starsEarned = starsEarned,
            gemsEarned = gemsEarned,
            streak = profile.winStreak,
            score = score,
            best = profile.levelBest[spec.num] ?: score,
            isNewRecord = isNewRecord,
            elapsedSec = elapsed,
            maxCombo = maxCombo,
            nearMisses = nearMisses,
            starsCollected = starsCollected,
            hasNext = spec.num < OrbitConfig.TOTAL_LEVELS
        )
    }

    fun shiftOrbit(dir: Int) {
        if (state != GameState.PLAYING || dir == 0) return
        val p = world.player
        val nextOrbit = (p.orbit + dir).coerceIn(0, 2)
        if (nextOrbit == p.orbit) return

        p.orbit = nextOrbit
        p.fromR = p.r
        p.toR = OrbitConfig.ORBIT_RADII[nextOrbit]
        val span = OrbitConfig.ORBIT_RADII[1] - OrbitConfig.ORBIT_RADII[0]
        p.transDur = max(0.04f, OrbitConfig.SWITCH_TIME_SEC * (abs(p.toR - p.fromR) / span))
        p.transT = 0f

        world.coreReact.pulse = min(1f, world.coreReact.pulse + 0.35f)
        if (tutorialStep == 1) tutorialStep = 2
        audio.playSwitch(dir)
        haptics.onOrbitShift()
        emitHudIfChanged(force = false)
    }

    fun triggerOverdrive() {
        if (state != GameState.PLAYING) return
        val p = world.player
        if (p.overdrive > 0f || p.overdriveCharge < 100f) return

        p.overdriveCharge = 0f
        p.overdrive = OrbitConfig.OVERDRIVE_DUR_SEC
        if (tutorialStep == 3) finishTutorial()

        val px = cos(p.angle) * p.r
        val py = sin(p.angle) * p.r
        world.spawnFloatText(px, py - 20f, "SURCHARGE !", OrbitConfig.COL_GOLD, 1.25f)
        world.spawnBurst(px, py, OrbitConfig.COL_CYAN, 18, 175f, reducedMotion)
        world.triggerWave(px, py, 240f, OrbitConfig.COL_CYAN, reducedMotion)
        world.coreReact.pulse = 1f
        audio.playOverdrive()
        haptics.onOverdrive()

        if (world.boss.active) {
            BossSystem.damageBoss(this, 1, "CHOC DE PHASE !")
        }
        emitHudIfChanged(force = true)
    }

    fun addOverdriveCharge(amount: Float) {
        val p = world.player
        if (p.overdrive > 0f) return
        val rateMult = 1f + profile.getUpgradeLevel("overdriveRate") * 0.14f
        p.overdriveCharge = min(100f, p.overdriveCharge + amount * rateMult)
    }

    internal fun addScore(points: Int) {
        score += points
    }

    internal fun triggerHitStop(durationSec: Float) {
        hitStop = max(hitStop, durationSec)
    }

    internal fun showBanner(text: String, isBoss: Boolean, durationSec: Float) {
        bannerText = text
        bannerIsBoss = isBoss
        bannerTime = durationSec
    }

    internal fun hideBanner() {
        bannerTime = 0f
        bannerText = ""
        bannerIsBoss = false
    }

    fun showToast(icon: String, title: String, subtitle: String) {
        toastSeq++
        latestToast = ToastNotification(toastSeq, icon, title, subtitle)
        emitHudIfChanged(force = true)
    }

    fun unlockAchievement(id: String) {
        if (profile.unlockedAch.contains(id)) return
        val ach = OrbitCatalog.findAchievement(id) ?: return
        profile.unlockedAch.add(id)
        profileStore.save(profile)
        audio.playAchievement()
        showToast(ach.ico, ach.title, "+${ach.reward} 💎 à réclamer")
    }

    fun checkGoalCompletion() {
        if (tutorialStep == 2 && (starsCollected > 0 || nearMisses > 0)) {
            tutorialStep = 3
        }
        if (playMode != PlayMode.CAMPAIGN || state != GameState.PLAYING) return
        when (spec.goalType) {
            LevelGoalType.STARS -> if (starsCollected >= spec.goalTarget) setState(GameState.VICTORY)
            LevelGoalType.SURVIVE -> if (elapsed >= spec.goalTarget) setState(GameState.VICTORY)
            LevelGoalType.NEARMISS -> if (nearMisses >= spec.goalTarget) setState(GameState.VICTORY)
            LevelGoalType.BOSS -> Unit
        }
    }

    internal fun onStarCollected(px: Float, py: Float, sx: Float, sy: Float, wasBossCore: Boolean) {
        starsCollected++
        profile.totalStarsCollected++
        streak++
        misses = 0
        combo = min(OrbitConfig.MAX_COMBO, max(1, streak))
        if (combo > maxCombo) maxCombo = combo
        audio.setCombo(combo)

        val gained = (OrbitConfig.STAR_POINTS * combo * EventsSystem.scoreMult(this)).roundToInt()
        score += gained
        addOverdriveCharge(OrbitConfig.OVERDRIVE_STAR_GAIN)
        world.coreReact.pulse = min(1f, world.coreReact.pulse + 0.25f)

        world.spawnFloatText(sx, sy - 14f, "+$gained", OrbitConfig.COL_GOLD, if (combo >= 6) 1.12f else 0.95f)
        if (combo == OrbitConfig.MAX_COMBO && streak == OrbitConfig.MAX_COMBO) {
            world.spawnFloatText(px, py - 30f, "COMBO x8 !", OrbitConfig.COL_GOLD, 1.25f)
            unlockAchievement("combo_8")
        }
        world.spawnBurst(sx, sy, OrbitConfig.COL_GOLD, 10, 135f, reducedMotion)
        audio.playStar(combo)
        haptics.onStarCollect()

        if (wasBossCore) {
            BossSystem.damageBoss(this, 1, "IMPACT SUR LE BOSS !")
        } else {
            checkGoalCompletion()
        }
    }

    internal fun onStarMissed() {
        misses++
        if (misses >= OrbitConfig.MISS_LIMIT) {
            combo = 1
            streak = 0
            misses = 0
            audio.setCombo(1)
        }
    }

    fun triggerEmp(px: Float, py: Float) {
        var cleared = 0
        val obstacles = world.obstacles
        for (i in obstacles.indices) {
            val m = obstacles[i]
            if (!m.active) continue
            m.active = false
            cleared++
            world.spawnBurst(cos(m.a) * m.r, sin(m.a) * m.r, OrbitConfig.COL_EMP, 8, 150f, reducedMotion)
        }
        val beams = world.beams
        for (i in beams.indices) {
            if (beams[i].active) {
                beams[i].active = false
                cleared++
            }
        }
        val pts = OrbitConfig.EMP_BASE_PTS + cleared * OrbitConfig.EMP_PER_ENTITY_PTS
        score += pts
        world.spawnFloatText(px, py - 18f, "EMP ! +$pts", OrbitConfig.COL_EMP, 1.2f)
        world.triggerWave(px, py, 360f, OrbitConfig.COL_EMP, reducedMotion)
        world.coreReact.pulse = 0.95f
        if (!reducedMotion) {
            shakeTime = 0.18f
            shakeMag = 6f
        }
        audio.playEmp()
        haptics.onEmp()

        if (world.boss.active) {
            BossSystem.damageBoss(this, 1, "EMP SUR LE BOSS !")
        }
    }

    internal fun registerNearMiss(x: Float, y: Float) {
        nearMisses++
        profile.totalNearMisses++
        val bonusMult = 1f + profile.getUpgradeLevel("nearMissBonus") * 0.2f
        val pts = (OrbitConfig.NEARMISS_POINTS * combo * bonusMult).roundToInt()
        score += pts
        addOverdriveCharge(OrbitConfig.OVERDRIVE_NEARMISS_GAIN)
        world.spawnFloatText(x, y - 16f, "FRÔLEMENT ! +$pts", OrbitConfig.COL_CYAN, 1.05f)
        world.spawnBurst(x, y, OrbitConfig.COL_CYAN, 7, 105f, reducedMotion)
        audio.playNearMiss()
        haptics.onNearMiss()

        if (nearMisses >= 8) unlockAchievement("near_miss_10")
        if (profile.totalNearMisses >= 50) unlockAchievement("near_miss_total")
        checkGoalCompletion()
    }

    internal fun onPlayerHit(mx: Float, my: Float): Boolean {
        val p = world.player
        if (p.shield > 0f) {
            p.shield = 0f
            p.invuln = 0.75f
            shieldsBroken++
            hitStop = 0.04f
            if (!reducedMotion) {
                shakeTime = 0.18f
                shakeMag = 6f
            }
            world.spawnFloatText(mx, my - 14f, "BOUCLIER BRISÉ", OrbitConfig.COL_MINT, 1.0f)
            world.spawnBurst(mx, my, OrbitConfig.COL_MINT, 15, 165f, reducedMotion)
            audio.playShatter()
            haptics.onShieldBreak()
            return false
        }

        if (!reducedMotion) {
            shakeTime = 0.30f
            shakeMag = 10f
        }
        val px = cos(p.angle) * p.r
        val py = sin(p.angle) * p.r
        world.spawnBurst(px, py, OrbitConfig.COL_PINK, 26, 195f, reducedMotion)
        setState(GameState.GAMEOVER)
        return true
    }

    fun stepFrame(nowNanos: Long): RenderSnapshot {
        val dt = if (lastFrameNanos == 0L) {
            OrbitConfig.FIXED_STEP_SEC
        } else {
            val rawSec = ((nowNanos - lastFrameNanos).coerceAtLeast(0L)) / 1_000_000_000f
            min(rawSec, OrbitConfig.MAX_DELTA_SEC)
        }
        lastFrameNanos = nowNanos
        return stepDelta(dt)
    }

    fun stepDelta(dtSec: Float): RenderSnapshot {
        drainCommands()

        val clampedDt = dtSec.coerceIn(0f, OrbitConfig.MAX_DELTA_SEC)
        accumulator += clampedDt

        fpsFrameCount++
        fpsTimerSec += clampedDt
        if (fpsTimerSec >= 0.5f) {
            currentFps = (fpsFrameCount / fpsTimerSec).toInt().coerceIn(1, 240)
            fpsFrameCount = 0
            fpsTimerSec = 0f
        }

        var ticks = 0
        while (accumulator >= OrbitConfig.FIXED_STEP_SEC && ticks < OrbitConfig.MAX_TICKS_PER_FRAME) {
            fixedUpdate(OrbitConfig.FIXED_STEP_SEC)
            accumulator -= OrbitConfig.FIXED_STEP_SEC
            ticks++
        }
        if (ticks == OrbitConfig.MAX_TICKS_PER_FRAME) {
            accumulator = 0f
        }

        renderSnapshot.state = state
        renderSnapshot.chapterNum = spec.chapterIdx + 1
        renderSnapshot.chapter = spec.chapter
        renderSnapshot.alpha = if (state == GameState.PLAYING || state == GameState.MENU) {
            (accumulator / OrbitConfig.FIXED_STEP_SEC).coerceIn(0f, 1f)
        } else {
            1f
        }
        renderSnapshot.ambientTime = ambientTime
        renderSnapshot.shakeTime = shakeTime
        renderSnapshot.shakeMag = shakeMag
        renderSnapshot.reducedMotion = reducedMotion
        renderSnapshot.skinId = profile.skinId
        renderSnapshot.themeId = profile.themeId
        renderSnapshot.orbitDir = orbitDir

        emitHudIfChanged(force = false)
        return renderSnapshot
    }

    private fun drainCommands() {
        while (true) {
            val cmd = commands.poll()
            val arg = commands.lastArg
            when (cmd) {
                CommandQueue.CMD_NONE -> return
                CommandQueue.CMD_SHIFT_OUT -> shiftOrbit(1)
                CommandQueue.CMD_SHIFT_IN -> shiftOrbit(-1)
                CommandQueue.CMD_TRIGGER_OVERDRIVE -> triggerOverdrive()
                CommandQueue.CMD_START_CAMPAIGN -> startCampaignLevel(if (arg > 0) arg else profile.selectedLevel)
                CommandQueue.CMD_START_ENDLESS -> startEndless()
                CommandQueue.CMD_START_DAILY -> startDailyChallenge()
                CommandQueue.CMD_PAUSE -> if (state == GameState.PLAYING) setState(GameState.PAUSED)
                CommandQueue.CMD_RESUME -> if (state == GameState.PAUSED) setState(GameState.PLAYING)
                CommandQueue.CMD_GO_MENU -> setState(GameState.MENU)
                CommandQueue.CMD_RESTART -> {
                    resetRun()
                    setState(GameState.PLAYING)
                }
                CommandQueue.CMD_SELECT_LEVEL -> if (arg > 0) selectLevel(arg)
                CommandQueue.CMD_FINISH_TUTORIAL -> finishTutorial()
                CommandQueue.CMD_REPLAY_TUTORIAL -> replayTutorial()
            }
        }
    }

    internal fun fixedUpdate(dt: Float) {
        val w = world
        ambientTime += dt
        w.coreReact.ringSpin += dt * (0.65f + (spec.chapterIdx + 1) * 0.11f)
        if (w.coreReact.pulse > 0f) w.coreReact.pulse = max(0f, w.coreReact.pulse - dt * 2.2f)
        if (bannerTime > 0f) {
            bannerTime -= dt
            if (bannerTime <= 0f) hideBanner()
        }
        if (shakeTime > 0f) shakeTime = max(0f, shakeTime - dt)

        if (w.wave.active) {
            w.wave.life -= dt
            w.wave.r = w.wave.maxR * (1f - w.wave.life / w.wave.maxLife)
            if (w.wave.life <= 0f) w.wave.active = false
        }

        val particles = w.particles
        for (i in particles.indices) {
            val pt = particles[i]
            if (!pt.active) continue
            pt.x += pt.vx * dt
            pt.y += pt.vy * dt
            pt.vx *= 0.955f
            pt.vy *= 0.955f
            pt.life -= dt
            if (pt.life <= 0f) pt.active = false
        }

        val floats = w.floats
        for (i in floats.indices) {
            val f = floats[i]
            if (!f.active) continue
            f.y += f.vy * dt
            f.vy *= 0.96f
            f.life -= dt
            if (f.life <= 0f) f.active = false
        }

        val p = w.player
        if (state == GameState.MENU) {
            p.prevAngle = p.angle
            p.prevR = p.r
            if (!reducedMotion) {
                p.angle = OrbitMath.wrapAngle(p.angle + OrbitConfig.BASE_OMEGA * 0.42f * dt)
            }
            return
        }
        if (state != GameState.PLAYING) return

        if (hitStop > 0f) {
            hitStop = max(0f, hitStop - dt)
            return
        }

        elapsed += dt
        if (playMode == PlayMode.ENDLESS) {
            val dynLvl = min(OrbitConfig.TOTAL_LEVELS, 15 + (elapsed / 3f).toInt())
            if (dynLvl != endlessSpecLvl) {
                endlessSpecLvl = dynLvl
                spec = OrbitCatalog.getLevelSpec(dynLvl)
                audio.setMusicState(spec.chapterIdx + 1, false)
            }
        } else if (spec.goalType == LevelGoalType.SURVIVE) {
            checkGoalCompletion()
            if (state != GameState.PLAYING) return
        }

        EventsSystem.updateRunEvents(this, dt)

        val omega = getOmega()
        p.prevAngle = p.angle
        p.prevR = p.r
        p.angle = OrbitMath.wrapAngle(p.angle + omega * dt)

        if (p.transT < 1f) {
            p.transT = min(1f, p.transT + dt / p.transDur)
            val eased = OrbitMath.easeOutCubic(p.transT)
            p.r = p.fromR + (p.toR - p.fromR) * eased
        }

        if (p.shield > 0f) {
            p.shield = max(0f, p.shield - dt)
            if (p.shield > 0f && p.shield <= 2.0f) {
                warnTickShield -= dt
                if (warnTickShield <= 0f) {
                    warnTickShield = 0.45f
                    audio.playWarn()
                }
            }
        }
        if (p.magnet > 0f) p.magnet = max(0f, p.magnet - dt)
        if (p.slow > 0f) {
            p.slow = max(0f, p.slow - dt)
            if (p.slow > 0f && p.slow <= 2.0f) {
                warnTickSlow -= dt
                if (warnTickSlow <= 0f) {
                    warnTickSlow = 0.45f
                    audio.playWarn()
                }
            }
        }
        if (p.overdrive > 0f) p.overdrive = max(0f, p.overdrive - dt)
        if (p.invuln > 0f) p.invuln = max(0f, p.invuln - dt)

        val px = cos(p.angle) * p.r
        val py = sin(p.angle) * p.r
        if (!reducedMotion) {
            w.pushTrailPoint(px, py)
        }

        val mScale = (if (p.slow > 0f) 0.5f else 1f) * EventsSystem.meteorSpeedMult(this)

        if (w.boss.active) {
            BossSystem.updateBoss(this, dt, mScale)
        } else {
            spawnTimer -= dt * mScale
            if (spawnTimer <= 0f) {
                spawnTimer = if (spawner.trySpawnMeteor(w, spec, rng)) {
                    spec.spawnInterval * (0.8f + rng.nextFloat() * 0.4f)
                } else {
                    0.18f
                }
            }

            if (spec.allowBeams) {
                beamTimer -= dt * mScale
                if (beamTimer <= 0f) {
                    if (spawner.trySpawnSweeperBeam(w, spec, rng)) {
                        audio.playBeamCharge()
                        beamTimer = max(3.2f, 6.5f - spec.chapterIdx * 0.32f)
                    } else {
                        beamTimer = 0.8f
                    }
                }
            }
        }

        CollisionSystem.updateStarCollision(this, dt, px, py, omega)
        if (state != GameState.PLAYING) return

        CollisionSystem.updatePowerCollision(this, dt, px, py, omega)
        if (state != GameState.PLAYING) return

        if (CollisionSystem.updateObstaclesAndCollisions(this, dt, mScale, px, py)) return
        CollisionSystem.updateBeamsAndCollisions(this, dt, mScale, px, py)
    }

    private fun emitHudIfChanged(force: Boolean) {
        val w = world
        val p = w.player
        val s = spec

        var progress = 0f
        var subMeta = ""
        var lvlLabel = "Niv. ${s.num}/100"
        var isBossBar = false

        when {
            playMode == PlayMode.DAILY -> {
                lvlLabel = "📅 Défi du Jour"
                subMeta = "${elapsed.toInt()}s"
                progress = ((elapsed % 30f) / 30f) * 100f
            }
            playMode == PlayMode.ENDLESS -> {
                lvlLabel = "Infini • Ch.${s.chapterIdx + 1}"
                subMeta = "${elapsed.toInt()}s"
                progress = ((elapsed % 30f) / 30f) * 100f
            }
            w.boss.active -> {
                lvlLabel = w.boss.name
                subMeta = "${w.boss.hp}/${w.boss.maxHp} PV"
                progress = if (w.boss.maxHp > 0) (w.boss.hp.toFloat() / w.boss.maxHp) * 100f else 0f
                isBossBar = true
            }
            s.goalType == LevelGoalType.STARS -> {
                subMeta = "★ $starsCollected/${s.goalTarget}"
                progress = (starsCollected.toFloat() / max(1, s.goalTarget)) * 100f
            }
            s.goalType == LevelGoalType.SURVIVE -> {
                val rem = max(0, ceil(s.goalTarget - elapsed).toInt())
                subMeta = "⏱ ${rem}s"
                progress = (elapsed / max(1, s.goalTarget)) * 100f
            }
            s.goalType == LevelGoalType.NEARMISS -> {
                subMeta = "⚡ $nearMisses/${s.goalTarget}"
                progress = (nearMisses.toFloat() / max(1, s.goalTarget)) * 100f
            }
        }

        val gimmick = when {
            hasActiveEvent -> activeEvent.label
            playMode == PlayMode.DAILY -> s.chapter.name
            playMode == PlayMode.CAMPAIGN -> s.chapter.gimmickLabel
            else -> "Infini"
        }

        val isOver = p.overdrive > 0f
        val overPct = if (isOver) {
            ((p.overdrive / OrbitConfig.OVERDRIVE_DUR_SEC) * 100f).toInt().coerceIn(0, 100)
        } else {
            p.overdriveCharge.toInt().coerceIn(0, 100)
        }

        val shSec = if (p.shield > 0f) ceil(p.shield).toInt() else 0
        val magSec = if (p.magnet > 0f) ceil(p.magnet).toInt() else 0
        val slSec = if (p.slow > 0f) ceil(p.slow).toInt() else 0
        val shWarn = p.shield > 0f && p.shield <= 2.0f
        val slWarn = p.slow > 0f && p.slow <= 2.0f
        val progInt = progress.toInt().coerceIn(0, 100)

        val activeTuto = if (state == GameState.PLAYING) tutorialStep else 0
        val prev = _hudState.value
        if (force ||
            prev.state != state ||
            prev.playMode != playMode ||
            prev.levelNum != s.num ||
            prev.lvlLabel != lvlLabel ||
            prev.gimmickLabel != gimmick ||
            prev.subMeta != subMeta ||
            prev.progressPct != progInt ||
            prev.isBossBar != isBossBar ||
            prev.score != score ||
            prev.combo != combo ||
            prev.orbit != p.orbit ||
            prev.orbitDir != orbitDir ||
            prev.shieldSec != shSec ||
            prev.shieldWarn != shWarn ||
            prev.magnetSec != magSec ||
            prev.slowSec != slSec ||
            prev.slowWarn != slWarn ||
            prev.overdrivePct != overPct ||
            prev.overdriveActive != isOver ||
            prev.bannerText != bannerText ||
            prev.bannerIsBoss != bannerIsBoss ||
            prev.tutorialStep != activeTuto ||
            prev.endSummary != lastEndSummary ||
            prev.latestToast != latestToast ||
            prev.fps != currentFps
        ) {
            _hudState.value = EngineHudSnapshot(
                state = state,
                playMode = playMode,
                levelNum = s.num,
                lvlLabel = lvlLabel,
                gimmickLabel = gimmick,
                subMeta = subMeta,
                progressPct = progInt,
                isBossBar = isBossBar,
                score = score,
                combo = combo,
                orbit = p.orbit,
                orbitDir = orbitDir,
                shieldSec = shSec,
                shieldWarn = shWarn,
                magnetSec = magSec,
                slowSec = slSec,
                slowWarn = slWarn,
                overdrivePct = overPct,
                overdriveActive = isOver,
                bannerText = bannerText,
                bannerIsBoss = bannerIsBoss,
                tutorialStep = activeTuto,
                endSummary = lastEndSummary,
                latestToast = latestToast,
                fps = currentFps
            )
        }
    }
}

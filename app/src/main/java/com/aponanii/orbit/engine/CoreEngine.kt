package com.aponanii.orbit.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Snapshot léger destiné à l'interface Compose (émis uniquement lors de changements discrets).
 */
data class EngineHudSnapshot(
    val state: GameState = GameState.PLAYING,
    val orbit: Int = 1,
    val orbitDir: Int = 1,
    val overdrivePct: Int = 0,
    val overdriveActive: Boolean = false,
    val elapsedSec: Int = 0,
    val fps: Int = 60
)

/**
 * Paramètres de rendu réutilisés à chaque frame (zéro allocation).
 */
class RenderSnapshot(val world: WorldState) {
    var state: GameState = GameState.PLAYING
    var alpha: Float = 1f
    var ambientTime: Float = 0f
    var shakeTime: Float = 0f
    var shakeMag: Float = 0f
    var reducedMotion: Boolean = false
    var orbitDir: Int = 1
}

/**
 * Cœur du moteur de jeu natif Android à pas fixe (60 Hz) avec interpolation.
 * Gère le cycle de vie, la physique orbitale, la Surcharge, les effets et le pooling zéro-GC.
 * Les systèmes de campagne (100 niveaux), collisions, spawner et boss seront branchés en Phase 3.
 */
class CoreEngine(
    private val haptics: HapticFeedbackSink = HapticFeedbackSink.NoOp
) {
    val world = WorldState()
    val commands = CommandQueue()
    val renderSnapshot = RenderSnapshot(world)

    var state: GameState = GameState.PLAYING
        private set

    var reducedMotion: Boolean = false
    var orbitDir: Int = 1
        private set

    var ambientTime: Float = 0f
        private set
    var elapsed: Float = 0f
        private set
    var shakeTime: Float = 0f
        private set
    var shakeMag: Float = 0f
        private set
    var hitStop: Float = 0f
        private set

    private var accumulator: Float = 0f
    private var lastFrameNanos: Long = 0L

    // Mesure FPS sans allocation
    private var fpsFrameCount: Int = 0
    private var fpsTimerSec: Float = 0f
    private var currentFps: Int = 60

    private val _hudState = MutableStateFlow(EngineHudSnapshot())
    val hudState: StateFlow<EngineHudSnapshot> = _hudState.asStateFlow()

    init {
        resetRun()
    }

    /**
     * Appelé depuis le cycle de vie Android (appel, verrouillage écran, arrière-plan).
     */
    fun onAppBackgrounded() {
        commands.enqueue(CommandQueue.CMD_PAUSE)
    }

    /**
     * Réinitialise le chronomètre de frame après une reprise d'activité pour éviter tout saut de delta.
     */
    fun resetClock() {
        lastFrameNanos = 0L
        accumulator = 0f
    }

    fun resetRun() {
        world.resetForRun()
        elapsed = 0f
        orbitDir = 1
        shakeTime = 0f
        shakeMag = 0f
        hitStop = 0f
        accumulator = 0f
        emitHudIfChanged(force = true)
    }

    fun setState(next: GameState) {
        val prev = state
        if (prev == next) return
        state = next
        accumulator = 0f
        if (next == GameState.PLAYING && (prev == GameState.MENU || prev == GameState.GAMEOVER || prev == GameState.VICTORY)) {
            resetRun()
        }
        emitHudIfChanged(force = true)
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
        // En Phase 2, un changement d'orbite charge légèrement la Surcharge pour tester le multi-touch
        addOverdriveCharge(18f)
        haptics.onOrbitShift()
        emitHudIfChanged(force = false)
    }

    fun addOverdriveCharge(amount: Float) {
        val p = world.player
        if (p.overdrive > 0f) return
        p.overdriveCharge = min(100f, p.overdriveCharge + amount)
    }

    fun triggerOverdrive() {
        if (state != GameState.PLAYING) return
        val p = world.player
        if (p.overdrive > 0f || p.overdriveCharge < 100f) return

        p.overdriveCharge = 0f
        p.overdrive = OrbitConfig.OVERDRIVE_DUR_SEC

        val px = cos(p.angle) * p.r
        val py = sin(p.angle) * p.r
        world.spawnFloatText(px, py - 20f, "SURCHARGE !", OrbitConfig.COL_GOLD, 1.25f)
        world.spawnBurst(px, py, OrbitConfig.COL_CYAN, 18, 175f, reducedMotion)
        world.triggerWave(px, py, 240f, OrbitConfig.COL_CYAN, reducedMotion)
        world.coreReact.pulse = 1f
        if (!reducedMotion) {
            shakeTime = 0.18f
            shakeMag = 6f
        }
        haptics.onOverdrive()
        emitHudIfChanged(force = true)
    }

    fun triggerShake(durationSec: Float, magnitude: Float) {
        if (reducedMotion) return
        shakeTime = max(shakeTime, durationSec)
        shakeMag = max(shakeMag, magnitude)
    }

    /**
     * Avance le moteur pour une frame temps réel (appelé depuis le thread OpenGL à 60/90/120 Hz).
     */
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

    /**
     * Version déterministe directement testable sur JVM avec un delta en secondes.
     */
    fun stepDelta(dtSec: Float): RenderSnapshot {
        drainCommands()

        val clampedDt = dtSec.coerceIn(0f, OrbitConfig.MAX_DELTA_SEC)
        accumulator += clampedDt

        // Calcul FPS lissé chaque 0,5 s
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
        renderSnapshot.alpha = if (state == GameState.PLAYING || state == GameState.MENU) {
            (accumulator / OrbitConfig.FIXED_STEP_SEC).coerceIn(0f, 1f)
        } else {
            1f
        }
        renderSnapshot.ambientTime = ambientTime
        renderSnapshot.shakeTime = shakeTime
        renderSnapshot.shakeMag = shakeMag
        renderSnapshot.reducedMotion = reducedMotion
        renderSnapshot.orbitDir = orbitDir

        emitHudIfChanged(force = false)
        return renderSnapshot
    }

    private fun drainCommands() {
        while (true) {
            when (commands.poll()) {
                CommandQueue.CMD_NONE -> return
                CommandQueue.CMD_SHIFT_OUT -> shiftOrbit(1)
                CommandQueue.CMD_SHIFT_IN -> shiftOrbit(-1)
                CommandQueue.CMD_TRIGGER_OVERDRIVE -> triggerOverdrive()
                CommandQueue.CMD_START_PLAYING -> setState(GameState.PLAYING)
                CommandQueue.CMD_PAUSE -> if (state == GameState.PLAYING) setState(GameState.PAUSED)
                CommandQueue.CMD_RESUME -> if (state == GameState.PAUSED) setState(GameState.PLAYING)
                CommandQueue.CMD_GO_MENU -> setState(GameState.MENU)
                CommandQueue.CMD_RESTART -> {
                    resetRun()
                    setState(GameState.PLAYING)
                }
            }
        }
    }

    /**
     * Pas de simulation fixe à 60 Hz (dt = 1/60 s).
     */
    internal fun fixedUpdate(dt: Float) {
        ambientTime += dt
        world.coreReact.ringSpin += dt * 0.76f
        if (world.coreReact.pulse > 0f) {
            world.coreReact.pulse = max(0f, world.coreReact.pulse - dt * 2.2f)
        }
        if (shakeTime > 0f) {
            shakeTime = max(0f, shakeTime - dt)
        }

        // Onde de choc
        val wv = world.wave
        if (wv.active) {
            wv.life -= dt
            wv.r = wv.maxR * (1f - wv.life / wv.maxLife)
            if (wv.life <= 0f) wv.active = false
        }

        // Particules poolées
        val particles = world.particles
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

        // Textes flottants poolés
        val floats = world.floats
        for (i in floats.indices) {
            val f = floats[i]
            if (!f.active) continue
            f.y += f.vy * dt
            f.vy *= 0.96f
            f.life -= dt
            if (f.life <= 0f) f.active = false
        }

        val p = world.player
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

        val omega = OrbitConfig.BASE_OMEGA * orbitDir
        p.prevAngle = p.angle
        p.prevR = p.r
        p.angle = OrbitMath.wrapAngle(p.angle + omega * dt)

        if (p.transT < 1f) {
            p.transT = min(1f, p.transT + dt / p.transDur)
            val eased = OrbitMath.easeOutCubic(p.transT)
            p.r = p.fromR + (p.toR - p.fromR) * eased
        }

        if (p.shield > 0f) p.shield = max(0f, p.shield - dt)
        if (p.magnet > 0f) p.magnet = max(0f, p.magnet - dt)
        if (p.slow > 0f) p.slow = max(0f, p.slow - dt)
        if (p.overdrive > 0f) p.overdrive = max(0f, p.overdrive - dt)
        if (p.invuln > 0f) p.invuln = max(0f, p.invuln - dt)

        val px = cos(p.angle) * p.r
        val py = sin(p.angle) * p.r
        if (!reducedMotion) {
            world.pushTrailPoint(px, py)
        }
    }

    private fun emitHudIfChanged(force: Boolean) {
        val p = world.player
        val isOver = p.overdrive > 0f
        val pct = if (isOver) {
            ((p.overdrive / OrbitConfig.OVERDRIVE_DUR_SEC) * 100f).toInt().coerceIn(0, 100)
        } else {
            p.overdriveCharge.toInt().coerceIn(0, 100)
        }
        val sec = elapsed.toInt()
        val prev = _hudState.value
        if (force ||
            prev.state != state ||
            prev.orbit != p.orbit ||
            prev.orbitDir != orbitDir ||
            prev.overdrivePct != pct ||
            prev.overdriveActive != isOver ||
            prev.elapsedSec != sec ||
            prev.fps != currentFps
        ) {
            _hudState.value = EngineHudSnapshot(
                state = state,
                orbit = p.orbit,
                orbitDir = orbitDir,
                overdrivePct = pct,
                overdriveActive = isOver,
                elapsedSec = sec,
                fps = currentFps
            )
        }
    }
}

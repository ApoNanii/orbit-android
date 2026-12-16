package com.aponanii.orbit.engine

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

enum class DynamicEventId {
    SOLAR,
    STARFALL,
    PORTAL,
    REVERSE
}

class ActiveRunEvent(
    var id: DynamicEventId = DynamicEventId.SOLAR,
    var label: String = "",
    var timer: Float = 0f,
    var colorArgb: Int = OrbitConfig.COL_GOLD
)

/**
 * Événements dynamiques en cours de partie :
 * - Tempête Solaire (+22% vitesse météores, ×1,5 points)
 * - Pluie d'Étoiles (apparition rapide, ×1,5 points)
 * - Portail Orbital (téléportation + 0,85s d'invulnérabilité)
 * - Inversion de phase (sens de rotation inversé)
 */
object EventsSystem {

    fun resetRunEvents(engine: CoreEngine) {
        engine.orbitDir = 1
        engine.reverseTimer = 8.5f + engine.rng.nextFloat() * 3.0f
        engine.eventTimer = 14f + engine.rng.nextFloat() * 5f
        engine.hasActiveEvent = false
    }

    fun meteorSpeedMult(engine: CoreEngine): Float {
        return if (engine.hasActiveEvent && engine.activeEvent.id == DynamicEventId.SOLAR) 1.22f else 1.0f
    }

    fun scoreMult(engine: CoreEngine): Float {
        return if (engine.hasActiveEvent &&
            (engine.activeEvent.id == DynamicEventId.SOLAR || engine.activeEvent.id == DynamicEventId.STARFALL)
        ) 1.5f else 1.0f
    }

    fun starCooldown(engine: CoreEngine): Float {
        return if (engine.hasActiveEvent && engine.activeEvent.id == DynamicEventId.STARFALL) 0.12f else 0.28f
    }

    fun updateRunEvents(engine: CoreEngine, dt: Float) {
        val w = engine.world

        if (engine.hasActiveEvent) {
            engine.activeEvent.timer -= dt
            if (engine.activeEvent.timer <= 0f) {
                engine.hasActiveEvent = false
            }
        }

        // Inversion dédiée aux chapitres Inversion / Chaos / Oméga
        if (engine.spec.allowReverse && !engine.hasActiveEvent) {
            engine.reverseTimer -= dt
            if (engine.reverseTimer <= 0f) {
                engine.reverseTimer = 8.5f + engine.rng.nextFloat() * 4.0f
                engine.orbitDir *= -1
                w.triggerWave(0f, 0f, 260f, 0xFFFF4DB8.toInt(), engine.reducedMotion)
                w.spawnFloatText(0f, -24f, "⟳ INVERSION !", 0xFFFF8CD4.toInt(), 1.25f)
                engine.audio.playBeamCharge()
            }
        }

        // Événements dynamiques en Infini, Défi du Jour ou niveaux 12+ (hors Boss)
        val allowDynamic = engine.playMode == PlayMode.ENDLESS ||
            engine.playMode == PlayMode.DAILY ||
            (engine.spec.num >= 12 && !w.boss.active)
        if (!allowDynamic || engine.hasActiveEvent) return

        engine.eventTimer -= dt
        if (engine.eventTimer <= 0f) {
            engine.eventTimer = 16f + engine.rng.nextFloat() * 7f
            val pick = DynamicEventId.entries[engine.rng.nextInt(DynamicEventId.entries.size)]
            triggerDynamicEvent(engine, pick)
        }
    }

    fun triggerDynamicEvent(engine: CoreEngine, id: DynamicEventId) {
        val w = engine.world
        val p = w.player

        when (id) {
            DynamicEventId.SOLAR -> {
                engine.hasActiveEvent = true
                engine.activeEvent.id = DynamicEventId.SOLAR
                engine.activeEvent.label = "☀ TEMPÊTE SOLAIRE ×1.5"
                engine.activeEvent.timer = 9.0f
                engine.activeEvent.colorArgb = 0xFFFFAE33.toInt()
                w.triggerWave(0f, 0f, 320f, 0xFFFFAE33.toInt(), engine.reducedMotion)
                engine.showBanner("☀ TEMPÊTE SOLAIRE • POINTS ×1,5", isBoss = false, durationSec = 2.0f)
                engine.audio.playBeamCharge()
            }
            DynamicEventId.STARFALL -> {
                engine.hasActiveEvent = true
                engine.activeEvent.id = DynamicEventId.STARFALL
                engine.activeEvent.label = "★ PLUIE D’ÉTOILES ×1.5"
                engine.activeEvent.timer = 9.0f
                engine.activeEvent.colorArgb = OrbitConfig.COL_GOLD
                w.triggerWave(0f, 0f, 300f, OrbitConfig.COL_GOLD, engine.reducedMotion)
                engine.showBanner("★ PLUIE D’ÉTOILES BONUS !", isBoss = false, durationSec = 2.0f)
                engine.audio.playLevelUp()
            }
            DynamicEventId.PORTAL -> {
                val nextOrbit = (p.orbit + 1 + engine.rng.nextInt(2)) % 3
                p.orbit = nextOrbit
                val rr = OrbitConfig.ORBIT_RADII[nextOrbit]
                p.r = rr
                p.prevR = rr
                p.fromR = rr
                p.toR = rr
                p.transT = 1f
                p.invuln = max(p.invuln, 0.85f)
                val px = cos(p.angle) * p.r
                val py = sin(p.angle) * p.r
                w.triggerWave(px, py, 190f, OrbitConfig.COL_CYAN, engine.reducedMotion)
                w.spawnBurst(px, py, OrbitConfig.COL_CYAN, 14, 150f, engine.reducedMotion)
                w.spawnFloatText(px, py - 20f, "🌀 PORTAIL ORBITAL !", OrbitConfig.COL_CYAN, 1.2f)
                engine.audio.playPower()
                engine.haptics.onOrbitShift()
            }
            DynamicEventId.REVERSE -> {
                engine.orbitDir *= -1
                w.triggerWave(0f, 0f, 260f, 0xFFFF4DB8.toInt(), engine.reducedMotion)
                w.spawnFloatText(0f, -24f, "⟳ INVERSION !", 0xFFFF8CD4.toInt(), 1.25f)
                engine.audio.playBeamCharge()
            }
        }
    }
}

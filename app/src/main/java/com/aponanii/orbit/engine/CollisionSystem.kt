package com.aponanii.orbit.engine

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Mise à jour des entités et détection des collisions :
 * étoiles, pouvoirs, obstacles (normal/halte/diviseur/éclat/magnétique), frôlements et rayons balayés.
 */
object CollisionSystem {

    fun updateStarCollision(engine: CoreEngine, dt: Float, px: Float, py: Float, omega: Float) {
        val w = engine.world
        val p = w.player
        val star = w.starItem

        if (!star.active) {
            engine.starCooldown -= dt
            if (engine.starCooldown <= 0f) {
                engine.spawner.spawnStar(w, omega, engine.orbitDir, w.boss.active, engine.rng)
                engine.starCooldown = EventsSystem.starCooldown(engine)
            }
            return
        }

        star.age += dt
        star.prevR = star.r
        star.prevA = star.a
        var sx = cos(star.a) * star.r
        var sy = sin(star.a) * star.r

        val magnetRange = OrbitConfig.MAGNET_RANGE + engine.profile.getUpgradeLevel("magnetPower") * 35f
        val pullActive = p.magnet > 0f || p.overdrive > 0f
        if (pullActive && (star.pulled || OrbitMath.hitCircle(px, py, sx, sy, magnetRange))) {
            star.pulled = true
            val k = min(1f, dt * 16f)
            star.r += (p.r - star.r) * k
            star.a = OrbitMath.wrapAngle(star.a + omega * dt + OrbitMath.signedAngleDiff(p.angle, star.a) * k)
            sx = cos(star.a) * star.r
            sy = sin(star.a) * star.r
            star.prevDiff = OrbitMath.signedAngleDiff(p.angle, star.a) * engine.orbitDir
        }

        val catchR = OrbitConfig.PLAYER_RADIUS + OrbitConfig.STAR_RADIUS + if (star.pulled) 9f else 4f
        if (OrbitMath.hitCircle(px, py, sx, sy, catchR)) {
            val wasBossCore = star.isBossCore && w.boss.active
            star.active = false
            star.pulled = false
            engine.onStarCollected(px, py, sx, sy, wasBossCore)
        } else if (!star.pulled) {
            val cd = OrbitMath.signedAngleDiff(p.angle, star.a) * engine.orbitDir
            val passed = star.age > 0.38f && star.prevDiff < 0.34f && cd >= 0.34f && cd < 1.4f
            star.prevDiff = cd
            if (passed || star.age > 5.4f) {
                star.active = false
                w.spawnBurst(sx, sy, 0xFF98A8CC.toInt(), 5, 45f, engine.reducedMotion)
                engine.onStarMissed()
            }
        }
    }

    fun updatePowerCollision(engine: CoreEngine, dt: Float, px: Float, py: Float, omega: Float) {
        val w = engine.world
        val p = w.player
        val pw = w.powerItem

        if (!pw.active) {
            engine.powerCooldown -= dt
            if (engine.powerCooldown <= 0f) {
                engine.powerCooldown = if (engine.spawner.spawnPower(w, omega, engine.orbitDir, engine.spec.allowShield, engine.rng)) {
                    OrbitConfig.POWER_COOLDOWN_SEC + engine.rng.nextFloat() * 4.5f
                } else {
                    0.45f
                }
            }
            return
        }

        pw.age += dt
        pw.prevR = pw.r
        pw.prevA = pw.a
        var pwx = cos(pw.a) * pw.r
        var pwy = sin(pw.a) * pw.r

        val magnetRange = OrbitConfig.MAGNET_RANGE + engine.profile.getUpgradeLevel("magnetPower") * 35f
        if ((p.magnet > 0f || p.overdrive > 0f) && OrbitMath.hitCircle(px, py, pwx, pwy, magnetRange * 0.72f)) {
            val k = min(1f, dt * 14f)
            pw.r += (p.r - pw.r) * k
            pw.a = OrbitMath.wrapAngle(pw.a + omega * dt + OrbitMath.signedAngleDiff(p.angle, pw.a) * k)
            pwx = cos(pw.a) * pw.r
            pwy = sin(pw.a) * pw.r
        }

        if (OrbitMath.hitCircle(px, py, pwx, pwy, OrbitConfig.PLAYER_RADIUS + OrbitConfig.POWER_RADIUS + 5f)) {
            val tp = pw.type
            pw.active = false
            w.spawnBurst(pwx, pwy, tp.colorArgb, 12, 150f, engine.reducedMotion)
            when (tp) {
                PowerType.SHIELD -> {
                    p.shield = OrbitConfig.SHIELD_DUR_SEC + engine.profile.getUpgradeLevel("shieldDur") * 1.2f
                    w.spawnFloatText(pwx, pwy - 14f, "BOUCLIER", OrbitConfig.COL_MINT, 1.0f)
                    engine.audio.playPower()
                    engine.haptics.onStarCollect()
                }
                PowerType.MAGNET -> {
                    p.magnet = OrbitConfig.MAGNET_DUR_SEC + engine.profile.getUpgradeLevel("magnetPower") * 1.2f
                    w.spawnFloatText(pwx, pwy - 14f, "AIMANT", OrbitConfig.COL_VIOLET, 1.0f)
                    engine.audio.playPower()
                    engine.haptics.onStarCollect()
                }
                PowerType.SLOW -> {
                    p.slow = OrbitConfig.SLOW_DUR_SEC + engine.profile.getUpgradeLevel("slowDur") * 1.0f
                    w.spawnFloatText(pwx, pwy - 14f, "CHRONO", OrbitConfig.COL_ICE, 1.0f)
                    engine.audio.playPower()
                    engine.haptics.onStarCollect()
                }
                PowerType.EMP -> {
                    engine.triggerEmp(px, py)
                }
            }
        } else if (pw.age > 7.8f) {
            pw.active = false
        }
    }

    /**
     * Retourne true si la partie s'est terminée (Game Over ou Victoire) pendant ce pas.
     */
    fun updateObstaclesAndCollisions(engine: CoreEngine, dt: Float, mScale: Float, px: Float, py: Float): Boolean {
        val w = engine.world
        val p = w.player
        val mdt = dt * mScale
        val obstacles = w.obstacles

        for (i in obstacles.indices) {
            val m = obstacles[i]
            if (!m.active) continue
            m.prevR = m.r
            m.prevA = m.a

            if (m.kind == ObstacleKind.MAGNETIC &&
                m.r > OrbitConfig.ORBIT_RADII[0] - 12f &&
                m.r < OrbitConfig.ORBIT_RADII[2] + 75f
            ) {
                val diffA = OrbitMath.signedAngleDiff(p.angle, m.a)
                m.va += (diffA * 2.4f).coerceIn(-2.2f, 2.2f) * mdt
                m.va = m.va.coerceIn(-1.85f, 1.85f)
            }

            m.a = OrbitMath.wrapAngle(m.a + m.va * mdt)
            if (m.holdR > 0f && m.r <= m.holdR && m.holdT > 0f) {
                m.holdT -= mdt
            } else {
                m.r -= m.vr * mdt
            }

            if (m.kind == ObstacleKind.SPLITTER && !m.didSplit && m.r <= m.splitR) {
                m.didSplit = true
                val sx = cos(m.a) * m.r
                val sy = sin(m.a) * m.r
                w.spawnBurst(sx, sy, OrbitConfig.COL_SPLIT, 10, 130f, engine.reducedMotion)
                engine.spawner.spawnSplitterShards(w, m)
                m.active = false
                engine.audio.playSplit()
                continue
            }

            if (m.r <= OrbitConfig.CORE_RADIUS * 0.72f) {
                m.active = false
                continue
            }

            val mx = cos(m.a) * m.r
            val my = sin(m.a) * m.r
            val d = hypot(px - mx, py - my)
            val hitR = (OrbitConfig.PLAYER_RADIUS + m.rad) * OrbitConfig.HITBOX_SCALE
            val nearR = (OrbitConfig.PLAYER_RADIUS + m.rad) * OrbitConfig.NEAR_MISS_MULT

            if (p.overdrive > 0f) {
                if (d <= hitR + 10f) {
                    m.active = false
                    engine.addScore(OrbitConfig.OVERDRIVE_SMASH_PTS)
                    w.spawnFloatText(mx, my - 12f, "+${OrbitConfig.OVERDRIVE_SMASH_PTS}", OrbitConfig.COL_CYAN, 0.95f)
                    w.spawnBurst(mx, my, OrbitConfig.COL_CYAN, 10, 160f, engine.reducedMotion)
                    engine.audio.playOverdriveSmash()
                    engine.haptics.onStarCollect()
                }
                continue
            }

            if (p.invuln <= 0f) {
                if (d <= hitR) {
                    m.active = false
                    if (engine.onPlayerHit(mx, my)) return true
                    continue
                }
                if (d < m.minDist) m.minDist = d
                if (!m.nearMissed && m.minDist > hitR && m.minDist <= nearR && d > m.minDist + 3.5f) {
                    m.nearMissed = true
                    engine.registerNearMiss(px, py)
                    if (engine.state != GameState.PLAYING) return true
                }
            }
        }
        return false
    }

    /**
     * Retourne true si la partie s'est terminée pendant ce pas.
     */
    fun updateBeamsAndCollisions(engine: CoreEngine, dt: Float, mScale: Float, px: Float, py: Float): Boolean {
        val w = engine.world
        val p = w.player
        val mdt = dt * mScale
        val beams = w.beams

        for (i in beams.indices) {
            val b = beams[i]
            if (!b.active) continue

            if (b.telegraph > 0f) {
                val prevT = b.telegraph
                b.telegraph -= mdt
                if (prevT > 0f && b.telegraph <= 0f) {
                    engine.audio.playBeamFire()
                }
            } else {
                b.angle = OrbitMath.wrapAngle(b.angle + b.va * mdt)
                b.duration -= mdt
                if (b.duration <= 0f) {
                    b.active = false
                    continue
                }
                if (p.overdrive <= 0f && p.invuln <= 0f) {
                    val orbitR = OrbitConfig.ORBIT_RADII[b.orbitIdx]
                    val radialDist = abs(p.r - orbitR)
                    val angularDist = OrbitMath.angleDist(p.angle, b.angle)
                    if (radialDist < OrbitConfig.PLAYER_RADIUS + 7f && angularDist < b.arc) {
                        b.active = false
                        if (engine.onPlayerHit(px, py)) return true
                    } else if (!b.nearMissed &&
                        radialDist < OrbitConfig.PLAYER_RADIUS + 18f &&
                        angularDist < b.arc + 0.28f &&
                        radialDist >= OrbitConfig.PLAYER_RADIUS + 7f
                    ) {
                        b.nearMissed = true
                        engine.registerNearMiss(px, py)
                        if (engine.state != GameState.PLAYING) return true
                    }
                }
            }
        }
        return false
    }
}

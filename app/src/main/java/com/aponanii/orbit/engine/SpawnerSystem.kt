package com.aponanii.orbit.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Générateur d'obstacles, rayons balayés, salves de Boss, étoiles et pouvoirs.
 * Pré-alloue ses tableaux de prédiction (zéro GC) et garantit qu'au moins 1 des 3 orbites
 * reste toujours franchissable (algorithme isSpawnFair3Orbits).
 */
class SpawnerSystem {

    private val fairSteps = 18
    private val fairMask = IntArray(fairSteps)
    private val fairA = FloatArray(fairSteps)
    private val freeOrbitsBuf = IntArray(3)
    private val powerCandBuf = arrayOfNulls<PowerType>(4)

    private var predR = 0f
    private var predA = 0f

    fun predictMeteorPos(m: WorldState.Obstacle, t: Float) {
        if (m.holdR > 0f && m.r >= m.holdR) {
            val tArr = (m.r - m.holdR) / max(1f, m.vr)
            predR = when {
                t <= tArr -> m.r - m.vr * t
                t <= tArr + m.holdT -> m.holdR
                else -> m.holdR - m.vr * (t - tArr - m.holdT)
            }
        } else {
            predR = m.r - m.vr * t
        }
        predA = m.a + m.va * t
    }

    private fun getOrbitMask(r: Float, threshold: Float): Int {
        if (r < OrbitConfig.CORE_RADIUS) return 0
        var mask = 0
        for (o in 0..2) {
            if (abs(r - OrbitConfig.ORBIT_RADII[o]) < threshold) {
                mask = mask or (1 shl o)
            }
        }
        return mask
    }

    fun isSpawnFair3Orbits(world: WorldState, cand: WorldState.Obstacle): Boolean {
        val thC = (OrbitConfig.PLAYER_RADIUS + cand.rad) * 1.15f + 8f
        var hasThreat = false

        for (s in 0 until fairSteps) {
            val t = 0.24f + s * 0.25f
            predictMeteorPos(cand, t)
            fairA[s] = predA
            fairMask[s] = getOrbitMask(predR, thC)
            if (fairMask[s] != 0) hasThreat = true
        }
        if (!hasThreat) return true

        val obstacles = world.obstacles
        val beams = world.beams

        for (s in 0 until fairSteps) {
            if (fairMask[s] == 0) continue
            val t = 0.24f + s * 0.25f
            val ca = fairA[s]
            var combinedMask = fairMask[s]

            for (i in obstacles.indices) {
                val o = obstacles[i]
                if (!o.active || o === cand) continue
                val thO = (OrbitConfig.PLAYER_RADIUS + o.rad) * 1.15f + 8f
                var dtOff = -0.32f
                while (dtOff <= 0.33f) {
                    val tt = t + dtOff
                    if (tt >= 0f) {
                        predictMeteorPos(o, tt)
                        if (OrbitMath.angleDist(ca, predA) <= 1.18f) {
                            combinedMask = combinedMask or getOrbitMask(predR, thO)
                        }
                    }
                    dtOff += 0.32f
                }
            }

            for (i in beams.indices) {
                val b = beams[i]
                if (!b.active) continue
                combinedMask = combinedMask or (1 shl b.orbitIdx)
            }

            if (combinedMask == 7) return false
        }
        return true
    }

    private fun initMeteor(slot: WorldState.Obstacle, kind: ObstacleKind, spec: LevelSpec, rng: FloatRng) {
        val progress = (spec.num - 1) / 99f
        slot.kind = kind
        slot.r = OrbitConfig.SPAWN_RADIUS
        slot.prevR = OrbitConfig.SPAWN_RADIUS
        slot.vr = OrbitConfig.METEOR_VR_BASE * spec.meteorSpeedMult * (0.86f + rng.nextFloat() * 0.28f)
        slot.va = (if (rng.nextFloat() < 0.5f) -1f else 1f) * (0.1f + progress * 0.92f * rng.nextFloat())
        slot.rad = OrbitConfig.METEOR_RADIUS_MIN + rng.nextFloat() * (OrbitConfig.METEOR_RADIUS_MAX - OrbitConfig.METEOR_RADIUS_MIN)
        slot.holdR = 0f
        slot.holdT = 0f
        slot.splitR = 0f
        slot.didSplit = false
        slot.isPulsar = spec.allowPulsar && rng.nextFloat() < 0.34f
        slot.minDist = Float.POSITIVE_INFINITY
        slot.nearMissed = false

        if (slot.isPulsar) {
            slot.vr *= 1.12f
        }

        when (kind) {
            ObstacleKind.HOLD -> {
                val orbitIdx = rng.nextInt(3)
                slot.holdR = OrbitConfig.ORBIT_RADII[orbitIdx]
                slot.holdT = 0.85f + rng.nextFloat() * 1.05f
            }
            ObstacleKind.SPLITTER -> {
                slot.rad = 14.5f
                slot.vr *= 0.9f
                slot.splitR = OrbitConfig.ORBIT_RADII[1] + 24f
            }
            ObstacleKind.MAGNETIC -> {
                slot.rad = 13f
                slot.vr *= 0.94f
            }
            else -> Unit
        }
    }

    fun trySpawnMeteor(world: WorldState, spec: LevelSpec, rng: FloatRng): Boolean {
        val slot = world.allocObstacle() ?: return false

        val roll = rng.nextFloat()
        val kind = when {
            spec.allowMagnetic && roll < 0.22f -> ObstacleKind.MAGNETIC
            spec.allowSplitter && roll < 0.42f -> ObstacleKind.SPLITTER
            spec.allowHold && roll < 0.62f -> ObstacleKind.HOLD
            else -> ObstacleKind.NORMAL
        }

        initMeteor(slot, kind, spec, rng)

        val baseA = rng.nextFloat() * OrbitMath.TAU_F
        for (k in 0 until 8) {
            val a = OrbitMath.wrapAngle(baseA + k * (OrbitMath.TAU_F / 8f))
            slot.a = a
            slot.prevA = a
            if (isSpawnFair3Orbits(world, slot)) {
                slot.active = true

                if (spec.allowTwins && kind == ObstacleKind.NORMAL && rng.nextFloat() < 0.25f) {
                    val twin = world.allocObstacle()
                    if (twin != null) {
                        initMeteor(twin, ObstacleKind.NORMAL, spec, rng)
                        twin.vr = slot.vr
                        twin.va = slot.va
                        twin.rad = slot.rad
                        val ta = OrbitMath.wrapAngle(slot.a + OrbitMath.PI_F)
                        twin.a = ta
                        twin.prevA = ta
                        if (isSpawnFair3Orbits(world, twin)) {
                            twin.active = true
                        }
                    }
                }
                return true
            }
        }
        return false
    }

    fun spawnSplitterShards(world: WorldState, parent: WorldState.Obstacle) {
        for (i in 0..1) {
            val off = if (i == 0) -0.34f else 0.34f
            val sh = world.allocObstacle() ?: break
            sh.kind = ObstacleKind.SHARD
            sh.r = parent.r
            sh.prevR = parent.r
            val a = OrbitMath.wrapAngle(parent.a + off * 0.25f)
            sh.a = a
            sh.prevA = a
            sh.vr = parent.vr * 1.14f
            sh.va = parent.va + off * 2.35f
            sh.rad = OrbitConfig.SHARD_RADIUS
            sh.holdR = 0f
            sh.holdT = 0f
            sh.splitR = 0f
            sh.didSplit = true
            sh.isPulsar = false
            sh.minDist = Float.POSITIVE_INFINITY
            sh.nearMissed = false
            sh.active = true
        }
    }

    fun trySpawnSweeperBeam(world: WorldState, spec: LevelSpec, rng: FloatRng, forceOrbit: Int = -1): Boolean {
        var usedMask = 0
        var count = 0
        for (i in world.beams.indices) {
            val b = world.beams[i]
            if (b.active) {
                usedMask = usedMask or (1 shl b.orbitIdx)
                count++
            }
        }
        val maxBeams = if (spec.num >= 80 && world.boss.active) 2 else 1
        if (count >= maxBeams) return false

        var freeCount = 0
        var forceFree = false
        for (o in 0..2) {
            if ((usedMask and (1 shl o)) == 0) {
                freeOrbitsBuf[freeCount++] = o
                if (o == forceOrbit) forceFree = true
            }
        }
        if (freeCount <= 1) return false

        val orbitIdx = if (forceOrbit >= 0 && forceFree) {
            forceOrbit
        } else {
            freeOrbitsBuf[rng.nextInt(freeCount)]
        }

        val beam = world.allocBeam() ?: return false
        val ch = spec.chapterIdx + 1
        beam.active = true
        beam.orbitIdx = orbitIdx
        beam.angle = OrbitMath.wrapAngle(world.player.angle + 1.65f + rng.nextFloat() * 1.35f)
        beam.arc = 0.68f + min(0.28f, ch * 0.028f)
        beam.va = (if (rng.nextFloat() < 0.5f) 1f else -1f) * (0.72f + min(0.65f, ch * 0.055f))
        val tel = max(0.92f, 1.25f - ch * 0.025f)
        beam.telegraph = tel
        beam.maxTelegraph = tel
        beam.duration = 1.3f
        beam.nearMissed = false
        return true
    }

    fun spawnBossVolley(world: WorldState, spec: LevelSpec, rng: FloatRng) {
        val safeOrbit = rng.nextInt(3)
        val baseA = OrbitMath.wrapAngle(world.player.angle + 2.15f)

        for (o in 0..2) {
            if (o == safeOrbit) continue
            val m = world.allocObstacle() ?: break
            m.kind = if (spec.allowMagnetic && rng.nextFloat() < 0.35f) ObstacleKind.MAGNETIC else ObstacleKind.HOLD
            m.r = OrbitConfig.SPAWN_RADIUS
            m.prevR = OrbitConfig.SPAWN_RADIUS
            val a = OrbitMath.wrapAngle(baseA + (o - 1) * 0.16f)
            m.a = a
            m.prevA = a
            m.vr = (112f + spec.chapterIdx * 7f) * (0.95f + rng.nextFloat() * 0.12f)
            m.va = 0.14f + spec.chapterIdx * 0.022f
            m.rad = 13.5f
            m.holdR = OrbitConfig.ORBIT_RADII[o]
            m.holdT = 0.72f
            m.splitR = 0f
            m.didSplit = false
            m.isPulsar = false
            m.minDist = Float.POSITIVE_INFINITY
            m.nearMissed = false
            m.active = true
        }
    }

    fun isSpotSafe(world: WorldState, orbitIdx: Int, angle: Float, omega: Float): Boolean {
        val r = OrbitConfig.ORBIT_RADII[orbitIdx]
        val tReach = OrbitMath.wrapAngle(angle - world.player.angle) / max(0.5f, abs(omega))
        for (i in world.obstacles.indices) {
            val o = world.obstacles[i]
            if (!o.active) continue
            predictMeteorPos(o, tReach)
            if (abs(predR - r) < 38f && OrbitMath.angleDist(predA, angle) < 0.52f) return false
        }
        for (i in world.beams.indices) {
            val b = world.beams[i]
            if (b.active && b.orbitIdx == orbitIdx) return false
        }
        return true
    }

    fun spawnStar(world: WorldState, omega: Float, orbitDir: Int, isBossCore: Boolean, rng: FloatRng): Boolean {
        val startOrbit = rng.nextInt(3)
        val base = world.player.angle + orbitDir * (1.8f + rng.nextFloat() * 1.25f)
        for (k in 0 until 6) {
            val ob = (startOrbit + k) % 3
            val a = OrbitMath.wrapAngle(base + orbitDir * k * 0.4f)
            if (isSpotSafe(world, ob, a, omega)) {
                val s = world.starItem
                s.active = true
                s.pulled = false
                s.isBossCore = isBossCore
                val rr = OrbitConfig.ORBIT_RADII[ob]
                s.r = rr
                s.prevR = rr
                s.a = a
                s.prevA = a
                s.age = 0f
                s.prevDiff = OrbitMath.signedAngleDiff(world.player.angle, a) * orbitDir
                return true
            }
        }
        return false
    }

    fun spawnPower(world: WorldState, omega: Float, orbitDir: Int, allowShield: Boolean, rng: FloatRng): Boolean {
        val startOrbit = rng.nextInt(3)
        val base = world.player.angle + orbitDir * (1.95f + rng.nextFloat() * 1.15f)

        var activeObs = 0
        for (i in world.obstacles.indices) {
            if (world.obstacles[i].active) activeObs++
        }

        var candCount = 0
        if (allowShield && world.player.shield <= 4f) powerCandBuf[candCount++] = PowerType.SHIELD
        if (world.player.magnet <= 4f) powerCandBuf[candCount++] = PowerType.MAGNET
        if (world.player.slow <= 4f) powerCandBuf[candCount++] = PowerType.SLOW
        if (activeObs >= 2 || world.boss.active) powerCandBuf[candCount++] = PowerType.EMP

        val type: PowerType = if (candCount > 0) {
            powerCandBuf[rng.nextInt(candCount)]!!
        } else if (allowShield) {
            PowerType.entries[rng.nextInt(PowerType.entries.size)]
        } else {
            when (rng.nextInt(3)) {
                0 -> PowerType.MAGNET
                1 -> PowerType.SLOW
                else -> PowerType.EMP
            }
        }

        for (k in 0 until 6) {
            val ob = (startOrbit + k) % 3
            val a = OrbitMath.wrapAngle(base + orbitDir * k * 0.42f)
            if (isSpotSafe(world, ob, a, omega)) {
                val pw = world.powerItem
                pw.active = true
                pw.type = type
                val rr = OrbitConfig.ORBIT_RADII[ob]
                pw.r = rr
                pw.prevR = rr
                pw.a = a
                pw.prevA = a
                pw.age = 0f
                return true
            }
        }
        return false
    }
}

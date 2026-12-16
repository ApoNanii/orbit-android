package com.aponanii.orbit.engine

import kotlin.math.ceil
import kotlin.math.max

/**
 * Gestion des Mini-Boss (étapes 5) et Boss de chapitre (étapes 10) avec transition Phase 2 enragée.
 */
object BossSystem {

    fun initBoss(engine: CoreEngine) {
        val b = engine.world.boss
        val spec = engine.spec
        b.active = true
        b.tier = spec.num
        b.isMini = spec.isMiniBoss
        b.name = if (b.isMini) "GARDIEN ${spec.chapter.id}" else spec.chapter.bossName
        b.hp = spec.goalTarget
        b.maxHp = spec.goalTarget
        b.phase = 1
        b.attackTimer = 1.35f
        b.patternIdx = 0
        b.hitFlash = 0f
        b.angle = 0f

        val tag = if (b.isMini) "MINI-BOSS" else "BOSS"
        engine.showBanner("⚠ $tag NIV.${spec.num} • ${b.name}", isBoss = true, durationSec = 2.4f)
        engine.audio.setBossPhase(1)
        engine.audio.playBossSpawn()
    }

    fun updateBoss(engine: CoreEngine, dt: Float, mScale: Float) {
        val w = engine.world
        val b = w.boss
        if (!b.active) return

        val spec = engine.spec
        val phaseSpeed = if (b.phase == 2) 1.45f else 1.0f
        b.angle += dt * (1.1f + spec.chapterIdx * 0.12f) * phaseSpeed
        if (b.hitFlash > 0f) b.hitFlash = max(0f, b.hitFlash - dt)

        b.attackTimer -= dt * mScale
        if (b.attackTimer <= 0f) {
            b.patternIdx++
            if (b.phase == 2) {
                when (b.patternIdx % 3) {
                    1 -> engine.spawner.spawnBossVolley(w, spec, engine.rng)
                    2 -> {
                        if (engine.spawner.trySpawnSweeperBeam(w, spec, engine.rng)) {
                            engine.audio.playBeamCharge()
                        }
                        engine.spawner.trySpawnMeteor(w, spec, engine.rng)
                    }
                    else -> {
                        engine.spawner.spawnBossVolley(w, spec, engine.rng)
                        if (spec.allowBeams && engine.spawner.trySpawnSweeperBeam(w, spec, engine.rng)) {
                            engine.audio.playBeamCharge()
                        }
                    }
                }
                b.attackTimer = max(1.05f, 1.65f - spec.chapterIdx * 0.06f)
            } else {
                when {
                    b.patternIdx % 2 == 1 -> engine.spawner.spawnBossVolley(w, spec, engine.rng)
                    (spec.allowBeams || !b.isMini) && engine.spawner.trySpawnSweeperBeam(w, spec, engine.rng) -> {
                        engine.audio.playBeamCharge()
                    }
                    else -> engine.spawner.trySpawnMeteor(w, spec, engine.rng)
                }
                b.attackTimer = max(1.3f, 2.0f - spec.chapterIdx * 0.07f)
            }
        }
    }

    fun damageBoss(engine: CoreEngine, amount: Int, label: String = "BOSS TOUCHÉ !") {
        val b = engine.world.boss
        if (!b.active) return

        b.hp = max(0, b.hp - amount)
        b.hitFlash = 0.28f
        engine.triggerHitStop(0.04f)
        engine.world.coreReact.pulse = 1.0f

        engine.world.spawnFloatText(0f, -48f, label, OrbitConfig.COL_PINK, 1.15f)
        engine.world.spawnBurst(0f, 0f, OrbitConfig.COL_GOLD, 16, 175f, engine.reducedMotion)
        engine.audio.playBossHit()
        engine.haptics.onBossHit()

        // Transition Phase 2 sous 50 % PV (pour les boss à 3 PV ou plus)
        if (b.hp > 0 && b.phase == 1 && b.maxHp >= 3 && b.hp <= ceil(b.maxHp * 0.5).toInt()) {
            b.phase = 2
            engine.showBanner("🔥 ${b.name} • PHASE 2 !", isBoss = true, durationSec = 2.0f)
            engine.world.triggerWave(0f, 0f, 340f, OrbitConfig.COL_PINK, engine.reducedMotion)
            engine.audio.setBossPhase(2)
            engine.audio.playBossSpawn()
        }

        if (b.hp <= 0) {
            b.active = false
            engine.audio.setBossPhase(0)
            engine.addScore((if (b.isMini) 150 else 260) + engine.spec.chapterIdx * 40)
            engine.world.triggerWave(0f, 0f, 380f, OrbitConfig.COL_GOLD, engine.reducedMotion)
            engine.world.spawnBurst(0f, 0f, OrbitConfig.COL_GOLD, 34, 220f, engine.reducedMotion)
            engine.audio.playBossDefeat()
            engine.setState(GameState.VICTORY)
        }
    }
}

package com.aponanii.orbit.engine

import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * État complet du monde de jeu avec pools d'objets pré-alloués.
 * Aucune allocation mémoire (zéro Garbage Collection) n'a lieu pendant la boucle 60 Hz.
 */
class WorldState {

    class BgStar(
        var nx: Float = 0f,
        var ny: Float = 0f,
        var z: Float = 0.5f,
        var r: Float = 1.2f,
        var twinkle: Float = 0f
    )

    class ShootingStar(
        var active: Boolean = false,
        var x: Float = 0f,
        var y: Float = 0f,
        var vx: Float = 0f,
        var vy: Float = 0f,
        var life: Float = 0f,
        var maxLife: Float = 0.6f
    )

    class Obstacle(
        var active: Boolean = false,
        var kind: ObstacleKind = ObstacleKind.NORMAL,
        var r: Float = 0f,
        var a: Float = 0f,
        var prevR: Float = 0f,
        var prevA: Float = 0f,
        var vr: Float = 0f,
        var va: Float = 0f,
        var rad: Float = 12f,
        var holdR: Float = 0f,
        var holdT: Float = 0f,
        var splitR: Float = 0f,
        var didSplit: Boolean = false,
        var isPulsar: Boolean = false,
        var minDist: Float = Float.POSITIVE_INFINITY,
        var nearMissed: Boolean = false
    )

    class SweeperBeam(
        var active: Boolean = false,
        var orbitIdx: Int = 0,
        var angle: Float = 0f,
        var arc: Float = 0.95f,
        var va: Float = 0.85f,
        var telegraph: Float = 1.15f,
        var maxTelegraph: Float = 1.15f,
        var duration: Float = 1.25f,
        var nearMissed: Boolean = false
    )

    class Particle(
        var active: Boolean = false,
        var x: Float = 0f,
        var y: Float = 0f,
        var vx: Float = 0f,
        var vy: Float = 0f,
        var life: Float = 0f,
        var maxLife: Float = 1f,
        var r: Float = 2f,
        var colorArgb: Int = OrbitConfig.COL_CYAN
    )

    class FloatingText(
        var active: Boolean = false,
        var x: Float = 0f,
        var y: Float = 0f,
        var vy: Float = -38f,
        var text: String = "",
        var colorArgb: Int = OrbitConfig.COL_GOLD,
        var scale: Float = 1f,
        var life: Float = 0f,
        var maxLife: Float = 0.92f
    )

    class TrailPoint(
        var x: Float = 0f,
        var y: Float = 0f,
        var valid: Boolean = false
    )

    class PlayerState(
        var orbit: Int = 1,
        var r: Float = OrbitConfig.ORBIT_RADII[1],
        var prevR: Float = OrbitConfig.ORBIT_RADII[1],
        var fromR: Float = OrbitConfig.ORBIT_RADII[1],
        var toR: Float = OrbitConfig.ORBIT_RADII[1],
        var transT: Float = 1f,
        var transDur: Float = OrbitConfig.SWITCH_TIME_SEC,
        var angle: Float = -OrbitMath.PI_F * 0.5f,
        var prevAngle: Float = -OrbitMath.PI_F * 0.5f,
        var shield: Float = 0f,
        var magnet: Float = 0f,
        var slow: Float = 0f,
        var overdrive: Float = 0f,
        var overdriveCharge: Float = 0f,
        var invuln: Float = 0f
    )

    class StarItem(
        var active: Boolean = false,
        var pulled: Boolean = false,
        var isBossCore: Boolean = false,
        var r: Float = OrbitConfig.ORBIT_RADII[0],
        var a: Float = 0f,
        var prevR: Float = OrbitConfig.ORBIT_RADII[0],
        var prevA: Float = 0f,
        var age: Float = 0f,
        var prevDiff: Float = 0f
    )

    class PowerItem(
        var active: Boolean = false,
        var type: PowerType = PowerType.SHIELD,
        var r: Float = OrbitConfig.ORBIT_RADII[2],
        var a: Float = 0f,
        var prevR: Float = OrbitConfig.ORBIT_RADII[2],
        var prevA: Float = 0f,
        var age: Float = 0f
    )

    class ShockWave(
        var active: Boolean = false,
        var x: Float = 0f,
        var y: Float = 0f,
        var r: Float = 0f,
        var maxR: Float = 360f,
        var life: Float = 0f,
        var maxLife: Float = 0.48f,
        var colorArgb: Int = OrbitConfig.COL_EMP
    )

    class BossState(
        var active: Boolean = false,
        var isMini: Boolean = false,
        var tier: Int = 0,
        var name: String = "",
        var hp: Int = 0,
        var maxHp: Int = 0,
        var phase: Int = 1,
        var attackTimer: Float = 1.4f,
        var patternIdx: Int = 0,
        var hitFlash: Float = 0f,
        var angle: Float = 0f
    )

    class CoreReactState(
        var pulse: Float = 0f,
        var ringSpin: Float = 0f,
        var flashColorArgb: Int = 0
    )

    val bgStars: Array<BgStar> = Array(OrbitConfig.BG_STARS) {
        BgStar(
            nx = Random.nextFloat() * 2f - 1f,
            ny = Random.nextFloat() * 2f - 1f,
            z = 0.3f + Random.nextFloat() * 0.7f,
            r = 0.9f + Random.nextFloat() * 1.5f,
            twinkle = Random.nextFloat() * OrbitMath.TAU_F
        )
    }

    val shootingStars: Array<ShootingStar> = Array(OrbitConfig.POOL_SHOOTING) { ShootingStar() }
    val obstacles: Array<Obstacle> = Array(OrbitConfig.POOL_OBSTACLES) { Obstacle() }
    val beams: Array<SweeperBeam> = Array(OrbitConfig.POOL_BEAMS) { SweeperBeam() }
    val particles: Array<Particle> = Array(OrbitConfig.POOL_PARTICLES) { Particle() }
    val floats: Array<FloatingText> = Array(OrbitConfig.POOL_FLOATS) { FloatingText() }
    val trail: Array<TrailPoint> = Array(OrbitConfig.TRAIL_LEN) { TrailPoint() }
    var trailHead: Int = 0

    val player = PlayerState()
    val starItem = StarItem()
    val powerItem = PowerItem()
    val wave = ShockWave()
    val boss = BossState()
    val coreReact = CoreReactState()

    fun resetForRun() {
        wave.active = false
        boss.active = false
        coreReact.pulse = 0f

        player.orbit = 1
        val midR = OrbitConfig.ORBIT_RADII[1]
        player.r = midR
        player.prevR = midR
        player.fromR = midR
        player.toR = midR
        player.transT = 1f
        player.transDur = OrbitConfig.SWITCH_TIME_SEC
        val startAngle = -OrbitMath.PI_F * 0.5f
        player.angle = startAngle
        player.prevAngle = startAngle
        player.shield = 0f
        player.magnet = 0f
        player.slow = 0f
        player.overdrive = 0f
        player.overdriveCharge = 0f
        player.invuln = 0f

        starItem.active = false
        starItem.pulled = false
        powerItem.active = false

        for (i in obstacles.indices) obstacles[i].active = false
        for (i in beams.indices) beams[i].active = false
        for (i in particles.indices) particles[i].active = false
        for (i in floats.indices) floats[i].active = false
        for (i in trail.indices) trail[i].valid = false
        trailHead = 0
    }

    fun allocObstacle(): Obstacle? {
        for (i in obstacles.indices) {
            if (!obstacles[i].active) return obstacles[i]
        }
        return null
    }

    fun allocBeam(): SweeperBeam? {
        for (i in beams.indices) {
            if (!beams[i].active) return beams[i]
        }
        return null
    }

    fun spawnBurst(
        x: Float,
        y: Float,
        colorArgb: Int,
        count: Int,
        speed: Float,
        reducedMotion: Boolean,
        rng: Random = Random
    ) {
        if (reducedMotion || count <= 0) return
        var spawned = 0
        for (i in particles.indices) {
            if (spawned >= count) break
            val p = particles[i]
            if (!p.active) {
                val ang = (OrbitMath.TAU_F * spawned) / count + rng.nextFloat() * 0.45f
                val sp = speed * (0.45f + rng.nextFloat() * 0.75f)
                p.active = true
                p.x = x
                p.y = y
                p.vx = cos(ang) * sp
                p.vy = sin(ang) * sp
                p.r = 2f + rng.nextFloat() * 2.4f
                val maxLife = 0.34f + rng.nextFloat() * 0.24f
                p.life = maxLife
                p.maxLife = maxLife
                p.colorArgb = colorArgb
                spawned++
            }
        }
    }

    fun spawnFloatText(
        x: Float,
        y: Float,
        text: String,
        colorArgb: Int = OrbitConfig.COL_GOLD,
        scale: Float = 1f
    ) {
        for (i in floats.indices) {
            val f = floats[i]
            if (!f.active) {
                f.active = true
                f.x = x
                f.y = y
                f.vy = -38f
                f.text = text
                f.colorArgb = colorArgb
                f.scale = scale
                f.life = 0.92f
                f.maxLife = 0.92f
                return
            }
        }
    }

    fun triggerWave(x: Float, y: Float, maxR: Float, colorArgb: Int, reducedMotion: Boolean) {
        if (reducedMotion) return
        wave.active = true
        wave.x = x
        wave.y = y
        wave.r = 14f
        wave.maxR = maxR
        wave.life = 0.48f
        wave.maxLife = 0.48f
        wave.colorArgb = colorArgb
    }

    fun pushTrailPoint(x: Float, y: Float) {
        trailHead = (trailHead + 1) % OrbitConfig.TRAIL_LEN
        val pt = trail[trailHead]
        pt.x = x
        pt.y = y
        pt.valid = true
    }
}

package com.aponanii.orbit.engine

/**
 * Constantes physiques, règles et pools mémoire d'ORBIT.
 * Calibrées sur la version web d'origine pour un ressenti identique en 60/120 FPS natif.
 */
object OrbitConfig {
    const val LOGIC_SIZE = 460f
    const val CORE_RADIUS = 26f
    val ORBIT_RADII = floatArrayOf(82f, 136f, 190f) // 0: interne, 1: médiane, 2: externe
    const val SPAWN_RADIUS = 325f

    const val PLAYER_RADIUS = 12f
    const val METEOR_RADIUS_MIN = 10.5f
    const val METEOR_RADIUS_MAX = 15f
    const val SHARD_RADIUS = 8.5f
    const val STAR_RADIUS = 11.5f
    const val POWER_RADIUS = 13f

    const val HITBOX_SCALE = 0.84f
    const val NEAR_MISS_MULT = 2.08f
    const val SWITCH_TIME_SEC = 0.13f

    const val BASE_OMEGA = 2.15f
    const val METEOR_VR_BASE = 94f

    const val TOTAL_LEVELS = 100
    const val TOTAL_CHAPTERS = 10

    const val SHIELD_DUR_SEC = 8.0f
    const val MAGNET_DUR_SEC = 7.5f
    const val SLOW_DUR_SEC = 6.0f
    const val MAGNET_RANGE = 250f
    const val POWER_COOLDOWN_SEC = 9.5f

    const val OVERDRIVE_DUR_SEC = 2.8f
    const val OVERDRIVE_STAR_GAIN = 14f
    const val OVERDRIVE_NEARMISS_GAIN = 24f
    const val OVERDRIVE_SMASH_PTS = 30

    const val EMP_BASE_PTS = 25
    const val EMP_PER_ENTITY_PTS = 15
    const val STAR_POINTS = 10
    const val NEARMISS_POINTS = 22
    const val MAX_COMBO = 8
    const val MISS_LIMIT = 3

    // Boucle de simulation à pas fixe 60 Hz
    const val FIXED_STEP_SEC = 1f / 60f
    const val MAX_DELTA_SEC = 0.1f
    const val MAX_TICKS_PER_FRAME = 4

    // Tailles des pools pré-alloués (zéro GC en partie)
    const val POOL_OBSTACLES = 46
    const val POOL_BEAMS = 6
    const val POOL_PARTICLES = 96
    const val POOL_FLOATS = 28
    const val POOL_SHOOTING = 4
    const val TRAIL_LEN = 12
    const val BG_STARS = 48

    // Couleurs ARGB de référence
    const val COL_CORE = 0xFFFFFFFF.toInt()
    const val COL_CYAN = 0xFF00F0FF.toInt()
    const val COL_PINK = 0xFFFF2A85.toInt()
    const val COL_GOLD = 0xFFFFE600.toInt()
    const val COL_MINT = 0xFF4DFFB8.toInt()
    const val COL_VIOLET = 0xFFB86BFF.toInt()
    const val COL_ICE = 0xFF66B3FF.toInt()
    const val COL_EMP = 0xFFFF9A2E.toInt()
    const val COL_SPLIT = 0xFFFF7B29.toInt()
    const val COL_MAG = 0xFFC56BFF.toInt()
    const val COL_BEAM = 0xFFFF3B7A.toInt()
}

enum class GameState {
    MENU,
    PLAYING,
    PAUSED,
    GAMEOVER,
    VICTORY
}

enum class PlayMode {
    CAMPAIGN,
    ENDLESS,
    DAILY
}

enum class ObstacleKind {
    NORMAL,
    HOLD,
    SPLITTER,
    SHARD,
    MAGNETIC
}

enum class PowerType(val colorArgb: Int) {
    SHIELD(OrbitConfig.COL_MINT),
    MAGNET(OrbitConfig.COL_VIOLET),
    SLOW(OrbitConfig.COL_ICE),
    EMP(OrbitConfig.COL_EMP)
}

enum class ControlMode(val labelFr: String) {
    HYBRID("Mixte (Tap + Swipe)"),
    SWIPE_ONLY("Swipe ↑↓ uniquement"),
    TAP_ZONES("Zones Haut / Bas")
}

enum class SwipeSensitivity(val labelFr: String, val thresholdDp: Float) {
    LOW("Doux", 40f),
    NORMAL("Normal", 24f),
    HIGH("Vif", 14f)
}

enum class QualityPreset(
    val labelFr: String,
    val starCount: Int,
    val particlesMult: Float,
    val nebulaEnabled: Boolean
) {
    LOW("Basse", 220, 0.55f, false),
    MEDIUM("Moyenne", 460, 0.85f, true),
    HIGH("Haute", 720, 1.0f, true)
}

enum class RenderMode(val labelFr: String) {
    MODE_3D("3D"),
    MODE_2D("2D")
}

package com.aponanii.orbit.engine

/**
 * Constantes physiques et règles globales d'ORBIT.
 * Complétées au fil des phases 2 et 3.
 */
object OrbitConfig {
    const val LOGIC_SIZE = 460f
    const val CORE_RADIUS = 26f
    val ORBIT_RADII = floatArrayOf(82f, 136f, 190f)
    const val FIXED_STEP_SEC = 1f / 60f
    const val MAX_DELTA_SEC = 0.1f
    const val TOTAL_LEVELS = 100
    const val TOTAL_CHAPTERS = 10
}

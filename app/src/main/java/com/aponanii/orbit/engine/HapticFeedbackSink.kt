package com.aponanii.orbit.engine

/**
 * Interface découplée du SDK Android pour les retours haptiques (testable sur JVM).
 */
interface HapticFeedbackSink {
    fun onOrbitShift()
    fun onStarCollect()
    fun onNearMiss()
    fun onEmp()
    fun onOverdrive()
    fun onShieldBreak()
    fun onBossHit()
    fun onGameOver()

    object NoOp : HapticFeedbackSink {
        override fun onOrbitShift() = Unit
        override fun onStarCollect() = Unit
        override fun onNearMiss() = Unit
        override fun onEmp() = Unit
        override fun onOverdrive() = Unit
        override fun onShieldBreak() = Unit
        override fun onBossHit() = Unit
        override fun onGameOver() = Unit
    }
}

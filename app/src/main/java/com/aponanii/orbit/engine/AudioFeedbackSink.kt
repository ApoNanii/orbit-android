package com.aponanii.orbit.engine

/**
 * Interface audio découplée du SDK Android pour la synthèse procédurale (implémentée en Phase 4).
 */
interface AudioFeedbackSink {
    fun setMusicState(chapterNum: Int, isBoss: Boolean)
    fun setCombo(combo: Int)
    fun setBossPhase(phase: Int)
    fun startMusic()
    fun stopMusic()

    fun playSwitch(dir: Int)
    fun playStar(combo: Int)
    fun playNearMiss()
    fun playPower()
    fun playEmp()
    fun playOverdrive()
    fun playOverdriveSmash()
    fun playWarn()
    fun playSplit()
    fun playBeamCharge()
    fun playBeamFire()
    fun playLevelUp()
    fun playBossSpawn()
    fun playBossHit()
    fun playBossDefeat()
    fun playShatter()
    fun playAchievement()
    fun playVictory()
    fun playGameOver()

    object NoOp : AudioFeedbackSink {
        override fun setMusicState(chapterNum: Int, isBoss: Boolean) = Unit
        override fun setCombo(combo: Int) = Unit
        override fun setBossPhase(phase: Int) = Unit
        override fun startMusic() = Unit
        override fun stopMusic() = Unit
        override fun playSwitch(dir: Int) = Unit
        override fun playStar(combo: Int) = Unit
        override fun playNearMiss() = Unit
        override fun playPower() = Unit
        override fun playEmp() = Unit
        override fun playOverdrive() = Unit
        override fun playOverdriveSmash() = Unit
        override fun playWarn() = Unit
        override fun playSplit() = Unit
        override fun playBeamCharge() = Unit
        override fun playBeamFire() = Unit
        override fun playLevelUp() = Unit
        override fun playBossSpawn() = Unit
        override fun playBossHit() = Unit
        override fun playBossDefeat() = Unit
        override fun playShatter() = Unit
        override fun playAchievement() = Unit
        override fun playVictory() = Unit
        override fun playGameOver() = Unit
    }
}

package com.aponanii.orbit.audio

import com.aponanii.orbit.engine.AudioFeedbackSink
import com.aponanii.orbit.engine.OrbitMath
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class WaveType {
    SINE,
    TRIANGLE,
    SAWTOOTH,
    SQUARE,
    NOISE
}

enum class FilterMode {
    NONE,
    LOWPASS,
    HIGHPASS,
    BANDPASS
}

/**
 * Synthétiseur DSP 100 % Kotlin pur (zéro allocation en rendu, testable sur JVM).
 * Reproduit fidèlement le séquenceur synthwave adaptatif 32 pas et les 18 SFX
 * de la version web d'ORBIT sans aucun fichier audio externe.
 */
class SynthDsp(val sampleRate: Int = 44100) : AudioFeedbackSink {

    private class Voice {
        var active = false
        var isMusic = false
        var wave = WaveType.SINE
        var filterMode = FilterMode.NONE

        var delaySamples = 0
        var elapsedSamples = 0
        var totalSamples = 1
        var attackSamples = 64

        var startFreq = 440f
        var endFreq = 440f
        var phase = 0f
        var volume = 0.1f

        var cutoffStart = 2000f
        var cutoffEnd = 2000f
        var lpState = 0f
        var hpState = 0f
        var prevIn = 0f
    }

    private val voices = Array(28) { Voice() }
    private val invSampleRate = 1f / sampleRate
    private val noiseTable = FloatArray(8192).apply {
        var seed = 0x12345678
        for (i in indices) {
            seed = seed * 1664525 + 1013904223
            this[i] = ((seed ushr 16) and 0xFFFF) / 32768f - 1f
        }
    }
    private var noiseCursor = 0

    @Volatile var muted: Boolean = false
    @Volatile var musicVolume: Float = 0.70f
    @Volatile var sfxVolume: Float = 0.85f

    // État du séquenceur synthwave adaptatif
    @Volatile var musicRunning: Boolean = false
        private set
    @Volatile var intensity: Int = 1
        private set
    @Volatile var combo: Int = 1
        private set
    @Volatile var isBoss: Boolean = false
        private set
    @Volatile var bossPhase: Int = 0
        private set

    private var stepIndex = 0
    private var samplesUntilNextStep = 0f

    fun setVolumes(music: Float, sfx: Float) {
        musicVolume = music.coerceIn(0f, 1f)
        sfxVolume = sfx.coerceIn(0f, 1f)
    }

    fun setMuteState(mute: Boolean) {
        muted = mute
        if (mute) stopMusic()
    }

    override fun setMusicState(chapterNum: Int, isBoss: Boolean) {
        intensity = chapterNum.coerceIn(1, 10)
        this.isBoss = isBoss
        if (!isBoss) bossPhase = 0
    }

    override fun setCombo(combo: Int) {
        this.combo = combo.coerceIn(1, 8)
    }

    override fun setBossPhase(phase: Int) {
        bossPhase = phase.coerceIn(0, 2)
        if (bossPhase > 0) isBoss = true
    }

    @Synchronized
    override fun startMusic() {
        if (muted || musicRunning) return
        musicRunning = true
        stepIndex = 0
        samplesUntilNextStep = 0f
    }

    @Synchronized
    override fun stopMusic() {
        musicRunning = false
    }

    fun currentBpm(): Float {
        val phaseBoost = if (bossPhase == 2) 10f else 0f
        return (if (isBoss) 132f else 114f) + (intensity - 1) * 2.1f + phaseBoost
    }

    /**
     * Remplit un bloc PCM 16-bit mono prêt pour AudioTrack.write().
     * Retourne true si au moins un échantillon non nul a été synthétisé.
     */
    @Synchronized
    fun renderBlock(out: ShortArray, count: Int): Boolean {
        if (muted) {
            for (i in 0 until count) out[i] = 0
            return false
        }

        val mGain = 0.42f * musicVolume
        val sGain = 0.90f * sfxVolume
        var anySound = false

        for (i in 0 until count) {
            // Avancement du séquenceur 16th-note
            if (musicRunning) {
                if (samplesUntilNextStep <= 0f) {
                    val bpm = currentBpm()
                    val stepDurSec = 60f / bpm / 4f
                    scheduleSequencerStep(stepIndex, stepDurSec)
                    stepIndex = (stepIndex + 1) % 32
                    samplesUntilNextStep += stepDurSec * sampleRate
                }
                samplesUntilNextStep -= 1f
            }

            var mix = 0f
            for (vIdx in voices.indices) {
                val v = voices[vIdx]
                if (!v.active) continue

                if (v.delaySamples > 0) {
                    v.delaySamples--
                    continue
                }

                val tNorm = v.elapsedSamples.toFloat() / v.totalSamples
                if (tNorm >= 1f) {
                    v.active = false
                    continue
                }

                // Fréquence instantanée (rampe exponentielle fluide)
                val freq = if (v.startFreq == v.endFreq) {
                    v.startFreq
                } else {
                    v.startFreq * exp(ln(max(20f, v.endFreq) / max(20f, v.startFreq)) * tNorm)
                }

                // Oscillateur
                var sample = when (v.wave) {
                    WaveType.SINE -> sin(v.phase * OrbitMath.TAU_F)
                    WaveType.TRIANGLE -> {
                        val p = v.phase
                        if (p < 0.25f) p * 4f
                        else if (p < 0.75f) 2f - p * 4f
                        else p * 4f - 4f
                    }
                    WaveType.SAWTOOTH -> 2f * v.phase - 1f
                    WaveType.SQUARE -> if (v.phase < 0.5f) 1f else -1f
                    WaveType.NOISE -> {
                        val n = noiseTable[noiseCursor]
                        noiseCursor = (noiseCursor + 1) and 8191
                        n
                    }
                }

                v.phase += freq * invSampleRate
                if (v.phase >= 1f) v.phase -= 1f

                // Filtre léger 1 pôle
                if (v.filterMode != FilterMode.NONE) {
                    val cut = v.cutoffStart + (v.cutoffEnd - v.cutoffStart) * tNorm
                    val alpha = (OrbitMath.TAU_F * cut * invSampleRate).coerceIn(0.005f, 0.92f)
                    when (v.filterMode) {
                        FilterMode.LOWPASS -> {
                            v.lpState += alpha * (sample - v.lpState)
                            sample = v.lpState
                        }
                        FilterMode.HIGHPASS -> {
                            val hp = (1f - alpha) * (v.hpState + sample - v.prevIn)
                            v.prevIn = sample
                            v.hpState = hp
                            sample = hp
                        }
                        FilterMode.BANDPASS -> {
                            v.lpState += alpha * (sample - v.lpState)
                            val hp = (1f - alpha * 0.5f) * (v.hpState + v.lpState - v.prevIn)
                            v.prevIn = v.lpState
                            v.hpState = hp
                            sample = hp
                        }
                        FilterMode.NONE -> Unit
                    }
                }

                // Enveloppe attaque courte + décroissance exponentielle propre
                val env = if (v.elapsedSamples < v.attackSamples) {
                    v.elapsedSamples.toFloat() / max(1, v.attackSamples)
                } else {
                    val decayT = (v.elapsedSamples - v.attackSamples).toFloat() / max(1, v.totalSamples - v.attackSamples)
                    exp(-5.2f * decayT)
                }

                val gain = if (v.isMusic) mGain else sGain
                mix += sample * v.volume * env * gain
                v.elapsedSamples++
            }

            if (abs(mix) > 1e-5f) anySound = true
            // Limitation douce anti-clipping
            val soft = mix / (1f + abs(mix) * 0.35f)
            val pcm = (soft.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
            out[i] = pcm
        }
        return anySound
    }

    private fun scheduleSequencerStep(step: Int, stepDur: Float) {
        val lvl = intensity
        val highEnergy = combo >= 4 || bossPhase == 2

        // 1. Kick sur chaque temps
        if (step % 4 == 0) {
            triggerVoice(
                isMusic = true, wave = WaveType.SINE,
                f1 = 135f, f2 = 38f, durSec = 0.14f,
                vol = if (isBoss) 0.44f else 0.34f,
                attackSec = 0.003f
            )
        }

        // 2. Basse synthwave pulsante
        if (step % 2 == 0 || ((lvl >= 7 || bossPhase == 2) && step % 2 == 1)) {
            val bar = (step / 4) % 8
            val seq = if (isBoss) BOSS_BASS else BASS_NOTES
            val baseFreq = seq[bar] * if (lvl >= 8 && step % 4 == 2) 2f else 1f
            triggerVoice(
                isMusic = true, wave = WaveType.SAWTOOTH,
                f1 = baseFreq, f2 = baseFreq, durSec = stepDur * 1.45f,
                vol = if (lvl >= 5) 0.25f else 0.20f,
                filter = FilterMode.LOWPASS,
                cut1 = if (isBoss) 560f else 400f + lvl * 26f,
                cut2 = 140f
            )
        }

        // 3. Pad spatial doux au début de chaque mesure
        if (step % 16 == 0) {
            val root = if (isBoss) 110f else if (step == 0) 110f else 130.81f
            triggerVoice(
                isMusic = true, wave = WaveType.TRIANGLE,
                f1 = root, f2 = root, durSec = stepDur * 14f,
                vol = 0.09f, attackSec = 0.16f,
                filter = FilterMode.LOWPASS, cut1 = 620f, cut2 = 520f
            )
        }

        // 4. Hi-hat dès chapitre 3 ou combo >= 3
        if ((lvl >= 3 || combo >= 3) && step % 2 == 1) {
            triggerVoice(
                isMusic = true, wave = WaveType.NOISE,
                f1 = 1000f, f2 = 1000f, durSec = 0.045f,
                vol = if (step % 4 == 3) 0.10f else 0.055f,
                attackSec = 0.001f,
                filter = FilterMode.HIGHPASS, cut1 = 6200f, cut2 = 6200f
            )
        }

        // 5. Snare synthétique dès chapitre 5 ou boss
        if ((lvl >= 5 || isBoss) && step % 8 == 4) {
            triggerVoice(
                isMusic = true, wave = WaveType.NOISE,
                f1 = 900f, f2 = 900f, durSec = 0.12f,
                vol = if (bossPhase == 2) 0.22f else 0.17f,
                attackSec = 0.002f,
                filter = FilterMode.BANDPASS, cut1 = 1800f, cut2 = 1400f
            )
        }

        // 6. Arpège mélodique dès chapitre 3
        if (lvl >= 3 && (step % 2 == 0 || lvl >= 6 || highEnergy)) {
            val note = ARP_NOTES[step % ARP_NOTES.size] * if (isBoss && step >= 16) 1.5f else 1f
            triggerVoice(
                isMusic = true,
                wave = if (isBoss) WaveType.SQUARE else WaveType.TRIANGLE,
                f1 = note, f2 = note, durSec = stepDur * 1.1f,
                vol = if (lvl >= 6) 0.12f else 0.085f
            )
        }

        // 7. Lead mélodique dynamique (Combo >= 4 ou Boss Phase 2)
        if (highEnergy && (step % 4 == 0 || step % 4 == 2)) {
            val lNote = LEAD_NOTES[(step / 2) % LEAD_NOTES.size]
            triggerVoice(
                isMusic = true, wave = WaveType.SAWTOOTH,
                f1 = lNote, f2 = lNote, durSec = stepDur * 1.8f,
                vol = if (bossPhase == 2) 0.11f else 0.085f,
                filter = FilterMode.LOWPASS, cut1 = 2200f, cut2 = 750f
            )
        }
    }

    @Synchronized
    private fun triggerVoice(
        isMusic: Boolean,
        wave: WaveType,
        f1: Float,
        f2: Float,
        durSec: Float,
        vol: Float,
        delaySec: Float = 0f,
        attackSec: Float = 0.005f,
        filter: FilterMode = FilterMode.NONE,
        cut1: Float = 2000f,
        cut2: Float = 2000f
    ) {
        if (muted) return
        // Trouve un slot libre, sinon recycle la voix la plus avancée (préférence aux voix musique)
        var target: Voice? = null
        for (i in voices.indices) {
            if (!voices[i].active) {
                target = voices[i]
                break
            }
        }
        if (target == null) {
            var bestScore = -1f
            for (i in voices.indices) {
                val v = voices[i]
                val progress = v.elapsedSamples.toFloat() / max(1, v.totalSamples) + if (v.isMusic) 0.5f else 0f
                if (progress > bestScore) {
                    bestScore = progress
                    target = v
                }
            }
        }
        val slot = target ?: return
        slot.active = true
        slot.isMusic = isMusic
        slot.wave = wave
        slot.filterMode = filter
        slot.delaySamples = (delaySec * sampleRate).toInt().coerceAtLeast(0)
        slot.elapsedSamples = 0
        slot.totalSamples = max(64, (durSec * sampleRate).toInt())
        slot.attackSamples = min(slot.totalSamples / 2, max(16, (attackSec * sampleRate).toInt()))
        slot.startFreq = max(20f, f1)
        slot.endFreq = max(20f, f2)
        slot.phase = 0f
        slot.volume = vol
        slot.cutoffStart = cut1
        slot.cutoffEnd = cut2
        slot.lpState = 0f
        slot.hpState = 0f
        slot.prevIn = 0f
    }

    private fun tone(wave: WaveType, f1: Float, f2: Float, dur: Float, vol: Float, delay: Float = 0f) {
        triggerVoice(isMusic = false, wave = wave, f1 = f1, f2 = f2, durSec = dur, vol = vol, delaySec = delay)
    }

    // ===== LES 18 EFFETS SONORES PROCÉDURAUX =====
    override fun playSwitch(dir: Int) {
        if (dir > 0) tone(WaveType.SINE, 330f, 560f, 0.075f, 0.14f)
        else tone(WaveType.SINE, 500f, 300f, 0.075f, 0.14f)
    }

    override fun playStar(combo: Int) {
        tone(WaveType.TRIANGLE, 520f + combo * 55f, 800f + combo * 72f, 0.13f, 0.17f)
    }

    override fun playNearMiss() {
        tone(WaveType.SINE, 740f, 1320f, 0.11f, 0.14f)
        tone(WaveType.TRIANGLE, 1080f, 1580f, 0.09f, 0.09f, 0.03f)
    }

    override fun playPower() {
        tone(WaveType.SINE, 440f, 660f, 0.12f, 0.15f)
        tone(WaveType.SINE, 660f, 990f, 0.18f, 0.14f, 0.07f)
    }

    override fun playEmp() {
        tone(WaveType.SAWTOOTH, 620f, 110f, 0.30f, 0.18f)
        tone(WaveType.SINE, 220f, 920f, 0.26f, 0.14f)
    }

    override fun playOverdrive() {
        tone(WaveType.SAWTOOTH, 180f, 720f, 0.25f, 0.16f)
        tone(WaveType.TRIANGLE, 523f, 1046f, 0.28f, 0.17f, 0.05f)
        tone(WaveType.SINE, 784f, 1568f, 0.32f, 0.13f, 0.12f)
    }

    override fun playOverdriveSmash() {
        tone(WaveType.TRIANGLE, 620f, 260f, 0.10f, 0.15f)
    }

    override fun playWarn() {
        tone(WaveType.SINE, 880f, 720f, 0.06f, 0.10f)
    }

    override fun playSplit() {
        tone(WaveType.SQUARE, 460f, 210f, 0.12f, 0.10f)
    }

    override fun playBeamCharge() {
        tone(WaveType.SINE, 240f, 680f, 0.35f, 0.11f)
    }

    override fun playBeamFire() {
        tone(WaveType.SAWTOOTH, 420f, 150f, 0.25f, 0.15f)
    }

    override fun playLevelUp() {
        tone(WaveType.TRIANGLE, 523f, 659f, 0.12f, 0.15f)
        tone(WaveType.TRIANGLE, 659f, 784f, 0.12f, 0.15f, 0.09f)
        tone(WaveType.TRIANGLE, 784f, 1046f, 0.24f, 0.17f, 0.18f)
    }

    override fun playBossSpawn() {
        tone(WaveType.SAWTOOTH, 140f, 75f, 0.40f, 0.19f)
        tone(WaveType.SAWTOOTH, 210f, 110f, 0.42f, 0.15f, 0.12f)
    }

    override fun playBossHit() {
        tone(WaveType.SQUARE, 320f, 140f, 0.16f, 0.17f)
        tone(WaveType.TRIANGLE, 640f, 960f, 0.14f, 0.14f, 0.04f)
    }

    override fun playBossDefeat() {
        tone(WaveType.SAWTOOTH, 320f, 65f, 0.45f, 0.18f)
        tone(WaveType.TRIANGLE, 523f, 784f, 0.16f, 0.16f, 0.12f)
        tone(WaveType.TRIANGLE, 784f, 1046f, 0.28f, 0.18f, 0.24f)
    }

    override fun playShatter() {
        tone(WaveType.SAWTOOTH, 400f, 110f, 0.22f, 0.17f)
    }

    override fun playAchievement() {
        tone(WaveType.SINE, 659f, 880f, 0.12f, 0.14f)
        tone(WaveType.SINE, 880f, 1318f, 0.20f, 0.14f, 0.09f)
    }

    override fun playVictory() {
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f, 1318.5f)
        for (idx in notes.indices) {
            val n = notes[idx]
            tone(WaveType.TRIANGLE, n, n * 1.02f, 0.24f, 0.17f, idx * 0.11f)
        }
    }

    override fun playGameOver() {
        tone(WaveType.SAWTOOTH, 240f, 52f, 0.46f, 0.19f)
        tone(WaveType.SINE, 160f, 44f, 0.48f, 0.15f, 0.08f)
    }

    companion object {
        private val BASS_NOTES = floatArrayOf(55.0f, 55.0f, 65.41f, 65.41f, 73.42f, 73.42f, 65.41f, 49.0f)
        private val ARP_NOTES = floatArrayOf(220f, 261.63f, 329.63f, 392.0f, 329.63f, 261.63f, 293.66f, 349.23f)
        private val BOSS_BASS = floatArrayOf(55.0f, 55.0f, 58.27f, 55.0f, 65.41f, 58.27f, 55.0f, 49.0f)
        private val LEAD_NOTES = floatArrayOf(440f, 523.25f, 659.25f, 783.99f, 659.25f, 587.33f, 523.25f, 493.88f)
    }
}

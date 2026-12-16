package com.aponanii.orbit.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import com.aponanii.orbit.engine.AudioFeedbackSink
import kotlin.math.max

/**
 * Moteur audio natif Android basse latence (AudioTrack PCM 44,1 kHz, PERFORMANCE_MODE_LOW_LATENCY).
 * Exécute SynthDsp sur un thread dédié à haute priorité et gère proprement pause/reprise/libération.
 */
class SynthAudioEngine(
    initialMuted: Boolean = false,
    initialMusicVol: Float = 0.70f,
    initialSfxVol: Float = 0.85f
) : AudioFeedbackSink {

    val dsp = SynthDsp(SAMPLE_RATE).apply {
        setVolumes(initialMusicVol, initialSfxVol)
        setMuteState(initialMuted)
    }

    @Volatile
    private var running = false

    @Volatile
    private var paused = false

    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    fun startEngine() {
        if (running) {
            paused = false
            return
        }
        running = true
        paused = false
        audioThread = Thread(::audioLoop, "OrbitSynthAudio").apply {
            isDaemon = true
            start()
        }
    }

    fun pauseEngine() {
        paused = true
        try {
            audioTrack?.pause()
            audioTrack?.flush()
        } catch (_: Throwable) {
        }
    }

    fun resumeEngine() {
        if (!running) {
            startEngine()
            return
        }
        paused = false
        try {
            audioTrack?.play()
        } catch (_: Throwable) {
        }
    }

    fun release() {
        running = false
        paused = true
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Throwable) {
        } finally {
            audioTrack = null
        }
        audioThread?.interrupt()
        audioThread = null
    }

    fun setVolumes(musicVol: Float, sfxVol: Float) = dsp.setVolumes(musicVol, sfxVol)

    fun setMuted(muted: Boolean) = dsp.setMuteState(muted)

    private fun audioLoop() {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        } catch (_: Throwable) {
        }

        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(BLOCK_SAMPLES * 2)

        val bufBytes = max(minBufBytes, BLOCK_SAMPLES * 4)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
        } catch (_: Throwable) {
            running = false
            return
        }

        audioTrack = track
        val pcmBuf = ShortArray(BLOCK_SAMPLES)

        try {
            track.play()
            while (running) {
                if (paused) {
                    Thread.sleep(20L)
                    continue
                }
                dsp.renderBlock(pcmBuf, BLOCK_SAMPLES)
                val written = track.write(pcmBuf, 0, BLOCK_SAMPLES, AudioTrack.WRITE_BLOCKING)
                if (written < 0) {
                    Thread.sleep(10L)
                }
            }
        } catch (_: InterruptedException) {
            // Arrêt propre
        } catch (_: Throwable) {
            // Protection contre erreur matérielle audio
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
            if (audioTrack === track) audioTrack = null
        }
    }

    // Délégation directe vers SynthDsp
    override fun setMusicState(chapterNum: Int, isBoss: Boolean) = dsp.setMusicState(chapterNum, isBoss)
    override fun setCombo(combo: Int) = dsp.setCombo(combo)
    override fun setBossPhase(phase: Int) = dsp.setBossPhase(phase)
    override fun startMusic() = dsp.startMusic()
    override fun stopMusic() = dsp.stopMusic()
    override fun playSwitch(dir: Int) = dsp.playSwitch(dir)
    override fun playStar(combo: Int) = dsp.playStar(combo)
    override fun playNearMiss() = dsp.playNearMiss()
    override fun playPower() = dsp.playPower()
    override fun playEmp() = dsp.playEmp()
    override fun playOverdrive() = dsp.playOverdrive()
    override fun playOverdriveSmash() = dsp.playOverdriveSmash()
    override fun playWarn() = dsp.playWarn()
    override fun playSplit() = dsp.playSplit()
    override fun playBeamCharge() = dsp.playBeamCharge()
    override fun playBeamFire() = dsp.playBeamFire()
    override fun playLevelUp() = dsp.playLevelUp()
    override fun playBossSpawn() = dsp.playBossSpawn()
    override fun playBossHit() = dsp.playBossHit()
    override fun playBossDefeat() = dsp.playBossDefeat()
    override fun playShatter() = dsp.playShatter()
    override fun playAchievement() = dsp.playAchievement()
    override fun playVictory() = dsp.playVictory()
    override fun playGameOver() = dsp.playGameOver()

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val BLOCK_SAMPLES = 512 // ~11,6 ms de latence tampon
    }
}

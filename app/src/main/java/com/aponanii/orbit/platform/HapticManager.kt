package com.aponanii.orbit.platform

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.aponanii.orbit.engine.HapticFeedbackSink

/**
 * Retours haptiques natifs Android (VibrationEffect API 26+ / VibratorManager API 31+).
 * Subtils et différenciés par événement, désactivables à tout moment dans les paramètres.
 */
class HapticManager(context: Context) : HapticFeedbackSink {

    @Volatile
    var enabled: Boolean = true

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Throwable) {
        null
    }

    private val hasAmplitude: Boolean = try {
        vibrator?.hasAmplitudeControl() == true
    } catch (_: Throwable) {
        false
    }

    // Effets pré-alloués pour éviter toute allocation en pleine partie
    private val fxOrbitShift = createOneShot(10L, 70)
    private val fxStar = createOneShot(12L, 95)
    private val fxBossHit = createOneShot(24L, 190)
    private val fxNearMiss = createWaveform(longArrayOf(0L, 12L, 24L, 14L), intArrayOf(0, 110, 0, 155))
    private val fxEmp = createWaveform(longArrayOf(0L, 24L, 20L, 40L), intArrayOf(0, 190, 0, 235))
    private val fxOverdrive = createWaveform(longArrayOf(0L, 18L, 18L, 34L), intArrayOf(0, 175, 0, 225))
    private val fxShieldBreak = createWaveform(longArrayOf(0L, 30L, 24L, 22L), intArrayOf(0, 210, 0, 130))
    private val fxGameOver = createWaveform(longArrayOf(0L, 45L, 32L, 68L), intArrayOf(0, 235, 0, 165))

    override fun onOrbitShift() = play(fxOrbitShift)
    override fun onStarCollect() = play(fxStar)
    override fun onNearMiss() = play(fxNearMiss)
    override fun onEmp() = play(fxEmp)
    override fun onOverdrive() = play(fxOverdrive)
    override fun onShieldBreak() = play(fxShieldBreak)
    override fun onBossHit() = play(fxBossHit)
    override fun onGameOver() = play(fxGameOver)

    private fun createOneShot(durationMs: Long, amplitude: Int): VibrationEffect {
        val amp = if (hasAmplitude) amplitude else VibrationEffect.DEFAULT_AMPLITUDE
        return VibrationEffect.createOneShot(durationMs, amp)
    }

    private fun createWaveform(timings: LongArray, amplitudes: IntArray): VibrationEffect {
        return if (hasAmplitude) {
            VibrationEffect.createWaveform(timings, amplitudes, -1)
        } else {
            VibrationEffect.createWaveform(timings, -1)
        }
    }

    private fun play(effect: VibrationEffect) {
        if (!enabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            v.vibrate(effect)
        } catch (_: Throwable) {
            // Certains appareils peuvent restreindre la vibration en mode économie d'énergie
        }
    }
}

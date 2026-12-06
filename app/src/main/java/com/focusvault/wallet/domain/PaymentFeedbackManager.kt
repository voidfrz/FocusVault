package com.focusvault.wallet.domain

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class PaymentFeedbackManager(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun playPaymentApprovedFeedback() {
        triggerDoublePulseHaptic()
        playRisingPaymentChime()
    }

    fun triggerDoublePulseHaptic() {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(longArrayOf(0L, 40L, 60L, 80L), -1)
        v.vibrate(effect)
    }

    fun triggerCouponRevealHaptic() {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(longArrayOf(0L, 30L, 45L, 45L, 45L, 90L), -1)
        v.vibrate(effect)
    }

    fun triggerWarningPulseHaptic() {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val effect = VibrationEffect.createOneShot(180L, VibrationEffect.DEFAULT_AMPLITUDE)
        v.vibrate(effect)
    }

    fun triggerLightTapHaptic() {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val effect = VibrationEffect.createOneShot(18L, 80)
        v.vibrate(effect)
    }

    fun playRisingPaymentChime() {
        scope.launch {
            try {
                val sampleRate = 44100
                val c6Freq = 1046.50
                val e6Freq = 1318.51
                val note1Samples = (sampleRate * 0.13).toInt()
                val gapSamples = (sampleRate * 0.025).toInt()
                val note2Samples = (sampleRate * 0.28).toInt()
                val totalSamples = note1Samples + gapSamples + note2Samples
                val pcm = ShortArray(totalSamples)

                fillBellTone(pcm, 0, note1Samples, sampleRate, c6Freq, 0.42, 7.5)
                fillBellTone(
                    pcm,
                    note1Samples + gapSamples,
                    note2Samples,
                    sampleRate,
                    e6Freq,
                    0.48,
                    5.5
                )

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                delay(550L)
                track.stop()
                track.release()
            } catch (_: Throwable) {
                // Ignore audio hardware failures on silent/restricted environments
            }
        }
    }

    private fun fillBellTone(
        buffer: ShortArray,
        offset: Int,
        length: Int,
        sampleRate: Int,
        frequencyHz: Double,
        amplitude: Double,
        decayRate: Double
    ) {
        val attackSamples = (sampleRate * 0.008).toInt().coerceAtLeast(1)
        for (i in 0 until length) {
            val t = i.toDouble() / sampleRate
            val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val decay = exp(-decayRate * t)
            val fundamental = sin(2.0 * PI * frequencyHz * t)
            val overtone = 0.22 * sin(2.0 * PI * (frequencyHz * 2.0) * t)
            val sample = (fundamental + overtone) * attack * decay * amplitude
            buffer[offset + i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
    }
}

package com.deaph.flipper.hal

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
import kotlinx.coroutines.launch
import kotlin.math.sin

class FlipperFeedback(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var hapticsEnabled: Boolean = true
    var soundEnabled: Boolean = true

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun clickNav() {
        if (hapticsEnabled) vibrateClick(18, 110)
        if (soundEnabled) playBeepAsync(1150, 14, 0.14f)
    }

    fun clickOk() {
        if (hapticsEnabled) vibrateClick(26, 175)
        if (soundEnabled) playBeepAsync(1480, 20, 0.18f)
    }

    fun clickBack() {
        if (hapticsEnabled) vibrateClick(20, 130)
        if (soundEnabled) playBeepAsync(820, 18, 0.14f)
    }

    fun success() {
        if (hapticsEnabled) vibrateClick(42, 220)
        if (soundEnabled) {
            scope.launch {
                playToneSync(1200, 35, 0.2f)
                playToneSync(1650, 45, 0.2f)
            }
        }
    }

    private fun vibrateClick(durationMs: Long, amplitude: Int) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        runCatching {
            val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && durationMs <= 22) {
                VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
            } else {
                VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255))
            }
            vib.vibrate(effect)
        }
    }

    private fun playBeepAsync(freqHz: Int, durationMs: Int, volume: Float) {
        scope.launch { playToneSync(freqHz, durationMs, volume) }
    }

    private fun playToneSync(freqHz: Int, durationMs: Int, volume: Float) {
        runCatching {
            val rate = 22050
            val count = (rate * durationMs) / 1000
            if (count <= 0) return
            val pcm = ShortArray(count)
            for (i in 0 until count) {
                val env = 1f - (i.toFloat() / count.toFloat())
                val angle = 2.0 * Math.PI * i * freqHz / rate
                val raw = if (sin(angle) >= 0.0) 1.0 else -1.0
                pcm[i] = (raw * env * volume * Short.MAX_VALUE).toInt().toShort()
            }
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
                        .setSampleRate(rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 10L)
            track.stop()
            track.release()
        }
    }
}

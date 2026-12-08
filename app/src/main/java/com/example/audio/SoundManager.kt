package com.example.audio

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
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Real-time synthesized sound effects aur haptic feedback manager.
 * Koi external audio asset ki zaroorat nahi — har sound clean PCM waveform se banta hai.
 */
class SoundManager(context: Context) {

  private val appContext = context.applicationContext
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  @Volatile var soundEnabled: Boolean = true
  @Volatile var hapticsEnabled: Boolean = true

  fun playDiceRoll() {
    vibrate(25L)
    if (!soundEnabled) return
    scope.launch {
      // Short wooden clicks simulating dice tumble
      val freqs = listOf(380.0, 460.0, 320.0, 520.0, 440.0)
      freqs.forEachIndexed { idx, f ->
        playTone(freqHz = f, durationMs = 32, amplitude = 0.30, decay = 18.0)
        if (idx < freqs.lastIndex) Thread.sleep(42)
      }
    }
  }

  fun playTokenHop() {
    vibrate(12L)
    if (!soundEnabled) return
    scope.launch {
      playTone(freqHz = 620.0, durationMs = 55, amplitude = 0.35, decay = 22.0)
    }
  }

  fun playSixRolled() {
    vibrate(40L)
    if (!soundEnabled) return
    scope.launch {
      playTone(freqHz = 523.25, durationMs = 70, amplitude = 0.35, decay = 12.0)
      Thread.sleep(60)
      playTone(freqHz = 783.99, durationMs = 110, amplitude = 0.40, decay = 10.0)
    }
  }

  fun playCapture() {
    vibrate(65L)
    if (!soundEnabled) return
    scope.launch {
      playSweep(startHz = 720.0, endHz = 210.0, durationMs = 180, amplitude = 0.45)
    }
  }

  fun playHomeReached() {
    vibrate(45L)
    if (!soundEnabled) return
    scope.launch {
      listOf(523.25, 659.25, 783.99, 1046.5).forEach { freq ->
        playTone(freqHz = freq, durationMs = 95, amplitude = 0.35, decay = 10.0)
        Thread.sleep(70)
      }
    }
  }

  fun playVictoryFanfare() {
    vibrate(90L)
    if (!soundEnabled) return
    scope.launch {
      listOf(523.25 to 90, 659.25 to 90, 783.99 to 90, 1046.5 to 240).forEach { (f, dur) ->
        playTone(freqHz = f, durationMs = dur, amplitude = 0.40, decay = 7.0)
        Thread.sleep(dur.toLong())
      }
    }
  }

  private fun vibrate(ms: Long) {
    if (!hapticsEnabled) return
    try {
      val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val mgr = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        mgr?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      }
      if (vibrator?.hasVibrator() == true) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
          @Suppress("DEPRECATION")
          vibrator.vibrate(ms)
        }
      }
    } catch (_: Throwable) {
      // Safe no-op on emulators or test runners without vibrator
    }
  }

  private fun playTone(freqHz: Double, durationMs: Int, amplitude: Double, decay: Double) {
    val sampleRate = 22050
    val count = (sampleRate * durationMs) / 1000
    if (count <= 0) return
    val samples = ShortArray(count)
    for (i in 0 until count) {
      val t = i.toDouble() / sampleRate
      val env = exp(-decay * t)
      val wave = sin(2.0 * PI * freqHz * t) * amplitude * env
      samples[i] = (wave * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
    writePcm(sampleRate, samples)
  }

  private fun playSweep(startHz: Double, endHz: Double, durationMs: Int, amplitude: Double) {
    val sampleRate = 22050
    val count = (sampleRate * durationMs) / 1000
    if (count <= 0) return
    val samples = ShortArray(count)
    var phase = 0.0
    for (i in 0 until count) {
      val frac = i.toDouble() / count
      val freq = startHz + (endHz - startHz) * frac
      phase += 2.0 * PI * freq / sampleRate
      val env = 1.0 - frac
      val wave = sin(phase) * amplitude * env
      samples[i] = (wave * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
    writePcm(sampleRate, samples)
  }

  private fun writePcm(sampleRate: Int, samples: ShortArray) {
    try {
      val byteSize = samples.size * 2
      val track = AudioTrack.Builder()
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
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
        .setBufferSizeInBytes(byteSize)
        .setTransferMode(AudioTrack.MODE_STATIC)
        .build()

      track.write(samples, 0, samples.size)
      track.play()
      Thread.sleep((samples.size * 1000L) / sampleRate + 20L)
      track.stop()
      track.release()
    } catch (_: Throwable) {
      // Ignore audio hardware errors on headless/test devices
    }
  }
}

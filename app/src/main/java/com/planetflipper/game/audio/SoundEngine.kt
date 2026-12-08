package com.planetflipper.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEngine(var enabled: Boolean = true) {
    private val executor = Executors.newFixedThreadPool(4)
    private val lastHitMs = AtomicLong(0L)
    private val sampleRate = 22050
    private val pentatonic = floatArrayOf(523.25f, 587.33f, 659.25f, 783.99f, 880.0f, 1046.5f)

    fun playFlip() {
        if (!enabled) return
        playTone(freqStart = 210f, freqEnd = 480f, durationMs = 65, gain = 0.25f)
    }

    fun playDash() {
        if (!enabled) return
        playTone(freqStart = 660f, freqEnd = 1220f, durationMs = 85, gain = 0.24f)
    }

    fun playBumper(combo: Int) {
        if (!enabled || !throttle(35L)) return
        val note = pentatonic[combo.coerceAtLeast(0) % pentatonic.size]
        playTone(freqStart = note, freqEnd = note * 1.15f, durationMs = 70, gain = 0.20f)
    }

    fun playHit(isWeak: Boolean) {
        if (!enabled || !throttle(45L)) return
        val base = if (isWeak) 340f else 190f
        playTone(freqStart = base, freqEnd = base * 0.55f, durationMs = 50, gain = 0.18f)
    }

    fun playPowerFlip(level: Int) {
        if (!enabled) return
        val base = 440f + level * 140f
        playTone(freqStart = base, freqEnd = base * 1.8f, durationMs = 190, gain = 0.32f)
    }

    fun playSkill() {
        if (!enabled) return
        playTone(freqStart = 523f, freqEnd = 1046f, durationMs = 200, gain = 0.32f)
    }

    fun playFever() {
        if (!enabled) return
        executor.execute {
            playSync(523.25f, 523.25f, 80, 0.26f)
            playSync(659.25f, 659.25f, 80, 0.26f)
            playSync(783.99f, 1046.5f, 170, 0.32f)
        }
    }

    fun playGachaPull(isFiveStar: Boolean) {
        if (!enabled) return
        executor.execute {
            playSync(440f, 660f, 85, 0.24f)
            playSync(660f, 880f, 85, 0.26f)
            if (isFiveStar) {
                playSync(880f, 1318.5f, 220, 0.34f)
            }
        }
    }

    private fun throttle(minGapMs: Long): Boolean {
        val now = System.currentTimeMillis()
        val prev = lastHitMs.get()
        if (now - prev < minGapMs) return false
        return lastHitMs.compareAndSet(prev, now)
    }

    private fun playTone(freqStart: Float, freqEnd: Float, durationMs: Int, gain: Float) {
        executor.execute {
            playSync(freqStart, freqEnd, durationMs, gain)
        }
    }

    private fun playSync(freqStart: Float, freqEnd: Float, durationMs: Int, gain: Float) {
        try {
            val count = (sampleRate * durationMs / 1000).coerceAtLeast(1)
            val samples = ShortArray(count)
            var phase = 0.0
            for (i in 0 until count) {
                val t = i.toFloat() / count.toFloat()
                val freq = freqStart + (freqEnd - freqStart) * t
                val env = exp(-4.5f * t)
                phase += 2.0 * PI * freq / sampleRate
                val s = (sin(phase) * env * gain * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                samples[i] = s.toShort()
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 10L)
            track.stop()
            track.release()
        } catch (_: Exception) {
        }
    }
}

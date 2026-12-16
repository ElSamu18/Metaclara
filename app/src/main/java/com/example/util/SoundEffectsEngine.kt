package com.example.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

interface MetaClaraSoundPlayer {
    fun setEnabled(enabled: Boolean)
    fun playIncome()
    fun playExpense()
    fun playScanSuccess()
    fun playGoalComplete()
    fun playTap()
}

object NoOpSoundPlayer : MetaClaraSoundPlayer {
    override fun setEnabled(enabled: Boolean) = Unit
    override fun playIncome() = Unit
    override fun playExpense() = Unit
    override fun playScanSuccess() = Unit
    override fun playGoalComplete() = Unit
    override fun playTap() = Unit
}

internal enum class WaveShape {
    SINE,
    TRIANGLE
}

internal data class ToneSegment(
    val startFreqHz: Double,
    val endFreqHz: Double = startFreqHz,
    val startOffsetMs: Int,
    val durationMs: Int,
    val gain: Double,
    val shape: WaveShape = WaveShape.SINE,
    val decayRate: Double = 9.5
)

/**
 * Motor de audio ligero 100% offline para Android mediante síntesis PCM en AudioTrack.
 * Genera tonos fintech suaves (sine y triangle) con caída exponencial rápida y envolvente anti-clic.
 */
class AndroidSoundEffectsEngine(
    initialEnabled: Boolean = true
) : MetaClaraSoundPlayer {

    @Volatile
    private var enabled: Boolean = initialEnabled

    private val audioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "MetaClaraAudio").apply { isDaemon = true }
    }

    override fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
    }

    override fun playIncome() {
        // Dos notas ascendentes cálidas y cristalinas: C5 -> E5 en ~180 ms
        playSegments(
            listOf(
                ToneSegment(
                    startFreqHz = 523.25,
                    startOffsetMs = 0,
                    durationMs = 95,
                    gain = 0.11,
                    shape = WaveShape.SINE,
                    decayRate = 11.0
                ),
                ToneSegment(
                    startFreqHz = 659.25,
                    startOffsetMs = 72,
                    durationMs = 115,
                    gain = 0.12,
                    shape = WaveShape.TRIANGLE,
                    decayRate = 10.0
                )
            )
        )
    }

    override fun playExpense() {
        // Toque suave y neutro de tono medio-bajo: G4 -> D4 en ~120 ms
        playSegments(
            listOf(
                ToneSegment(
                    startFreqHz = 392.00,
                    startOffsetMs = 0,
                    durationMs = 60,
                    gain = 0.09,
                    shape = WaveShape.SINE,
                    decayRate = 14.0
                ),
                ToneSegment(
                    startFreqHz = 293.66,
                    startOffsetMs = 46,
                    durationMs = 80,
                    gain = 0.10,
                    shape = WaveShape.SINE,
                    decayRate = 13.0
                )
            )
        )
    }

    override fun playScanSuccess() {
        // Destello digital rápido y nítido: A5 -> D6 en ~140 ms
        playSegments(
            listOf(
                ToneSegment(
                    startFreqHz = 880.00,
                    startOffsetMs = 0,
                    durationMs = 68,
                    gain = 0.10,
                    shape = WaveShape.SINE,
                    decayRate = 15.0
                ),
                ToneSegment(
                    startFreqHz = 1174.66,
                    startOffsetMs = 52,
                    durationMs = 92,
                    gain = 0.11,
                    shape = WaveShape.TRIANGLE,
                    decayRate = 12.0
                )
            )
        )
    }

    override fun playGoalComplete() {
        // Acorde breve celebratorio de tres notas ascendentes: C5 -> E5 -> G5 en ~350 ms
        playSegments(
            listOf(
                ToneSegment(
                    startFreqHz = 523.25,
                    startOffsetMs = 0,
                    durationMs = 130,
                    gain = 0.10,
                    shape = WaveShape.SINE,
                    decayRate = 8.5
                ),
                ToneSegment(
                    startFreqHz = 659.25,
                    startOffsetMs = 90,
                    durationMs = 145,
                    gain = 0.11,
                    shape = WaveShape.TRIANGLE,
                    decayRate = 8.0
                ),
                ToneSegment(
                    startFreqHz = 783.99,
                    startOffsetMs = 185,
                    durationMs = 175,
                    gain = 0.13,
                    shape = WaveShape.SINE,
                    decayRate = 7.0
                )
            )
        )
    }

    override fun playTap() {
        // Clic táctil ultra sutil (35 ms)
        playSegments(
            listOf(
                ToneSegment(
                    startFreqHz = 960.0,
                    endFreqHz = 620.0,
                    startOffsetMs = 0,
                    durationMs = 35,
                    gain = 0.08,
                    shape = WaveShape.SINE,
                    decayRate = 32.0
                )
            )
        )
    }

    private fun playSegments(segments: List<ToneSegment>) {
        if (!enabled) return
        runCatching {
            audioExecutor.execute {
                if (!enabled) return@execute
                runCatching {
                    val pcm = synthesizePcm16(segments)
                    if (pcm.isEmpty()) return@runCatching
                    playBufferOnAudioTrack(pcm)
                }
            }
        }
    }

    private fun playBufferOnAudioTrack(samples: ShortArray) {
        val byteCount = samples.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(byteCount)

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
                    .setSampleRate(SAMPLE_RATE_HZ)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf.coerceAtLeast(byteCount))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            val written = track.write(samples, 0, samples.size)
            if (written <= 0) return
            track.play()
            val durationMs = (samples.size * 1000L) / SAMPLE_RATE_HZ
            Thread.sleep(durationMs + 35L)
        } finally {
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
            }
            runCatching { track.release() }
        }
    }

    companion object {
        internal const val SAMPLE_RATE_HZ = 44_100

        internal fun synthesizePcm16(segments: List<ToneSegment>): ShortArray {
            if (segments.isEmpty()) return ShortArray(0)
            val totalMs = segments.maxOf { it.startOffsetMs + it.durationMs }.coerceAtLeast(1)
            val totalSamples = (totalMs * SAMPLE_RATE_HZ) / 1000
            if (totalSamples <= 0) return ShortArray(0)

            val mix = DoubleArray(totalSamples)
            val attackSamples = (0.004 * SAMPLE_RATE_HZ).roundToInt().coerceAtLeast(1)
            val releaseSamples = (0.010 * SAMPLE_RATE_HZ).roundToInt().coerceAtLeast(1)

            for (seg in segments) {
                val startSample = (seg.startOffsetMs * SAMPLE_RATE_HZ) / 1000
                val segSamples = (seg.durationMs * SAMPLE_RATE_HZ) / 1000
                if (segSamples <= 0 || startSample >= totalSamples) continue

                val safeGain = seg.gain.coerceIn(0.01, 0.25)
                var phase = 0.0
                val endSample = min(totalSamples, startSample + segSamples)

                for (i in startSample until endSample) {
                    val localIdx = i - startSample
                    val progress = localIdx.toDouble() / segSamples.toDouble()
                    val tSec = localIdx.toDouble() / SAMPLE_RATE_HZ.toDouble()

                    val freq = seg.startFreqHz + (seg.endFreqHz - seg.startFreqHz) * progress
                    phase += (2.0 * PI * freq) / SAMPLE_RATE_HZ.toDouble()

                    val rawWave = when (seg.shape) {
                        WaveShape.SINE -> sin(phase)
                        WaveShape.TRIANGLE -> {
                            // Softened triangle-sine blend for warm fintech tone without harsh edges
                            val tri = (2.0 / PI) * kotlin.math.asin(sin(phase))
                            0.45 * tri + 0.55 * sin(phase)
                        }
                    }

                    val attackEnv = if (localIdx < attackSamples) {
                        localIdx.toDouble() / attackSamples.toDouble()
                    } else {
                        1.0
                    }
                    val remaining = endSample - i
                    val releaseEnv = if (remaining < releaseSamples) {
                        remaining.toDouble() / releaseSamples.toDouble()
                    } else {
                        1.0
                    }
                    val expDecay = exp(-seg.decayRate * tSec)
                    mix[i] += rawWave * safeGain * attackEnv * releaseEnv * expDecay
                }
            }

            // Soft-clip safeguard so overlapping notes never clip or pop
            val maxAbs = mix.maxOfOrNull { abs(it) } ?: 0.0
            val scale = if (maxAbs > 0.85) 0.85 / maxAbs else 1.0

            return ShortArray(totalSamples) { idx ->
                val clamped = (mix[idx] * scale).coerceIn(-0.98, 0.98)
                (clamped * Short.MAX_VALUE).roundToInt().toShort()
            }
        }
    }
}

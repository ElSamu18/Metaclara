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
        // Dos tonos ascendentes limpios y cálidos: 523.25 Hz -> 659.25 Hz en 180 ms
        playSegments(
            listOf(
                ToneSegment(
                    startFreqHz = 523.25,
                    startOffsetMs = 0,
                    durationMs = 90,
                    gain = 0.25,
                    shape = WaveShape.SINE,
                    decayRate = 9.0
                ),
                ToneSegment(
                    startFreqHz = 659.25,
                    startOffsetMs = 68,
                    durationMs = 112,
                    gain = 0.26,
                    shape = WaveShape.TRIANGLE,
                    decayRate = 8.0
                )
            )
        )
    }

    override fun playExpense() {
        // Tono descendente suave: 392.00 Hz -> 293.66 Hz en 140 ms
        playSegments(
            listOf(
                ToneSegment(
                    startFreqHz = 392.00,
                    startOffsetMs = 0,
                    durationMs = 65,
                    gain = 0.25,
                    shape = WaveShape.SINE,
                    decayRate = 11.0
                ),
                ToneSegment(
                    startFreqHz = 293.66,
                    startOffsetMs = 50,
                    durationMs = 90,
                    gain = 0.25,
                    shape = WaveShape.TRIANGLE,
                    decayRate = 10.0
                )
            )
        )
    }

    override fun playScanSuccess() {
        // Destello digital rápido y nítido: 880 Hz -> 1174.66 Hz en 150 ms
        playSegments(
            listOf(
                ToneSegment(
                    startFreqHz = 880.00,
                    startOffsetMs = 0,
                    durationMs = 70,
                    gain = 0.24,
                    shape = WaveShape.SINE,
                    decayRate = 11.5
                ),
                ToneSegment(
                    startFreqHz = 1174.66,
                    startOffsetMs = 55,
                    durationMs = 95,
                    gain = 0.25,
                    shape = WaveShape.TRIANGLE,
                    decayRate = 9.5
                )
            )
        )
    }

    override fun playGoalComplete() {
        // Acorde ascendente celebratorio de 3 notas: 523.25 -> 659.25 -> 783.99 Hz en 340 ms
        playSegments(
            listOf(
                ToneSegment(
                    startFreqHz = 523.25,
                    startOffsetMs = 0,
                    durationMs = 120,
                    gain = 0.24,
                    shape = WaveShape.SINE,
                    decayRate = 8.0
                ),
                ToneSegment(
                    startFreqHz = 659.25,
                    startOffsetMs = 85,
                    durationMs = 130,
                    gain = 0.25,
                    shape = WaveShape.TRIANGLE,
                    decayRate = 7.5
                ),
                ToneSegment(
                    startFreqHz = 783.99,
                    startOffsetMs = 175,
                    durationMs = 165,
                    gain = 0.28,
                    shape = WaveShape.SINE,
                    decayRate = 6.5
                )
            )
        )
    }

    override fun playTap() {
        // Clic táctil breve (600 Hz, 45 ms)
        playSegments(
            listOf(
                ToneSegment(
                    startFreqHz = 600.0,
                    endFreqHz = 480.0,
                    startOffsetMs = 0,
                    durationMs = 45,
                    gain = 0.22,
                    shape = WaveShape.TRIANGLE,
                    decayRate = 20.0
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
        val rawMinBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(SAMPLE_RATE_HZ / 10)
        val tailPaddingSamples = SAMPLE_RATE_HZ / 40 // 25 ms silence tail
        val minSamples = (rawMinBuf / 2).coerceAtLeast(samples.size + tailPaddingSamples)
        val staticPadded = ShortArray(maxOf(samples.size + tailPaddingSamples, minSamples))
        samples.copyInto(staticPadded)
        val staticByteCount = staticPadded.size * 2

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE_HZ)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val staticTrack = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(staticByteCount)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull()

        if (staticTrack != null && staticTrack.state == AudioTrack.STATE_INITIALIZED) {
            try {
                runCatching { staticTrack.setVolume(AudioTrack.getMaxVolume()) }
                val written = staticTrack.write(staticPadded, 0, staticPadded.size)
                if (written > 0) {
                    staticTrack.play()
                    val audibleDurationMs = ((samples.size + tailPaddingSamples) * 1000L) / SAMPLE_RATE_HZ
                    Thread.sleep(audibleDurationMs + 110L)
                    return
                }
            } finally {
                runCatching {
                    if (staticTrack.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        staticTrack.stop()
                    }
                }
                runCatching { staticTrack.release() }
            }
        } else {
            runCatching { staticTrack?.release() }
        }

        // Fallback to MODE_STREAM if MODE_STATIC fails to initialize on a device HAL
        val streamPadded = ShortArray(samples.size + tailPaddingSamples)
        samples.copyInto(streamPadded)
        val streamTrack = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(rawMinBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        try {
            if (streamTrack.state != AudioTrack.STATE_INITIALIZED) return
            runCatching { streamTrack.setVolume(AudioTrack.getMaxVolume()) }
            streamTrack.play()
            streamTrack.write(streamPadded, 0, streamPadded.size)
            val durationMs = (streamPadded.size * 1000L) / SAMPLE_RATE_HZ
            Thread.sleep(durationMs + 110L)
        } finally {
            runCatching {
                if (streamTrack.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    streamTrack.stop()
                }
            }
            runCatching { streamTrack.release() }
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

                val safeGain = seg.gain.coerceIn(0.01, 0.35)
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

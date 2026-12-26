package org.ea2oy.omnishack.modes.voicekeyer

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

data class VoiceDspOptions(
    val autoTrimSilence: Boolean = true,
    val silenceThresholdDb: Float = -34f,
    val bandpass300To2700Hz: Boolean = true,
    val compressAndNormalize: Boolean = true,
    val targetRmsDb: Float = -14f,
    val peakLimiterCeilingLinear: Float = 0.89125f // -1.0 dBFS strict anti-splatter ceiling
)

/**
 * Pure Kotlin 48 kHz mono Voice Keyer DSP & WAV codec (HARDWARE-AND-AUDIO-SPEC §3):
 * - Auto-Trim leading/trailing silence with 15 ms cosine fade-in/fade-out
 * - Communications Bandpass Filter: 2nd-order Butterworth HPF (300 Hz) + LPF (2700 Hz)
 * - Soft-knee voice compressor + RMS normalization + strict -1 dBFS peak limiter
 * - Standard RIFF/WAVE 16-bit PCM reader/writer at 48,000 Hz mono.
 */
object VoiceKeyerAudioProcessor {

    const val SAMPLE_RATE_HZ = 48_000

    fun processRecording(
        rawSamples: FloatArray,
        sampleRateHz: Int = SAMPLE_RATE_HZ,
        options: VoiceDspOptions = VoiceDspOptions()
    ): FloatArray {
        if (rawSamples.isEmpty()) return rawSamples
        var buf = rawSamples.copyOf()

        if (options.autoTrimSilence) {
            buf = autoTrim(buf, sampleRateHz, options.silenceThresholdDb)
        }
        if (buf.isEmpty()) return buf

        if (options.bandpass300To2700Hz) {
            // Cascaded 2x HPF @ 300 Hz + 2x LPF @ 2700 Hz (4th-order communications rolloff)
            val hpf = BiquadFilter.highPass(sampleRateHz, 300.0, 0.7071)
            val lpf = BiquadFilter.lowPass(sampleRateHz, 2700.0, 0.7071)
            buf = hpf.process(buf)
            buf = hpf.resetAndProcess(buf)
            buf = lpf.process(buf)
            buf = lpf.resetAndProcess(buf)
        }

        if (options.compressAndNormalize) {
            buf = normalizeAndCompress(buf, options.targetRmsDb, options.peakLimiterCeilingLinear)
        } else {
            // Always apply peak limiter to guarantee zero transmitter overdrive
            for (i in buf.indices) {
                buf[i] = buf[i].coerceIn(-options.peakLimiterCeilingLinear, options.peakLimiterCeilingLinear)
            }
        }

        applyEdgeFades(buf, fadeSamples = (sampleRateHz * 0.015).toInt())
        return buf
    }

    fun autoTrim(samples: FloatArray, sampleRateHz: Int, thresholdDb: Float = -34f): FloatArray {
        if (samples.isEmpty()) return samples
        val thresh = 10.0.pow(thresholdDb / 20.0).toFloat()
        val pad = (sampleRateHz * 0.03).toInt() // 30 ms breath margin

        var first = -1
        for (i in samples.indices) {
            if (abs(samples[i]) >= thresh) {
                first = i
                break
            }
        }
        if (first < 0) return FloatArray(0)

        var last = first
        for (i in samples.lastIndex downTo first) {
            if (abs(samples[i]) >= thresh) {
                last = i
                break
            }
        }
        val start = (first - pad).coerceAtLeast(0)
        val end = (last + pad).coerceAtMost(samples.lastIndex)
        return samples.copyOfRange(start, end + 1)
    }

    fun normalizeAndCompress(
        samples: FloatArray,
        targetRmsDb: Float = -14f,
        limiterCeiling: Float = 0.89125f
    ): FloatArray {
        if (samples.isEmpty()) return samples
        var sumSq = 0.0
        for (s in samples) sumSq += s.toDouble() * s.toDouble()
        val rms = sqrt(sumSq / samples.size).toFloat()
        if (rms < 1e-6f) return samples

        val targetLinear = 10.0.pow(targetRmsDb / 20.0).toFloat()
        val makeupGain = (targetLinear / rms).coerceIn(0.25f, 12.0f)

        val out = FloatArray(samples.size)
        for (i in samples.indices) {
            val driven = samples[i] * makeupGain
            // Soft tanh saturation acts as gentle speech compressor keeping average talk power high
            val compressed = (limiterCeiling * tanh(driven.toDouble() / limiterCeiling)).toFloat()
            out[i] = compressed.coerceIn(-limiterCeiling, limiterCeiling)
        }
        return out
    }

    private fun applyEdgeFades(samples: FloatArray, fadeSamples: Int) {
        val n = minOf(fadeSamples, samples.size / 2)
        if (n <= 1) return
        for (i in 0 until n) {
            val gain = (0.5 * (1.0 - cos(PI * i / n))).toFloat()
            samples[i] *= gain
            samples[samples.lastIndex - i] *= gain
        }
    }

    fun writeWavMono16(file: File, samples: FloatArray, sampleRateHz: Int = SAMPLE_RATE_HZ) {
        file.parentFile?.mkdirs()
        val dataBytes = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM fmt chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(sampleRateHz)
            putInt(sampleRateHz * 2) // byte rate
            putShort(2) // block align
            putShort(16) // bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }.array()

        val pcm = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) {
            val clamped = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
            pcm.putShort(clamped)
        }
        RandomAccessFile(file, "rw").use { raf ->
            raf.setLength(0)
            raf.write(header)
            raf.write(pcm.array())
        }
    }

    fun readWavMono16(file: File): Pair<Int, FloatArray> {
        val bytes = file.readBytes()
        require(bytes.size >= 44) { "Archivo WAV demasiado corto" }
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val sampleRate = bb.getInt(24)
        val bitsPerSample = bb.getShort(34).toInt()
        require(bitsPerSample == 16) { "Solo WAV PCM 16-bit soportado ($bitsPerSample)" }

        // Locate 'data' chunk
        var offset = 12
        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = bb.getInt(offset + 4)
            if (chunkId == "data") {
                val start = offset + 8
                val count = minOf(chunkSize, bytes.size - start) / 2
                val out = FloatArray(count)
                for (i in 0 until count) {
                    val sample = bb.getShort(start + i * 2)
                    out[i] = sample / 32768f
                }
                return sampleRate to out
            }
            offset += 8 + chunkSize
        }
        return sampleRate to FloatArray(0)
    }

    fun computeRmsDb(samples: FloatArray): Float {
        if (samples.isEmpty()) return -120f
        var sumSq = 0.0
        for (s in samples) sumSq += s.toDouble() * s.toDouble()
        val rms = sqrt(sumSq / samples.size)
        return if (rms < 1e-6) -120f else (20.0 * kotlin.math.log10(rms)).toFloat()
    }

    private class BiquadFilter(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double
    ) {
        private var x1 = 0.0
        private var x2 = 0.0
        private var y1 = 0.0
        private var y2 = 0.0

        fun process(input: FloatArray): FloatArray {
            val out = FloatArray(input.size)
            for (i in input.indices) {
                val x0 = input[i].toDouble()
                val y0 = b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
                x2 = x1
                x1 = x0
                y2 = y1
                y1 = y0
                out[i] = y0.toFloat()
            }
            return out
        }

        fun resetAndProcess(input: FloatArray): FloatArray {
            x1 = 0.0; x2 = 0.0; y1 = 0.0; y2 = 0.0
            return process(input)
        }

        companion object {
            fun highPass(fs: Int, fc: Double, q: Double): BiquadFilter {
                val w0 = 2.0 * PI * fc / fs
                val alpha = sin(w0) / (2.0 * q)
                val cosW0 = cos(w0)
                val a0 = 1.0 + alpha
                return BiquadFilter(
                    b0 = ((1.0 + cosW0) / 2.0) / a0,
                    b1 = -(1.0 + cosW0) / a0,
                    b2 = ((1.0 + cosW0) / 2.0) / a0,
                    a1 = (-2.0 * cosW0) / a0,
                    a2 = (1.0 - alpha) / a0
                )
            }

            fun lowPass(fs: Int, fc: Double, q: Double): BiquadFilter {
                val w0 = 2.0 * PI * fc / fs
                val alpha = sin(w0) / (2.0 * q)
                val cosW0 = cos(w0)
                val a0 = 1.0 + alpha
                return BiquadFilter(
                    b0 = ((1.0 - cosW0) / 2.0) / a0,
                    b1 = (1.0 - cosW0) / a0,
                    b2 = ((1.0 - cosW0) / 2.0) / a0,
                    a1 = (-2.0 * cosW0) / a0,
                    a2 = (1.0 - alpha) / a0
                )
            }
        }
    }
}

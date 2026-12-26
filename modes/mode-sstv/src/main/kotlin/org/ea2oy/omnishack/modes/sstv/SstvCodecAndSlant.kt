package org.ea2oy.omnishack.modes.sstv

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class SstvColorSpace { RGB, YCRCB }

enum class SstvMode(
    val displayName: String,
    val visCode7Bit: Int,
    val widthPx: Int,
    val heightPx: Int,
    val scanLineMs: Double,
    val syncPulseMs: Double,
    val colorSpace: SstvColorSpace,
    val approxDurationSec: Int
) {
    ROBOT_36("Robot 36", 8, 320, 240, 150.0, 9.0, SstvColorSpace.YCRCB, 36),
    ROBOT_72("Robot 72", 12, 320, 240, 300.0, 9.0, SstvColorSpace.YCRCB, 72),
    MARTIN_M1("Martin M1", 44, 320, 256, 446.446, 4.862, SstvColorSpace.RGB, 114),
    MARTIN_M2("Martin M2", 40, 320, 256, 226.798, 4.862, SstvColorSpace.RGB, 58),
    SCOTTIE_S1("Scottie S1", 60, 320, 256, 428.22, 9.0, SstvColorSpace.RGB, 110),
    SCOTTIE_S2("Scottie S2", 56, 320, 256, 277.69, 9.0, SstvColorSpace.RGB, 71),
    SCOTTIE_DX("Scottie DX", 76, 320, 256, 1050.3, 9.0, SstvColorSpace.RGB, 269),
    PD50("PD50", 93, 320, 256, 386.08, 20.0, SstvColorSpace.YCRCB, 50),
    PD90("PD90", 99, 320, 256, 703.04, 20.0, SstvColorSpace.YCRCB, 90),
    PD120("PD120 (ISS!)", 95, 640, 496, 508.48, 20.0, SstvColorSpace.YCRCB, 126),
    PD180("PD180", 96, 640, 496, 754.24, 20.0, SstvColorSpace.YCRCB, 187),
    PD240("PD240", 97, 640, 496, 1000.0, 20.0, SstvColorSpace.YCRCB, 248),
    WRAASE_SC2_180("Wraase SC2-180", 55, 320, 256, 711.0, 5.5225, SstvColorSpace.RGB, 182);

    companion object {
        fun fromVisCode(code7Bit: Int): SstvMode? = entries.firstOrNull { it.visCode7Bit == (code7Bit and 0x7F) }
    }
}

data class SstvPresetFrequency(val label: String, val freqHz: Long, val defaultMode: SstvMode, val modulation: String)

/**
 * Clean-room SSTV VIS Header Codec, FM Luminance Line Modulator/Demodulator,
 * Slant Deskew Engine & HAMDRM BSR Tracker (MODES-SPEC-AND-DOD.md Bloque 4).
 */
object SstvCodec {
    const val SAMPLE_RATE_HZ = 12_000
    const val FREQ_SYNC_HZ = 1200.0
    const val FREQ_BLACK_HZ = 1500.0
    const val FREQ_WHITE_HZ = 2300.0
    const val FREQ_VIS_LEADER_HZ = 1900.0
    const val FREQ_VIS_BIT_1_HZ = 1100.0
    const val FREQ_VIS_BIT_0_HZ = 1300.0

    val PRESET_FREQUENCIES: List<SstvPresetFrequency> = listOf(
        SstvPresetFrequency("ISS 145.800 (PD120)", 145_800_000L, SstvMode.PD120, "FM"),
        SstvPresetFrequency("20m 14.230 USB", 14_230_000L, SstvMode.MARTIN_M1, "USB"),
        SstvPresetFrequency("40m 7.171 LSB", 7_171_000L, SstvMode.SCOTTIE_S1, "LSB"),
        SstvPresetFrequency("15m 21.340 USB", 21_340_000L, SstvMode.MARTIN_M1, "USB"),
        SstvPresetFrequency("10m 28.680 USB", 28_680_000L, SstvMode.ROBOT_36, "USB"),
        SstvPresetFrequency("QO-100 NB SSTV", 739_625_000L, SstvMode.PD120, "USB")
    )

    /** Encodes official 8-bit VIS header with even parity (300ms 1900 -> 10ms 1200 -> 300ms 1900 -> 30ms 1200 -> 8x30ms bits -> 30ms 1200). */
    fun encodeVisHeader12k(mode: SstvMode, amplitude: Float = 0.65f): FloatArray {
        val code7 = mode.visCode7Bit and 0x7F
        val evenParityBit = Integer.bitCount(code7) and 1
        val full8 = code7 or (evenParityBit shl 7)

        val segs = mutableListOf<Pair<Double, Double>>()
        segs.add(FREQ_VIS_LEADER_HZ to 300.0)
        segs.add(FREQ_SYNC_HZ to 10.0)
        segs.add(FREQ_VIS_LEADER_HZ to 300.0)
        segs.add(FREQ_SYNC_HZ to 30.0) // Start bit
        for (bit in 0 until 8) {
            val isOne = ((full8 ushr bit) and 1) == 1
            segs.add((if (isOne) FREQ_VIS_BIT_1_HZ else FREQ_VIS_BIT_0_HZ) to 30.0)
        }
        segs.add(FREQ_SYNC_HZ to 30.0) // Stop bit

        val totalSamples = segs.sumOf { (it.second * SAMPLE_RATE_HZ / 1000.0).roundToInt() }
        val out = FloatArray(totalSamples)
        val twoPi = 2.0 * PI
        var phase = 0.0
        var pos = 0
        for ((freq, durMs) in segs) {
            val count = (durMs * SAMPLE_RATE_HZ / 1000.0).roundToInt()
            val dphi = twoPi * freq / SAMPLE_RATE_HZ
            for (k in 0 until count) {
                if (pos < out.size) out[pos++] = (amplitude * sin(phase)).toFloat()
                phase += dphi
                if (phase >= twoPi) phase -= twoPi
            }
        }
        return out
    }

    /** Decodes an SSTV VIS header from 12 kHz PCM audio and verifies even parity. */
    fun decodeVisHeader12k(pcm12k: FloatArray): SstvMode? {
        val bitSamples = (30.0 * SAMPLE_RATE_HZ / 1000.0).roundToInt() // 360 samples
        val startOffset = ((300.0 + 10.0 + 300.0 + 30.0) * SAMPLE_RATE_HZ / 1000.0).roundToInt()
        if (pcm12k.size < startOffset + 9 * bitSamples) return null

        fun energy(offset: Int, len: Int, freq: Double): Double {
            val w = 2.0 * PI * freq / SAMPLE_RATE_HZ
            var sI = 0.0
            var sQ = 0.0
            for (k in 0 until len) {
                val v = pcm12k[offset + k].toDouble()
                sI += v * cos(w * k)
                sQ += v * sin(w * k)
            }
            return sqrt(sI * sI + sQ * sQ)
        }

        // Confirm 1900 Hz leader presence
        if (energy(60, bitSamples, FREQ_VIS_LEADER_HZ) < energy(60, bitSamples, FREQ_SYNC_HZ)) return null

        var code8 = 0
        for (bit in 0 until 8) {
            val off = startOffset + bit * bitSamples + 40
            val len = bitSamples - 80
            val e1 = energy(off, len, FREQ_VIS_BIT_1_HZ)
            val e0 = energy(off, len, FREQ_VIS_BIT_0_HZ)
            if (e1 > e0) code8 = code8 or (1 shl bit)
        }

        val data7 = code8 and 0x7F
        val parity = (code8 ushr 7) and 1
        if ((Integer.bitCount(data7) and 1) != parity) return null
        return SstvMode.fromVisCode(data7)
    }

    /** Encodes a grayscale/luminance scanline (0..255) into FM audio (1500..2300 Hz). */
    fun encodeLuminanceLine12k(pixels: IntArray, lineDurationMs: Double = 100.0, amplitude: Float = 0.65f): FloatArray {
        val totalSamples = (lineDurationMs * SAMPLE_RATE_HZ / 1000.0).roundToInt()
        val out = FloatArray(totalSamples)
        val twoPi = 2.0 * PI
        var phase = 0.0
        for (i in 0 until totalSamples) {
            val pxIdx = ((i.toLong() * pixels.size) / totalSamples).toInt().coerceIn(0, pixels.lastIndex)
            val luma = pixels[pxIdx].coerceIn(0, 255)
            val freq = FREQ_BLACK_HZ + (luma / 255.0) * (FREQ_WHITE_HZ - FREQ_BLACK_HZ)
            out[i] = (amplitude * sin(phase)).toFloat()
            phase += twoPi * freq / SAMPLE_RATE_HZ
            if (phase >= twoPi) phase -= twoPi
        }
        return out
    }

    /** Demodulates an FM luminance scanline via zero-crossing / instantaneous frequency estimation. */
    fun decodeLuminanceLine12k(pcm12k: FloatArray, widthPx: Int): IntArray {
        if (pcm12k.size < 4 || widthPx <= 0) return IntArray(widthPx)
        val out = IntArray(widthPx)
        val samplesPerPx = pcm12k.size.toDouble() / widthPx
        for (x in 0 until widthPx) {
            val start = (x * samplesPerPx).toInt().coerceIn(1, pcm12k.lastIndex - 1)
            val end = ((x + 1) * samplesPerPx).toInt().coerceIn(start + 1, pcm12k.lastIndex)
            var crossings = 0
            for (i in start until end) {
                if ((pcm12k[i - 1] <= 0f && pcm12k[i] > 0f) || (pcm12k[i - 1] >= 0f && pcm12k[i] < 0f)) {
                    crossings++
                }
            }
            val durSec = (end - start).toDouble() / SAMPLE_RATE_HZ
            val estFreq = (crossings / 2.0) / durSec
            val luma = (((estFreq - FREQ_BLACK_HZ) / (FREQ_WHITE_HZ - FREQ_BLACK_HZ)) * 255.0).roundToInt().coerceIn(0, 255)
            out[x] = luma
        }
        return out
    }

    /**
     * Touch-gesture Slant Deskew Correction: shifts each row `y` horizontally by `slantPxPerRow * y`
     * to straighten clock-drift tilted SSTV images cleanly.
     */
    fun applySlantCorrection(
        argbPixels: IntArray,
        width: Int,
        height: Int,
        slantPixelsTotalBottom: Float
    ): IntArray {
        if (height <= 1 || slantPixelsTotalBottom == 0f) return argbPixels.copyOf()
        val out = IntArray(argbPixels.size)
        for (y in 0 until height) {
            val shift = ((slantPixelsTotalBottom * y) / (height - 1)).roundToInt()
            val rowOff = y * width
            for (x in 0 until width) {
                val srcX = ((x + shift) % width + width) % width
                out[rowOff + x] = argbPixels[rowOff + srcX]
            }
        }
        return out
    }
}

/**
 * Digital SSTV (HAMDRM / EasyPal) Segment Tracker & BSR (Bad Segment Request) Builder.
 */
class HamDrmBsrTracker(val transportId: Int, val totalSegments: Int) {
    private val received = BooleanArray(totalSegments.coerceAtLeast(1))

    fun markSegmentReceived(index0Based: Int) {
        if (index0Based in received.indices) received[index0Based] = true
    }

    fun missingSegments(): List<Int> = received.indices.filter { !received[it] }

    val completionPercent: Int
        get() = ((received.count { it } * 100) / received.size)

    fun buildBsrRequestString(myCallsign: String): String {
        val missing = missingSegments()
        if (missing.isEmpty()) return "HAMDRM OK COMPLETE DE ${myCallsign.uppercase()}"
        return "BSR ID=$transportId DE=${myCallsign.uppercase()} MISSING=${missing.joinToString(",")}"
    }
}

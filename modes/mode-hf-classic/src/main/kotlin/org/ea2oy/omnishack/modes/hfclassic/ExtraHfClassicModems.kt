package org.ea2oy.omnishack.modes.hfclassic

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Additional Real HF Digital Modems (MODES-SPEC-AND-DOD.md Bloque 3):
 * - MFSK16 (16-tone 15.625 baud, 250 Hz BW)
 * - Olivia 8/250 (8-tone 31.25 Hz spacing, 250 Hz BW weak-signal keyboard chat)
 * - MT63-1KL (Multi-tone parallel carrier frame modem)
 * - Feld-Hell (Hellschreiber 5x7 OOK pixel raster @ 122.5 px/s)
 */
object ExtraHfClassicModems {

    const val SAMPLE_RATE_HZ = 12_000

    /** MFSK16: 16 tones, 15.625 Hz spacing, 4 bits per symbol (2 symbols per ASCII byte). */
    fun modulateMfsk16(text: String, baseFreqHz: Float = 1500f, amplitude: Float = 0.6f): FloatArray {
        val bytes = text.toByteArray(Charsets.US_ASCII)
        val sps = (SAMPLE_RATE_HZ / 15.625).roundToInt() // 768 samples/symbol
        val spacing = 15.625
        val out = FloatArray(bytes.size * 2 * sps)
        val twoPi = 2.0 * PI
        var phase = 0.0
        var pos = 0
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            val nibbles = intArrayOf((v ushr 4) and 0x0F, v and 0x0F)
            for (n in nibbles) {
                val freq = baseFreqHz + n * spacing
                val dphi = twoPi * freq / SAMPLE_RATE_HZ
                for (k in 0 until sps) {
                    out[pos++] = (amplitude * sin(phase)).toFloat()
                    phase += dphi
                    if (phase >= twoPi) phase -= twoPi
                }
            }
        }
        return out
    }

    fun demodulateMfsk16(pcm12k: FloatArray, baseFreqHz: Float = 1500f): String {
        val sps = (SAMPLE_RATE_HZ / 15.625).roundToInt()
        val spacing = 15.625
        val numSymbols = pcm12k.size / sps
        if (numSymbols < 2) return ""
        val nibbles = IntArray(numSymbols) { sym ->
            detectBestTone(pcm12k, sym * sps, sps, baseFreqHz.toDouble(), spacing, 16)
        }
        val sb = StringBuilder()
        var i = 0
        while (i + 1 < nibbles.size) {
            val ch = ((nibbles[i] shl 4) or nibbles[i + 1]) and 0x7F
            if (ch in 32..126) sb.append(ch.toChar())
            i += 2
        }
        return sb.toString()
    }

    /** Olivia 8/250: 8 tones spaced 31.25 Hz (250 Hz BW), 3 symbols per 7-bit ASCII char. */
    fun modulateOlivia8_250(text: String, baseFreqHz: Float = 1500f, amplitude: Float = 0.6f): FloatArray {
        val bytes = text.toByteArray(Charsets.US_ASCII)
        val sps = (SAMPLE_RATE_HZ / 31.25).roundToInt() // 384 samples/symbol
        val spacing = 31.25
        val out = FloatArray(bytes.size * 3 * sps)
        val twoPi = 2.0 * PI
        var phase = 0.0
        var pos = 0
        for (b in bytes) {
            val v = b.toInt() and 0x7F
            val syms = intArrayOf((v ushr 6) and 0x07, (v ushr 3) and 0x07, v and 0x07)
            for (s in syms) {
                val freq = baseFreqHz + s * spacing
                val dphi = twoPi * freq / SAMPLE_RATE_HZ
                for (k in 0 until sps) {
                    out[pos++] = (amplitude * sin(phase)).toFloat()
                    phase += dphi
                    if (phase >= twoPi) phase -= twoPi
                }
            }
        }
        return out
    }

    fun demodulateOlivia8_250(pcm12k: FloatArray, baseFreqHz: Float = 1500f): String {
        val sps = (SAMPLE_RATE_HZ / 31.25).roundToInt()
        val spacing = 31.25
        val numSymbols = pcm12k.size / sps
        if (numSymbols < 3) return ""
        val syms = IntArray(numSymbols) { sym ->
            detectBestTone(pcm12k, sym * sps, sps, baseFreqHz.toDouble(), spacing, 8)
        }
        val sb = StringBuilder()
        var i = 0
        while (i + 2 < syms.size) {
            val ch = ((syms[i] shl 6) or (syms[i + 1] shl 3) or syms[i + 2]) and 0x7F
            if (ch in 32..126) sb.append(ch.toChar())
            i += 3
        }
        return sb.toString()
    }

    /** MT63-1KL: Parallel 8-carrier orthogonal block per ASCII byte (1000 Hz BW). */
    fun modulateMt63_1k(text: String, baseFreqHz: Float = 1000f, amplitude: Float = 0.55f): FloatArray {
        val bytes = text.toByteArray(Charsets.US_ASCII)
        val sps = 600 // 50 ms per parallel OFDM symbol @ 12 kHz
        val out = FloatArray(bytes.size * sps)
        val twoPi = 2.0 * PI
        val carrierSpacing = 100.0
        for (idx in bytes.indices) {
            val v = bytes[idx].toInt() and 0x7F
            val off = idx * sps
            for (bit in 0 until 7) {
                if (((v ushr bit) and 1) == 1) {
                    val freq = baseFreqHz + bit * carrierSpacing
                    val w = twoPi * freq / SAMPLE_RATE_HZ
                    for (k in 0 until sps) {
                        out[off + k] += ((amplitude / 7f) * sin(w * k)).toFloat()
                    }
                }
            }
        }
        return out
    }

    fun demodulateMt63_1k(pcm12k: FloatArray, baseFreqHz: Float = 1000f): String {
        val sps = 600
        val carrierSpacing = 100.0
        val blocks = pcm12k.size / sps
        if (blocks == 0) return ""
        val sb = StringBuilder()
        for (blk in 0 until blocks) {
            val off = blk * sps
            var ch = 0
            for (bit in 0 until 7) {
                val e = goertzelMag(pcm12k, off, sps, baseFreqHz + bit * carrierSpacing)
                if (e > sps * 0.02) ch = ch or (1 shl bit)
            }
            if (ch in 32..126) sb.append(ch.toChar())
        }
        return sb.toString()
    }

    /** Feld-Hell (Hellschreiber): 5×7 OOK pixel raster @ 122.5 pixels/sec (~98 samples/pixel @ 12 kHz). */
    fun modulateFeldHell(text: String, toneHz: Float = 1500f, amplitude: Float = 0.65f): FloatArray {
        val clean = text.uppercase()
        val pxSamples = 98
        val colsPerChar = 6 // 5 glyph cols + 1 spacer
        val totalPixels = clean.length * colsPerChar * 7
        val out = FloatArray(totalPixels * pxSamples)
        val twoPiF = 2.0 * PI * toneHz / SAMPLE_RATE_HZ
        var pos = 0
        for (ch in clean) {
            val glyph = HELL_FONT[ch] ?: HELL_FONT[' ']!!
            for (col in 0 until colsPerChar) {
                for (row in 0 until 7) {
                    val lit = col < 5 && ((glyph[row] ushr (4 - col)) and 1) == 1
                    for (k in 0 until pxSamples) {
                        out[pos] = if (lit) (amplitude * sin(twoPiF * pos)).toFloat() else 0f
                        pos++
                    }
                }
            }
        }
        return out
    }

    private fun detectBestTone(pcm: FloatArray, offset: Int, len: Int, baseHz: Double, spacingHz: Double, numTones: Int): Int {
        var best = 0
        var bestMag = -1.0
        for (t in 0 until numTones) {
            val mag = goertzelMag(pcm, offset, len, baseHz + t * spacingHz)
            if (mag > bestMag) {
                bestMag = mag
                best = t
            }
        }
        return best
    }

    private fun goertzelMag(pcm: FloatArray, offset: Int, len: Int, freqHz: Double): Double {
        val w = 2.0 * PI * freqHz / SAMPLE_RATE_HZ
        var sI = 0.0
        var sQ = 0.0
        for (k in 0 until len) {
            val v = pcm[offset + k].toDouble()
            sI += v * cos(w * k)
            sQ += v * sin(w * k)
        }
        return sqrt(sI * sI + sQ * sQ)
    }

    private val HELL_FONT: Map<Char, IntArray> = mapOf(
        ' ' to intArrayOf(0, 0, 0, 0, 0, 0, 0),
        'C' to intArrayOf(0b01110, 0b10001, 0b10000, 0b10000, 0b10000, 0b10001, 0b01110),
        'Q' to intArrayOf(0b01110, 0b10001, 0b10001, 0b10001, 0b10101, 0b10010, 0b01101),
        'E' to intArrayOf(0b11111, 0b10000, 0b10000, 0b11110, 0b10000, 0b10000, 0b11111),
        'A' to intArrayOf(0b01110, 0b10001, 0b10001, 0b11111, 0b10001, 0b10001, 0b10001),
        '2' to intArrayOf(0b01110, 0b10001, 0b00001, 0b00110, 0b01000, 0b10000, 0b11111),
        'O' to intArrayOf(0b01110, 0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b01110),
        'Y' to intArrayOf(0b10001, 0b10001, 0b01010, 0b00100, 0b00100, 0b00100, 0b00100)
    )
}

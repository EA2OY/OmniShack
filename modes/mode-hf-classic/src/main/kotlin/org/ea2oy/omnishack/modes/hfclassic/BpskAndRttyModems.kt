package org.ea2oy.omnishack.modes.hfclassic

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class HfClassicMode(
    val displayName: String,
    val rsidCode: Int,
    val baudRate: Double,
    val bandwidthHz: Int
) {
    BPSK31("BPSK31", 1, 31.25, 62),
    BPSK63("BPSK63", 2, 62.5, 125),
    BPSK125("BPSK125", 4, 125.0, 250),
    RTTY_45("RTTY 45.45", 10, 45.45, 250),
    RTTY_50("RTTY 50", 11, 50.0, 270),
    RTTY_75("RTTY 75", 12, 75.0, 340),
    CW("CW", 0, 20.0, 150),
    OLIVIA_8_250("Olivia 8/250", 125, 31.25, 250),
    OLIVIA_16_500("Olivia 16/500", 126, 31.25, 500),
    CONTESTIA_8_250("Contestia 8/250", 173, 31.25, 250),
    MFSK16("MFSK16", 57, 15.625, 316),
    MFSK32("MFSK32", 148, 31.25, 630),
    THOR16("THOR16", 137, 15.625, 316),
    DOMINOEX11("DominoEX11", 72, 10.766, 260),
    MT63_1000("MT63-1000", 9, 10.0, 1000),
    MT63_2000("MT63-2000", 15, 20.0, 2000),
    FELD_HELL("Feld-Hell", 5, 122.5, 350),
    NAVTEX("NAVTEX / SITOR-B", 200, 100.0, 250)
}

enum class RttyDspProfile(val label: String) {
    NORMAL("Normal"),
    FLUTTER("Flutter / Polar"),
    WEAK("Débil / DX")
}

data class RttyXySample(val markMag: Float, val spaceMag: Float)

/**
 * Clean-room BPSK31 / BPSK63 / BPSK125 Varicode Modem (12 kHz baseband PCM) + Multi-channel Signal Browser.
 */
object BpskModem {
    const val SAMPLE_RATE_HZ = 12_000

    /** Official G3PLX PSK31 Varicode table (printable ASCII + CR/LF/space). */
    private val VARICODE_ENCODE: Map<Char, String> = mapOf(
        ' ' to "1", 'e' to "11", 't' to "101", 'o' to "111", 'a' to "1011", 'n' to "1101",
        'i' to "1111", 'r' to "10101", 's' to "10111", 'd' to "11011", 'l' to "11101", 'h' to "101011",
        'c' to "101111", 'u' to "110111", 'm' to "111011", 'f' to "111101", 'p' to "111111",
        'g' to "1011011", 'w' to "1101011", 'y' to "1011101", 'b' to "1011111", 'v' to "1101101",
        'k' to "10111111", 'x' to "11011111", 'j' to "111101011", 'q' to "110111101", 'z' to "111010101",
        'E' to "1110111", 'T' to "11011011", 'A' to "1111101", 'O' to "1110101", 'I' to "1111111",
        'N' to "10111011", 'S' to "10110111", 'R' to "10101111", 'C' to "10101101", 'D' to "10110101",
        'L' to "11010111", 'M' to "10111101", 'P' to "11111101", 'H' to "10101011", 'F' to "11101101",
        'G' to "11111011", 'B' to "11101011", 'U' to "101010101", 'W' to "101011101", 'V' to "110110101",
        'K' to "101111101", 'Y' to "101111011", 'J' to "111101101", 'Q' to "111011101", 'X' to "101110101",
        'Z' to "101010111",
        '0' to "101101111", '1' to "1011110111", '2' to "111011011", '3' to "11111111", '4' to "101110111",
        '5' to "101011011", '6' to "101101011", '7' to "110101101", '8' to "110101011", '9' to "110110111",
        '/' to "110101111", '-' to "110101", '.' to "1010111", ',' to "111010111", '?' to "1010101111",
        '+' to "111011111", '\n' to "11101"
    )
    private val VARICODE_DECODE: Map<String, Char> = VARICODE_ENCODE.entries.associate { (k, v) -> v to k }

    fun encodeVaricodeBits(text: String): String = buildString {
        append("00000000") // Preamble carrier reversals
        for (ch in text) {
            val code = VARICODE_ENCODE[ch] ?: VARICODE_ENCODE[ch.lowercaseChar()] ?: continue
            append(code).append("00")
        }
        append("11111111") // Postamble idle
    }

    fun decodeVaricodeBits(bits: String): String {
        val sb = StringBuilder()
        var current = StringBuilder()
        var zeroRun = 0
        for (b in bits) {
            if (b == '0') {
                zeroRun++
                if (zeroRun == 2) {
                    if (current.isNotEmpty()) {
                        VARICODE_DECODE[current.toString()]?.let { sb.append(it) }
                        current = StringBuilder()
                    }
                }
            } else {
                if (zeroRun == 1 && current.isNotEmpty()) {
                    current.append('0')
                }
                zeroRun = 0
                current.append('1')
            }
        }
        if (current.isNotEmpty()) {
            VARICODE_DECODE[current.toString()]?.let { sb.append(it) }
        }
        return sb.toString()
    }

    fun modulate12k(
        text: String,
        centerFreqHz: Float = 1500f,
        baudRate: Double = 31.25,
        amplitude: Float = 0.6f
    ): FloatArray {
        val bits = encodeVaricodeBits(text)
        val sps = (SAMPLE_RATE_HZ / baudRate).roundToInt()
        val out = FloatArray(bits.length * sps)
        val twoPiF = 2.0 * PI * centerFreqHz / SAMPLE_RATE_HZ
        var phaseSign = 1.0
        var idx = 0
        val ramp = (sps / 4).coerceAtLeast(4)
        for (b in bits) {
            val invert = (b == '0') // DBPSK: '0' = 180° phase flip, '1' = no flip
            val nextSign = if (invert) -phaseSign else phaseSign
            for (s in 0 until sps) {
                val env = if (invert && s < ramp) {
                    // Raised cosine phase transition across first 25% of symbol, then clean steady phase
                    phaseSign * cos(PI * s / ramp)
                } else {
                    nextSign
                }
                out[idx] = (amplitude * env * sin(twoPiF * idx)).toFloat()
                idx++
            }
            phaseSign = nextSign
        }
        return out
    }

    fun demodulate12k(
        pcm12k: FloatArray,
        centerFreqHz: Float = 1500f,
        baudRate: Double = 31.25
    ): String {
        val sps = (SAMPLE_RATE_HZ / baudRate).roundToInt()
        val numSymbols = pcm12k.size / sps
        if (numSymbols < 4) return ""

        val twoPiF = 2.0 * PI * centerFreqHz / SAMPLE_RATE_HZ
        val symI = DoubleArray(numSymbols)
        val symQ = DoubleArray(numSymbols)

        // Integrate across steady symbol body (after the 25% raised-cosine transition)
        val startOffset = (sps * 3) / 8
        val endOffset = sps - 4
        for (sym in 0 until numSymbols) {
            var accI = 0.0
            var accQ = 0.0
            val base = sym * sps
            for (k in startOffset until endOffset) {
                val n = base + k
                val sample = pcm12k[n].toDouble()
                accI += sample * sin(twoPiF * n)
                accQ += sample * cos(twoPiF * n)
            }
            symI[sym] = accI
            symQ[sym] = accQ
        }

        val bits = StringBuilder(numSymbols)
        for (sym in 1 until numSymbols) {
            val dot = symI[sym] * symI[sym - 1] + symQ[sym] * symQ[sym - 1]
            bits.append(if (dot >= 0.0) '1' else '0')
        }
        return decodeVaricodeBits(bits.toString())
    }

    /**
     * Multi-channel Signal Browser scanning multiple carrier offsets simultaneously across the passband.
     */
    fun scanChannels(
        pcm12k: FloatArray,
        centerFrequenciesHz: List<Float>,
        baudRate: Double = 31.25
    ): Map<Float, String> {
        return centerFrequenciesHz.associateWith { f -> demodulate12k(pcm12k, f, baudRate).trim() }
            .filterValues { it.isNotEmpty() }
    }
}

/**
 * Clean-room RTTY (45.45/50/75 baud, 170 Hz shift) ITA2 Baudot Modem with REV, UOS & XY Scope samples.
 */
object RttyModem {
    const val SAMPLE_RATE_HZ = 12_000
    const val SHIFT_LTRS = 0b11111
    const val SHIFT_FIGS = 0b11011

    private val LTRS_TABLE: Map<Int, Char> = mapOf(
        0b00011 to 'A', 0b11001 to 'B', 0b01110 to 'C', 0b01001 to 'D', 0b00001 to 'E',
        0b01101 to 'F', 0b11010 to 'G', 0b10100 to 'H', 0b00110 to 'I', 0b01011 to 'J',
        0b01111 to 'K', 0b10010 to 'L', 0b11100 to 'M', 0b01100 to 'N', 0b11000 to 'O',
        0b10110 to 'P', 0b10111 to 'Q', 0b01010 to 'R', 0b00101 to 'S', 0b10000 to 'T',
        0b00111 to 'U', 0b11110 to 'V', 0b10011 to 'W', 0b11101 to 'X', 0b10101 to 'Y',
        0b10001 to 'Z', 0b00100 to ' ', 0b01000 to '\r', 0b00010 to '\n'
    )
    private val FIGS_TABLE: Map<Int, Char> = mapOf(
        0b00011 to '-', 0b11001 to '?', 0b01110 to ':', 0b00001 to '3', 0b11010 to '&',
        0b00110 to '8', 0b01111 to '(', 0b10010 to ')', 0b11100 to '.', 0b01100 to ',',
        0b11000 to '9', 0b10110 to '0', 0b10111 to '1', 0b01010 to '4', 0b10000 to '5',
        0b00111 to '7', 0b10011 to '2', 0b11101 to '/', 0b10101 to '6', 0b10001 to '+',
        0b00100 to ' ', 0b01000 to '\r', 0b00010 to '\n'
    )
    private val CHAR_TO_LTRS = LTRS_TABLE.entries.associate { (k, v) -> v to k }
    private val CHAR_TO_FIGS = FIGS_TABLE.entries.associate { (k, v) -> v to k }

    fun encodeBaudotCodes(text: String): List<Int> {
        val codes = mutableListOf(SHIFT_LTRS)
        var inFigs = false
        for (raw in text.uppercase()) {
            when {
                raw == ' ' -> {
                    codes.add(0b00100)
                    inFigs = false // UOS-friendly encoder resets to LTRS awareness on space
                }
                !inFigs && raw in CHAR_TO_LTRS -> codes.add(CHAR_TO_LTRS[raw]!!)
                inFigs && raw in CHAR_TO_FIGS -> codes.add(CHAR_TO_FIGS[raw]!!)
                raw in CHAR_TO_FIGS -> {
                    codes.add(SHIFT_FIGS)
                    inFigs = true
                    codes.add(CHAR_TO_FIGS[raw]!!)
                }
                raw in CHAR_TO_LTRS -> {
                    codes.add(SHIFT_LTRS)
                    inFigs = false
                    codes.add(CHAR_TO_LTRS[raw]!!)
                }
            }
        }
        return codes
    }

    fun decodeBaudotCodes(codes: List<Int>, uosEnabled: Boolean = true): String {
        val sb = StringBuilder()
        var inFigs = false
        for (c in codes) {
            when (c) {
                SHIFT_LTRS -> inFigs = false
                SHIFT_FIGS -> inFigs = true
                0b00100 -> {
                    sb.append(' ')
                    if (uosEnabled) inFigs = false
                }
                else -> {
                    val ch = if (inFigs) FIGS_TABLE[c] else LTRS_TABLE[c]
                    if (ch != null) sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    fun modulate12k(
        text: String,
        markFreqHz: Float = 2125f,
        shiftHz: Float = 170f,
        baudRate: Double = 45.45,
        reversePolarity: Boolean = false,
        amplitude: Float = 0.6f
    ): FloatArray {
        val codes = encodeBaudotCodes(text)
        val fMark = if (reversePolarity) markFreqHz - shiftHz else markFreqHz
        val fSpace = if (reversePolarity) markFreqHz else markFreqHz - shiftHz
        val bitSamples = (SAMPLE_RATE_HZ / baudRate).roundToInt()
        val stopSamples = (bitSamples * 1.5).roundToInt()
        val leadSamples = bitSamples * 4

        val total = leadSamples + codes.size * (bitSamples * 6 + stopSamples) + bitSamples * 2
        val out = FloatArray(total)
        val twoPi = 2.0 * PI
        var phase = 0.0
        var pos = 0

        fun emitTone(freq: Float, count: Int) {
            val dphi = twoPi * freq / SAMPLE_RATE_HZ
            for (i in 0 until count) {
                if (pos < out.size) out[pos++] = (amplitude * sin(phase)).toFloat()
                phase += dphi
                if (phase >= twoPi) phase -= twoPi
            }
        }

        emitTone(fMark, leadSamples)
        for (code in codes) {
            emitTone(fSpace, bitSamples) // Start bit (0 = space)
            for (b in 0 until 5) {
                val isMark = ((code ushr b) and 1) == 1
                emitTone(if (isMark) fMark else fSpace, bitSamples)
            }
            emitTone(fMark, stopSamples) // 1.5 stop bits (1 = mark)
        }
        emitTone(fMark, bitSamples * 2)
        return out
    }

    fun demodulate12k(
        pcm12k: FloatArray,
        markFreqHz: Float = 2125f,
        shiftHz: Float = 170f,
        baudRate: Double = 45.45,
        reversePolarity: Boolean = false,
        uosEnabled: Boolean = true
    ): Pair<String, List<RttyXySample>> {
        val fMark = if (reversePolarity) markFreqHz - shiftHz else markFreqHz
        val fSpace = if (reversePolarity) markFreqHz else markFreqHz - shiftHz
        val bitSamples = (SAMPLE_RATE_HZ / baudRate).roundToInt()
        val stopSamples = (bitSamples * 1.5).roundToInt()
        val win = (bitSamples * 0.6).roundToInt().coerceAtLeast(16)

        fun tonePower(startIdx: Int, freqHz: Float): Float {
            if (startIdx < 0 || startIdx + win > pcm12k.size) return 0f
            var sI = 0.0
            var sQ = 0.0
            val w = 2.0 * PI * freqHz / SAMPLE_RATE_HZ
            for (k in 0 until win) {
                val v = pcm12k[startIdx + k].toDouble()
                sI += v * cos(w * k)
                sQ += v * sin(w * k)
            }
            return sqrt(sI * sI + sQ * sQ).toFloat() / win
        }

        val codes = mutableListOf<Int>()
        val xy = mutableListOf<RttyXySample>()
        var idx = 0
        val step = (bitSamples / 8).coerceAtLeast(8)

        while (idx + bitSamples * 7 < pcm12k.size) {
            val mStart = tonePower(idx, fMark)
            val sStart = tonePower(idx, fSpace)
            xy.add(RttyXySample(mStart, sStart))
            if (sStart > mStart * 1.15f) {
                // Confirm center of start bit
                val centerStart = idx + bitSamples / 4
                if (tonePower(centerStart, fSpace) > tonePower(centerStart, fMark)) {
                    var code = 0
                    for (b in 0 until 5) {
                        val bPos = idx + bitSamples * (b + 1) + (bitSamples - win) / 2
                        val pm = tonePower(bPos, fMark)
                        val ps = tonePower(bPos, fSpace)
                        xy.add(RttyXySample(pm, ps))
                        if (pm >= ps) code = code or (1 shl b)
                    }
                    codes.add(code)
                    idx += bitSamples * 6 + stopSamples - step
                    continue
                }
            }
            idx += step
        }
        return decodeBaudotCodes(codes, uosEnabled) to xy.takeLast(64)
    }
}

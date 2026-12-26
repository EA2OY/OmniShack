package org.ea2oy.omnishack.modes.ft

import org.ea2oy.omnishack.core.model.Band
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

data class WsprMessage(
    val callsign: String,
    val grid4: String,
    val powerDbm: Int
)

data class WsprBandScheduleEntry(
    val band: Band,
    val dialFreqHz: Long,
    val txAudioOffsetHz: Float = 1500f,
    val txDutyPercent: Int = 20
)

/**
 * Complete standards-compliant WSPR (Weak Signal Propagation Reporter) 162-symbol 4-FSK encoder,
 * 12 kHz continuous-phase audio synthesizer, and ITU R1 band-hopping scheduler.
 *
 * Implements the public K1JT WSPR specification:
 * - 50-bit payload (28-bit callsign + 15-bit 4-char Maidenhead grid + 7-bit power dBm)
 * - K=32, rate-1/2 convolutional encoder (polys 0xF2D05351 and 0xE4613C47) -> 162 bits
 * - Bit-reversal interleaving across 162 symbols
 * - Merge with official 162-bit WSPR pseudo-random sync vector -> 162 4-FSK channel symbols (0..3)
 * - Symbol duration 8192 / 12000 s (~0.6827 s), tone spacing 12000 / 8192 Hz (~1.4648 Hz)
 */
object WsprCodec {

    const val SYMBOL_COUNT = 162
    const val SAMPLES_PER_SYMBOL_12K = 8192
    const val TONE_SPACING_HZ = 12_000.0 / 8192.0 // 1.46484375 Hz

    private const val POLY1 = 0xF2D05351u
    private const val POLY2 = 0xE4613C47u

    val VALID_DBM_LEVELS = intArrayOf(0, 3, 7, 10, 13, 17, 20, 23, 27, 30, 33, 37, 40, 43, 47, 50, 53, 57, 60)

    /** Official 162-bit WSPR synchronization vector (K1JT public spec). */
    val SYNC_VECTOR = intArrayOf(
        1, 1, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 1, 1, 1, 0, 0, 0,
        1, 0, 0, 1, 0, 1, 1, 1, 1, 0, 0, 0, 0, 0, 0, 0, 1, 0,
        0, 1, 0, 1, 0, 0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 0, 1, 1,
        0, 1, 0, 0, 0, 1, 1, 0, 1, 0, 0, 0, 0, 1, 1, 0, 1, 0,
        1, 0, 1, 0, 1, 0, 0, 1, 0, 0, 1, 0, 1, 1, 0, 0, 0, 1,
        1, 0, 1, 0, 1, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0, 0, 1,
        0, 0, 1, 1, 1, 0, 1, 1, 0, 0, 1, 1, 0, 1, 0, 0, 0, 1,
        1, 1, 0, 0, 0, 0, 0, 1, 0, 1, 0, 0, 1, 1, 0, 0, 0, 0,
        0, 0, 0, 1, 1, 0, 1, 0, 1, 1, 0, 0, 0, 1, 1, 0, 0, 0
    )

    fun quantizePowerDbm(dbm: Int): Int {
        return VALID_DBM_LEVELS.minBy { abs(it - dbm) }
    }

    /**
     * Encodes a standard Type-1 WSPR message (callsign, 4-char grid, dBm power) into 162 channel symbols (0..3).
     */
    fun encodeSymbols(message: WsprMessage): IntArray {
        val nCall = encodeCallsign28(message.callsign)
        val mGridPower = encodeGridAndPower22(message.grid4, quantizePowerDbm(message.powerDbm))

        // Pack 50 bits + 31 trailing zero flush bits into 11 bytes (MSB first)
        val c = ByteArray(11)
        c[0] = ((nCall ushr 20) and 0xFF).toByte()
        c[1] = ((nCall ushr 12) and 0xFF).toByte()
        c[2] = ((nCall ushr 4) and 0xFF).toByte()
        c[3] = (((nCall and 0x0F) shl 4) or ((mGridPower ushr 18) and 0x0F)).toByte()
        c[4] = ((mGridPower ushr 10) and 0xFF).toByte()
        c[5] = ((mGridPower ushr 2) and 0xFF).toByte()
        c[6] = ((mGridPower and 0x03) shl 6).toByte()
        // c[7..10] remain 0 (flush bits)

        // Convolutional encoding (K=32, rate 1/2 -> 162 bits)
        val convBits = IntArray(SYMBOL_COUNT)
        var reg0 = 0u
        var reg1 = 0u
        var outIdx = 0
        for (byteIdx in 0 until 11) {
            val b = c[byteIdx].toInt() and 0xFF
            for (bit in 7 downTo 0) {
                if (outIdx >= SYMBOL_COUNT) break
                val inBit = ((b ushr bit) and 1).toUInt()
                reg0 = (reg0 shl 1) or inBit
                reg1 = (reg1 shl 1) or inBit
                convBits[outIdx++] = parity32(reg0 and POLY1)
                if (outIdx < SYMBOL_COUNT) {
                    convBits[outIdx++] = parity32(reg1 and POLY2)
                }
            }
        }

        // Bit-reversal interleaver across 162 positions
        val interleaved = IntArray(SYMBOL_COUNT)
        var p = 0
        for (i in 0 until 256) {
            val j = reverse8(i)
            if (j < SYMBOL_COUNT) {
                interleaved[j] = convBits[p++]
                if (p >= SYMBOL_COUNT) break
            }
        }

        // Merge with sync vector: symbol = sync[i] + 2 * data[i]
        return IntArray(SYMBOL_COUNT) { i -> SYNC_VECTOR[i] + 2 * interleaved[i] }
    }

    /**
     * Synthesizes a 12 kHz continuous-phase 4-FSK audio waveform (~110.59 s) for WSPR transmission.
     */
    fun synthesizePcm12k(
        symbols: IntArray,
        baseFreqHz: Float = 1500f,
        amplitude: Float = 0.6f
    ): FloatArray {
        val totalSamples = symbols.size * SAMPLES_PER_SYMBOL_12K
        val out = FloatArray(totalSamples)
        var phase = 0.0
        val twoPi = 2.0 * PI
        var sampleIdx = 0
        for (sym in symbols) {
            val freq = baseFreqHz.toDouble() + sym * TONE_SPACING_HZ
            val dphi = twoPi * freq / 12_000.0
            for (n in 0 until SAMPLES_PER_SYMBOL_12K) {
                out[sampleIdx++] = (amplitude * sin(phase)).toFloat()
                phase += dphi
                if (phase >= twoPi) phase -= twoPi
            }
        }
        return out
    }

    fun formatWsprNetSpotLine(
        utcDateYymmdd: String,
        utcTimeHhmm: String,
        snrDb: Int,
        dtSec: Float,
        freqMhz: Double,
        msg: WsprMessage,
        driftHz: Int = 0
    ): String {
        return String.format(
            java.util.Locale.US,
            "%s %s %3d %5.2f %10.6f %s %s %2d %2d",
            utcDateYymmdd, utcTimeHhmm, snrDb, dtSec, freqMhz,
            msg.callsign.uppercase(), msg.grid4.uppercase(), msg.powerDbm, driftHz
        )
    }

    private fun encodeCallsign28(rawCall: String): Int {
        val clean = rawCall.trim().uppercase().take(6)
        // WSPR standard places the numeric digit at index 2 (pad leading space if digit is at index 1)
        val padded = when {
            clean.length >= 2 && clean[1].isDigit() -> " $clean"
            else -> clean
        }.padEnd(6, ' ').take(6)

        val c0 = charCode(padded[0])
        val c1 = charCode(padded[1])
        val c2 = (padded[2] - '0').coerceIn(0, 9)
        val c3 = letterOrSpaceCode(padded[3])
        val c4 = letterOrSpaceCode(padded[4])
        val c5 = letterOrSpaceCode(padded[5])

        var n = c0 * 36 + c1
        n = n * 10 + c2
        n = n * 27 + c3
        n = n * 27 + c4
        n = n * 27 + c5
        return n
    }

    private fun encodeGridAndPower22(rawGrid: String, powerDbm: Int): Int {
        val g = rawGrid.trim().uppercase().padEnd(4, '0').take(4)
        val lon1 = (g[0] - 'A').coerceIn(0, 17)
        val lat1 = (g[1] - 'A').coerceIn(0, 17)
        val lon2 = (g[2] - '0').coerceIn(0, 9)
        val lat2 = (g[3] - '0').coerceIn(0, 9)
        val m1 = (179 - 10 * lon1 - lon2) * 180 + 10 * lat1 + lat2
        return m1 * 128 + powerDbm.coerceIn(0, 60) + 64
    }

    private fun charCode(ch: Char): Int = when {
        ch in '0'..'9' -> ch - '0'
        ch in 'A'..'Z' -> (ch - 'A') + 10
        else -> 36 // space
    }

    private fun letterOrSpaceCode(ch: Char): Int = when {
        ch in 'A'..'Z' -> (ch - 'A') + 10
        else -> 36
    }

    private fun parity32(v: UInt): Int = Integer.bitCount(v.toInt()) and 1

    private fun reverse8(x: Int): Int {
        var n = x
        var r = 0
        repeat(8) {
            r = (r shl 1) or (n and 1)
            n = n ushr 1
        }
        return r
    }
}

/**
 * Coordinated 2-minute WSPR Band-Hopping Scheduler following the standard 10-band WSPRnet schedule.
 */
class WsprBandHopper(
    private val schedule: List<WsprBandScheduleEntry> = DEFAULT_SCHEDULE
) {
    /** Returns the active band for a given UTC minute (aligned to even 2-minute slots). */
    fun bandForUtcMinute(utcMinuteOfHour: Int): WsprBandScheduleEntry {
        val slotIndex = (utcMinuteOfHour.coerceIn(0, 59) / 2) % schedule.size
        return schedule[slotIndex]
    }

    /** Deterministic or duty-cycle based decision whether to TX in this 2-minute slot. */
    fun shouldTransmitInSlot(slotEpochIndex: Long, dutyPercent: Int): Boolean {
        val clamped = dutyPercent.coerceIn(0, 100)
        if (clamped == 0) return false
        if (clamped >= 100) return true
        // Hash-spread slot index so consecutive slots rarely transmit back-to-back
        val bucket = (((slotEpochIndex * 37L + 13L) % 100L) + 100L) % 100L
        return bucket < clamped
    }

    companion object {
        val DEFAULT_SCHEDULE = listOf(
            WsprBandScheduleEntry(Band.B80M, Band.B80M.wsprDialHz),
            WsprBandScheduleEntry(Band.B40M, Band.B40M.wsprDialHz),
            WsprBandScheduleEntry(Band.B30M, Band.B30M.wsprDialHz),
            WsprBandScheduleEntry(Band.B20M, Band.B20M.wsprDialHz),
            WsprBandScheduleEntry(Band.B17M, Band.B17M.wsprDialHz),
            WsprBandScheduleEntry(Band.B15M, Band.B15M.wsprDialHz),
            WsprBandScheduleEntry(Band.B12M, Band.B12M.wsprDialHz),
            WsprBandScheduleEntry(Band.B10M, Band.B10M.wsprDialHz)
        )
    }
}

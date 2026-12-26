package org.ea2oy.omnishack.modes.freedv

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

enum class FreeDvMode(
    val displayName: String,
    val bandwidthHz: Int,
    val minSnrDb: Double,
    val isNeuralRade: Boolean = false
) {
    RADE_V1("RADE V1 (Neuronal HF)", 1500, -2.0, true),
    MODE_700D("FreeDV 700D (DX)", 1000, -2.0, false),
    MODE_700E("FreeDV 700E (Multipath)", 1500, 1.0, false),
    MODE_1600("FreeDV 1600 (Clásico)", 1250, 4.0, false),
    FREEDATA_ARQ("FreeDATA ARQ (Chat/Archivos)", 1700, -4.0, false)
}

data class FreeDataArqFrame(
    val sessionId: Int,
    val seqNumber: Int,
    val totalFrames: Int,
    val fromCall: String,
    val toCall: String,
    val payload: ByteArray,
    val crc16: Int
)

/**
 * FreeDV (Codec2 + RADE V1) & FreeDATA ARQ Framing + Icom Network (wfview UDP) Control Packet Codec.
 */
object FreeDvAndIcomNetCodec {

    fun buildFreeDataArqFrames(
        sessionId: Int,
        fromCall: String,
        toCall: String,
        data: ByteArray,
        chunkSize: Int = 128
    ): List<FreeDataArqFrame> {
        val chunks = if (data.isEmpty()) listOf(ByteArray(0)) else data.toList().chunked(chunkSize).map { it.toByteArray() }
        return chunks.mapIndexed { idx, chunk ->
            FreeDataArqFrame(
                sessionId = sessionId,
                seqNumber = idx,
                totalFrames = chunks.size,
                fromCall = fromCall.uppercase(),
                toCall = toCall.uppercase(),
                payload = chunk,
                crc16 = crc16(chunk)
            )
        }
    }

    fun reassembleFreeDataFrames(frames: List<FreeDataArqFrame>): ByteArray? {
        if (frames.isEmpty()) return null
        val expected = frames.first().totalFrames
        val validBySeq = frames.filter { crc16(it.payload) == it.crc16 }.associateBy { it.seqNumber }
        if (validBySeq.size < expected) return null
        val totalBytes = (0 until expected).sumOf { validBySeq[it]!!.payload.size }
        val out = ByteArray(totalBytes)
        var pos = 0
        for (i in 0 until expected) {
            val chunk = validBySeq[i]!!.payload
            System.arraycopy(chunk, 0, out, pos, chunk.size)
            pos += chunk.size
        }
        return out
    }

    /**
     * Builds the 16-byte Icom LAN/Wi-Fi Control Header (compatible with wfview / IC-705 / IC-9700 / IC-7610).
     * Little-endian: [uint32 len][uint16 type][uint16 seq][uint32 sentId][uint32 rcvdId].
     */
    fun buildIcomUdpControlPacket(
        packetType: Int, // 0x03 = ARE_YOU_THERE, 0x04 = I_AM_HERE, 0x07 = PING
        seq: Int,
        myId: Int,
        rigId: Int
    ): ByteArray {
        return ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(16)
            putShort(packetType.toShort())
            putShort(seq.toShort())
            putInt(myId)
            putInt(rigId)
        }.array()
    }

    private fun crc16(data: ByteArray): Int {
        var crc = 0xFFFF
        for (b in data) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if ((crc and 0x8000) != 0) (crc shl 1) xor 0x1021 else crc shl 1
            }
        }
        return crc and 0xFFFF
    }
}

data class NanoVnaS11Point(
    val freqHz: Long,
    val gammaReal: Double,
    val gammaImag: Double
) {
    val gammaMag: Double get() = sqrt(gammaReal * gammaReal + gammaImag * gammaImag).coerceIn(0.0, 0.999999)

    val vswr: Double
        get() {
            val g = gammaMag
            return if (g >= 0.9999) 99.9 else (1.0 + g) / (1.0 - g)
        }

    val returnLossDb: Double
        get() {
            val g = gammaMag.coerceAtLeast(1e-6)
            return -20.0 * log10(g)
        }

    /** Complex input impedance Z = R + jX relative to Z0 (default 50 Ω). */
    fun impedanceOhms(z0: Double = 50.0): Pair<Double, Double> {
        val oneMinusGr = 1.0 - gammaReal
        val denom = oneMinusGr * oneMinusGr + gammaImag * gammaImag
        if (denom < 1e-12) return 9999.0 to 0.0
        val r = z0 * (1.0 - gammaReal * gammaReal - gammaImag * gammaImag) / denom
        val x = z0 * (2.0 * gammaImag) / denom
        return r to x
    }
}

data class NanoVnaSweepSummary(
    val points: List<NanoVnaS11Point>,
    val bestResonancePoint: NanoVnaS11Point?,
    val bandwidthUnder2To1Khz: Double
)

/**
 * NanoVNA USB-OTG RF Toolkit (S11 Sweep Parser, VSWR, Return Loss, Complex Z, Smith Chart & Coax Fault TDR).
 */
object NanoVnaToolkit {

    /** Parses standard NanoVNA serial `data 0` + `frequencies` pairs into calibrated S11 measurements. */
    fun parseSweepData(frequenciesHz: List<Long>, s11Lines: List<String>): NanoVnaSweepSummary {
        val count = minOf(frequenciesHz.size, s11Lines.size)
        val pts = ArrayList<NanoVnaS11Point>(count)
        for (i in 0 until count) {
            val parts = s11Lines[i].trim().split(Regex("\\s+"))
            val re = parts.getOrNull(0)?.toDoubleOrNull() ?: continue
            val im = parts.getOrNull(1)?.toDoubleOrNull() ?: continue
            pts.add(NanoVnaS11Point(frequenciesHz[i], re, im))
        }
        val best = pts.minByOrNull { it.vswr }
        val goodPts = pts.filter { it.vswr <= 2.0 }
        val bwKhz = if (goodPts.size >= 2) {
            (goodPts.last().freqHz - goodPts.first().freqHz) / 1_000.0
        } else 0.0
        return NanoVnaSweepSummary(pts, best, bwKhz)
    }

    /**
     * Estimates coaxial cable distance to open/short fault (TDR) from the frequency spacing between
     * adjacent impedance/S11 half-wave notches (`deltaFreqHz`) and coax velocity factor (`vf`, e.g. 0.66 RG-58, 0.82 LMR-400).
     */
    fun estimateCoaxFaultDistanceMeters(notchSpacingHz: Double, velocityFactor: Double = 0.66): Double {
        if (notchSpacingHz <= 0.0) return 0.0
        val c = 299_792_458.0
        return (c * velocityFactor) / (2.0 * notchSpacingHz)
    }

    /** Generates a realistic simulated 40m dipole sweep around 7.100 MHz for UI preview/testing. */
    fun generateSimulated40mDipoleSweep(): NanoVnaSweepSummary {
        val freqs = (0..40).map { 7_000_000L + it * 5_000L }
        val lines = freqs.map { f ->
            val detune = (f - 7_100_000.0) / 120_000.0
            val re = (0.08 + 0.35 * detune * detune).coerceAtMost(0.85)
            val im = (0.45 * detune).coerceIn(-0.8, 0.8)
            "$re $im"
        }
        return parseSweepData(freqs, lines)
    }
}

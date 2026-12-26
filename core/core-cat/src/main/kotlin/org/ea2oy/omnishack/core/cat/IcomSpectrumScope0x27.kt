package org.ea2oy.omnishack.core.cat

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class RfScopeFrame(
    val centerMode: Boolean,
    val startFreqHz: Long,
    val endFreqHz: Long,
    val rawBins475: FloatArray,      // Normalized 0..1 raw 475-bin Icom scope amplitude
    val superResBins: FloatArray,    // Catmull-Rom cubic upsampled (default 1024 cols) + temporally smoothed!
    val peakHoldBins: FloatArray,
    val sweepRateFps: Float,
    val sourceLabel: String
)

/**
 * Clean-room Icom CI-V `0x27 0x00` RF Wideband Spectrum Scope Decoder & Super-Resolution Reconstructor
 * (IC-7300 MK1, IC-7300 MK2, IC-705, IC-7610, IC-9700, IC-7110):
 * - Decodes all 11 CI-V sub-packets (`div 1..11`, 475 bins x 0..160 dB, Center/Fixed, edge freq BCD)
 * - Zero-stall partial-sweep updating so dropped sub-packets never freeze the waterfall
 * - Catmull-Rom cubic spline upsampling (`475 -> 1024` columns) + temporal exponential blending (60/120 Hz)
 *   + dynamic noise-floor auto-contrast to eliminate the pixelated look of IC-7300 MK1 USB waterfalls!
 * - Also parses compact binary UDP packets from `bridge-server/omnishack_rig_bridge.py` (`OMNI` header).
 */
class IcomSpectrumScopeProcessor(
    val outputWidth: Int = 1024
) {
    private val raw475 = FloatArray(RAW_BINS)
    private val smoothedOut = FloatArray(outputWidth)
    private val peakOut = FloatArray(outputWidth)
    private var centerMode = true
    private var startFreqHz = 14_049_000L
    private var endFreqHz = 14_099_000L
    private var lastFullSweepMs = 0L
    private var measuredFps = 0f
    private var lastSource = "Simulador RF Wideband"

    /**
     * Ingests a raw Icom CI-V `0x27 0x00` payload (bytes starting at `0x27`, excluding FE FE .. FD).
     * Spec (public Icom IC-7300 CI-V manual):
     * - byte 0: 0x27
     * - byte 1: 0x00 (Scope waveform data)
     * - byte 2: 0x00 (Main receiver)
     * - byte 3: divNumber (BCD 01..11)
     * - byte 4: divMax (BCD 11)
     * - When divNumber == 1:
     *     byte 5: mode (0x00=Center, 0x01=Fixed)
     *     bytes 6..10: edge/center freq (5-byte BCD)
     *     bytes 11..15: span/upper-edge freq (5-byte BCD)
     *     byte 16: outOfRange (0x00=OK, 0x01=OOR)
     * - When divNumber in 2..11:
     *     bytes 5..end: up to 50 amplitude bytes (0..160) per slice -> total 475 bins!
     */
    fun ingestCiv0x27Payload(payload: ByteArray, nowMs: Long = System.currentTimeMillis()): RfScopeFrame? {
        if (payload.size < 6) return null
        if ((payload[0].toInt() and 0xFF) != 0x27 || (payload[1].toInt() and 0xFF) != 0x00) return null

        val divNum = bcdToInt(payload[3])
        val divMax = bcdToInt(payload[4]).coerceAtLeast(1)
        lastSource = "Icom CI-V 0x27 USB/LAN"

        if (divNum == 1 && payload.size >= 17) {
            centerMode = (payload[5].toInt() and 0xFF) == 0x00
            val f1 = IcomCivDriver.decodeCivBcdFrequency(payload, 6)
            val f2 = IcomCivDriver.decodeCivBcdFrequency(payload, 11)
            if (centerMode) {
                // f1 = center freq, f2 = half-span
                startFreqHz = (f1 - f2).coerceAtLeast(0L)
                endFreqHz = f1 + f2
            } else {
                startFreqHz = f1
                endFreqHz = f2.coerceAtLeast(f1 + 1_000L)
            }
            return null
        }

        if (divNum in 2..divMax) {
            val sliceIndex = divNum - 2 // 0..9
            val startBin = sliceIndex * 50
            val dataLen = payload.size - 5
            for (i in 0 until dataLen) {
                val idx = startBin + i
                if (idx in 0 until RAW_BINS) {
                    val v = (payload[5 + i].toInt() and 0xFF).coerceIn(0, 160)
                    raw475[idx] = v / 160f
                }
            }
            if (divNum == divMax) {
                if (lastFullSweepMs > 0L) {
                    val dt = (nowMs - lastFullSweepMs).coerceAtLeast(10L)
                    measuredFps = measuredFps * 0.7f + (1000f / dt) * 0.3f
                }
                lastFullSweepMs = nowMs
            }
            return reconstructSuperResFrame()
        }
        return null
    }

    /**
     * Ingests a compact binary UDP packet from `omnishack_rig_bridge.py`:
     * Header: "OMNI" (4B) + centerMode(1B) + startFreqHz(8B BE) + endFreqHz(8B BE) + numBins(2B BE) + uint8[numBins] (0..160).
     */
    fun ingestBridgeUdpPacket(pkt: ByteArray, nowMs: Long = System.currentTimeMillis()): RfScopeFrame? {
        if (pkt.size < 25) return null
        if (pkt[0] != 'O'.code.toByte() || pkt[1] != 'M'.code.toByte() || pkt[2] != 'N'.code.toByte() || pkt[3] != 'I'.code.toByte()) {
            return null
        }
        val bb = java.nio.ByteBuffer.wrap(pkt).order(java.nio.ByteOrder.BIG_ENDIAN)
        bb.position(4)
        centerMode = bb.get().toInt() != 0
        startFreqHz = bb.long
        endFreqHz = bb.long
        val count = (bb.short.toInt() and 0xFFFF).coerceAtMost(RAW_BINS).coerceAtMost(pkt.size - 23)
        for (i in 0 until count) {
            raw475[i] = ((bb.get().toInt() and 0xFF).coerceIn(0, 160)) / 160f
        }
        if (lastFullSweepMs > 0L) {
            val dt = (nowMs - lastFullSweepMs).coerceAtLeast(10L)
            measuredFps = measuredFps * 0.7f + (1000f / dt) * 0.3f
        }
        lastFullSweepMs = nowMs
        lastSource = "OmniShack Bridge UDP"
        return reconstructSuperResFrame()
    }

    /** Generates a realistic live 475-bin HF band spectrum around `centerFreqHz` for simulator/preview mode. */
    fun synthesizeSimulatedSweep(centerFreqHz: Long, spanKhz: Int, tick: Long): RfScopeFrame {
        val halfSpanHz = (spanKhz * 1_000L) / 2L
        startFreqHz = (centerFreqHz - halfSpanHz).coerceAtLeast(100_000L)
        endFreqHz = centerFreqHz + halfSpanHz
        centerMode = true
        lastSource = "Simulador RF Scope (${spanKhz} kHz)"
        measuredFps = 25.0f

        for (i in 0 until RAW_BINS) {
            val norm = i.toDouble() / RAW_BINS
            val noiseFloor = 0.14 + 0.04 * sin(norm * 53.0 + tick * 0.17) + (Math.random() - 0.5) * 0.05
            // 4 realistic ham signals (SSB phone + CW carrier + FT8 cluster + strong beacon)
            val s1 = 0.55 * gaussian(norm, 0.22, 0.014) * (0.85 + 0.15 * sin(tick * 0.35 + i))
            val s2 = 0.72 * gaussian(norm, 0.48, 0.005) // strong CW/carrier near center
            val s3 = 0.48 * gaussian(norm, 0.67, 0.022) * (0.7 + 0.3 * sin(tick * 0.5 + i * 0.4))
            val s4 = 0.62 * gaussian(norm, 0.84, 0.009)
            raw475[i] = (noiseFloor + s1 + s2 + s3 + s4).toFloat().coerceIn(0f, 1f)
        }
        return reconstructSuperResFrame()
    }

    /**
     * Super-Resolution Catmull-Rom Cubic Upsampling (475 -> 1024 cols) + Auto-Contrast Gamma + Temporal Blending.
     */
    fun reconstructSuperResFrame(contrastGamma: Float = 0.88f): RfScopeFrame {
        // Estimate 15th-percentile noise floor for dynamic contrast stretch
        var floorSum = 0f
        for (i in raw475.indices step 4) floorSum += raw475[i]
        val avg = floorSum / (RAW_BINS / 4)
        val floor = (avg * 0.55f).coerceIn(0.02f, 0.35f)
        val scale = 1f / (1f - floor).coerceAtLeast(0.25f)

        val ratio = (RAW_BINS - 1).toFloat() / (outputWidth - 1).coerceAtLeast(1)
        for (x in 0 until outputWidth) {
            val srcPos = x * ratio
            val i1 = srcPos.toInt().coerceIn(0, RAW_BINS - 1)
            val t = srcPos - i1
            val p0 = raw475[(i1 - 1).coerceAtLeast(0)]
            val p1 = raw475[i1]
            val p2 = raw475[(i1 + 1).coerceAtMost(RAW_BINS - 1)]
            val p3 = raw475[(i1 + 2).coerceAtMost(RAW_BINS - 1)]

            // Catmull-Rom cubic interpolation
            val t2 = t * t
            val t3 = t2 * t
            val interp = 0.5f * (
                (2f * p1) +
                    (-p0 + p2) * t +
                    (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
                    (-p0 + 3f * p1 - 3f * p2 + p3) * t3
                )
            val stretched = ((interp - floor) * scale).coerceIn(0f, 1f)
            val gammaCorrected = stretched.toDouble().pow(contrastGamma.toDouble()).toFloat()

            // Fast-attack / smooth-release temporal blending for silky 60/120 Hz display
            val prev = smoothedOut[x]
            smoothedOut[x] = if (gammaCorrected > prev) prev * 0.35f + gammaCorrected * 0.65f else prev * 0.72f + gammaCorrected * 0.28f
            val prevPk = peakOut[x]
            peakOut[x] = if (smoothedOut[x] >= prevPk) smoothedOut[x] else (prevPk - 0.005f).coerceAtLeast(smoothedOut[x])
        }

        return RfScopeFrame(
            centerMode = centerMode,
            startFreqHz = startFreqHz,
            endFreqHz = endFreqHz,
            rawBins475 = raw475.copyOf(),
            superResBins = smoothedOut.copyOf(),
            peakHoldBins = peakOut.copyOf(),
            sweepRateFps = measuredFps,
            sourceLabel = lastSource
        )
    }

    private fun gaussian(x: Double, mu: Double, sigma: Double): Double {
        val z = (x - mu) / sigma
        return kotlin.math.exp(-0.5 * z * z)
    }

    private fun bcdToInt(b: Byte): Int {
        val v = b.toInt() and 0xFF
        return ((v ushr 4) and 0x0F) * 10 + (v and 0x0F)
    }

    companion object {
        const val RAW_BINS = 475
    }
}

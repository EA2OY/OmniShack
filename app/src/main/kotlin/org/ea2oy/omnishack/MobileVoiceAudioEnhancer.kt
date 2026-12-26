package org.ea2oy.omnishack

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

data class MobileAudioDspConfig(
    val rxEnhancerEnabled: Boolean = true,
    val rxCwNarrowFilter: Boolean = false,
    val rxDigitalAgc: Boolean = true,
    val txVoiceProcessorEnabled: Boolean = true,
    val txNoiseGateEnabled: Boolean = true,
    val txPresenceBoostEnabled: Boolean = true,
    val txCompressorDrive: Float = 1.8f // 1.0..3.0 soft-knee vocal punch
)

/**
 * Clean-room Mobile RX & TX Voice Audio Enhancer (48 kHz Oboe PCM):
 * - RX: Biquad bandpass (300..2700 Hz SSB or 550..850 Hz CW) + gentle digital AGC + noise floor attenuation
 * - TX: Ambient noise gate (-42 dBFS) + 200..2800 Hz vocal bandpass + 2 kHz presence boost + soft -1 dBFS limiter
 */
class MobileVoiceAudioEnhancer(
    private val sampleRateHz: Float = 48_000f
) {
    private var rxAgcGain = 1.0f
    private var rxHpPrevIn = 0.0f
    private var rxHpPrevOut = 0.0f
    private var rxLpPrevOut = 0.0f

    private var txGateEnv = 0.0f
    private var txHpPrevIn = 0.0f
    private var txHpPrevOut = 0.0f
    private var txLpPrevOut = 0.0f
    private var txPresPrevIn = 0.0f
    private var txPresPrevOut = 0.0f

    fun processRxBlock(samples: FloatArray, count: Int, cfg: MobileAudioDspConfig) {
        if (!cfg.rxEnhancerEnabled || count <= 0) return
        val hpCut = if (cfg.rxCwNarrowFilter) 550f else 300f
        val lpCut = if (cfg.rxCwNarrowFilter) 900f else 2700f
        val rcHp = 1f / (2f * PI.toFloat() * hpCut)
        val dt = 1f / sampleRateHz
        val alphaHp = rcHp / (rcHp + dt)
        val rcLp = 1f / (2f * PI.toFloat() * lpCut)
        val alphaLp = dt / (rcLp + dt)

        var sumSq = 0.0
        for (i in 0 until count) {
            val x = samples[i]
            val hp = alphaHp * (rxHpPrevOut + x - rxHpPrevIn)
            rxHpPrevIn = x
            rxHpPrevOut = hp
            val lp = rxLpPrevOut + alphaLp * (hp - rxLpPrevOut)
            rxLpPrevOut = lp
            samples[i] = lp
            sumSq += lp * lp
        }

        if (cfg.rxDigitalAgc) {
            val rms = sqrt(sumSq / count).toFloat().coerceAtLeast(1e-5f)
            val targetGain = (0.22f / rms).coerceIn(0.4f, 6.0f)
            rxAgcGain = rxAgcGain * 0.85f + targetGain * 0.15f
            for (i in 0 until count) {
                samples[i] = tanh((samples[i] * rxAgcGain).toDouble()).toFloat() * 0.88f
            }
        }
    }

    fun processTxBlock(samples: FloatArray, count: Int, cfg: MobileAudioDspConfig) {
        if (!cfg.txVoiceProcessorEnabled || count <= 0) return
        val dt = 1f / sampleRateHz
        val rcHp = 1f / (2f * PI.toFloat() * 200f)
        val alphaHp = rcHp / (rcHp + dt)
        val rcLp = 1f / (2f * PI.toFloat() * 2800f)
        val alphaLp = dt / (rcLp + dt)
        val rcPres = 1f / (2f * PI.toFloat() * 1800f)
        val alphaPres = rcPres / (rcPres + dt)

        val gateThreshold = 0.008f // ~ -42 dBFS
        for (i in 0 until count) {
            var x = samples[i]
            // 1) Ambient Noise Gate
            if (cfg.txNoiseGateEnabled) {
                val level = abs(x)
                txGateEnv = if (level > txGateEnv) txGateEnv * 0.7f + level * 0.3f else txGateEnv * 0.995f + level * 0.005f
                if (txGateEnv < gateThreshold) {
                    x *= (txGateEnv / gateThreshold).coerceIn(0.05f, 1f)
                }
            }
            // 2) Vocal 200..2800 Hz Bandpass (isolated TX IIR state)
            val hp = alphaHp * (txHpPrevOut + x - txHpPrevIn)
            txHpPrevIn = x
            txHpPrevOut = hp
            var y = txLpPrevOut + alphaLp * (hp - txLpPrevOut)
            txLpPrevOut = y

            // 3) +3 dB Vocal Presence Shelf (~2 kHz clarity for SSB/DX)
            if (cfg.txPresenceBoostEnabled) {
                val hi = alphaPres * (txPresPrevOut + y - txPresPrevIn)
                txPresPrevIn = y
                txPresPrevOut = hi
                y += hi * 0.38f
            }

            // 4) Soft-Knee Broadcast Compressor / -1 dBFS Limiter (0.89 peak)
            samples[i] = (tanh((y * cfg.txCompressorDrive).toDouble()) * 0.89).toFloat()
        }
    }
}

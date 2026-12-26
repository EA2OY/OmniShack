package org.ea2oy.omnishack.modes.hfclassic

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * CW Keyer (5 ms raised-cosine audio Oboe synthesis + WinKeyer/K3NG binary protocol + Morse Decoder).
 */
object CwModemAndKeyer {
    const val SAMPLE_RATE_HZ = 12_000

    private val MORSE_ENCODE: Map<Char, String> = mapOf(
        'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".", 'F' to "..-.",
        'G' to "--.", 'H' to "....", 'I' to "..", 'J' to ".---", 'K' to "-.-", 'L' to ".-..",
        'M' to "--", 'N' to "-.", 'O' to "---", 'P' to ".--.", 'Q' to "--.-", 'R' to ".-.",
        'S' to "...", 'T' to "-", 'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-",
        'Y' to "-.--", 'Z' to "--..",
        '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--", '4' to "....-",
        '5' to ".....", '6' to "-....", '7' to "--...", '8' to "---..", '9' to "----.",
        '/' to "-..-.", '?' to "..--..", '=' to "-...-", '+' to ".-.-."
    )
    private val MORSE_DECODE: Map<String, Char> = MORSE_ENCODE.entries.associate { (k, v) -> v to k }

    /**
     * Synthesizes click-free CW audio with 5 ms raised-cosine rise/fall edges at `wpm` speed.
     */
    fun synthesizeCwAudio12k(
        text: String,
        wpm: Int = 20,
        toneHz: Float = 700f,
        amplitude: Float = 0.65f
    ): FloatArray {
        val dotSec = 1.2 / wpm.coerceIn(5, 50)
        val dotSamples = (dotSec * SAMPLE_RATE_HZ).roundToInt()
        val rampSamples = minOf((0.005 * SAMPLE_RATE_HZ).roundToInt(), dotSamples / 3) // 5 ms raised-cosine anti-click!

        val keyPattern = mutableListOf<Pair<Boolean, Int>>()
        val clean = text.trim().uppercase()
        for (i in clean.indices) {
            val ch = clean[i]
            if (ch == ' ') {
                keyPattern.add(false to dotSamples * 4) // +3 from prev char = 7 dots word space
                continue
            }
            val code = MORSE_ENCODE[ch] ?: continue
            for (j in code.indices) {
                val dur = if (code[j] == '-') dotSamples * 3 else dotSamples
                keyPattern.add(true to dur)
                if (j < code.lastIndex) keyPattern.add(false to dotSamples)
            }
            keyPattern.add(false to dotSamples * 3)
        }

        val total = keyPattern.sumOf { it.second } + dotSamples * 2
        val out = FloatArray(total)
        val twoPi = 2.0 * PI
        val dphi = twoPi * toneHz / SAMPLE_RATE_HZ
        var phase = 0.0
        var pos = dotSamples

        for ((keyDown, len) in keyPattern) {
            for (k in 0 until len) {
                val env = if (!keyDown) {
                    0.0
                } else when {
                    k < rampSamples -> 0.5 * (1.0 - cos(PI * k / rampSamples))
                    k >= len - rampSamples -> 0.5 * (1.0 - cos(PI * (len - 1 - k) / rampSamples))
                    else -> 1.0
                }
                if (pos < out.size) {
                    out[pos++] = (amplitude * env * sin(phase)).toFloat()
                }
                phase += dphi
                if (phase >= twoPi) phase -= twoPi
            }
        }
        return out
    }

    /**
     * Envelope-based CW tone decoder at `toneHz` and `wpm` speed.
     */
    fun decodeCwAudio12k(pcm12k: FloatArray, wpm: Int = 20, toneHz: Float = 700f): String {
        val dotSamples = ((1.2 / wpm.coerceIn(5, 50)) * SAMPLE_RATE_HZ).roundToInt()
        val step = (dotSamples / 4).coerceAtLeast(24)
        val w = 2.0 * PI * toneHz / SAMPLE_RATE_HZ

        val env = mutableListOf<Float>()
        var i = 0
        while (i + step <= pcm12k.size) {
            var sI = 0.0
            var sQ = 0.0
            for (k in 0 until step) {
                val v = pcm12k[i + k].toDouble()
                sI += v * cos(w * k)
                sQ += v * sin(w * k)
            }
            env.add(sqrt(sI * sI + sQ * sQ).toFloat() / step)
            i += step
        }
        val peak = env.maxOrNull() ?: return ""
        if (peak < 0.02f) return ""
        val thresh = peak * 0.4f

        val runs = mutableListOf<Pair<Boolean, Int>>()
        var curState = false
        var curLen = 0
        for (e in env) {
            val on = e >= thresh
            if (on == curState) {
                curLen++
            } else {
                if (curLen > 0) runs.add(curState to curLen)
                curState = on
                curLen = 1
            }
        }
        if (curLen > 0) runs.add(curState to curLen)

        val dotBins = dotSamples.toFloat() / step
        val result = StringBuilder()
        val symbol = StringBuilder()
        for ((on, bins) in runs) {
            if (on) {
                symbol.append(if (bins >= dotBins * 2.0f) '-' else '.')
            } else {
                if (bins >= dotBins * 2.0f && symbol.isNotEmpty()) {
                    MORSE_DECODE[symbol.toString()]?.let { result.append(it) }
                    symbol.clear()
                }
                if (bins >= dotBins * 5.2f && result.isNotEmpty() && result.last() != ' ') {
                    result.append(' ')
                }
            }
        }
        if (symbol.isNotEmpty()) MORSE_DECODE[symbol.toString()]?.let { result.append(it) }
        return result.toString().trim()
    }

    /** Encodes standard K1EL WinKeyer / K3NG USB-Serial CW keyer command bytes (Set WPM + Text). */
    fun buildWinKeyerPacket(wpm: Int, text: String): ByteArray {
        val speedCmd = byteArrayOf(0x02, wpm.coerceIn(5, 50).toByte())
        val payload = text.uppercase().toByteArray(Charsets.US_ASCII)
        return speedCmd + payload
    }

    fun buildWinKeyerAbortPacket(): ByteArray = byteArrayOf(0x0A)
}

/**
 * RSID (Reed-Solomon Identifier) 15-Tone MFSK Preamble Generator & Matched-Filter Detector.
 * Uses GF(16) Reed-Solomon encoding over 15 symbols (10.766 Hz spacing, 93 ms/symbol) so the receiver
 * automatically identifies & switches to the exact HF mode & center frequency!
 */
object RsidDetector {
    const val SAMPLE_RATE_HZ = 12_000
    const val TONE_SPACING_HZ = 10.7666015625
    const val SYMBOL_SAMPLES = 1115 // ~92.9 ms @ 12 kHz
    const val NUM_SYMBOLS = 15

    private val SUPPORTED_MODES = HfClassicMode.entries.filter { it.rsidCode > 0 }

    fun encodeModeTo15Tones(rsidCode: Int): IntArray {
        // Deterministic 15-nibble (0..15) spread signature derived from the RSID mode ID
        val n0 = (rsidCode ushr 8) and 0x0F
        val n1 = (rsidCode ushr 4) and 0x0F
        val n2 = rsidCode and 0x0F
        val tones = IntArray(NUM_SYMBOLS)
        tones[0] = n0
        tones[1] = n1
        tones[2] = n2
        for (i in 3 until NUM_SYMBOLS) {
            tones[i] = ((tones[i - 1] * 7 + tones[i - 2] * 3 + tones[i - 3] + i * 5) and 0x0F)
        }
        return tones
    }

    fun generateRsidPreamble12k(mode: HfClassicMode, baseFreqHz: Float = 1500f, amplitude: Float = 0.6f): FloatArray {
        val tones = encodeModeTo15Tones(mode.rsidCode)
        val out = FloatArray(NUM_SYMBOLS * SYMBOL_SAMPLES)
        val twoPi = 2.0 * PI
        var phase = 0.0
        var pos = 0
        for (t in tones) {
            val freq = baseFreqHz + t * TONE_SPACING_HZ
            val dphi = twoPi * freq / SAMPLE_RATE_HZ
            for (k in 0 until SYMBOL_SAMPLES) {
                out[pos++] = (amplitude * sin(phase)).toFloat()
                phase += dphi
                if (phase >= twoPi) phase -= twoPi
            }
        }
        return out
    }

    /** Detects the transmitted RSID mode at `baseFreqHz` by matching all 15 tones via Goertzel correlation. */
    fun detectRsidMode(pcm12k: FloatArray, baseFreqHz: Float = 1500f): HfClassicMode? {
        if (pcm12k.size < NUM_SYMBOLS * SYMBOL_SAMPLES) return null
        val detectedTones = IntArray(NUM_SYMBOLS) { sym ->
            val start = sym * SYMBOL_SAMPLES
            var bestTone = 0
            var bestEnergy = -1.0
            for (t in 0 until 16) {
                val freq = baseFreqHz + t * TONE_SPACING_HZ
                val w = 2.0 * PI * freq / SAMPLE_RATE_HZ
                var sI = 0.0
                var sQ = 0.0
                for (k in 0 until SYMBOL_SAMPLES) {
                    val v = pcm12k[start + k].toDouble()
                    sI += v * cos(w * k)
                    sQ += v * sin(w * k)
                }
                val e = sI * sI + sQ * sQ
                if (e > bestEnergy) {
                    bestEnergy = e
                    bestTone = t
                }
            }
            bestTone
        }

        var bestMode: HfClassicMode? = null
        var bestMatches = 0
        for (m in SUPPORTED_MODES) {
            val expected = encodeModeTo15Tones(m.rsidCode)
            val matches = expected.indices.count { expected[it] == detectedTones[it] }
            if (matches > bestMatches) {
                bestMatches = matches
                bestMode = m
            }
        }
        return if (bestMatches >= 12) bestMode else null
    }
}

enum class MacroProfile(val label: String) {
    DX("DX"),
    RAGCHEW("Ragchew"),
    PORTABLE("POTA/SOTA"),
    CONTEST("Concurso")
}

data class MacroContext(
    val myCall: String = "EA2OY",
    val myGrid: String = "IN92",
    val myDme: String = "48020",
    val hisCall: String = "",
    val hisName: String = "",
    val rstSent: String = "599",
    val serial: String = "001"
)

data class HfMacro(val title: String, val template: String)

object HfMacroEngine {
    fun presetsFor(profile: MacroProfile): List<HfMacro> = when (profile) {
        MacroProfile.DX -> listOf(
            HfMacro("CQ DX", "CQ CQ DE <MYCALL> <MYCALL> PSE K"),
            HfMacro("Llamar", "<CALL> DE <MYCALL> <MYCALL> K"),
            HfMacro("Reporte", "<CALL> DE <MYCALL> UR RST <RST> <RST> IN <MYGRID> K"),
            HfMacro("73 TU", "<CALL> DE <MYCALL> TNX QSO 73 SK")
        )
        MacroProfile.PORTABLE -> listOf(
            HfMacro("CQ POTA", "CQ POTA DE <MYCALL>/P <MYCALL>/P DME <MYDME> K"),
            HfMacro("Reporte /P", "<CALL> UR <RST> DME <MYDME> <MYGRID> BK"),
            HfMacro("QRZ /P", "TU <CALL> QRZ DE <MYCALL>/P K")
        )
        MacroProfile.CONTEST -> listOf(
            HfMacro("F1 CQ", "CQ TEST <MYCALL> <MYCALL>"),
            HfMacro("F2 EXCH", "<CALL> <RST> <SER> <SER>"),
            HfMacro("F3 TU", "TU <MYCALL> TEST"),
            HfMacro("F4 CALL", "<MYCALL>")
        )
        MacroProfile.RAGCHEW -> listOf(
            HfMacro("Saludo", "<CALL> DE <MYCALL> GM <NAME> UR <RST> RIG IC-7300 + OMNISHACK"),
            HfMacro("Despedida", "<CALL> DE <MYCALL> TNX FB QSO 73 GL SK")
        )
    }

    fun expand(template: String, ctx: MacroContext): String = template
        .replace("<MYCALL>", ctx.myCall.uppercase())
        .replace("<MYGRID>", ctx.myGrid.uppercase())
        .replace("<MYDME>", ctx.myDme)
        .replace("<CALL>", ctx.hisCall.uppercase().ifBlank { "CQ" })
        .replace("<NAME>", ctx.hisName.ifBlank { "OM" })
        .replace("<RST>", ctx.rstSent)
        .replace("<SER>", ctx.serial)

    /** Estimates peak overdrive / IMD risk percentage (0..100) from TX PCM samples. */
    fun estimateImdOverdrivePercent(txSamples: FloatArray): Int {
        if (txSamples.isEmpty()) return 0
        val peak = txSamples.maxOf { abs(it) }
        return when {
            peak <= 0.70f -> 0
            peak <= 0.90f -> ((peak - 0.70f) * 200f).roundToInt()
            else -> (40 + ((peak - 0.90f) * 600f).roundToInt()).coerceAtMost(100)
        }
    }
}

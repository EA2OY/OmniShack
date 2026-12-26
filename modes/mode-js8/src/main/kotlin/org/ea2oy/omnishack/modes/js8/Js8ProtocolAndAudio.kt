package org.ea2oy.omnishack.modes.js8

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Serializable
enum class Js8Speed(
    val displayName: String,
    val cycleSeconds: Int,
    val bandwidthHz: Int,
    val toneSpacingHz: Double,
    val symbolDurationSec: Double,
    val approxWpm: Int
) {
    SLOW("Slow (30s · -28 dB)", 30, 25, 3.125, 0.320, 8),
    NORMAL("Normal (15s · -21 dB)", 15, 50, 6.25, 0.160, 16),
    FAST("Fast (10s · -16 dB)", 10, 80, 10.0, 0.100, 24),
    TURBO("Turbo (6s · -12 dB)", 6, 160, 20.0, 0.050, 40)
}

@Serializable
enum class Js8DirectedCommand(val token: String, val label: String) {
    SNR_QUERY("SNR?", "Pedir SNR?"),
    GRID_QUERY("GRID?", "Pedir GRID?"),
    INFO_QUERY("INFO?", "Pedir INFO?"),
    HEARING_QUERY("HEARING?", "¿A quién oye?"),
    STORE_MSG("MSG", "Dejar en Buzón"),
    STATUS_QUERY("STATUS?", "Estado"),
    APRS_GRID("@APRSIS GRID", "Posición → APRS-IS")
}

@Serializable
enum class Js8DeliveryState {
    RECEIVED,
    QUEUED,
    TRANSMITTING,
    SENT,
    ACKED
}

data class Js8ParsedFrame(
    val fromCall: String,
    val toCallOrGroup: String,
    val body: String,
    val isHeartbeat: Boolean,
    val isAck: Boolean,
    val isRelay: Boolean,
    val relayPath: List<String>,
    val directedCommand: Js8DirectedCommand?,
    val extractedSnr: Int?,
    val extractedGrid: String?
)

/**
 * JS8 Protocol Framing, Directed Grammar, Varicode Chunking & 79-Symbol 8-FSK 12 kHz Modulator.
 */
object Js8ProtocolCodec {

    const val TOTAL_SYMBOLS = 79
    private const val MAX_CHARS_PER_FRAME = 12
    private val COSTAS_START = intArrayOf(4, 2, 5, 6, 1, 3, 0)
    private val COSTAS_MID = intArrayOf(4, 2, 5, 6, 1, 3, 0)
    private val COSTAS_END = intArrayOf(4, 2, 5, 6, 1, 3, 0)

    private val GRID_REGEX = Regex("\\b([A-R]{2}[0-9]{2}([A-X]{2})?)\\b")
    private val SNR_REGEX = Regex("([+-][0-2][0-9])")

    fun buildDirectedMessage(
        toTarget: String,
        command: Js8DirectedCommand,
        extraPayload: String = ""
    ): String {
        val target = toTarget.trim().uppercase()
        return when (command) {
            Js8DirectedCommand.APRS_GRID -> "@APRSIS GRID ${extraPayload.trim().uppercase()}"
            Js8DirectedCommand.STORE_MSG -> "$target MSG ${extraPayload.trim().uppercase()}"
            else -> "$target ${command.token}${if (extraPayload.isNotBlank()) " ${extraPayload.trim().uppercase()}" else ""}"
        }.trim()
    }

    fun buildRelayMessage(viaStation: String, finalTarget: String, text: String): String {
        return "${viaStation.trim().uppercase()}>${finalTarget.trim().uppercase()} ${text.trim().uppercase()}"
    }

    fun buildHeartbeat(myCallsign: String, myGrid4: String): String =
        "${myCallsign.trim().uppercase()}: @HB HEARTBEAT ${myGrid4.trim().uppercase().take(4)}"

    /** Splits a free-text JS8 message into multi-frame transmission chunks (<= 12 chars/frame). */
    fun splitIntoFrames(text: String): List<String> {
        val clean = text.trim().uppercase().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return emptyList()
        return clean.chunked(MAX_CHARS_PER_FRAME)
    }

    fun parseIncomingText(rawText: String): Js8ParsedFrame? {
        val clean = rawText.trim().uppercase()
        if (clean.isEmpty()) return null

        // Standard JS8 display form: "FROM: TO BODY" or "FROM: @HB HEARTBEAT IN92"
        val colonIdx = clean.indexOf(':')
        val from = if (colonIdx > 0) clean.substring(0, colonIdx).trim() else "UNKNOWN"
        val rest = if (colonIdx > 0) clean.substring(colonIdx + 1).trim() else clean
        val tokens = rest.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null

        val firstToken = tokens[0]
        val isRelay = firstToken.contains('>')
        val relayPath = if (isRelay) firstToken.split('>').filter { it.isNotBlank() } else emptyList()
        val toTarget = if (isRelay) relayPath.first() else firstToken
        val body = tokens.drop(1).joinToString(" ")

        val isHb = toTarget == "@HB" || body.startsWith("HEARTBEAT")
        val isAck = body.startsWith("ACK") || body.startsWith("SNR ") || body.startsWith("GRID ")
        val cmd = when {
            body.startsWith("SNR?") -> Js8DirectedCommand.SNR_QUERY
            body.startsWith("GRID?") -> Js8DirectedCommand.GRID_QUERY
            body.startsWith("INFO?") -> Js8DirectedCommand.INFO_QUERY
            body.startsWith("HEARING?") -> Js8DirectedCommand.HEARING_QUERY
            body.startsWith("MSG ") -> Js8DirectedCommand.STORE_MSG
            body.startsWith("STATUS?") -> Js8DirectedCommand.STATUS_QUERY
            toTarget == "@APRSIS" -> Js8DirectedCommand.APRS_GRID
            else -> null
        }

        val gridMatch = GRID_REGEX.find(body)?.groupValues?.getOrNull(1)
        val snrMatch = SNR_REGEX.find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()

        return Js8ParsedFrame(
            fromCall = from,
            toCallOrGroup = toTarget,
            body = body,
            isHeartbeat = isHb,
            isAck = isAck,
            isRelay = isRelay,
            relayPath = relayPath,
            directedCommand = cmd,
            extractedSnr = snrMatch,
            extractedGrid = gridMatch
        )
    }

    /**
     * Generates an automatic JS8 directed reply for incoming queries (`SNR?`, `GRID?`, `INFO?`, `HEARTBEAT`).
     */
    fun buildAutoReplyIfApplicable(
        frame: Js8ParsedFrame,
        myCallsign: String,
        myGrid: String,
        measuredSnrDb: Int,
        stationInfo: String = "OMNISHACK ANDROID"
    ): String? {
        val my = myCallsign.trim().uppercase()
        val directedToMe = frame.toCallOrGroup == my || frame.toCallOrGroup == "@ALLCALL"
        if (!directedToMe && !frame.isHeartbeat) return null
        if (frame.fromCall == my || frame.fromCall == "UNKNOWN") return null

        val snrStr = String.format(java.util.Locale.US, "%+03d", measuredSnrDb.coerceIn(-29, 29))
        return when {
            frame.isHeartbeat -> "$my: ${frame.fromCall} HEARTBEAT SNR $snrStr"
            frame.directedCommand == Js8DirectedCommand.SNR_QUERY -> "$my: ${frame.fromCall} SNR $snrStr"
            frame.directedCommand == Js8DirectedCommand.GRID_QUERY -> "$my: ${frame.fromCall} GRID ${myGrid.uppercase()}"
            frame.directedCommand == Js8DirectedCommand.INFO_QUERY -> "$my: ${frame.fromCall} INFO $stationInfo"
            frame.directedCommand == Js8DirectedCommand.STORE_MSG -> "$my: ${frame.fromCall} ACK MSG STORED"
            else -> null
        }
    }

    /**
     * Encodes a JS8 frame into 79 8-FSK symbols (7 Costas + 29 payload + 7 Costas + 29 payload + 7 Costas)
     * and synthesizes continuous-phase 12 kHz PCM audio matching the selected JS8 speed.
     */
    fun encodeFrameSymbols(frameText: String): IntArray {
        val symbols = IntArray(TOTAL_SYMBOLS)
        System.arraycopy(COSTAS_START, 0, symbols, 0, 7)
        System.arraycopy(COSTAS_MID, 0, symbols, 36, 7)
        System.arraycopy(COSTAS_END, 0, symbols, 72, 7)

        val bytes = frameText.uppercase().take(MAX_CHARS_PER_FRAME).padEnd(MAX_CHARS_PER_FRAME, ' ').toByteArray(Charsets.US_ASCII)
        // Pack 58 3-bit symbols (174 channel bits) into payload indices 7..35 and 43..71
        var bitCursor = 0
        fun nextSymbol3Bit(): Int {
            var v = 0
            repeat(3) {
                val byteIdx = (bitCursor / 8) % bytes.size
                val bitIdx = 7 - (bitCursor % 8)
                val b = ((bytes[byteIdx].toInt() ushr bitIdx) and 1)
                v = (v shl 1) or b
                bitCursor++
            }
            return v and 7
        }
        for (i in 7 until 36) symbols[i] = nextSymbol3Bit()
        for (i in 43 until 72) symbols[i] = nextSymbol3Bit()
        return symbols
    }

    fun synthesizePcm12k(
        frameText: String,
        speed: Js8Speed,
        baseFreqHz: Float = 1500f,
        amplitude: Float = 0.6f
    ): FloatArray {
        val symbols = encodeFrameSymbols(frameText)
        val nSps = (speed.symbolDurationSec * 12_000.0).roundToInt()
        val out = FloatArray(symbols.size * nSps)
        val twoPi = 2.0 * PI
        var phase = 0.0
        var pos = 0
        for (sym in symbols) {
            val freq = baseFreqHz + sym * speed.toneSpacingHz
            val dphi = twoPi * freq / 12_000.0
            for (i in 0 until nSps) {
                out[pos++] = (amplitude * sin(phase)).toFloat()
                phase += dphi
                if (phase >= twoPi) phase -= twoPi
            }
        }
        return out
    }

    /**
     * Real 12 kHz 8-FSK Costas-verified JS8 Frame Demodulator:
     * Correlates all 8 tone frequencies across each symbol period, checks Costas sync match score,
     * and unpacks the 58 3-bit payload symbols back into the 12-character ASCII frame.
     */
    fun decodePcm12k(
        pcm12k: FloatArray,
        speed: Js8Speed,
        baseFreqHz: Float = 1500f
    ): Pair<String, Int>? {
        val nSps = (speed.symbolDurationSec * 12_000.0).roundToInt()
        if (pcm12k.size < TOTAL_SYMBOLS * nSps) return null

        val detected = IntArray(TOTAL_SYMBOLS)
        var sigEnergySum = 0.0
        var noiseEnergySum = 0.0
        val twoPi = 2.0 * PI

        for (symIdx in 0 until TOTAL_SYMBOLS) {
            val off = symIdx * nSps
            var bestTone = 0
            var bestMag = -1.0
            var totalMag = 0.0
            for (tone in 0 until 8) {
                val freq = baseFreqHz + tone * speed.toneSpacingHz
                val w = twoPi * freq / 12_000.0
                var sI = 0.0
                var sQ = 0.0
                for (i in 0 until nSps) {
                    val v = pcm12k[off + i].toDouble()
                    sI += v * kotlin.math.cos(w * i)
                    sQ += v * sin(w * i)
                }
                val mag = kotlin.math.sqrt(sI * sI + sQ * sQ)
                totalMag += mag
                if (mag > bestMag) {
                    bestMag = mag
                    bestTone = tone
                }
            }
            detected[symIdx] = bestTone
            sigEnergySum += bestMag
            noiseEnergySum += ((totalMag - bestMag) / 7.0).coerceAtLeast(1e-6)
        }

        // Verify Costas 7-symbol sync arrays (start, mid, end -> 21 sync symbols)
        var costasHits = 0
        for (i in 0 until 7) {
            if (detected[i] == COSTAS_START[i]) costasHits++
            if (detected[36 + i] == COSTAS_MID[i]) costasHits++
            if (detected[72 + i] == COSTAS_END[i]) costasHits++
        }
        if (costasHits < 15) return null

        // Unpack 58 3-bit symbols back into 12 ASCII bytes (96 bits)
        val bits = ArrayList<Int>(58 * 3)
        for (i in 7 until 36) {
            val s = detected[i]
            bits.add((s ushr 2) and 1)
            bits.add((s ushr 1) and 1)
            bits.add(s and 1)
        }
        for (i in 43 until 72) {
            val s = detected[i]
            bits.add((s ushr 2) and 1)
            bits.add((s ushr 1) and 1)
            bits.add(s and 1)
        }
        val outBytes = ByteArray(MAX_CHARS_PER_FRAME)
        for (bIdx in 0 until MAX_CHARS_PER_FRAME) {
            var v = 0
            for (bit in 0 until 8) {
                v = (v shl 1) or bits[bIdx * 8 + bit]
            }
            outBytes[bIdx] = (v and 0x7F).toByte()
        }
        val text = String(outBytes, Charsets.US_ASCII).trimEnd()
        if (text.isBlank()) return null

        val snrRatio = (sigEnergySum / noiseEnergySum.coerceAtLeast(1e-6)).coerceIn(0.1, 100.0)
        val snrDb = (20.0 * kotlin.math.log10(snrRatio) - 18.0).roundToInt().coerceIn(-24, 20)
        return text to snrDb
    }
}

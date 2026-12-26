package org.ea2oy.omnishack.modes.js8

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.ea2oy.omnishack.core.awards.MaidenheadGrid
import java.util.UUID
import kotlin.math.roundToInt

data class Js8HeardStation(
    val callsign: String,
    val lastSnrDb: Int,
    val audioFreqHz: Float,
    val grid: String? = null,
    val distanceKm: Int? = null,
    val lastHeardUtcMs: Long,
    val speed: Js8Speed
)

data class Js8ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val threadId: String, // Callsign or Group (@ALLCALL, @EMCOMM, @HB)
    val senderCall: String,
    val text: String,
    val isOutgoing: Boolean,
    val snrDb: Int? = null,
    val timestampUtcMs: Long = System.currentTimeMillis(),
    val deliveryState: Js8DeliveryState = Js8DeliveryState.RECEIVED
)

data class Js8InboxEntry(
    val id: String = UUID.randomUUID().toString(),
    val fromCall: String,
    val messageBody: String,
    val receivedUtcMs: Long,
    val read: Boolean = false
)

data class Js8State(
    val myCallsign: String = "EA2OY",
    val myGrid: String = "IN92",
    val speed: Js8Speed = Js8Speed.NORMAL,
    val rxFreqHz: Float = 1500f,
    val autoReplyEnabled: Boolean = true,
    val heartbeatEnabled: Boolean = false,
    val selectedThreadId: String = "@ALLCALL",
    val heardStations: List<Js8HeardStation> = emptyList(),
    val messages: List<Js8ChatMessage> = emptyList(),
    val inbox: List<Js8InboxEntry> = emptyList(),
    val txQueue: List<String> = emptyList()
) {
    val activeThreadMessages: List<Js8ChatMessage>
        get() = messages.filter { it.threadId.equals(selectedThreadId, ignoreCase = true) }

    val unreadInboxCount: Int
        get() = inbox.count { !it.read }
}

/**
 * Stateful JS8 Session Controller managing Heard stations, modern chat threads,
 * Store-and-Forward Inbox, directed auto-replies, and TX frame queue.
 */
class Js8SessionController {
    private val _state = MutableStateFlow(Js8State())
    val state: StateFlow<Js8State> = _state.asStateFlow()

    private val rxLock = Any()
    private var rxAccum = FloatArray(12_000 * 16)
    private var rxFill = 0

    fun setRxFreqHz(freqHz: Float) {
        _state.update { it.copy(rxFreqHz = freqHz.coerceIn(200f, 3000f)) }
    }

    /**
     * Feeds live 12 kHz Oboe RX PCM into the JS8 8-FSK Costas-verified demodulator window (P0-01).
     */
    fun feedRxPcm12k(samples12k: FloatArray) {
        if (samples12k.isEmpty()) return
        val cur = _state.value
        val nSps = (cur.speed.symbolDurationSec * 12_000.0).roundToInt().coerceAtLeast(1)
        val needed = Js8ProtocolCodec.TOTAL_SYMBOLS * nSps
        var snapshot: FloatArray? = null
        synchronized(rxLock) {
            if (rxAccum.size < needed) {
                rxAccum = FloatArray(needed)
                rxFill = 0
            }
            val space = needed - rxFill
            val copy = minOf(samples12k.size, space)
            if (copy > 0) {
                System.arraycopy(samples12k, 0, rxAccum, rxFill, copy)
                rxFill += copy
            }
            if (rxFill >= needed) {
                snapshot = rxAccum.copyOf(needed)
                rxFill = 0
            }
        }
        snapshot?.let { buf ->
            val decoded = Js8ProtocolCodec.decodePcm12k(buf, cur.speed, cur.rxFreqHz)
            if (decoded != null) {
                val (text, snrDb) = decoded
                if (text.isNotBlank()) {
                    onFrameDecoded(text, snrDb, cur.rxFreqHz, System.currentTimeMillis())
                }
            }
        }
    }

    fun updateStation(callsign: String, grid: String) {
        _state.update { it.copy(myCallsign = callsign.trim().uppercase(), myGrid = grid.trim().uppercase()) }
    }

    fun setSpeed(speed: Js8Speed) {
        _state.update { it.copy(speed = speed) }
    }

    fun selectThread(threadId: String) {
        _state.update { it.copy(selectedThreadId = threadId.trim().uppercase()) }
    }

    fun toggleAutoReply(enabled: Boolean) {
        _state.update { it.copy(autoReplyEnabled = enabled) }
    }

    fun toggleHeartbeat(enabled: Boolean) {
        _state.update { it.copy(heartbeatEnabled = enabled) }
    }

    fun sendChatMessage(threadId: String, text: String, utcMs: Long = System.currentTimeMillis()): List<String> {
        val target = threadId.trim().uppercase()
        val frames = Js8ProtocolCodec.splitIntoFrames("$target $text")
        if (frames.isEmpty()) return emptyList()
        val msg = Js8ChatMessage(
            threadId = target,
            senderCall = _state.value.myCallsign,
            text = text.trim().uppercase(),
            isOutgoing = true,
            timestampUtcMs = utcMs,
            deliveryState = Js8DeliveryState.QUEUED
        )
        _state.update { cur ->
            cur.copy(
                selectedThreadId = target,
                messages = (cur.messages + msg).takeLast(200),
                txQueue = cur.txQueue + frames
            )
        }
        return frames
    }

    fun sendDirectedAction(target: String, command: Js8DirectedCommand, extra: String = ""): List<String> {
        val full = Js8ProtocolCodec.buildDirectedMessage(target, command, extra)
        val thread = if (command == Js8DirectedCommand.APRS_GRID) "@APRSIS" else target.uppercase()
        return sendChatMessage(thread, full.removePrefix("$thread "))
    }

    fun sendHeartbeatNow(): String {
        val cur = _state.value
        val hb = Js8ProtocolCodec.buildHeartbeat(cur.myCallsign, cur.myGrid)
        _state.update { it.copy(txQueue = it.txQueue + Js8ProtocolCodec.splitIntoFrames(hb)) }
        return hb
    }

    /**
     * Ingests a decoded JS8 transmission, updates Heard list, routes to chat thread & Store-and-Forward Inbox,
     * and enqueues an automatic reply if auto-reply is enabled.
     */
    fun onFrameDecoded(
        rawText: String,
        snrDb: Int,
        audioFreqHz: Float,
        utcMs: Long = System.currentTimeMillis()
    ): String? {
        val parsed = Js8ProtocolCodec.parseIncomingText(rawText) ?: return null
        val cur = _state.value

        val distKm = parsed.extractedGrid?.let {
            MaidenheadGrid.calculatePathBetweenGrids(cur.myGrid, it)?.distanceKm?.roundToInt()
        }

        val updatedHeard = (cur.heardStations.filterNot { it.callsign == parsed.fromCall } + Js8HeardStation(
            callsign = parsed.fromCall,
            lastSnrDb = snrDb,
            audioFreqHz = audioFreqHz,
            grid = parsed.extractedGrid ?: cur.heardStations.firstOrNull { it.callsign == parsed.fromCall }?.grid,
            distanceKm = distKm ?: cur.heardStations.firstOrNull { it.callsign == parsed.fromCall }?.distanceKm,
            lastHeardUtcMs = utcMs,
            speed = cur.speed
        )).sortedByDescending { it.lastHeardUtcMs }

        val threadId = when {
            parsed.toCallOrGroup.startsWith("@") -> parsed.toCallOrGroup
            parsed.toCallOrGroup == cur.myCallsign -> parsed.fromCall
            else -> parsed.fromCall
        }

        val incomingMsg = Js8ChatMessage(
            threadId = threadId,
            senderCall = parsed.fromCall,
            text = parsed.body.ifBlank { rawText },
            isOutgoing = false,
            snrDb = snrDb,
            timestampUtcMs = utcMs,
            deliveryState = Js8DeliveryState.RECEIVED
        )

        val newInbox = if (parsed.directedCommand == Js8DirectedCommand.STORE_MSG && parsed.toCallOrGroup == cur.myCallsign) {
            cur.inbox + Js8InboxEntry(
                fromCall = parsed.fromCall,
                messageBody = parsed.body.removePrefix("MSG ").trim(),
                receivedUtcMs = utcMs
            )
        } else cur.inbox

        val autoReply = if (cur.autoReplyEnabled) {
            Js8ProtocolCodec.buildAutoReplyIfApplicable(parsed, cur.myCallsign, cur.myGrid, snrDb)
        } else null

        _state.update {
            it.copy(
                heardStations = updatedHeard,
                messages = (it.messages + incomingMsg).takeLast(200),
                inbox = newInbox,
                txQueue = if (autoReply != null) it.txQueue + Js8ProtocolCodec.splitIntoFrames(autoReply) else it.txQueue
            )
        }
        return autoReply
    }

    fun markInboxRead(id: String) {
        _state.update { cur ->
            cur.copy(inbox = cur.inbox.map { if (it.id == id) it.copy(read = true) else it })
        }
    }

    fun injectSimulatedActivity() {
        val now = System.currentTimeMillis()
        onFrameDecoded("F5ABC: @HB HEARTBEAT JN18", -11, 1240f, now - 4000L)
        onFrameDecoded("DL1XYZ: ${state.value.myCallsign} SNR?", -8, 1520f, now - 2000L)
        onFrameDecoded("G4QRS: ${state.value.myCallsign} MSG QRV ON 40M TONIGHT 73", -14, 1810f, now)
    }
}

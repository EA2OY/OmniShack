package org.ea2oy.omnishack.modes.ft

import org.ea2oy.omnishack.core.model.Band
import org.ea2oy.omnishack.core.model.ModeId
import org.ea2oy.omnishack.core.model.QsoRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * Deterministic, hijack-proof FT8 / FT4 / FT2 Auto-Sequencer implementing:
 * - QSO Lock (Candado de QSO): never abandons an in-progress QSO when another caller breaks in
 * - Pile-up Queue (MSHV style): queues additional callers and works them sequentially after 73/RR73
 * - Wait & Pounce (WSJT-X Improved style): waits until target DX sends RR73/73, then immediately calls
 * - Free TX slot picker (JTDX style): finds quietest audio frequency between 400..2700 Hz.
 */
class FtAutoSequencer {

    data class SequenceResult(
        val newState: FtModeState,
        val committedQso: QsoRecord? = null
    )

    fun startCq(state: FtModeState, modifier: String? = null): FtModeState {
        val cqHead = if (modifier.isNullOrBlank()) "CQ" else "CQ ${modifier.uppercase().take(4)}"
        val msg = "$cqHead ${state.myCallsign} ${state.myGrid.take(4)}"
        return state.copy(
            qsoPhase = FtQsoPhase.CALLING_CQ,
            activePartnerCall = null,
            activePartnerGrid = null,
            sentReport = null,
            rcvdReport = null,
            pendingTxMessage = msg,
            txEnabled = true,
            waitAndPounceTarget = null
        )
    }

    fun callStation(state: FtModeState, callsign: String, audioFreqHz: Float, grid: String? = null): FtModeState {
        val cleanCall = callsign.trim().uppercase()
        val txFreq = if (state.holdTxFreq) state.txFreqHz else audioFreqHz
        return state.copy(
            qsoPhase = FtQsoPhase.CALLING_STATION,
            activePartnerCall = cleanCall,
            activePartnerGrid = grid,
            sentReport = null,
            rcvdReport = null,
            rxFreqHz = audioFreqHz,
            txFreqHz = txFreq,
            pendingTxMessage = "$cleanCall ${state.myCallsign} ${state.myGrid.take(4)}",
            txEnabled = true,
            waitAndPounceTarget = null
        )
    }

    fun armWaitAndPounce(state: FtModeState, targetCall: String, audioFreqHz: Float): FtModeState {
        return state.copy(
            waitAndPounceTarget = targetCall.trim().uppercase(),
            rxFreqHz = audioFreqHz,
            txEnabled = false
        )
    }

    fun enqueuePileupCaller(state: FtModeState, entry: FtPileupEntry): FtModeState {
        if (state.pileupQueue.any { it.callsign == entry.callsign } || state.activePartnerCall == entry.callsign) {
            return state
        }
        return state.copy(pileupQueue = state.pileupQueue + entry)
    }

    fun onCycleDecoded(
        state: FtModeState,
        newMessages: List<FtDecodedMessage>,
        dialFreqHz: Long,
        utcMillis: Long
    ): SequenceResult {
        var cur = state
        var committed: QsoRecord? = null
        val myCall = cur.myCallsign.uppercase()

        // 1. Check Wait & Pounce trigger first
        val wnpTarget = cur.waitAndPounceTarget
        if (wnpTarget != null) {
            val targetFinishing = newMessages.firstOrNull {
                it.callerCallsign.equals(wnpTarget, ignoreCase = true) &&
                    (it.gridOrReport == "RR73" || it.gridOrReport == "73" || it.isCq)
            }
            if (targetFinishing != null) {
                cur = callStation(cur, wnpTarget, targetFinishing.audioFreqHz, null)
                return SequenceResult(cur, null)
            }
        }

        // 2. Filter messages addressed to us
        val directed = newMessages.filter { it.targetCallsign.equals(myCall, ignoreCase = true) }
        if (directed.isEmpty()) return SequenceResult(cur, null)

        // 3. Respect QSO Lock: if locked in an active QSO, prioritize ONLY our active partner;
        //    push any other callers cleanly into the Pile-up Queue instead of hijacking!
        val partner = cur.activePartnerCall
        val isBusyInQso = partner != null &&
            cur.qsoPhase in setOf(FtQsoPhase.CALLING_STATION, FtQsoPhase.SENT_REPORT, FtQsoPhase.SENT_R_REPORT)

        if (isBusyInQso && cur.qsoLockEnabled) {
            for (other in directed) {
                val otherCall = other.callerCallsign ?: continue
                if (!otherCall.equals(partner, ignoreCase = true)) {
                    cur = enqueuePileupCaller(
                        cur,
                        FtPileupEntry(otherCall, other.audioFreqHz, other.gridOrReport, other.snrDb)
                    )
                }
            }
        }

        val matchingMsg = if (isBusyInQso && cur.qsoLockEnabled) {
            directed.firstOrNull { it.callerCallsign.equals(partner, ignoreCase = true) }
        } else {
            directed.firstOrNull { it.callerCallsign.equals(partner, ignoreCase = true) } ?: directed.firstOrNull()
        } ?: return SequenceResult(cur, null)

        val caller = matchingMsg.callerCallsign ?: return SequenceResult(cur, null)
        val payload = matchingMsg.gridOrReport?.uppercase().orEmpty()
        val mySnrStr = formatSnr(matchingMsg.snrDb)

        when {
            // Caller answered our CQ with their Grid (e.g. "EA2OY DL1ABC JO31") -> Send SNR Report
            isGridSquare(payload) -> {
                val txFreq = if (cur.holdTxFreq) cur.txFreqHz else matchingMsg.audioFreqHz
                cur = cur.copy(
                    qsoPhase = FtQsoPhase.SENT_REPORT,
                    activePartnerCall = caller,
                    activePartnerGrid = payload,
                    sentReport = mySnrStr,
                    rxFreqHz = matchingMsg.audioFreqHz,
                    txFreqHz = txFreq,
                    pendingTxMessage = "$caller $myCall $mySnrStr",
                    txEnabled = true
                )
            }

            // Caller sent us our SNR report (e.g. "-09") -> Send "R-xx"
            isPlainReport(payload) -> {
                cur = cur.copy(
                    qsoPhase = FtQsoPhase.SENT_R_REPORT,
                    activePartnerCall = caller,
                    rcvdReport = payload,
                    sentReport = cur.sentReport ?: mySnrStr,
                    pendingTxMessage = "$caller $myCall R${cur.sentReport ?: mySnrStr}",
                    txEnabled = true
                )
            }

            // Caller sent "R-09" -> Send "RR73" and COMMIT QSO!
            isRReport(payload) -> {
                val cleanRcvd = payload.removePrefix("R")
                committed = buildQsoRecord(cur, caller, cleanRcvd, cur.sentReport ?: mySnrStr, dialFreqHz, utcMillis)
                cur = cur.copy(
                    qsoPhase = FtQsoPhase.SENT_RR73,
                    activePartnerCall = caller,
                    rcvdReport = cleanRcvd,
                    pendingTxMessage = "$caller $myCall RR73",
                    txEnabled = true,
                    lastCommittedQsoSummary = "$caller (${cur.activeMode.displayName} ${Band.fromFrequencyHz(dialFreqHz)?.adifName ?: ""})"
                )
            }

            // Caller sent "RR73" or "RRR" -> Send "73", COMMIT QSO (if not already) and advance queue!
            payload == "RR73" || payload == "RRR" -> {
                if (cur.qsoPhase != FtQsoPhase.SENT_RR73 && cur.qsoPhase != FtQsoPhase.COMPLETED) {
                    committed = buildQsoRecord(cur, caller, cur.rcvdReport ?: mySnrStr, cur.sentReport ?: mySnrStr, dialFreqHz, utcMillis)
                }
                cur = cur.copy(
                    qsoPhase = FtQsoPhase.COMPLETED,
                    pendingTxMessage = "$caller $myCall 73",
                    txEnabled = true,
                    lastCommittedQsoSummary = "$caller (${cur.activeMode.displayName})"
                )
            }

            // Caller sent final "73" -> Finish QSO and pop next caller from Pile-up Queue (if any)
            payload == "73" -> {
                if (cur.pileupQueue.isNotEmpty()) {
                    val next = cur.pileupQueue.first()
                    val remaining = cur.pileupQueue.drop(1)
                    val snrNext = formatSnr(next.snrDb)
                    cur = cur.copy(
                        qsoPhase = FtQsoPhase.SENT_REPORT,
                        activePartnerCall = next.callsign,
                        activePartnerGrid = next.grid,
                        sentReport = snrNext,
                        rcvdReport = null,
                        rxFreqHz = next.audioFreqHz,
                        pileupQueue = remaining,
                        pendingTxMessage = "${next.callsign} $myCall $snrNext",
                        txEnabled = true
                    )
                } else {
                    cur = cur.copy(
                        qsoPhase = FtQsoPhase.IDLE,
                        activePartnerCall = null,
                        txEnabled = false
                    )
                }
            }
        }

        return SequenceResult(cur, committed)
    }

    /**
     * Picks the quietest TX audio frequency in [400..2600 Hz] farthest from recent active signals.
     */
    fun findBestFreeTxFrequency(decodes: List<FtDecodedMessage>, minHz: Float = 400f, maxHz: Float = 2600f): Float {
        if (decodes.isEmpty()) return 1500f
        var bestFreq = 1500f
        var bestClearance = -1f
        var candidate = minHz
        while (candidate <= maxHz) {
            val minDist = decodes.minOf { abs(it.audioFreqHz - candidate) }
            if (minDist > bestClearance) {
                bestClearance = minDist
                bestFreq = candidate
            }
            candidate += 50f
        }
        return bestFreq
    }

    private fun buildQsoRecord(
        state: FtModeState,
        partnerCall: String,
        rcvdReport: String,
        sentReport: String,
        dialFreqHz: Long,
        utcMillis: Long
    ): QsoRecord {
        val dateFmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val timeFmt = SimpleDateFormat("HHmmss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val d = Date(utcMillis)
        val exactFreqHz = dialFreqHz + state.txFreqHz.toLong()
        val band = Band.fromFrequencyHz(dialFreqHz)?.adifName ?: "20m"
        return QsoRecord(
            call = partnerCall,
            qsoDate = dateFmt.format(d),
            timeOn = timeFmt.format(d),
            freqHz = exactFreqHz,
            band = band,
            mode = state.activeMode.adifMode,
            submode = state.activeMode.adifSubmode,
            rstSent = sentReport,
            rstRcvd = rcvdReport,
            gridsquare = state.activePartnerGrid,
            myGridsquare = state.myGrid,
            stationCallsign = state.myCallsign
        )
    }

    companion object {
        private val GRID_REGEX = Regex("^[A-R]{2}[0-9]{2}$")
        private val PLAIN_RPT_REGEX = Regex("^[+-][0-9]{2}$")
        private val R_RPT_REGEX = Regex("^R[+-][0-9]{2}$")

        fun isGridSquare(token: String): Boolean = GRID_REGEX.matches(token) && token != "RR73"
        fun isPlainReport(token: String): Boolean = PLAIN_RPT_REGEX.matches(token)
        fun isRReport(token: String): Boolean = R_RPT_REGEX.matches(token)

        fun formatSnr(snrDb: Int): String {
            val clamped = snrDb.coerceIn(-24, 24)
            return if (clamped >= 0) String.format(Locale.US, "+%02d", clamped)
            else String.format(Locale.US, "-%02d", abs(clamped))
        }

        fun parseDecodedLine(
            id: String,
            utcLabel: String,
            snrDb: Int,
            dtSec: Float,
            freqHz: Float,
            rawText: String,
            myCallsign: String
        ): FtDecodedMessage {
            val tokens = rawText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            val isCq = tokens.firstOrNull().equals("CQ", ignoreCase = true)
            val isPotaSota = tokens.any {
                it.equals("POTA", true) || it.equals("SOTA", true) || it.equals("WWFF", true) || it.equals("LLOTA", true)
            }
            var target: String? = null
            var caller: String? = null
            var extra: String? = null

            if (isCq) {
                target = "CQ"
                if (tokens.size >= 4) {
                    // e.g. CQ POTA EA2OY IN92
                    caller = tokens[2].uppercase()
                    extra = tokens[3].uppercase()
                } else if (tokens.size == 3) {
                    caller = tokens[1].uppercase()
                    extra = tokens[2].uppercase()
                } else if (tokens.size == 2) {
                    caller = tokens[1].uppercase()
                }
            } else if (tokens.size >= 2) {
                target = tokens[0].uppercase()
                caller = tokens[1].uppercase()
                extra = tokens.getOrNull(2)?.uppercase()
            }

            return FtDecodedMessage(
                id = id,
                utcTimeLabel = utcLabel,
                snrDb = snrDb,
                dtSec = dtSec,
                audioFreqHz = freqHz,
                rawText = rawText.trim(),
                callerCallsign = caller,
                targetCallsign = target,
                gridOrReport = extra,
                isCq = isCq,
                isDirectedToMe = target.equals(myCallsign.trim(), ignoreCase = true),
                isPotaOrSota = isPotaSota
            )
        }
    }
}

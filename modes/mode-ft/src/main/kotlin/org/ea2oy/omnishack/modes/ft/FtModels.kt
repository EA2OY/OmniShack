package org.ea2oy.omnishack.modes.ft

import androidx.compose.runtime.Immutable
import org.ea2oy.omnishack.core.model.ModeId

@Immutable
data class FtDecodedMessage(
    val id: String,
    val utcTimeLabel: String,
    val snrDb: Int,
    val dtSec: Float,
    val audioFreqHz: Float,
    val rawText: String,
    val callerCallsign: String?,
    val targetCallsign: String?,
    val gridOrReport: String?,
    val isCq: Boolean,
    val isDirectedToMe: Boolean,
    val isPotaOrSota: Boolean,
    val dxccName: String? = null,
    val distanceKm: Int? = null,
    val azimuthDeg: Int? = null,
    val isWorkedBefore: Boolean = false,
    val isNewDxcc: Boolean = false
)

enum class FtQsoPhase {
    IDLE,
    CALLING_CQ,
    CALLING_STATION,
    SENT_REPORT,
    SENT_R_REPORT,
    SENT_RR73,
    COMPLETED
}

@Immutable
data class FtFilterState(
    val cqOnly: Boolean = false,
    val potaSotaOnly: Boolean = false,
    val hideWorkedBefore: Boolean = false,
    val newDxccOnly: Boolean = false,
    val minSnrDb: Int = -24,
    val cardViewMode: Boolean = true // JTAlert-style large touch cards by default on mobile!
)

@Immutable
data class FtPileupEntry(
    val callsign: String,
    val audioFreqHz: Float,
    val grid: String? = null,
    val snrDb: Int = -10
)

@Immutable
data class FtModeState(
    val activeMode: ModeId = ModeId.FT8,
    val myCallsign: String = "EA2OY",
    val myGrid: String = "IN92",
    val rxFreqHz: Float = 1500f,
    val txFreqHz: Float = 1500f,
    val holdTxFreq: Boolean = true,
    val qsoLockEnabled: Boolean = true,
    val deepDecodeEnabled: Boolean = true,
    val txEnabled: Boolean = false,
    val txEvenSlot: Boolean = true,
    val simulatorMode: Boolean = true,
    val qsoPhase: FtQsoPhase = FtQsoPhase.IDLE,
    val activePartnerCall: String? = null,
    val activePartnerGrid: String? = null,
    val sentReport: String? = null,
    val rcvdReport: String? = null,
    val pendingTxMessage: String = "CQ EA2OY IN92",
    val waitAndPounceTarget: String? = null,
    val pileupQueue: List<FtPileupEntry> = emptyList(),
    val decodes: List<FtDecodedMessage> = emptyList(),
    val directedToMe: List<FtDecodedMessage> = emptyList(),
    val filters: FtFilterState = FtFilterState(),
    val cycleProgress: Float = 0f,
    val isCurrentlyTransmittingSlot: Boolean = false,
    val lastCommittedQsoSummary: String? = null
)

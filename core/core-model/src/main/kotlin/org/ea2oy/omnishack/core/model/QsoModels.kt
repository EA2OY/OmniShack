package org.ea2oy.omnishack.core.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class OperationType {
    GENERAL,
    POTA,
    LLOTA,
    SOTA,
    WWFF,
    WWBOTA,
    DME,
    DVGE,
    CONTEST,
    FIELD_DAY
}

@Serializable
enum class QslStatusCode(val adifCode: String) {
    NO("N"),
    REQUESTED("R"),
    QUEUED("Q"),
    YES("Y"),
    VERIFIED("V"),
    IGNORED("I")
}

@Serializable
data class StationProfile(
    val id: Long = 1L,
    val name: String = "Estación Principal",
    val stationCallsign: String = "EA2OY",
    val operatorCallsign: String = "EA2OY",
    val myGridsquare: String = "IN82",
    val myDxcc: Int = 281, // Spain (EA)
    val myCqZone: Int = 14,
    val myItuZone: Int = 37,
    val myDme: String? = null,
    val myPotaRef: String? = null,
    val mySotaRef: String? = null,
    val myWwffRef: String? = null,
    val myLlotaRef: String? = null,
    val myRig: String = "Icom IC-7300",
    val myAntenna: String = "Dipole / EFHW",
    val defaultTxPowerWatts: Double = 25.0
)

@Serializable
data class OperationSession(
    val id: Long = 1L,
    val title: String = "Log General",
    val type: OperationType = OperationType.GENERAL,
    val contestId: String? = null,
    val stationProfileId: Long = 1L,
    val startedAtUtcMillis: Long = System.currentTimeMillis(),
    val endedAtUtcMillis: Long? = null,
    val notes: String = ""
)

/**
 * Canonical QSO model aligned 1:1 with ADIF 3.1.4+.
 */
@Serializable
data class QsoRecord(
    val uuid: String = UUID.randomUUID().toString(),
    val operationId: Long = 1L,
    val stationProfileId: Long = 1L,
    val call: String,
    val qsoDate: String,      // YYYYMMDD (UTC)
    val timeOn: String,       // HHMMSS (UTC)
    val timeOff: String? = null,
    val freqHz: Long,
    val band: String,         // ADIF band e.g. "20m"
    val mode: String,         // ADIF MODE e.g. "FT8", "MFSK"
    val submode: String? = null, // ADIF SUBMODE e.g. "FT4", "FT2"
    val rstSent: String = "-10",
    val rstRcvd: String = "-10",
    val txPowerWatts: Double? = null,
    val gridsquare: String? = null,
    val myGridsquare: String? = null,
    val stationCallsign: String = "",
    val operatorCallsign: String? = null,
    val dxcc: Int? = null,
    val country: String? = null,
    val cqZone: Int? = null,
    val ituZone: Int? = null,
    val continent: String? = null,
    val potaRef: String? = null,
    val myPotaRef: String? = null,
    val sotaRef: String? = null,
    val mySotaRef: String? = null,
    val wwffRef: String? = null,
    val myWwffRef: String? = null,
    val sig: String? = null,
    val sigInfo: String? = null,
    val mySig: String? = null,
    val mySigInfo: String? = null,
    val srx: String? = null,
    val stx: String? = null,
    val srxString: String? = null,
    val stxString: String? = null,
    val qslVia: String? = null,
    val name: String? = null,
    val qth: String? = null,
    val comment: String? = null,
    val notes: String? = null,
    val isSwl: Boolean = false,
    val extraAdifFields: Map<String, String> = emptyMap()
) {
    val freqMhzFormatted: String
        get() = "%.6f".format(java.util.Locale.US, freqHz / 1_000_000.0)
}

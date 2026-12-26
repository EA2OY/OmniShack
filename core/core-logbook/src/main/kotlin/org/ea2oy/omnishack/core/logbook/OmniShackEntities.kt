package org.ea2oy.omnishack.core.logbook

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.ea2oy.omnishack.core.model.OperationSession
import org.ea2oy.omnishack.core.model.OperationType
import org.ea2oy.omnishack.core.model.QsoRecord
import org.ea2oy.omnishack.core.model.StationProfile

@Entity(tableName = "station_profiles")
data class StationProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val stationCallsign: String,
    val operatorCallsign: String,
    val myGridsquare: String,
    val myDxcc: Int,
    val myCqZone: Int,
    val myItuZone: Int,
    val myDme: String? = null,
    val myPotaRef: String? = null,
    val mySotaRef: String? = null,
    val myWwffRef: String? = null,
    val myLlotaRef: String? = null,
    val myRig: String = "",
    val myAntenna: String = "",
    val defaultTxPowerWatts: Double = 25.0
)

@Entity(tableName = "operations")
data class OperationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val type: String,
    val contestId: String? = null,
    val stationProfileId: Long = 1L,
    val startedAtUtcMillis: Long,
    val endedAtUtcMillis: Long? = null,
    val notes: String = ""
)

@Entity(
    tableName = "qsos",
    indices = [
        Index(value = ["call", "band", "mode", "qsoDate"]),
        Index(value = ["operationId"]),
        Index(value = ["qsoDate", "timeOn"])
    ]
)
data class QsoEntity(
    @PrimaryKey val uuid: String,
    val operationId: Long,
    val stationProfileId: Long,
    val call: String,
    val qsoDate: String,
    val timeOn: String,
    val timeOff: String? = null,
    val freqHz: Long,
    val band: String,
    val mode: String,
    val submode: String? = null,
    val rstSent: String,
    val rstRcvd: String,
    val txPowerWatts: Double? = null,
    val gridsquare: String? = null,
    val myGridsquare: String? = null,
    val stationCallsign: String,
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
    val extraAdifJson: String = "{}",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "qso_awards",
    indices = [Index(value = ["qsoUuid"]), Index(value = ["awardCode", "reference"])]
)
data class QsoAwardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val qsoUuid: String,
    val awardCode: String,
    val reference: String,
    val direction: String = "WORKED",
    val status: String = "W"
)

@Entity(
    tableName = "qso_sync_status",
    primaryKeys = ["qsoUuid", "service"]
)
data class QsoSyncStatusEntity(
    val qsoUuid: String,
    val service: String,
    val uploadStatus: String = "N",
    val uploadTs: Long? = null,
    val downloadStatus: String = "N",
    val downloadTs: Long? = null,
    val remoteId: String? = null,
    val lastError: String? = null
)

@Entity(tableName = "sync_queue", indices = [Index(value = ["nextRetryTs"])])
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val qsoUuid: String,
    val service: String,
    val action: String = "INSERT",
    val attempts: Int = 0,
    val nextRetryTs: Long = 0L,
    val lastError: String? = null
)

private val jsonCodec = Json { ignoreUnknownKeys = true }

fun QsoRecord.toEntity(): QsoEntity = QsoEntity(
    uuid = uuid,
    operationId = operationId,
    stationProfileId = stationProfileId,
    call = call.uppercase(),
    qsoDate = qsoDate,
    timeOn = timeOn,
    timeOff = timeOff,
    freqHz = freqHz,
    band = band.lowercase(),
    mode = mode.uppercase(),
    submode = submode?.uppercase(),
    rstSent = rstSent,
    rstRcvd = rstRcvd,
    txPowerWatts = txPowerWatts,
    gridsquare = gridsquare?.uppercase(),
    myGridsquare = myGridsquare?.uppercase(),
    stationCallsign = stationCallsign.uppercase(),
    operatorCallsign = operatorCallsign?.uppercase(),
    dxcc = dxcc,
    country = country,
    cqZone = cqZone,
    ituZone = ituZone,
    continent = continent,
    potaRef = potaRef,
    myPotaRef = myPotaRef,
    sotaRef = sotaRef,
    mySotaRef = mySotaRef,
    wwffRef = wwffRef,
    myWwffRef = myWwffRef,
    sig = sig,
    sigInfo = sigInfo,
    mySig = mySig,
    mySigInfo = mySigInfo,
    srx = srx,
    stx = stx,
    srxString = srxString,
    stxString = stxString,
    qslVia = qslVia,
    name = name,
    qth = qth,
    comment = comment,
    notes = notes,
    isSwl = isSwl,
    extraAdifJson = jsonCodec.encodeToString(extraAdifFields)
)

fun QsoEntity.toDomain(): QsoRecord = QsoRecord(
    uuid = uuid,
    operationId = operationId,
    stationProfileId = stationProfileId,
    call = call,
    qsoDate = qsoDate,
    timeOn = timeOn,
    timeOff = timeOff,
    freqHz = freqHz,
    band = band,
    mode = mode,
    submode = submode,
    rstSent = rstSent,
    rstRcvd = rstRcvd,
    txPowerWatts = txPowerWatts,
    gridsquare = gridsquare,
    myGridsquare = myGridsquare,
    stationCallsign = stationCallsign,
    operatorCallsign = operatorCallsign,
    dxcc = dxcc,
    country = country,
    cqZone = cqZone,
    ituZone = ituZone,
    continent = continent,
    potaRef = potaRef,
    myPotaRef = myPotaRef,
    sotaRef = sotaRef,
    mySotaRef = mySotaRef,
    wwffRef = wwffRef,
    myWwffRef = myWwffRef,
    sig = sig,
    sigInfo = sigInfo,
    mySig = mySig,
    mySigInfo = mySigInfo,
    srx = srx,
    stx = stx,
    srxString = srxString,
    stxString = stxString,
    qslVia = qslVia,
    name = name,
    qth = qth,
    comment = comment,
    notes = notes,
    isSwl = isSwl,
    extraAdifFields = runCatching { jsonCodec.decodeFromString<Map<String, String>>(extraAdifJson) }.getOrDefault(emptyMap())
)

fun StationProfile.toEntity(): StationProfileEntity = StationProfileEntity(
    id = id,
    name = name,
    stationCallsign = stationCallsign.uppercase(),
    operatorCallsign = operatorCallsign.uppercase(),
    myGridsquare = myGridsquare.uppercase(),
    myDxcc = myDxcc,
    myCqZone = myCqZone,
    myItuZone = myItuZone,
    myDme = myDme,
    myPotaRef = myPotaRef,
    mySotaRef = mySotaRef,
    myWwffRef = myWwffRef,
    myLlotaRef = myLlotaRef,
    myRig = myRig,
    myAntenna = myAntenna,
    defaultTxPowerWatts = defaultTxPowerWatts
)

fun StationProfileEntity.toDomain(): StationProfile = StationProfile(
    id = id,
    name = name,
    stationCallsign = stationCallsign,
    operatorCallsign = operatorCallsign,
    myGridsquare = myGridsquare,
    myDxcc = myDxcc,
    myCqZone = myCqZone,
    myItuZone = myItuZone,
    myDme = myDme,
    myPotaRef = myPotaRef,
    mySotaRef = mySotaRef,
    myWwffRef = myWwffRef,
    myLlotaRef = myLlotaRef,
    myRig = myRig,
    myAntenna = myAntenna,
    defaultTxPowerWatts = defaultTxPowerWatts
)

fun OperationEntity.toDomain(): OperationSession = OperationSession(
    id = id,
    title = title,
    type = runCatching { OperationType.valueOf(type) }.getOrDefault(OperationType.GENERAL),
    contestId = contestId,
    stationProfileId = stationProfileId,
    startedAtUtcMillis = startedAtUtcMillis,
    endedAtUtcMillis = endedAtUtcMillis,
    notes = notes
)

package org.ea2oy.omnishack.features.qsl

import org.ea2oy.omnishack.core.awards.CallsignParser
import org.ea2oy.omnishack.core.awards.CtyDatDatabase
import org.ea2oy.omnishack.core.model.QsoRecord
import kotlin.math.abs

enum class QslRouteCategory(val label: String) {
    BUREAU_IARU_URE("Bureau IARU / URE"),
    DIRECT_NO_BUREAU("Directa / Sin Bureau"),
    SWL_BUREAU("SWL (Escucha)")
}

data class BureauSortedCard(
    val qso: QsoRecord,
    val routingCallsign: String, // QSL_VIA manager if present, otherwise worked callsign
    val bureauPrefix: String,
    val countryName: String,
    val routeCategory: QslRouteCategory
)

data class BureauPacketSummary(
    val bureauPrefix: String,
    val countryName: String,
    val routeCategory: QslRouteCategory,
    val cards: List<BureauSortedCard>
)

data class OqrsRequestEntry(
    val callsign: String,
    val qsoDate: String,
    val timeOn: String,
    val band: String,
    val mode: String,
    val route: String // "BUREAU" or "DIRECT"
)

data class SwlReport(
    val swlCallsign: String,
    val heardStation: String,
    val workedStation: String,
    val qsoDate: String,
    val timeHhmm: String,
    val band: String,
    val mode: String,
    val rstHeard: String
)

data class SwlVerificationResult(
    val verified: Boolean,
    val matchedQso: QsoRecord?,
    val reason: String
)

/**
 * IARU / URE / QDURE / EuroBureauQSL Card Sorter, Club Log OQRS Importer & SWL Cross-Verifier
 * (QSL-MANAGER-AND-DESIGNER-SPEC.md §4 & §5).
 */
object QslBureauAndSwlManager {

    /** Known territories without active IARU QSL bureau (flagged automatically as Direct-Only). */
    private val NO_BUREAU_PREFIXES = setOf("P5", "3Y", "BS7", "FT5", "KH5", "KP1", "KP5", "SV/A", "T5", "YA", "Z6")

    /**
     * Sorts outbound QSLs strictly following IARU / URE Bureau sorting rules:
     * 1. If QSL_VIA is specified (and not DIRECT/LOTW/NONE), route using the QSL manager's callsign/DXCC!
     * 2. Strip /P, /M, /QRP modifiers so prefix resolution hits the true country bureau.
     * 3. Group by DXCC Bureau prefix and sort cards alphabetically by routing callsign inside each bundle.
     */
    fun sortForBureau(
        qsos: List<QsoRecord>,
        ctyDb: CtyDatDatabase? = null
    ): List<BureauPacketSummary> {
        val sortedCards = qsos.map { q ->
            val viaClean = q.qslVia?.trim()?.uppercase()
            val explicitDirect = viaClean != null && (viaClean.contains("DIRECT") || viaClean == "NO BUREAU" || viaClean == "NONE")
            val routingCall = if (!viaClean.isNullOrBlank() && !explicitDirect && CallsignParser.parse(viaClean) != null) {
                viaClean
            } else {
                q.call.uppercase()
            }

            val parsed = CallsignParser.parse(routingCall)
            val lookupKey = parsed?.lookupPrefix ?: routingCall
            val entity = ctyDb?.lookup(routingCall)
            val bureauPrefix = entity?.primaryPrefix?.uppercase() ?: extractSimplePrefix(lookupKey)
            val country = entity?.name ?: q.country ?: bureauPrefix

            val category = when {
                q.isSwl -> QslRouteCategory.SWL_BUREAU
                explicitDirect || bureauPrefix in NO_BUREAU_PREFIXES -> QslRouteCategory.DIRECT_NO_BUREAU
                else -> QslRouteCategory.BUREAU_IARU_URE
            }

            BureauSortedCard(
                qso = q,
                routingCallsign = routingCall,
                bureauPrefix = bureauPrefix,
                countryName = country,
                routeCategory = category
            )
        }

        return sortedCards
            .groupBy { Triple(it.routeCategory, it.bureauPrefix, it.countryName) }
            .entries
            .sortedWith(compareBy({ it.key.first.ordinal }, { it.key.second }))
            .map { (key, cards) ->
                BureauPacketSummary(
                    bureauPrefix = key.second,
                    countryName = key.third,
                    routeCategory = key.first,
                    cards = cards.sortedBy { it.routingCallsign }
                )
            }
    }

    /**
     * Parses Club Log OQRS CSV export lines (`Callsign,Date,Time,Band,Mode,Type`).
     */
    fun parseClubLogOqrsCsv(csvContent: String): List<OqrsRequestEntry> {
        val lines = csvContent.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()
        val dataLines = if (lines.first().lowercase().contains("call")) lines.drop(1) else lines
        return dataLines.mapNotNull { line ->
            val cols = line.split(',').map { it.trim().trim('"') }
            if (cols.size < 5) return@mapNotNull null
            OqrsRequestEntry(
                callsign = cols[0].uppercase(),
                qsoDate = cols[1].replace("-", ""),
                timeOn = cols[2].replace(":", ""),
                band = cols[3].lowercase(),
                mode = cols[4].uppercase(),
                route = cols.getOrNull(5)?.uppercase()?.ifBlank { "BUREAU" } ?: "BUREAU"
            )
        }
    }

    /**
     * Verifies an incoming SWL reception report against our logbook (same date, band, mode, worked callsign,
     * and UTC time within ±15 minutes).
     */
    fun verifySwlReport(report: SwlReport, logbook: List<QsoRecord>, maxTimeDiffMin: Int = 15): SwlVerificationResult {
        val targetMin = hhmmToMinutes(report.timeHhmm) ?: return SwlVerificationResult(false, null, "Hora SWL inválida")
        val targetDate = report.qsoDate.replace("-", "").trim()

        val match = logbook.firstOrNull { q ->
            val sameDate = q.qsoDate == targetDate
            val sameBand = q.band.equals(report.band, ignoreCase = true)
            val sameMode = q.mode.equals(report.mode, ignoreCase = true) ||
                (q.submode?.equals(report.mode, ignoreCase = true) == true)
            val sameWorked = q.call.equals(report.workedStation, ignoreCase = true)
            val qMin = hhmmToMinutes(q.timeOn.take(4)) ?: return@firstOrNull false
            sameDate && sameBand && sameMode && sameWorked && abs(qMin - targetMin) <= maxTimeDiffMin
        }

        return if (match != null) {
            SwlVerificationResult(true, match, "Confirmado contra QSO con ${match.call} a las ${match.timeOn.take(4)}Z")
        } else {
            SwlVerificationResult(false, null, "No se encontró QSO coincidente (±$maxTimeDiffMin min) en el log")
        }
    }

    private fun extractSimplePrefix(call: String): String {
        val idx = call.indexOfFirst { it.isDigit() }
        return if (idx >= 0) call.substring(0, idx + 1) else call.take(2)
    }

    private fun hhmmToMinutes(hhmm: String): Int? {
        val clean = hhmm.replace(":", "").trim()
        if (clean.length < 4) return null
        val h = clean.substring(0, 2).toIntOrNull() ?: return null
        val m = clean.substring(2, 4).toIntOrNull() ?: return null
        return h * 60 + m
    }
}

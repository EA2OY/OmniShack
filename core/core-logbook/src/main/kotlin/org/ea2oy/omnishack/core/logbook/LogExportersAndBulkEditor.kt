package org.ea2oy.omnishack.core.logbook

import org.ea2oy.omnishack.core.awards.MaidenheadGrid
import org.ea2oy.omnishack.core.model.QsoRecord
import java.util.Locale
import kotlin.math.roundToInt

data class CabrilloHeader(
    val contestName: String,
    val callsign: String,
    val categoryOperator: String = "SINGLE-OP",
    val categoryBand: String = "ALL",
    val categoryPower: String = "LOW",
    val categoryMode: String = "MIXED",
    val gridLocator: String = "IN92",
    val club: String = "URE",
    val operatorName: String = "",
    val email: String = "",
    val sentExchange: String = "BI"
)

data class BulkQsoPatch(
    val newMyGrid: String? = null,
    val newMyPotaRef: String? = null,
    val newMySotaRef: String? = null,
    val newStationCallsign: String? = null,
    val newQslSentStatus: String? = null,
    val appendComment: String? = null
)

/**
 * Professional Amateur Radio Exporters & Bulk ADIF Editor (LOGBOOK-AND-PORTABLE-SPEC.md §5):
 * - Cabrillo 3.0 (CQ / URE / ARRL contests)
 * - EDI REG1TEST (IARU Region 1 / URE V-UHF, strictly 1 file per band with km scoring)
 * - SOTA CSV v2 (official sota.org.uk activator/chaser upload format)
 * - QDURE / URE summary text format
 * - KML (Google Earth / OsmAnd QSO path map)
 * - Bulk ADIF Patcher.
 */
object LogExporters {

    fun exportCabrillo3(header: CabrilloHeader, qsos: List<QsoRecord>): String = buildString {
        append("START-OF-LOG: 3.0\r\n")
        append("CREATED-BY: OmniShack Android (GPLv3)\r\n")
        append("CONTEST: ${header.contestName}\r\n")
        append("CALLSIGN: ${header.callsign.uppercase()}\r\n")
        append("CATEGORY-OPERATOR: ${header.categoryOperator}\r\n")
        append("CATEGORY-BAND: ${header.categoryBand}\r\n")
        append("CATEGORY-POWER: ${header.categoryPower}\r\n")
        append("CATEGORY-MODE: ${header.categoryMode}\r\n")
        append("GRID-LOCATOR: ${header.gridLocator.uppercase()}\r\n")
        if (header.club.isNotBlank()) append("CLUB: ${header.club}\r\n")
        if (header.operatorName.isNotBlank()) append("NAME: ${header.operatorName}\r\n")
        if (header.email.isNotBlank()) append("EMAIL: ${header.email}\r\n")

        for (q in qsos) {
            val freqKhz = (q.freqHz / 1_000L).coerceAtLeast(1_800L)
            val cabMode = when (q.mode.uppercase()) {
                "CW" -> "CW"
                "SSB", "USB", "LSB" -> "PH"
                "FM" -> "FM"
                "RTTY" -> "RY"
                else -> "DG"
            }
            val dateIso = if (q.qsoDate.length == 8) {
                "${q.qsoDate.substring(0, 4)}-${q.qsoDate.substring(4, 6)}-${q.qsoDate.substring(6, 8)}"
            } else q.qsoDate
            val timeHhmm = q.timeOn.take(4).padEnd(4, '0')
            val rcvdExch = (q.sigInfo ?: q.gridsquare ?: "001").take(12)

            append(
                String.format(
                    Locale.US,
                    "QSO: %5d %2s %10s %4s %-13s %-3s %-6s %-13s %-3s %-6s\r\n",
                    freqKhz,
                    cabMode,
                    dateIso,
                    timeHhmm,
                    header.callsign.uppercase(),
                    q.rstSent.take(3),
                    header.sentExchange.take(6),
                    q.call.uppercase(),
                    q.rstRcvd.take(3),
                    rcvdExch
                )
            )
        }
        append("END-OF-LOG:\r\n")
    }

    /**
     * Exports IARU Region 1 / URE V-UHF EDI REG1TEST files — strictly 1 file per band (map key = band).
     */
    fun exportEdiReg1TestPerBand(
        contestName: String,
        myCallsign: String,
        myGrid6: String,
        qsos: List<QsoRecord>
    ): Map<String, String> {
        val grouped = qsos.groupBy { it.band.lowercase() }
        val result = linkedMapOf<String, String>()

        for ((band, bandQsos) in grouped) {
            val ediBand = when (band) {
                "6m" -> "50 MHz"
                "4m" -> "70 MHz"
                "2m" -> "144 MHz"
                "70cm" -> "432 MHz"
                "23cm" -> "1,3 GHz"
                else -> band.uppercase()
            }
            val dates = bandQsos.map { it.qsoDate }.sorted()
            val minDate = dates.firstOrNull().orEmpty()
            val maxDate = dates.lastOrNull().orEmpty()
            var totalKm = 0
            val qsoLines = mutableListOf<String>()

            bandQsos.forEachIndexed { idx, q ->
                val yymmdd = if (q.qsoDate.length == 8) q.qsoDate.substring(2) else q.qsoDate
                val hhmm = q.timeOn.take(4).padEnd(4, '0')
                val modeCode = when (q.mode.uppercase()) {
                    "SSB", "USB", "LSB" -> 1
                    "CW" -> 2
                    "FM" -> 6
                    else -> 7
                }
                val hisGrid = (q.gridsquare ?: "").uppercase()
                val km = if (hisGrid.length >= 4) {
                    MaidenheadGrid.calculatePathBetweenGrids(myGrid6, hisGrid)?.distanceKm?.roundToInt()?.coerceAtLeast(1) ?: 1
                } else 1
                totalKm += km
                val serialSent = String.format(Locale.US, "%03d", idx + 1)
                val serialRcvd = q.sigInfo?.filter(Char::isDigit)?.padStart(3, '0')?.take(4) ?: "001"
                qsoLines.add(
                    "$yymmdd;$hhmm;${q.call.uppercase()};$modeCode;${q.rstSent};$serialSent;${q.rstRcvd};$serialRcvd;;$hisGrid;$km;;;;"
                )
            }

            val edi = buildString {
                append("[REG1TEST;1]\r\n")
                append("TName=$contestName\r\n")
                append("TDate=$minDate;$maxDate\r\n")
                append("PCall=${myCallsign.uppercase()}\r\n")
                append("PWWLo=${myGrid6.uppercase()}\r\n")
                append("PBand=$ediBand\r\n")
                append("CQSOP=$totalKm\r\n")
                append("CToSc=$totalKm\r\n")
                append("[QSORecords;${qsoLines.size}]\r\n")
                qsoLines.forEach { append(it).append("\r\n") }
            }
            result[band] = edi
        }
        return result
    }

    /**
     * Exports official SOTA CSV v2 format (V2,MyCall,MySummit,dd/MM/yy,HHMM,Band,Mode,HisCall,HisSummit,Notes).
     */
    fun exportSotaCsvV2(myCallsign: String, mySummitRef: String, qsos: List<QsoRecord>): String = buildString {
        for (q in qsos) {
            val d = if (q.qsoDate.length == 8) {
                "${q.qsoDate.substring(6, 8)}/${q.qsoDate.substring(4, 6)}/${q.qsoDate.substring(2, 4)}"
            } else q.qsoDate
            val t = q.timeOn.take(4).padEnd(4, '0')
            val sotaBand = when (q.band.lowercase()) {
                "160m" -> "1.8MHz"
                "80m" -> "3.5MHz"
                "60m" -> "5MHz"
                "40m" -> "7MHz"
                "30m" -> "10MHz"
                "20m" -> "14MHz"
                "17m" -> "18MHz"
                "15m" -> "21MHz"
                "12m" -> "24MHz"
                "10m" -> "28MHz"
                "6m" -> "50MHz"
                "2m" -> "144MHz"
                "70cm" -> "433MHz"
                else -> "${q.freqHz / 1_000_000}MHz"
            }
            val sotaMode = when (q.mode.uppercase()) {
                "CW" -> "CW"
                "SSB", "USB", "LSB" -> "SSB"
                "FM" -> "FM"
                "AM" -> "AM"
                else -> "DATA"
            }
            val hisSummit = q.sotaRef.orEmpty()
            val notes = (q.comment ?: "").replace(",", ";")
            append("V2,${myCallsign.uppercase()},${mySummitRef.uppercase()},$d,$t,$sotaBand,$sotaMode,${q.call.uppercase()},$hisSummit,$notes\r\n")
        }
    }

    /**
     * Exports QDURE / URE Bureau summary lines (compatible with URE QSL / Diploma uploads).
     */
    fun exportQdureSummary(myCallsign: String, qsos: List<QsoRecord>): String = buildString {
        append("# QDURE / URE Export — OmniShack (GPLv3)\r\n")
        append("# STATION: ${myCallsign.uppercase()} | TOTAL QSOS: ${qsos.size}\r\n")
        for (q in qsos) {
            append("${q.qsoDate};${q.timeOn.take(4)};${q.call.uppercase()};${q.band.uppercase()};${q.submode ?: q.mode};${q.rstSent};${q.rstRcvd};${q.sigInfo.orEmpty()}\r\n")
        }
    }

    /**
     * Exports a Google Earth / OsmAnd KML file plotting geodesic lines from myGrid to every QSO with a valid grid.
     */
    fun exportKmlMap(documentName: String, myGrid: String, qsos: List<QsoRecord>): String {
        val origin = MaidenheadGrid.toLatLon(myGrid) ?: return ""
        return buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            append("<kml xmlns=\"http://www.opengis.net/kml/2.2\">\n<Document>\n")
            append("  <name>${escapeXml(documentName)}</name>\n")
            for (q in qsos) {
                val dest = q.gridsquare?.let { MaidenheadGrid.toLatLon(it) } ?: continue
                append("  <Placemark>\n")
                append("    <name>${escapeXml(q.call)} (${q.band} ${q.submode ?: q.mode})</name>\n")
                append("    <description>${q.qsoDate} ${q.timeOn}Z · Grid ${q.gridsquare}</description>\n")
                append("    <LineString><tessellate>1</tessellate><coordinates>")
                append(String.format(Locale.US, "%.4f,%.4f,0 %.4f,%.4f,0", origin.lon, origin.lat, dest.lon, dest.lat))
                append("</coordinates></LineString>\n")
                append("  </Placemark>\n")
            }
            append("</Document>\n</kml>\n")
        }
    }

    /**
     * Bulk ADIF Batch Patcher: applies non-null fields cleanly across a filtered list of QSOs.
     */
    fun applyBulkPatch(qsos: List<QsoRecord>, patch: BulkQsoPatch): List<QsoRecord> {
        return qsos.map { q ->
            val updatedExtra = if (!patch.newQslSentStatus.isNullOrBlank()) {
                q.extraAdifFields + ("QSL_SENT" to patch.newQslSentStatus.uppercase())
            } else q.extraAdifFields
            q.copy(
                myGridsquare = patch.newMyGrid?.uppercase() ?: q.myGridsquare,
                myPotaRef = patch.newMyPotaRef?.uppercase() ?: q.myPotaRef,
                mySotaRef = patch.newMySotaRef?.uppercase() ?: q.mySotaRef,
                stationCallsign = patch.newStationCallsign?.uppercase() ?: q.stationCallsign,
                extraAdifFields = updatedExtra,
                comment = if (!patch.appendComment.isNullOrBlank()) {
                    listOfNotNull(q.comment?.takeIf { it.isNotBlank() }, patch.appendComment).joinToString(" | ")
                } else q.comment
            )
        }
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}

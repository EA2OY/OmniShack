package org.ea2oy.omnishack.core.logbook

import org.ea2oy.omnishack.core.awards.CallsignParser
import org.ea2oy.omnishack.core.awards.MaidenheadGrid
import org.ea2oy.omnishack.core.awards.SpainAndPortableAwards
import org.ea2oy.omnishack.core.model.QsoRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class FastLineParseResult(
    val primaryCallsign: String,
    val stackedCallsigns: List<String>,
    val rstSent: String,
    val rstRcvd: String,
    val exchangeOrSerial: String? = null,
    val gridSquare: String? = null,
    val sigProgram: String? = null,
    val sigInfo: String? = null,
    val comment: String? = null
)

/**
 * Dual-Speed Single-Line QSO Parser inspired by WinURECon, Fast Log Entry (FLE), and Ham2K PoLo.
 *
 * Examples:
 * - "EA2OY 599 48020" -> Call=EA2OY, RST=599, DME=48020
 * - "F5ABC 59 JN18 ES-0123" -> Call=F5ABC, RST=59, Grid=JN18, POTA=ES-0123
 * - "G4QRS, DL1XYZ 59 001 BI" -> Primary=G4QRS, Stacked=[DL1XYZ], RST=59, Exchange=001, Province=BI
 * - "EA2OY/P 59 EA2/BI-001" -> Call=EA2OY/P, SOTA=EA2/BI-001
 */
object FastQsoLineParser {

    private val REGEX_RST_VOICE_CW = Regex("^[1-5][1-9][1-9]?$")
    private val REGEX_SNR_DIGITAL = Regex("^[+-][0-2][0-9]$")
    private val REGEX_GRID = Regex("^[A-R]{2}[0-9]{2}([A-X]{2})?$")

    fun parseLine(rawLine: String, defaultMode: String = "SSB"): FastLineParseResult? {
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) return null

        val defaultRst = when (defaultMode.uppercase()) {
            "CW", "RTTY", "PSK31", "PSK63" -> "599"
            "FT8", "FT4", "FT2", "JS8" -> "-10"
            else -> "59"
        }

        // Split tokens while supporting comma-separated callsign stacking ("F5ABC, G4QRS 59 JN18")
        val rawTokens = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (rawTokens.isEmpty()) return null

        val callStack = mutableListOf<String>()
        val extraTokens = mutableListOf<String>()
        var collectingCalls = true

        for (tok in rawTokens) {
            if (collectingCalls && tok.contains(',')) {
                tok.split(',').map { it.trim().uppercase() }.filter { it.isNotEmpty() }.forEach { callStack.add(it) }
                if (!tok.endsWith(",")) collectingCalls = false
            } else if (collectingCalls && callStack.isEmpty()) {
                callStack.add(tok.uppercase())
                collectingCalls = false
            } else if (collectingCalls && isLikelyCallsign(tok)) {
                callStack.add(tok.uppercase())
            } else {
                collectingCalls = false
                extraTokens.add(tok)
            }
        }

        val primaryCall = callStack.firstOrNull() ?: return null
        val stacked = callStack.drop(1)

        var rstRcvd = defaultRst
        var rstSent = defaultRst
        var rstCount = 0
        var grid: String? = null
        var sigProgram: String? = null
        var sigInfo: String? = null
        var exchange: String? = null
        val comments = mutableListOf<String>()

        for (tok in extraTokens) {
            val up = tok.uppercase()
            val awardRef = SpainAndPortableAwards.classifyReference(up)
            when {
                awardRef != null -> {
                    sigProgram = awardRef.program.shortCode
                    sigInfo = awardRef.reference
                }
                REGEX_GRID.matches(up) && MaidenheadGrid.toLatLon(up) != null -> {
                    grid = up
                }
                (REGEX_RST_VOICE_CW.matches(up) || REGEX_SNR_DIGITAL.matches(up)) && rstCount < 2 -> {
                    if (rstCount == 0) rstRcvd = up else rstSent = up
                    rstCount++
                }
                SpainAndPortableAwards.isValidSpanishProvince(up) && sigInfo == null -> {
                    sigProgram = "EA_PROV"
                    sigInfo = up
                }
                up.all(Char::isDigit) && up.length in 1..4 && exchange == null -> {
                    exchange = up
                }
                else -> comments.add(tok)
            }
        }

        return FastLineParseResult(
            primaryCallsign = primaryCall,
            stackedCallsigns = stacked,
            rstSent = rstSent,
            rstRcvd = rstRcvd,
            exchangeOrSerial = exchange,
            gridSquare = grid,
            sigProgram = sigProgram,
            sigInfo = sigInfo,
            comment = comments.joinToString(" ").takeIf { it.isNotBlank() }
        )
    }

    fun buildQsoRecord(
        parsed: FastLineParseResult,
        myCallsign: String,
        myGrid: String,
        freqHz: Long,
        band: String,
        mode: String,
        submode: String? = null,
        utcMillis: Long = System.currentTimeMillis()
    ): QsoRecord {
        val dateFmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val timeFmt = SimpleDateFormat("HHmmss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val now = Date(utcMillis)
        return QsoRecord(
            call = parsed.primaryCallsign,
            band = band.lowercase(),
            freqHz = freqHz,
            mode = mode.uppercase(),
            submode = submode,
            qsoDate = dateFmt.format(now),
            timeOn = timeFmt.format(now),
            rstSent = parsed.rstSent,
            rstRcvd = parsed.rstRcvd,
            gridsquare = parsed.gridSquare,
            myGridsquare = myGrid.uppercase(),
            stationCallsign = myCallsign.uppercase(),
            operatorCallsign = myCallsign.uppercase(),
            sig = parsed.sigProgram,
            sigInfo = parsed.sigInfo ?: parsed.exchangeOrSerial,
            potaRef = if (parsed.sigProgram == "POTA") parsed.sigInfo else null,
            sotaRef = if (parsed.sigProgram == "SOTA") parsed.sigInfo else null,
            comment = parsed.comment
        )
    }

    private fun isLikelyCallsign(tok: String): Boolean {
        val clean = tok.trim().uppercase()
        if (clean.length < 3 || clean.length > 14) return false
        val parsed = CallsignParser.parse(clean) ?: return false
        return clean.any(Char::isDigit) && clean.any(Char::isLetter) && parsed.baseCall.length >= 3
    }
}

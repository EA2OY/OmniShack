package org.ea2oy.omnishack.core.awards

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.ea2oy.omnishack.core.model.QsoRecord
import kotlin.math.roundToInt

@Serializable
enum class ContestScoringMode {
    FIXED_POINTS,
    EA_PROVINCE_AND_DX,
    DISTANCE_KM_VHF,
    CQ_ZONE_DXCC
}

@Serializable
data class ContestDefinition(
    val id: String,
    val cabrilloName: String,
    val displayName: String,
    val organizer: String,
    val scoringMode: ContestScoringMode,
    val basePointsPerQso: Int = 1,
    val eaPointsPerQso: Int = 1,
    val dxPointsPerQso: Int = 3,
    val multiplierType: String = "PROVINCE_OR_DXCC", // PROVINCE_OR_DXCC, DME, GRID4, PREFIX
    val perBandMultipliers: Boolean = true
)

data class ContestScoreSummary(
    val contestId: String,
    val totalQsos: Int,
    val validQsos: Int,
    val duplicateQsos: Int,
    val totalQsoPoints: Int,
    val totalMultipliers: Int,
    val totalScore: Int,
    val qsosPerBand: Map<String, Int>
)

/**
 * Declarative Contest Rules & Live Scoring Engine (LOGBOOK-AND-PORTABLE-SPEC.md §3.3).
 * Ships built-in rules for Spain's URE & FEDI-EA contests plus major international contests.
 */
object ContestEngine {

    private val json = Json { ignoreUnknownKeys = true }

    fun parseDefinitionJson(rawJson: String): ContestDefinition =
        json.decodeFromString(ContestDefinition.serializer(), rawJson)

    val URE_SM_EL_REY = ContestDefinition(
        id = "ure_sm_rey",
        cabrilloName = "EA-KING-SSB",
        displayName = "URE S.M. El Rey de España (SSB/CW)",
        organizer = "URE",
        scoringMode = ContestScoringMode.EA_PROVINCE_AND_DX,
        eaPointsPerQso = 1,
        dxPointsPerQso = 3,
        multiplierType = "PROVINCE_OR_DXCC",
        perBandMultipliers = true
    )

    val URE_CNCW = ContestDefinition(
        id = "ure_cncw",
        cabrilloName = "EA-CNCW",
        displayName = "Concurso Nacional de CW (CNCW)",
        organizer = "URE",
        scoringMode = ContestScoringMode.EA_PROVINCE_AND_DX,
        eaPointsPerQso = 2,
        dxPointsPerQso = 1,
        multiplierType = "PROVINCE_OR_DXCC",
        perBandMultipliers = true
    )

    val URE_CME = ContestDefinition(
        id = "ure_cme",
        cabrilloName = "EA-CME",
        displayName = "Concurso Municipios Españoles (CME / DME)",
        organizer = "URE",
        scoringMode = ContestScoringMode.FIXED_POINTS,
        basePointsPerQso = 1,
        multiplierType = "DME",
        perBandMultipliers = true
    )

    val URE_EA_RTTY = ContestDefinition(
        id = "ure_ea_rtty",
        cabrilloName = "EA-RTTY",
        displayName = "Concurso URE EA RTTY",
        organizer = "URE",
        scoringMode = ContestScoringMode.EA_PROVINCE_AND_DX,
        eaPointsPerQso = 2,
        dxPointsPerQso = 3,
        multiplierType = "PROVINCE_OR_DXCC",
        perBandMultipliers = true
    )

    val URE_V_UHF = ContestDefinition(
        id = "ure_vuhf",
        cabrilloName = "URE-VUHF",
        displayName = "Concurso URE V-UHF (Puntuación por km)",
        organizer = "URE",
        scoringMode = ContestScoringMode.DISTANCE_KM_VHF,
        multiplierType = "GRID4",
        perBandMultipliers = true
    )

    val FEDIEA_EANET_SPRINT = ContestDefinition(
        id = "fediea_eanet",
        cabrilloName = "EANET-SPRINT",
        displayName = "FEDI-EA EANET Sprint",
        organizer = "FEDI-EA",
        scoringMode = ContestScoringMode.FIXED_POINTS,
        basePointsPerQso = 2,
        multiplierType = "PREFIX",
        perBandMultipliers = false
    )

    val builtInContests: List<ContestDefinition> = listOf(
        URE_SM_EL_REY,
        URE_CNCW,
        URE_CME,
        URE_EA_RTTY,
        URE_V_UHF,
        FEDIEA_EANET_SPRINT
    )

    fun score(
        definition: ContestDefinition,
        qsos: List<QsoRecord>,
        myGrid: String = "IN92"
    ): ContestScoreSummary {
        val seenBandCall = mutableSetOf<String>()
        val mults = mutableSetOf<String>()
        val perBand = mutableMapOf<String, Int>()
        var dupes = 0
        var valid = 0
        var points = 0

        for (q in qsos) {
            val dupeKey = "${q.band.lowercase()}|${q.mode.uppercase()}|${q.call.uppercase()}"
            if (!seenBandCall.add(dupeKey)) {
                dupes++
                continue
            }
            valid++
            perBand[q.band] = (perBand[q.band] ?: 0) + 1

            val prefix = CallsignParser.parse(q.call)?.lookupPrefix ?: q.call.uppercase()
            val isEa = prefix.startsWith("EA") || prefix.startsWith("EB") || prefix.startsWith("EC") ||
                prefix.startsWith("AM") || prefix.startsWith("AN") || prefix.startsWith("AO")

            points += when (definition.scoringMode) {
                ContestScoringMode.FIXED_POINTS -> definition.basePointsPerQso
                ContestScoringMode.EA_PROVINCE_AND_DX -> if (isEa) definition.eaPointsPerQso else definition.dxPointsPerQso
                ContestScoringMode.DISTANCE_KM_VHF -> {
                    val hisGrid = q.gridsquare
                    if (!hisGrid.isNullOrBlank()) {
                        MaidenheadGrid.calculatePathBetweenGrids(myGrid, hisGrid)?.distanceKm?.roundToInt()?.coerceAtLeast(1) ?: 1
                    } else 1
                }
                ContestScoringMode.CQ_ZONE_DXCC -> if (isEa) 1 else 3
            }

            val multToken = when (definition.multiplierType) {
                "DME" -> q.sigInfo?.takeIf { it.length == 5 && it.all(Char::isDigit) }
                "GRID4" -> q.gridsquare?.take(4)?.uppercase()
                "PREFIX" -> prefix
                else -> q.sigInfo?.uppercase() ?: q.dxcc?.toString() ?: prefix
            }
            if (!multToken.isNullOrBlank()) {
                val multKey = if (definition.perBandMultipliers) "${q.band.lowercase()}:$multToken" else multToken
                mults.add(multKey)
            }
        }

        val multCount = mults.size.coerceAtLeast(if (valid > 0) 1 else 0)
        val total = when (definition.scoringMode) {
            ContestScoringMode.DISTANCE_KM_VHF -> points // URE V-UHF / IARU Reg 1 uses pure km sum
            else -> points * multCount
        }

        return ContestScoreSummary(
            contestId = definition.id,
            totalQsos = qsos.size,
            validQsos = valid,
            duplicateQsos = dupes,
            totalQsoPoints = points,
            totalMultipliers = multCount,
            totalScore = total,
            qsosPerBand = perBand
        )
    }
}

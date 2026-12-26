package org.ea2oy.omnishack.core.awards

import kotlinx.serialization.Serializable

@Serializable
enum class AwardProgram(val shortCode: String, val displayName: String) {
    POTA("POTA", "Parks on the Air (pota.app)"),
    LLOTA("LLOTA", "Lighthouses & Lightships on the Air (llota.app)"),
    SOTA("SOTA", "Summits on the Air"),
    WWFF("WWFF", "World Wide Flora & Fauna"),
    WWBOTA("WWBOTA", "Worldwide Bunkers on the Air / EABOTA"),
    DME("DME", "Diploma Municipios de España (URE)"),
    DVGE("DVGE", "Diploma Vértices Geodésicos de España (URE)"),
    DCE("DCE", "Diploma Castillos de España"),
    DMVE("DMVE", "Diploma Monumentos y Vestigios de España"),
    DEFE("DEFE", "Diploma Estaciones de Ferrocarril de España (ACRACB)"),
    FEA("FEA", "Diploma Faros de España"),
    DEE("DEE", "Diploma Ermitas de España"),
    DIE("DIE", "Diploma Islas de España"),
    WCA("WCA", "World Castles Award"),
    IOTA("IOTA", "Islands on the Air"),
    VUCC_SAT("VUCC", "VUCC Satélites / VHF-UHF")
}

data class ParsedAwardRef(
    val program: AwardProgram,
    val reference: String,
    val provinceCode: String? = null,
    val provinceName: String? = null
)

/**
 * Spain EA/URE + FEDI-EA/EURAO + Global *OTA Reference Classifier & Validator
 * (LOGBOOK-AND-PORTABLE-SPEC.md §3).
 */
object SpainAndPortableAwards {

    /** Official 52 Spanish INE province prefixes (01..52) -> (URE 2-letter abbr, Province Name). */
    val INE_PROVINCES: Map<String, Pair<String, String>> = mapOf(
        "01" to ("VI" to "Álava"),
        "02" to ("AB" to "Albacete"),
        "03" to ("A" to "Alicante"),
        "04" to ("AL" to "Almería"),
        "05" to ("AV" to "Ávila"),
        "06" to ("BA" to "Badajoz"),
        "07" to ("IB" to "Illes Balears"),
        "08" to ("B" to "Barcelona"),
        "09" to ("BU" to "Burgos"),
        "10" to ("CC" to "Cáceres"),
        "11" to ("CA" to "Cádiz"),
        "12" to ("CS" to "Castellón"),
        "13" to ("CR" to "Ciudad Real"),
        "14" to ("CO" to "Córdoba"),
        "15" to ("C" to "A Coruña"),
        "16" to ("CU" to "Cuenca"),
        "17" to ("GI" to "Girona"),
        "18" to ("GR" to "Granada"),
        "19" to ("GU" to "Guadalajara"),
        "20" to ("SS" to "Gipuzkoa"),
        "21" to ("H" to "Huelva"),
        "22" to ("HU" to "Huesca"),
        "23" to ("J" to "Jaén"),
        "24" to ("LE" to "León"),
        "25" to ("L" to "Lleida"),
        "26" to ("LO" to "La Rioja"),
        "27" to ("LU" to "Lugo"),
        "28" to ("M" to "Madrid"),
        "29" to ("MA" to "Málaga"),
        "30" to ("MU" to "Murcia"),
        "31" to ("NA" to "Navarra"),
        "32" to ("OR" to "Ourense"),
        "33" to ("O" to "Asturias"),
        "34" to ("P" to "Palencia"),
        "35" to ("GC" to "Las Palmas"),
        "36" to ("PO" to "Pontevedra"),
        "37" to ("SA" to "Salamanca"),
        "38" to ("TF" to "Santa Cruz de Tenerife"),
        "39" to ("S" to "Cantabria"),
        "40" to ("SG" to "Segovia"),
        "41" to ("SE" to "Sevilla"),
        "42" to ("SO" to "Soria"),
        "43" to ("T" to "Tarragona"),
        "44" to ("TE" to "Teruel"),
        "45" to ("TO" to "Toledo"),
        "46" to ("V" to "Valencia"),
        "47" to ("VA" to "Valladolid"),
        "48" to ("BI" to "Bizkaia"),
        "49" to ("ZA" to "Zamora"),
        "50" to ("Z" to "Zaragoza"),
        "51" to ("CE" to "Ceuta"),
        "52" to ("ML" to "Melilla")
    )

    val URE_PROVINCE_ABBREVIATIONS: Set<String> = INE_PROVINCES.values.map { it.first }.toSet()

    private val REGEX_DME = Regex("^(0[1-9]|[1-4][0-9]|5[0-2])[0-9]{3}$")
    private val REGEX_SOTA = Regex("^[A-Z0-9]{1,4}/[A-Z]{2}-[0-9]{3}$")
    private val REGEX_POTA = Regex("^[A-Z]{2}-[0-9]{4,5}$")
    private val REGEX_WWFF = Regex("^[A-Z0-9]{1,4}FF-[0-9]{4}$")
    private val REGEX_WWBOTA = Regex("^B/[A-Z0-9]{1,3}-[0-9]{4}$")
    private val REGEX_DVGE = Regex("^(VGE|DVGE)-[A-Z]{1,2}-[0-9]{3,4}$")
    private val REGEX_DCE = Regex("^(C|CE|DCE)-[A-Z]{1,2}-[0-9]{3,4}$")
    private val REGEX_DEFE = Regex("^(EFE|DEFE)-[A-Z]{1,2}-[0-9]{2,4}$")
    private val REGEX_FEA = Regex("^FEA-[0-9]{3,4}$")
    private val REGEX_DEE = Regex("^(EE|DEE)-[A-Z]{1,2}-[0-9]{3,4}$")
    private val REGEX_DMVE = Regex("^(MV|MVE|DMVE)-[A-Z]{1,2}-[0-9]{3,4}$")
    private val REGEX_IOTA = Regex("^(AF|AN|AS|EU|NA|OC|SA)-[0-9]{3}$")

    fun classifyReference(raw: String, preferLlota: Boolean = false): ParsedAwardRef? {
        val token = raw.trim().uppercase()
        if (token.isEmpty()) return null

        if (token.startsWith("LLOTA:")) {
            return ParsedAwardRef(AwardProgram.LLOTA, token.removePrefix("LLOTA:"))
        }
        if (token.startsWith("DME:")) {
            val code = token.removePrefix("DME:")
            val prov = INE_PROVINCES[code.take(2)]
            return ParsedAwardRef(AwardProgram.DME, code, prov?.first, prov?.second)
        }
        if (REGEX_DME.matches(token)) {
            val prov = INE_PROVINCES[token.take(2)]
            return ParsedAwardRef(AwardProgram.DME, token, prov?.first, prov?.second)
        }
        if (REGEX_SOTA.matches(token)) return ParsedAwardRef(AwardProgram.SOTA, token)
        if (REGEX_WWFF.matches(token)) return ParsedAwardRef(AwardProgram.WWFF, token)
        if (REGEX_WWBOTA.matches(token)) return ParsedAwardRef(AwardProgram.WWBOTA, token)
        if (REGEX_DVGE.matches(token)) return ParsedAwardRef(AwardProgram.DVGE, token)
        if (REGEX_DCE.matches(token)) return ParsedAwardRef(AwardProgram.DCE, token)
        if (REGEX_DEFE.matches(token)) return ParsedAwardRef(AwardProgram.DEFE, token)
        if (REGEX_FEA.matches(token)) return ParsedAwardRef(AwardProgram.FEA, token)
        if (REGEX_DEE.matches(token)) return ParsedAwardRef(AwardProgram.DEE, token)
        if (REGEX_DMVE.matches(token)) return ParsedAwardRef(AwardProgram.DMVE, token)
        if (REGEX_IOTA.matches(token)) return ParsedAwardRef(AwardProgram.IOTA, token)
        if (REGEX_POTA.matches(token)) {
            return ParsedAwardRef(if (preferLlota) AwardProgram.LLOTA else AwardProgram.POTA, token)
        }
        return null
    }

    fun isValidSpanishProvince(abbr: String): Boolean =
        abbr.trim().uppercase() in URE_PROVINCE_ABBREVIATIONS
}

package org.ea2oy.omnishack.features.portable

import kotlinx.serialization.Serializable
import org.ea2oy.omnishack.core.awards.AwardProgram
import org.ea2oy.omnishack.core.awards.LatLon
import org.ea2oy.omnishack.core.awards.MaidenheadGrid
import java.net.URLEncoder
import java.util.Locale

@Serializable
data class PortableReferencePoint(
    val id: String,
    val program: AwardProgram,
    val reference: String,
    val name: String,
    val lat: Double,
    val lon: Double,
    val altitudeMeters: Int = 0,
    val provinceOrRegion: String = "",
    val points: Int = 1,
    val notes: String = ""
)

data class NearbyReferenceMatch(
    val point: PortableReferencePoint,
    val distanceKm: Double,
    val bearingDeg: Double,
    val comboPartners: List<PortableReferencePoint> = emptyList()
) {
    val isCombo: Boolean get() = comboPartners.isNotEmpty()
    val comboLabel: String get() = "${comboPartners.size + 1}-fer"
}

@Serializable
data class LocalRepeaterInfo(
    val callsign: String,
    val name: String,
    val rxFreqMhz: Double,
    val txOffsetMhz: Double, // e.g. -0.600 or -7.600
    val mode: String, // FM, DMR, DSTAR, C4FM
    val ctcssHz: Float? = null,
    val colorCode: Int? = null,
    val lat: Double,
    val lon: Double
)

/**
 * Unified Offline Reference Finder, 2-fer/3-fer Combo Detector, Maps/OsmAnd Navigator,
 * GPX Exporter & CHIRP/OpenGD77 Repeater CSV Exporter (LOGBOOK-AND-PORTABLE-SPEC.md §6 & §7).
 */
object PortableReferenceFinder {

    /** Curated offline Northern Spain / EA starter catalog (extensible via JSON/CSV import). */
    val builtInSpainSampleCatalog: List<PortableReferencePoint> = listOf(
        PortableReferencePoint("pota_es0012", AwardProgram.POTA, "ES-0012", "Parque Natural de Urkiola", 43.1005, -2.6361, 712, "BI", 1, "Buen acceso en coche + vistas"),
        PortableReferencePoint("sota_ea2bi001", AwardProgram.SOTA, "EA2/BI-001", "Gorbeia (1482 m)", 43.0350, -2.7797, 1482, "BI/VI", 10, "Cumbre mítica EA2"),
        PortableReferencePoint("sota_ea2bi008", AwardProgram.SOTA, "EA2/BI-008", "Saibi (Urkiola)", 43.1020, -2.6390, 946, "BI", 6, "Combo directo con POTA ES-0012 y WWFF EAFF-0089"),
        PortableReferencePoint("wwff_eaff0089", AwardProgram.WWFF, "EAFF-0089", "Urkiola Parke Naturala", 43.1010, -2.6375, 720, "BI", 1, "Zona protegida WWFF"),
        PortableReferencePoint("llota_es0045", AwardProgram.LLOTA, "ES-0045", "Faro de Matxitxako", 43.4547, -2.7525, 122, "BI", 2, "Faro costero ideal HF sobre mar"),
        PortableReferencePoint("fea_0012", AwardProgram.FEA, "FEA-0012", "Faro Cabo Matxitxako", 43.4549, -2.7522, 122, "BI", 2, "Combo LLOTA + FEA + DME 48017"),
        PortableReferencePoint("dme_48020", AwardProgram.DME, "48020", "Bilbao (Bizkaia)", 43.2630, -2.9350, 19, "BI", 1),
        PortableReferencePoint("defe_bi001", AwardProgram.DEFE, "EFE-BI-001", "Estación Abando Indalecio Prieto", 43.2602, -2.9272, 15, "BI", 1),
        PortableReferencePoint("wwbota_ea0011", AwardProgram.WWBOTA, "B/EA-0011", "Búnker Cinturón de Hierro (Artxanda)", 43.2745, -2.9210, 250, "BI", 1),
        PortableReferencePoint("pota_es0025", AwardProgram.POTA, "ES-0025", "Picos de Europa", 43.1950, -4.8320, 1800, "O/S/LE", 1)
    )

    val builtInSpainSampleRepeaters: List<LocalRepeaterInfo> = listOf(
        LocalRepeaterInfo("ED2YAE", "R2 Bilbao (Oiz)", 145.650, -0.600, "FM", ctcssHz = 82.5f, lat = 43.229, lon = -2.590),
        LocalRepeaterInfo("ED2ZAA", "DMR BrandMeister Bizkaia", 438.425, -7.600, "DMR", colorCode = 1, lat = 43.274, lon = -2.921),
        LocalRepeaterInfo("ED2YAD", "R70 Vitoria / Zaldiaran", 439.150, -7.600, "FM", ctcssHz = 77.0f, lat = 42.796, lon = -2.735)
    )

    /**
     * Searches references near a GPS coordinate with optional program filter, text query, radius limit,
     * and automatic 2-fer/3-fer combo detection (within `comboRadiusMeters`).
     */
    fun findNearby(
        userLat: Double,
        userLon: Double,
        catalog: List<PortableReferencePoint> = builtInSpainSampleCatalog,
        maxRadiusKm: Double = 100.0,
        programs: Set<AwardProgram> = emptySet(),
        query: String = "",
        comboRadiusMeters: Double = 500.0
    ): List<NearbyReferenceMatch> {
        val origin = LatLon(userLat, userLon)
        val q = query.trim().lowercase()

        val filtered = catalog.filter { p ->
            (programs.isEmpty() || p.program in programs) &&
                (q.isEmpty() || p.reference.lowercase().contains(q) || p.name.lowercase().contains(q) || p.provinceOrRegion.lowercase().contains(q))
        }

        return filtered.mapNotNull { p ->
            val path = MaidenheadGrid.calculatePath(origin, LatLon(p.lat, p.lon))
            if (path.distanceKm > maxRadiusKm) return@mapNotNull null

            val partners = catalog.filter { other ->
                other.id != p.id && other.program != p.program &&
                    (MaidenheadGrid.calculatePath(LatLon(p.lat, p.lon), LatLon(other.lat, other.lon)).distanceKm * 1000.0) <= comboRadiusMeters
            }
            NearbyReferenceMatch(
                point = p,
                distanceKm = path.distanceKm,
                bearingDeg = path.shortPathAzimuthDeg,
                comboPartners = partners
            )
        }.sortedBy { it.distanceKm }
    }

    /** Builds a standard Android `geo:` URI compatible with Google Maps, OsmAnd, OruxMaps and Waze. */
    fun buildAndroidNavigationGeoUri(point: PortableReferencePoint): String {
        val label = URLEncoder.encode("${point.reference} ${point.name}", "UTF-8")
        return String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)", point.lat, point.lon, point.lat, point.lon, label)
    }

    /** Exports filtered references to standard GPX 1.1 waypoints for OsmAnd / OruxMaps / Garmin. */
    fun exportGpxWaypoints(points: List<PortableReferencePoint>): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<gpx version=\"1.1\" creator=\"OmniShack Android (GPLv3)\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
        for (p in points) {
            append(String.format(Locale.US, "  <wpt lat=\"%.6f\" lon=\"%.6f\">\n", p.lat, p.lon))
            append("    <ele>${p.altitudeMeters}</ele>\n")
            append("    <name>${p.reference}</name>\n")
            append("    <desc>${p.program.shortCode}: ${p.name}</desc>\n")
            append("  </wpt>\n")
        }
        append("</gpx>\n")
    }

    /**
     * Exports nearby repeaters directly to official CHIRP CSV format (ready to load into UV-K5, UV-5R, IC-7100, etc.).
     */
    fun exportRepeatersToChirpCsv(repeaters: List<LocalRepeaterInfo>): String = buildString {
        append("Location,Name,Frequency,Duplex,Offset,Tone,rToneFreq,cToneFreq,DtcsCode,DtcsPolarity,Mode,TStep,Comment\r\n")
        repeaters.forEachIndexed { idx, r ->
            val duplex = when {
                r.txOffsetMhz < -0.001 -> "-"
                r.txOffsetMhz > 0.001 -> "+"
                else -> ""
            }
            val offsetAbs = kotlin.math.abs(r.txOffsetMhz)
            val toneMode = if (r.ctcssHz != null) "Tone" else ""
            val toneFreq = r.ctcssHz ?: 88.5f
            append(
                String.format(
                    Locale.US,
                    "%d,%s,%.6f,%s,%.6f,%s,%.1f,%.1f,023,NN,%s,12.50,%s\r\n",
                    idx + 1, r.callsign, r.rxFreqMhz, duplex, offsetAbs, toneMode, toneFreq, toneFreq, r.mode, r.name
                )
            )
        }
    }
}

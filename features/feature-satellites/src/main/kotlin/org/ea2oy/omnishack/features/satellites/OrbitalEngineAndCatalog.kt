package org.ea2oy.omnishack.features.satellites

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@Serializable
enum class SatelliteCategory {
    FM_LEO,
    LINEAR_SSB_CW,
    GEO_QO100,
    ISS_ARISS,
    DIGITAL_DIGIPEATER,
    WEATHER_LRPT_SDR
}

@Serializable
data class SatelliteTransponder(
    val label: String,
    val uplinkCenterHz: Long,
    val downlinkCenterHz: Long,
    val uplinkMode: String,       // FM, LSB, USB, CW, GMSK, AFSK
    val downlinkMode: String,
    val inverting: Boolean = false,
    val ctcssToneHz: Float? = null,
    val armToneHz: Float? = null, // e.g. SO-50 74.4 Hz 2s arming tone
    val satModeCode: String = "V/U",
    val bandwidthHz: Long = 15_000L
)

@Serializable
data class OrbitalElements(
    val noradId: Int, // Supports >= 100,000 via CelesTrak OMM JSON
    val name: String,
    val lotwSatName: String,
    val epochUtcMillis: Long,
    val inclinationDeg: Double,
    val raanDeg: Double,
    val eccentricity: Double,
    val argPerigeeDeg: Double,
    val meanAnomalyDeg: Double,
    val meanMotionRevPerDay: Double,
    val isGeostationary: Boolean = false,
    val geoLongitudeDeg: Double? = null,
    val category: SatelliteCategory = SatelliteCategory.FM_LEO,
    val eclipseWarningRequired: Boolean = false,
    val transponders: List<SatelliteTransponder> = emptyList()
)

@Serializable
data class CelesTrakOmmJson(
    @SerialName("OBJECT_NAME") val objectName: String,
    @SerialName("NORAD_CAT_ID") val noradCatId: Int,
    @SerialName("EPOCH") val epochIso: String,
    @SerialName("MEAN_MOTION") val meanMotion: Double,
    @SerialName("ECCENTRICITY") val eccentricity: Double,
    @SerialName("INCLINATION") val inclination: Double,
    @SerialName("RA_OF_ASC_NODE") val raOfAscNode: Double,
    @SerialName("ARG_OF_PERICENTER") val argOfPericenter: Double,
    @SerialName("MEAN_ANOMALY") val meanAnomaly: Double
)

data class SatelliteLookAngle(
    val timestampUtcMs: Long,
    val azimuthDeg: Double,
    val elevationDeg: Double,
    val slantRangeKm: Double,
    val rangeRateKmPerSec: Double, // positive = receding, negative = approaching
    val subSatLatDeg: Double,
    val subSatLonDeg: Double,
    val altitudeKm: Double,
    val footprintRadiusKm: Double,
    val inEclipse: Boolean
) {
    val dopplerFactorBeta: Double get() = -(rangeRateKmPerSec * 1_000.0) / 299_792_458.0
}

data class SatellitePass(
    val satelliteName: String,
    val noradId: Int,
    val aosUtcMs: Long,
    val tcaUtcMs: Long,
    val losUtcMs: Long,
    val maxElevationDeg: Double,
    val aosAzimuthDeg: Double,
    val tcaAzimuthDeg: Double,
    val losAzimuthDeg: Double,
    val trajectoryPoints: List<Pair<Double, Double>> // (azDeg, elDeg) for Polar Radar
)

/**
 * Clean-room Offline Keplerian + J2 Secular Perturbation Orbital Propagator (GPL-3.0-or-later).
 * Parses both classic 2-line TLE and modern CelesTrak OMM JSON (supporting NORAD IDs >= 100,000),
 * computes exact Geostationary look angles (QO-100 25.9°E), LEO passes, slant range, range rate (Doppler)
 * and solar illumination/eclipse status.
 */
object OrbitalEngine {

    private const val MU_EARTH = 398600.4418 // km^3 / s^2
    private const val R_EARTH_KM = 6378.137
    private const val J2 = 1.08262668e-3
    private const val DEG2RAD = PI / 180.0
    private const val RAD2DEG = 180.0 / PI
    private val json = Json { ignoreUnknownKeys = true }

    fun parseOmmJson(rawJson: String, lotwName: String = ""): OrbitalElements {
        val omm = json.decodeFromString(CelesTrakOmmJson.serializer(), rawJson)
        val epochMs = parseIsoUtcMillis(omm.epochIso)
        return OrbitalElements(
            noradId = omm.noradCatId,
            name = omm.objectName.trim(),
            lotwSatName = lotwName.ifBlank { omm.objectName.trim() },
            epochUtcMillis = epochMs,
            inclinationDeg = omm.inclination,
            raanDeg = omm.raOfAscNode,
            eccentricity = omm.eccentricity,
            argPerigeeDeg = omm.argOfPericenter,
            meanAnomalyDeg = omm.meanAnomaly,
            meanMotionRevPerDay = omm.meanMotion
        )
    }

    fun parseTle(name: String, line1: String, line2: String, lotwName: String = name): OrbitalElements {
        val norad = line2.substring(2, 7).trim().toInt()
        val epochYear2 = line1.substring(18, 20).trim().toInt()
        val fullYear = if (epochYear2 < 57) 2000 + epochYear2 else 1900 + epochYear2
        val epochDay = line1.substring(20, 32).trim().toDouble()
        val epochMs = yearAndDayOfYearToUtcMs(fullYear, epochDay)

        val inc = line2.substring(8, 16).trim().toDouble()
        val raan = line2.substring(17, 25).trim().toDouble()
        val ecc = ("0." + line2.substring(26, 33).trim()).toDouble()
        val argP = line2.substring(34, 42).trim().toDouble()
        val meanAnom = line2.substring(43, 51).trim().toDouble()
        val meanMotion = line2.substring(52, 63).trim().toDouble()

        return OrbitalElements(
            noradId = norad,
            name = name.trim(),
            lotwSatName = lotwName.trim(),
            epochUtcMillis = epochMs,
            inclinationDeg = inc,
            raanDeg = raan,
            eccentricity = ecc,
            argPerigeeDeg = argP,
            meanAnomalyDeg = meanAnom,
            meanMotionRevPerDay = meanMotion
        )
    }

    /**
     * Computes instantaneous look angles (Az/El/Range/Doppler/Footprint/Eclipse) for any LEO/MEO/GEO satellite.
     */
    fun computeLookAngle(
        elements: OrbitalElements,
        obsLatDeg: Double,
        obsLonDeg: Double,
        obsAltKm: Double = 0.05,
        utcMs: Long
    ): SatelliteLookAngle {
        if (elements.isGeostationary && elements.geoLongitudeDeg != null) {
            return computeGeoLookAngle(elements.geoLongitudeDeg, obsLatDeg, obsLonDeg, obsAltKm, utcMs)
        }

        val p0 = propagateEcef(elements, utcMs)
        val p1 = propagateEcef(elements, utcMs + 1_000L)
        val obs = geodeticToEcef(obsLatDeg, obsLonDeg, obsAltKm)

        val dx0 = p0[0] - obs[0]
        val dy0 = p0[1] - obs[1]
        val dz0 = p0[2] - obs[2]
        val range0 = sqrt(dx0 * dx0 + dy0 * dy0 + dz0 * dz0)

        val dx1 = p1[0] - obs[0]
        val dy1 = p1[1] - obs[1]
        val dz1 = p1[2] - obs[2]
        val range1 = sqrt(dx1 * dx1 + dy1 * dy1 + dz1 * dz1)
        val rangeRateKmPerSec = range1 - range0 // 1-second finite difference

        val lat = obsLatDeg * DEG2RAD
        val lon = obsLonDeg * DEG2RAD
        val south = sin(lat) * cos(lon) * dx0 + sin(lat) * sin(lon) * dy0 - cos(lat) * dz0
        val east = -sin(lon) * dx0 + cos(lon) * dy0
        val up = cos(lat) * cos(lon) * dx0 + cos(lat) * sin(lon) * dy0 + sin(lat) * dz0

        val az = ((atan2(east, -south) * RAD2DEG) % 360.0 + 360.0) % 360.0
        val el = asin((up / range0).coerceIn(-1.0, 1.0)) * RAD2DEG

        val rSat = sqrt(p0[0] * p0[0] + p0[1] * p0[1] + p0[2] * p0[2])
        val subLat = asin((p0[2] / rSat).coerceIn(-1.0, 1.0)) * RAD2DEG
        val subLon = atan2(p0[1], p0[0]) * RAD2DEG
        val altKm = (rSat - R_EARTH_KM).coerceAtLeast(100.0)
        val footprintRadiusKm = R_EARTH_KM * acos((R_EARTH_KM / rSat).coerceIn(-1.0, 1.0))
        val inEclipse = isSatelliteInEarthShadow(p0, utcMs)

        return SatelliteLookAngle(
            timestampUtcMs = utcMs,
            azimuthDeg = az,
            elevationDeg = el,
            slantRangeKm = range0,
            rangeRateKmPerSec = rangeRateKmPerSec,
            subSatLatDeg = subLat,
            subSatLonDeg = subLon,
            altitudeKm = altKm,
            footprintRadiusKm = footprintRadiusKm,
            inEclipse = inEclipse
        )
    }

    /**
     * Predicts upcoming visible satellite passes above `minElevationDeg` within the next `hoursAhead`.
     */
    fun predictPasses(
        elements: OrbitalElements,
        obsLatDeg: Double,
        obsLonDeg: Double,
        startUtcMs: Long,
        hoursAhead: Int = 24,
        minElevationDeg: Double = 5.0,
        stepSec: Int = 30
    ): List<SatellitePass> {
        if (elements.isGeostationary) return emptyList()
        val passes = mutableListOf<SatellitePass>()
        val endUtcMs = startUtcMs + hoursAhead * 3_600_000L
        var t = startUtcMs
        var inPass = false
        var aosMs = 0L
        var aosAz = 0.0
        var tcaMs = 0L
        var tcaAz = 0.0
        var maxEl = -90.0
        var lastAz = 0.0
        val points = mutableListOf<Pair<Double, Double>>()

        while (t <= endUtcMs) {
            val look = computeLookAngle(elements, obsLatDeg, obsLonDeg, 0.05, t)
            if (look.elevationDeg >= 0.0) {
                if (!inPass) {
                    inPass = true
                    aosMs = t
                    aosAz = look.azimuthDeg
                    maxEl = look.elevationDeg
                    tcaMs = t
                    tcaAz = look.azimuthDeg
                    points.clear()
                }
                points.add(look.azimuthDeg to look.elevationDeg)
                if (look.elevationDeg > maxEl) {
                    maxEl = look.elevationDeg
                    tcaMs = t
                    tcaAz = look.azimuthDeg
                }
                lastAz = look.azimuthDeg
            } else if (inPass) {
                inPass = false
                if (maxEl >= minElevationDeg) {
                    passes.add(
                        SatellitePass(
                            satelliteName = elements.name,
                            noradId = elements.noradId,
                            aosUtcMs = aosMs,
                            tcaUtcMs = tcaMs,
                            losUtcMs = t,
                            maxElevationDeg = maxEl,
                            aosAzimuthDeg = aosAz,
                            tcaAzimuthDeg = tcaAz,
                            losAzimuthDeg = lastAz,
                            trajectoryPoints = points.toList()
                        )
                    )
                }
            }
            t += stepSec * 1_000L
        }
        return passes
    }

    private fun computeGeoLookAngle(
        satLonDeg: Double,
        obsLatDeg: Double,
        obsLonDeg: Double,
        obsAltKm: Double,
        utcMs: Long
    ): SatelliteLookAngle {
        val rGeo = 42_164.17 // km from Earth center
        val satLon = satLonDeg * DEG2RAD
        val satEcef = doubleArrayOf(rGeo * cos(satLon), rGeo * sin(satLon), 0.0)
        val obs = geodeticToEcef(obsLatDeg, obsLonDeg, obsAltKm)
        val dx = satEcef[0] - obs[0]
        val dy = satEcef[1] - obs[1]
        val dz = satEcef[2] - obs[2]
        val range = sqrt(dx * dx + dy * dy + dz * dz)

        val lat = obsLatDeg * DEG2RAD
        val lon = obsLonDeg * DEG2RAD
        val south = sin(lat) * cos(lon) * dx + sin(lat) * sin(lon) * dy - cos(lat) * dz
        val east = -sin(lon) * dx + cos(lon) * dy
        val up = cos(lat) * cos(lon) * dx + cos(lat) * sin(lon) * dy + sin(lat) * dz

        val az = ((atan2(east, -south) * RAD2DEG) % 360.0 + 360.0) % 360.0
        val el = asin((up / range).coerceIn(-1.0, 1.0)) * RAD2DEG

        return SatelliteLookAngle(
            timestampUtcMs = utcMs,
            azimuthDeg = az,
            elevationDeg = el,
            slantRangeKm = range,
            rangeRateKmPerSec = 0.0,
            subSatLatDeg = 0.0,
            subSatLonDeg = satLonDeg,
            altitudeKm = rGeo - R_EARTH_KM,
            footprintRadiusKm = 8_900.0,
            inEclipse = false
        )
    }

    private fun propagateEcef(el: OrbitalElements, utcMs: Long): DoubleArray {
        val dtSec = (utcMs - el.epochUtcMillis) / 1000.0
        val nRadPerSec = el.meanMotionRevPerDay * 2.0 * PI / 86_400.0
        val a = (MU_EARTH / (nRadPerSec * nRadPerSec)).pow(1.0 / 3.0)
        val inc = el.inclinationDeg * DEG2RAD
        val e = el.eccentricity
        val p = a * (1.0 - e * e)

        // J2 secular nodal precession & apsidal rotation (essential for multi-day LEO accuracy)
        val j2Factor = 1.5 * J2 * (R_EARTH_KM / p).pow(2) * nRadPerSec
        val raanDot = -j2Factor * cos(inc)
        val argPDot = j2Factor * (2.0 - 2.5 * sin(inc).pow(2))

        val raan = (el.raanDeg * DEG2RAD) + raanDot * dtSec
        val argP = (el.argPerigeeDeg * DEG2RAD) + argPDot * dtSec
        val meanAnom = ((el.meanAnomalyDeg * DEG2RAD) + nRadPerSec * dtSec) % (2.0 * PI)

        // Solve Kepler's equation M = E - e sin(E) via Newton-Raphson
        var E = meanAnom
        repeat(6) {
            val f = E - e * sin(E) - meanAnom
            val fp = 1.0 - e * cos(E)
            E -= f / fp
        }

        val cosE = cos(E)
        val sinE = sin(E)
        val trueAnom = atan2(sqrt(1.0 - e * e) * sinE, cosE - e)
        val r = a * (1.0 - e * cosE)
        val u = argP + trueAnom

        // ECI position
        val xEci = r * (cos(raan) * cos(u) - sin(raan) * sin(u) * cos(inc))
        val yEci = r * (sin(raan) * cos(u) + cos(raan) * sin(u) * cos(inc))
        val zEci = r * (sin(u) * sin(inc))

        // Rotate ECI -> ECEF by GMST
        val gmst = computeGmstRad(utcMs)
        val cosG = cos(gmst)
        val sinG = sin(gmst)
        return doubleArrayOf(
            xEci * cosG + yEci * sinG,
            -xEci * sinG + yEci * cosG,
            zEci
        )
    }

    private fun geodeticToEcef(latDeg: Double, lonDeg: Double, altKm: Double): DoubleArray {
        val lat = latDeg * DEG2RAD
        val lon = lonDeg * DEG2RAD
        val e2 = 0.00669437999014
        val n = R_EARTH_KM / sqrt(1.0 - e2 * sin(lat).pow(2))
        return doubleArrayOf(
            (n + altKm) * cos(lat) * cos(lon),
            (n + altKm) * cos(lat) * sin(lon),
            (n * (1.0 - e2) + altKm) * sin(lat)
        )
    }

    private fun computeGmstRad(utcMs: Long): Double {
        val jd = utcMs / 86_400_000.0 + 2440587.5
        val d = jd - 2451545.0
        val gmstDeg = (280.46061837 + 360.98564736629 * d) % 360.0
        return ((gmstDeg + 360.0) % 360.0) * DEG2RAD
    }

    private fun isSatelliteInEarthShadow(satEcef: DoubleArray, utcMs: Long): Boolean {
        val jd = utcMs / 86_400_000.0 + 2440587.5
        val n = jd - 2451545.0
        val meanLon = (280.460 + 0.9856474 * n) * DEG2RAD
        val g = (357.528 + 0.9856003 * n) * DEG2RAD
        val eclLon = meanLon + (1.915 * sin(g) + 0.020 * sin(2 * g)) * DEG2RAD
        val eps = 23.439 * DEG2RAD
        val sxEci = cos(eclLon)
        val syEci = cos(eps) * sin(eclLon)
        val szEci = sin(eps) * sin(eclLon)
        val gmst = computeGmstRad(utcMs)
        val sx = sxEci * cos(gmst) + syEci * sin(gmst)
        val sy = -sxEci * sin(gmst) + syEci * cos(gmst)
        val sz = szEci

        val dot = satEcef[0] * sx + satEcef[1] * sy + satEcef[2] * sz
        if (dot >= 0.0) return false // sunlit side
        val r2 = satEcef[0] * satEcef[0] + satEcef[1] * satEcef[1] + satEcef[2] * satEcef[2]
        val perpDist = sqrt((r2 - dot * dot).coerceAtLeast(0.0))
        return perpDist < R_EARTH_KM
    }

    private fun yearAndDayOfYearToUtcMs(year: Int, dayOfYear: Double): Long {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(year, java.util.Calendar.JANUARY, 1, 0, 0, 0)
        return cal.timeInMillis + ((dayOfYear - 1.0) * 86_400_000.0).toLong()
    }

    private fun parseIsoUtcMillis(iso: String): Long {
        val clean = iso.trim().substringBefore('.')
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        return runCatching { fmt.parse(clean)?.time ?: System.currentTimeMillis() }.getOrDefault(System.currentTimeMillis())
    }
}

/**
 * Built-in 2025–2026 Amateur Radio Satellite Presets (research/10-satelites-radioaficionados.md).
 */
object BuiltInSatelliteCatalog {

    val QO_100 = OrbitalElements(
        noradId = 43700,
        name = "QO-100 (Es'hail-2 NB)",
        lotwSatName = "QO-100",
        epochUtcMillis = 1766707200000L,
        inclinationDeg = 0.02,
        raanDeg = 0.0,
        eccentricity = 0.0001,
        argPerigeeDeg = 0.0,
        meanAnomalyDeg = 0.0,
        meanMotionRevPerDay = 1.0027,
        isGeostationary = true,
        geoLongitudeDeg = 25.9,
        category = SatelliteCategory.GEO_QO100,
        transponders = listOf(
            SatelliteTransponder("NB CW/Digi/SSB (250 kHz)", 2_400_150_000L, 10_489_650_000L, "USB", "USB", inverting = false, satModeCode = "S/X", bandwidthHz = 250_000L),
            SatelliteTransponder("NB FT8 / FT4 / JS8", 2_400_120_000L, 10_489_620_000L, "USB_DATA", "USB_DATA", inverting = false, satModeCode = "S/X", bandwidthHz = 10_000L)
        )
    )

    val ISS = OrbitalElements(
        noradId = 25544,
        name = "ISS (ARISS)",
        lotwSatName = "ISS",
        epochUtcMillis = 1766707200000L,
        inclinationDeg = 51.64,
        raanDeg = 120.0,
        eccentricity = 0.0005,
        argPerigeeDeg = 45.0,
        meanAnomalyDeg = 10.0,
        meanMotionRevPerDay = 15.50,
        category = SatelliteCategory.ISS_ARISS,
        transponders = listOf(
            SatelliteTransponder("FM Cross-Band Repeater", 145_990_000L, 437_800_000L, "FM", "FM", ctcssToneHz = 67.0f, satModeCode = "V/U"),
            SatelliteTransponder("ISS SSTV PD120", 145_800_000L, 145_800_000L, "FM", "FM", satModeCode = "V/V"),
            SatelliteTransponder("ISS APRS Digipeater", 145_825_000L, 145_825_000L, "FM", "FM", satModeCode = "V/V")
        )
    )

    val SO_50 = OrbitalElements(
        noradId = 27607,
        name = "SO-50 (SaudiSat-1C)",
        lotwSatName = "SO-50",
        epochUtcMillis = 1766707200000L,
        inclinationDeg = 64.56,
        raanDeg = 80.0,
        eccentricity = 0.005,
        argPerigeeDeg = 120.0,
        meanAnomalyDeg = 30.0,
        meanMotionRevPerDay = 14.76,
        category = SatelliteCategory.FM_LEO,
        transponders = listOf(
            SatelliteTransponder("FM Repeater (Arm 74.4Hz 2s)", 145_850_000L, 436_795_000L, "FM", "FM", ctcssToneHz = 67.0f, armToneHz = 74.4f, satModeCode = "V/U")
        )
    )

    val AO_91 = OrbitalElements(
        noradId = 43017,
        name = "AO-91 (RadFxSat / Fox-1B)",
        lotwSatName = "AO-91",
        epochUtcMillis = 1766707200000L,
        inclinationDeg = 97.6,
        raanDeg = 200.0,
        eccentricity = 0.025,
        argPerigeeDeg = 90.0,
        meanAnomalyDeg = 15.0,
        meanMotionRevPerDay = 14.84,
        category = SatelliteCategory.FM_LEO,
        eclipseWarningRequired = true, // NEVER TX during eclipse!
        transponders = listOf(
            SatelliteTransponder("FM Repeater (Solo Sol!)", 435_250_000L, 145_960_000L, "FM", "FM", ctcssToneHz = 67.0f, satModeCode = "U/V")
        )
    )

    val RS_44 = OrbitalElements(
        noradId = 44909,
        name = "RS-44 (DOSAAF-85 Lineal)",
        lotwSatName = "RS-44",
        epochUtcMillis = 1766707200000L,
        inclinationDeg = 82.5,
        raanDeg = 150.0,
        eccentricity = 0.021,
        argPerigeeDeg = 180.0,
        meanAnomalyDeg = 60.0,
        meanMotionRevPerDay = 12.79,
        category = SatelliteCategory.LINEAR_SSB_CW,
        transponders = listOf(
            SatelliteTransponder("SSB / CW / FT4 Invertido", 145_965_000L, 435_640_000L, "LSB", "USB", inverting = true, satModeCode = "V/U", bandwidthHz = 60_000L)
        )
    )

    val AMSAT_EA_SO127 = OrbitalElements(
        noradId = 62690,
        name = "HADES-SA / SO-127 (AMSAT-EA)",
        lotwSatName = "SO-127",
        epochUtcMillis = 1766707200000L,
        inclinationDeg = 97.4,
        raanDeg = 60.0,
        eccentricity = 0.001,
        argPerigeeDeg = 0.0,
        meanAnomalyDeg = 20.0,
        meanMotionRevPerDay = 15.18,
        category = SatelliteCategory.FM_LEO,
        transponders = listOf(
            SatelliteTransponder("AMSAT-EA FM / FSK", 145_925_000L, 436_663_000L, "FM", "FM", satModeCode = "V/U")
        )
    )

    val all: List<OrbitalElements> = listOf(QO_100, ISS, RS_44, SO_50, AO_91, AMSAT_EA_SO127)
}

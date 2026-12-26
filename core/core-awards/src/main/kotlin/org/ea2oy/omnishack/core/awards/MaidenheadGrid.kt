package org.ea2oy.omnishack.core.awards

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLon(val lat: Double, val lon: Double)

data class PathGeometry(
    val distanceKm: Double,
    val shortPathAzimuthDeg: Double,
    val longPathAzimuthDeg: Double
)

/**
 * Maidenhead Grid Locator (4 / 6 / 8 characters) and great-circle path calculator.
 */
object MaidenheadGrid {
    private const val EARTH_RADIUS_KM = 6371.0088

    fun fromLatLon(lat: Double, lon: Double, precision: Int = 6): String {
        val clampedLat = lat.coerceIn(-89.9999, 89.9999) + 90.0
        var adjLon = ((lon + 180.0) % 360.0 + 360.0) % 360.0

        val fieldLon = floor(adjLon / 20.0).toInt().coerceIn(0, 17)
        val fieldLat = floor(clampedLat / 10.0).toInt().coerceIn(0, 17)
        adjLon -= fieldLon * 20.0
        var remLat = clampedLat - fieldLat * 10.0

        val sqLon = floor(adjLon / 2.0).toInt().coerceIn(0, 9)
        val sqLat = floor(remLat / 1.0).toInt().coerceIn(0, 9)
        adjLon -= sqLon * 2.0
        remLat -= sqLat * 1.0

        val sb = StringBuilder(8)
        sb.append(('A'.code + fieldLon).toChar())
        sb.append(('A'.code + fieldLat).toChar())
        sb.append(('0'.code + sqLon).toChar())
        sb.append(('0'.code + sqLat).toChar())

        if (precision >= 6) {
            val subLon = floor(adjLon / (2.0 / 24.0)).toInt().coerceIn(0, 23)
            val subLat = floor(remLat / (1.0 / 24.0)).toInt().coerceIn(0, 23)
            adjLon -= subLon * (2.0 / 24.0)
            remLat -= subLat * (1.0 / 24.0)
            sb.append(('a'.code + subLon).toChar())
            sb.append(('a'.code + subLat).toChar())

            if (precision >= 8) {
                val extLon = floor(adjLon / (2.0 / 240.0)).toInt().coerceIn(0, 9)
                val extLat = floor(remLat / (1.0 / 240.0)).toInt().coerceIn(0, 9)
                sb.append(('0'.code + extLon).toChar())
                sb.append(('0'.code + extLat).toChar())
            }
        }
        return sb.toString()
    }

    fun toLatLon(grid: String): LatLon? {
        val g = grid.trim()
        if (g.length < 4) return null
        val c0 = g[0].uppercaseChar()
        val c1 = g[1].uppercaseChar()
        val c2 = g[2]
        val c3 = g[3]
        if (c0 !in 'A'..'R' || c1 !in 'A'..'R' || c2 !in '0'..'9' || c3 !in '0'..'9') return null

        var lon = (c0 - 'A') * 20.0 - 180.0 + (c2 - '0') * 2.0
        var lat = (c1 - 'A') * 10.0 - 90.0 + (c3 - '0') * 1.0

        if (g.length >= 6) {
            val c4 = g[4].lowercaseChar()
            val c5 = g[5].lowercaseChar()
            if (c4 !in 'a'..'x' || c5 !in 'a'..'x') return null
            lon += (c4 - 'a') * (2.0 / 24.0)
            lat += (c5 - 'a') * (1.0 / 24.0)
            if (g.length >= 8 && g[6] in '0'..'9' && g[7] in '0'..'9') {
                lon += (g[6] - '0') * (2.0 / 240.0) + (1.0 / 240.0)
                lat += (g[7] - '0') * (1.0 / 240.0) + (0.5 / 240.0)
            } else {
                lon += 1.0 / 24.0
                lat += 0.5 / 24.0
            }
        } else {
            lon += 1.0
            lat += 0.5
        }
        return LatLon(lat, lon)
    }

    fun calculatePath(from: LatLon, to: LatLon): PathGeometry {
        val lat1 = Math.toRadians(from.lat)
        val lat2 = Math.toRadians(to.lat)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(to.lon - from.lon)

        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        val distKm = EARTH_RADIUS_KM * c

        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val brng = ((Math.toDegrees(atan2(y, x)) % 360.0) + 360.0) % 360.0
        val longPath = (brng + 180.0) % 360.0
        return PathGeometry(
            distanceKm = (distKm * 10.0).roundToInt() / 10.0,
            shortPathAzimuthDeg = (brng * 10.0).roundToInt() / 10.0,
            longPathAzimuthDeg = (longPath * 10.0).roundToInt() / 10.0
        )
    }

    fun calculatePathBetweenGrids(fromGrid: String, toGrid: String): PathGeometry? {
        val a = toLatLon(fromGrid) ?: return null
        val b = toLatLon(toGrid) ?: return null
        return calculatePath(a, b)
    }
}

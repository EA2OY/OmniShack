package org.ea2oy.omnishack.features.portable

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan

enum class PortableMapLayer(
    val id: String,
    val label: String,
    val attribution: String,
    val maxZoom: Int
) {
    OSM_STANDARD(
        id = "osm",
        label = "Mapa OSM",
        attribution = "© OpenStreetMap contributors",
        maxZoom = 16
    ),
    OPENTOPO(
        id = "opentopo",
        label = "Topográfico",
        attribution = "© OpenTopoMap (CC-BY-SA) · © OSM",
        maxZoom = 15
    ),
    TACTICAL_RADAR(
        id = "radar",
        label = "Radar Offline",
        attribution = "Modo offline sin red",
        maxZoom = 14
    )
}

/**
 * Pure Web Mercator (EPSG:3857) Slippy Map tile math (standard 256×256 px tiles used by
 * OpenStreetMap and OpenTopoMap). 100% JVM-testable and zero external dependencies (GPL-3.0-or-later).
 */
object OsmMercatorMath {
    const val TILE_SIZE_PX = 256.0
    const val MIN_LAT = -85.05112878
    const val MAX_LAT = 85.05112878

    fun latLonToTileDouble(latDeg: Double, lonDeg: Double, zoom: Int): Pair<Double, Double> {
        val clampedLat = latDeg.coerceIn(MIN_LAT, MAX_LAT)
        val n = 2.0.pow(zoom)
        val x = ((lonDeg + 180.0) / 360.0) * n
        val latRad = clampedLat * PI / 180.0
        val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
        return x to y
    }

    fun tileDoubleToLatLon(tileX: Double, tileY: Double, zoom: Int): Pair<Double, Double> {
        val n = 2.0.pow(zoom)
        val lon = (tileX / n) * 360.0 - 180.0
        val latRad = atan(sinh(PI * (1.0 - 2.0 * tileY / n)))
        val lat = latRad * 180.0 / PI
        return lat.coerceIn(MIN_LAT, MAX_LAT) to lon.coerceIn(-180.0, 180.0)
    }

    fun buildTileUrl(layer: PortableMapLayer, zoom: Int, x: Int, y: Int): String? = when (layer) {
        PortableMapLayer.OSM_STANDARD -> "https://tile.openstreetmap.org/$zoom/$x/$y.png"
        PortableMapLayer.OPENTOPO -> "https://a.tile.opentopomap.org/$zoom/$x/$y.png"
        PortableMapLayer.TACTICAL_RADAR -> null
    }

    fun recommendedZoomForRadiusKm(radiusKm: Double): Int = when {
        radiusKm <= 60.0 -> 9
        radiusKm <= 220.0 -> 7
        radiusKm <= 550.0 -> 6
        else -> 5
    }

    fun wrapTileX(x: Int, zoom: Int): Int {
        val n = 1 shl zoom
        return ((x % n) + n) % n
    }

    fun isValidTileY(y: Int, zoom: Int): Boolean {
        val n = 1 shl zoom
        return y in 0 until n
    }
}

/**
 * Two-level (RAM LruCache + persistent disk cache) OpenStreetMap / OpenTopoMap tile fetcher.
 * Complies with OSM Tile Usage Policy via explicit User-Agent and caches tiles locally for offline SOTA/POTA use.
 */
class OsmTileCacheLoader(context: Context) {
    private val diskRoot = File(context.cacheDir, "osm_tiles").apply { mkdirs() }
    private val memCache = object : LruCache<String, Bitmap>(72) {}
    private val inFlight: MutableSet<String> = Collections.synchronizedSet(HashSet())

    fun getCachedOrRequest(
        layer: PortableMapLayer,
        zoom: Int,
        x: Int,
        y: Int,
        scope: CoroutineScope,
        onTileReady: () -> Unit
    ): Bitmap? {
        if (layer == PortableMapLayer.TACTICAL_RADAR) return null
        if (!OsmMercatorMath.isValidTileY(y, zoom)) return null
        val wrappedX = OsmMercatorMath.wrapTileX(x, zoom)
        val key = "${layer.id}_${zoom}_${wrappedX}_${y}"

        memCache.get(key)?.let { return it }

        if (inFlight.add(key)) {
            scope.launch(Dispatchers.IO) {
                try {
                    val diskFile = File(diskRoot, "${layer.id}/$zoom/$wrappedX/$y.png")
                    var bmp: Bitmap? = null
                    if (diskFile.exists() && diskFile.length() > 128L) {
                        bmp = BitmapFactory.decodeFile(diskFile.absolutePath)
                    }
                    if (bmp == null) {
                        val urlStr = OsmMercatorMath.buildTileUrl(layer, zoom, wrappedX, y)
                        if (urlStr != null) {
                            val bytes = fetchTileBytes(urlStr)
                            if (bytes != null && bytes.size > 128) {
                                diskFile.parentFile?.mkdirs()
                                runCatching { diskFile.writeBytes(bytes) }
                                bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            }
                        }
                    }
                    if (bmp != null) {
                        memCache.put(key, bmp)
                        withContext(Dispatchers.Main) { onTileReady() }
                    }
                } catch (_: Exception) {
                    // Offline or transient network error: keep silent and render clean map grid
                } finally {
                    inFlight.remove(key)
                }
            }
        }
        return null
    }

    private fun fetchTileBytes(urlStr: String): ByteArray? {
        val conn = (URL(urlStr).openConnection() as? HttpURLConnection) ?: return null
        return try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 5_000
            conn.readTimeout = 6_000
            conn.setRequestProperty("User-Agent", "OmniShack/1.1.2 (Android Amateur Radio; https://github.com/EA2OY/OmniShack)")
            conn.setRequestProperty("Accept", "image/png,image/*;q=0.8")
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { it.readBytes() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }
}

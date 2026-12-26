package org.ea2oy.omnishack.features.portable

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class OsmSlippyMapTest {

    @Test
    fun `web mercator projection round-trips Pamplona IN92 accurately`() {
        val lat = 42.8168
        val lon = -1.6432
        for (z in listOf(5, 7, 10, 14)) {
            val (tx, ty) = OsmMercatorMath.latLonToTileDouble(lat, lon, z)
            val (rLat, rLon) = OsmMercatorMath.tileDoubleToLatLon(tx, ty, z)
            assertTrue("Lat mismatch at z=$z: $rLat vs $lat", abs(rLat - lat) < 1e-5)
            assertTrue("Lon mismatch at z=$z: $rLon vs $lon", abs(rLon - lon) < 1e-5)
        }
    }

    @Test
    fun `osm and opentopomap tile urls and wrapping are valid`() {
        assertEquals(
            "https://tile.openstreetmap.org/7/63/47.png",
            OsmMercatorMath.buildTileUrl(PortableMapLayer.OSM_STANDARD, 7, 63, 47)
        )
        assertEquals(
            "https://a.tile.opentopomap.org/9/253/189.png",
            OsmMercatorMath.buildTileUrl(PortableMapLayer.OPENTOPO, 9, 253, 189)
        )
        assertNull(OsmMercatorMath.buildTileUrl(PortableMapLayer.TACTICAL_RADAR, 7, 63, 47))
        assertEquals(127, OsmMercatorMath.wrapTileX(-1, 7))
        assertEquals(0, OsmMercatorMath.wrapTileX(128, 7))
    }
}

package org.ea2oy.omnishack.core.awards

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AwardsAndGridTest {

    @Test
    fun maidenheadRoundTripAndPathCalculation() {
        // Pamplona / Navarra (EA2): ~42.8125 N, -1.6458 W -> IN92et
        val grid = MaidenheadGrid.fromLatLon(42.8125, -1.6458, precision = 6)
        assertThat(grid.uppercase()).startsWith("IN92")

        val decoded = MaidenheadGrid.toLatLon(grid)
        assertThat(decoded).isNotNull()
        assertThat(decoded!!.lat).isWithin(0.05).of(42.8125)
        assertThat(decoded.lon).isWithin(0.08).of(-1.6458)

        // IN92 to FN31 (New England, USA) ~5500-5900 km, West-North-West azimuth (~290-300 deg)
        val path = MaidenheadGrid.calculatePathBetweenGrids("IN92", "FN31")
        assertThat(path).isNotNull()
        assertThat(path!!.distanceKm).isIn(com.google.common.collect.Range.closed(5200.0, 6200.0))
        assertThat(path.shortPathAzimuthDeg).isIn(com.google.common.collect.Range.closed(280.0, 310.0))
    }

    @Test
    fun compoundCallsignParserResolvesPortableAndCeptPrefixes() {
        val p1 = CallsignParser.parse("EA2OY/P")!!
        assertThat(p1.baseCall).isEqualTo("EA2OY")
        assertThat(p1.lookupPrefix).isEqualTo("EA2OY")
        assertThat(p1.isPortable).isTrue()

        val p2 = CallsignParser.parse("EA8/DL1ABC/P")!!
        assertThat(p2.baseCall).isEqualTo("DL1ABC")
        assertThat(p2.lookupPrefix).isEqualTo("EA8")
        assertThat(p2.isPortable).isTrue()

        val p3 = CallsignParser.parse("F/EA2OY/QRP")!!
        assertThat(p3.baseCall).isEqualTo("EA2OY")
        assertThat(p3.lookupPrefix).isEqualTo("F")
        assertThat(p3.isQrp).isTrue()
    }

    @Test
    fun bundledBigCtyDatabaseResolvesSpainCanaryBalearicAndInternationalCalls() {
        val db = CtyDatDatabase.loadBundled()
        assertThat(db.entityCount).isAtLeast(300)

        val ea2 = db.lookup("EA2OY/P")
        assertThat(ea2).isNotNull()
        assertThat(ea2!!.name).contains("Spain")
        assertThat(ea2.cqZone).isEqualTo(14)
        assertThat(ea2.continent).isEqualTo("EU")

        val ea8 = db.lookup("EA8/DL1ABC")
        assertThat(ea8).isNotNull()
        assertThat(ea8!!.name).contains("Canary")
        assertThat(ea8.continent).isEqualTo("AF")

        val ea6 = db.lookup("EA6ABC")
        assertThat(ea6).isNotNull()
        assertThat(ea6!!.name).contains("Balearic")

        val ja = db.lookup("JA1XYZ")
        assertThat(ja).isNotNull()
        assertThat(ja!!.name).contains("Japan")
        assertThat(ja.cqZone).isEqualTo(25)
    }
}

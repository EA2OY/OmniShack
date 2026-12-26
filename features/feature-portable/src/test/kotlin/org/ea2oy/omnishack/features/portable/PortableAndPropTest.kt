package org.ea2oy.omnishack.features.portable

import com.google.common.truth.Truth.assertThat
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.ea2oy.omnishack.core.awards.AwardProgram
import org.junit.Test

class PortableAndPropTest {

    @Test
    fun referenceFinderDetectsNearby2Fer3FerCombosNavUriGpxAndChirpCsv() {
        // Near Urkiola (Bizkaia) -> should detect ES-0012 (POTA) + EA2/BI-008 (SOTA) + EAFF-0089 (WWFF) as 3-fer!
        val results = PortableReferenceFinder.findNearby(
            userLat = 43.1005,
            userLon = -2.6361,
            maxRadiusKm = 150.0,
            comboRadiusMeters = 600.0
        )
        assertThat(results).isNotEmpty()
        val urkiola = results.first { it.point.reference == "ES-0012" }
        assertThat(urkiola.isCombo).isTrue()
        assertThat(urkiola.comboPartners.map { it.reference }).containsAtLeast("EA2/BI-008", "EAFF-0089")

        val geoUri = PortableReferenceFinder.buildAndroidNavigationGeoUri(urkiola.point)
        assertThat(geoUri).startsWith("geo:43.100500,-2.636100?q=")

        val gpx = PortableReferenceFinder.exportGpxWaypoints(listOf(urkiola.point))
        assertThat(gpx).contains("<gpx version=\"1.1\"")
        assertThat(gpx).contains("<name>ES-0012</name>")

        val chirp = PortableReferenceFinder.exportRepeatersToChirpCsv(PortableReferenceFinder.builtInSpainSampleRepeaters)
        assertThat(chirp).contains("Location,Name,Frequency,Duplex,Offset")
        assertThat(chirp).contains("ED2YAE,145.650000,-,0.600000,Tone,82.5")
    }

    @Test
    fun threeLayerSpotterFallsBackFromHttpToSmsToSotamatFt8() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))
            val spotter = ThreeLayerSpotter()
            val req = PortableSpotRequest("EA2OY/P", AwardProgram.POTA, "ES-0012", 14_285.0, "SSB")

            // Layer 1: Internet HTTP API
            val r1 = spotter.dispatchSpot(req, hasInternet = true, hasSmsSignal = true, potaSpotUrl = server.url("/spot").toString())
            assertThat(r1.layerUsed).isEqualTo(SpottingLayerUsed.LAYER_1_HTTP_API)
            assertThat(r1.deliveredDirectly).isTrue()

            // Layer 2: No internet, SMS available
            val r2 = spotter.dispatchSpot(req, hasInternet = false, hasSmsSignal = true)
            assertThat(r2.layerUsed).isEqualTo(SpottingLayerUsed.LAYER_2_SMS_GATEWAY)
            assertThat(r2.formattedPayload).contains("!ES-0012 EA2OY/P 14285.0 SSB")

            // Layer 3: Total off-grid -> SOTAmat FT8 frame (<= 13 chars)
            val r3 = spotter.dispatchSpot(req, hasInternet = false, hasSmsSignal = false)
            assertThat(r3.layerUsed).isEqualTo(SpottingLayerUsed.LAYER_3_SOTAMAT_FT8_OFFGRID)
            assertThat(r3.formattedPayload).isEqualTo("STM EA2OY S1")
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun ncdxfBeaconClockCyclesAll5BandsSynchronously() {
        val atZero = PropagationAndBeacons.activeBeaconsAtUtc(0L)
        assertThat(atZero).hasSize(5)
        assertThat(atZero[0].bandLabel).isEqualTo("20m")
        assertThat(atZero[0].beacon.callsign).isEqualTo("4U1UN")
        assertThat(atZero[0].secondsRemainingInSlot).isEqualTo(10)

        // 10 seconds later, 4U1UN moves to 17m and VE8AT starts on 20m!
        val at10s = PropagationAndBeacons.activeBeaconsAtUtc(10_000L)
        assertThat(at10s[0].beacon.callsign).isEqualTo("VE8AT") // 20m
        assertThat(at10s[1].beacon.callsign).isEqualTo("4U1UN") // 17m

        assertThat(PropagationAndBeacons.estimateHfBandCondition(sfi = 165, kIndex = 1, isHighBand20mTo10m = true)).contains("EXCELENTE")
        assertThat(PropagationAndBeacons.estimateHfBandCondition(sfi = 165, kIndex = 6, isHighBand20mTo10m = true)).contains("POBRE")
    }
}

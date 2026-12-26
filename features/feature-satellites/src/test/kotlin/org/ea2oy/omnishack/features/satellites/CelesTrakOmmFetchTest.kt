package org.ea2oy.omnishack.features.satellites

import com.google.common.truth.Truth.assertThat
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Test

class CelesTrakOmmFetchTest {

    @Test
    fun fetchesAndMergesFreshCelesTrakOmmJsonIntoBuiltInCatalog() {
        val server = MockWebServer()
        val sampleJson = """
            [
              {
                "OBJECT_NAME": "ISS (ZARYA)",
                "NORAD_CAT_ID": 25544,
                "EPOCH": "2026-12-26T00:00:00.000000",
                "MEAN_MOTION": 15.50123456,
                "ECCENTRICITY": 0.0005123,
                "INCLINATION": 51.6415,
                "RA_OF_ASC_NODE": 120.45,
                "ARG_OF_PERICENTER": 45.12,
                "MEAN_ANOMALY": 310.5
              }
            ]
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(sampleJson))
        server.start()
        try {
            val client = SatelliteLiveFeedsClient()
            val (merged, updatedCount) = client.fetchAndMergeCelesTrakOmm(
                endpointUrl = server.url("/omm.json").toString()
            )
            assertThat(updatedCount).isEqualTo(1)
            val iss = merged.first { it.noradId == 25544 }
            assertThat(iss.meanMotionRevPerDay).isWithin(0.0001).of(15.50123456)
            // Must preserve ISS transponders & LoTW name!
            assertThat(iss.lotwSatName).isEqualTo("ISS")
            assertThat(iss.transponders).isNotEmpty()
        } finally {
            server.shutdown()
        }
    }
}

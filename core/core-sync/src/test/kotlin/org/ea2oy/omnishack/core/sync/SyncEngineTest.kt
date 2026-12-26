package org.ea2oy.omnishack.core.sync

import com.google.common.truth.Truth.assertThat
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.ea2oy.omnishack.core.model.QsoRecord
import org.junit.Test
import java.security.KeyPairGenerator
import java.util.zip.GZIPInputStream

class SyncEngineTest {

    private fun sampleQso() = QsoRecord(
        call = "F5ABC",
        band = "20m",
        freqHz = 14_075_500L,
        mode = "FT8",
        qsoDate = "20261226",
        timeOn = "051500",
        rstSent = "-08",
        rstRcvd = "-11",
        gridsquare = "JN18",
        stationCallsign = "EA2OY"
    )

    @Test
    fun fanOutUploadsToQrzClubLogAndWavelogAgainstMockWebServer() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(200).setBody("RESULT=OK&LOGID=123456"))
            server.enqueue(MockResponse().setResponseCode(200).setBody("OK"))
            server.enqueue(MockResponse().setResponseCode(201).setBody("""{"status":"created"}"""))

            val engine = SyncFanOutEngine()
            val configs = listOf(
                SyncServiceConfig(SyncService.QRZ_LOGBOOK, enabled = true, endpointUrl = server.url("/qrz").toString(), apiKey = "TEST-KEY"),
                SyncServiceConfig(SyncService.CLUB_LOG, enabled = true, endpointUrl = server.url("/clublog").toString(), username = "ea2oy@example.com", password = "pw", apiKey = "API"),
                SyncServiceConfig(SyncService.WAVELOG_CLOUDLOG, enabled = true, endpointUrl = server.url("/api/qso").toString(), apiKey = "WL-KEY", stationProfileId = "2")
            )

            val results = engine.uploadQsoToAllEnabled(sampleQso(), configs)
            assertThat(results).hasSize(3)
            assertThat(results.all { it.success }).isTrue()

            val r1 = server.takeRequest()
            assertThat(r1.body.readUtf8()).contains("ACTION=INSERT")
            val r2 = server.takeRequest()
            assertThat(r2.body.readUtf8()).contains("F5ABC")
            val r3 = server.takeRequest()
            assertThat(r3.body.readUtf8()).contains("\"station_profile_id\":\"2\"")
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun eqslStrictRateLimiterBlocksRapidBackToBackRequests() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(200).setBody("Result: 1 out of 1 records added"))
            server.enqueue(MockResponse().setResponseCode(200).setBody("Result: 1 out of 1 records added"))

            var fakeNow = 100_000L
            val engine = SyncFanOutEngine(clockMsProvider = { fakeNow })
            val cfg = SyncServiceConfig(SyncService.EQSL_CC, enabled = true, endpointUrl = server.url("/eqsl").toString(), username = "EA2OY", password = "pw")

            val first = engine.uploadQso(sampleQso(), cfg)
            assertThat(first.success).isTrue()

            // 3 seconds later -> MUST be blocked by local 11.5 s anti-ban guard!
            fakeNow += 3_000L
            val secondBlocked = engine.uploadQso(sampleQso(), cfg)
            assertThat(secondBlocked.success).isFalse()
            assertThat(secondBlocked.httpCode).isEqualTo(429)
            assertThat(secondBlocked.retryable).isTrue()

            // 12 seconds after first -> allowed!
            fakeNow += 9_000L
            val thirdOk = engine.uploadQso(sampleQso(), cfg)
            assertThat(thirdOk.success).isTrue()
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun lotwTq8SignerProducesValidGzippedSignedGabbiPayload() {
        val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val keyPair = kpg.generateKeyPair()
        val gzBytes = LotwCertificateBridge.buildSignedTq8Payload(
            qsos = listOf(sampleQso()),
            myGrid = "IN92",
            privateKey = keyPair.private,
            certSerialHex = "ABCD1234"
        )
        val gunzipped = GZIPInputStream(gzBytes.inputStream()).bufferedReader().readText()
        assertThat(gunzipped).contains("<REC_TYPE:4>tQSO")
        assertThat(gunzipped).contains("<CALL:5>F5ABC")
        assertThat(gunzipped).contains("<SIGN_LOTW_V2.0:")
    }
}

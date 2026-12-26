package org.ea2oy.omnishack.features.satellites

import com.google.common.truth.Truth.assertThat
import org.ea2oy.omnishack.core.logbook.AdifCodec
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class SatelliteSuiteTest {

    @Test
    fun qo100GeostationaryLookAnglesFromNorthernSpainAreAccurate() {
        // Bilbao / Northern Spain: 43.26°N, -2.93°W looking at QO-100 (25.9°E) -> Az ~142°, El ~31°
        val look = OrbitalEngine.computeLookAngle(
            elements = BuiltInSatelliteCatalog.QO_100,
            obsLatDeg = 43.26,
            obsLonDeg = -2.93,
            utcMs = 1766707200000L
        )
        assertThat(look.azimuthDeg).isWithin(3.0).of(142.0)
        assertThat(look.elevationDeg).isWithin(3.0).of(31.5)
        assertThat(look.slantRangeKm).isWithin(500.0).of(38_600.0)
        assertThat(look.rangeRateKmPerSec).isEqualTo(0.0)
    }

    @Test
    fun celestrakOmmJsonSupportsNoradIdsAbove100000AndPredictsIssPasses() {
        val ommJson = """
            {
              "OBJECT_NAME": "FUTURE-SAT-100K",
              "NORAD_CAT_ID": 105432,
              "EPOCH": "2026-12-26T00:00:00.000000",
              "MEAN_MOTION": 15.20,
              "ECCENTRICITY": 0.0008,
              "INCLINATION": 97.4,
              "RA_OF_ASC_NODE": 45.0,
              "ARG_OF_PERICENTER": 12.0,
              "MEAN_ANOMALY": 0.0
            }
        """.trimIndent()
        val parsed = OrbitalEngine.parseOmmJson(ommJson)
        assertThat(parsed.noradId).isEqualTo(105432)
        assertThat(parsed.name).isEqualTo("FUTURE-SAT-100K")

        val passes = OrbitalEngine.predictPasses(
            elements = BuiltInSatelliteCatalog.ISS,
            obsLatDeg = 43.26,
            obsLonDeg = -2.93,
            startUtcMs = BuiltInSatelliteCatalog.ISS.epochUtcMillis,
            hoursAhead = 24,
            minElevationDeg = 5.0
        )
        assertThat(passes).isNotEmpty()
        assertThat(passes.first().maxElevationDeg).isAtLeast(5.0)
    }

    @Test
    fun dopplerControllerHandlesInvertingRs44Qo100OffsetsHalfDuplexTxFreezeAndLotwAdif() {
        // Approaching satellite at -6 km/s -> +Doppler on RX, -Doppler on TX
        val approaching = SatelliteLookAngle(
            timestampUtcMs = 0L, azimuthDeg = 180.0, elevationDeg = 25.0,
            slantRangeKm = 1200.0, rangeRateKmPerSec = -6.0,
            subSatLatDeg = 40.0, subSatLonDeg = 0.0, altitudeKm = 1500.0,
            footprintRadiusKm = 3000.0, inEclipse = false
        )

        // 1) RS-44 inverting linear transponder with +5000 Hz user dial tuning -> UL moves -5000 Hz!
        val rs44Ctrl = SatelliteDopplerController(DopplerRigTopology.HALF_DUPLEX_SPLIT)
        val rs44Tp = BuiltInSatelliteCatalog.RS_44.transponders.first()
        val sol = rs44Ctrl.computeFrequencies(rs44Tp, approaching, userDialOffsetHz = 5_000L)
        assertThat(sol.rxDopplerShiftHz).isGreaterThan(8_000L) // ~+8.7 kHz at 435 MHz
        assertThat(sol.txDopplerShiftHz).isLessThan(-2_500L)   // ~-2.9 kHz at 145 MHz
        // Half-duplex rule: MUST freeze CAT while transmitting!
        val (rxDuringTx, txDuringTx) = rs44Ctrl.shouldDispatchCatUpdate(sol, isFmMode = false, isTransmitting = true)
        assertThat(rxDuringTx).isFalse()
        assertThat(txDuringTx).isFalse()

        // 2) QO-100 LNB 9750 MHz + Upconverter 432->2400 MHz + strict LoTW ADIF export
        val qoCtrl = SatelliteDopplerController(
            topology = DopplerRigTopology.FULL_DUPLEX_MAIN_SUB,
            loOffsets = TransverterLoOffsetConfig.QO100_LNB9750_TX432
        )
        val qoTp = BuiltInSatelliteCatalog.QO_100.transponders.first()
        val qoSol = qoCtrl.computeFrequencies(
            qoTp,
            approaching.copy(rangeRateKmPerSec = 0.0)
        )
        assertThat(qoSol.radioRxHz).isEqualTo(739_650_000L)
        assertThat(qoSol.radioTxHz).isEqualTo(432_150_000L)

        val qso = SatelliteDopplerController.buildSatelliteQsoRecord(
            workedCall = "DL1ABC", workedGrid = "JO31", myCall = "EA2OY", myGrid = "IN92",
            satellite = BuiltInSatelliteCatalog.QO_100, transponder = qoTp, solution = qoSol,
            qsoDateYyyymmdd = "20261226", timeOnHhmmss = "051500", myVuccGrids = "IN82,IN83"
        )
        val adif = AdifCodec.exportAdif(listOf(qso))
        assertThat(adif).contains("<PROP_MODE:3>SAT")
        assertThat(adif).contains("<SAT_NAME:6>QO-100")
        assertThat(adif).contains("<BAND:4>13cm")
        assertThat(adif).contains("<BAND_RX:3>3cm")
        assertThat(adif).contains("<FREQ_RX:12>10489.650000")
        assertThat(adif).contains("<MY_VUCC_GRIDS:9>IN82,IN83")
    }

    @Test
    fun rotatorProtocolsFlipModeDeadbandAndTcpRotctldLoopbackWork() {
        val flipped = RotatorProtocolCodec.applyFlipMode180(azDeg = 45.0, elDeg = 75.0, flipActive = true)
        assertThat(flipped.azimuthDeg).isWithin(0.01).of(225.0)
        assertThat(flipped.elevationDeg).isWithin(0.01).of(105.0)

        assertThat(RotatorProtocolCodec.exceedsDeadband(RotatorPosition(10.0, 20.0), RotatorPosition(11.5, 21.0), 3.0)).isFalse()
        assertThat(RotatorProtocolCodec.exceedsDeadband(RotatorPosition(359.0, 20.0), RotatorPosition(1.0, 20.0), 3.0)).isFalse()
        assertThat(RotatorProtocolCodec.exceedsDeadband(RotatorPosition(10.0, 20.0), RotatorPosition(15.0, 20.0), 3.0)).isTrue()

        assertThat(RotatorProtocolCodec.encodeGs232B(142.3, 31.6)).isEqualTo("W142 032\r\n")
        assertThat(RotatorProtocolCodec.encodeEasyCommII(142.3, 31.6)).startsWith("AZ142.3 EL31.6")

        val spid = RotatorProtocolCodec.encodeSpidRot2Prog(142.0, 31.0, 1)
        assertThat(spid).hasLength(13)
        assertThat(spid[0]).isEqualTo(0x57.toByte())
        assertThat(spid[11]).isEqualTo(0x2F.toByte())
        assertThat(spid[12]).isEqualTo(0x20.toByte())

        // Live TCP Loopback rotctld server test!
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val curAz = java.util.concurrent.atomic.AtomicReference(0.0)
        val curEl = java.util.concurrent.atomic.AtomicReference(0.0)
        val t = thread(start = true) {
            try {
                repeat(2) {
                    server.accept().use { client ->
                        val r = BufferedReader(InputStreamReader(client.getInputStream()))
                        val w = PrintWriter(client.getOutputStream(), true)
                        val line = r.readLine() ?: return@use
                        val parts = line.trim().split(Regex("\\s+"))
                        when (parts.firstOrNull()) {
                            "P" -> {
                                curAz.set(parts[1].toDouble())
                                curEl.set(parts[2].toDouble())
                                w.println("RPRT 0")
                            }
                            "p" -> {
                                w.println(curAz.get())
                                w.println(curEl.get())
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        try {
            val client = RotctldTcpClient("127.0.0.1", server.localPort)
            assertThat(client.setPosition(142.5, 31.2)).isTrue()
            val pos = client.getPosition()
            assertThat(pos).isNotNull()
            assertThat(pos!!.azimuthDeg).isWithin(0.1).of(142.5)
            assertThat(pos.elevationDeg).isWithin(0.1).of(31.2)
        } finally {
            server.close()
            t.join(1_000)
        }
    }

    @Test
    fun hamsAtRoverAlertsFlagNewVuccGridAndAmsatStatusSummarizesHealth() {
        val mockServer = okhttp3.mockwebserver.MockWebServer()
        mockServer.start()
        try {
            val payload = """
                [
                  {"id":"1","callsign":"EA2OY/P","sat_name":"RS-44","grids":["IN83","IN93"],"mode":"SSB","comment":"Rover gridline!"}
                ]
            """.trimIndent()
            mockServer.enqueue(okhttp3.mockwebserver.MockResponse().setResponseCode(200).setBody(payload))

            val client = SatelliteLiveFeedsClient()
            val alerts = client.fetchHamsAtAlerts(mockServer.url("/api/alerts").toString())
            assertThat(alerts).hasSize(1)
            assertThat(alerts.first().hasNewVuccGrid(setOf("IN92", "IN83"))).isTrue() // IN93 is NEW VUCC!
            assertThat(alerts.first().hasNewVuccGrid(setOf("IN83", "IN93"))).isFalse()

            val active = client.summarizeAmsatStatus("RS-44", listOf("ACTIVE", "Transponder/Repeater active"))
            assertThat(active.health).isEqualTo(AmsatSatHealth.ACTIVE)
            val intermittent = client.summarizeAmsatStatus("AO-91", listOf("ACTIVE", "Not heard"))
            assertThat(intermittent.health).isEqualTo(AmsatSatHealth.INTERMITTENT)
        } finally {
            mockServer.shutdown()
        }
    }
}

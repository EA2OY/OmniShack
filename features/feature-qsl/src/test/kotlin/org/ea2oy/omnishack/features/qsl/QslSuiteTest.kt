package org.ea2oy.omnishack.features.qsl

import com.google.common.truth.Truth.assertThat
import org.ea2oy.omnishack.core.awards.CtyDatDatabase
import org.ea2oy.omnishack.core.model.QsoRecord
import org.junit.Test

class QslSuiteTest {

    @Test
    fun iaru140x90mmGeometryAt300DpiAndVectorQrAreExact() {
        val spec = QslCardSpec(myCallsign = "EA2OY", myGrid = "IN92")
        assertThat(spec.pixelWidth).isEqualTo(1654)
        assertThat(spec.pixelHeight).isEqualTo(1063)

        val qso = QsoRecord(call = "F5ABC", band = "20m", mode = "FT8", freqHz = 14_074_000L, qsoDate = "20261226", timeOn = "050000")
        val qr = QslCardRenderer.generateVectorQr(QslCardRenderer.buildQslQrPayload(spec, qso))
        assertThat(qr.size).isAtLeast(21)
        assertThat(qr.modules.count { it }).isGreaterThan(50)
    }

    @Test
    fun europeanA4LabelsRespectStartOffsetGlabelsXmlAndEscPosEncoding() {
        val qsos = listOf(
            QsoRecord(call = "F5ABC", band = "20m", mode = "FT8", freqHz = 14_074_000L, qsoDate = "20261226", timeOn = "050000"),
            QsoRecord(call = "F5ABC", band = "40m", mode = "FT4", freqHz = 7_047_500L, qsoDate = "20261226", timeOn = "051000"),
            QsoRecord(call = "DL1XYZ", band = "15m", mode = "CW", freqHz = 21_025_000L, qsoDate = "20261226", timeOn = "052000", qslVia = "EA2OY")
        )

        // Start at label #5 on an Apli 01273 (3×8) partially-used sheet -> F5ABC (2 QSOs grouped) on #5, DL1XYZ on #6
        val placed = QslLabelAndThermalEngine.layoutLabels(qsos, QslLabelAndThermalEngine.APLI_01273, startAtLabel1Based = 5)
        assertThat(placed).hasSize(2)
        assertThat(placed[0].slotIndex1Based).isEqualTo(5)
        assertThat(placed[0].qsos).hasSize(2)
        assertThat(placed[0].xMm).isWithin(0.01f).of(70.0f) // col 1 of 3
        assertThat(placed[0].yMm).isWithin(0.01f).of(37.5f) // row 1 (0.5 + 37.0)
        assertThat(placed[1].slotIndex1Based).isEqualTo(6)
        assertThat(placed[1].viaManager).isEqualTo("EA2OY")

        // gLabels XML importer test
        val xml = """
            <Template brand="Avery" part="L7160">
              <Label-rectangle width="63.5mm" height="38.1mm">
                <Layout nx="3" ny="7" x0="7.2mm" y0="15.15mm" dx="66.04mm" dy="38.1mm"/>
              </Label-rectangle>
            </Template>
        """.trimIndent()
        val parsedTpl = QslLabelAndThermalEngine.parseGLabelsTemplateXml(xml)
        assertThat(parsedTpl).isNotNull()
        assertThat(parsedTpl!!.labelsPerPage).isEqualTo(21)
        assertThat(parsedTpl.labelWidthMm).isWithin(0.1f).of(63.5f)

        // ESC/POS thermal command bytes check (starts with ESC @ = 0x1B 0x40 and ends with cut GS V 66 0)
        val escPos = QslLabelAndThermalEngine.encodeEscPosThermalLabel("EA2OY", "DL1XYZ", "EA2OY", listOf(qsos[2]))
        assertThat(escPos[0]).isEqualTo(0x1B.toByte())
        assertThat(escPos[1]).isEqualTo(0x40.toByte())
        assertThat(String(escPos, Charsets.US_ASCII)).contains("TO: DL1XYZ")
        assertThat(String(escPos, Charsets.US_ASCII)).contains("VIA BUREAU/MGR: EA2OY")
    }

    @Test
    fun bureauSorterHandlesQslViaManagerOverrideDirectOnlyOqrsCsvAndSwlVerifier() {
        val cty = CtyDatDatabase.loadBundled()
        val qsos = listOf(
            // DXpedition worked via Spanish manager EA5GL -> MUST route to EA bureau!
            QsoRecord(call = "3Y0J", band = "20m", mode = "CW", freqHz = 14_025_000L, qsoDate = "20261226", timeOn = "100000", qslVia = "EA5GL"),
            // North Korea / Direct only -> Direct category
            QsoRecord(call = "P5/4L4FN", band = "20m", mode = "SSB", freqHz = 14_195_000L, qsoDate = "20261226", timeOn = "101000", qslVia = "DIRECT"),
            // Regular French portable -> F bureau
            QsoRecord(call = "F5ABC/P", band = "40m", mode = "FT8", freqHz = 7_074_000L, qsoDate = "20261226", timeOn = "102000")
        )

        val packets = QslBureauAndSwlManager.sortForBureau(qsos, cty)
        val eaPacket = packets.firstOrNull { it.bureauPrefix == "EA" }
        assertThat(eaPacket).isNotNull()
        assertThat(eaPacket!!.cards.first().routingCallsign).isEqualTo("EA5GL")

        val directPacket = packets.firstOrNull { it.routeCategory == QslRouteCategory.DIRECT_NO_BUREAU }
        assertThat(directPacket).isNotNull()

        val oqrsCsv = """
            Callsign,Date,Time,Band,Mode,Type
            F5ABC,2026-12-26,10:20,40m,FT8,BUREAU
            K1XYZ,2026-12-26,11:00,20m,CW,DIRECT
        """.trimIndent()
        val oqrs = QslBureauAndSwlManager.parseClubLogOqrsCsv(oqrsCsv)
        assertThat(oqrs).hasSize(2)
        assertThat(oqrs[0].callsign).isEqualTo("F5ABC")
        assertThat(oqrs[1].route).isEqualTo("DIRECT")

        val swlOk = QslBureauAndSwlManager.verifySwlReport(
            SwlReport("DE1ABC", "EA2OY", "F5ABC/P", "20261226", "1025", "40m", "FT8", "-10"),
            qsos
        )
        assertThat(swlOk.verified).isTrue()

        val swlMiss = QslBureauAndSwlManager.verifySwlReport(
            SwlReport("DE1ABC", "EA2OY", "F5ABC/P", "20261226", "1400", "40m", "FT8", "-10"),
            qsos
        )
        assertThat(swlMiss.verified).isFalse()
    }
}

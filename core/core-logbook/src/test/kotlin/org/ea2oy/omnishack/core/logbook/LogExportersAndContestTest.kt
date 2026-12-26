package org.ea2oy.omnishack.core.logbook

import com.google.common.truth.Truth.assertThat
import org.ea2oy.omnishack.core.awards.AwardProgram
import org.ea2oy.omnishack.core.awards.ContestEngine
import org.ea2oy.omnishack.core.awards.SpainAndPortableAwards
import org.ea2oy.omnishack.core.model.QsoRecord
import org.junit.Test

class LogExportersAndContestTest {

    @Test
    fun spainAwardsClassifyDmeDefeFeaPotaLlotaSotaWwbotaAccurately() {
        val dme = SpainAndPortableAwards.classifyReference("48020")
        assertThat(dme?.program).isEqualTo(AwardProgram.DME)
        assertThat(dme?.provinceCode).isEqualTo("BI")
        assertThat(dme?.provinceName).isEqualTo("Bizkaia")

        val defe = SpainAndPortableAwards.classifyReference("EFE-BI-012")
        assertThat(defe?.program).isEqualTo(AwardProgram.DEFE)

        val fea = SpainAndPortableAwards.classifyReference("FEA-045")
        assertThat(fea?.program).isEqualTo(AwardProgram.FEA)

        val sota = SpainAndPortableAwards.classifyReference("EA2/BI-001")
        assertThat(sota?.program).isEqualTo(AwardProgram.SOTA)

        val pota = SpainAndPortableAwards.classifyReference("ES-0123")
        assertThat(pota?.program).isEqualTo(AwardProgram.POTA)

        val llota = SpainAndPortableAwards.classifyReference("ES-0123", preferLlota = true)
        assertThat(llota?.program).isEqualTo(AwardProgram.LLOTA)

        val bota = SpainAndPortableAwards.classifyReference("B/EA-0042")
        assertThat(bota?.program).isEqualTo(AwardProgram.WWBOTA)
    }

    @Test
    fun fastQsoLineParserHandlesSingleLineEntryAndCallsignStacking() {
        val parsed = FastQsoLineParser.parseLine("F5ABC, G4QRS 59 JN18 ES-0123", defaultMode = "SSB")
        assertThat(parsed).isNotNull()
        assertThat(parsed!!.primaryCallsign).isEqualTo("F5ABC")
        assertThat(parsed.stackedCallsigns).containsExactly("G4QRS")
        assertThat(parsed.rstRcvd).isEqualTo("59")
        assertThat(parsed.gridSquare).isEqualTo("JN18")
        assertThat(parsed.sigProgram).isEqualTo("POTA")
        assertThat(parsed.sigInfo).isEqualTo("ES-0123")

        val dmeLine = FastQsoLineParser.parseLine("EA2AA 599 48020", defaultMode = "CW")
        assertThat(dmeLine!!.sigProgram).isEqualTo("DME")
        assertThat(dmeLine.sigInfo).isEqualTo("48020")
    }

    @Test
    fun contestEngineScoresUreSmReyAndVuhfDistanceKmAndDetectsDupes() {
        val qsos = listOf(
            QsoRecord(call = "EA4AAA", band = "40m", freqHz = 7_090_000L, mode = "SSB", qsoDate = "20260620", timeOn = "120000", sigInfo = "M"),
            QsoRecord(call = "EA4AAA", band = "40m", freqHz = 7_090_000L, mode = "SSB", qsoDate = "20260620", timeOn = "120500", sigInfo = "M"), // DUPE!
            QsoRecord(call = "F5ABC", band = "40m", freqHz = 7_095_000L, mode = "SSB", qsoDate = "20260620", timeOn = "121000", dxcc = 227)
        )
        val rey = ContestEngine.score(ContestEngine.URE_SM_EL_REY, qsos)
        assertThat(rey.validQsos).isEqualTo(2)
        assertThat(rey.duplicateQsos).isEqualTo(1)
        assertThat(rey.totalQsoPoints).isEqualTo(4) // 1 EA + 3 DX
        assertThat(rey.totalMultipliers).isEqualTo(2)
        assertThat(rey.totalScore).isEqualTo(8)

        val vhfQsos = listOf(
            QsoRecord(call = "F5ABC", band = "2m", freqHz = 144_300_000L, mode = "SSB", qsoDate = "20260704", timeOn = "140000", gridsquare = "JN18EU")
        )
        val vuhf = ContestEngine.score(ContestEngine.URE_V_UHF, vhfQsos, myGrid = "IN92")
        assertThat(vuhf.totalScore).isGreaterThan(500) // Bilbao/La Rioja -> Paris > 500 km
    }

    @Test
    fun cabrilloEdiPerBandSotaCsvKmlQdureAndBulkPatchProduceValidOutputs() {
        val qsos = listOf(
            QsoRecord(
                call = "F5ABC", band = "2m", freqHz = 144_300_000L, mode = "SSB",
                qsoDate = "20261226", timeOn = "093000", rstSent = "59", rstRcvd = "59",
                gridsquare = "JN18EU", sotaRef = "F/PO-001", sigInfo = "001"
            ),
            QsoRecord(
                call = "EA2XYZ", band = "70cm", freqHz = 432_200_000L, mode = "CW",
                qsoDate = "20261226", timeOn = "094500", rstSent = "599", rstRcvd = "599",
                gridsquare = "IN83", sigInfo = "002"
            )
        )

        val cabrillo = LogExporters.exportCabrillo3(CabrilloHeader("URE-VUHF", "EA2OY"), qsos)
        assertThat(cabrillo).contains("START-OF-LOG: 3.0")
        assertThat(cabrillo).contains("QSO: 144300 PH 2026-12-26 0930 EA2OY")
        assertThat(cabrillo).contains("END-OF-LOG:")

        val ediByBand = LogExporters.exportEdiReg1TestPerBand("URE V-UHF", "EA2OY", "IN92AA", qsos)
        assertThat(ediByBand.keys).containsExactly("2m", "70cm")
        assertThat(ediByBand["2m"]).contains("[REG1TEST;1]")
        assertThat(ediByBand["2m"]).contains("PBand=144 MHz")
        assertThat(ediByBand["70cm"]).contains("PBand=432 MHz")

        val sotaCsv = LogExporters.exportSotaCsvV2("EA2OY/P", "EA2/BI-001", qsos)
        assertThat(sotaCsv).contains("V2,EA2OY/P,EA2/BI-001,26/12/26,0930,144MHz,SSB,F5ABC,F/PO-001,")

        val qdure = LogExporters.exportQdureSummary("EA2OY", qsos)
        assertThat(qdure).contains("STATION: EA2OY")
        assertThat(qdure).contains("F5ABC")

        val kml = LogExporters.exportKmlMap("OmniShack Log", "IN92", qsos)
        assertThat(kml).contains("<kml")
        assertThat(kml).contains("<LineString>")
        assertThat(kml).contains("F5ABC")

        val patched = LogExporters.applyBulkPatch(
            qsos,
            BulkQsoPatch(newMyPotaRef = "ES-0123", newQslSentStatus = "Y", appendComment = "POTA Activación")
        )
        assertThat(patched.all { it.myPotaRef == "ES-0123" && it.extraAdifFields["QSL_SENT"] == "Y" && it.comment!!.contains("POTA") }).isTrue()
    }
}

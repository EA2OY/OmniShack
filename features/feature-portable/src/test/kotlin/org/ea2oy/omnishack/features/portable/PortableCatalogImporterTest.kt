package org.ea2oy.omnishack.features.portable

import com.google.common.truth.Truth.assertThat
import org.ea2oy.omnishack.core.awards.AwardProgram
import org.junit.Test

class PortableCatalogImporterTest {

    @Test
    fun parsesOfficialPotaSotaAndSpainDmeCsvFormats() {
        val importer = PortableCatalogImporter()

        val potaCsv = """
            reference,name,active,entityId,locationDesc,latitude,longitude,grid
            ES-0012,"Parque Natural de Urkiola",1,281,ES-PV,43.1005,-2.6361,IN83
            US-0001,"Yellowstone",1,291,US-WY,44.4280,-110.5885,DN44
        """.trimIndent()
        val pota = importer.parsePotaParksCsv(potaCsv, "ES-")
        assertThat(pota).hasSize(1)
        assertThat(pota.first().reference).isEqualTo("ES-0012")
        assertThat(pota.first().program).isEqualTo(AwardProgram.POTA)

        val sotaCsv = """
            SummitCode,AssociationName,RegionName,SummitName,AltM,AltFt,GridRef1,GridRef2,Longitude,Latitude,Points
            EA2/BI-001,Spain,Bizkaia,Gorbeia,1482,4862,0,0,-2.7797,43.0350,10
        """.trimIndent()
        val sota = importer.parseSotaSummitsCsv(sotaCsv, "EA")
        assertThat(sota).hasSize(1)
        assertThat(sota.first().points).isEqualTo(10)

        val dmeCsv = """
            DME,Nombre,Provincia,Lat,Lon
            48020,Bilbao,BI,43.2630,-2.9350
            28079,Madrid,M,40.4168,-3.7038
        """.trimIndent()
        val dme = importer.parseSpainDmeCsv(dmeCsv)
        assertThat(dme).hasSize(2)
        assertThat(dme.first().reference).isEqualTo("48020")
    }
}

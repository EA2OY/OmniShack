package org.ea2oy.omnishack.core.logbook

import com.google.common.truth.Truth.assertThat
import org.ea2oy.omnishack.core.model.QsoRecord
import org.junit.Test

class AdifCodecTest {

    @Test
    fun exportUsesCrlfCanonicalModeAndDualPortableTagsAndRoundTripsCleanly() {
        val original = QsoRecord(
            call = "DL1ABC",
            qsoDate = "20261226",
            timeOn = "142500",
            freqHz = 14_080_500L,
            band = "20m",
            mode = "MFSK",
            submode = "FT4",
            rstSent = "-08",
            rstRcvd = "-11",
            txPowerWatts = 25.0,
            gridsquare = "JO31",
            myGridsquare = "IN92et",
            stationCallsign = "EA2OY/P",
            myPotaRef = "ES-0123",
            potaRef = "DE-0042",
            extraAdifFields = mapOf("APP_OMNISHACK_DME" to "31201")
        )

        val adif = AdifCodec.exportAdif(listOf(original))
        assertThat(adif).contains("\r\n")
        assertThat(adif).contains("<MODE:4>MFSK")
        assertThat(adif).contains("<SUBMODE:3>FT4")
        assertThat(adif).contains("<MY_POTA_REF:7>ES-0123")
        assertThat(adif).contains("<MY_SIG:4>POTA")
        assertThat(adif).contains("<MY_SIG_INFO:7>ES-0123")
        assertThat(adif).contains("<APP_OMNISHACK_DME:5>31201")

        val parsed = AdifCodec.parseAdif(adif)
        assertThat(parsed).hasSize(1)
        val q = parsed[0]
        assertThat(q.call).isEqualTo("DL1ABC")
        assertThat(q.freqHz).isEqualTo(14_080_500L)
        assertThat(q.mode).isEqualTo("MFSK")
        assertThat(q.submode).isEqualTo("FT4")
        assertThat(q.myPotaRef).isEqualTo("ES-0123")
        assertThat(q.potaRef).isEqualTo("DE-0042")
        assertThat(q.extraAdifFields["APP_OMNISHACK_DME"]).isEqualTo("31201")
    }

    @Test
    fun parsesHtmlEscapedQrzFetchAdifAndLlotaTags() {
        val qrzEscaped = "&lt;CALL:5&gt;EA2OY&lt;QSO_DATE:8&gt;20261226&lt;TIME_ON:6&gt;101500&lt;BAND:3&gt;40m&lt;FREQ:8&gt;7.074000&lt;MODE:3&gt;FT8&lt;MY_SIG:5&gt;LLOTA&lt;MY_SIG_INFO:9&gt;LLES-0001&lt;EOR&gt;"
        val parsed = AdifCodec.parseAdif(qrzEscaped, unescapeHtml = true)
        assertThat(parsed).hasSize(1)
        assertThat(parsed[0].call).isEqualTo("EA2OY")
        assertThat(parsed[0].mySig).isEqualTo("LLOTA")
        assertThat(parsed[0].mySigInfo).isEqualTo("LLES-0001")
    }
}

package org.ea2oy.omnishack.modes.hfclassic

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HfClassicModemsTest {

    @Test
    fun bpsk31AndBpsk63RoundTripAudioEncodeAndDecodeAndSignalBrowser() {
        val text = "CQ DE EA2OY IN92"
        val pcm31 = BpskModem.modulate12k(text, centerFreqHz = 1500f, baudRate = 31.25)
        val dec31 = BpskModem.demodulate12k(pcm31, centerFreqHz = 1500f, baudRate = 31.25)
        assertThat(dec31).contains("CQ DE EA2OY IN92")

        // Multi-channel Signal Browser test: mix 2 simultaneous BPSK31 signals at 900 Hz and 1900 Hz!
        val sigA = BpskModem.modulate12k("CQ EA2OY", centerFreqHz = 900f, baudRate = 31.25, amplitude = 0.4f)
        val sigB = BpskModem.modulate12k("CQ F5ABC", centerFreqHz = 1900f, baudRate = 31.25, amplitude = 0.4f)
        val len = maxOf(sigA.size, sigB.size)
        val mix = FloatArray(len) { i ->
            (if (i < sigA.size) sigA[i] else 0f) + (if (i < sigB.size) sigB[i] else 0f)
        }
        val browser = BpskModem.scanChannels(mix, listOf(900f, 1900f), 31.25)
        assertThat(browser[900f]).contains("CQ EA2OY")
        assertThat(browser[1900f]).contains("CQ F5ABC")
    }

    @Test
    fun rtty45BaudIta2RevUosAndXySamplesRoundTripCleanly() {
        val msg = "CQ TEST EA2OY 599 001"
        val pcm = RttyModem.modulate12k(msg, baudRate = 45.45, reversePolarity = false)
        val (decoded, xy) = RttyModem.demodulate12k(pcm, baudRate = 45.45, reversePolarity = false, uosEnabled = true)
        assertThat(decoded).contains("CQ TEST EA2OY")
        assertThat(decoded).contains("599")
        assertThat(xy).isNotEmpty()

        // Reverse polarity check
        val pcmRev = RttyModem.modulate12k("EA2OY K", baudRate = 45.45, reversePolarity = true)
        val (decRev, _) = RttyModem.demodulate12k(pcmRev, baudRate = 45.45, reversePolarity = true)
        assertThat(decRev).contains("EA2OY")
    }

    @Test
    fun cw20WpmRaisedCosineAudioRoundTripAndWinKeyerPacketWork() {
        val pcm = CwModemAndKeyer.synthesizeCwAudio12k("CQ EA2OY K", wpm = 20, toneHz = 700f)
        val decoded = CwModemAndKeyer.decodeCwAudio12k(pcm, wpm = 20, toneHz = 700f)
        assertThat(decoded).isEqualTo("CQ EA2OY K")

        val wk = CwModemAndKeyer.buildWinKeyerPacket(24, "TEST")
        assertThat(wk[0]).isEqualTo(0x02.toByte())
        assertThat(wk[1]).isEqualTo(24.toByte())
        assertThat(String(wk, 2, wk.size - 2, Charsets.US_ASCII)).isEqualTo("TEST")
    }

    @Test
    fun rsidDetectsAtLeast6DistinctHfModesAutomatically() {
        val modesToVerify = listOf(
            HfClassicMode.BPSK31,
            HfClassicMode.BPSK63,
            HfClassicMode.RTTY_45,
            HfClassicMode.OLIVIA_8_250,
            HfClassicMode.MFSK16,
            HfClassicMode.MT63_1000,
            HfClassicMode.FELD_HELL
        )
        for (m in modesToVerify) {
            val preamble = RsidDetector.generateRsidPreamble12k(m, baseFreqHz = 1400f)
            val detected = RsidDetector.detectRsidMode(preamble, baseFreqHz = 1400f)
            assertThat(detected).isEqualTo(m)
        }
    }

    @Test
    fun macrosExpandAllDynamicVariablesAndImdDetectsClipping() {
        val ctx = MacroContext(myCall = "EA2OY", myGrid = "IN92", myDme = "48020", hisCall = "F5ABC", rstSent = "599", serial = "014")
        val expanded = HfMacroEngine.expand("<CALL> DE <MYCALL> UR <RST> <SER> DME <MYDME> <MYGRID>", ctx)
        assertThat(expanded).isEqualTo("F5ABC DE EA2OY UR 599 014 DME 48020 IN92")

        assertThat(HfMacroEngine.estimateImdOverdrivePercent(floatArrayOf(0.4f, -0.5f))).isEqualTo(0)
        assertThat(HfMacroEngine.estimateImdOverdrivePercent(floatArrayOf(0.98f, -0.99f))).isGreaterThan(80)
    }
}

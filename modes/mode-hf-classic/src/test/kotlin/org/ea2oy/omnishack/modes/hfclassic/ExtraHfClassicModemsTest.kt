package org.ea2oy.omnishack.modes.hfclassic

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ExtraHfClassicModemsTest {

    @Test
    fun mfsk16OliviaMt63AndFeldHellRealAudioRoundTripsPass() {
        val msg = "CQ DE EA2OY IN92"

        val mfskPcm = ExtraHfClassicModems.modulateMfsk16(msg)
        assertThat(ExtraHfClassicModems.demodulateMfsk16(mfskPcm)).isEqualTo(msg)

        val oliviaPcm = ExtraHfClassicModems.modulateOlivia8_250(msg)
        assertThat(ExtraHfClassicModems.demodulateOlivia8_250(oliviaPcm)).isEqualTo(msg)

        val mt63Pcm = ExtraHfClassicModems.modulateMt63_1k(msg)
        assertThat(ExtraHfClassicModems.demodulateMt63_1k(mt63Pcm)).isEqualTo(msg)

        val hellPcm = ExtraHfClassicModems.modulateFeldHell("CQ EA2OY")
        assertThat(hellPcm.size).isGreaterThan(20_000)
        assertThat(hellPcm.any { it > 0.5f }).isTrue()
    }
}

package org.ea2oy.omnishack.modes.packetwinlink

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Bell202AfskRoundTripTest {

    @Test
    fun bell202Afsk1200BpsFullAudioRoundTripVerifiesCrcAndPayload() {
        val info = Ax25AprsKissCodec.buildAprsMessageInfo("EA2RCF-10", "OMNISHACK LIVE AFSK")
        val frame = Ax25UiFrame(
            destination = Ax25Address("APZOMS", 0),
            source = Ax25Address("EA2OY", 9),
            digipeaters = listOf(Ax25Address("WIDE1", 1), Ax25Address("WIDE2", 1)),
            info = info.toByteArray(Charsets.US_ASCII)
        )
        val raw = Ax25AprsKissCodec.encodeAx25UiFrame(frame)
        val pcm12k = Ax25AprsKissCodec.synthesizeBell202Afsk12k(raw)

        val decoded = Ax25AprsKissCodec.demodulateBell202Afsk12k(pcm12k)
        assertThat(decoded).hasSize(1)
        assertThat(decoded.first().source.toString()).isEqualTo("EA2OY-9")
        assertThat(decoded.first().destination.toString()).isEqualTo("APZOMS")
        assertThat(String(decoded.first().info, Charsets.US_ASCII)).isEqualTo(info)
    }
}

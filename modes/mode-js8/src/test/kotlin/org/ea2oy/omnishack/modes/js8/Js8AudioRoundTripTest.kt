package org.ea2oy.omnishack.modes.js8

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Js8AudioRoundTripTest {

    @Test
    fun js8NormalAndTurboRoundTripAudio12kDecodesExactPayload() {
        val msg = "EA2OY IN92"
        for (speed in listOf(Js8Speed.NORMAL, Js8Speed.TURBO)) {
            val pcm = Js8ProtocolCodec.synthesizePcm12k(msg, speed = speed, baseFreqHz = 1500f)
            val decoded = Js8ProtocolCodec.decodePcm12k(pcm, speed = speed, baseFreqHz = 1500f)
            assertThat(decoded).isNotNull()
            assertThat(decoded!!.first).isEqualTo(msg)
            assertThat(decoded.second).isGreaterThan(-10)
        }
    }
}

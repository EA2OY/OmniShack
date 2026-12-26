package org.ea2oy.omnishack.modes.js8

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Js8SuiteTest {

    @Test
    fun js8DirectedGrammarRelayAprsisAnd79Symbol8FskSynthesisWork() {
        assertThat(Js8ProtocolCodec.buildDirectedMessage("F5ABC", Js8DirectedCommand.SNR_QUERY)).isEqualTo("F5ABC SNR?")
        assertThat(Js8ProtocolCodec.buildDirectedMessage("F5ABC", Js8DirectedCommand.APRS_GRID, "IN92AA")).isEqualTo("@APRSIS GRID IN92AA")
        assertThat(Js8ProtocolCodec.buildRelayMessage("F5ABC", "G4QRS", "HELLO 73")).isEqualTo("F5ABC>G4QRS HELLO 73")

        val frames = Js8ProtocolCodec.splitIntoFrames("HELLO FROM OMNISHACK ANDROID 73")
        assertThat(frames.size).isAtLeast(3)
        assertThat(frames.all { it.length <= 12 }).isTrue()

        // Verify all 4 speeds synthesize valid 79-symbol 8-FSK 12 kHz PCM audio
        for (spd in Js8Speed.entries) {
            val symbols = Js8ProtocolCodec.encodeFrameSymbols("CQ EA2OY")
            assertThat(symbols).hasLength(Js8ProtocolCodec.TOTAL_SYMBOLS)
            assertThat(symbols.all { it in 0..7 }).isTrue()

            val pcm = Js8ProtocolCodec.synthesizePcm12k("CQ EA2OY", spd, 1500f)
            assertThat(pcm.size).isGreaterThan(10_000)
            assertThat(pcm.maxOrNull()!!).isGreaterThan(0.5f)
        }
    }

    @Test
    fun js8SessionControllerHandlesHeardAutoReplyAndStoreAndForwardInbox() {
        val ctrl = Js8SessionController()
        ctrl.updateStation("EA2OY", "IN92")

        // 1. Incoming SNR? -> auto-replies with measured SNR
        val snrReply = ctrl.onFrameDecoded("DL1XYZ: EA2OY SNR?", snrDb = -7, audioFreqHz = 1480f)
        assertThat(snrReply).isEqualTo("EA2OY: DL1XYZ SNR -07")

        // 2. Incoming Store-and-Forward MSG -> lands in Inbox AND sends ACK
        val msgReply = ctrl.onFrameDecoded("F5ABC: EA2OY MSG MEET ON 40M AT 20Z", snrDb = -12, audioFreqHz = 1210f)
        assertThat(msgReply).contains("ACK MSG STORED")
        assertThat(ctrl.state.value.unreadInboxCount).isEqualTo(1)
        assertThat(ctrl.state.value.inbox.first().fromCall).isEqualTo("F5ABC")
        assertThat(ctrl.state.value.inbox.first().messageBody).contains("MEET ON 40M")

        // 3. Heartbeat updates Heard list with distance from IN92 -> JN18
        ctrl.onFrameDecoded("F5ABC: @HB HEARTBEAT JN18", snrDb = -9, audioFreqHz = 1210f)
        val heardF5 = ctrl.state.value.heardStations.first { it.callsign == "F5ABC" }
        assertThat(heardF5.grid).isEqualTo("JN18")
        assertThat(heardF5.distanceKm!!).isGreaterThan(500)
    }
}

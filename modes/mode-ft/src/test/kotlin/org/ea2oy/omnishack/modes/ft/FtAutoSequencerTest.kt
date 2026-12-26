package org.ea2oy.omnishack.modes.ft

import com.google.common.truth.Truth.assertThat
import org.ea2oy.omnishack.core.model.ModeId
import org.junit.Test

class FtAutoSequencerTest {

    private val sequencer = FtAutoSequencer()

    @Test
    fun qsoLockPreventsPileupHijackingAndEnqueuesSecondCaller() {
        val start = sequencer.startCq(FtModeState(myCallsign = "EA2OY", myGrid = "IN92", qsoLockEnabled = true))

        // Caller 1 answers our CQ
        val msg1 = FtAutoSequencer.parseDecodedLine("1", "120000", -8, 0.1f, 1200f, "EA2OY DL1ABC JO31", "EA2OY")
        val r1 = sequencer.onCycleDecoded(start, listOf(msg1), 14_074_000L, 1_780_315_200_000L)
        assertThat(r1.newState.activePartnerCall).isEqualTo("DL1ABC")
        assertThat(r1.newState.qsoPhase).isEqualTo(FtQsoPhase.SENT_REPORT)
        assertThat(r1.newState.pendingTxMessage).isEqualTo("DL1ABC EA2OY -08")

        // Next cycle: Caller 2 breaks in loudly while Caller 1 sends R-12 -> MUST stay locked on DL1ABC and queue F5XYZ!
        val breaker = FtAutoSequencer.parseDecodedLine("2", "120030", +5, 0.0f, 1800f, "EA2OY F5XYZ JN18", "EA2OY")
        val partnerReply = FtAutoSequencer.parseDecodedLine("3", "120030", -9, 0.1f, 1200f, "EA2OY DL1ABC R-12", "EA2OY")
        val r2 = sequencer.onCycleDecoded(r1.newState, listOf(breaker, partnerReply), 14_074_000L, 1_780_315_230_000L)

        assertThat(r2.newState.activePartnerCall).isEqualTo("DL1ABC")
        assertThat(r2.newState.qsoPhase).isEqualTo(FtQsoPhase.SENT_RR73)
        assertThat(r2.newState.pendingTxMessage).isEqualTo("DL1ABC EA2OY RR73")
        assertThat(r2.committedQso).isNotNull()
        assertThat(r2.committedQso!!.call).isEqualTo("DL1ABC")
        assertThat(r2.committedQso!!.rstRcvd).isEqualTo("-12")
        assertThat(r2.committedQso!!.mode).isEqualTo("FT8")

        // Breaker F5XYZ was safely queued!
        assertThat(r2.newState.pileupQueue.map { it.callsign }).containsExactly("F5XYZ")

        // DL1ABC sends 73 -> Sequencer automatically pops F5XYZ from the Pile-up Queue!
        val final73 = FtAutoSequencer.parseDecodedLine("4", "120100", -9, 0.1f, 1200f, "EA2OY DL1ABC 73", "EA2OY")
        val r3 = sequencer.onCycleDecoded(r2.newState, listOf(final73), 14_074_000L, 1_780_315_260_000L)
        assertThat(r3.newState.activePartnerCall).isEqualTo("F5XYZ")
        assertThat(r3.newState.qsoPhase).isEqualTo(FtQsoPhase.SENT_REPORT)
        assertThat(r3.newState.pileupQueue).isEmpty()
    }

    @Test
    fun waitAndPounceTriggersWhenTargetSendsRr73() {
        val base = FtModeState(myCallsign = "EA2OY", myGrid = "IN92", activeMode = ModeId.FT4)
        val armed = sequencer.armWaitAndPounce(base, "VK2DX", 2100f)
        assertThat(armed.txEnabled).isFalse()

        val dxFinishing = FtAutoSequencer.parseDecodedLine("1", "120000", -14, 0.1f, 2100f, "K1ABC VK2DX RR73", "EA2OY")
        val res = sequencer.onCycleDecoded(armed, listOf(dxFinishing), 14_080_000L, 1_780_315_200_000L)
        assertThat(res.newState.txEnabled).isTrue()
        assertThat(res.newState.activePartnerCall).isEqualTo("VK2DX")
        assertThat(res.newState.pendingTxMessage).isEqualTo("VK2DX EA2OY IN92")
    }

    @Test
    fun freeTxFrequencyPickerAvoidsCrowdedChannels() {
        val crowded = listOf(500f, 700f, 900f, 1100f, 1300f, 1500f, 1700f).mapIndexed { idx, hz ->
            FtAutoSequencer.parseDecodedLine("$idx", "120000", -10, 0f, hz, "CQ G0AAA IO91", "EA2OY")
        }
        val picked = sequencer.findBestFreeTxFrequency(crowded)
        assertThat(picked).isGreaterThan(2000f)
    }
}

package org.ea2oy.omnishack.modes.freedv

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FreeDvAndNanoVnaTest {

    @Test
    fun nanoVnaS11ComputesExactVswrReturnLossComplexImpedanceAndCoaxTdr() {
        // Pure 50 Ohm matched load -> Gamma = 0 + j0 -> VSWR = 1.0, Z = 50 + j0
        val matched = NanoVnaS11Point(14_074_000L, 0.0, 0.0)
        assertThat(matched.vswr).isWithin(0.001).of(1.0)
        val (r50, x50) = matched.impedanceOhms(50.0)
        assertThat(r50).isWithin(0.01).of(50.0)
        assertThat(x50).isWithin(0.01).of(0.0)

        // Pure 100 Ohm load -> Gamma = +1/3 -> VSWR = 2.0, RL = 9.54 dB, Z = 100 + j0
        val load100 = NanoVnaS11Point(7_100_000L, 1.0 / 3.0, 0.0)
        assertThat(load100.vswr).isWithin(0.01).of(2.0)
        assertThat(load100.returnLossDb).isWithin(0.1).of(9.54)
        val (r100, x100) = load100.impedanceOhms(50.0)
        assertThat(r100).isWithin(0.1).of(100.0)
        assertThat(x100).isWithin(0.1).of(0.0)

        // Coax TDR: 10 MHz notch spacing in RG-58 (VF=0.66) -> 9.89 m
        val distM = NanoVnaToolkit.estimateCoaxFaultDistanceMeters(10_000_000.0, velocityFactor = 0.66)
        assertThat(distM).isWithin(0.1).of(9.89)

        val sweep = NanoVnaToolkit.generateSimulated40mDipoleSweep()
        assertThat(sweep.bestResonancePoint!!.freqHz).isEqualTo(7_100_000L)
        assertThat(sweep.bestResonancePoint!!.vswr).isLessThan(1.3)
        assertThat(sweep.bandwidthUnder2To1Khz).isGreaterThan(100.0)
    }

    @Test
    fun freeDataArqFramesReassembleAndIcomWfviewUdpControlPacketIs16Bytes() {
        val original = "OmniShack FreeDATA ARQ payload verification across multiple frames 73 DE EA2OY!".toByteArray()
        val frames = FreeDvAndIcomNetCodec.buildFreeDataArqFrames(101, "EA2OY", "F5ABC", original, chunkSize = 20)
        assertThat(frames.size).isEqualTo(4)

        val reassembled = FreeDvAndIcomNetCodec.reassembleFreeDataFrames(frames.reversed())
        assertThat(reassembled).isEqualTo(original)

        val udpCtrl = FreeDvAndIcomNetCodec.buildIcomUdpControlPacket(packetType = 0x03, seq = 1, myId = 0x1234, rigId = 0x5678)
        assertThat(udpCtrl).hasLength(16)
        assertThat(udpCtrl[0]).isEqualTo(16.toByte())
    }
}

package org.ea2oy.omnishack.modes.ft

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.ea2oy.omnishack.core.model.Band
import org.ea2oy.omnishack.core.model.QsoRecord
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.net.DatagramPacket
import java.net.DatagramSocket

class Ft2WsprSotamatUdpTest {

    @Test
    fun ft2SchedulerEnforcesHardDeadlineBeforeTxStart() = runTest {
        val scheduler = Ft2HardDeadlineScheduler(
            cycleDurationMs = 3_800L,
            phase1LeadBeforeEndMs = 450L,
            hardDeadlineLeadBeforeTxMs = 150L
        )
        val timing = scheduler.computeSlotTiming(utcNowMs = 7_600L)
        assertThat(timing.slotIndex).isEqualTo(2L)
        assertThat(timing.isEvenSlot).isTrue()
        assertThat(timing.nextTxStartUtcMs - timing.hardDeadlineUtcMs).isEqualTo(150L)

        // Simulate a slow Phase 2 decoder exceeding remaining budget -> MUST be truncated cleanly
        var fakeClock = timing.phase1TriggerUtcMs // 450 ms left until TX, 300 ms until hard deadline
        val fastMsg = FtAutoSequencer.parseDecodedLine("1", "120000", -4, 0.0f, 1500f, "EA2OY F5ABC -05", "EA2OY")
        val report = scheduler.executeTwoPhaseDecode(
            slotTiming = timing,
            nowUtcMsProvider = { fakeClock },
            runPhase1Fast = {
                fakeClock += 240L // leaves only 60 ms until hard deadline
                listOf(fastMsg)
            },
            runPhase2Deep = {
                delay(5_000L) // would blow past TX deadline if unbounded!
                emptyList()
            }
        )

        assertThat(report.phase1Messages).hasSize(1)
        assertThat(report.phase2TruncatedByHardDeadline).isTrue()
        assertThat(report.allUniqueMessages.first().rawText).isEqualTo("EA2OY F5ABC -05")
    }

    @Test
    fun wsprCodecProduces162Valid4FskSymbolsSyncCorrelatedAndSynthesizesPcm() {
        val msg = WsprMessage(callsign = "EA2OY", grid4 = "IN92", powerDbm = 37)
        val symbols = WsprCodec.encodeSymbols(msg)

        assertThat(symbols).hasLength(WsprCodec.SYMBOL_COUNT)
        // Every channel symbol must be in 0..3 and LSB MUST equal the official WSPR sync vector!
        for (i in symbols.indices) {
            assertThat(symbols[i]).isIn(0..3)
            assertThat(symbols[i] and 1).isEqualTo(WsprCodec.SYNC_VECTOR[i])
        }

        // Quantization check
        assertThat(WsprCodec.quantizePowerDbm(35)).isEqualTo(33)
        assertThat(WsprCodec.quantizePowerDbm(37)).isEqualTo(37)

        // Synthesize a small 4-symbol preview slice to verify continuous non-zero audio
        val previewWave = WsprCodec.synthesizePcm12k(symbols.copyOf(4), baseFreqHz = 1500f)
        assertThat(previewWave).hasLength(4 * WsprCodec.SAMPLES_PER_SYMBOL_12K)
        assertThat(previewWave.maxOrNull()!!).isGreaterThan(0.5f)
        assertThat(previewWave.minOrNull()!!).isLessThan(-0.5f)

        // Spot line formatting
        val spot = WsprCodec.formatWsprNetSpotLine("261226", "0512", -14, 0.2f, 14.097100, msg)
        assertThat(spot).contains("EA2OY")
        assertThat(spot).contains("IN92")
        assertThat(spot).contains("37")
    }

    @Test
    fun wsprBandHopperCoversBandsAndRespectsDutyCycle() {
        val hopper = WsprBandHopper()
        val b0 = hopper.bandForUtcMinute(0)
        val b2 = hopper.bandForUtcMinute(2)
        assertThat(b0.band).isEqualTo(Band.B80M)
        assertThat(b2.band).isEqualTo(Band.B40M)

        val txCount = (0L until 100L).count { hopper.shouldTransmitInSlot(it, dutyPercent = 20) }
        assertThat(txCount).isEqualTo(20)
        assertThat(hopper.shouldTransmitInSlot(5L, dutyPercent = 0)).isFalse()
        assertThat(hopper.shouldTransmitInSlot(5L, dutyPercent = 100)).isTrue()
    }

    @Test
    fun sotamatEncoderBuildsLegal13CharFt8FreeTextFrames() {
        val spotFrame = SotamatFrameEncoder.buildCompactCommandFrame("EA2OY/P", SotamatFrameEncoder.OffGridAction.SELF_SPOT, 3)
        assertThat(spotFrame).isEqualTo("STM EA2OY S3")
        assertThat(SotamatFrameEncoder.isValidFt8FreeText(spotFrame)).isTrue()
        assertThat(spotFrame.length).isAtMost(13)

        val beacon = SotamatFrameEncoder.buildPortableReferenceBeacon("POTA", "ES-0123")
        assertThat(beacon).isEqualTo("POTA ES-0123")
        assertThat(SotamatFrameEncoder.isValidFt8FreeText(beacon)).isTrue()
    }

    @Test
    fun wsjtxUdpEmitterSendsValidBinaryNetworkMessageV2OverLoopback() {
        val receiver = DatagramSocket(0)
        receiver.soTimeout = 2_000
        try {
            val emitter = WsjtxUdpEmitter(
                clientId = "OmniShackTest",
                targetHost = "127.0.0.1",
                targetPort = receiver.localPort
            )
            val pktBytes = emitter.buildDecodePacket(
                msSinceMidnightUtc = 43_200_000,
                snrDb = -11,
                deltaTimeSec = 0.2,
                deltaFreqHz = 1520,
                modeSymbol = "~",
                message = "CQ EA2OY IN92"
            )
            assertThat(emitter.sendPacket(pktBytes)).isTrue()

            val rxBuf = ByteArray(512)
            val rxPkt = DatagramPacket(rxBuf, rxBuf.size)
            receiver.receive(rxPkt)

            val dis = DataInputStream(ByteArrayInputStream(rxPkt.data, 0, rxPkt.length))
            assertThat(dis.readInt().toUInt()).isEqualTo(WsjtxUdpEmitter.MAGIC_NUMBER)
            assertThat(dis.readInt()).isEqualTo(WsjtxUdpEmitter.SCHEMA_VERSION)
            assertThat(dis.readInt()).isEqualTo(WsjtxUdpEmitter.TYPE_DECODE)
            val idLen = dis.readInt()
            val idBytes = ByteArray(idLen)
            dis.readFully(idBytes)
            assertThat(String(idBytes, Charsets.UTF_8)).isEqualTo("OmniShackTest")
            assertThat(dis.readBoolean()).isTrue() // isNew
            assertThat(dis.readInt()).isEqualTo(43_200_000)
            assertThat(dis.readInt()).isEqualTo(-11)

            val adifPkt = emitter.buildQsoLoggedSummaryPacket(
                QsoRecord(call = "F5ABC", band = "20m", mode = "FT8", freqHz = 14_075_500L, qsoDate = "20261226", timeOn = "050000")
            )
            assertThat(String(adifPkt, Charsets.UTF_8)).contains("<CALL:5>F5ABC")
        } finally {
            receiver.close()
        }
    }
}

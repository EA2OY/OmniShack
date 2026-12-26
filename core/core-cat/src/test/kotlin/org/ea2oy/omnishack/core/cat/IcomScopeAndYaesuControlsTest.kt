package org.ea2oy.omnishack.core.cat

import com.google.common.truth.Truth.assertThat
import org.ea2oy.omnishack.core.model.BuiltInRigProfiles
import org.ea2oy.omnishack.core.model.RigAgcMode
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class IcomScopeAndYaesuControlsTest {

    @Test
    fun icomCiv0x27ElevenSliceReassemblyAndCatmullRomSuperResolutionWorks() {
        val processor = IcomSpectrumScopeProcessor(outputWidth = 1024)

        // Slice 1: Header (Center mode, 14.074 MHz center, 25 kHz half-span -> 50 kHz span)
        val fCenter = IcomCivDriver.encodeCivBcdFrequency(14_074_000L)
        val fHalfSpan = IcomCivDriver.encodeCivBcdFrequency(25_000L)
        val header = byteArrayOf(0x27, 0x00, 0x00, 0x01, 0x11, 0x00) + fCenter + fHalfSpan + byteArrayOf(0x00)
        assertThat(processor.ingestCiv0x27Payload(header)).isNull()

        // Slices 2..11: 475 bins with a strong peak at bin 237 (center)
        var lastFrame: RfScopeFrame? = null
        for (div in 2..11) {
            val bcdDiv = (((div / 10) shl 4) or (div % 10)).toByte()
            val sliceCount = if (div == 11) 25 else 50
            val data = ByteArray(5 + sliceCount)
            data[0] = 0x27; data[1] = 0x00; data[2] = 0x00; data[3] = bcdDiv; data[4] = 0x11
            for (k in 0 until sliceCount) {
                val binIdx = (div - 2) * 50 + k
                data[5 + k] = if (binIdx in 235..240) 150.toByte() else 20.toByte()
            }
            lastFrame = processor.ingestCiv0x27Payload(data)
        }

        assertThat(lastFrame).isNotNull()
        assertThat(lastFrame!!.startFreqHz).isEqualTo(14_049_000L)
        assertThat(lastFrame.endFreqHz).isEqualTo(14_099_000L)
        assertThat(lastFrame.superResBins.size).isEqualTo(1024)
        // Peak near center column ~512 must be significantly higher than edge noise floor
        assertThat(lastFrame.superResBins[512]).isGreaterThan(lastFrame.superResBins[50] + 0.4f)
    }

    @Test
    fun bridgeUdpPacketParsesCleanlyIntoSuperResFrame() {
        val processor = IcomSpectrumScopeProcessor(outputWidth = 1024)
        val bb = ByteBuffer.allocate(23 + 475).order(ByteOrder.BIG_ENDIAN)
        bb.put("OMNI".toByteArray(Charsets.US_ASCII))
        bb.put(1) // center mode
        bb.putLong(7_050_000L)
        bb.putLong(7_150_000L)
        bb.putShort(475)
        for (i in 0 until 475) bb.put((if (i == 100) 140 else 15).toByte())

        val frame = processor.ingestBridgeUdpPacket(bb.array())
        assertThat(frame).isNotNull()
        assertThat(frame!!.startFreqHz).isEqualTo(7_050_000L)
        assertThat(frame.endFreqHz).isEqualTo(7_150_000L)
        assertThat(frame.sourceLabel).contains("Bridge UDP")
    }

    @Test
    fun yaesuModernAndClassicAsciiDriverEmitsValidFrontPanelCommands() {
        val written = mutableListOf<String>()
        val fakeTransport = object : CatTransport {
            override val isOpen: Boolean = true
            override val description: String = "FakeYaesu"
            override fun open(baudRate: Int, dataBits: Int, stopBits: Int, parity: Int) {}
            override fun close() {}
            override fun write(data: ByteArray, timeoutMs: Int) { written.add(String(data, Charsets.US_ASCII)) }
            override fun read(maxBytes: Int, timeoutMs: Int): ByteArray = ByteArray(0)
            override fun setDtr(enabled: Boolean) {}
            override fun setRts(enabled: Boolean) {}
            override fun flushInput() {}
        }

        val driver = YaesuKenwoodAsciiDriver(BuiltInRigProfiles.YAESU_FT_891)
        assertThat(driver.applyControlCommand(fakeTransport, RigControlCommand.SetRfPower(45))).isTrue()
        assertThat(driver.applyControlCommand(fakeTransport, RigControlCommand.SetPreamp(1))).isTrue()
        assertThat(driver.applyControlCommand(fakeTransport, RigControlCommand.SetAgc(RigAgcMode.FAST))).isTrue()
        assertThat(driver.applyControlCommand(fakeTransport, RigControlCommand.StartAtuTune)).isTrue()
        assertThat(written).containsExactly("PC045;", "PA01;", "GT01;", "AC002;").inOrder()
    }
}

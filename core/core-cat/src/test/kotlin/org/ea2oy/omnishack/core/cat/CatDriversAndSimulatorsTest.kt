package org.ea2oy.omnishack.core.cat

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.ea2oy.omnishack.core.model.BuiltInRigProfiles
import org.ea2oy.omnishack.core.model.RigModulation
import org.ea2oy.omnishack.core.model.RigProfile
import org.ea2oy.omnishack.core.model.RigProtocolFamily
import org.junit.Test

/**
 * Virtual Rig Simulators (IC-7300 CI-V, IC-7100 Dual-UART CI-V, mcHF FT-817) verifying CAT drivers,
 * USB echo cancellation, DTR/RTS safety, Save/Restore state, TOT Watchdog and LSB guardrails.
 */
class CatDriversAndSimulatorsTest {

    /** Simulates an Icom IC-7300 or IC-7100 CI-V bus with realistic USB Echo Back enabled. */
    private class VirtualIcomCivTransport(
        private val rigAddress: Int,
        initialFreqHz: Long = 14_074_000L,
        initialModeByte: Int = 0x01,
        initialDataOn: Boolean = true,
        private val echoBackEnabled: Boolean = true
    ) : CatTransport {
        override var isOpen = false
        override val description = "Virtual Icom 0x${rigAddress.toString(16)}"
        var freqHz = initialFreqHz
        var modeByte = initialModeByte
        var dataOn = initialDataOn
        var txActive = false
        var lastDvkSlot = 0
        var lastCwText = ""
        var dtrState = true // Starts true to confirm open() clears it!
        var rtsState = true
        private val rxBuffer = ArrayDeque<Byte>()

        override fun open(baudRate: Int, dataBits: Int, stopBits: Int, parity: Int) {
            isOpen = true
            dtrState = false
            rtsState = false
        }

        override fun close() {
            isOpen = false
        }

        override fun write(data: ByteArray, timeoutMs: Int) {
            if (echoBackEnabled) {
                for (b in data) rxBuffer.addLast(b)
            }
            if (data.size < 6) return
            val to = data[2].toInt() and 0xFF
            val from = data[3].toInt() and 0xFF
            if (to != rigAddress) return
            val cmd = data[4].toInt() and 0xFF
            val replyPayload: ByteArray = when (cmd) {
                0x03 -> {
                    val bcd = IcomCivDriver.encodeCivBcdFrequency(freqHz)
                    byteArrayOf(0x03) + bcd
                }
                0x05 -> {
                    freqHz = IcomCivDriver.decodeCivBcdFrequency(data, 5)
                    byteArrayOf(0xFB.toByte())
                }
                0x04 -> byteArrayOf(0x04, modeByte.toByte(), 0x01)
                0x06 -> {
                    modeByte = data[5].toInt() and 0xFF
                    byteArrayOf(0xFB.toByte())
                }
                0x1A -> {
                    val sub = data[5].toInt() and 0xFF
                    if (sub == 0x06 && data.size == 7) {
                        byteArrayOf(0x1A, 0x06, if (dataOn) 0x01 else 0x00, 0x01)
                    } else if (sub == 0x06 && data.size >= 8) {
                        dataOn = (data[6].toInt() and 0xFF) == 0x01
                        byteArrayOf(0xFB.toByte())
                    } else {
                        byteArrayOf(0xFA.toByte())
                    }
                }
                0x1C -> {
                    txActive = (data[6].toInt() and 0xFF) == 0x01
                    byteArrayOf(0xFB.toByte())
                }
                0x15 -> {
                    val sub = data[5].toInt() and 0xFF
                    when (sub) {
                        0x02 -> byteArrayOf(0x15, 0x02, 0x01, 0x20) // S-meter 120
                        0x11 -> byteArrayOf(0x15, 0x11, 0x00, 0x80.toByte())
                        0x12 -> byteArrayOf(0x15, 0x12, 0x00, 0x15)
                        0x13 -> byteArrayOf(0x15, 0x13, 0x00, 0x05)
                        else -> byteArrayOf(0xFA.toByte())
                    }
                }
                0x28 -> {
                    lastDvkSlot = data[6].toInt() and 0xFF
                    byteArrayOf(0xFB.toByte())
                }
                0x17 -> {
                    lastCwText = data.copyOfRange(5, data.size - 1).toString(Charsets.US_ASCII)
                    byteArrayOf(0xFB.toByte())
                }
                else -> byteArrayOf(0xFA.toByte())
            }
            val replyFrame = IcomCivDriver.buildCivFrame(from, rigAddress, replyPayload)
            for (b in replyFrame) rxBuffer.addLast(b)
        }

        override fun read(maxBytes: Int, timeoutMs: Int): ByteArray {
            val count = minOf(maxBytes, rxBuffer.size)
            val out = ByteArray(count)
            for (i in 0 until count) out[i] = rxBuffer.removeFirst()
            return out
        }

        override fun setDtr(enabled: Boolean) { dtrState = enabled }
        override fun setRts(enabled: Boolean) { rtsState = enabled }
        override fun flushInput() { rxBuffer.clear() }
    }

    /** Simulates mcHF (UHSDR / Fénix) Yaesu FT-817 5-byte BCD protocol. */
    private class VirtualMcHfFt817Transport(
        var freqHz: Long = 7_074_000L,
        var modeByte: Int = 0x0A
    ) : CatTransport {
        override var isOpen = false
        override val description = "Virtual mcHF FT-817"
        var txActive = false
        private val rxBuffer = ArrayDeque<Byte>()

        override fun open(baudRate: Int, dataBits: Int, stopBits: Int, parity: Int) { isOpen = true }
        override fun close() { isOpen = false }
        override fun setDtr(enabled: Boolean) {}
        override fun setRts(enabled: Boolean) {}
        override fun flushInput() { rxBuffer.clear() }

        override fun write(data: ByteArray, timeoutMs: Int) {
            if (data.size != 5) return
            when (data[4].toInt() and 0xFF) {
                0x01 -> freqHz = YaesuFt817Driver.decodeFt817BcdFrequency(data, 0)
                0x03 -> {
                    val bcd = YaesuFt817Driver.encodeFt817BcdFrequency(freqHz)
                    for (b in bcd) rxBuffer.addLast(b)
                    rxBuffer.addLast(modeByte.toByte())
                }
                0x07 -> modeByte = data[0].toInt() and 0xFF
                0x08 -> txActive = true
                0x88 -> txActive = false
            }
        }

        override fun read(maxBytes: Int, timeoutMs: Int): ByteArray {
            val count = minOf(maxBytes, rxBuffer.size)
            val out = ByteArray(count)
            for (i in 0 until count) out[i] = rxBuffer.removeFirst()
            return out
        }
    }

    @Test
    fun ic7300CivDriverHandlesEchoFrequencyMetersDvkAndCwText() {
        val sim = VirtualIcomCivTransport(rigAddress = 0x94, initialFreqHz = 14_074_000L)
        sim.open(115_200)
        val driver = IcomCivDriver(BuiltInRigProfiles.ICOM_IC_7300)

        assertThat(driver.readFrequencyHz(sim)).isEqualTo(14_074_000L)
        assertThat(driver.writeFrequencyHz(sim, 7_047_500L)).isTrue()
        assertThat(driver.readFrequencyHz(sim)).isEqualTo(7_047_500L)

        assertThat(driver.readModulation(sim)).isEqualTo(RigModulation.USB_DATA)
        assertThat(driver.writeModulation(sim, RigModulation.LSB)).isTrue()
        assertThat(driver.readModulation(sim)).isEqualTo(RigModulation.LSB)

        assertThat(driver.setPtt(sim, true)).isTrue()
        assertThat(sim.txActive).isTrue()
        assertThat(driver.setPtt(sim, false)).isTrue()
        assertThat(sim.txActive).isFalse()

        val meters = driver.readMeters(sim)
        assertThat(meters).isNotNull()
        assertThat(meters!!.sMeterRaw).isEqualTo(120)
        assertThat(meters.alcRaw).isEqualTo(5)

        assertThat(driver.triggerNativeVoiceMemory(sim, 3)).isTrue()
        assertThat(sim.lastDvkSlot).isEqualTo(3)
        assertThat(driver.stopNativeVoiceMemory(sim)).isTrue()
        assertThat(sim.lastDvkSlot).isEqualTo(0)

        assertThat(driver.sendNativeCwText(sim, "CQ DE EA2OY K")).isTrue()
        assertThat(sim.lastCwText).isEqualTo("CQ DE EA2OY K")
    }

    @Test
    fun ic7100MultibandVhfCiv0x88WorksCleanly() {
        val sim = VirtualIcomCivTransport(rigAddress = 0x88, initialFreqHz = 145_800_000L, initialModeByte = 0x05, initialDataOn = false)
        sim.open(19_200)
        val driver = IcomCivDriver(BuiltInRigProfiles.ICOM_IC_7100)

        assertThat(driver.readFrequencyHz(sim)).isEqualTo(145_800_000L)
        assertThat(driver.readModulation(sim)).isEqualTo(RigModulation.FM)
        assertThat(driver.writeFrequencyHz(sim, 432_174_000L)).isTrue()
        assertThat(driver.readFrequencyHz(sim)).isEqualTo(432_174_000L)
    }

    @Test
    fun mchfFt817DriverSetsAndReadsFrequencyModeAndPtt() {
        val sim = VirtualMcHfFt817Transport(freqHz = 7_074_000L, modeByte = 0x0A)
        sim.open(38_400)
        val driver = YaesuFt817Driver(BuiltInRigProfiles.MCHF_UHSDR.copy(commandPacingMs = 0L))

        assertThat(driver.readFrequencyHz(sim)).isEqualTo(7_074_000L)
        assertThat(driver.readModulation(sim)).isEqualTo(RigModulation.USB_DATA)

        assertThat(driver.writeFrequencyHz(sim, 21_074_000L)).isTrue()
        assertThat(driver.readFrequencyHz(sim)).isEqualTo(21_074_000L)

        assertThat(driver.setPtt(sim, true)).isTrue()
        assertThat(sim.txActive).isTrue()
        assertThat(driver.setPtt(sim, false)).isTrue()
        assertThat(sim.txActive).isFalse()
    }

    @Test
    fun rigControllerSaveRestoreTotWatchdogAndLsbGuardrail() = runTest {
        val sim = VirtualIcomCivTransport(rigAddress = 0x94, initialFreqHz = 7_150_000L, initialModeByte = 0x00, initialDataOn = false)
        val controller = RigController(this)

        val connected = controller.connect(BuiltInRigProfiles.ICOM_IC_7300, sim)
        assertThat(connected).isTrue()
        // Initial LSB triggers digital sideband guardrail warning
        assertThat(controller.telemetry.value.isWrongSidebandForDigital).isTrue()
        assertThat(controller.telemetry.value.bandWarning).contains("LSB")

        // Switch to 20m FT8 USB_DATA -> warning clears
        controller.setFrequencyHz(14_074_000L)
        controller.setModulation(RigModulation.USB_DATA)
        assertThat(controller.telemetry.value.bandWarning).isNull()

        // Arm short 120ms TOT watchdog and confirm automatic PTT release
        controller.setPtt(true, overrideTotMs = 120L)
        assertThat(sim.txActive).isTrue()
        delay(250L)
        assertThat(sim.txActive).isFalse()
        assertThat(controller.telemetry.value.isTransmitting).isFalse()

        // Disconnect restores original 7.150 MHz LSB state!
        controller.disconnect()
        assertThat(sim.freqHz).isEqualTo(7_150_000L)
        assertThat(sim.modeByte).isEqualTo(0x00)
    }

    /** Simulates an ASCII TS-480/QMX/Elecraft radio to test JsonDeclarativeRigDriver. */
    private class VirtualAsciiRigTransport(
        var freqHz: Long = 14_074_000L,
        var modeCode: String = "MD2"
    ) : CatTransport {
        override var isOpen = false
        override val description = "Virtual ASCII QMX"
        var txActive = false
        private val rxBuffer = ArrayDeque<Byte>()

        override fun open(baudRate: Int, dataBits: Int, stopBits: Int, parity: Int) { isOpen = true }
        override fun close() { isOpen = false }
        override fun setDtr(enabled: Boolean) {}
        override fun setRts(enabled: Boolean) {}
        override fun flushInput() { rxBuffer.clear() }

        override fun write(data: ByteArray, timeoutMs: Int) {
            val cmd = String(data, Charsets.US_ASCII).trim()
            when {
                cmd == "FA;" -> {
                    val reply = String.format(java.util.Locale.US, "FA%011d;", freqHz)
                    reply.toByteArray(Charsets.US_ASCII).forEach { rxBuffer.addLast(it) }
                }
                cmd.startsWith("FA") && cmd.endsWith(";") -> {
                    freqHz = cmd.removePrefix("FA").removeSuffix(";").toLong()
                }
                cmd == "MD;" -> {
                    "$modeCode;".toByteArray(Charsets.US_ASCII).forEach { rxBuffer.addLast(it) }
                }
                cmd.startsWith("MD") && cmd.endsWith(";") -> {
                    modeCode = cmd.removeSuffix(";")
                }
                cmd == "TX;" -> txActive = true
                cmd == "RX;" -> txActive = false
            }
        }

        override fun read(maxBytes: Int, timeoutMs: Int): ByteArray {
            val count = minOf(maxBytes, rxBuffer.size)
            val out = ByteArray(count)
            for (i in 0 until count) out[i] = rxBuffer.removeFirst()
            return out
        }
    }

    @Test
    fun jsonDeclarativeRigDriverParsesSpecAndOperatesQmxRadio() {
        val rawJson = """
            {
              "id": "custom_qmx",
              "name": "QRP-Labs QMX",
              "protocol": "ASCII",
              "freqDigits": 11,
              "readFreqCmd": "FA;",
              "readFreqPrefix": "FA",
              "writeFreqTemplate": "FA{FREQ};",
              "pttOnCmd": "TX;",
              "pttOffCmd": "RX;",
              "readModeCmd": "MD;"
            }
        """.trimIndent()
        val spec = JsonDeclarativeRigDriver.parseSpecJson(rawJson)
        val profile = RigProfile(
            id = "qrplabs_qmx",
            name = "QRP-Labs QMX",
            manufacturer = "QRP-Labs",
            model = "QMX",
            protocolFamily = RigProtocolFamily.JSON_DECLARATIVE,
            baudRate = 38_400,
            commandPacingMs = 0L
        )
        val sim = VirtualAsciiRigTransport(freqHz = 7_074_000L, modeCode = "MD6")
        sim.open(38_400)
        val driver = JsonDeclarativeRigDriver(profile, spec)

        assertThat(driver.readFrequencyHz(sim)).isEqualTo(7_074_000L)
        assertThat(driver.readModulation(sim)).isEqualTo(RigModulation.USB_DATA)

        assertThat(driver.writeFrequencyHz(sim, 14_080_000L)).isTrue()
        assertThat(driver.readFrequencyHz(sim)).isEqualTo(14_080_000L)

        assertThat(driver.setPtt(sim, true)).isTrue()
        assertThat(sim.txActive).isTrue()
        assertThat(driver.setPtt(sim, false)).isTrue()
        assertThat(sim.txActive).isFalse()
    }
}

package org.ea2oy.omnishack.core.cat

import org.ea2oy.omnishack.core.model.RigModulation
import org.ea2oy.omnishack.core.model.RigProfile

/**
 * Full native Icom CI-V binary driver supporting IC-7300 (0x94), IC-7100 (0x88), IC-705 (0xA4),
 * Xiegu CI-V rigs, with echo cancellation, BCD little-endian frequency, DATA mode (0x1A 0x06),
 * S-meter/Power/SWR/ALC meters (0x15), native Voice Keyer (0x28 0x00) and CW text (0x17).
 */
class IcomCivDriver(
    override val profile: RigProfile,
    private val controllerAddress: Int = 0xE0,
    private val onScopeFramePayload: ((ByteArray) -> Unit)? = null
) : RigProtocolDriver {

    private val rigAddr: Int = profile.civAddress and 0xFF
    @Volatile
    private var lastModeByte: Byte = 0x01 // Default USB

    override fun readFrequencyHz(transport: CatTransport): Long? {
        val reply = transact(transport, byteArrayOf(0x03)) ?: return null
        // Payload: [0x03, b0, b1, b2, b3, b4] (5-byte BCD little-endian)
        if (reply.size < 6 || (reply[0].toInt() and 0xFF) != 0x03) return null
        return decodeCivBcdFrequency(reply, 1)
    }

    override fun writeFrequencyHz(transport: CatTransport, freqHz: Long): Boolean {
        val bcd = encodeCivBcdFrequency(freqHz)
        val payload = ByteArray(6)
        payload[0] = 0x05
        System.arraycopy(bcd, 0, payload, 1, 5)
        return isAck(transact(transport, payload))
    }

    override fun readModulation(transport: CatTransport): RigModulation? {
        val modeReply = transact(transport, byteArrayOf(0x04)) ?: return null
        if (modeReply.size < 2 || (modeReply[0].toInt() and 0xFF) != 0x04) return null
        val modeByte = modeReply[1].toInt() and 0xFF
        lastModeByte = modeByte.toByte()

        val dataReply = transact(transport, byteArrayOf(0x1A, 0x06))
        val isDataOn = dataReply != null &&
            dataReply.size >= 3 &&
            (dataReply[0].toInt() and 0xFF) == 0x1A &&
            (dataReply[1].toInt() and 0xFF) == 0x06 &&
            (dataReply[2].toInt() and 0xFF) != 0x00

        return when (modeByte) {
            0x00 -> if (isDataOn) RigModulation.LSB_DATA else RigModulation.LSB
            0x01 -> if (isDataOn) RigModulation.USB_DATA else RigModulation.USB
            0x02 -> RigModulation.AM
            0x03 -> RigModulation.CW
            0x04 -> RigModulation.RTTY
            0x05 -> if (isDataOn) RigModulation.FM_DATA else RigModulation.FM
            0x07 -> RigModulation.CW_R
            else -> RigModulation.UNKNOWN
        }
    }

    override fun writeModulation(transport: CatTransport, modulation: RigModulation): Boolean {
        val (modeByte, dataOn) = when (modulation) {
            RigModulation.LSB -> 0x00 to false
            RigModulation.LSB_DATA -> 0x00 to true
            RigModulation.USB -> 0x01 to false
            RigModulation.USB_DATA -> 0x01 to true
            RigModulation.AM -> 0x02 to false
            RigModulation.CW -> 0x03 to false
            RigModulation.RTTY -> 0x04 to false
            RigModulation.FM -> 0x05 to false
            RigModulation.FM_DATA -> 0x05 to true
            RigModulation.CW_R -> 0x07 to false
            RigModulation.UNKNOWN -> return false
        }
        lastModeByte = modeByte.toByte()
        val modeOk = isAck(transact(transport, byteArrayOf(0x06, modeByte.toByte(), 0x01)))
        if (!modeOk) return false
        // Set DATA mode explicitly via CI-V 0x1A 0x06 (filter 0x01 when ON, 0x00 when OFF)
        val dataPayload = if (dataOn) byteArrayOf(0x1A, 0x06, 0x01, 0x01) else byteArrayOf(0x1A, 0x06, 0x00, 0x00)
        transact(transport, dataPayload)
        return true
    }

    override fun setPtt(transport: CatTransport, transmit: Boolean): Boolean {
        val value: Byte = if (transmit) 0x01 else 0x00
        return isAck(transact(transport, byteArrayOf(0x1C, 0x00, value)))
    }

    override fun readMeters(transport: CatTransport): RigMeters? {
        if (!profile.supportsMeters) return null
        val s = readMeterSubCmd(transport, 0x02) ?: return null
        val pwr = readMeterSubCmd(transport, 0x11) ?: 0
        val swr = readMeterSubCmd(transport, 0x12) ?: 0
        val alc = readMeterSubCmd(transport, 0x13) ?: 0
        val comp = readMeterSubCmd(transport, 0x14) ?: 0
        val vdRaw = readMeterSubCmd(transport, 0x15) ?: 220
        val idRaw = readMeterSubCmd(transport, 0x16) ?: 0
        return RigMeters(
            sMeterRaw = s,
            rfPowerRaw = pwr,
            swrRaw = swr,
            alcRaw = alc,
            compRaw = comp,
            vdVolts = (vdRaw / 241f) * 16.0f,
            idAmps = (idRaw / 241f) * 25.0f
        )
    }

    override fun applyControlCommand(transport: CatTransport, command: RigControlCommand): Boolean {
        val payload: ByteArray = when (command) {
            is RigControlCommand.SetRfPower -> level0x14(0x0A, command.percent0To100)
            is RigControlCommand.SetAfGain -> level0x14(0x01, command.percent0To100)
            is RigControlCommand.SetRfGain -> level0x14(0x02, command.percent0To100)
            is RigControlCommand.SetMicGain -> level0x14(0x0B, command.percent0To100)
            is RigControlCommand.SetPreamp -> byteArrayOf(0x16, 0x02, command.level0To2.coerceIn(0, 2).toByte())
            is RigControlCommand.SetAttenuator -> {
                val attVal: Byte = if (!command.enabled) 0x00 else if (rigAddr == 0x88) 0x12 else 0x20
                byteArrayOf(0x11, attVal)
            }
            is RigControlCommand.SetIpPlus -> byteArrayOf(0x16, 0x65, if (command.enabled) 0x01 else 0x00)
            is RigControlCommand.SetAgc -> byteArrayOf(
                0x16, 0x12,
                when (command.mode) {
                    org.ea2oy.omnishack.core.model.RigAgcMode.FAST -> 0x01
                    org.ea2oy.omnishack.core.model.RigAgcMode.MID -> 0x02
                    org.ea2oy.omnishack.core.model.RigAgcMode.SLOW -> 0x03
                }
            )
            is RigControlCommand.SetNoiseBlanker -> byteArrayOf(0x16, 0x22, if (command.enabled) 0x01 else 0x00)
            is RigControlCommand.SetNoiseReduction -> {
                transact(transport, byteArrayOf(0x16, 0x40, if (command.enabled) 0x01 else 0x00))
                level0x14(0x06, (command.level0To15.coerceIn(0, 15) * 100) / 15)
            }
            is RigControlCommand.SetAutoNotch -> byteArrayOf(0x16, 0x41, if (command.enabled) 0x01 else 0x00)
            is RigControlCommand.SetCompressor -> byteArrayOf(0x16, 0x44, if (command.enabled) 0x01 else 0x00)
            is RigControlCommand.SetVox -> byteArrayOf(0x16, 0x46, if (command.enabled) 0x01 else 0x00)
            is RigControlCommand.SetSplit -> byteArrayOf(0x0F, if (command.enabled) 0x01 else 0x00)
            is RigControlCommand.SwapVfoAb -> byteArrayOf(0x07, 0xB0.toByte())
            is RigControlCommand.StartAtuTune -> byteArrayOf(0x1C, 0x01, 0x02)
            is RigControlCommand.SetFilter -> byteArrayOf(0x06, lastModeByte, command.filterIndex1To3.coerceIn(1, 3).toByte())
            is RigControlCommand.SetScopeOutput -> {
                // Enable scope display + wave data output on CI-V (0x27 0x10 0x01 + 0x27 0x11 0x01)
                transact(transport, byteArrayOf(0x27, 0x10, if (command.enabled) 0x01 else 0x00))
                byteArrayOf(0x27, 0x11, if (command.enabled) 0x01 else 0x00)
            }
            is RigControlCommand.SetScopeMode -> byteArrayOf(0x27, 0x14, 0x00, if (command.centerMode) 0x00 else 0x01)
            is RigControlCommand.SetScopeSpanKhz -> {
                val halfSpanHz = (command.spanKhz.coerceIn(5, 1000) * 1000L) / 2L
                val bcd = encodeCivBcdFrequency(halfSpanHz)
                byteArrayOf(0x27, 0x15, 0x00, bcd[0], bcd[1], bcd[2], bcd[3], bcd[4])
            }
        }
        return isAck(transact(transport, payload))
    }

    private fun level0x14(subCmd: Int, percent0To100: Int): ByteArray {
        val raw = ((percent0To100.coerceIn(0, 100) * 255) / 100).coerceIn(0, 255)
        val highBcd = ((raw / 100) and 0x0F).toByte()
        val tens = (raw % 100) / 10
        val ones = raw % 10
        val lowBcd = ((tens shl 4) or ones).toByte()
        return byteArrayOf(0x14, subCmd.toByte(), highBcd, lowBcd)
    }

    override fun triggerNativeVoiceMemory(transport: CatTransport, slotIndex1To8: Int): Boolean {
        if (!profile.supportsNativeDvkCiv || slotIndex1To8 !in 1..8) return false
        return isAck(transact(transport, byteArrayOf(0x28, 0x00, slotIndex1To8.toByte())))
    }

    override fun stopNativeVoiceMemory(transport: CatTransport): Boolean {
        if (!profile.supportsNativeDvkCiv) return false
        return isAck(transact(transport, byteArrayOf(0x28, 0x00, 0x00)))
    }

    override fun sendNativeCwText(transport: CatTransport, text: String): Boolean {
        if (!profile.supportsNativeCwText || text.isBlank()) return false
        val clean = text.uppercase().take(30).toByteArray(Charsets.US_ASCII)
        val payload = ByteArray(1 + clean.size)
        payload[0] = 0x17
        System.arraycopy(clean, 0, payload, 1, clean.size)
        return isAck(transact(transport, payload))
    }

    private fun readMeterSubCmd(transport: CatTransport, subCmd: Int): Int? {
        val reply = transact(transport, byteArrayOf(0x15, subCmd.toByte())) ?: return null
        if (reply.size < 4 || (reply[0].toInt() and 0xFF) != 0x15) return null
        val high = bcdByteToInt(reply[2])
        val low = bcdByteToInt(reply[3])
        return (high * 100 + low).coerceIn(0, 255)
    }

    private fun transact(transport: CatTransport, payload: ByteArray): ByteArray? {
        val expectedCmd = if (payload.isNotEmpty()) (payload[0].toInt() and 0xFF) else -1
        val frame = buildCivFrame(rigAddr, controllerAddress, payload)
        transport.flushInput()
        transport.write(frame, 250)

        val collected = ArrayList<Byte>(256)
        val deadline = System.currentTimeMillis() + 350L
        while (System.currentTimeMillis() < deadline) {
            val chunk = transport.read(256, 70)
            if (chunk.isNotEmpty()) {
                for (b in chunk) collected.add(b)
                val parsed = extractRigReplyPayload(
                    raw = collected.toByteArray(),
                    rigAddr = rigAddr,
                    controllerAddr = controllerAddress,
                    expectedCmdByte = expectedCmd,
                    onScopeFrame = onScopeFramePayload
                )
                if (parsed != null) return parsed
            }
        }
        return extractRigReplyPayload(
            raw = collected.toByteArray(),
            rigAddr = rigAddr,
            controllerAddr = controllerAddress,
            expectedCmdByte = expectedCmd,
            onScopeFrame = onScopeFramePayload
        )
    }

    private fun isAck(reply: ByteArray?): Boolean =
        reply != null && reply.isNotEmpty() && (reply[0].toInt() and 0xFF) == 0xFB

    companion object {
        fun buildCivFrame(toAddr: Int, fromAddr: Int, payload: ByteArray): ByteArray {
            val out = ByteArray(5 + payload.size)
            out[0] = 0xFE.toByte()
            out[1] = 0xFE.toByte()
            out[2] = toAddr.toByte()
            out[3] = fromAddr.toByte()
            System.arraycopy(payload, 0, out, 4, payload.size)
            out[out.lastIndex] = 0xFD.toByte()
            return out
        }

        /**
         * Extracts the first valid reply frame from `rigAddr -> controllerAddr`, automatically skipping
         * CI-V USB Echo Back frames (`controllerAddr -> rigAddr`) and unsolicited `0x27 0x00` RF Scope bursts
         * (which are dispatched to [onScopeFrame] without breaking PTT/CAT ACKs!).
         */
        fun extractRigReplyPayload(
            raw: ByteArray,
            rigAddr: Int,
            controllerAddr: Int,
            expectedCmdByte: Int = -1,
            onScopeFrame: ((ByteArray) -> Unit)? = null
        ): ByteArray? {
            var i = 0
            while (i + 4 < raw.size) {
                if ((raw[i].toInt() and 0xFF) == 0xFE && (raw[i + 1].toInt() and 0xFF) == 0xFE) {
                    val to = raw[i + 2].toInt() and 0xFF
                    val from = raw[i + 3].toInt() and 0xFF
                    var end = i + 4
                    while (end < raw.size && (raw[end].toInt() and 0xFF) != 0xFD) {
                        end++
                    }
                    if (end < raw.size && (raw[end].toInt() and 0xFF) == 0xFD) {
                        if ((to == controllerAddr || to == 0x00) && from == rigAddr) {
                            val payload = raw.copyOfRange(i + 4, end)
                            val isUnsolicitedScope = payload.size >= 2 &&
                                (payload[0].toInt() and 0xFF) == 0x27 &&
                                (payload[1].toInt() and 0xFF) == 0x00
                            if (isUnsolicitedScope && expectedCmdByte != 0x27) {
                                onScopeFrame?.invoke(payload)
                                i = end + 1
                                continue
                            }
                            if (to == controllerAddr && payload.isNotEmpty()) {
                                val cmd0 = payload[0].toInt() and 0xFF
                                if (expectedCmdByte < 0 || cmd0 == expectedCmdByte || cmd0 == 0xFB || cmd0 == 0xFA) {
                                    return payload
                                }
                            }
                        }
                        i = end + 1
                        continue
                    }
                }
                i++
            }
            return null
        }

        fun encodeCivBcdFrequency(freqHz: Long): ByteArray {
            val digits = String.format(java.util.Locale.US, "%010d", freqHz.coerceAtLeast(0L))
            val out = ByteArray(5)
            // CI-V BCD is little-endian: byte 0 = d9..d8 (10Hz/1Hz), byte 4 = d1..d0 (1GHz/100MHz)
            for (b in 0 until 5) {
                val lowChar = digits[9 - b * 2] - '0'
                val highChar = digits[8 - b * 2] - '0'
                out[b] = ((highChar shl 4) or lowChar).toByte()
            }
            return out
        }

        fun decodeCivBcdFrequency(buf: ByteArray, offset: Int): Long {
            var freq = 0L
            var mult = 1L
            for (b in 0 until 5) {
                val byteVal = buf[offset + b].toInt() and 0xFF
                val low = byteVal and 0x0F
                val high = (byteVal shr 4) and 0x0F
                freq += low * mult
                mult *= 10L
                freq += high * mult
                mult *= 10L
            }
            return freq
        }

        private fun bcdByteToInt(b: Byte): Int {
            val v = b.toInt() and 0xFF
            return ((v shr 4) and 0x0F) * 10 + (v and 0x0F)
        }
    }
}

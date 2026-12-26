package org.ea2oy.omnishack.core.cat

import org.ea2oy.omnishack.core.model.RigModulation
import org.ea2oy.omnishack.core.model.RigProfile

/**
 * Yaesu FT-817 / FT-857 / FT-897 / mcHF (UHSDR & Fénix) 5-byte binary BCD big-endian CAT driver.
 * Applies strict command pacing to avoid overflowing the STM32 USB CDC buffer on mcHF.
 */
class YaesuFt817Driver(
    override val profile: RigProfile
) : RigProtocolDriver {

    @Volatile
    private var lastCommandMs: Long = 0L

    override fun readFrequencyHz(transport: CatTransport): Long? {
        val reply = readFreqAndModeRaw(transport) ?: return null
        return decodeFt817BcdFrequency(reply, 0)
    }

    override fun writeFrequencyHz(transport: CatTransport, freqHz: Long): Boolean {
        pace()
        val frame = ByteArray(5)
        val bcd = encodeFt817BcdFrequency(freqHz)
        System.arraycopy(bcd, 0, frame, 0, 4)
        frame[4] = 0x01 // Set Frequency
        transport.write(frame, 250)
        return true
    }

    override fun readModulation(transport: CatTransport): RigModulation? {
        val reply = readFreqAndModeRaw(transport) ?: return null
        return when (reply[4].toInt() and 0xFF) {
            0x00 -> RigModulation.LSB
            0x01 -> RigModulation.USB
            0x02 -> RigModulation.CW
            0x03 -> RigModulation.CW_R
            0x04 -> RigModulation.AM
            0x08 -> RigModulation.FM
            0x0A -> RigModulation.USB_DATA // DIG on FT-817 / mcHF
            0x0C -> RigModulation.FM_DATA  // PKT
            else -> RigModulation.UNKNOWN
        }
    }

    override fun writeModulation(transport: CatTransport, modulation: RigModulation): Boolean {
        val modeByte = when (modulation) {
            RigModulation.LSB -> 0x00
            RigModulation.USB -> 0x01
            RigModulation.CW -> 0x02
            RigModulation.CW_R -> 0x03
            RigModulation.AM -> 0x04
            RigModulation.FM -> 0x08
            RigModulation.USB_DATA, RigModulation.LSB_DATA, RigModulation.RTTY -> 0x0A
            RigModulation.FM_DATA -> 0x0C
            RigModulation.UNKNOWN -> return false
        }
        pace()
        transport.write(byteArrayOf(modeByte.toByte(), 0x00, 0x00, 0x00, 0x07), 250)
        return true
    }

    override fun setPtt(transport: CatTransport, transmit: Boolean): Boolean {
        pace()
        val cmd: Byte = if (transmit) 0x08 else 0x88.toByte()
        transport.write(byteArrayOf(0x00, 0x00, 0x00, 0x00, cmd), 250)
        return true
    }

    private fun readFreqAndModeRaw(transport: CatTransport): ByteArray? {
        pace()
        transport.flushInput()
        transport.write(byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x03), 250)
        val out = ByteArray(5)
        var got = 0
        val deadline = System.currentTimeMillis() + 320L
        while (got < 5 && System.currentTimeMillis() < deadline) {
            val chunk = transport.read(5 - got, 80)
            if (chunk.isNotEmpty()) {
                val n = minOf(chunk.size, 5 - got)
                System.arraycopy(chunk, 0, out, got, n)
                got += n
            }
        }
        return if (got >= 5) out else null
    }

    private fun pace() {
        val minSpacing = profile.commandPacingMs
        if (minSpacing <= 0L) return
        val now = System.currentTimeMillis()
        val wait = minSpacing - (now - lastCommandMs)
        if (wait > 0L) {
            try {
                Thread.sleep(wait)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
        lastCommandMs = System.currentTimeMillis()
    }

    companion object {
        /**
         * Encodes frequency in 10 Hz units as 4-byte big-endian BCD (e.g. 14_074_000 Hz -> 01 40 74 00).
         */
        fun encodeFt817BcdFrequency(freqHz: Long): ByteArray {
            val tensOfHz = (freqHz.coerceAtLeast(0L) / 10L)
            val digits = String.format(java.util.Locale.US, "%08d", tensOfHz)
            val out = ByteArray(4)
            for (i in 0 until 4) {
                val hi = digits[i * 2] - '0'
                val lo = digits[i * 2 + 1] - '0'
                out[i] = ((hi shl 4) or lo).toByte()
            }
            return out
        }

        fun decodeFt817BcdFrequency(buf: ByteArray, offset: Int): Long {
            var tensOfHz = 0L
            for (i in 0 until 4) {
                val v = buf[offset + i].toInt() and 0xFF
                val hi = (v shr 4) and 0x0F
                val lo = v and 0x0F
                tensOfHz = tensOfHz * 100L + (hi * 10L + lo)
            }
            return tensOfHz * 10L
        }
    }
}

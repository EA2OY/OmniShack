package org.ea2oy.omnishack.core.cat

import org.ea2oy.omnishack.core.model.RigModulation
import org.ea2oy.omnishack.core.model.RigProfile
import org.ea2oy.omnishack.core.model.RigProtocolFamily

/**
 * Clean ASCII CAT driver covering modern Yaesu (FT-710, FT-991A, FTDX10) and Kenwood / Elecraft / QMX.
 */
class YaesuKenwoodAsciiDriver(
    override val profile: RigProfile
) : RigProtocolDriver {

    private val isYaesu = profile.protocolFamily == RigProtocolFamily.YAESU_ASCII

    override fun readFrequencyHz(transport: CatTransport): Long? {
        val resp = query(transport, "FA;") ?: return null
        val digits = resp.removePrefix("FA").removeSuffix(";").trim()
        return digits.toLongOrNull()
    }

    override fun writeFrequencyHz(transport: CatTransport, freqHz: Long): Boolean {
        val width = if (isYaesu) 9 else 11
        val cmd = "FA${String.format(java.util.Locale.US, "%0${width}d", freqHz)};"
        transport.write(cmd.toByteArray(Charsets.US_ASCII), 250)
        return true
    }

    override fun readModulation(transport: CatTransport): RigModulation? {
        val cmd = if (isYaesu) "MD0;" else "MD;"
        val resp = query(transport, cmd) ?: return null
        val code = resp.removePrefix("MD0").removePrefix("MD").removeSuffix(";").trim()
        return if (isYaesu) {
            when (code) {
                "1" -> RigModulation.LSB
                "2" -> RigModulation.USB
                "3" -> RigModulation.CW
                "4" -> RigModulation.FM
                "5" -> RigModulation.AM
                "6" -> RigModulation.RTTY
                "7" -> RigModulation.CW_R
                "8" -> RigModulation.LSB_DATA
                "C" -> RigModulation.USB_DATA
                else -> RigModulation.UNKNOWN
            }
        } else {
            when (code) {
                "1" -> RigModulation.LSB
                "2" -> RigModulation.USB
                "3" -> RigModulation.CW
                "4" -> RigModulation.FM
                "5" -> RigModulation.AM
                "6" -> RigModulation.RTTY
                "7" -> RigModulation.CW_R
                else -> RigModulation.UNKNOWN
            }
        }
    }

    override fun writeModulation(transport: CatTransport, modulation: RigModulation): Boolean {
        val cmd = if (isYaesu) {
            val code = when (modulation) {
                RigModulation.LSB -> "1"
                RigModulation.USB -> "2"
                RigModulation.CW -> "3"
                RigModulation.FM -> "4"
                RigModulation.AM -> "5"
                RigModulation.RTTY -> "6"
                RigModulation.CW_R -> "7"
                RigModulation.LSB_DATA -> "8"
                RigModulation.USB_DATA -> "C"
                RigModulation.FM_DATA -> "4"
                RigModulation.UNKNOWN -> return false
            }
            "MD0$code;"
        } else {
            val code = when (modulation) {
                RigModulation.LSB, RigModulation.LSB_DATA -> "1"
                RigModulation.USB, RigModulation.USB_DATA -> "2"
                RigModulation.CW -> "3"
                RigModulation.FM, RigModulation.FM_DATA -> "4"
                RigModulation.AM -> "5"
                RigModulation.RTTY -> "6"
                RigModulation.CW_R -> "7"
                RigModulation.UNKNOWN -> return false
            }
            "MD$code;"
        }
        transport.write(cmd.toByteArray(Charsets.US_ASCII), 250)
        return true
    }

    override fun setPtt(transport: CatTransport, transmit: Boolean): Boolean {
        val cmd = if (isYaesu) {
            if (transmit) "TX1;" else "TX0;"
        } else {
            if (transmit) "TX1;" else "RX;"
        }
        transport.write(cmd.toByteArray(Charsets.US_ASCII), 250)
        return true
    }

    private fun query(transport: CatTransport, cmd: String): String? {
        transport.flushInput()
        transport.write(cmd.toByteArray(Charsets.US_ASCII), 250)
        val raw = transport.read(64, 250)
        if (raw.isEmpty()) return null
        val text = raw.toString(Charsets.US_ASCII)
        val endIdx = text.indexOf(';')
        return if (endIdx >= 0) text.substring(0, endIdx + 1) else text
    }
}

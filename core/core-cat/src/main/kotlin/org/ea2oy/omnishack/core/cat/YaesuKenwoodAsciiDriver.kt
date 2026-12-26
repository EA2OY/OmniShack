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
        val isQmxOrElecraft = profile.id.contains("qmx", ignoreCase = true) ||
            profile.id.contains("elecraft", ignoreCase = true) ||
            profile.id.contains("kx", ignoreCase = true) ||
            profile.id.contains("trusdx", ignoreCase = true)
        val cmd = if (isYaesu) {
            if (transmit) "TX1;" else "TX0;"
        } else if (isQmxOrElecraft) {
            if (transmit) "TX;" else "RX;"
        } else {
            if (transmit) "TX1;" else "RX;"
        }
        transport.write(cmd.toByteArray(Charsets.US_ASCII), 250)
        return true
    }

    override fun readMeters(transport: CatTransport): RigMeters? {
        if (!profile.supportsMeters || !isYaesu) return null
        fun readRm(idx: Int): Int {
            val r = query(transport, "RM$idx;") ?: return 0
            val digits = r.removePrefix("RM$idx").removeSuffix(";").take(3)
            return digits.toIntOrNull()?.coerceIn(0, 255) ?: 0
        }
        val s = readRm(1)
        val comp = readRm(3)
        val alc = readRm(4)
        val po = readRm(5)
        val swr = readRm(6)
        return RigMeters(sMeterRaw = s, rfPowerRaw = po, swrRaw = swr, alcRaw = alc, compRaw = comp)
    }

    /**
     * Full Yaesu Modern & Classic ASCII Front-Panel Control (FTX-1, FT-710, FTDX10, FTDX101,
     * FT-991A, FT-891, FTDX3000, FTDX1200, FT-450D, FT-950, FT-2000) & Kenwood TS-590/890/990.
     */
    override fun applyControlCommand(transport: CatTransport, command: RigControlCommand): Boolean {
        val cmd: String = if (isYaesu) {
            when (command) {
                is RigControlCommand.SetRfPower -> String.format(java.util.Locale.US, "PC%03d;", command.percent0To100.coerceIn(5, 100))
                is RigControlCommand.SetAfGain -> String.format(java.util.Locale.US, "AG0%03d;", (command.percent0To100.coerceIn(0, 100) * 255) / 100)
                is RigControlCommand.SetRfGain -> String.format(java.util.Locale.US, "RG0%03d;", (command.percent0To100.coerceIn(0, 100) * 255) / 100)
                is RigControlCommand.SetMicGain -> String.format(java.util.Locale.US, "MG%03d;", command.percent0To100.coerceIn(0, 100))
                is RigControlCommand.SetPreamp -> "PA0${command.level0To2.coerceIn(0, 2)};"
                is RigControlCommand.SetAttenuator -> "RA0${if (command.enabled) 1 else 0};"
                is RigControlCommand.SetIpPlus -> "PA0${if (command.enabled) 0 else 1};" // Yaesu IPO = PA00;
                is RigControlCommand.SetAgc -> when (command.mode) {
                    org.ea2oy.omnishack.core.model.RigAgcMode.FAST -> "GT01;"
                    org.ea2oy.omnishack.core.model.RigAgcMode.MID -> "GT02;"
                    org.ea2oy.omnishack.core.model.RigAgcMode.SLOW -> "GT03;"
                }
                is RigControlCommand.SetNoiseBlanker -> "NB0${if (command.enabled) 1 else 0};"
                is RigControlCommand.SetNoiseReduction -> {
                    val lvl = String.format(java.util.Locale.US, "RL0%02d;", command.level0To15.coerceIn(1, 15))
                    "NR0${if (command.enabled) 1 else 0};$lvl"
                }
                is RigControlCommand.SetAutoNotch -> "BC0${if (command.enabled) 1 else 0};"
                is RigControlCommand.SetCompressor -> "PR0${if (command.enabled) 1 else 0};"
                is RigControlCommand.SetVox -> "VX${if (command.enabled) 1 else 0};"
                is RigControlCommand.SetSplit -> "FT${if (command.enabled) 1 else 0};"
                is RigControlCommand.SwapVfoAb -> "SV;"
                is RigControlCommand.StartAtuTune -> "AC002;"
                is RigControlCommand.SetFilter -> when (command.filterIndex1To3.coerceIn(1, 3)) {
                    1 -> "SH012;" // Wide (~2400-3000 Hz)
                    2 -> "SH008;" // Mid (~1800 Hz)
                    else -> "SH003;" // Narrow (~500 Hz)
                }
                else -> return false
            }
        } else {
            when (command) {
                is RigControlCommand.SetRfPower -> String.format(java.util.Locale.US, "PC%03d;", command.percent0To100.coerceIn(5, 100))
                is RigControlCommand.SetAfGain -> String.format(java.util.Locale.US, "AG0%03d;", (command.percent0To100.coerceIn(0, 100) * 255) / 100)
                is RigControlCommand.SetPreamp -> "PA${if (command.level0To2 > 0) 1 else 0};"
                is RigControlCommand.SetAttenuator -> "RA${if (command.enabled) "01" else "00"};"
                is RigControlCommand.SetNoiseBlanker -> "NB${if (command.enabled) 1 else 0};"
                is RigControlCommand.SetNoiseReduction -> "NR${if (command.enabled) 1 else 0};"
                is RigControlCommand.StartAtuTune -> "AC111;"
                else -> return false
            }
        }
        transport.write(cmd.toByteArray(Charsets.US_ASCII), 250)
        return true
    }

    private fun query(transport: CatTransport, cmd: String): String? {
        transport.flushInput()
        transport.write(cmd.toByteArray(Charsets.US_ASCII), 250)
        val sb = StringBuilder(64)
        val deadline = System.currentTimeMillis() + 260L
        while (System.currentTimeMillis() < deadline) {
            val raw = transport.read(64, 65)
            if (raw.isNotEmpty()) {
                sb.append(raw.toString(Charsets.US_ASCII))
                val endIdx = sb.indexOf(";")
                if (endIdx >= 0) return sb.substring(0, endIdx + 1)
            }
        }
        return if (sb.isNotEmpty()) sb.toString() else null
    }
}

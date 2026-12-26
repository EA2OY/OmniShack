package org.ea2oy.omnishack.features.satellites

import org.ea2oy.omnishack.core.model.Band
import org.ea2oy.omnishack.core.model.QsoRecord
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class DopplerRigTopology {
    HALF_DUPLEX_SPLIT,  // IC-7100, FT-817/818, IC-705, mcHF (freeze CAT during TX!)
    FULL_DUPLEX_MAIN_SUB, // IC-9700 (0x25 Main/Sub), IC-9100, FT-847
    DUAL_RIG_USB_HUB,   // 2 independent CAT sessions (Rig RX + Rig TX)
    DUAL_HT_5KHZ_TABLE  // Handhelds without CAT (+10/+5/0/-5/-10 kHz table)
}

data class TransverterLoOffsetConfig(
    val rxLoHz: Long = 0L, // e.g. QO-100 LNB = 9_750_000_000L -> IF 739.65 MHz
    val txLoHz: Long = 0L  // e.g. QO-100 Upconverter 432->2400 = 1_968_000_000L
) {
    fun rfToRadioRxHz(rfHz: Long): Long = (rfHz - rxLoHz).coerceAtLeast(100_000L)
    fun rfToRadioTxHz(rfHz: Long): Long = (rfHz - txLoHz).coerceAtLeast(100_000L)

    companion object {
        val NONE = TransverterLoOffsetConfig(0L, 0L)
        val QO100_LNB9750_TX432 = TransverterLoOffsetConfig(
            rxLoHz = 9_750_000_000L, // 10489.650 MHz -> 739.650 MHz
            txLoHz = 1_968_000_000L  // 2400.150 MHz -> 432.150 MHz
        )
    }
}

data class DopplerFrequencySolution(
    val rfRxHz: Long,
    val rfTxHz: Long,
    val radioRxHz: Long,
    val radioTxHz: Long,
    val rxDopplerShiftHz: Long,
    val txDopplerShiftHz: Long,
    val recommendedFmChannelSlot: Int // -2..+2 for Dual-HT 5 kHz steps (+10/+5/0/-5/-10 kHz)
)

/**
 * Real-time Satellite Doppler CAT Controller (HARDWARE-AND-AUDIO-SPEC.md §5):
 * - Normal & Inverting linear transponders
 * - LNB / Transverter LO offset translation (QO-100!)
 * - Half-Duplex TX Freeze (never sends CAT while PTT is active on IC-7100/FT-817)
 * - Hysteresis anti-saturation filter (>=500 Hz FM, >=20 Hz SSB/CW/FT4).
 */
class SatelliteDopplerController(
    val topology: DopplerRigTopology = DopplerRigTopology.HALF_DUPLEX_SPLIT,
    val loOffsets: TransverterLoOffsetConfig = TransverterLoOffsetConfig.NONE
) {
    private var lastSentRadioRxHz: Long = 0L
    private var lastSentRadioTxHz: Long = 0L

    fun computeFrequencies(
        transponder: SatelliteTransponder,
        lookAngle: SatelliteLookAngle,
        userDialOffsetHz: Long = 0L
    ): DopplerFrequencySolution {
        val beta = lookAngle.dopplerFactorBeta
        val nominalDl = transponder.downlinkCenterHz + userDialOffsetHz
        val nominalUl = if (transponder.inverting) {
            transponder.uplinkCenterHz - userDialOffsetHz
        } else {
            transponder.uplinkCenterHz + userDialOffsetHz
        }

        val rfRx = (nominalDl * (1.0 + beta)).roundToLong()
        val rfTx = (nominalUl * (1.0 - beta)).roundToLong()
        val rxShift = rfRx - nominalDl
        val txShift = rfTx - nominalUl
        val fmSlot = (rxShift / 5_000.0).let { kotlin.math.round(it).toInt().coerceIn(-2, 2) }

        return DopplerFrequencySolution(
            rfRxHz = rfRx,
            rfTxHz = rfTx,
            radioRxHz = loOffsets.rfToRadioRxHz(rfRx),
            radioTxHz = loOffsets.rfToRadioTxHz(rfTx),
            rxDopplerShiftHz = rxShift,
            txDopplerShiftHz = txShift,
            recommendedFmChannelSlot = fmSlot
        )
    }

    /**
     * Decides whether a new CAT frequency command should be dispatched to the rig,
     * respecting Half-Duplex TX Freeze and anti-saturation step hysteresis.
     */
    fun shouldDispatchCatUpdate(
        solution: DopplerFrequencySolution,
        isFmMode: Boolean,
        isTransmitting: Boolean
    ): Pair<Boolean, Boolean> {
        // Rule of Gold for Half-Duplex (IC-7100, FT-817, mcHF): NEVER send CAT while TX is active!
        if (topology == DopplerRigTopology.HALF_DUPLEX_SPLIT && isTransmitting) {
            return false to false
        }
        val minStepHz = if (isFmMode) 500L else 20L
        val sendRx = abs(solution.radioRxHz - lastSentRadioRxHz) >= minStepHz
        val sendTx = topology != DopplerRigTopology.DUAL_HT_5KHZ_TABLE &&
            abs(solution.radioTxHz - lastSentRadioTxHz) >= minStepHz

        if (sendRx) lastSentRadioRxHz = solution.radioRxHz
        if (sendTx) lastSentRadioTxHz = solution.radioTxHz
        return sendRx to sendTx
    }

    /**
     * Builds a strict ARRL LoTW-compliant Satellite QsoRecord with PROP_MODE=SAT, SAT_NAME,
     * SAT_MODE, BAND_RX, FREQ_RX (always RF post-offset!), and VUCC_GRIDS.
     */
    companion object {
        fun buildSatelliteQsoRecord(
            workedCall: String,
            workedGrid: String,
            myCall: String,
            myGrid: String,
            satellite: OrbitalElements,
            transponder: SatelliteTransponder,
            solution: DopplerFrequencySolution,
            qsoDateYyyymmdd: String,
            timeOnHhmmss: String,
            rstSent: String = "59",
            rstRcvd: String = "59",
            myVuccGrids: String? = null
        ): QsoRecord {
            val txBand = freqToAdifBand(solution.rfTxHz)
            val rxBand = freqToAdifBand(solution.rfRxHz)
            val extra = linkedMapOf(
                "PROP_MODE" to "SAT",
                "SAT_NAME" to satellite.lotwSatName.uppercase(),
                "SAT_MODE" to transponder.satModeCode.uppercase(),
                "BAND_RX" to rxBand,
                "FREQ_RX" to String.format(Locale.US, "%.6f", solution.rfRxHz / 1_000_000.0)
            )
            if (!myVuccGrids.isNullOrBlank()) {
                extra["MY_VUCC_GRIDS"] = myVuccGrids.uppercase()
            }
            return QsoRecord(
                call = workedCall.uppercase(),
                qsoDate = qsoDateYyyymmdd,
                timeOn = timeOnHhmmss,
                freqHz = solution.rfTxHz,
                band = txBand,
                mode = transponder.uplinkMode.uppercase(),
                rstSent = rstSent,
                rstRcvd = rstRcvd,
                gridsquare = workedGrid.uppercase().takeIf { it.isNotBlank() },
                myGridsquare = myGrid.uppercase(),
                stationCallsign = myCall.uppercase(),
                extraAdifFields = extra
            )
        }

        private fun freqToAdifBand(freqHz: Long): String = when {
            freqHz in 144_000_000L..148_000_000L -> "2m"
            freqHz in 430_000_000L..440_000_000L -> "70cm"
            freqHz in 1_240_000_000L..1_300_000_000L -> "23cm"
            freqHz in 2_300_000_000L..2_450_000_000L -> "13cm"
            freqHz in 10_000_000_000L..10_500_000_000L -> "3cm"
            else -> Band.fromFrequencyHz(freqHz)?.label ?: "2m"
        }
    }
}

enum class RotatorProtocol {
    HAMLIB_ROTCTLD_TCP,
    YAESU_GS232B,
    EASYCOMM_II,
    ALFA_SPID_ROT2PROG
}

data class RotatorPosition(val azimuthDeg: Double, val elevationDeg: Double)

/**
 * Az/El Antenna Rotator Protocol Encoder & Hamlib rotctld TCP Client (HARDWARE-AND-AUDIO-SPEC.md §5.3):
 * - Supports Hamlib rotctld (TCP :4533), Yaesu GS-232A/B, EasyComm II/III, and Alfa SPID ROT2PROG (13 bytes)
 * - Includes angular Deadband filter and 180° Elevation Flip Mode for zenith passes.
 */
object RotatorProtocolCodec {

    fun applyFlipMode180(azDeg: Double, elDeg: Double, flipActive: Boolean): RotatorPosition {
        if (!flipActive) {
            return RotatorPosition(
                azimuthDeg = ((azDeg % 360.0) + 360.0) % 360.0,
                elevationDeg = elDeg.coerceIn(0.0, 90.0)
            )
        }
        return RotatorPosition(
            azimuthDeg = ((azDeg + 180.0) % 360.0 + 360.0) % 360.0,
            elevationDeg = (180.0 - elDeg).coerceIn(90.0, 180.0)
        )
    }

    fun exceedsDeadband(current: RotatorPosition, target: RotatorPosition, deadbandDeg: Double = 3.0): Boolean {
        val dAzRaw = abs(target.azimuthDeg - current.azimuthDeg)
        val dAz = minOf(dAzRaw, 360.0 - dAzRaw)
        val dEl = abs(target.elevationDeg - current.elevationDeg)
        return dAz >= deadbandDeg || dEl >= deadbandDeg
    }

    fun encodeGs232B(azDeg: Double, elDeg: Double): String {
        val az = azDeg.roundToLong().coerceIn(0L, 450L)
        val el = elDeg.roundToLong().coerceIn(0L, 180L)
        return String.format(Locale.US, "W%03d %03d\r\n", az, el)
    }

    fun encodeEasyCommII(azDeg: Double, elDeg: Double): String {
        return String.format(Locale.US, "AZ%.1f EL%.1f UP000 XXX DN000 XXX\n", azDeg.coerceIn(0.0, 360.0), elDeg.coerceIn(0.0, 180.0))
    }

    /**
     * Encodes an Alfa SPID ROT2PROG 13-byte binary Set Position packet (0x57 ... 0x2F 0x20).
     */
    fun encodeSpidRot2Prog(azDeg: Double, elDeg: Double, pulsesPerDeg: Int = 1): ByteArray {
        val h = ((azDeg + 360.0) * pulsesPerDeg).roundToLong().toInt()
        val v = ((elDeg + 360.0) * pulsesPerDeg).roundToLong().toInt()
        val hStr = String.format(Locale.US, "%04d", h)
        val vStr = String.format(Locale.US, "%04d", v)
        return byteArrayOf(
            0x57, // Start 'W'
            hStr[0].code.toByte(), hStr[1].code.toByte(), hStr[2].code.toByte(), hStr[3].code.toByte(),
            pulsesPerDeg.toByte(),
            vStr[0].code.toByte(), vStr[1].code.toByte(), vStr[2].code.toByte(), vStr[3].code.toByte(),
            pulsesPerDeg.toByte(),
            0x2F, // Set position command
            0x20  // End
        )
    }
}

class RotctldTcpClient(
    private val host: String,
    private val port: Int = 4533
) {
    fun getPosition(): RotatorPosition? = exchange("p\n", expectedLines = 2)?.let { lines ->
        val az = lines.getOrNull(0)?.trim()?.toDoubleOrNull() ?: return null
        val el = lines.getOrNull(1)?.trim()?.toDoubleOrNull() ?: return null
        RotatorPosition(az, el)
    }

    fun setPosition(azDeg: Double, elDeg: Double): Boolean {
        val cmd = String.format(Locale.US, "P %.1f %.1f\n", azDeg, elDeg)
        return exchange(cmd, expectedLines = 1)?.firstOrNull()?.startsWith("RPRT 0") == true
    }

    fun stop(): Boolean = exchange("S\n", expectedLines = 1)?.firstOrNull()?.startsWith("RPRT 0") == true

    private fun exchange(command: String, expectedLines: Int): List<String>? {
        return runCatching {
            Socket().use { sock ->
                sock.connect(InetSocketAddress(host, port), 2_000)
                sock.soTimeout = 1_500
                val out = PrintWriter(sock.getOutputStream(), true)
                val inp = BufferedReader(InputStreamReader(sock.getInputStream()))
                out.print(command)
                out.flush()
                val res = mutableListOf<String>()
                repeat(expectedLines) {
                    val line = inp.readLine() ?: return@repeat
                    res.add(line)
                }
                res
            }
        }.getOrNull()
    }
}

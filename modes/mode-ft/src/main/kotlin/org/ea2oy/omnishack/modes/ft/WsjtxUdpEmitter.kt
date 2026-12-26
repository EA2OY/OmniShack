package org.ea2oy.omnishack.modes.ft

import org.ea2oy.omnishack.core.model.QsoRecord
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * WSJT-X NetworkMessage v2 UDP Protocol Emitter (default port 2237).
 * Uses big-endian Qt QDataStream framing (magic 0xADBCCBDA, schema 2) for seamless LAN interop
 * with GridTracker2, JTAlert, Log4OM, N1MM+ and Wavelog.
 */
class WsjtxUdpEmitter(
    private val clientId: String = "OmniShack",
    private val targetHost: String = "255.255.255.255",
    private val targetPort: Int = DEFAULT_PORT
) {
    fun buildHeartbeatPacket(version: String = "0.1.0", revision: String = "EA2OY"): ByteArray {
        val baos = ByteArrayOutputStream()
        val out = DataOutputStream(baos)
        writeHeader(out, TYPE_HEARTBEAT)
        out.writeInt(2) // max schema number
        writeUtf8(out, version)
        writeUtf8(out, revision)
        out.flush()
        return baos.toByteArray()
    }

    fun buildStatusPacket(
        dialFreqHz: Long,
        modeName: String,
        dxCall: String,
        report: String,
        txEnabled: Boolean,
        transmitting: Boolean,
        decoding: Boolean,
        rxDfHz: Int,
        txDfHz: Int,
        deCall: String,
        deGrid: String,
        dxGrid: String
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        val out = DataOutputStream(baos)
        writeHeader(out, TYPE_STATUS)
        out.writeLong(dialFreqHz)
        writeUtf8(out, modeName)
        writeUtf8(out, dxCall)
        writeUtf8(out, report)
        writeUtf8(out, modeName) // tx mode
        out.writeBoolean(txEnabled)
        out.writeBoolean(transmitting)
        out.writeBoolean(decoding)
        out.writeInt(rxDfHz)
        out.writeInt(txDfHz)
        writeUtf8(out, deCall)
        writeUtf8(out, deGrid)
        writeUtf8(out, dxGrid)
        out.writeBoolean(false) // tx watchdog
        writeUtf8(out, "") // sub-mode
        out.writeBoolean(false) // fast mode
        out.flush()
        return baos.toByteArray()
    }

    fun buildDecodePacket(
        msSinceMidnightUtc: Int,
        snrDb: Int,
        deltaTimeSec: Double,
        deltaFreqHz: Int,
        modeSymbol: String, // "~" for FT8, "+" for FT4
        message: String,
        isNew: Boolean = true,
        lowConfidence: Boolean = false
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        val out = DataOutputStream(baos)
        writeHeader(out, TYPE_DECODE)
        out.writeBoolean(isNew)
        out.writeInt(msSinceMidnightUtc)
        out.writeInt(snrDb)
        out.writeDouble(deltaTimeSec)
        out.writeInt(deltaFreqHz)
        writeUtf8(out, modeSymbol)
        writeUtf8(out, message)
        out.writeBoolean(lowConfidence)
        out.writeBoolean(false) // off air
        out.flush()
        return baos.toByteArray()
    }

    fun buildLoggedAdifPacket(adifRecord: String): ByteArray {
        val baos = ByteArrayOutputStream()
        val out = DataOutputStream(baos)
        writeHeader(out, TYPE_LOGGED_ADIF)
        writeUtf8(out, adifRecord)
        out.flush()
        return baos.toByteArray()
    }

    fun buildQsoLoggedSummaryPacket(record: QsoRecord): ByteArray {
        val adif = buildString {
            append("<CALL:${record.call.length}>${record.call}")
            append("<BAND:${record.band.length}>${record.band}")
            append("<MODE:${record.mode.length}>${record.mode}")
            record.submode?.let { append("<SUBMODE:${it.length}>$it") }
            append("<QSO_DATE:${record.qsoDate.length}>${record.qsoDate}")
            append("<TIME_ON:${record.timeOn.length}>${record.timeOn}")
            append("<RST_SENT:${record.rstSent.length}>${record.rstSent}")
            append("<RST_RCVD:${record.rstRcvd.length}>${record.rstRcvd}")
            record.gridsquare?.let { append("<GRIDSQUARE:${it.length}>$it") }
            append("<EOR>")
        }
        return buildLoggedAdifPacket(adif)
    }

    fun sendPacket(payload: ByteArray): Boolean {
        return runCatching {
            DatagramSocket().use { sock ->
                sock.broadcast = true
                val addr = InetAddress.getByName(targetHost)
                val packet = DatagramPacket(payload, payload.size, addr, targetPort)
                sock.send(packet)
            }
            true
        }.getOrDefault(false)
    }

    private fun writeHeader(out: DataOutputStream, messageType: Int) {
        out.writeInt(MAGIC_NUMBER.toInt())
        out.writeInt(SCHEMA_VERSION)
        out.writeInt(messageType)
        writeUtf8(out, clientId)
    }

    private fun writeUtf8(out: DataOutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        out.writeInt(bytes.size)
        out.write(bytes)
    }

    companion object {
        const val DEFAULT_PORT = 2237
        const val MAGIC_NUMBER: UInt = 0xADBCCBDAu
        const val SCHEMA_VERSION = 2

        const val TYPE_HEARTBEAT = 0
        const val TYPE_STATUS = 1
        const val TYPE_DECODE = 2
        const val TYPE_QSO_LOGGED = 5
        const val TYPE_LOGGED_ADIF = 12
    }
}

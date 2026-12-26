package org.ea2oy.omnishack.core.cat

import org.ea2oy.omnishack.core.model.RigModulation
import org.ea2oy.omnishack.core.model.RigProfile
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * TCP Socket CAT Transport for Hamlib rigctld (default port 4532), flrig, or Wi-Fi serial bridges.
 */
class TcpCatTransport(
    private val host: String,
    private val port: Int = 4532,
    private val connectTimeoutMs: Int = 3_000
) : CatTransport {

    private var socket: Socket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    override var isOpen: Boolean = false
        private set

    override val description: String = "TCP $host:$port"

    override fun open(baudRate: Int, dataBits: Int, stopBits: Int, parity: Int) {
        val sock = Socket()
        sock.connect(InetSocketAddress(host, port), connectTimeoutMs)
        sock.soTimeout = 1_000
        sock.tcpNoDelay = true
        socket = sock
        input = sock.getInputStream()
        output = sock.getOutputStream()
        isOpen = true
    }

    override fun close() {
        isOpen = false
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        input = null
        output = null
        socket = null
    }

    override fun write(data: ByteArray, timeoutMs: Int) {
        val out = output ?: throw IOException("Socket TCP cerrado")
        out.write(data)
        out.flush()
    }

    override fun read(maxBytes: Int, timeoutMs: Int): ByteArray {
        val inp = input ?: return ByteArray(0)
        val sock = socket ?: return ByteArray(0)
        sock.soTimeout = timeoutMs.coerceAtLeast(25)
        val buf = ByteArray(maxBytes)
        return try {
            val n = inp.read(buf)
            if (n > 0) buf.copyOf(n) else ByteArray(0)
        } catch (_: java.net.SocketTimeoutException) {
            ByteArray(0)
        }
    }

    override fun setDtr(enabled: Boolean) {
        // Not applicable over TCP rigctld
    }

    override fun setRts(enabled: Boolean) {
        // Not applicable over TCP rigctld
    }

    override fun flushInput() {
        val inp = input ?: return
        try {
            val avail = inp.available()
            if (avail > 0) {
                inp.skip(avail.toLong())
            }
        } catch (_: Exception) {
        }
    }
}

/**
 * Hamlib rigctld Network Protocol Driver (default TCP port 4532).
 * Enables controlling >250 transceivers over Wi-Fi/LAN via a shack PC or Raspberry Pi.
 */
class RigctldDriver(override val profile: RigProfile) : RigProtocolDriver {

    override fun initialize(transport: CatTransport) {
        transport.flushInput()
    }

    override fun readFrequencyHz(transport: CatTransport): Long? {
        val lines = sendCommandLines(transport, "f\n", expectedLines = 1)
        return lines.firstOrNull()?.trim()?.toLongOrNull()
    }

    override fun writeFrequencyHz(transport: CatTransport, freqHz: Long): Boolean {
        val lines = sendCommandLines(transport, "F $freqHz\n", expectedLines = 1)
        return lines.firstOrNull()?.startsWith("RPRT 0") == true
    }

    override fun readModulation(transport: CatTransport): RigModulation? {
        val lines = sendCommandLines(transport, "m\n", expectedLines = 2)
        val modeStr = lines.firstOrNull()?.trim()?.uppercase() ?: return null
        return when (modeStr) {
            "USB" -> RigModulation.USB
            "LSB" -> RigModulation.LSB
            "PKTUSB", "DATA-U", "DIGU" -> RigModulation.USB_DATA
            "PKTLSB", "DATA-L", "DIGL" -> RigModulation.LSB_DATA
            "CW" -> RigModulation.CW
            "CWR" -> RigModulation.CW_R
            "RTTY", "RTTYR" -> RigModulation.RTTY
            "FM" -> RigModulation.FM
            "PKTFM" -> RigModulation.FM_DATA
            "AM" -> RigModulation.AM
            else -> RigModulation.UNKNOWN
        }
    }

    override fun writeModulation(transport: CatTransport, modulation: RigModulation): Boolean {
        val (modeToken, passband) = when (modulation) {
            RigModulation.USB -> "USB" to 2400
            RigModulation.LSB -> "LSB" to 2400
            RigModulation.USB_DATA -> "PKTUSB" to 3000
            RigModulation.LSB_DATA -> "PKTLSB" to 3000
            RigModulation.CW -> "CW" to 500
            RigModulation.CW_R -> "CWR" to 500
            RigModulation.RTTY -> "RTTY" to 500
            RigModulation.FM -> "FM" to 12000
            RigModulation.FM_DATA -> "PKTFM" to 12000
            RigModulation.AM -> "AM" to 6000
            RigModulation.UNKNOWN -> "USB" to 2400
        }
        val lines = sendCommandLines(transport, "M $modeToken $passband\n", expectedLines = 1)
        return lines.firstOrNull()?.startsWith("RPRT 0") == true
    }

    override fun setPtt(transport: CatTransport, transmit: Boolean): Boolean {
        val lines = sendCommandLines(transport, "T ${if (transmit) 1 else 0}\n", expectedLines = 1)
        return lines.firstOrNull()?.startsWith("RPRT 0") == true
    }

    override fun readMeters(transport: CatTransport): RigMeters? {
        val sLine = sendCommandLines(transport, "l STRENGTH\n", expectedLines = 1).firstOrNull()?.trim()
        val sDb = sLine?.toIntOrNull() ?: return null
        // Map Hamlib S-meter (-54 dB = S0, 0 dB = S9, +60 dB = S9+60) into 0..255 scale
        val sRaw = (((sDb + 54).coerceIn(0, 114)) * 255) / 114
        val swrFloat = sendCommandLines(transport, "l SWR\n", expectedLines = 1).firstOrNull()?.trim()?.toFloatOrNull() ?: 1.0f
        val swrRaw = (((swrFloat - 1.0f).coerceIn(0f, 3.0f) / 3.0f) * 255f).toInt()
        val alcFloat = sendCommandLines(transport, "l ALC\n", expectedLines = 1).firstOrNull()?.trim()?.toFloatOrNull() ?: 0.0f
        val alcRaw = (alcFloat.coerceIn(0f, 1.0f) * 255f).toInt()
        return RigMeters(sMeterRaw = sRaw, swrRaw = swrRaw, alcRaw = alcRaw)
    }

    private fun sendCommandLines(transport: CatTransport, cmd: String, expectedLines: Int): List<String> {
        transport.flushInput()
        transport.write(cmd.toByteArray(Charsets.US_ASCII), 500)
        val sb = StringBuilder()
        val deadline = System.currentTimeMillis() + 500L
        while (System.currentTimeMillis() < deadline) {
            val chunk = transport.read(256, 80)
            if (chunk.isNotEmpty()) {
                sb.append(String(chunk, Charsets.US_ASCII))
                val lineCount = sb.count { it == '\n' }
                if (lineCount >= expectedLines) break
            }
        }
        return sb.toString().lines().filter { it.isNotBlank() }
    }
}

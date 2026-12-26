package org.ea2oy.omnishack.modes.freedv

import android.hardware.usb.UsbManager
import org.ea2oy.omnishack.core.cat.UsbSerialCatTransport
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * JNI Bridge to native C++20 `libmodem_advanced.so` (16 KB ELF aligned):
 * - Native C++ FT2 (3.8s) 4-FSK modulator & matched-filter demodulator
 * - Native C++ 1s OFDM Acoustic Burst modem (Rattlegram-class)
 * - Native C++ LPC-8 Speech Frame Vocoder analyzer (FreeDV-class)
 */
object AdvancedNativeModems {
    @Volatile
    var isNativeLoaded: Boolean = false
        private set

    init {
        isNativeLoaded = runCatching {
            System.loadLibrary("modem_advanced")
            true
        }.getOrDefault(false)
    }

    external fun nativeFt2Modulate12k(payloadBytes: ByteArray, baseFreqHz: Float = 1500f): FloatArray
    external fun nativeFt2Demodulate12k(pcm12k: FloatArray, baseFreqHz: Float = 1500f): ByteArray
    external fun nativeOfdmBurstModulate12k(payloadBytes: ByteArray, baseFreqHz: Float = 1200f): FloatArray
    external fun nativeOfdmBurstDemodulate12k(pcm12k: FloatArray, baseFreqHz: Float = 1200f): ByteArray
    external fun nativeLpc8AnalyzeFrame(framePcm: FloatArray): FloatArray
}

/**
 * Live UDP Control Socket for Icom LAN/Wi-Fi Protocol (wfview / IC-705 / IC-9700 / IC-7610).
 * Sends real 16-byte `ARE_YOU_THERE` (0x03) packets over UDP port 50001 and validates `I_AM_HERE` (0x04).
 */
class WfviewUdpClient(
    private val host: String,
    private val controlPort: Int = 50001
) {
    data class HandshakeResult(
        val connected: Boolean,
        val rigIdHex: String,
        val rttMs: Long,
        val message: String
    )

    fun probeAreYouThere(timeoutMs: Int = 1500): HandshakeResult {
        val myId = 0xEA200001.toInt()
        val txPkt = FreeDvAndIcomNetCodec.buildIcomUdpControlPacket(
            packetType = 0x03, // ARE_YOU_THERE
            seq = 1,
            myId = myId,
            rigId = 0
        )
        val t0 = System.currentTimeMillis()
        return runCatching {
            DatagramSocket().use { sock ->
                sock.soTimeout = timeoutMs
                val addr = InetAddress.getByName(host)
                sock.send(DatagramPacket(txPkt, txPkt.size, addr, controlPort))
                val rxBuf = ByteArray(64)
                val rxPkt = DatagramPacket(rxBuf, rxBuf.size)
                sock.receive(rxPkt)
                val rtt = System.currentTimeMillis() - t0
                if (rxPkt.length >= 16) {
                    val bb = ByteBuffer.wrap(rxBuf, 0, 16).order(ByteOrder.LITTLE_ENDIAN)
                    bb.int // len
                    val type = bb.short.toInt() and 0xFFFF
                    bb.short // seq
                    val rigId = bb.int
                    val ok = (type == 0x04) // I_AM_HERE
                    HandshakeResult(
                        connected = ok,
                        rigIdHex = String.format("0x%08X", rigId),
                        rttMs = rtt,
                        message = if (ok) "Icom/wfview I_AM_HERE OK (${rtt} ms, rigId=${String.format("0x%08X", rigId)})" else "Respuesta UDP tipo 0x${type.toString(16)}"
                    )
                } else {
                    HandshakeResult(false, "0x0", rtt, "Paquete UDP corto (${rxPkt.length} B)")
                }
            }
        }.getOrElse { e ->
            HandshakeResult(false, "0x0", System.currentTimeMillis() - t0, "Sin respuesta wfview ($host:$controlPort): ${e.message}")
        }
    }
}

/**
 * Live USB-OTG Serial Client for NanoVNA / NanoVNA-H / H4 (STM32 VCP VID 0x0483, PID 0x5740).
 * Issues standard `frequencies` and `data 0` commands and parses live S11 sweeps!
 */
object NanoVnaUsbSerialClient {
    const val NANOVNA_VID = 0x0483
    const val NANOVNA_PID = 0x5740

    fun performLiveSweep(usbManager: UsbManager): Pair<NanoVnaSweepSummary?, String> {
        val ports = runCatching { UsbSerialCatTransport.discoverAllPorts(usbManager) }.getOrDefault(emptyList())
        val vnaPort = ports.firstOrNull { it.vendorId == NANOVNA_VID && it.productId == NANOVNA_PID }
            ?: return null to "Conecta un NanoVNA (STM32 0483:5740) por cable USB-OTG."

        if (!usbManager.hasPermission(vnaPort.device)) {
            return null to "Concede permiso USB al NanoVNA desde la pestaña Radio/Audio."
        }

        val transport = vnaPort.createTransport(usbManager)
        return try {
            transport.open(baudRate = 115_200)
            transport.flushInput()

            fun queryLines(cmd: String): List<String> {
                transport.write("$cmd\r\n".toByteArray(Charsets.US_ASCII), 500)
                val acc = StringBuilder()
                val deadline = System.currentTimeMillis() + 1_800L
                while (System.currentTimeMillis() < deadline) {
                    val chunk = transport.read(512, 120)
                    if (chunk.isNotEmpty()) {
                        acc.append(String(chunk, Charsets.US_ASCII))
                        if (acc.contains("ch>")) break
                    }
                }
                return acc.toString().lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.startsWith(cmd) && !it.startsWith("ch>") }
            }

            val freqs = queryLines("frequencies").mapNotNull { it.toLongOrNull() }
            val s11 = queryLines("data 0")
            if (freqs.isEmpty() || s11.isEmpty()) {
                null to "NanoVNA respondió sin datos de barrido (${freqs.size} freqs / ${s11.size} S11)."
            } else {
                val summary = NanoVnaToolkit.parseSweepData(freqs, s11)
                summary to "Barrido NanoVNA USB-OTG real OK (${summary.points.size} puntos S11)"
            }
        } catch (e: Exception) {
            null to "Error leyendo NanoVNA USB-OTG: ${e.message}"
        } finally {
            transport.close()
        }
    }
}

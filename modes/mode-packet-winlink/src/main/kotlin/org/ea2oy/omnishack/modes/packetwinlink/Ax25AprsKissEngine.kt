package org.ea2oy.omnishack.modes.packetwinlink

import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

data class Ax25Address(val callsign: String, val ssid: Int = 0, val hasBeenRepeated: Boolean = false) {
    override fun toString(): String = if (ssid == 0) callsign.uppercase() else "${callsign.uppercase()}-$ssid"
}

data class Ax25UiFrame(
    val destination: Ax25Address,
    val source: Ax25Address,
    val digipeaters: List<Ax25Address> = emptyList(),
    val info: ByteArray
)

/**
 * Complete AX.25 UI-Frame + HDLC Bit-Stuffing + CRC-16-CCITT + KISS TNC Framing + Bell 202 AFSK 1200 bps
 * + APRS Position/Message/ISS Digipeat Codec (MODES-SPEC-AND-DOD.md Bloque 6).
 */
object Ax25AprsKissCodec {

    const val KISS_FEND: Byte = 0xC0.toByte()
    const val KISS_FESC: Byte = 0xDB.toByte()
    const val KISS_TFEND: Byte = 0xDC.toByte()
    const val KISS_TFESC: Byte = 0xDD.toByte()

    fun crc16Ccitt(data: ByteArray): Int {
        var crc = 0xFFFF
        for (b in data) {
            var x = b.toInt() and 0xFF
            repeat(8) {
                val bit = (crc xor x) and 1
                crc = crc ushr 1
                if (bit != 0) crc = crc xor 0x8408
                x = x ushr 1
            }
        }
        return crc xor 0xFFFF
    }

    fun encodeAx25Address(addr: Ax25Address, isLast: Boolean): ByteArray {
        val out = ByteArray(7)
        val padded = addr.callsign.trim().uppercase().padEnd(6, ' ').take(6)
        for (i in 0 until 6) {
            out[i] = ((padded[i].code and 0x7F) shl 1).toByte()
        }
        var ssidByte = 0x60 or ((addr.ssid and 0x0F) shl 1)
        if (addr.hasBeenRepeated) ssidByte = ssidByte or 0x80
        if (isLast) ssidByte = ssidByte or 0x01
        out[6] = ssidByte.toByte()
        return out
    }

    fun decodeAx25Address(bytes: ByteArray, offset: Int): Pair<Ax25Address, Boolean> {
        val call = buildString {
            for (i in 0 until 6) {
                val ch = ((bytes[offset + i].toInt() and 0xFF) ushr 1).toChar()
                if (ch != ' ') append(ch)
            }
        }
        val b6 = bytes[offset + 6].toInt() and 0xFF
        val ssid = (b6 ushr 1) and 0x0F
        val repeated = (b6 and 0x80) != 0
        val isLast = (b6 and 0x01) != 0
        return Ax25Address(call, ssid, repeated) to isLast
    }

    fun encodeAx25UiFrame(frame: Ax25UiFrame): ByteArray {
        val baos = ByteArrayOutputStream()
        baos.write(encodeAx25Address(frame.destination, isLast = false))
        baos.write(encodeAx25Address(frame.source, isLast = frame.digipeaters.isEmpty()))
        frame.digipeaters.forEachIndexed { idx, digi ->
            baos.write(encodeAx25Address(digi, isLast = idx == frame.digipeaters.lastIndex))
        }
        baos.write(0x03) // UI frame Control
        baos.write(0xF0) // PID = No Layer 3
        baos.write(frame.info)
        return baos.toByteArray()
    }

    fun decodeAx25UiFrame(raw: ByteArray): Ax25UiFrame? {
        if (raw.size < 16) return null
        val (dest, _) = decodeAx25Address(raw, 0)
        val (src, srcLast) = decodeAx25Address(raw, 7)
        val digis = mutableListOf<Ax25Address>()
        var pos = 14
        var last = srcLast
        while (!last && pos + 7 <= raw.size) {
            val (d, isEnd) = decodeAx25Address(raw, pos)
            digis.add(d)
            pos += 7
            last = isEnd
        }
        if (pos + 2 > raw.size) return null
        // Skip Control (0x03) and PID (0xF0)
        val info = raw.copyOfRange(pos + 2, raw.size)
        return Ax25UiFrame(dest, src, digis, info)
    }

    fun wrapKissDataFrame(ax25Payload: ByteArray, port0To15: Int = 0): ByteArray {
        val baos = ByteArrayOutputStream(ax25Payload.size + 8)
        baos.write(KISS_FEND.toInt())
        baos.write((port0To15 and 0x0F) shl 4) // Command 0 = Data frame
        for (b in ax25Payload) {
            when (b) {
                KISS_FEND -> {
                    baos.write(KISS_FESC.toInt())
                    baos.write(KISS_TFEND.toInt())
                }
                KISS_FESC -> {
                    baos.write(KISS_FESC.toInt())
                    baos.write(KISS_TFESC.toInt())
                }
                else -> baos.write(b.toInt())
            }
        }
        baos.write(KISS_FEND.toInt())
        return baos.toByteArray()
    }

    fun unwrapKissDataFrame(kissBytes: ByteArray): ByteArray? {
        val baos = ByteArrayOutputStream()
        var started = false
        var seenCmd = false
        var escaped = false
        for (b in kissBytes) {
            if (b == KISS_FEND) {
                if (started && baos.size() > 0) return baos.toByteArray()
                started = true
                seenCmd = false
                escaped = false
                continue
            }
            if (!started) continue
            if (!seenCmd) {
                seenCmd = true
                continue // skip port/cmd byte
            }
            if (escaped) {
                baos.write(if (b == KISS_TFEND) KISS_FEND.toInt() else KISS_FESC.toInt())
                escaped = false
            } else if (b == KISS_FESC) {
                escaped = true
            } else {
                baos.write(b.toInt())
            }
        }
        return baos.toByteArray().takeIf { it.isNotEmpty() }
    }

    /** Formats a standard APRS uncompressed position packet (`=DDMM.mmN/DDDMM.mmE>comment`). */
    fun buildAprsPositionInfo(
        latDeg: Double,
        lonDeg: Double,
        symbolTable: Char = '/',
        symbolCode: Char = '>',
        comment: String = "OmniShack Android"
    ): String {
        val ns = if (latDeg >= 0) 'N' else 'S'
        val ew = if (lonDeg >= 0) 'E' else 'W'
        val latAbs = abs(latDeg)
        val lonAbs = abs(lonDeg)
        val latD = latAbs.toInt()
        val latM = (latAbs - latD) * 60.0
        val lonD = lonAbs.toInt()
        val lonM = (lonAbs - lonD) * 60.0
        return String.format(
            Locale.US,
            "=%02d%05.2f%c%c%03d%05.2f%c%c%s",
            latD, latM, ns, symbolTable, lonD, lonM, ew, symbolCode, comment.take(43)
        )
    }

    /** Formats an APRS directed message (`:DEST     :text{msgId`). */
    fun buildAprsMessageInfo(toCallsign: String, message: String, msgId: String = "01"): String {
        val padded = toCallsign.trim().uppercase().padEnd(9, ' ').take(9)
        return ":$padded:${message.take(67)}{$msgId"
    }

    /** Synthesizes Bell 202 1200 bps AFSK (1200/2200 Hz NRZI + HDLC flags + CRC-16) @ 12 kHz PCM. */
    fun synthesizeBell202Afsk12k(ax25Payload: ByteArray, amplitude: Float = 0.65f): FloatArray {
        val crc = crc16Ccitt(ax25Payload)
        val withFcs = ax25Payload + byteArrayOf((crc and 0xFF).toByte(), ((crc ushr 8) and 0xFF).toByte())

        // Build NRZI bit stream with 16 HDLC 0x7E preamble flags + bit-stuffed body + 4 trailing flags
        val bits = ArrayList<Int>(withFcs.size * 10 + 200)
        repeat(16) {
            for (b in 0 until 8) bits.add((0x7E ushr b) and 1)
        }
        var ones = 0
        for (byte in withFcs) {
            val v = byte.toInt() and 0xFF
            for (b in 0 until 8) {
                val bit = (v ushr b) and 1
                bits.add(bit)
                if (bit == 1) {
                    ones++
                    if (ones == 5) {
                        bits.add(0) // HDLC zero-bit stuffing
                        ones = 0
                    }
                } else {
                    ones = 0
                }
            }
        }
        repeat(4) {
            for (b in 0 until 8) bits.add((0x7E ushr b) and 1)
        }

        // 1200 bps @ 12000 Hz = exact 10 samples/bit!
        val samplesPerBit = 10
        val out = FloatArray(bits.size * samplesPerBit)
        val twoPi = 2.0 * PI
        var toneIsMark = true
        var phase = 0.0
        var pos = 0
        for (bit in bits) {
            if (bit == 0) toneIsMark = !toneIsMark // NRZI: 0 toggles tone, 1 holds tone
            val freq = if (toneIsMark) 1200.0 else 2200.0
            val dphi = twoPi * freq / 12_000.0
            for (k in 0 until samplesPerBit) {
                out[pos++] = (amplitude * sin(phase)).toFloat()
                phase += dphi
                if (phase >= twoPi) phase -= twoPi
            }
        }
        return out
    }

    /**
     * Real Bell 202 1200 bps AFSK Demodulator @ 12 kHz PCM (10 samples/bit):
     * Correlates 1200 Hz (Mark) vs 2200 Hz (Space), decodes NRZI transitions, strips HDLC 0x7E flags,
     * removes HDLC zero-bit stuffing, verifies CRC-16-CCITT FCS, and returns decoded AX.25 UI frames!
     */
    fun demodulateBell202Afsk12k(pcm12k: FloatArray): List<Ax25UiFrame> {
        val samplesPerBit = 10
        if (pcm12k.size < samplesPerBit * 160) return emptyList()
        val twoPi = 2.0 * PI
        val wMark = twoPi * 1200.0 / 12_000.0
        val wSpace = twoPi * 2200.0 / 12_000.0

        val decodedFrames = mutableListOf<Ax25UiFrame>()
        val seenHashes = HashSet<Int>()

        // Try phase offsets 0..9 in steps of 2 to achieve bit clock lock
        for (phaseOff in 0 until samplesPerBit step 2) {
            val numBits = (pcm12k.size - phaseOff) / samplesPerBit
            if (numBits < 128) continue

            var prevToneMark = true
            var shiftReg = 0
            var inFrame = false
            val rawFrameBits = ArrayList<Int>(4096)

            for (bIdx in 0 until numBits) {
                val off = phaseOff + bIdx * samplesPerBit
                var mI = 0.0; var mQ = 0.0
                var sI = 0.0; var sQ = 0.0
                for (k in 0 until samplesPerBit) {
                    val v = pcm12k[off + k].toDouble()
                    mI += v * kotlin.math.cos(wMark * k)
                    mQ += v * sin(wMark * k)
                    sI += v * kotlin.math.cos(wSpace * k)
                    sQ += v * sin(wSpace * k)
                }
                val isMark = (mI * mI + mQ * mQ) >= (sI * sI + sQ * sQ)
                // NRZI decode: same tone = 1, tone change = 0
                val bit = if (isMark == prevToneMark) 1 else 0
                prevToneMark = isMark

                shiftReg = ((shiftReg ushr 1) or (bit shl 7)) and 0xFF
                if (shiftReg == 0x7E) {
                    // Drop the 7 leading bits of this closing 0x7E flag from rawFrameBits
                    if (inFrame && rawFrameBits.size >= 150) {
                        val validCount = rawFrameBits.size - 7
                        val frameBuf = ByteArrayOutputStream()
                        var ones = 0
                        var curByte = 0
                        var bitPos = 0
                        var aborted = false
                        for (i in 0 until validCount) {
                            val b = rawFrameBits[i]
                            if (ones == 5) {
                                if (b == 0) {
                                    ones = 0
                                    continue // Strip HDLC zero-stuffed bit
                                } else {
                                    aborted = true
                                    break
                                }
                            }
                            if (b == 1) ones++ else ones = 0
                            curByte = curByte or (b shl bitPos)
                            bitPos++
                            if (bitPos == 8) {
                                frameBuf.write(curByte)
                                curByte = 0
                                bitPos = 0
                            }
                        }
                        if (!aborted && frameBuf.size() >= 18) {
                            val bytes = frameBuf.toByteArray()
                            val payload = bytes.copyOf(bytes.size - 2)
                            val rxFcs = (bytes[bytes.size - 2].toInt() and 0xFF) or ((bytes[bytes.size - 1].toInt() and 0xFF) shl 8)
                            if (crc16Ccitt(payload) == rxFcs) {
                                val h = payload.contentHashCode()
                                if (seenHashes.add(h)) {
                                    decodeAx25UiFrame(payload)?.let { decodedFrames.add(it) }
                                }
                            }
                        }
                    }
                    inFrame = true
                    rawFrameBits.clear()
                    continue
                }

                if (inFrame) {
                    rawFrameBits.add(bit)
                    if (rawFrameBits.size > 3500) {
                        inFrame = false
                        rawFrameBits.clear()
                    }
                }
            }
            if (decodedFrames.isNotEmpty()) break
        }
        return decodedFrames
    }
}

/**
 * Local KISS-over-TCP TNC Server (default port 8001) enabling third-party APRS/Winlink clients
 * (Pat, APRSdroid, PinPoint, Xastir) to share OmniShack's audio TNC seamlessly.
 */
class KissTcpTncServer(private val port: Int = 8001) {
    private var serverSocket: ServerSocket? = null
    @Volatile
    private var running = false
    val localPort: Int get() = serverSocket?.localPort ?: port

    fun start(onClientAx25Frame: (ByteArray) -> ByteArray?) {
        val srv = ServerSocket(port)
        serverSocket = srv
        running = true
        thread(start = true, isDaemon = true, name = "OmniShack-KISS-TCP") {
            while (running) {
                val client: Socket = runCatching { srv.accept() }.getOrNull() ?: break
                thread(start = true, isDaemon = true) {
                    client.use { sock ->
                        val inp = sock.getInputStream()
                        val out = sock.getOutputStream()
                        val buf = ByteArray(1024)
                        val n = inp.read(buf)
                        if (n > 0) {
                            val ax25 = Ax25AprsKissCodec.unwrapKissDataFrame(buf.copyOf(n))
                            if (ax25 != null) {
                                val reply = onClientAx25Frame(ax25)
                                if (reply != null) {
                                    out.write(Ax25AprsKissCodec.wrapKissDataFrame(reply))
                                    out.flush()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun stop() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
    }
}

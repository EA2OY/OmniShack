package org.ea2oy.omnishack.modes.packetwinlink

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.net.Socket

class PacketWinlinkTest {

    @Test
    fun ax25UiFrameCrc16KissAndBell202AfskSynthesisRoundTrip() {
        val posInfo = Ax25AprsKissCodec.buildAprsPositionInfo(43.2630, -2.9350, comment = "Bilbao EA2OY")
        assertThat(posInfo).startsWith("=4315.78N/00256.10W>")

        val frame = Ax25UiFrame(
            destination = Ax25Address("APZOMS", 0),
            source = Ax25Address("EA2OY", 9),
            digipeaters = listOf(Ax25Address("ARISS", 0)),
            info = posInfo.toByteArray(Charsets.US_ASCII)
        )
        val raw = Ax25AprsKissCodec.encodeAx25UiFrame(frame)
        val decoded = Ax25AprsKissCodec.decodeAx25UiFrame(raw)
        assertThat(decoded).isNotNull()
        assertThat(decoded!!.source.toString()).isEqualTo("EA2OY-9")
        assertThat(decoded.digipeaters.first().toString()).isEqualTo("ARISS")
        assertThat(String(decoded.info, Charsets.US_ASCII)).isEqualTo(posInfo)

        // KISS framing with embedded FEND/FESC escape test
        val kiss = Ax25AprsKissCodec.wrapKissDataFrame(raw + byteArrayOf(Ax25AprsKissCodec.KISS_FEND, Ax25AprsKissCodec.KISS_FESC))
        val unwrapped = Ax25AprsKissCodec.unwrapKissDataFrame(kiss)
        assertThat(unwrapped).isEqualTo(raw + byteArrayOf(Ax25AprsKissCodec.KISS_FEND, Ax25AprsKissCodec.KISS_FESC))

        // Bell 202 AFSK 12 kHz PCM synthesis
        val pcm = Ax25AprsKissCodec.synthesizeBell202Afsk12k(raw)
        assertThat(pcm.size).isGreaterThan(3_000)
        assertThat(pcm.maxOrNull()!!).isGreaterThan(0.5f)
    }

    @Test
    fun kissTcpTncServerEchoesFrameOverRealLoopbackSocket() {
        val server = KissTcpTncServer(port = 0)
        server.start { incoming -> incoming }
        try {
            val frame = Ax25AprsKissCodec.encodeAx25UiFrame(
                Ax25UiFrame(Ax25Address("CQ"), Ax25Address("EA2OY", 7), info = "TEST".toByteArray())
            )
            Socket("127.0.0.1", server.localPort).use { sock ->
                sock.soTimeout = 2_000
                sock.getOutputStream().write(Ax25AprsKissCodec.wrapKissDataFrame(frame))
                sock.getOutputStream().flush()
                val buf = ByteArray(256)
                val n = sock.getInputStream().read(buf)
                val reply = Ax25AprsKissCodec.unwrapKissDataFrame(buf.copyOf(n))
                assertThat(reply).isEqualTo(frame)
            }
        } finally {
            server.stop()
        }
    }

    @Test
    fun winlinkB2fIcs213ArdopAndAcousticEmcommBurstWork() {
        val draft = WinlinkAndEmcommCodec.formatIcs213AsWinlinkMessage(
            "EA2OY", "EA2RCF-10",
            Ics213EmergencyForm("SIMULACRO", "COORD", "EA2OY", "Estado", "2026-12-26", "1200", "Todo OK en cumbre", "EA2OY")
        )
        val b2f = WinlinkAndEmcommCodec.formatB2fMessage(draft)
        assertThat(b2f).contains("From: EA2OY")
        assertThat(b2f).contains("Subject: ICS-213: Estado")
        assertThat(b2f).contains("X-Mailer: OmniShack")

        val cmds = WinlinkAndEmcommCodec.buildArdopConnectCommands("EA2OY", "EA2RCF-10", ArdopBandwidth.BW_500)
        assertThat(cmds).contains("ARQBW 500MAX")

        val burst = WinlinkAndEmcommCodec.buildAcousticEmcommBurst("EA2OY", "IN92", "SOS PRUEBA")
        assertThat(burst.size).isAtMost(170)
    }
}

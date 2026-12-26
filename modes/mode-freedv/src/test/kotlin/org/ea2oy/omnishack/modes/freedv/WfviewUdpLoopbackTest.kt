package org.ea2oy.omnishack.modes.freedv

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import kotlin.concurrent.thread

class WfviewUdpLoopbackTest {

    @Test
    fun wfviewUdpControlHandshakeCompletesOverRealLoopbackSocket() {
        val srv = DatagramSocket(0)
        val port = srv.localPort
        val serverThread = thread(start = true) {
            srv.use { s ->
                val buf = ByteArray(64)
                val pkt = DatagramPacket(buf, buf.size)
                s.receive(pkt)
                val reply = FreeDvAndIcomNetCodec.buildIcomUdpControlPacket(
                    packetType = 0x04, // I_AM_HERE
                    seq = 1,
                    myId = 0x1C705001,
                    rigId = 0xEA200001.toInt()
                )
                s.send(DatagramPacket(reply, reply.size, pkt.address, pkt.port))
            }
        }

        val res = WfviewUdpClient("127.0.0.1", port).probeAreYouThere(timeoutMs = 1500)
        serverThread.join(1000L)
        assertThat(res.connected).isTrue()
        assertThat(res.rigIdHex).isEqualTo("0x1C705001")
    }
}

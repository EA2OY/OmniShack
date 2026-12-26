package org.ea2oy.omnishack.core.cat

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.ea2oy.omnishack.core.model.BuiltInRigProfiles
import org.ea2oy.omnishack.core.model.RigModulation
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

/**
 * Real TCP Loopback Integration Test spinning up an in-process Hamlib rigctld mock server
 * to verify TcpCatTransport + RigctldDriver + RigController (frequency, mode, PTT, meters, Save/Restore).
 */
class TcpRigctldLoopbackTest {

    @Test
    fun rigctldTcpLoopbackEndToEndWorksWithRigController() = runTest {
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val rigFreq = java.util.concurrent.atomic.AtomicLong(14_074_000L)
        val rigMode = java.util.concurrent.atomic.AtomicReference("PKTUSB")
        val rigPtt = java.util.concurrent.atomic.AtomicBoolean(false)

        val serverThread = thread(start = true) {
            try {
                server.accept().use { client ->
                    val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                    val writer = PrintWriter(client.getOutputStream(), true)
                    while (true) {
                        val line = reader.readLine() ?: break
                        val parts = line.trim().split(Regex("\\s+"))
                        when (parts.firstOrNull()) {
                            "f" -> writer.println(rigFreq.get())
                            "F" -> {
                                rigFreq.set(parts[1].toLong())
                                writer.println("RPRT 0")
                            }
                            "m" -> {
                                writer.println(rigMode.get())
                                writer.println("3000")
                            }
                            "M" -> {
                                rigMode.set(parts[1])
                                writer.println("RPRT 0")
                            }
                            "T" -> {
                                rigPtt.set(parts[1] == "1")
                                writer.println("RPRT 0")
                            }
                            "l" -> when (parts.getOrNull(1)) {
                                "STRENGTH" -> writer.println("-12")
                                "SWR" -> writer.println("1.3")
                                "ALC" -> writer.println("0.15")
                                else -> writer.println("0")
                            }
                            else -> writer.println("RPRT -1")
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        try {
            val transport = TcpCatTransport("127.0.0.1", server.localPort)
            val controller = RigController(this)
            val connected = controller.connect(BuiltInRigProfiles.TCP_RIGCTLD, transport)
            assertThat(connected).isTrue()
            assertThat(controller.telemetry.value.frequencyHz).isEqualTo(14_074_000L)
            assertThat(controller.telemetry.value.modulation).isEqualTo(RigModulation.USB_DATA)

            assertThat(controller.setFrequencyHz(7_047_500L)).isTrue()
            assertThat(rigFreq.get()).isEqualTo(7_047_500L)

            assertThat(controller.setModulation(RigModulation.CW)).isTrue()
            assertThat(rigMode.get()).isEqualTo("CW")

            assertThat(controller.setPtt(true)).isTrue()
            assertThat(rigPtt.get()).isTrue()
            assertThat(controller.setPtt(false)).isTrue()
            assertThat(rigPtt.get()).isFalse()

            // Disconnect must restore original 14.074 MHz PKTUSB state
            controller.disconnect()
            assertThat(rigFreq.get()).isEqualTo(14_074_000L)
            assertThat(rigMode.get()).isEqualTo("PKTUSB")
        } finally {
            server.close()
            serverThread.join(1_000)
        }
    }
}

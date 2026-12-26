package org.ea2oy.omnishack.modes.packetwinlink

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class PacketLiveState(
    val kissServerRunning: Boolean = false,
    val kissPort: Int = 8001,
    val decodedPackets: List<String> = emptyList(),
    val statusLog: String = "TNC Software AX.25 1200 bps / KISS :8001 / Winlink ARDOP listo."
)

/**
 * Stateful Live Bell 202 AFSK RX/TX & KISS-over-TCP Controller wired to Oboe 12 kHz PCM.
 */
class PacketLiveController {
    private val _state = MutableStateFlow(PacketLiveState())
    val state: StateFlow<PacketLiveState> = _state.asStateFlow()

    private val kissServer = KissTcpTncServer(8001)
    private val rxLock = Any()
    private val rxBuf = FloatArray(12_000 * 2) // 2s Bell 202 analysis window
    private var rxFill = 0

    fun setStatus(msg: String) {
        _state.update { it.copy(statusLog = msg) }
    }

    fun toggleKissServer(onOutgoingAx25FromClient: (ByteArray) -> Unit) {
        if (_state.value.kissServerRunning) {
            kissServer.stop()
            _state.update { it.copy(kissServerRunning = false, statusLog = "Servidor KISS TCP :8001 detenido.") }
        } else {
            runCatching {
                kissServer.start { clientAx25 ->
                    onOutgoingAx25FromClient(clientAx25)
                    null
                }
                _state.update {
                    it.copy(
                        kissServerRunning = true,
                        kissPort = kissServer.localPort,
                        statusLog = "Servidor KISS TCP activo en puerto ${kissServer.localPort} (Pat/APRSdroid/Xastir listos)."
                    )
                }
            }.onFailure { e ->
                _state.update { it.copy(statusLog = "Error al abrir KISS TCP :8001 -> ${e.message}") }
            }
        }
    }

    /** Called continuously from Oboe 12 kHz RX loop when Packet/APRS mode is active. */
    fun feedRxPcm12k(chunk12k: FloatArray) {
        if (chunk12k.isEmpty()) return
        val window: FloatArray?
        synchronized(rxLock) {
            val copy = minOf(chunk12k.size, rxBuf.size)
            if (rxFill + copy <= rxBuf.size) {
                System.arraycopy(chunk12k, 0, rxBuf, rxFill, copy)
                rxFill += copy
                window = if (rxFill >= 18_000) {
                    val out = rxBuf.copyOf(rxFill)
                    rxFill = 0
                    out
                } else null
            } else {
                val out = rxBuf.copyOf(rxFill)
                System.arraycopy(chunk12k, 0, rxBuf, 0, copy)
                rxFill = copy
                window = out
            }
        }
        window?.let { pcm ->
            val frames = Ax25AprsKissCodec.demodulateBell202Afsk12k(pcm)
            if (frames.isNotEmpty()) {
                val utc = SimpleDateFormat("HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())
                val lines = frames.map { f ->
                    val infoStr = String(f.info, Charsets.US_ASCII).filter { it in ' '..'~' }
                    val path = if (f.digipeaters.isEmpty()) "" else "," + f.digipeaters.joinToString(",")
                    "[$utc] ${f.source}>${f.destination}$path: $infoStr"
                }
                _state.update {
                    it.copy(
                        decodedPackets = (lines + it.decodedPackets).take(60),
                        statusLog = "RX AFSK 1200 bps OK: ${lines.first()}"
                    )
                }
            }
        }
    }

    fun release() {
        kissServer.stop()
    }
}

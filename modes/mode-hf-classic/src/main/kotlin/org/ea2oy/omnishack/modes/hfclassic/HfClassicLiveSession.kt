package org.ea2oy.omnishack.modes.hfclassic

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.ArrayDeque

data class HfClassicLiveState(
    val activeMode: HfClassicMode = HfClassicMode.BPSK31,
    val rsidAuto: Boolean = true,
    val rttyRev: Boolean = false,
    val rttyUos: Boolean = true,
    val rttyProfile: RttyDspProfile = RttyDspProfile.NORMAL,
    val cwWpm: Int = 20,
    val rxFreqHz: Float = 1500f,
    val rxTranscript: String = "RX Oboe 12 kHz en vivo listo.\n",
    val lastRsidDetected: String? = null,
    val xySamples: List<RttyXySample> = emptyList(),
    val lastTxImdPercent: Int = 0
)

/**
 * Stateful Live RX/TX DSP Session for HF Classic modes (BPSK31/63/125, RTTY ITA2, CW, RSID).
 * Consumes continuous 12 kHz PCM chunks from Oboe RX and synthesizes TX 12 kHz PCM for Oboe TX + CAT PTT.
 */
class HfClassicLiveSession {
    private val _state = MutableStateFlow(HfClassicLiveState())
    val state: StateFlow<HfClassicLiveState> = _state.asStateFlow()

    private val rxWindowLock = Any()
    private val rxRing = FloatArray(12_000 * 3) // 3-second sliding analysis window @ 12 kHz
    private var rxFill = 0

    fun setActiveMode(mode: HfClassicMode) {
        _state.update { it.copy(activeMode = mode) }
    }

    fun setRxFreqHz(freqHz: Float) {
        _state.update { it.copy(rxFreqHz = freqHz.coerceIn(300f, 3000f)) }
    }

    fun setRsidAuto(enabled: Boolean) {
        _state.update { it.copy(rsidAuto = enabled) }
    }

    fun setRttyOptions(rev: Boolean? = null, uos: Boolean? = null, profile: RttyDspProfile? = null) {
        _state.update {
            it.copy(
                rttyRev = rev ?: it.rttyRev,
                rttyUos = uos ?: it.rttyUos,
                rttyProfile = profile ?: it.rttyProfile
            )
        }
    }

    fun setCwWpm(wpm: Int) {
        _state.update { it.copy(cwWpm = wpm.coerceIn(8, 45)) }
    }

    fun clearTranscript() {
        _state.update { it.copy(rxTranscript = "") }
    }

    /** Called from OmniShackController Oboe 12 kHz RX loop when HF Classic mode is active. */
    fun feedRxPcm12k(chunk12k: FloatArray) {
        if (chunk12k.isEmpty()) return
        val snapshot: FloatArray?
        synchronized(rxWindowLock) {
            val copyLen = minOf(chunk12k.size, rxRing.size)
            if (rxFill + copyLen <= rxRing.size) {
                System.arraycopy(chunk12k, 0, rxRing, rxFill, copyLen)
                rxFill += copyLen
                snapshot = if (rxFill >= 18_000) { // Analyze every 1.5 seconds of audio
                    val out = rxRing.copyOf(rxFill)
                    rxFill = 0
                    out
                } else null
            } else {
                val out = rxRing.copyOf(rxFill)
                System.arraycopy(chunk12k, 0, rxRing, 0, copyLen)
                rxFill = copyLen
                snapshot = out
            }
        }
        snapshot?.let { processRxWindow(it) }
    }

    private fun processRxWindow(pcm12k: FloatArray) {
        val cur = _state.value
        // 1) Optional RxID auto-detection
        if (cur.rsidAuto) {
            val rsidMode = RsidDetector.detectRsidMode(pcm12k, cur.rxFreqHz)
            if (rsidMode != null && rsidMode != cur.activeMode) {
                _state.update {
                    it.copy(
                        activeMode = rsidMode,
                        lastRsidDetected = rsidMode.displayName,
                        rxTranscript = (it.rxTranscript + "\n[RxID -> ${rsidMode.displayName}] ").takeLast(3000)
                    )
                }
            }
        }

        val active = _state.value
        val decoded: String = when {
            active.activeMode == HfClassicMode.CW -> {
                CwModemAndKeyer.decodeCwAudio12k(pcm12k, wpm = active.cwWpm, toneHz = active.rxFreqHz)
            }
            active.activeMode.name.startsWith("RTTY") -> {
                val (txt, xy) = RttyModem.demodulate12k(
                    pcm12k,
                    markFreqHz = active.rxFreqHz,
                    baudRate = active.activeMode.baudRate,
                    reversePolarity = active.rttyRev,
                    uosEnabled = active.rttyUos
                )
                _state.update { it.copy(xySamples = xy.takeLast(64)) }
                txt
            }
            active.activeMode == HfClassicMode.MFSK16 ->
                ExtraHfClassicModems.demodulateMfsk16(pcm12k, baseFreqHz = active.rxFreqHz)
            active.activeMode == HfClassicMode.OLIVIA_8_250 ->
                ExtraHfClassicModems.demodulateOlivia8_250(pcm12k, baseFreqHz = active.rxFreqHz)
            active.activeMode == HfClassicMode.MT63_1000 ->
                ExtraHfClassicModems.demodulateMt63_1k(pcm12k, baseFreqHz = active.rxFreqHz)
            else -> {
                BpskModem.demodulate12k(pcm12k, centerFreqHz = active.rxFreqHz, baudRate = active.activeMode.baudRate)
            }
        }

        val clean = decoded.filter { it in ' '..'~' }.trim()
        if (clean.length >= 2) {
            _state.update { it.copy(rxTranscript = (it.rxTranscript + clean + " ").takeLast(3000)) }
        }
    }

    /** Builds real 12 kHz TX PCM for the active mode (plus optional RSID preamble if enabled). */
    fun buildTxPcm12k(message: String): FloatArray {
        val cur = _state.value
        val payload = when {
            cur.activeMode == HfClassicMode.CW ->
                CwModemAndKeyer.synthesizeCwAudio12k(message, wpm = cur.cwWpm, toneHz = cur.rxFreqHz)
            cur.activeMode.name.startsWith("RTTY") ->
                RttyModem.modulate12k(message, markFreqHz = cur.rxFreqHz, baudRate = cur.activeMode.baudRate, reversePolarity = cur.rttyRev)
            cur.activeMode == HfClassicMode.MFSK16 ->
                ExtraHfClassicModems.modulateMfsk16(message, baseFreqHz = cur.rxFreqHz)
            cur.activeMode == HfClassicMode.OLIVIA_8_250 ->
                ExtraHfClassicModems.modulateOlivia8_250(message, baseFreqHz = cur.rxFreqHz)
            cur.activeMode == HfClassicMode.MT63_1000 ->
                ExtraHfClassicModems.modulateMt63_1k(message, baseFreqHz = cur.rxFreqHz)
            cur.activeMode == HfClassicMode.FELD_HELL ->
                ExtraHfClassicModems.modulateFeldHell(message, toneHz = cur.rxFreqHz)
            else ->
                BpskModem.modulate12k(message, centerFreqHz = cur.rxFreqHz, baudRate = cur.activeMode.baudRate)
        }
        val imd = HfMacroEngine.estimateImdOverdrivePercent(payload)
        _state.update {
            it.copy(
                lastTxImdPercent = imd,
                rxTranscript = (it.rxTranscript + "\nTX [${cur.activeMode.displayName}]: $message\n").takeLast(3000)
            )
        }
        return payload
    }
}

package org.ea2oy.omnishack.modes.voicekeyer

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.ea2oy.omnishack.core.cat.RigController
import java.io.File

enum class DvkBank(val label: String) {
    RUN("RUN"),
    S_AND_P("S&P"),
    POTA_SOTA("POTA/SOTA"),
    CUSTOM("Personalizado")
}

enum class DvkBackendMode(val label: String) {
    AUTO("Automático (CI-V o Audio)"),
    ICOM_CIV_NATIVE("Icom CI-V T1–T8 (0x28)"),
    AUDIO_OBOE_WAV("Audio Oboe WAV (Universal)")
}

data class DvkMemorySlot(
    val bank: DvkBank,
    val index1To8: Int,
    val label: String,
    val wavFilePath: String? = null,
    val durationMs: Long = 0L,
    val colorHex: Long = 0xFF1D4ED8
) {
    val hasRecording: Boolean get() = !wavFilePath.isNullOrBlank() && File(wavFilePath).exists()
}

data class VoiceKeyerState(
    val activeBank: DvkBank = DvkBank.RUN,
    val backendMode: DvkBackendMode = DvkBackendMode.AUTO,
    val slots: List<DvkMemorySlot> = defaultSlots(),
    val playingSlotIndex: Int? = null,
    val recordingSlotIndex: Int? = null,
    val autoCqEnabled: Boolean = false,
    val autoCqIntervalSec: Int = 5,
    val autoCqCountdownMs: Long = 0L,
    val pttLeadMs: Long = 45L,
    val pttTailMs: Long = 35L,
    val dspOptions: VoiceDspOptions = VoiceDspOptions(),
    val statusMessage: String = "Listo (DVK Híbrido CI-V / Oboe WAV)"
) {
    val activeBankSlots: List<DvkMemorySlot> get() = slots.filter { it.bank == activeBank }

    companion object {
        fun defaultSlots(): List<DvkMemorySlot> = buildList {
            // RUN bank
            add(DvkMemorySlot(DvkBank.RUN, 1, "F1: CQ Contest", colorHex = 0xFF15803D))
            add(DvkMemorySlot(DvkBank.RUN, 2, "F2: 59 + Intercambio", colorHex = 0xFF1D4ED8))
            add(DvkMemorySlot(DvkBank.RUN, 3, "F3: Gracias / QRZ", colorHex = 0xFF0E7490))
            add(DvkMemorySlot(DvkBank.RUN, 4, "F4: Mi Indicativo", colorHex = 0xFF7E22CE))
            add(DvkMemorySlot(DvkBank.RUN, 5, "F5: ¿Indicativo?", colorHex = 0xFFB45309))
            add(DvkMemorySlot(DvkBank.RUN, 6, "F6: Repita / Again", colorHex = 0xFF475569))
            add(DvkMemorySlot(DvkBank.RUN, 7, "F7: 73 y Suerte", colorHex = 0xFF0F766E))
            add(DvkMemorySlot(DvkBank.RUN, 8, "F8: QSY / Libre", colorHex = 0xFF334155))
            // S&P bank
            add(DvkMemorySlot(DvkBank.S_AND_P, 1, "M1: Mi Indicativo ×1", colorHex = 0xFF1D4ED8))
            add(DvkMemorySlot(DvkBank.S_AND_P, 2, "M2: Mi Indicativo ×2", colorHex = 0xFF1E40AF))
            add(DvkMemorySlot(DvkBank.S_AND_P, 3, "M3: 59 Gracias", colorHex = 0xFF15803D))
            add(DvkMemorySlot(DvkBank.S_AND_P, 4, "M4: 59 + Provincia/Grid", colorHex = 0xFF0E7490))
            add(DvkMemorySlot(DvkBank.S_AND_P, 5, "M5: QSL? Repito", colorHex = 0xFFB45309))
            add(DvkMemorySlot(DvkBank.S_AND_P, 6, "M6: 73 Muchas Gracias", colorHex = 0xFF0F766E))
            add(DvkMemorySlot(DvkBank.S_AND_P, 7, "M7: QRZ?", colorHex = 0xFF475569))
            add(DvkMemorySlot(DvkBank.S_AND_P, 8, "M8: Libre", colorHex = 0xFF334155))
            // POTA/SOTA bank
            add(DvkMemorySlot(DvkBank.POTA_SOTA, 1, "P1: CQ POTA / Portable", colorHex = 0xFF15803D))
            add(DvkMemorySlot(DvkBank.POTA_SOTA, 2, "P2: CQ SOTA Cumbre", colorHex = 0xFF047857))
            add(DvkMemorySlot(DvkBank.POTA_SOTA, 3, "P3: CQ LLOTA / DME", colorHex = 0xFF0E7490))
            add(DvkMemorySlot(DvkBank.POTA_SOTA, 4, "P4: 59 Parque / Ref", colorHex = 0xFF1D4ED8))
            add(DvkMemorySlot(DvkBank.POTA_SOTA, 5, "P5: Park-to-Park!", colorHex = 0xFFD97706))
            add(DvkMemorySlot(DvkBank.POTA_SOTA, 6, "P6: QRZ Portable?", colorHex = 0xFF7E22CE))
            add(DvkMemorySlot(DvkBank.POTA_SOTA, 7, "P7: QRT / 73", colorHex = 0xFF475569))
            add(DvkMemorySlot(DvkBank.POTA_SOTA, 8, "P8: Libre", colorHex = 0xFF334155))
            // CUSTOM bank
            for (i in 1..8) {
                add(DvkMemorySlot(DvkBank.CUSTOM, i, "T$i: Memoria $i", colorHex = 0xFF334155))
            }
        }
    }
}

/**
 * Abstract playback sink decoupling VoiceKeyerController from Android Oboe in JVM unit tests.
 */
fun interface DvkAudioPlaybackSink {
    suspend fun playPcm48k(samples: FloatArray, onCheckCancelled: () -> Boolean)
}

/**
 * Hybrid Voice Keyer (DVK) Controller (HARDWARE-AND-AUDIO-SPEC §3):
 * - Supports Icom CI-V native voice memories (0x28 0x00 0x01..0x08) AND universal 48 kHz Oboe WAV playback
 * - Auto-CQ loop with live countdown progress
 * - Instant <15 ms abort (Volume-Down panic, UI STOP, or typing a callsign in the logbook)
 * - On-the-fly recording + Auto-Trim + 300-2700 Hz bandpass + -1 dBFS limiter.
 */
class VoiceKeyerController(
    private val scope: CoroutineScope,
    private val rigController: RigController,
    private val clipsDir: File,
    private val audioPlaybackSink: DvkAudioPlaybackSink,
    private val supportsCivNativeProvider: () -> Boolean = { false }
) {
    private val _state = MutableStateFlow(VoiceKeyerState())
    val state: StateFlow<VoiceKeyerState> = _state.asStateFlow()

    private var activePlayJob: Job? = null
    @Volatile
    private var abortRequested = false
    private val recordingLock = Any()
    private val recordedChunks = ArrayList<FloatArray>()
    private var recordedSampleCount = 0

    fun selectBank(bank: DvkBank) {
        _state.update { it.copy(activeBank = bank) }
    }

    fun startLiveMicRecording(slotIndex1To8: Int) {
        abortImmediately("Iniciando grabación micrófono")
        synchronized(recordingLock) {
            recordedChunks.clear()
            recordedSampleCount = 0
        }
        _state.update {
            it.copy(
                recordingSlotIndex = slotIndex1To8,
                statusMessage = "● GRABANDO MIC 48 kHz -> ${it.activeBank.label} #$slotIndex1To8 (toca otra vez para guardar)"
            )
        }
    }

    /** Called continuously from Oboe 48 kHz RX loop while recordingSlotIndex != null (max 15s). */
    fun appendLiveMicSamples48k(samples: FloatArray, count: Int) {
        if (_state.value.recordingSlotIndex == null || count <= 0) return
        val maxSamples = VoiceKeyerAudioProcessor.SAMPLE_RATE_HZ * 15
        synchronized(recordingLock) {
            if (recordedSampleCount >= maxSamples) return
            val take = minOf(count, maxSamples - recordedSampleCount)
            recordedChunks.add(samples.copyOf(take))
            recordedSampleCount += take
        }
    }

    fun stopLiveMicRecordingAndSave(): File? {
        val slotIdx = _state.value.recordingSlotIndex ?: return null
        val bank = _state.value.activeBank
        val merged: FloatArray
        synchronized(recordingLock) {
            merged = FloatArray(recordedSampleCount)
            var pos = 0
            for (c in recordedChunks) {
                System.arraycopy(c, 0, merged, pos, c.size)
                pos += c.size
            }
            recordedChunks.clear()
            recordedSampleCount = 0
        }
        if (merged.size < VoiceKeyerAudioProcessor.SAMPLE_RATE_HZ / 10) {
            _state.update {
                it.copy(
                    recordingSlotIndex = null,
                    statusMessage = "Grabación demasiado corta (comprueba permiso Micrófono/Audio RX)"
                )
            }
            return null
        }
        return saveProcessedRecording(bank, slotIdx, merged)
    }

    fun setBackendMode(mode: DvkBackendMode) {
        _state.update { it.copy(backendMode = mode) }
    }

    fun setAutoCq(enabled: Boolean, intervalSec: Int = _state.value.autoCqIntervalSec) {
        val clamped = intervalSec.coerceIn(1, 15)
        _state.update { it.copy(autoCqEnabled = enabled, autoCqIntervalSec = clamped) }
        if (!enabled) {
            _state.update { it.copy(autoCqCountdownMs = 0L) }
        }
    }

    fun updateDspOptions(transform: (VoiceDspOptions) -> VoiceDspOptions) {
        _state.update { it.copy(dspOptions = transform(it.dspOptions)) }
    }

    /**
     * Saves raw recorded 48 kHz mono samples into the chosen slot after applying Voice DSP chain.
     */
    fun saveProcessedRecording(bank: DvkBank, slotIndex1To8: Int, rawPcm48k: FloatArray): File {
        val processed = VoiceKeyerAudioProcessor.processRecording(rawPcm48k, VoiceKeyerAudioProcessor.SAMPLE_RATE_HZ, _state.value.dspOptions)
        val outFile = File(clipsDir, "dvk_${bank.name.lowercase()}_slot$slotIndex1To8.wav")
        VoiceKeyerAudioProcessor.writeWavMono16(outFile, processed)
        val durationMs = (processed.size * 1000L) / VoiceKeyerAudioProcessor.SAMPLE_RATE_HZ

        _state.update { cur ->
            cur.copy(
                recordingSlotIndex = null,
                slots = cur.slots.map { slot ->
                    if (slot.bank == bank && slot.index1To8 == slotIndex1To8) {
                        slot.copy(wavFilePath = outFile.absolutePath, durationMs = durationMs)
                    } else slot
                },
                statusMessage = "Grabado ${bank.label} #$slotIndex1To8 (${durationMs} ms · DSP aplicado)"
            )
        }
        return outFile
    }

    fun triggerSlot(slotIndex1To8: Int) {
        val prevJob = activePlayJob
        abortRequested = true
        prevJob?.cancel()

        activePlayJob = scope.launch {
            prevJob?.cancelAndJoin()
            abortRequested = false
            do {
                val cur = _state.value
                val slot = cur.activeBankSlots.firstOrNull { it.index1To8 == slotIndex1To8 } ?: break
                val useCiv = when (cur.backendMode) {
                    DvkBackendMode.ICOM_CIV_NATIVE -> true
                    DvkBackendMode.AUDIO_OBOE_WAV -> false
                    DvkBackendMode.AUTO -> supportsCivNativeProvider() && !slot.hasRecording
                }

                _state.update {
                    it.copy(
                        playingSlotIndex = slotIndex1To8,
                        autoCqCountdownMs = 0L,
                        statusMessage = if (useCiv) "TX CI-V Memoria T$slotIndex1To8..." else "TX Audio WAV ${slot.label}..."
                    )
                }

                if (useCiv) {
                    val ok = rigController.triggerNativeVoiceMemory(slotIndex1To8)
                    if (!ok) {
                        _state.update { it.copy(statusMessage = "Error CI-V 0x28 T$slotIndex1To8 (¿emisora conectada?)") }
                        break
                    }
                    // Wait nominal duration or until aborted
                    val waitMs = slot.durationMs.coerceAtLeast(2_500L)
                    var elapsed = 0L
                    while (isActive && !abortRequested && elapsed < waitMs) {
                        delay(50L)
                        elapsed += 50L
                    }
                } else {
                    val wavPath = slot.wavFilePath
                    if (wavPath.isNullOrBlank() || !File(wavPath).exists()) {
                        _state.update { it.copy(statusMessage = "Ranura ${slot.label} vacía — mantén pulsado Grabar primero") }
                        break
                    }
                    val (_, samples) = VoiceKeyerAudioProcessor.readWavMono16(File(wavPath))
                    try {
                        rigController.setPtt(true)
                        delay(cur.pttLeadMs)
                        if (!abortRequested && isActive) {
                            audioPlaybackSink.playPcm48k(samples) { abortRequested || !isActive }
                        }
                    } finally {
                        withContext(NonCancellable) {
                            delay(cur.pttTailMs)
                            rigController.setPtt(false)
                        }
                    }
                }

                _state.update { it.copy(playingSlotIndex = null) }

                // If Auto-CQ is armed on Slot 1, wait listen countdown then repeat!
                val afterState = _state.value
                if (!abortRequested && afterState.autoCqEnabled && slotIndex1To8 == 1) {
                    var remaining = afterState.autoCqIntervalSec * 1000L
                    while (isActive && !abortRequested && _state.value.autoCqEnabled && remaining > 0L) {
                        _state.update { it.copy(autoCqCountdownMs = remaining, statusMessage = "Auto-CQ escucha (${remaining / 1000}s)...") }
                        delay(100L)
                        remaining -= 100L
                    }
                } else {
                    break
                }
            } while (isActive && !abortRequested && _state.value.autoCqEnabled)

            _state.update {
                it.copy(
                    playingSlotIndex = null,
                    autoCqCountdownMs = 0L,
                    statusMessage = if (abortRequested) "DVK detenido" else "Listo"
                )
            }
        }
    }

    /**
     * Instant <15 ms abort safe to call from STOP button, Volume-Down key, or typing a callsign.
     */
    fun abortImmediately(reason: String = "Aborto DVK inmediato") {
        abortRequested = true
        activePlayJob?.cancel()
        activePlayJob = null
        scope.launch { rigController.abortTxEmergency(reason) }
        _state.update {
            it.copy(
                playingSlotIndex = null,
                autoCqEnabled = false,
                autoCqCountdownMs = 0L,
                statusMessage = reason
            )
        }
    }
}

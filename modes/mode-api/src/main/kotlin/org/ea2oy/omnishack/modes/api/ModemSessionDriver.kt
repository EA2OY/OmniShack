package org.ea2oy.omnishack.modes.api

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.ea2oy.omnishack.core.model.AudioChannelSelection
import org.ea2oy.omnishack.core.model.ModeCategory
import org.ea2oy.omnishack.core.model.ModeId
import org.ea2oy.omnishack.core.model.QsoRecord
import org.ea2oy.omnishack.core.model.RigModulation

/**
 * Declarative audio topology required by each operating mode (Carbon Review §2.2).
 */
sealed interface AudioPipelineSpec {
    /** Standard baseband modem reading from radio RX and writing to radio TX. */
    data class BasebandModem(
        val modemSampleRateHz: Int,
        val preferredChannel: AudioChannelSelection = AudioChannelSelection.LEFT
    ) : AudioPipelineSpec

    /** Four-endpoint digital voice codec (FreeDV / RADE: radio RX/TX + operator mic/speaker). */
    data class DualEndpointVoiceCodec(
        val radioSampleRateHz: Int,
        val operatorVoiceSampleRateHz: Int
    ) : AudioPipelineSpec

    /** Voice Keyer (DVK): either CAT CI-V 0x28 native trigger or on-demand WAV playback. */
    data object OnDemandPlaybackOrCat : AudioPipelineSpec
}

enum class WaterfallMarkerStyle {
    RX_BRACKET,
    TX_BRACKET,
    RTTY_MARK_SPACE,
    WIDE_BANDPASS,
    SIGNAL_BROWSER_SLOT
}

@Immutable
data class WaterfallMarker(
    val id: String,
    val centerFreqHz: Float,
    val bandwidthHz: Float,
    val style: WaterfallMarkerStyle,
    val label: String? = null
)

sealed interface ModeCommand {
    data class SetRxFrequency(val audioFreqHz: Float) : ModeCommand
    data class SetTxFrequency(val audioFreqHz: Float) : ModeCommand
    data class ToggleTxEnabled(val enabled: Boolean) : ModeCommand
    data object AbortTxImmediately : ModeCommand
    data class SelectCallsign(val callsign: String, val audioFreqHz: Float, val grid: String? = null) : ModeCommand
    data class QueueCallsign(val callsign: String, val audioFreqHz: Float) : ModeCommand
    data class SendFreeText(val text: String) : ModeCommand
    data class StartCq(val modifier: String? = null) : ModeCommand
    data class UpdateStation(val callsign: String, val grid: String) : ModeCommand
    data class SetHoldTxFreq(val hold: Boolean) : ModeCommand
    data class SetQsoLock(val locked: Boolean) : ModeCommand
    data class SetDeepDecode(val deep: Boolean) : ModeCommand
}

/**
 * Headless mode driver contract running inside RadioForegroundService (zero Compose UI dependency).
 */
interface ModemSessionDriver<TState> {
    val modeId: ModeId
    val category: ModeCategory
    val nativeLibName: String?
    val audioSpec: AudioPipelineSpec
    val recommendedRigMode: RigModulation
    val state: StateFlow<TState>
    val waterfallMarkers: StateFlow<List<WaterfallMarker>>

    fun start()
    fun stop()
    fun onRxAudioSamples(samples: FloatArray, sampleRateHz: Int, monotonicTimestampNs: Long)
    fun pollTxAudioSamples(outBuffer: FloatArray, sampleRateHz: Int): Int
    fun onCommand(command: ModeCommand)
}

/**
 * Unified QSO draft & auto-commit event bus shared by all modes into :core-logbook.
 */
sealed interface QsoDraftEvent {
    data class PopulateDraft(
        val call: String,
        val rstSent: String? = null,
        val rstRcvd: String? = null,
        val grid: String? = null,
        val exchange: String? = null
    ) : QsoDraftEvent

    data class AutoCommitQso(val record: QsoRecord) : QsoDraftEvent
    data class AttachMediaUri(val qsoUuid: String, val filePath: String) : QsoDraftEvent
}

class QsoDraftBus {
    private val _events = MutableSharedFlow<QsoDraftEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<QsoDraftEvent> = _events.asSharedFlow()

    fun emit(event: QsoDraftEvent) {
        _events.tryEmit(event)
    }
}

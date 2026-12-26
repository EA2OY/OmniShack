package org.ea2oy.omnishack.core.cat

import org.ea2oy.omnishack.core.model.RigAgcMode
import org.ea2oy.omnishack.core.model.RigModulation
import org.ea2oy.omnishack.core.model.RigProfile

/**
 * Abstract serial/stream transport decoupling CAT drivers from physical Android USB/BT/TCP
 * so virtual rig simulators can test every byte deterministically.
 */
interface CatTransport {
    val isOpen: Boolean
    val description: String

    fun open(baudRate: Int, dataBits: Int = 8, stopBits: Int = 1, parity: Int = 0)
    fun close()
    fun write(data: ByteArray, timeoutMs: Int = 300)
    fun read(maxBytes: Int = 256, timeoutMs: Int = 300): ByteArray
    fun setDtr(enabled: Boolean)
    fun setRts(enabled: Boolean)
    fun flushInput()
}

data class RigMeters(
    val sMeterRaw: Int = 0,
    val rfPowerRaw: Int = 0,
    val swrRaw: Int = 0,
    val alcRaw: Int = 0,
    val compRaw: Int = 0,
    val vdVolts: Float = 13.8f,
    val idAmps: Float = 0.0f
)

data class SavedRigSnapshot(
    val frequencyHz: Long,
    val modulation: RigModulation
)

/**
 * Full Front-Panel Transceiver Remote Commands (Icom CI-V + Yaesu Modern/Classic ASCII + Kenwood).
 */
sealed interface RigControlCommand {
    data class SetRfPower(val percent0To100: Int) : RigControlCommand
    data class SetAfGain(val percent0To100: Int) : RigControlCommand
    data class SetRfGain(val percent0To100: Int) : RigControlCommand
    data class SetMicGain(val percent0To100: Int) : RigControlCommand
    data class SetPreamp(val level0To2: Int) : RigControlCommand
    data class SetAttenuator(val enabled: Boolean) : RigControlCommand
    data class SetIpPlus(val enabled: Boolean) : RigControlCommand
    data class SetAgc(val mode: RigAgcMode) : RigControlCommand
    data class SetNoiseBlanker(val enabled: Boolean) : RigControlCommand
    data class SetNoiseReduction(val enabled: Boolean, val level0To15: Int = 4) : RigControlCommand
    data class SetAutoNotch(val enabled: Boolean) : RigControlCommand
    data class SetCompressor(val enabled: Boolean) : RigControlCommand
    data class SetVox(val enabled: Boolean) : RigControlCommand
    data class SetSplit(val enabled: Boolean) : RigControlCommand
    data object SwapVfoAb : RigControlCommand
    data object StartAtuTune : RigControlCommand
    data class SetFilter(val filterIndex1To3: Int) : RigControlCommand
    data class SetScopeOutput(val enabled: Boolean) : RigControlCommand
    data class SetScopeMode(val centerMode: Boolean) : RigControlCommand
    data class SetScopeSpanKhz(val spanKhz: Int) : RigControlCommand
}

/**
 * Protocol-level CAT driver interface implemented by native Icom CI-V, Yaesu FT-817,
 * Yaesu/Kenwood ASCII, and JSON declarative engines.
 */
interface RigProtocolDriver {
    val profile: RigProfile

    fun initialize(transport: CatTransport) {}
    fun readFrequencyHz(transport: CatTransport): Long?
    fun writeFrequencyHz(transport: CatTransport, freqHz: Long): Boolean
    fun readModulation(transport: CatTransport): RigModulation?
    fun writeModulation(transport: CatTransport, modulation: RigModulation): Boolean
    fun setPtt(transport: CatTransport, transmit: Boolean): Boolean
    fun readMeters(transport: CatTransport): RigMeters? = null
    fun triggerNativeVoiceMemory(transport: CatTransport, slotIndex1To8: Int): Boolean = false
    fun stopNativeVoiceMemory(transport: CatTransport): Boolean = false
    fun sendNativeCwText(transport: CatTransport, text: String): Boolean = false
    fun applyControlCommand(transport: CatTransport, command: RigControlCommand): Boolean = false
}

package org.ea2oy.omnishack.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class AudioChannelSelection {
    LEFT,
    RIGHT,
    MONO_SUM
}

@Serializable
enum class AudioTopology {
    RADIO_INTEGRATED_USB,
    USB_HUB_SEPARATE_SOUNDCARD,
    WIRED_JACK_SPLITTER_TRRS,
    INTERNAL_MIC_SPEAKER
}

data class AudioDeviceDescriptor(
    val id: Int,
    val productName: String,
    val typeCode: Int,
    val isInput: Boolean,
    val isUsb: Boolean,
    val isWiredHeadset: Boolean,
    val isBuiltIn: Boolean
)

@Serializable
data class AudioRoutingConfig(
    val inputDeviceId: Int = 0, // 0 = system default
    val outputDeviceId: Int = 0,
    val sampleRateHz: Int = 48_000,
    val rxChannel: AudioChannelSelection = AudioChannelSelection.LEFT,
    val txChannel: AudioChannelSelection = AudioChannelSelection.LEFT,
    val rxPreGainDb: Float = 0f,
    val txGainDb: Float = -6f,
    val topology: AudioTopology = AudioTopology.INTERNAL_MIC_SPEAKER
)

data class AudioLevelTelemetry(
    val rxRmsDbfs: Float = -90f,
    val rxPeakDbfs: Float = -90f,
    val rxClipping: Boolean = false,
    val txRmsDbfs: Float = -90f,
    val activeInputPreset: String = "UNPROCESSED",
    val rxStreamActive: Boolean = false,
    val txStreamActive: Boolean = false,
    val rxXRunCount: Int = 0,
    val txXRunCount: Int = 0,
    val otherAppPlaybackWarning: Boolean = false
)

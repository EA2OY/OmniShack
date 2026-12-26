package org.ea2oy.omnishack.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.ea2oy.omnishack.core.model.AudioChannelSelection
import org.ea2oy.omnishack.core.model.AudioDeviceDescriptor
import org.ea2oy.omnishack.core.model.AudioLevelTelemetry
import org.ea2oy.omnishack.core.model.AudioRoutingConfig

internal class NativeOboeBridge {
    companion object {
        init {
            System.loadLibrary("omnishack_audio")
        }
    }

    external fun nativeCreate(): Long
    external fun nativeDestroy(handle: Long)
    external fun nativeStartRx(handle: Long, deviceId: Int, sampleRateHz: Int, rxChannelMode: Int, preGainDb: Float): Boolean
    external fun nativeStartTx(handle: Long, deviceId: Int, sampleRateHz: Int, txChannelMode: Int, txGainDb: Float): Boolean
    external fun nativeStopRx(handle: Long)
    external fun nativeStopTx(handle: Long)
    external fun nativeClearTx(handle: Long)
    external fun nativeSetTune(handle: Long, enabled: Boolean, freqHz: Float)
    external fun nativeSetGains(handle: Long, rxPreGainDb: Float, txGainDb: Float)
    external fun nativeSetChannels(handle: Long, rxChannelMode: Int, txChannelMode: Int)
    external fun nativeReadRx(handle: Long, outArray: FloatArray, maxCount: Int): Int
    external fun nativeWriteTx(handle: Long, inArray: FloatArray, count: Int): Int
    external fun nativeGetTxBufferedFrames(handle: Long): Int
    external fun nativeGetMetrics(handle: Long): FloatArray
    external fun nativeGetLastRxTimestampNs(handle: Long): Long
    external fun nativeGetActivePreset(handle: Long): String
}

/**
 * Universal Android audio manager supporting:
 * 1) Radio integrated USB Audio (IC-7300, IC-7100, mcHF)
 * 2) USB-C Hubs with independent USB soundcard + CAT
 * 3) 3.5 mm / USB-C wired TRRS jack splitters
 * 4) Built-in microphone & speaker (acoustic coupling / SWL)
 *
 * Enforces AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE during TX so WhatsApp/system notifications
 * never leak onto HF carriers (Carbon Review §1.1.1).
 */
class OmniAudioEngine(context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val bridge = NativeOboeBridge()
    @Volatile
    private var nativeHandle: Long = bridge.nativeCreate()
    private var txFocusRequest: AudioFocusRequest? = null

    private val _inputDevices = MutableStateFlow<List<AudioDeviceDescriptor>>(emptyList())
    val inputDevices: StateFlow<List<AudioDeviceDescriptor>> = _inputDevices.asStateFlow()

    private val _outputDevices = MutableStateFlow<List<AudioDeviceDescriptor>>(emptyList())
    val outputDevices: StateFlow<List<AudioDeviceDescriptor>> = _outputDevices.asStateFlow()

    private val _telemetry = MutableStateFlow(AudioLevelTelemetry())
    val telemetry: StateFlow<AudioLevelTelemetry> = _telemetry.asStateFlow()

    private var activeConfig = AudioRoutingConfig()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
            // Safety: if active TX output device disappeared (USB Hub unplugged/RFI), stop TX immediately
            val txId = activeConfig.outputDeviceId
            if (txId > 0 && removedDevices?.any { it.id == txId } == true) {
                stopTx()
            }
        }
    }

    init {
        refreshDevices()
        audioManager.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
    }

    fun refreshDevices() {
        val inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS).map { it.toDescriptor(isInput = true) }
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.toDescriptor(isInput = false) }
        _inputDevices.value = inputs
        _outputDevices.value = outputs
    }

    fun startRx(config: AudioRoutingConfig = activeConfig): Boolean {
        activeConfig = config
        val ok = bridge.nativeStartRx(
            nativeHandle,
            config.inputDeviceId,
            config.sampleRateHz,
            config.rxChannel.ordinal,
            config.rxPreGainDb
        )
        pollMetrics()
        return ok
    }

    fun startTx(config: AudioRoutingConfig = activeConfig): Boolean {
        activeConfig = config
        acquireExclusiveTxAudioFocus()
        val ok = bridge.nativeStartTx(
            nativeHandle,
            config.outputDeviceId,
            config.sampleRateHz,
            config.txChannel.ordinal,
            config.txGainDb
        )
        pollMetrics()
        return ok
    }

    fun stopRx() {
        bridge.nativeStopRx(nativeHandle)
        pollMetrics()
    }

    fun stopTx() {
        bridge.nativeClearTx(nativeHandle)
        bridge.nativeStopTx(nativeHandle)
        releaseExclusiveTxAudioFocus()
        pollMetrics()
    }

    fun setTune(enabled: Boolean, freqHz: Float = 1500f) {
        if (enabled && !_telemetry.value.txStreamActive) {
            startTx(activeConfig)
        }
        bridge.nativeSetTune(nativeHandle, enabled, freqHz)
    }

    fun updateGains(rxPreGainDb: Float, txGainDb: Float) {
        activeConfig = activeConfig.copy(rxPreGainDb = rxPreGainDb, txGainDb = txGainDb)
        val h = nativeHandle
        if (h != 0L) bridge.nativeSetGains(h, rxPreGainDb, txGainDb)
    }

    fun updateChannels(rxChannel: AudioChannelSelection, txChannel: AudioChannelSelection) {
        activeConfig = activeConfig.copy(rxChannel = rxChannel, txChannel = txChannel)
        val h = nativeHandle
        if (h != 0L) bridge.nativeSetChannels(h, rxChannel.ordinal, txChannel.ordinal)
    }

    fun readRxSamples(out: FloatArray, maxCount: Int = out.size): Int {
        val h = nativeHandle
        return if (h != 0L) bridge.nativeReadRx(h, out, maxCount) else 0
    }

    fun writeTxSamples(samples: FloatArray, count: Int = samples.size): Int {
        val h = nativeHandle
        return if (h != 0L) bridge.nativeWriteTx(h, samples, count) else 0
    }

    fun getTxBufferedFrames(): Int {
        val h = nativeHandle
        return if (h != 0L) bridge.nativeGetTxBufferedFrames(h) else 0
    }

    fun lastRxTimestampNs(): Long {
        val h = nativeHandle
        return if (h != 0L) bridge.nativeGetLastRxTimestampNs(h) else 0L
    }

    fun pollMetrics(): AudioLevelTelemetry {
        val m = bridge.nativeGetMetrics(nativeHandle)
        val flags = m[6].toInt()
        val otherAppsPlaying = try {
            audioManager.activePlaybackConfigurations.size > (if ((flags and 2) != 0) 1 else 0)
        } catch (_: Exception) {
            false
        }
        val t = AudioLevelTelemetry(
            rxRmsDbfs = m[0],
            rxPeakDbfs = m[1],
            rxClipping = m[2] > 0.5f,
            txRmsDbfs = m[3],
            rxXRunCount = m[4].toInt(),
            txXRunCount = m[5].toInt(),
            rxStreamActive = (flags and 1) != 0,
            txStreamActive = (flags and 2) != 0,
            activeInputPreset = bridge.nativeGetActivePreset(nativeHandle),
            otherAppPlaybackWarning = otherAppsPlaying
        )
        _telemetry.value = t
        return t
    }

    fun release() {
        try {
            audioManager.unregisterAudioDeviceCallback(deviceCallback)
        } catch (_: Exception) {
        }
        stopTx()
        stopRx()
        if (nativeHandle != 0L) {
            bridge.nativeDestroy(nativeHandle)
            nativeHandle = 0L
        }
    }

    private fun acquireExclusiveTxAudioFocus() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(attrs)
            .setWillPauseWhenDucked(false)
            .build()
        txFocusRequest = req
        audioManager.requestAudioFocus(req)
    }

    private fun releaseExclusiveTxAudioFocus() {
        txFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        txFocusRequest = null
    }

    private fun AudioDeviceInfo.toDescriptor(isInput: Boolean): AudioDeviceDescriptor {
        val isUsb = type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        val isWired = type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            type == AudioDeviceInfo.TYPE_AUX_LINE
        val isBuiltIn = type == AudioDeviceInfo.TYPE_BUILTIN_MIC ||
            type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER ||
            type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
        val suffix = when {
            isUsb -> " [USB]"
            isWired -> " [Jack/TRRS]"
            isBuiltIn -> " [Interno]"
            else -> ""
        }
        return AudioDeviceDescriptor(
            id = id,
            productName = "${productName?.toString().orEmpty().ifBlank { "Audio #$id" }}$suffix",
            typeCode = type,
            isInput = isInput,
            isUsb = isUsb,
            isWiredHeadset = isWired,
            isBuiltIn = isBuiltIn
        )
    }
}

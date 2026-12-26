package org.ea2oy.omnishack.core.cat

import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.ea2oy.omnishack.core.model.Band
import org.ea2oy.omnishack.core.model.BuiltInRigProfiles
import org.ea2oy.omnishack.core.model.PttMethod
import org.ea2oy.omnishack.core.model.RigExtendedControlState
import org.ea2oy.omnishack.core.model.RigModulation
import org.ea2oy.omnishack.core.model.RigProfile
import org.ea2oy.omnishack.core.model.RigProtocolFamily
import org.ea2oy.omnishack.core.model.RigTelemetry

/**
 * Prioritized CAT Rig Controller with:
 * - Software TOT (Time-Out Timer) watchdog forcing PTT OFF on overrun
 * - Automatic Save/Restore of frequency & modulation on connect/disconnect (flrig pattern)
 * - Band & sideband guardrail warnings (e.g. LSB warning for digital modes)
 * - Immediate emergency abortTx() safe to invoke from physical Volume-Down panic key.
 */
class RigController(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val busMutex = Mutex()
    private val highPriorityPending = AtomicBoolean(false)
    private var transport: CatTransport? = null
    private var driver: RigProtocolDriver? = null
    private var activeProfile: RigProfile = BuiltInRigProfiles.SIMULATOR_VOX
    private var savedSnapshot: SavedRigSnapshot? = null
    private var pollJob: Job? = null
    private var totJob: Job? = null

    private val _telemetry = MutableStateFlow(RigTelemetry())
    val telemetry: StateFlow<RigTelemetry> = _telemetry.asStateFlow()

    private val _controls = MutableStateFlow(RigExtendedControlState())
    val controls: StateFlow<RigExtendedControlState> = _controls.asStateFlow()

    val rfScopeProcessor = IcomSpectrumScopeProcessor(outputWidth = 1024)

    suspend fun sendControlCommand(command: RigControlCommand): Boolean = busMutex.withLock {
        val t = transport
        val d = driver
        val ok = if (t != null && d != null && t.isOpen) {
            d.applyControlCommand(t, command)
        } else {
            true // Update simulator state smoothly when offline
        }
        if (ok) {
            _controls.update { cur ->
                when (command) {
                    is RigControlCommand.SetRfPower -> cur.copy(rfPowerPercent = command.percent0To100)
                    is RigControlCommand.SetAfGain -> cur.copy(afGainPercent = command.percent0To100)
                    is RigControlCommand.SetRfGain -> cur.copy(rfGainPercent = command.percent0To100)
                    is RigControlCommand.SetMicGain -> cur.copy(micGainPercent = command.percent0To100)
                    is RigControlCommand.SetPreamp -> cur.copy(preampLevel = command.level0To2)
                    is RigControlCommand.SetAttenuator -> cur.copy(attenuatorOn = command.enabled)
                    is RigControlCommand.SetIpPlus -> cur.copy(ipPlusOn = command.enabled)
                    is RigControlCommand.SetAgc -> cur.copy(agcMode = command.mode)
                    is RigControlCommand.SetNoiseBlanker -> cur.copy(nbOn = command.enabled)
                    is RigControlCommand.SetNoiseReduction -> cur.copy(nrOn = command.enabled, nrLevel = command.level0To15)
                    is RigControlCommand.SetAutoNotch -> cur.copy(autoNotchOn = command.enabled)
                    is RigControlCommand.SetCompressor -> cur.copy(compOn = command.enabled)
                    is RigControlCommand.SetVox -> cur.copy(voxOn = command.enabled)
                    is RigControlCommand.SetSplit -> cur.copy(splitOn = command.enabled)
                    is RigControlCommand.SetFilter -> cur.copy(filterIndex1To3 = command.filterIndex1To3)
                    is RigControlCommand.SetScopeOutput -> cur.copy(scopeOutputEnabled = command.enabled)
                    is RigControlCommand.SetScopeMode -> cur.copy(scopeCenterMode = command.centerMode)
                    is RigControlCommand.SetScopeSpanKhz -> cur.copy(scopeSpanKhz = command.spanKhz)
                    is RigControlCommand.StartAtuTune -> cur.copy(atuTuning = true)
                    is RigControlCommand.SwapVfoAb -> cur
                }
            }
            if (command is RigControlCommand.SetSplit) {
                _telemetry.update { it.copy(splitEnabled = command.enabled) }
            }
        }
        ok
    }

    suspend fun connect(profile: RigProfile, catTransport: CatTransport?): Boolean = busMutex.withLock {
        disconnectInternal()
        activeProfile = profile

        if (profile.protocolFamily == RigProtocolFamily.NONE_VOX || catTransport == null) {
            _telemetry.update {
                it.copy(
                    connected = true,
                    rigName = profile.name,
                    lastError = null
                )
            }
            return@withLock true
        }

        return@withLock try {
            catTransport.open(profile.baudRate)
            val proto = createDriver(profile)
            proto.initialize(catTransport)
            transport = catTransport
            driver = proto

            val initialFreq = proto.readFrequencyHz(catTransport) ?: _telemetry.value.frequencyHz
            val initialMod = proto.readModulation(catTransport) ?: RigModulation.USB_DATA
            if (profile.saveRestoreState) {
                savedSnapshot = SavedRigSnapshot(initialFreq, initialMod)
            }

            _telemetry.update {
                it.copy(
                    connected = true,
                    rigName = profile.name,
                    frequencyHz = initialFreq,
                    modulation = initialMod,
                    isTransmitting = false,
                    lastError = null,
                    bandWarning = computeBandWarning(initialFreq, initialMod)
                )
            }
            startPolling()
            true
        } catch (e: Exception) {
            catTransport.close()
            _telemetry.update {
                it.copy(connected = false, lastError = e.message ?: "Error al conectar CAT")
            }
            false
        }
    }

    suspend fun disconnect() = busMutex.withLock {
        disconnectInternal()
    }

    private fun disconnectInternal() {
        pollJob?.cancel()
        pollJob = null
        totJob?.cancel()
        totJob = null

        val t = transport
        val d = driver
        if (t != null && d != null && t.isOpen) {
            try {
                // Always force RX before disconnect
                applyPttHardware(d, t, false)
                val snap = savedSnapshot
                if (activeProfile.saveRestoreState && snap != null) {
                    d.writeFrequencyHz(t, snap.frequencyHz)
                    d.writeModulation(t, snap.modulation)
                }
            } catch (_: Exception) {
            }
            t.close()
        }
        transport = null
        driver = null
        savedSnapshot = null
        _telemetry.update { it.copy(connected = false, isTransmitting = false) }
    }

    suspend fun setFrequencyHz(freqHz: Long): Boolean = busMutex.withLock {
        val t = transport
        val d = driver
        val ok = if (t != null && d != null && t.isOpen) {
            d.writeFrequencyHz(t, freqHz)
        } else {
            true
        }
        if (ok) {
            _telemetry.update {
                it.copy(
                    frequencyHz = freqHz,
                    bandWarning = computeBandWarning(freqHz, it.modulation)
                )
            }
        }
        ok
    }

    suspend fun setModulation(modulation: RigModulation): Boolean = busMutex.withLock {
        val t = transport
        val d = driver
        val ok = if (t != null && d != null && t.isOpen) {
            d.writeModulation(t, modulation)
        } else {
            true
        }
        if (ok) {
            _telemetry.update {
                it.copy(
                    modulation = modulation,
                    bandWarning = computeBandWarning(it.frequencyHz, modulation)
                )
            }
        }
        ok
    }

    /**
     * Priority-0 PTT switch armed with an automatic software TOT watchdog.
     */
    suspend fun setPtt(transmit: Boolean, overrideTotMs: Long? = null): Boolean {
        highPriorityPending.set(true)
        return try {
            busMutex.withLock {
                val t = transport
                val d = driver
                val ok = if (t != null && d != null && t.isOpen) {
                    applyPttHardware(d, t, transmit)
                } else {
                    true
                }

                totJob?.cancel()
                totJob = null

                if (ok) {
                    _telemetry.update { it.copy(isTransmitting = transmit) }
                    if (transmit) {
                        val timeoutMs = overrideTotMs ?: (activeProfile.totTimeoutSec * 1000L)
                        totJob = scope.launch {
                            delay(timeoutMs)
                            abortTxEmergency("TOT Watchdog expirado (${timeoutMs / 1000}s) — PTT liberado por seguridad")
                        }
                    }
                }
                ok
            }
        } finally {
            highPriorityPending.set(false)
        }
    }

    /**
     * Emergency PTT OFF (Volume-Down panic key, TOT expiry, USB detach, or UI STOP TX).
     */
    suspend fun abortTxEmergency(reason: String? = null) {
        highPriorityPending.set(true)
        try {
            busMutex.withLock {
                totJob?.cancel()
                totJob = null
                val t = transport
                val d = driver
                if (t != null && d != null && t.isOpen) {
                    try {
                        d.stopNativeVoiceMemory(t)
                        applyPttHardware(d, t, false)
                    } catch (_: Exception) {
                    }
                }
                _telemetry.update { it.copy(isTransmitting = false, lastError = reason ?: it.lastError) }
            }
        } finally {
            highPriorityPending.set(false)
        }
    }

    suspend fun triggerNativeVoiceMemory(slot1To8: Int): Boolean = busMutex.withLock {
        val t = transport ?: return@withLock false
        val d = driver ?: return@withLock false
        if (!t.isOpen) return@withLock false
        d.triggerNativeVoiceMemory(t, slot1To8)
    }

    suspend fun sendNativeCwText(text: String): Boolean = busMutex.withLock {
        val t = transport ?: return@withLock false
        val d = driver ?: return@withLock false
        if (!t.isOpen) return@withLock false
        d.sendNativeCwText(t, text)
    }

    private fun applyPttHardware(d: RigProtocolDriver, t: CatTransport, tx: Boolean): Boolean {
        return when (activeProfile.pttMethod) {
            PttMethod.CAT -> d.setPtt(t, tx)
            PttMethod.USB_RTS -> {
                t.setRts(tx)
                true
            }
            PttMethod.USB_DTR -> {
                t.setDtr(tx)
                true
            }
            PttMethod.VOX, PttMethod.MANUAL -> true
        }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            var pollTick = 0
            while (isActive) {
                delay(400L)
                if (highPriorityPending.get()) continue

                // Acquire busMutex PER individual transaction so PTT / Emergency STOP TX never starves!
                var newFreq: Long? = null
                var newMod: RigModulation? = null
                var meters: RigMeters? = null

                try {
                    busMutex.withLock {
                        val t = transport; val d = driver
                        if (t != null && d != null && t.isOpen) {
                            newFreq = d.readFrequencyHz(t)
                        }
                    }
                    if (highPriorityPending.get()) continue

                    if (pollTick % 2 == 0) {
                        busMutex.withLock {
                            val t = transport; val d = driver
                            if (t != null && d != null && t.isOpen) {
                                newMod = d.readModulation(t)
                            }
                        }
                    }
                    if (highPriorityPending.get()) continue

                    val shouldReadMeters = _telemetry.value.isTransmitting || (pollTick % 2 == 0)
                    if (shouldReadMeters) {
                        busMutex.withLock {
                            val t = transport; val d = driver
                            if (t != null && d != null && t.isOpen) {
                                meters = d.readMeters(t)
                            }
                        }
                    }

                    if (newFreq != null || newMod != null || meters != null) {
                        _telemetry.update { cur ->
                            val f = newFreq ?: cur.frequencyHz
                            val m = newMod ?: cur.modulation
                            cur.copy(
                                frequencyHz = f,
                                modulation = m,
                                sMeterRaw = meters?.sMeterRaw ?: cur.sMeterRaw,
                                swrRaw = meters?.swrRaw ?: cur.swrRaw,
                                alcRaw = meters?.alcRaw ?: cur.alcRaw,
                                compRaw = meters?.compRaw ?: cur.compRaw,
                                vdVolts = meters?.vdVolts ?: cur.vdVolts,
                                idAmps = meters?.idAmps ?: cur.idAmps,
                                rfPowerPercent = meters?.let { (it.rfPowerRaw * 100) / 255 } ?: cur.rfPowerPercent,
                                bandWarning = computeBandWarning(f, m)
                            )
                        }
                    }
                } catch (e: Exception) {
                    _telemetry.update { it.copy(lastError = "CAT polling: ${e.message}") }
                }
                pollTick++
            }
        }
    }

    private fun createDriver(profile: RigProfile): RigProtocolDriver = when (profile.protocolFamily) {
        RigProtocolFamily.ICOM_CIV -> IcomCivDriver(
            profile = profile,
            onScopeFramePayload = { payload -> rfScopeProcessor.ingestCiv0x27Payload(payload) }
        )
        RigProtocolFamily.YAESU_FT817_5BYTE -> YaesuFt817Driver(profile)
        RigProtocolFamily.YAESU_ASCII, RigProtocolFamily.KENWOOD_ASCII -> YaesuKenwoodAsciiDriver(profile)
        RigProtocolFamily.JSON_DECLARATIVE -> JsonDeclarativeRigDriver(profile)
        RigProtocolFamily.HAMLIB_RIGCTLD -> RigctldDriver(profile)
        RigProtocolFamily.NONE_VOX -> YaesuKenwoodAsciiDriver(profile)
    }

    companion object {
        fun computeBandWarning(freqHz: Long, modulation: RigModulation): String? {
            if (Band.fromFrequencyHz(freqHz) == null) {
                return "Frecuencia fuera de banda amateur ITU R1 (${freqHz / 1000} kHz)"
            }
            if (modulation == RigModulation.LSB || modulation == RigModulation.LSB_DATA) {
                return "Equipo en LSB — los modos digitales estándar (FT8/FT4/FT2/JS8) usan USB / DATA-U"
            }
            return null
        }
    }
}

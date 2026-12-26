package org.ea2oy.omnishack

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.hardware.usb.UsbManager
import android.os.PowerManager
import androidx.core.content.edit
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
import org.ea2oy.omnishack.core.audio.OmniAudioEngine
import org.ea2oy.omnishack.core.awards.CtyDatDatabase
import org.ea2oy.omnishack.core.cat.BluetoothSppCatTransport
import org.ea2oy.omnishack.core.cat.DiscoveredUsbSerialPort
import org.ea2oy.omnishack.core.cat.RigControlCommand
import org.ea2oy.omnishack.core.cat.RigController
import org.ea2oy.omnishack.core.cat.TcpCatTransport
import org.ea2oy.omnishack.core.cat.UsbSerialCatTransport
import org.ea2oy.omnishack.core.clock.AndroidGnssClockBridge
import org.ea2oy.omnishack.core.clock.VirtualPrecisionClock
import org.ea2oy.omnishack.core.dsp.OmniDspEngine
import org.ea2oy.omnishack.core.logbook.CabrilloHeader
import org.ea2oy.omnishack.core.logbook.FastQsoLineParser
import org.ea2oy.omnishack.core.logbook.LogExporters
import org.ea2oy.omnishack.core.logbook.LogbookRepository
import org.ea2oy.omnishack.core.model.AudioRoutingConfig
import org.ea2oy.omnishack.core.model.Band
import org.ea2oy.omnishack.core.model.BuiltInRigProfiles
import org.ea2oy.omnishack.core.model.ExperienceLevel
import org.ea2oy.omnishack.core.model.ModeId
import org.ea2oy.omnishack.core.model.OmniThemeMode
import org.ea2oy.omnishack.core.model.QsoRecord
import org.ea2oy.omnishack.core.model.RigModulation
import org.ea2oy.omnishack.core.model.RigProfile
import org.ea2oy.omnishack.core.model.SMeterStyle
import org.ea2oy.omnishack.core.sync.SyncCredentialsStore
import org.ea2oy.omnishack.core.sync.SyncFanOutEngine
import org.ea2oy.omnishack.core.sync.SyncServiceConfig
import org.ea2oy.omnishack.core.sync.SyncUploadResult
import org.ea2oy.omnishack.core.ui.WaterfallBitmapStore
import org.ea2oy.omnishack.features.qsl.A4LabelSheetTemplate
import org.ea2oy.omnishack.features.qsl.PlacedQslLabel
import org.ea2oy.omnishack.features.qsl.QslCardRenderer
import org.ea2oy.omnishack.features.qsl.QslCardSpec
import org.ea2oy.omnishack.features.qsl.QslLabelAndThermalEngine
import org.ea2oy.omnishack.modes.api.ModeCommand
import org.ea2oy.omnishack.modes.api.QsoDraftBus
import org.ea2oy.omnishack.modes.api.QsoDraftEvent
import org.ea2oy.omnishack.modes.ft.FtModemDriver
import org.ea2oy.omnishack.modes.ft.WsjtxUdpEmitter
import org.ea2oy.omnishack.modes.hfclassic.HfClassicLiveSession
import org.ea2oy.omnishack.modes.js8.Js8ProtocolCodec
import org.ea2oy.omnishack.modes.js8.Js8SessionController
import org.ea2oy.omnishack.modes.packetwinlink.PacketLiveController
import org.ea2oy.omnishack.modes.sstv.SstvCodec
import org.ea2oy.omnishack.modes.sstv.SstvLiveController
import org.ea2oy.omnishack.modes.sstv.SstvMode
import org.ea2oy.omnishack.modes.voicekeyer.DvkAudioPlaybackSink
import org.ea2oy.omnishack.modes.voicekeyer.DvkBank
import org.ea2oy.omnishack.modes.voicekeyer.VoiceKeyerAudioProcessor
import org.ea2oy.omnishack.modes.voicekeyer.VoiceKeyerController
import org.ea2oy.omnishack.service.RadioForegroundService
import java.io.File
import kotlin.math.sin

/**
 * Central application controller wiring all OmniShack v0.1-alpha cores cleanly:
 * Audio (Oboe) <-> DSP (PFFFT) <-> Clock (GNSS+SNTP) <-> CAT (IC-7300/7100/mcHF) <-> Mode FT <-> Room Logbook.
 */
class OmniShackController(private val appContext: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val clock = VirtualPrecisionClock()
    private val gnssBridge = AndroidGnssClockBridge(appContext, clock)
    val rigController = RigController(scope)
    val audioEngine = OmniAudioEngine(appContext)
    val dspEngine = OmniDspEngine()
    val waterfallStore = WaterfallBitmapStore(widthBins = 512, heightRows = 144)
    val qsoDraftBus = QsoDraftBus()

    val ctyDb: CtyDatDatabase? = runCatching { CtyDatDatabase.loadBundled() }.getOrNull()
    val logbookRepo = LogbookRepository.open(appContext)
    val syncEngine = SyncFanOutEngine.createDefault()
    val syncCredentialsStore = SyncCredentialsStore.open(appContext)
    private val prefs = appContext.getSharedPreferences("omnishack_prefs", Context.MODE_PRIVATE)

    private val _syncConfigs = MutableStateFlow(syncCredentialsStore.loadConfigs())
    val syncConfigs: StateFlow<List<SyncServiceConfig>> = _syncConfigs.asStateFlow()

    private val _lastSyncResults = MutableStateFlow<List<SyncUploadResult>>(emptyList())
    val lastSyncResults: StateFlow<List<SyncUploadResult>> = _lastSyncResults.asStateFlow()

    private val _syncStatusMessage = MutableStateFlow("Listo (activa al menos un servicio y pulsa Sincronizar)")
    val syncStatusMessage: StateFlow<String> = _syncStatusMessage.asStateFlow()

    val ftDriver = FtModemDriver(
        clock = clock,
        qsoDraftBus = qsoDraftBus,
        ctyDb = ctyDb,
        dialFreqProvider = { rigController.telemetry.value.frequencyHz }
    )

    val js8Controller = Js8SessionController()
    val hfClassicSession = HfClassicLiveSession()
    val sstvController = SstvLiveController()
    val packetController = PacketLiveController()

    private val _activeOperateModeId = MutableStateFlow(0)
    val activeOperateModeId: StateFlow<Int> = _activeOperateModeId.asStateFlow()

    @Volatile
    private var txAbortFlag = false
    private var activeTxPcmJob: Job? = null

    val voiceKeyer = VoiceKeyerController(
        scope = scope,
        rigController = rigController,
        clipsDir = File(appContext.filesDir, "dvk_clips"),
        audioPlaybackSink = DvkAudioPlaybackSink { samples, isCancelled ->
            audioEngine.startTx(_audioConfig.value)
            val chunk = 1920
            var pos = 0
            while (pos < samples.size && !isCancelled()) {
                val end = minOf(pos + chunk, samples.size)
                audioEngine.writeTxSamples(samples.copyOfRange(pos, end), end - pos)
                pos = end
                delay(35L)
            }
            audioEngine.stopTx()
        },
        supportsCivNativeProvider = { _selectedRigProfile.value.supportsNativeDvkCiv }
    )

    private val _stackedCallsigns = MutableStateFlow<List<String>>(emptyList())
    val stackedCallsigns: StateFlow<List<String>> = _stackedCallsigns.asStateFlow()

    private val _themeMode = MutableStateFlow(
        runCatching { OmniThemeMode.valueOf(prefs.getString("theme_mode", OmniThemeMode.ICOM_CONSOLE.name)!!) }
            .getOrDefault(OmniThemeMode.ICOM_CONSOLE)
    )
    val themeMode: StateFlow<OmniThemeMode> = _themeMode.asStateFlow()

    private val _sMeterStyle = MutableStateFlow(
        runCatching { SMeterStyle.valueOf(prefs.getString("smeter_style", _themeMode.value.defaultMeterStyle.name)!!) }
            .getOrDefault(_themeMode.value.defaultMeterStyle)
    )
    val sMeterStyle: StateFlow<SMeterStyle> = _sMeterStyle.asStateFlow()

    private val _experienceLevel = MutableStateFlow(ExperienceLevel.BASIC)
    val experienceLevel: StateFlow<ExperienceLevel> = _experienceLevel.asStateFlow()

    private val _pocketLockEnabled = MutableStateFlow(false)
    val pocketLockEnabled: StateFlow<Boolean> = _pocketLockEnabled.asStateFlow()

    private val _selectedRigProfile = MutableStateFlow(BuiltInRigProfiles.SIMULATOR_VOX)
    val selectedRigProfile: StateFlow<RigProfile> = _selectedRigProfile.asStateFlow()

    private val _audioConfig = MutableStateFlow(AudioRoutingConfig())
    val audioConfig: StateFlow<AudioRoutingConfig> = _audioConfig.asStateFlow()

    private val _usbPorts = MutableStateFlow<List<DiscoveredUsbSerialPort>>(emptyList())
    val usbPorts: StateFlow<List<DiscoveredUsbSerialPort>> = _usbPorts.asStateFlow()

    private val _pairedBtDevices = MutableStateFlow<List<BluetoothDevice>>(emptyList())
    val pairedBtDevices: StateFlow<List<BluetoothDevice>> = _pairedBtDevices.asStateFlow()

    private val _lastUndoableQso = MutableStateFlow<QsoRecord?>(null)
    val lastUndoableQso: StateFlow<QsoRecord?> = _lastUndoableQso.asStateFlow()

    private val _lastExportedAdifPreview = MutableStateFlow<String?>(null)
    val lastExportedAdifPreview: StateFlow<String?> = _lastExportedAdifPreview.asStateFlow()

    private val _showOnboarding = MutableStateFlow(!prefs.getBoolean("onboarding_completed", false))
    val showOnboarding: StateFlow<Boolean> = _showOnboarding.asStateFlow()

    private val _activeUsbPortLabel = MutableStateFlow<String?>(null)
    val activeUsbPortLabel: StateFlow<String?> = _activeUsbPortLabel.asStateFlow()

    private val _wsjtxUdpEnabled = MutableStateFlow(false)
    val wsjtxUdpEnabled: StateFlow<Boolean> = _wsjtxUdpEnabled.asStateFlow()

    private val _customBaudRateOverride = MutableStateFlow(0) // 0 = profile default; supports up to 921600 bps turbo!
    val customBaudRateOverride: StateFlow<Int> = _customBaudRateOverride.asStateFlow()

    private val _mobileAudioDspConfig = MutableStateFlow(MobileAudioDspConfig())
    val mobileAudioDspConfig: StateFlow<MobileAudioDspConfig> = _mobileAudioDspConfig.asStateFlow()

    private val mobileAudioEnhancer = MobileVoiceAudioEnhancer()

    private var dspLoopJob: Job? = null

    init {
        RadioForegroundService.onEmergencyStopTxCallback = { emergencyStopTx("Botón STOP TX / Volumen Abajo") }
        ftDriver.start()

        // Launch SNTP in parallel at t=0 (Carbon Review §1.3: never block indoors waiting for GPS)
        scope.launch { clock.syncSntp() }
        gnssBridge.start()
        refreshUsbPorts()

        // Collect QSO auto-commits into Room WAL with Undo banner + automatic rotative backup
        scope.launch {
            qsoDraftBus.events.collect { event ->
                if (event is QsoDraftEvent.AutoCommitQso) {
                    logbookRepo.saveQso(event.record)
                    _lastUndoableQso.value = event.record
                    logbookRepo.writeRotativeAdifBackup()
                }
            }
        }

        startDspAudioLoop()
    }

    fun isBatteryOptimizationIgnored(): Boolean {
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(appContext.packageName)
    }

    fun setThemeMode(mode: OmniThemeMode) {
        _themeMode.value = mode
        _sMeterStyle.value = mode.defaultMeterStyle
        prefs.edit {
            putString("theme_mode", mode.name)
            putString("smeter_style", mode.defaultMeterStyle.name)
        }
    }

    fun setSMeterStyle(style: SMeterStyle) {
        _sMeterStyle.value = style
        prefs.edit { putString("smeter_style", style.name) }
    }

    fun setExperienceLevel(level: ExperienceLevel) {
        _experienceLevel.value = level
    }

    fun setPocketLock(locked: Boolean) {
        _pocketLockEnabled.value = locked
    }

    fun onActivityVisibilityChanged(visible: Boolean) {
        // Carbon Review §2.4: pause graphic waterfall FFT when screen is off (-35..45% battery)
        dspEngine.waterfallFftPaused = !visible
    }

    fun refreshUsbPorts() {
        val usbMgr = appContext.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return
        _usbPorts.value = runCatching { UsbSerialCatTransport.discoverAllPorts(usbMgr) }.getOrDefault(emptyList())
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedBluetoothDevices() {
        val btMgr = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return
        _pairedBtDevices.value = BluetoothSppCatTransport.listPairedDevices(btMgr.adapter)
    }

    @SuppressLint("MissingPermission")
    fun connectBluetoothSppCat(device: BluetoothDevice) {
        val profile = _selectedRigProfile.value.let { current ->
            if (current.id == BuiltInRigProfiles.SIMULATOR_VOX.id) BuiltInRigProfiles.ICOM_IC_7300 else current
        }
        _selectedRigProfile.value = profile
        scope.launch(Dispatchers.IO) {
            val transport = BluetoothSppCatTransport(device)
            val ok = rigController.connect(profile, transport)
            if (ok) {
                val label = runCatching { device.name }.getOrNull() ?: device.address
                _activeUsbPortLabel.value = "BT SPP $label"
                ftDriver.setSimulatorMode(false)
            }
        }
    }

    fun setCustomBaudRateOverride(baudRate: Int) {
        _customBaudRateOverride.value = baudRate
        if (baudRate > 0) {
            _selectedRigProfile.value = _selectedRigProfile.value.copy(baudRate = baudRate)
        }
    }

    fun updateMobileAudioDsp(transform: (MobileAudioDspConfig) -> MobileAudioDspConfig) {
        _mobileAudioDspConfig.update(transform)
    }

    fun sendRigControl(command: RigControlCommand) {
        scope.launch { rigController.sendControlCommand(command) }
    }

    fun setRigModulation(modulation: RigModulation) {
        scope.launch { rigController.setModulation(modulation) }
    }

    fun toggleManualVoicePtt() {
        val nextTx = !rigController.telemetry.value.isTransmitting
        scope.launch { rigController.setPtt(nextTx) }
    }

    fun saveQuickSatelliteQso(qso: QsoRecord) {
        scope.launch {
            logbookRepo.saveQso(qso)
            _lastUndoableQso.value = qso
            logbookRepo.writeRotativeAdifBackup()
        }
    }

    fun selectRigProfile(profile: RigProfile) {
        val effective = if (_customBaudRateOverride.value > 0 && profile.baudRate > 0) {
            profile.copy(baudRate = _customBaudRateOverride.value)
        } else profile
        _selectedRigProfile.value = effective
        scope.launch {
            rigController.connect(effective, null)
            _activeUsbPortLabel.value = null
            ftDriver.setSimulatorMode(effective.id == BuiltInRigProfiles.SIMULATOR_VOX.id)
        }
    }

    fun connectUsbSerialPort(port: DiscoveredUsbSerialPort) {
        val usbMgr = appContext.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return
        val profile = _selectedRigProfile.value.let { current ->
            when {
                port.vendorId == UsbSerialCatTransport.VID_STM32 && port.productId == UsbSerialCatTransport.PID_MCHF_UHSDR ->
                    BuiltInRigProfiles.MCHF_UHSDR
                port.vendorId == UsbSerialCatTransport.VID_SILABS && port.productId == UsbSerialCatTransport.PID_CP2105_DUAL ->
                    BuiltInRigProfiles.ICOM_IC_7100
                port.vendorId == UsbSerialCatTransport.VID_SILABS && port.productId == UsbSerialCatTransport.PID_CP2102 ->
                    BuiltInRigProfiles.ICOM_IC_7300
                current.id == BuiltInRigProfiles.SIMULATOR_VOX.id -> BuiltInRigProfiles.ICOM_IC_7300
                else -> current
            }
        }
        _selectedRigProfile.value = profile
        scope.launch {
            val transport = port.createTransport(usbMgr)
            val ok = rigController.connect(profile, transport)
            if (ok) {
                _activeUsbPortLabel.value = port.displayLabel
                ftDriver.setSimulatorMode(false)
            }
        }
    }

    fun completeOnboarding(callsign: String, grid: String, simulatorMode: Boolean) {
        ftDriver.onCommand(ModeCommand.UpdateStation(callsign, grid))
        ftDriver.setSimulatorMode(simulatorMode)
        prefs.edit { putBoolean("onboarding_completed", true) }
        _showOnboarding.value = false
    }

    fun reopenOnboarding() {
        _showOnboarding.value = true
    }

    fun connectTcpRigctld(host: String, port: Int = 4532) {
        val cleanHost = host.trim().ifBlank { "127.0.0.1" }
        _selectedRigProfile.value = BuiltInRigProfiles.TCP_RIGCTLD
        scope.launch {
            val transport = TcpCatTransport(cleanHost, port)
            val ok = rigController.connect(BuiltInRigProfiles.TCP_RIGCTLD, transport)
            if (ok) {
                _activeUsbPortLabel.value = "TCP $cleanHost:$port"
                ftDriver.setSimulatorMode(false)
            }
        }
    }

    fun setWsjtxUdpBroadcast(enabled: Boolean, host: String = "255.255.255.255", port: Int = WsjtxUdpEmitter.DEFAULT_PORT) {
        _wsjtxUdpEnabled.value = enabled
        ftDriver.udpEmitter = if (enabled) {
            WsjtxUdpEmitter(clientId = "OmniShack", targetHost = host.trim().ifBlank { "255.255.255.255" }, targetPort = port)
        } else {
            null
        }
    }

    fun sendNativeCwText(text: String) {
        scope.launch { rigController.sendNativeCwText(text) }
    }

    fun tuneFrequencyDirectHz(freqHz: Long) {
        scope.launch { rigController.setFrequencyHz(freqHz) }
    }

    fun tuneDirectKhz(khz: Double) {
        if (khz > 0.0) {
            tuneFrequencyDirectHz((khz * 1_000.0).toLong())
        }
    }

    fun fixSidebandToUsbData() {
        scope.launch { rigController.setModulation(RigModulation.USB_DATA) }
    }

    fun selectBand(band: Band) {
        val dial = when (ftDriver.modeId) {
            ModeId.FT4 -> band.ft4DialHz
            ModeId.FT2 -> band.ft2DialHz
            ModeId.WSPR -> band.wsprDialHz
            else -> band.ft8DialHz
        }
        scope.launch {
            rigController.setFrequencyHz(dial)
            rigController.setModulation(RigModulation.USB_DATA)
        }
    }

    fun updateAudioConfig(config: AudioRoutingConfig) {
        _audioConfig.value = config
        audioEngine.updateGains(config.rxPreGainDb, config.txGainDb)
    }

    fun startAudioRx() {
        audioEngine.startRx(_audioConfig.value)
    }

    fun runTunePulse1s() {
        scope.launch {
            rigController.setPtt(true, overrideTotMs = 2_000L)
            audioEngine.setTune(true, 1500f)
            delay(1_000L)
            audioEngine.setTune(false)
            audioEngine.stopTx()
            rigController.setPtt(false)
        }
    }

    fun resyncClockNow() {
        scope.launch { clock.syncSntp() }
    }

    fun emergencyStopTx(reason: String = "Parada de emergencia") {
        txAbortFlag = true
        activeTxPcmJob?.cancel()
        activeTxPcmJob = null
        ftDriver.onCommand(ModeCommand.AbortTxImmediately)
        voiceKeyer.abortImmediately(reason)
        audioEngine.setTune(false)
        audioEngine.stopTx()
        scope.launch { rigController.abortTxEmergency(reason) }
    }

    fun setActiveOperateModeId(modeId: Int) {
        _activeOperateModeId.value = modeId
    }

    /**
     * Universal Real-Time Oboe TX + CAT PTT Transmitter for ALL 12 kHz digital modems
     * (JS8, PSK31/63/125, RTTY, CW, SSTV, APRS Bell 202, FT):
     * Linearly upsamples 12 kHz -> 48 kHz, engages CAT PTT with lead/tail guard, streams via Oboe TX,
     * and guarantees instant abort on Volume-Down / ESC / STOP TX!
     */
    fun transmitPcm12kOverOboe(pcm12k: FloatArray, reason: String = "TX Digital") {
        if (pcm12k.isEmpty()) return
        activeTxPcmJob?.cancel()
        txAbortFlag = false
        val pcm48k = upsample12kTo48k(pcm12k)
        activeTxPcmJob = scope.launch {
            val prof = _selectedRigProfile.value
            try {
                rigController.setPtt(true)
                delay(prof.txLeadMs.toLong().coerceAtLeast(15L))
                audioEngine.startTx(_audioConfig.value)
                val chunk = 1920 // 40 ms @ 48 kHz
                var pos = 0
                while (isActive && !txAbortFlag && pos < pcm48k.size) {
                    val end = minOf(pos + chunk, pcm48k.size)
                    audioEngine.writeTxSamples(pcm48k.copyOfRange(pos, end), end - pos)
                    pos = end
                    delay(38L)
                }
            } finally {
                audioEngine.stopTx()
                delay(prof.rxDelayMs.toLong().coerceAtLeast(15L))
                rigController.setPtt(false)
            }
        }
    }

    private fun upsample12kTo48k(src12k: FloatArray): FloatArray {
        val out = FloatArray(src12k.size * 4)
        for (i in src12k.indices) {
            val a = src12k[i]
            val b = if (i + 1 < src12k.size) src12k[i + 1] else a
            val base = i * 4
            out[base] = a
            out[base + 1] = a + 0.25f * (b - a)
            out[base + 2] = a + 0.50f * (b - a)
            out[base + 3] = a + 0.75f * (b - a)
        }
        return out
    }

    fun transmitJs8FramesOverOboe(frames: List<String>) {
        if (frames.isEmpty()) return
        val speed = js8Controller.state.value.speed
        val freq = js8Controller.state.value.rxFreqHz
        val pcm = Js8ProtocolCodec.synthesizePcm12k(frames.first(), speed = speed, baseFreqHz = freq)
        transmitPcm12kOverOboe(pcm, "JS8 ${speed.name}")
    }

    fun transmitSstvTestBars(mode: SstvMode) {
        val vis = SstvCodec.encodeVisHeader12k(mode)
        val bars = IntArray(320) { x -> ((x / 46) * 42).coerceIn(0, 255) }
        val line = SstvCodec.encodeLuminanceLine12k(bars, lineDurationMs = 100.0)
        val total = FloatArray(vis.size + line.size * 24)
        System.arraycopy(vis, 0, total, 0, vis.size)
        for (r in 0 until 24) {
            System.arraycopy(line, 0, total, vis.size + r * line.size, line.size)
        }
        sstvController.setStatus("Transmitiendo Carta de Ajuste ${mode.displayName} vía Oboe TX...")
        transmitPcm12kOverOboe(total, "SSTV ${mode.displayName}")
    }

    fun toggleLiveMicRecordDvkSlot(slot1To8: Int) {
        if (voiceKeyer.state.value.recordingSlotIndex == slot1To8) {
            voiceKeyer.stopLiveMicRecordingAndSave()
        } else {
            if (!audioEngine.telemetry.value.rxStreamActive) {
                startAudioRx()
            }
            voiceKeyer.startLiveMicRecording(slot1To8)
        }
    }

    fun synthesizeDemoDvkClip(slot1To8: Int) {
        val fs = VoiceKeyerAudioProcessor.SAMPLE_RATE_HZ
        val len = fs
        val buf = FloatArray(len) { i ->
            val env = sin(Math.PI * i / len)
            (0.45 * env * (sin(2.0 * Math.PI * 820.0 * i / fs) + 0.5 * sin(2.0 * Math.PI * 1450.0 * i / fs))).toFloat()
        }
        voiceKeyer.saveProcessedRecording(voiceKeyer.state.value.activeBank, slot1To8, buf)
    }

    /**
     * WinURECon / FLE single-line fast QSO entry with Callsign Stacking.
     * Returns next stacked callsign (if any) to prefill the entry box immediately.
     */
    fun logFastQsoLine(rawLine: String, mode: String = "SSB"): String {
        val parsed = FastQsoLineParser.parseLine(rawLine, defaultMode = mode) ?: return ""
        val rig = rigController.telemetry.value
        val ft = ftDriver.state.value
        val band = rig.currentBand?.label ?: "20m"
        val qso = FastQsoLineParser.buildQsoRecord(
            parsed = parsed,
            myCallsign = ft.myCallsign,
            myGrid = ft.myGrid,
            freqHz = rig.frequencyHz,
            band = band,
            mode = mode,
            utcMillis = clock.currentUtcMillis()
        )
        scope.launch {
            logbookRepo.saveQso(qso)
            _lastUndoableQso.value = qso
            logbookRepo.writeRotativeAdifBackup()
        }
        val combinedStack = parsed.stackedCallsigns + _stackedCallsigns.value
        val nextCall = combinedStack.firstOrNull().orEmpty()
        _stackedCallsigns.value = combinedStack.drop(1)
        return nextCall
    }

    fun exportSingleQslPdfFile(spec: QslCardSpec, qsos: List<QsoRecord>): File {
        val out = File(appContext.filesDir, "qsl_exports/qsl_${System.currentTimeMillis()}.pdf")
        return QslCardRenderer.renderSingleCardPdf(spec, qsos, out)
    }

    fun exportA4QslImpositionPdfFile(spec: QslCardSpec, qsos: List<QsoRecord>): File {
        val out = File(appContext.filesDir, "qsl_exports/qsl_a4_2x2_${System.currentTimeMillis()}.pdf")
        val batches = qsos.groupBy { it.call.uppercase() }.values.toList().ifEmpty { listOf(emptyList()) }
        return QslCardRenderer.renderA4Imposition2x2Pdf(spec, batches, out)
    }

    fun exportA4LabelsPdfFile(placed: List<PlacedQslLabel>, template: A4LabelSheetTemplate): File {
        val out = File(appContext.filesDir, "qsl_exports/labels_${template.id}_${System.currentTimeMillis()}.pdf")
        return QslLabelAndThermalEngine.renderLabelsA4Pdf(placed, template, ftDriver.state.value.myCallsign, out)
    }

    fun exportLogFormatToFileAndPreview(format: String, onFileReady: (File, String) -> Unit = { _, _ -> }) {
        scope.launch {
            val all = logbookRepo.getAllQsosSnapshot()
            val ft = ftDriver.state.value
            val (ext, mime, content) = when (format) {
                "CABRILLO" -> Triple("cbr", "text/plain", LogExporters.exportCabrillo3(CabrilloHeader("EA-KING-SSB", ft.myCallsign, gridLocator = ft.myGrid), all))
                "EDI" -> Triple("edi", "text/plain", LogExporters.exportEdiReg1TestPerBand("URE V-UHF", ft.myCallsign, ft.myGrid.padEnd(6, 'A'), all).values.firstOrNull() ?: "(Sin QSOs)")
                "SOTA" -> Triple("csv", "text/csv", LogExporters.exportSotaCsvV2(ft.myCallsign, "EA2/BI-001", all))
                "QDURE" -> Triple("txt", "text/plain", LogExporters.exportQdureSummary(ft.myCallsign, all))
                "KML" -> Triple("kml", "application/vnd.google-earth.kml+xml", LogExporters.exportKmlMap("OmniShack Log", ft.myGrid, all))
                else -> Triple("adi", "text/plain", logbookRepo.exportAllToAdif())
            }
            _lastExportedAdifPreview.value = content
            val dir = File(appContext.filesDir, "log_exports").apply { mkdirs() }
            val outFile = File(dir, "omnishack_${format.lowercase()}_${System.currentTimeMillis()}.$ext")
            outFile.writeText(content)
            onFileReady(outFile, mime)
        }
    }

    fun exportLogFormatPreview(format: String) {
        exportLogFormatToFileAndPreview(format)
    }

    fun saveSyncConfigs(configs: List<SyncServiceConfig>) {
        syncCredentialsStore.saveConfigs(configs)
        _syncConfigs.value = configs
        _syncStatusMessage.value = "Cuentas guardadas cifradas con Android Keystore (${configs.count { it.enabled }} activas)"
    }

    fun syncRecentQsosNow() {
        val enabled = _syncConfigs.value.filter { it.enabled }
        if (enabled.isEmpty()) {
            _syncStatusMessage.value = "Activa al menos un servicio (QRZ / eQSL / ClubLog / Wavelog / HRDLog)"
            return
        }
        _syncStatusMessage.value = "Sincronizando con ${enabled.joinToString { it.service.displayName }}..."
        scope.launch(Dispatchers.IO) {
            val recent = logbookRepo.getAllQsosSnapshot().take(10)
            if (recent.isEmpty()) {
                _syncStatusMessage.value = "No hay QSOs en el Logbook todavía para subir."
                return@launch
            }
            val results = mutableListOf<SyncUploadResult>()
            for (qso in recent) {
                results.addAll(syncEngine.uploadQsoToAllEnabled(qso, enabled))
            }
            _lastSyncResults.value = results
            val okCount = results.count { it.success }
            _syncStatusMessage.value = "Sincronización completada: $okCount / ${results.size} envíos OK."
        }
    }

    fun undoLastQso() {
        val q = _lastUndoableQso.value ?: return
        _lastUndoableQso.value = null
        scope.launch { logbookRepo.deleteQso(q.uuid) }
    }

    fun dismissUndoBanner() {
        _lastUndoableQso.value = null
    }

    fun exportAdifPreview() {
        scope.launch {
            _lastExportedAdifPreview.value = logbookRepo.exportAllToAdif()
        }
    }

    private fun startDspAudioLoop() {
        dspLoopJob?.cancel()
        dspLoopJob = scope.launch {
            val rx48k = FloatArray(1920) // 40 ms @ 48 kHz
            val rx12k = FloatArray(480)  // 40 ms @ 12 kHz
            val wfBins = FloatArray(waterfallStore.widthBins)
            var simPhase = 0.0

            while (isActive) {
                val readCount = if (audioEngine.telemetry.value.rxStreamActive) {
                    audioEngine.readRxSamples(rx48k, rx48k.size)
                } else {
                    0
                }

                if (readCount > 0) {
                    // 1) Feed live 48 kHz microphone capture into Voice Keyer DVK when recording
                    if (voiceKeyer.state.value.recordingSlotIndex != null) {
                        voiceKeyer.appendLiveMicSamples48k(rx48k, readCount)
                    }
                    // 1b) Apply Mobile RX Voice Audio Enhancer in Rig Remote Console mode (ID 9)
                    if (_activeOperateModeId.value == 9) {
                        mobileAudioEnhancer.processRxBlock(rx48k, readCount, _mobileAudioDspConfig.value)
                    }
                    // 2) Decimate 48 kHz -> 12 kHz and route live PCM to active digital mode!
                    val count12k = dspEngine.decimate48kTo12k(rx48k, readCount, rx12k)
                    if (count12k > 0) {
                        val slice12k = rx12k.copyOf(count12k)
                        when (_activeOperateModeId.value) {
                            0 -> ftDriver.onRxAudioSamples(slice12k, 12_000, audioEngine.lastRxTimestampNs())
                            5 -> hfClassicSession.feedRxPcm12k(slice12k)
                            6 -> sstvController.feedRxPcm12k(slice12k)
                            7 -> packetController.feedRxPcm12k(slice12k)
                            else -> ftDriver.onRxAudioSamples(slice12k, 12_000, audioEngine.lastRxTimestampNs())
                        }
                        if (dspEngine.computeWaterfallRow(rx12k, count12k, 12_000f, 3_200f, wfBins)) {
                            waterfallStore.pushRow(wfBins, _themeMode.value)
                        }
                    }
                    audioEngine.pollMetrics()
                } else if (ftDriver.state.value.simulatorMode) {
                    // Synthesize smooth simulated 12 kHz noise + 3 realistic FT8 tones for live waterfall
                    for (i in rx12k.indices) {
                        val t = simPhase / 12_000.0
                        val noise = ((Math.random() - 0.5) * 0.08)
                        val tone1 = 0.16 * sin(2.0 * Math.PI * 920.0 * t)
                        val tone2 = 0.11 * sin(2.0 * Math.PI * 1680.0 * t)
                        val tone3 = 0.18 * sin(2.0 * Math.PI * 2050.0 * t)
                        rx12k[i] = (noise + tone1 + tone2 + tone3).toFloat()
                        simPhase += 1.0
                    }
                    ftDriver.onRxAudioSamples(rx12k, 12_000, System.nanoTime())
                    if (dspEngine.computeWaterfallRow(rx12k, rx12k.size, 12_000f, 3_200f, wfBins)) {
                        waterfallStore.pushRow(wfBins, _themeMode.value)
                    }
                    delay(40L)
                } else {
                    delay(50L)
                }
            }
        }
    }

    fun release() {
        dspLoopJob?.cancel()
        activeTxPcmJob?.cancel()
        packetController.release()
        gnssBridge.stop()
        ftDriver.stop()
        audioEngine.release()
        dspEngine.release()
        scope.launch { rigController.disconnect() }
    }
}

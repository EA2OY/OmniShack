package org.ea2oy.omnishack

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import org.ea2oy.omnishack.core.cat.DiscoveredUsbSerialPort
import org.ea2oy.omnishack.core.model.AudioChannelSelection
import org.ea2oy.omnishack.core.model.Band
import org.ea2oy.omnishack.core.model.BuiltInRigProfiles
import org.ea2oy.omnishack.core.model.OmniThemeMode
import org.ea2oy.omnishack.core.ui.HealthTrafficLightsBar
import org.ea2oy.omnishack.core.ui.OmniShackTheme
import org.ea2oy.omnishack.core.ui.OmniWaterfallView
import org.ea2oy.omnishack.core.ui.StationMetersBar
import org.ea2oy.omnishack.features.help.OfflineHelpAndDoctorScreen
import org.ea2oy.omnishack.features.help.OnboardingDoor
import org.ea2oy.omnishack.features.help.OnboardingWizardScreen
import org.ea2oy.omnishack.features.portable.PortableAndPropagationScreen
import org.ea2oy.omnishack.features.qsl.QslManagerScreen
import org.ea2oy.omnishack.features.satellites.SatelliteTrackerScreen
import org.ea2oy.omnishack.modes.api.ModeCommand
import org.ea2oy.omnishack.modes.freedv.FreeDvAndNanoVnaScreen
import org.ea2oy.omnishack.modes.ft.FtModeRenderer
import org.ea2oy.omnishack.modes.hfclassic.HfClassicScreen
import org.ea2oy.omnishack.modes.js8.Js8ChatScreen
import org.ea2oy.omnishack.modes.packetwinlink.PacketWinlinkScreen
import org.ea2oy.omnishack.modes.sstv.SstvScreen
import org.ea2oy.omnishack.modes.voicekeyer.VoiceKeyerScreen
import org.ea2oy.omnishack.service.RadioForegroundService

class MainActivity : ComponentActivity() {

    private lateinit var controller: OmniShackController
    private var pendingUsbPort: DiscoveredUsbSerialPort? = null

    private val usbPermissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_USB_PERMISSION) return
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
            val port = pendingUsbPort
            pendingUsbPort = null
            if (granted && port != null) {
                controller.connectUsbSerialPort(port)
            }
        }
    }

    private val usbAttachDetachReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> controller.refreshUsbPorts()
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    controller.emergencyStopTx("Cable USB desconectado — PTT OFF automático")
                    controller.refreshUsbPorts()
                }
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            // Upgrade ForegroundService to include MICROPHONE type now that RECORD_AUDIO is granted
            RadioForegroundService.start(this)
            controller.startAudioRx()
        }
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        controller = OmniShackController(applicationContext)
        RadioForegroundService.start(this)
        registerUsbReceivers()
        requestInitialPermissions()

        setContent {
            val windowSize = calculateWindowSizeClass(this)
            val themeMode by controller.themeMode.collectAsState()
            val showOnboarding by controller.showOnboarding.collectAsState()
            val ftState by controller.ftDriver.state.collectAsState()

            OmniShackTheme(themeMode = themeMode) {
                if (showOnboarding) {
                    OnboardingWizardScreen(
                        initialCallsign = ftState.myCallsign,
                        initialGrid = ftState.myGrid,
                        batteryOptimizationOk = controller.isBatteryOptimizationIgnored(),
                        onComplete = { door, call, grid ->
                            controller.completeOnboarding(
                                callsign = call,
                                grid = grid,
                                simulatorMode = (door == OnboardingDoor.SIMULATOR_SANDBOX)
                            )
                        }
                    )
                } else {
                    OmniShackRootScreen(
                        controller = controller,
                        widthSizeClass = windowSize.widthSizeClass,
                        onConnectUsbPort = { port -> requestUsbPermissionAndConnect(port) },
                        onOpenGeoUri = { uri ->
                            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri))) }
                        }
                    )
                }
            }
        }
    }

    private fun registerUsbReceivers() {
        val permFilter = IntentFilter(ACTION_USB_PERMISSION)
        val attachFilter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(this, usbPermissionReceiver, permFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(this, usbAttachDetachReceiver, attachFilter, ContextCompat.RECEIVER_EXPORTED)
    }

    private fun requestUsbPermissionAndConnect(port: DiscoveredUsbSerialPort) {
        val usbMgr = getSystemService(Context.USB_SERVICE) as? UsbManager ?: return
        if (usbMgr.hasPermission(port.device)) {
            controller.connectUsbSerialPort(port)
            return
        }
        pendingUsbPort = port
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pi = PendingIntent.getBroadcast(this, 0, Intent(ACTION_USB_PERMISSION).setPackage(packageName), flags)
        usbMgr.requestPermission(port.device, pi)
    }

    override fun onStart() {
        super.onStart()
        controller.onActivityVisibilityChanged(true)
    }

    override fun onStop() {
        controller.onActivityVisibilityChanged(false)
        super.onStop()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(usbPermissionReceiver) }
        runCatching { unregisterReceiver(usbAttachDetachReceiver) }
        if (isFinishing) {
            controller.release()
            RadioForegroundService.stop(this)
        }
        super.onDestroy()
    }

    /**
     * Physical Volume-Down Panic PTT OFF button (Carbon Review §3.2.2 & ADR-011):
     * Lifesaver when HF RFI freezes the capacitive touchscreen during portable operation.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            controller.emergencyStopTx("Tecla física Volumen Abajo — PTT OFF inmediato")
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
            controller.emergencyStopTx("Tecla ESC — PTT OFF inmediato")
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun requestInitialPermissions() {
        val needed = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    companion object {
        private const val ACTION_USB_PERMISSION = "org.ea2oy.omnishack.USB_PERMISSION"
    }
}

@Composable
private fun OmniShackRootScreen(
    controller: OmniShackController,
    widthSizeClass: WindowWidthSizeClass,
    onConnectUsbPort: (DiscoveredUsbSerialPort) -> Unit,
    onOpenGeoUri: (String) -> Unit
) {
    var activeNavTab by remember { mutableIntStateOf(0) } // 0=Operar, 1=Logbook, 2=Radio/Audio, 3=Ayuda/Doctor
    var activeOperateSubTab by remember { mutableIntStateOf(0) } // 0=FT, 1=DVK, 2=Satélites, 3=JS8, 4=Portable/Prop
    val snackbarHostState = remember { SnackbarHostState() }

    val clockStatus by controller.clock.status.collectAsState()
    val audioTelemetry by controller.audioEngine.telemetry.collectAsState()
    val rigTelemetry by controller.rigController.telemetry.collectAsState()
    val ftState by controller.ftDriver.state.collectAsState()
    val dvkState by controller.voiceKeyer.state.collectAsState()
    val js8State by controller.js8Controller.state.collectAsState()
    val wfMarkers by controller.ftDriver.waterfallMarkers.collectAsState()
    val pocketLocked by controller.pocketLockEnabled.collectAsState()
    val undoableQso by controller.lastUndoableQso.collectAsState()

    val ftRenderer = remember(controller) {
        FtModeRenderer(
            onSwitchSubMode = { controller.ftDriver.setActiveSubMode(it) },
            onUpdateFilters = { controller.ftDriver.updateFilters(it) },
            onPickFreeTxSlot = { controller.ftDriver.pickFreeTxFrequency() },
            onArmWaitAndPounce = { call, hz -> controller.ftDriver.armWaitAndPounce(call, hz) },
            onSimulateCycleNow = { controller.ftDriver.injectSimulatedCycle() },
            onTriggerSotamatSpot = { controller.ftDriver.queueSotamatOffGridSpot(1) }
        )
    }

    // Undo Toast for newly logged QSOs (UX-MICROFEATURES-AND-HELP-SPEC §3.C)
    LaunchedEffect(undoableQso) {
        val q = undoableQso ?: return@LaunchedEffect
        val res = snackbarHostState.showSnackbar(
            message = "QSO guardado: ${q.call} (${q.band} ${q.submode ?: q.mode})",
            actionLabel = "DESHACER",
            duration = SnackbarDuration.Short
        )
        if (res == SnackbarResult.ActionPerformed) {
            controller.undoLastQso()
        } else {
            controller.dismissUndoBanner()
        }
    }

    val useTabletRail = widthSizeClass == WindowWidthSizeClass.Expanded

    Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Adaptive NavigationRail for large tablets (e.g. Honor MagicPad 4 3000x1920 landscape)
            if (useTabletRail) {
                NavigationRail {
                    NavigationRailItem(
                        selected = activeNavTab == 0,
                        onClick = { activeNavTab = 0 },
                        icon = { Text("TRX", fontWeight = FontWeight.Bold) },
                        label = { Text("Operar", fontSize = 11.sp) }
                    )
                    NavigationRailItem(
                        selected = activeNavTab == 1,
                        onClick = { activeNavTab = 1 },
                        icon = { Text("LOG", fontWeight = FontWeight.Bold) },
                        label = { Text("Log/QSL", fontSize = 11.sp) }
                    )
                    NavigationRailItem(
                        selected = activeNavTab == 2,
                        onClick = { activeNavTab = 2 },
                        icon = { Text("RIG", fontWeight = FontWeight.Bold) },
                        label = { Text("Radio", fontSize = 11.sp) }
                    )
                    NavigationRailItem(
                        selected = activeNavTab == 3,
                        onClick = { activeNavTab = 3 },
                        icon = { Text("?", fontWeight = FontWeight.Bold) },
                        label = { Text("Ayuda", fontSize = 11.sp) }
                    )
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Column {
                        HealthTrafficLightsBar(
                            clockStatus = clockStatus,
                            audioTelemetry = audioTelemetry,
                            rigTelemetry = rigTelemetry,
                            maxAllowedClockMs = ftState.activeMode.maxClockErrorMs,
                            batteryOptimizationOk = controller.isBatteryOptimizationIgnored(),
                            onOpenDoctor = { activeNavTab = 3 },
                            onStopTxEmergency = { controller.emergencyStopTx() }
                        )
                        StationMetersBar(rigTelemetry = rigTelemetry, audioTelemetry = audioTelemetry)
                    }
                },
                bottomBar = {
                    if (!useTabletRail) {
                        NavigationBar {
                            NavigationBarItem(
                                selected = activeNavTab == 0,
                                onClick = { activeNavTab = 0 },
                                icon = { Text("TRX", fontWeight = FontWeight.Bold) },
                                label = { Text("Operar", fontSize = 11.sp) }
                            )
                            NavigationBarItem(
                                selected = activeNavTab == 1,
                                onClick = { activeNavTab = 1 },
                                icon = { Text("LOG", fontWeight = FontWeight.Bold) },
                                label = { Text("Logbook", fontSize = 11.sp) }
                            )
                            NavigationBarItem(
                                selected = activeNavTab == 2,
                                onClick = { activeNavTab = 2 },
                                icon = { Text("RIG", fontWeight = FontWeight.Bold) },
                                label = { Text("Radio/Audio", fontSize = 11.sp) }
                            )
                            NavigationBarItem(
                                selected = activeNavTab == 3,
                                onClick = { activeNavTab = 3 },
                                icon = { Text("?", fontWeight = FontWeight.Bold) },
                                label = { Text("Ayuda", fontSize = 11.sp) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (activeNavTab) {
                    0 -> {
                        // Mode switcher (FT Suite vs Voice Keyer DVK) + Band quick selector
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = activeOperateSubTab == 0,
                                onClick = { activeOperateSubTab = 0 },
                                label = { Text("FT8/FT4/FT2/WSPR", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                            FilterChip(
                                selected = activeOperateSubTab == 1,
                                onClick = { activeOperateSubTab = 1 },
                                label = { Text("Voice Keyer DVK", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                            FilterChip(
                                selected = activeOperateSubTab == 2,
                                onClick = { activeOperateSubTab = 2 },
                                label = { Text("Satélites / QO-100", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                            FilterChip(
                                selected = activeOperateSubTab == 3,
                                onClick = { activeOperateSubTab = 3 },
                                label = { Text("JS8 Chat", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                            FilterChip(
                                selected = activeOperateSubTab == 4,
                                onClick = { activeOperateSubTab = 4 },
                                label = { Text("Portable / Prop", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                            FilterChip(
                                selected = activeOperateSubTab == 5,
                                onClick = { activeOperateSubTab = 5 },
                                label = { Text("PSK/RTTY/CW", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                            FilterChip(
                                selected = activeOperateSubTab == 6,
                                onClick = { activeOperateSubTab = 6 },
                                label = { Text("SSTV / ISS", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                            FilterChip(
                                selected = activeOperateSubTab == 7,
                                onClick = { activeOperateSubTab = 7 },
                                label = { Text("APRS/Winlink", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                            FilterChip(
                                selected = activeOperateSubTab == 8,
                                onClick = { activeOperateSubTab = 8 },
                                label = { Text("FreeDV/VNA", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                            listOf(Band.B80M, Band.B40M, Band.B30M, Band.B20M, Band.B17M, Band.B15M, Band.B10M, Band.B6M, Band.B2M)
                                .forEach { band ->
                                    val selected = rigTelemetry.currentBand == band
                                    FilterChip(
                                        selected = selected,
                                        onClick = { controller.selectBand(band) },
                                        label = { Text(band.label, fontSize = 11.sp) }
                                    )
                                }
                            FilterChip(
                                selected = pocketLocked,
                                onClick = { controller.setPocketLock(true) },
                                label = { Text("Bolsillo", fontSize = 11.sp) }
                            )
                        }

                        if (activeOperateSubTab == 8) {
                            FreeDvAndNanoVnaScreen(
                                myCallsign = ftState.myCallsign,
                                modifier = Modifier.weight(1f)
                            )
                        } else if (activeOperateSubTab == 7) {
                            PacketWinlinkScreen(
                                myCallsign = ftState.myCallsign,
                                myGrid = ftState.myGrid,
                                onTuneFreqHz = { hz -> controller.tuneFrequencyDirectHz(hz) },
                                modifier = Modifier.weight(1f)
                            )
                        } else if (activeOperateSubTab == 6) {
                            SstvScreen(
                                myCallsign = ftState.myCallsign,
                                myGrid = ftState.myGrid,
                                onTuneSstvFreqHz = { hz -> controller.tuneFrequencyDirectHz(hz) },
                                modifier = Modifier.weight(1f)
                            )
                        } else if (activeOperateSubTab == 5) {
                            HfClassicScreen(
                                myCallsign = ftState.myCallsign,
                                myGrid = ftState.myGrid,
                                onSendNativeCwText = { txt -> controller.sendNativeCwText(txt) },
                                modifier = Modifier.weight(1f)
                            )
                        } else if (activeOperateSubTab == 4) {
                            PortableAndPropagationScreen(
                                myGrid = ftState.myGrid,
                                onOpenNavigationUri = onOpenGeoUri,
                                onTuneBeaconKhz = { khz -> controller.tuneFrequencyDirectHz((khz * 1_000.0).toLong()) },
                                modifier = Modifier.weight(1f)
                            )
                        } else if (activeOperateSubTab == 3) {
                            Js8ChatScreen(
                                state = js8State,
                                widthSizeClass = widthSizeClass,
                                onSelectSpeed = { controller.js8Controller.setSpeed(it) },
                                onSelectThread = { controller.js8Controller.selectThread(it) },
                                onSendMessage = { thread, text -> controller.js8Controller.sendChatMessage(thread, text) },
                                onSendDirected = { target, cmd -> controller.js8Controller.sendDirectedAction(target, cmd, ftState.myGrid) },
                                onSendHeartbeat = { controller.js8Controller.sendHeartbeatNow() },
                                onSimulateJs8Traffic = { controller.js8Controller.injectSimulatedActivity() },
                                modifier = Modifier.weight(1f)
                            )
                        } else if (activeOperateSubTab == 2) {
                            SatelliteTrackerScreen(
                                myGrid = ftState.myGrid,
                                onTuneRadioFrequencyHz = { hz -> controller.tuneFrequencyDirectHz(hz) },
                                modifier = Modifier.weight(1f)
                            )
                        } else if (activeOperateSubTab == 1) {
                            VoiceKeyerScreen(
                                state = dvkState,
                                widthSizeClass = widthSizeClass,
                                onSelectBank = { controller.voiceKeyer.selectBank(it) },
                                onSelectBackend = { controller.voiceKeyer.setBackendMode(it) },
                                onTriggerSlot = { controller.voiceKeyer.triggerSlot(it) },
                                onToggleAutoCq = { en, sec -> controller.voiceKeyer.setAutoCq(en, sec) },
                                onToggleBandpass = {
                                    controller.voiceKeyer.updateDspOptions { it.copy(bandpass300To2700Hz = !it.bandpass300To2700Hz) }
                                },
                                onToggleAutoTrim = {
                                    controller.voiceKeyer.updateDspOptions { it.copy(autoTrimSilence = !it.autoTrimSilence) }
                                },
                                onQuickSynthesizeDemoClip = { slot -> controller.synthesizeDemoDvkClip(slot) },
                                onAbort = { controller.voiceKeyer.abortImmediately() },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            OmniWaterfallView(
                                store = controller.waterfallStore,
                                markers = wfMarkers,
                                height = if (widthSizeClass == WindowWidthSizeClass.Expanded) 150.dp else 118.dp,
                                onTapFreq = { hz -> ftRenderer.onWaterfallTap(hz, false, controller.ftDriver::onCommand) },
                                onLongPressFreq = { hz -> ftRenderer.onWaterfallTap(hz, true, controller.ftDriver::onCommand) }
                            )

                            ftRenderer.Content(
                                state = ftState,
                                widthSizeClass = widthSizeClass,
                                onCommand = controller.ftDriver::onCommand,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    1 -> LogbookTabScreen(controller = controller)

                    2 -> RadioAudioSettingsScreen(
                        controller = controller,
                        onConnectUsbPort = onConnectUsbPort
                    )

                    3 -> OfflineHelpAndDoctorScreen(
                        clockStatus = clockStatus,
                        audioTelemetry = audioTelemetry,
                        rigTelemetry = rigTelemetry,
                        onResyncClock = { controller.resyncClockNow() },
                        onRunTunePulse = { controller.runTunePulse1s() },
                        onStartSimulatorMode = {
                            controller.ftDriver.setSimulatorMode(true)
                            activeNavTab = 0
                        }
                    )
                }
            }
        }
        }

        // Pocket Touch Lock Overlay (UX-MICROFEATURES-AND-HELP-SPEC §3.B)
        if (pocketLocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.88f))
                    .clickable { controller.setPocketLock(false) },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("MODO BOLSILLO ACTIVO", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("RX/TX protegidos · Tecla Volumen Abajo = STOP TX", color = Color(0xFFFBBF24), fontSize = 12.sp)
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(onClick = { controller.setPocketLock(false) }) {
                        Text("Desbloquear Pantalla")
                    }
                }
            }
        }
    }
}

@Composable
private fun LogbookTabScreen(controller: OmniShackController) {
    val qsos by controller.logbookRepo.observeRecentQsos().collectAsState(initial = emptyList())
    val adifPreview by controller.lastExportedAdifPreview.collectAsState()
    val stacked by controller.stackedCallsigns.collectAsState()
    val ftState by controller.ftDriver.state.collectAsState()
    var logSubTab by remember { mutableIntStateOf(0) } // 0=Libro de Guardia, 1=QSL Manager & Diseñador
    var fastLine by remember { mutableStateOf("") }
    var fastMode by remember { mutableStateOf("SSB") }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = logSubTab == 0, onClick = { logSubTab = 0 }, label = { Text("Logbook (${qsos.size})", fontSize = 11.sp) })
            FilterChip(selected = logSubTab == 1, onClick = { logSubTab = 1 }, label = { Text("QSL Manager / PDF / Bureau", fontSize = 11.sp) })
        }

        if (logSubTab == 1) {
            QslManagerScreen(
                myCallsign = ftState.myCallsign,
                myGrid = ftState.myGrid,
                qsos = qsos,
                ctyDb = controller.ctyDb,
                onExportSingleCardPdf = { spec, list -> controller.exportSingleQslPdf(spec, list) },
                onExportA4ImpositionPdf = { spec, list -> controller.exportA4QslImpositionPdf(spec, list) },
                modifier = Modifier.weight(1f)
            )
            return
        }

        Text("Entrada Rápida WinURECon / FLE (con Callsign Stacking)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = fastLine,
                onValueChange = {
                    fastLine = it.uppercase()
                    // Auto-abort DVK when operator starts typing a callsign (HARDWARE-AND-AUDIO-SPEC §3)
                    if (it.length == 1 && controller.voiceKeyer.state.value.playingSlotIndex != null) {
                        controller.voiceKeyer.abortImmediately("Aborto DVK al escribir indicativo")
                    }
                },
                label = { Text("ej: EA2OY 59 48020 · F5ABC, G4QRS 59 JN18 ES-0123", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                val next = controller.logFastQsoLine(fastLine, fastMode)
                fastLine = next
            }) {
                Text("LOG", fontWeight = FontWeight.Bold)
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("SSB", "CW", "FM", "FT8", "RTTY").forEach { m ->
                FilterChip(selected = fastMode == m, onClick = { fastMode = m }, label = { Text(m, fontSize = 10.sp) })
            }
            if (stacked.isNotEmpty()) {
                Text("En cola: ${stacked.joinToString()}", fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 8.dp))
            }
        }

        Text("Libro de Guardia (${qsos.size} QSOs · SQLite WAL)", fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ADIF", "CABRILLO", "EDI", "SOTA", "QDURE", "KML").forEach { fmt ->
                OutlinedButton(onClick = { controller.exportLogFormatPreview(fmt) }) {
                    Text(fmt, fontSize = 11.sp)
                }
            }
        }

        if (!adifPreview.isNullOrBlank()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Text(
                    text = adifPreview!!.take(500),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
            items(qsos, key = { it.uuid }) { q ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("${q.call}  (${q.band} ${q.submode ?: q.mode})", fontWeight = FontWeight.Bold)
                            Text(
                                "${q.qsoDate} ${q.timeOn}Z · ${q.freqMhzFormatted} MHz · Grid ${q.gridsquare ?: "--"}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("S:${q.rstSent} R:${q.rstRcvd}", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioAudioSettingsScreen(
    controller: OmniShackController,
    onConnectUsbPort: (DiscoveredUsbSerialPort) -> Unit
) {
    val selectedProfile by controller.selectedRigProfile.collectAsState()
    val themeMode by controller.themeMode.collectAsState()
    val audioConfig by controller.audioConfig.collectAsState()
    val inputDevices by controller.audioEngine.inputDevices.collectAsState()
    val outputDevices by controller.audioEngine.outputDevices.collectAsState()
    val usbPorts by controller.usbPorts.collectAsState()
    val activeUsbLabel by controller.activeUsbPortLabel.collectAsState()
    val wsjtxUdpEnabled by controller.wsjtxUdpEnabled.collectAsState()
    val ftState by controller.ftDriver.state.collectAsState()

    var callInput by remember(ftState.myCallsign) { mutableStateOf(ftState.myCallsign) }
    var gridInput by remember(ftState.myGrid) { mutableStateOf(ftState.myGrid) }
    var rigctldHost by remember { mutableStateOf("192.168.1.100") }
    var rigctldPort by remember { mutableStateOf("4532") }
    var udpHost by remember { mutableStateOf("255.255.255.255") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Estación (Indicativo & Locator)", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = callInput,
                    onValueChange = {
                        callInput = it.uppercase()
                        controller.ftDriver.onCommand(ModeCommand.UpdateStation(callInput, gridInput))
                    },
                    label = { Text("Mi Indicativo") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = gridInput,
                    onValueChange = {
                        gridInput = it.uppercase()
                        controller.ftDriver.onCommand(ModeCommand.UpdateStation(callInput, gridInput))
                    },
                    label = { Text("Grid (4/6)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Text("Tema Visual (5 Temas OmniShack)", fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OmniThemeMode.entries.forEach { m ->
                    FilterChip(
                        selected = themeMode == m,
                        onClick = { controller.setThemeMode(m) },
                        label = { Text(m.displayName, fontSize = 11.sp) }
                    )
                }
            }
        }

        item {
            Text("Perfil de Emisora (CAT / USB / Hub)", fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BuiltInRigProfiles.all.forEach { prof ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (selectedProfile.id == prof.id) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                        modifier = Modifier.fillMaxWidth().clickable { controller.selectRigProfile(prof) }
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Text(prof.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                "${prof.protocolFamily} · ${prof.baudRate} bps · PTT ${prof.pttMethod}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Puertos USB-Serial Detectados (${usbPorts.size})", fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { controller.refreshUsbPorts() }) { Text("Refrescar", fontSize = 11.sp) }
            }
            if (usbPorts.isEmpty()) {
                Text("Ningún puerto USB-Serial conectado ahora (conecta tu IC-7300, IC-7100, mcHF o Hub OTG).", fontSize = 11.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    usbPorts.forEach { p ->
                        val isActive = activeUsbLabel == p.displayLabel
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ),
                            modifier = Modifier.fillMaxWidth().clickable { onConnectUsbPort(p) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(p.displayLabel, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    Text(
                                        "${String.format("%04X:%04X", p.vendorId, p.productId)} · ${p.driverName} (DTR/RTS OFF)",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(if (isActive) "ACTIVO" else "Conectar", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("CAT Inalámbrico (Hamlib rigctld TCP) y WSJT-X UDP 2237", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = rigctldHost,
                    onValueChange = { rigctldHost = it },
                    label = { Text("IP rigctld") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = rigctldPort,
                    onValueChange = { rigctldPort = it.filter(Char::isDigit) },
                    label = { Text("Puerto") },
                    singleLine = true,
                    modifier = Modifier.weight(0.7f)
                )
            }
            OutlinedButton(
                onClick = { controller.connectTcpRigctld(rigctldHost, rigctldPort.toIntOrNull() ?: 4532) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Conectar a rigctld por Wi-Fi/LAN")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = udpHost,
                    onValueChange = {
                        udpHost = it
                        if (wsjtxUdpEnabled) controller.setWsjtxUdpBroadcast(true, it)
                    },
                    label = { Text("Destino UDP 2237 (GridTracker/Log4OM)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = wsjtxUdpEnabled,
                    onClick = { controller.setWsjtxUdpBroadcast(!wsjtxUdpEnabled, udpHost) },
                    label = { Text(if (wsjtxUdpEnabled) "UDP ON" else "UDP OFF", fontSize = 11.sp) }
                )
            }
        }

        item {
            Text("Audio Universal Oboe 48 kHz (Split Routing)", fontWeight = FontWeight.Bold)
            Text("Entradas detectadas: ${inputDevices.joinToString { it.productName }}", fontSize = 11.sp)
            Text("Salidas detectadas: ${outputDevices.joinToString { it.productName }}", fontSize = 11.sp)

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                AudioChannelSelection.entries.forEach { ch ->
                    FilterChip(
                        selected = audioConfig.rxChannel == ch,
                        onClick = { controller.updateAudioConfig(audioConfig.copy(rxChannel = ch)) },
                        label = { Text("RX ${ch.name}", fontSize = 11.sp) }
                    )
                }
            }

            Text("Pre-ganancia RX: ${audioConfig.rxPreGainDb.toInt()} dB", fontSize = 12.sp)
            Slider(
                value = audioConfig.rxPreGainDb,
                onValueChange = { controller.updateAudioConfig(audioConfig.copy(rxPreGainDb = it)) },
                valueRange = 0f..24f
            )
            Text("Ganancia TX (ALC ≈ 0): ${audioConfig.txGainDb.toInt()} dB", fontSize = 12.sp)
            Slider(
                value = audioConfig.txGainDb,
                onValueChange = { controller.updateAudioConfig(audioConfig.copy(txGainDb = it)) },
                valueRange = -36f..0f
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { controller.startAudioRx() }, modifier = Modifier.weight(1f)) {
                    Text("Iniciar RX Audio")
                }
                OutlinedButton(onClick = { controller.runTunePulse1s() }, modifier = Modifier.weight(1f)) {
                    Text("Pulso TUNE 1s")
                }
            }
        }
    }
}

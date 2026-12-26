package org.ea2oy.omnishack

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.SettingsInputAntenna
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import org.ea2oy.omnishack.core.cat.DiscoveredUsbSerialPort
import org.ea2oy.omnishack.core.logbook.FastQsoLineParser
import org.ea2oy.omnishack.core.model.AudioChannelSelection
import org.ea2oy.omnishack.core.model.AudioTopology
import org.ea2oy.omnishack.core.model.BuiltInRigProfiles
import org.ea2oy.omnishack.core.model.ExperienceLevel
import org.ea2oy.omnishack.core.model.OmniThemeMode
import org.ea2oy.omnishack.core.model.SMeterStyle
import org.ea2oy.omnishack.core.ui.BandMatrixBottomSheet
import org.ea2oy.omnishack.core.ui.LocalOmniRadioColors
import org.ea2oy.omnishack.core.ui.OmniHaptics
import org.ea2oy.omnishack.core.ui.OmniInstrumentTextStyles
import org.ea2oy.omnishack.core.ui.OmniModeDeckCatalog
import org.ea2oy.omnishack.core.ui.OmniModeDeckSheet
import org.ea2oy.omnishack.core.ui.OmniShackTheme
import org.ea2oy.omnishack.core.ui.OmniSpectrumWaterfallDock
import org.ea2oy.omnishack.core.ui.OmniVfoInstrumentHeader
import org.ea2oy.omnishack.core.ui.PocketLockGuardOverlay
import org.ea2oy.omnishack.features.help.OfflineHelpAndDoctorScreen
import org.ea2oy.omnishack.features.help.OnboardingDoor
import org.ea2oy.omnishack.features.help.OnboardingWizardScreen
import org.ea2oy.omnishack.features.portable.PortableAndPropagationScreen
import org.ea2oy.omnishack.features.portable.PropagationAndBeacons
import org.ea2oy.omnishack.features.qsl.QslManagerScreen
import org.ea2oy.omnishack.features.satellites.BuiltInSatelliteCatalog
import org.ea2oy.omnishack.features.satellites.OrbitalEngine
import org.ea2oy.omnishack.features.satellites.SatelliteTrackerScreen
import org.ea2oy.omnishack.modes.api.ModeCommand
import org.ea2oy.omnishack.modes.freedv.FreeDvAndNanoVnaScreen
import org.ea2oy.omnishack.modes.ft.FtModeRenderer
import org.ea2oy.omnishack.modes.hfclassic.HfClassicScreen
import org.ea2oy.omnishack.modes.js8.Js8ChatScreen
import org.ea2oy.omnishack.modes.packetwinlink.PacketWinlinkScreen
import org.ea2oy.omnishack.modes.sstv.SstvMode
import org.ea2oy.omnishack.modes.sstv.SstvScreen
import org.ea2oy.omnishack.modes.voicekeyer.VoiceKeyerScreen
import org.ea2oy.omnishack.service.RadioForegroundService
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var controller: OmniShackController
    private var pendingUsbPort: DiscoveredUsbSerialPort? = null
    private var pendingSstvTxMode: SstvMode = SstvMode.PD120

    private val sstvPhotoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        val mode = pendingSstvTxMode
        controller.sstvController.setStatus("Codificando imagen SSTV ${mode.displayName}...")
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / sample > 640 || bounds.outHeight / sample > 640) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                if (bmp != null) {
                    try {
                        val pcm = controller.sstvController.encodeBitmapToSstv12k(bmp, mode)
                        controller.transmitPcm12kOverOboe(pcm, "TX SSTV ${mode.displayName}")
                        controller.sstvController.setStatus("TX SSTV ${mode.displayName} activo (${pcm.size / 12_000} s).")
                    } finally {
                        bmp.recycle()
                    }
                }
            }.onFailure { e ->
                controller.sstvController.setStatus("Error al cargar imagen SSTV: ${e.message}")
            }
        }
    }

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
            RadioForegroundService.start(this)
            controller.startAudioRx()
        }
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        controller = (application as OmniShackApplication).controller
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
                        },
                        onPickSstvPhoto = { mode ->
                            pendingSstvTxMode = mode
                            sstvPhotoPickerLauncher.launch("image/*")
                        },
                        onShareFile = { file, mime, title ->
                            OmniExportHelper.shareFile(this, file, mime, title)
                        },
                        onPrintPdf = { file, jobName ->
                            OmniExportHelper.printPdfFile(this, file, jobName)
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            controller.refreshUsbPorts()
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(usbPermissionReceiver) }
        runCatching { unregisterReceiver(usbAttachDetachReceiver) }
        if (isFinishing) {
            controller.emergencyStopTx("Cierre de aplicación — PTT OFF")
            RadioForegroundService.stop(this)
        }
        super.onDestroy()
    }

    /**
     * Hardware keys safety + Tablet physical keyboard contest shortcuts (Honor MagicPad 4 keyboard):
     * - VOLUME_DOWN / ESCAPE = Immediate PTT OFF panic stop (ADR-011)
     * - F1..F8 = Trigger DVK Voice Keyer slots 1..8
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
        if (keyCode in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F8) {
            val slot1To8 = (keyCode - KeyEvent.KEYCODE_F1) + 1
            controller.voiceKeyer.triggerSlot(slot1To8)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun requestInitialPermissions() {
        val needed = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            needed.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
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
    onOpenGeoUri: (String) -> Unit,
    onPickSstvPhoto: (SstvMode) -> Unit,
    onShareFile: (java.io.File, String, String) -> Unit,
    onPrintPdf: (java.io.File, String) -> Unit
) {
    var activeNavTab by remember { mutableIntStateOf(0) } // 0=Operar, 1=Log/QSL, 2=Radio, 3=Doctor
    var activeOperateSubTab by remember { mutableIntStateOf(0) } // Mode Deck ID (0..8)
    LaunchedEffect(activeOperateSubTab) {
        controller.setActiveOperateModeId(activeOperateSubTab)
    }
    var showModeDeck by remember { mutableStateOf(false) }
    var showBandMatrix by remember { mutableStateOf(false) }
    var showContextualHelp by remember { mutableStateOf(false) }
    var showTabletSidecar by remember { mutableStateOf(true) }
    val snackbarHostState = remember { SnackbarHostState() }

    val clockStatus by controller.clock.status.collectAsState()
    val audioTelemetry by controller.audioEngine.telemetry.collectAsState()
    val rigTelemetry by controller.rigController.telemetry.collectAsState()
    val ftState by controller.ftDriver.state.collectAsState()
    val dvkState by controller.voiceKeyer.state.collectAsState()
    val js8State by controller.js8Controller.state.collectAsState()
    val wfMarkers by controller.ftDriver.waterfallMarkers.collectAsState()
    val pocketLocked by controller.pocketLockEnabled.collectAsState()
    val sMeterStyle by controller.sMeterStyle.collectAsState()
    val undoableQso by controller.lastUndoableQso.collectAsState()

    val radioColors = LocalOmniRadioColors.current
    val activeModeDeckItem = remember(activeOperateSubTab) { OmniModeDeckCatalog.byId(activeOperateSubTab) }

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

    val useTabletRail = widthSizeClass != WindowWidthSizeClass.Compact
    val isExpandedTablet = widthSizeClass == WindowWidthSizeClass.Expanded

    Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Adaptive Vector NavigationRail for Tablets (Honor MagicPad 4 3000×1920 3:2)
            if (useTabletRail) {
                NavigationRail(containerColor = radioColors.surfacePanel) {
                    NavigationRailItem(
                        selected = activeNavTab == 0,
                        onClick = { activeNavTab = 0 },
                        icon = { Icon(Icons.Rounded.GraphicEq, contentDescription = "Operar") },
                        label = { Text("Operar", fontSize = 11.sp) }
                    )
                    NavigationRailItem(
                        selected = activeNavTab == 1,
                        onClick = { activeNavTab = 1 },
                        icon = { Icon(Icons.Rounded.MenuBook, contentDescription = "Log y QSL") },
                        label = { Text("Log/QSL", fontSize = 11.sp) }
                    )
                    NavigationRailItem(
                        selected = activeNavTab == 2,
                        onClick = { activeNavTab = 2 },
                        icon = { Icon(Icons.Rounded.SettingsInputAntenna, contentDescription = "Radio") },
                        label = { Text("Radio", fontSize = 11.sp) }
                    )
                    NavigationRailItem(
                        selected = activeNavTab == 3,
                        onClick = { activeNavTab = 3 },
                        icon = { Icon(Icons.Rounded.HealthAndSafety, contentDescription = "Doctor") },
                        label = { Text("Doctor", fontSize = 11.sp) }
                    )
                    if (isExpandedTablet) {
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { showTabletSidecar = !showTabletSidecar }) {
                            Icon(
                                Icons.Rounded.ViewSidebar,
                                contentDescription = "Panel auxiliar",
                                tint = if (showTabletSidecar) radioColors.vfoAccentCyan else radioColors.vfoPrimaryText.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
                VerticalDivider(color = radioColors.borderHairline)
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = radioColors.bgCanvas,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    OmniVfoInstrumentHeader(
                        activeModeLabel = if (activeOperateSubTab == 0) ftState.activeMode.displayName else activeModeDeckItem.title.substringBefore(" "),
                        clockStatus = clockStatus,
                        audioTelemetry = audioTelemetry,
                        rigTelemetry = rigTelemetry,
                        txArmed = ftState.txEnabled || dvkState.autoCqEnabled,
                        maxAllowedClockMs = ftState.activeMode.maxClockErrorMs,
                        batteryOptimizationOk = controller.isBatteryOptimizationIgnored(),
                        isExpandedTablet = useTabletRail,
                        sMeterStyle = sMeterStyle,
                        onOpenBandMatrix = { showBandMatrix = true },
                        onOpenModeDeck = {
                            activeNavTab = 0
                            showModeDeck = true
                        },
                        onOpenDoctor = { activeNavTab = 3 },
                        onOpenContextualHelp = { showContextualHelp = true },
                        onTogglePocketLock = { controller.setPocketLock(true) },
                        onFixSidebandToUsbData = { controller.fixSidebandToUsbData() },
                        onStopTxEmergency = { controller.emergencyStopTx() }
                    )
                },
                bottomBar = {
                    if (!useTabletRail) {
                        NavigationBar(containerColor = radioColors.surfacePanel) {
                            NavigationBarItem(
                                selected = activeNavTab == 0,
                                onClick = { activeNavTab = 0 },
                                icon = { Icon(Icons.Rounded.GraphicEq, contentDescription = "Operar") },
                                label = { Text("Operar", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                            )
                            NavigationBarItem(
                                selected = activeNavTab == 1,
                                onClick = { activeNavTab = 1 },
                                icon = { Icon(Icons.Rounded.MenuBook, contentDescription = "Log/QSL") },
                                label = { Text("Log/QSL", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                            )
                            NavigationBarItem(
                                selected = activeNavTab == 2,
                                onClick = { activeNavTab = 2 },
                                icon = { Icon(Icons.Rounded.SettingsInputAntenna, contentDescription = "Radio") },
                                label = { Text("Radio", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                            )
                            NavigationBarItem(
                                selected = activeNavTab == 3,
                                onClick = { activeNavTab = 3 },
                                icon = { Icon(Icons.Rounded.HealthAndSafety, contentDescription = "Doctor") },
                                label = { Text("Doctor", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (activeNavTab) {
                        0 -> {
                            Row(modifier = Modifier.fillMaxSize()) {
                                Column(modifier = Modifier.weight(1.65f).fillMaxHeight()) {
                                    // Coupled Panadapter + HD Waterfall Dock shared across ALL spectral modes!
                                    if (activeModeDeckItem.supportsWaterfall) {
                                        val js8St by controller.js8Controller.state.collectAsState()
                                        val hfSt by controller.hfClassicSession.state.collectAsState()
                                        val activeMarkers = when (activeOperateSubTab) {
                                            0 -> wfMarkers
                                            3 -> listOf(
                                                org.ea2oy.omnishack.modes.api.WaterfallMarker(
                                                    "js8_rx", js8St.rxFreqHz, 50f,
                                                    org.ea2oy.omnishack.modes.api.WaterfallMarkerStyle.RX_BRACKET, "JS8"
                                                )
                                            )
                                            5 -> listOf(
                                                org.ea2oy.omnishack.modes.api.WaterfallMarker(
                                                    "hf_rx", hfSt.rxFreqHz, 170f,
                                                    org.ea2oy.omnishack.modes.api.WaterfallMarkerStyle.RX_BRACKET, hfSt.activeMode.name
                                                )
                                            )
                                            else -> emptyList()
                                        }
                                        OmniSpectrumWaterfallDock(
                                            store = controller.waterfallStore,
                                            markers = activeMarkers,
                                            dialFreqHz = rigTelemetry.frequencyHz,
                                            height = when (widthSizeClass) {
                                                WindowWidthSizeClass.Expanded -> 204.dp
                                                WindowWidthSizeClass.Medium -> 176.dp
                                                else -> 136.dp
                                            },
                                            onTapFreq = { hz ->
                                                ftRenderer.onWaterfallTap(hz, false, controller.ftDriver::onCommand)
                                                controller.js8Controller.setRxFreqHz(hz)
                                                controller.hfClassicSession.setRxFreqHz(hz)
                                            },
                                            onLongPressFreq = { hz ->
                                                ftRenderer.onWaterfallTap(hz, true, controller.ftDriver::onCommand)
                                                controller.js8Controller.setRxFreqHz(hz)
                                                controller.hfClassicSession.setRxFreqHz(hz)
                                            }
                                        )
                                    }

                                    when (activeOperateSubTab) {
                                        9 -> RigRemoteConsoleScreen(
                                            controller = controller,
                                            modifier = Modifier.weight(1f)
                                        )
                                        8 -> FreeDvAndNanoVnaScreen(
                                            myCallsign = ftState.myCallsign,
                                            modifier = Modifier.weight(1f)
                                        )
                                        7 -> PacketWinlinkScreen(
                                            packetController = controller.packetController,
                                            myCallsign = ftState.myCallsign,
                                            myGrid = ftState.myGrid,
                                            onTuneFreqHz = { hz -> controller.tuneFrequencyDirectHz(hz) },
                                            onTransmitAfskPcm12k = { pcm, label -> controller.transmitPcm12kOverOboe(pcm, label) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        6 -> SstvScreen(
                                            sstvController = controller.sstvController,
                                            myCallsign = ftState.myCallsign,
                                            myGrid = ftState.myGrid,
                                            onTuneSstvFreqHz = { hz -> controller.tuneFrequencyDirectHz(hz) },
                                            onPickPhotoAndTransmit = onPickSstvPhoto,
                                            onTransmitSstvTestBars = { mode -> controller.transmitSstvTestBars(mode) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        5 -> HfClassicScreen(
                                            session = controller.hfClassicSession,
                                            myCallsign = ftState.myCallsign,
                                            myGrid = ftState.myGrid,
                                            onSendNativeCwText = { txt -> controller.sendNativeCwText(txt) },
                                            onTransmitPcm12k = { pcm, label -> controller.transmitPcm12kOverOboe(pcm, label) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        4 -> PortableAndPropagationScreen(
                                            myGrid = ftState.myGrid,
                                            onOpenNavigationUri = onOpenGeoUri,
                                            onTuneBeaconKhz = { khz -> controller.tuneDirectKhz(khz) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        3 -> Js8ChatScreen(
                                            state = js8State,
                                            widthSizeClass = widthSizeClass,
                                            onSelectSpeed = { controller.js8Controller.setSpeed(it) },
                                            onSelectThread = { controller.js8Controller.selectThread(it) },
                                            onSendMessage = { thread, text ->
                                                val frames = controller.js8Controller.sendChatMessage(thread, text)
                                                controller.transmitJs8FramesOverOboe(frames)
                                            },
                                            onSendDirected = { target, cmd ->
                                                val frames = controller.js8Controller.sendDirectedAction(target, cmd, ftState.myGrid)
                                                controller.transmitJs8FramesOverOboe(frames)
                                            },
                                            onSendHeartbeat = {
                                                val hb = controller.js8Controller.sendHeartbeatNow()
                                                controller.transmitJs8FramesOverOboe(listOf(hb))
                                            },
                                            onSimulateJs8Traffic = { controller.js8Controller.injectSimulatedActivity() },
                                            modifier = Modifier.weight(1f)
                                        )
                                        2 -> SatelliteTrackerScreen(
                                            myCallsign = ftState.myCallsign,
                                            myGrid = ftState.myGrid,
                                            widthSizeClass = widthSizeClass,
                                            isRigTransmitting = rigTelemetry.isTransmitting,
                                            onTuneRadioFrequencyHz = { hz -> controller.tuneFrequencyDirectHz(hz) },
                                            onLogSatelliteQso = { qso -> controller.saveQuickSatelliteQso(qso) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        1 -> VoiceKeyerScreen(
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
                                            onToggleLiveMicRecordSlot = { slot -> controller.toggleLiveMicRecordDvkSlot(slot) },
                                            onAbort = { controller.voiceKeyer.abortImmediately() },
                                            modifier = Modifier.weight(1f)
                                        )
                                        else -> ftRenderer.Content(
                                            state = ftState,
                                            widthSizeClass = widthSizeClass,
                                            onCommand = controller.ftDriver::onCommand,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                // HONOR MAGICPAD 4 3:2 TRI-PANEL SIDECAR (Expanded >= 840dp only; Medium tablets keep 2 clean panes)
                                if (isExpandedTablet && showTabletSidecar) {
                                    VerticalDivider(color = radioColors.borderHairline)
                                    TabletCockpitSidecar(
                                        controller = controller,
                                        myGrid = ftState.myGrid,
                                        modifier = Modifier.weight(0.72f).fillMaxHeight()
                                    )
                                }
                            }
                        }

                        1 -> LogbookTabScreen(
                            controller = controller,
                            onShareFile = onShareFile,
                            onPrintPdf = onPrintPdf
                        )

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

        // BottomSheets (Mode Deck, Band Matrix, Contextual Help)
        if (showModeDeck) {
            OmniModeDeckSheet(
                activeModeId = activeOperateSubTab,
                onSelectMode = { activeOperateSubTab = it },
                onDismiss = { showModeDeck = false }
            )
        }

        if (showBandMatrix) {
            BandMatrixBottomSheet(
                currentBand = rigTelemetry.currentBand,
                onSelectBand = { controller.selectBand(it) },
                onDirectTuneKhz = { khz -> controller.tuneDirectKhz(khz) },
                onDismiss = { showBandMatrix = false }
            )
        }

        if (showContextualHelp) {
            ContextualModeHelpSheet(
                modeItemTitle = activeModeDeckItem.title,
                modeId = activeOperateSubTab,
                onOpenFullDoctor = {
                    showContextualHelp = false
                    activeNavTab = 3
                },
                onDismiss = { showContextualHelp = false }
            )
        }

        // True 2-second press-and-hold Pocket Lock Overlay
        if (pocketLocked) {
            val freqMhz = String.format(Locale.US, "%.3f MHz", rigTelemetry.frequencyHz / 1_000_000.0)
            PocketLockGuardOverlay(
                statusSummary = "${activeModeDeckItem.title} · $freqMhz · ${if (ftState.txEnabled) "TX ARMADO" else "Solo RX"}",
                onUnlock = { controller.setPocketLock(false) }
            )
        }
    }
}

/**
 * Honor MagicPad 4 (12.3" 3:2) Collapsible Auxiliary Sidecar Panel:
 * Lets operators run FT8/SSB/JS8 while keeping FLE Mini-Log, Satellite pass telemetry,
 * or live NCDXF/IARU Beacons visible simultaneously!
 */
@Composable
private fun TabletCockpitSidecar(
    controller: OmniShackController,
    myGrid: String,
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
    var sideTab by remember { mutableIntStateOf(0) } // 0=Mini-Log FLE, 1=Satélites, 2=Balizas
    val recentQsos by controller.logbookRepo.observeRecentQsos().collectAsState(initial = emptyList())
    var quickFle by remember { mutableStateOf("") }
    var nowUtcMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(sideTab) {
        while (sideTab != 0) {
            nowUtcMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    Surface(color = radioColors.surfacePanel, modifier = modifier) {
        Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = sideTab == 0,
                    onClick = { sideTab = 0 },
                    label = { Text("FLE", fontSize = 10.sp) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = sideTab == 1,
                    onClick = { sideTab = 1 },
                    leadingIcon = { Icon(Icons.Rounded.SatelliteAlt, null, modifier = Modifier.size(14.dp)) },
                    label = { Text("SAT", fontSize = 10.sp) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = sideTab == 2,
                    onClick = { sideTab = 2 },
                    leadingIcon = { Icon(Icons.Rounded.CellTower, null, modifier = Modifier.size(14.dp)) },
                    label = { Text("BCN", fontSize = 10.sp) },
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = radioColors.borderHairline)

            when (sideTab) {
                0 -> {
                    Text("Mini-Log FLE (${recentQsos.size})", style = OmniInstrumentTextStyles.microLabel, color = radioColors.vfoAccentCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = quickFle,
                            onValueChange = { quickFle = it.uppercase() },
                            placeholder = { Text("EA2OY 59 48020", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { quickFle = controller.logFastQsoLine(quickFle, "SSB") }) {
                            Text("OK", fontSize = 11.sp)
                        }
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                        items(recentQsos.take(12), key = { it.uuid }) { q ->
                            Surface(
                                color = radioColors.surfaceElevated,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, radioColors.borderHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(q.call, style = OmniInstrumentTextStyles.callsign.copy(fontSize = 13.sp), color = radioColors.vfoPrimaryText)
                                    Text("${q.band} ${q.submode ?: q.mode}", style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp), color = radioColors.vfoAccentCyan)
                                }
                            }
                        }
                    }
                }

                1 -> {
                    Text("Radar Rápido Satélites", style = OmniInstrumentTextStyles.microLabel, color = radioColors.vfoAccentCyan)
                    val obs = remember(myGrid) { org.ea2oy.omnishack.core.awards.MaidenheadGrid.toLatLon(myGrid) ?: org.ea2oy.omnishack.core.awards.MaidenheadGrid.toLatLon("IN92")!! }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        items(BuiltInSatelliteCatalog.all, key = { it.noradId }) { sat ->
                            val look = OrbitalEngine.computeLookAngle(sat, obs.lat, obs.lon, 0.05, nowUtcMs)
                            val above = look.elevationDeg >= 0.0
                            Surface(
                                color = radioColors.surfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (above) radioColors.rxGreen else radioColors.borderHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(8.dp)) {
                                    Text(sat.lotwSatName, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (above) radioColors.rxGreen else radioColors.vfoPrimaryText)
                                    Text(
                                        String.format(Locale.US, "Az %.0f° · El %.1f° · %.0f km", look.azimuthDeg, look.elevationDeg, look.slantRangeKm),
                                        style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp),
                                        color = radioColors.vfoPrimaryText.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    Text("Balizas NCDXF / IARU En Vivo", style = OmniInstrumentTextStyles.microLabel, color = radioColors.vfoAccentCyan)
                    val activeBeacons = remember(nowUtcMs / 1000L) { PropagationAndBeacons.activeBeaconsAtUtc(nowUtcMs) }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        activeBeacons.forEach { b ->
                            Surface(
                                onClick = { controller.tuneDirectKhz(b.freqKhz) },
                                color = radioColors.surfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, radioColors.borderHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("${b.bandLabel} · ${b.beacon.callsign}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = radioColors.vfoAccentCyan)
                                        Text(b.beacon.location, fontSize = 10.sp, color = radioColors.vfoPrimaryText.copy(alpha = 0.72f))
                                    }
                                    Text("${b.secondsRemainingInSlot}s", style = OmniInstrumentTextStyles.telemetry, color = radioColors.txArmedAmber)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContextualModeHelpSheet(
    modeItemTitle: String,
    modeId: Int,
    onOpenFullDoctor: () -> Unit,
    onDismiss: () -> Unit
) {
    val radioColors = LocalOmniRadioColors.current
    val tips = remember(modeId) {
        when (modeId) {
            0 -> listOf(
                "Toca la cascada para fijar la frecuencia RX. Mantén pulsado para fijar TX. Arrastra en horizontal para ajustar con lupa.",
                "Activa Hold TX para mantener libre tu canal de transmisión en pile-ups sin saltar sobre el corresponsal DX.",
                "Tolerancia de reloj UTC: FT8 ±1,0 s, FT4 ±0,5 s, FT2 ±0,2 s. Si el LED C está en ámbar, abre Doctor y sincroniza."
            )
            1 -> listOf(
                "En Icom IC-7300/7100, el modo Automático dispara memorias CI-V 0x28 nativas. En mcHF o sin CAT reproduce WAV Oboe a 48 kHz.",
                "En teclado físico de tablet, F1–F8 disparan los 8 bancos. ESC o Volumen Abajo cortan la transmisión en menos de 15 ms.",
                "Mantén el seguro en AIRE SEGURO durante concursos para impedir grabaciones accidentales."
            )
            2 -> listOf(
                "El radar polar muestra el arco AOS-TCA-LOS del próximo pase visible.",
                "Al seleccionar QO-100, OmniShack aplica desplazamiento LNB de 9750 MHz y transverter de 432 MHz al sintonizar por CAT.",
                "No transmitas en AO-91 cuando el indicador rojo muestre ECLIPSE."
            )
            6 -> listOf(
                "La frecuencia 145,800 MHz (ISS) emplea modo PD120 con detección Auto-VIS.",
                "Si la imagen aparece inclinada por deriva de reloj, ajusta el control Slant hasta alinear las barras verticales."
            )
            else -> listOf(
                "Toca la banda o el VFO superior para abrir la matriz de bandas o escribir una frecuencia directa en kHz.",
                "Pulsa la tecla física Volumen Abajo para cortar el PTT de inmediato en cualquier pantalla.",
                "Activa el Modo Bolsillo (candado superior) en portátil para bloquear toques accidentales."
            )
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = radioColors.surfacePanel) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Ayuda Contextual — $modeItemTitle", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = radioColors.vfoAccentCyan)
            tips.forEachIndexed { idx, tip ->
                Surface(
                    color = radioColors.surfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, radioColors.borderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${idx + 1}. $tip",
                        fontSize = 12.sp,
                        color = radioColors.vfoPrimaryText,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            Button(onClick = onOpenFullDoctor, modifier = Modifier.fillMaxWidth()) {
                Text("Abrir Doctor de Conexión y Manual Offline Completo")
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun LogbookTabScreen(
    controller: OmniShackController,
    onShareFile: (java.io.File, String, String) -> Unit,
    onPrintPdf: (java.io.File, String) -> Unit
) {
    val qsos by controller.logbookRepo.observeRecentQsos().collectAsState(initial = emptyList())
    val adifPreview by controller.lastExportedAdifPreview.collectAsState()
    val stacked by controller.stackedCallsigns.collectAsState()
    val ftState by controller.ftDriver.state.collectAsState()
    val radioColors = LocalOmniRadioColors.current
    val view = LocalView.current

    var logSubTab by remember { mutableIntStateOf(0) } // 0=Logbook, 1=QSL Manager
    var fastLine by remember { mutableStateOf("") }
    var fastMode by remember { mutableStateOf("SSB") }
    val liveParsed = remember(fastLine, fastMode) { FastQsoLineParser.parseLine(fastLine, defaultMode = fastMode) }

    Column(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = logSubTab == 0,
                onClick = { logSubTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 3)
            ) { Text("Logbook (${qsos.size})", fontSize = 11.sp) }
            SegmentedButton(
                selected = logSubTab == 1,
                onClick = { logSubTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 3)
            ) { Text("QSL / PDF", fontSize = 11.sp) }
            SegmentedButton(
                selected = logSubTab == 2,
                onClick = { logSubTab = 2 },
                shape = SegmentedButtonDefaults.itemShape(2, 3)
            ) { Text("Sync Cloud", fontSize = 11.sp) }
        }

        if (logSubTab == 2) {
            LogbookSyncScreen(controller = controller, modifier = Modifier.weight(1f))
            return
        }

        if (logSubTab == 1) {
            QslManagerScreen(
                myCallsign = ftState.myCallsign,
                myGrid = ftState.myGrid,
                qsos = qsos,
                ctyDb = controller.ctyDb,
                onExportSingleCardPdf = { spec, list, print ->
                    val f = controller.exportSingleQslPdfFile(spec, list)
                    if (print) onPrintPdf(f, "OmniShack QSL 140x90") else onShareFile(f, "application/pdf", "Compartir Tarjeta QSL PDF")
                    "PDF 140×90 mm listo: ${f.name}"
                },
                onExportA4ImpositionPdf = { spec, list, print ->
                    val f = controller.exportA4QslImpositionPdfFile(spec, list)
                    if (print) onPrintPdf(f, "OmniShack QSL A4 2x2") else onShareFile(f, "application/pdf", "Compartir Pliego A4 2×2")
                    "PDF A4 2×2 listo: ${f.name}"
                },
                onExportA4LabelsPdf = { placed, tpl, print ->
                    val f = controller.exportA4LabelsPdfFile(placed, tpl)
                    if (print) onPrintPdf(f, "OmniShack Etiquetas ${tpl.id}") else onShareFile(f, "application/pdf", "Compartir Etiquetas A4")
                    "PDF Etiquetas ${tpl.id} (${placed.size} etiq.) listo: ${f.name}"
                },
                modifier = Modifier.weight(1f)
            )
            return
        }

        Text("Entrada Rápida WinURECon / FLE (con Callsign Stacking)", style = OmniInstrumentTextStyles.microLabel, color = radioColors.vfoAccentCyan)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = fastLine,
                onValueChange = {
                    fastLine = it.uppercase()
                    if (it.length == 1 && controller.voiceKeyer.state.value.playingSlotIndex != null) {
                        controller.voiceKeyer.abortImmediately("Aborto DVK al escribir indicativo")
                    }
                },
                label = { Text("ej: EA2OY 59 48020 · F5ABC, G4QRS 59 JN18 ES-0123", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    OmniHaptics.confirm(view)
                    val next = controller.logFastQsoLine(fastLine, fastMode)
                    fastLine = next
                },
                modifier = Modifier.height(54.dp)
            ) {
                Text("LOG", fontWeight = FontWeight.ExtraBold)
            }
        }

        // Live Parsed Token Preview Chips (Carbon HMI §5.7)
        liveParsed?.let { p ->
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TokenBadge("CALL", p.primaryCallsign, radioColors.rxGreen)
                TokenBadge("RST", "${p.rstSent}/${p.rstRcvd}", radioColors.vfoAccentCyan)
                p.gridSquare?.let { TokenBadge("GRID", it, radioColors.portableAccent) }
                p.sigInfo?.let { TokenBadge(p.sigProgram ?: "REF", it, radioColors.txArmedAmber) }
                p.exchangeOrSerial?.let { TokenBadge("EXCH", it, radioColors.newDxccAccent) }
                if (p.stackedCallsigns.isNotEmpty()) {
                    TokenBadge("+COLA", p.stackedCallsigns.joinToString(","), radioColors.txArmedAmber)
                }
            }
        }

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("SSB", "CW", "FM", "FT8", "RTTY").forEach { m ->
                FilterChip(selected = fastMode == m, onClick = { fastMode = m }, label = { Text(m, fontSize = 10.sp) })
            }
            if (stacked.isNotEmpty()) {
                Text("En cola: ${stacked.joinToString()}", fontSize = 11.sp, color = radioColors.txArmedAmber, modifier = Modifier.padding(top = 8.dp))
            }
        }

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ADIF", "CABRILLO", "EDI", "SOTA", "QDURE", "KML").forEach { fmt ->
                OutlinedButton(onClick = {
                    controller.exportLogFormatToFileAndPreview(fmt) { file, mime ->
                        onShareFile(file, mime, "Exportar $fmt OmniShack")
                    }
                }) {
                    Text("↗ $fmt", fontSize = 11.sp)
                }
            }
        }

        if (!adifPreview.isNullOrBlank()) {
            Card(colors = CardDefaults.cardColors(containerColor = radioColors.surfaceElevated)) {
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
                Surface(
                    color = radioColors.surfacePanel,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, radioColors.borderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${q.call}  (${q.band} ${q.submode ?: q.mode})", style = OmniInstrumentTextStyles.callsign, color = radioColors.vfoPrimaryText)
                            Text(
                                "${q.qsoDate} ${q.timeOn}Z · ${q.freqMhzFormatted} MHz · Grid ${q.gridsquare ?: "--"}",
                                style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp),
                                color = radioColors.vfoPrimaryText.copy(alpha = 0.72f)
                            )
                        }
                        Text("S:${q.rstSent} R:${q.rstRcvd}", style = OmniInstrumentTextStyles.telemetry, color = radioColors.vfoAccentCyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun TokenBadge(label: String, value: String, accent: androidx.compose.ui.graphics.Color) {
    Surface(
        color = accent.copy(alpha = 0.16f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
    ) {
        Row(modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = accent)
            Text(value, style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp), color = LocalOmniRadioColors.current.vfoPrimaryText)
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
    val sMeterStyle by controller.sMeterStyle.collectAsState()
    val experienceLevel by controller.experienceLevel.collectAsState()
    val audioConfig by controller.audioConfig.collectAsState()
    val inputDevices by controller.audioEngine.inputDevices.collectAsState()
    val outputDevices by controller.audioEngine.outputDevices.collectAsState()
    val usbPorts by controller.usbPorts.collectAsState()
    val pairedBtDevices by controller.pairedBtDevices.collectAsState()
    val activeUsbLabel by controller.activeUsbPortLabel.collectAsState()
    val customBaudOverride by controller.customBaudRateOverride.collectAsState()
    val wsjtxUdpEnabled by controller.wsjtxUdpEnabled.collectAsState()
    val ftState by controller.ftDriver.state.collectAsState()
    val radioColors = LocalOmniRadioColors.current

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
            Text("Nivel de Interfaz (Divulgación Progresiva)", style = OmniInstrumentTextStyles.microLabel, color = radioColors.vfoAccentCyan)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                SegmentedButton(
                    selected = experienceLevel == ExperienceLevel.BASIC,
                    onClick = { controller.setExperienceLevel(ExperienceLevel.BASIC) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text("Esencial (Rápido)", fontSize = 12.sp) }
                SegmentedButton(
                    selected = experienceLevel == ExperienceLevel.EXPERT,
                    onClick = { controller.setExperienceLevel(ExperienceLevel.EXPERT) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text("Experto (LAN / UDP / Avanzado)", fontSize = 12.sp) }
            }
        }

        item {
            Text("Estación (Indicativo & Locator)", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = callInput,
                    onValueChange = {
                        callInput = it.uppercase()
                        controller.updateStationIdentity(callInput, gridInput)
                    },
                    label = { Text("Mi Indicativo") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = gridInput,
                    onValueChange = {
                        gridInput = it.uppercase()
                        controller.updateStationIdentity(callInput, gridInput)
                    },
                    label = { Text("Grid (4/6)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Text("Piel de Consola (Icom / Yaesu / Kenwood + Campo)", fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OmniThemeMode.entries.forEach { m ->
                    FilterChip(
                        selected = themeMode == m,
                        onClick = { controller.setThemeMode(m) },
                        label = { Text(m.displayName, fontSize = 11.sp) }
                    )
                }
            }
            Text("Estilo de S-Meter (se adapta al tema o se elige aparte):", fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SMeterStyle.entries.forEach { st ->
                    FilterChip(
                        selected = sMeterStyle == st,
                        onClick = { controller.setSMeterStyle(st) },
                        label = { Text(st.displayName, fontSize = 10.sp) }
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
                                radioColors.surfacePanel
                            }
                        ),
                        border = BorderStroke(1.dp, if (selectedProfile.id == prof.id) radioColors.vfoAccentCyan else radioColors.borderHairline),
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
            Text("Velocidad CAT / CI-V Turbo (IC-7300 Firmware Mod hasta 921.6k)", fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(0 to "Auto", 19200 to "19.2k", 38400 to "38.4k", 115200 to "115.2k", 230400 to "230.4k", 460800 to "460.8k", 921600 to "921.6k").forEach { (bps, lbl) ->
                    FilterChip(
                        selected = customBaudOverride == bps,
                        onClick = { controller.setCustomBaudRateOverride(bps) },
                        label = { Text(lbl, fontSize = 10.sp) }
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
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
                                containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer else radioColors.surfacePanel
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Bluetooth Classic SPP CAT (IC-705 / Dongles BT)", fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { controller.refreshPairedBluetoothDevices() }) { Text("Buscar BT", fontSize = 11.sp) }
            }
            if (pairedBtDevices.isEmpty()) {
                Text("Pulsa 'Buscar BT' para listar emisoras o interfaces CAT emparejadas (IC-705, HC-05, ESP32).", fontSize = 11.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    pairedBtDevices.forEach { dev ->
                        val btName = runCatching { dev.name }.getOrNull() ?: dev.address
                        Card(
                            colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
                            modifier = Modifier.fillMaxWidth().clickable { controller.connectBluetoothSppCat(dev) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(btName, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    Text("${dev.address} · RFCOMM SPP CAT", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("Conectar BT", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = radioColors.vfoAccentCyan)
                            }
                        }
                    }
                }
            }
        }

        if (experienceLevel == ExperienceLevel.EXPERT) {
            item {
                Text("CAT Inalámbrico (Hamlib rigctld TCP) y WSJT-X UDP 2237", fontWeight = FontWeight.Bold, color = radioColors.vfoAccentCyan)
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
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { controller.connectTcpRigctld(rigctldHost, rigctldPort.toIntOrNull() ?: 4532) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Conectar a rigctld por Wi-Fi/LAN")
                }
                Spacer(Modifier.height(6.dp))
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
        }

        item {
            Text("Audio Universal Oboe 48 kHz (USB / Hub Separado / Jack TRRS)", fontWeight = FontWeight.Bold)
            Text("Topología de Audio (soporta Yaesu/Icom con CAT USB y tarjeta de sonido aparte):", fontSize = 11.sp)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(
                    AudioTopology.RADIO_INTEGRATED_USB to "USB Emisora",
                    AudioTopology.USB_HUB_SEPARATE_SOUNDCARD to "Hub + Tarjeta Aparte",
                    AudioTopology.WIRED_JACK_SPLITTER_TRRS to "Jack TRRS Splitter",
                    AudioTopology.INTERNAL_MIC_SPEAKER to "Mic/Altavoz Móvil"
                ).forEach { (topo, lbl) ->
                    FilterChip(
                        selected = audioConfig.topology == topo,
                        onClick = { controller.updateAudioConfig(audioConfig.copy(topology = topo)) },
                        label = { Text(lbl, fontSize = 10.sp) }
                    )
                }
            }

            Text("Dispositivo ENTRADA RX (${inputDevices.size}):", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                FilterChip(
                    selected = audioConfig.inputDeviceId == 0,
                    onClick = { controller.updateAudioConfig(audioConfig.copy(inputDeviceId = 0)) },
                    label = { Text("Auto Sistema", fontSize = 10.sp) }
                )
                inputDevices.forEach { d ->
                    FilterChip(
                        selected = audioConfig.inputDeviceId == d.id,
                        onClick = { controller.updateAudioConfig(audioConfig.copy(inputDeviceId = d.id)) },
                        label = { Text(d.productName.take(20), fontSize = 10.sp) }
                    )
                }
            }

            Text("Dispositivo SALIDA TX (${outputDevices.size}):", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                FilterChip(
                    selected = audioConfig.outputDeviceId == 0,
                    onClick = { controller.updateAudioConfig(audioConfig.copy(outputDeviceId = 0)) },
                    label = { Text("Auto Sistema", fontSize = 10.sp) }
                )
                outputDevices.forEach { d ->
                    FilterChip(
                        selected = audioConfig.outputDeviceId == d.id,
                        onClick = { controller.updateAudioConfig(audioConfig.copy(outputDeviceId = d.id)) },
                        label = { Text(d.productName.take(20), fontSize = 10.sp) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AudioChannelSelection.entries.forEach { ch ->
                    FilterChip(
                        selected = audioConfig.rxChannel == ch,
                        onClick = { controller.updateAudioConfig(audioConfig.copy(rxChannel = ch)) },
                        label = { Text("RX ${ch.name}", fontSize = 10.sp, maxLines = 1, softWrap = false) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AudioChannelSelection.entries.forEach { ch ->
                    FilterChip(
                        selected = audioConfig.txChannel == ch,
                        onClick = { controller.updateAudioConfig(audioConfig.copy(txChannel = ch)) },
                        label = { Text("TX ${ch.name}", fontSize = 10.sp, maxLines = 1, softWrap = false) }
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

package org.ea2oy.omnishack.features.satellites

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.ea2oy.omnishack.core.awards.MaidenheadGrid
import org.ea2oy.omnishack.core.model.QsoRecord
import org.ea2oy.omnishack.core.ui.LocalOmniRadioColors
import org.ea2oy.omnishack.core.ui.OmniInstrumentTextStyles
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full Amateur Satellite Cockpit (Bloque B1):
 * - Polar Radar with N/E/S/O + predicted AOS->TCA->LOS pass arc + LIVE Phone Compass Heading Arrow!
 * - Live CelesTrak OMM JSON (NORAD >= 100k) Updater
 * - Automatic 1 Hz Doppler CAT Tracking Loop respecting Half-Duplex TX Freeze
 * - Az/El Antenna Rotator Panel (rotctld TCP :4533 + GS-232B + Flip 180°)
 */
@Composable
fun SatelliteTrackerScreen(
    myCallsign: String = "EA2OY",
    myGrid: String,
    widthSizeClass: WindowWidthSizeClass = WindowWidthSizeClass.Compact,
    isRigTransmitting: Boolean = false,
    onTuneRadioFrequencyHz: (Long) -> Unit,
    onLogSatelliteQso: (QsoRecord) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val liveFeeds = remember { SatelliteLiveFeedsClient() }

    var catalog by remember { mutableStateOf(BuiltInSatelliteCatalog.all) }
    var selectedNoradId by remember { mutableStateOf(BuiltInSatelliteCatalog.QO_100.noradId) }
    val selectedSat = remember(catalog, selectedNoradId) {
        catalog.firstOrNull { it.noradId == selectedNoradId } ?: catalog.first()
    }
    var nowUtcMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var autoDopplerCat by remember { mutableStateOf(false) }
    var compassHeadingDeg by remember { mutableFloatStateOf(-1f) }
    var ommStatus by remember { mutableStateOf("Catálogo local listo (${catalog.size} satélites)") }
    var rotctldHost by remember { mutableStateOf("192.168.1.100") }
    var rotctldPort by remember { mutableStateOf("4533") }
    var flipMode180 by remember { mutableStateOf(false) }
    var rotatorStatus by remember { mutableStateOf("Rotor en espera (rotctld :4533 / GS-232B)") }
    var quickSatCall by remember { mutableStateOf("") }
    var quickSatGrid by remember { mutableStateOf("") }
    var quickSatStatus by remember { mutableStateOf<String?>(null) }

    val obs = remember(myGrid) { MaidenheadGrid.toLatLon(myGrid) ?: MaidenheadGrid.toLatLon("IN92")!! }

    // Real Android Hardware Compass Sensor with display-rotation remapping (accurate on landscape tablets!) + 1 deg deadband
    DisposableEffect(context, obs) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotSensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val cachedDeclination = GeomagneticField(obs.lat.toFloat(), obs.lon.toFloat(), 50f, System.currentTimeMillis()).declination
        val listener = object : SensorEventListener {
            val rotMatrix = FloatArray(9)
            val remappedMatrix = FloatArray(9)
            val orientation = FloatArray(3)
            var lastReportedHeading = -999f
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                val rotation = runCatching {
                    @Suppress("DEPRECATION")
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                        context.display?.rotation ?: android.view.Surface.ROTATION_0
                    } else {
                        (context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager)?.defaultDisplay?.rotation
                            ?: android.view.Surface.ROTATION_0
                    }
                }.getOrDefault(android.view.Surface.ROTATION_0)
                val (axisX, axisY) = when (rotation) {
                    android.view.Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    android.view.Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    android.view.Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(rotMatrix, axisX, axisY, remappedMatrix)
                SensorManager.getOrientation(remappedMatrix, orientation)
                val magAz = Math.toDegrees(orientation[0].toDouble()).toFloat()
                val trueHeading = ((magAz + cachedDeclination) % 360f + 360f) % 360f
                if (kotlin.math.abs(trueHeading - lastReportedHeading) >= 1.0f) {
                    lastReportedHeading = trueHeading
                    compassHeadingDeg = trueHeading
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (sm != null && rotSensor != null) {
            sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { sm?.unregisterListener(listener) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            nowUtcMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val look = remember(selectedSat, obs, nowUtcMs) {
        OrbitalEngine.computeLookAngle(selectedSat, obs.lat, obs.lon, 0.05, nowUtcMs)
    }
    val nextPasses = remember(selectedSat, obs, nowUtcMs / 60_000L) {
        OrbitalEngine.predictPasses(selectedSat, obs.lat, obs.lon, nowUtcMs, hoursAhead = 12, minElevationDeg = 5.0, stepSec = 20)
    }
    val nextPass = nextPasses.firstOrNull()

    val transponder = selectedSat.transponders.first()
    val loConfig = if (selectedSat.category == SatelliteCategory.GEO_QO100) {
        TransverterLoOffsetConfig.QO100_LNB9750_TX432
    } else TransverterLoOffsetConfig.NONE
    val dopplerCtrl = remember(selectedSat.noradId, loConfig) {
        SatelliteDopplerController(loOffsets = loConfig)
    }
    val doppler = remember(selectedSat, look) {
        dopplerCtrl.computeFrequencies(transponder, look)
    }

    // Automatic 1 Hz Doppler CAT Loop (respects Half-Duplex TX Freeze!)
    LaunchedEffect(autoDopplerCat, doppler.radioRxHz, isRigTransmitting) {
        if (autoDopplerCat) {
            val isFm = transponder.downlinkMode.equals("FM", ignoreCase = true)
            val (sendRx, _) = dopplerCtrl.shouldDispatchCatUpdate(doppler, isFmMode = isFm, isTransmitting = isRigTransmitting)
            if (sendRx) {
                onTuneRadioFrequencyHz(doppler.radioRxHz)
            }
        }
    }

    val utcFmt = remember {
        SimpleDateFormat("HH:mm'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Satellite selector chips + CelesTrak OMM Update button
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            catalog.forEach { sat ->
                FilterChip(
                    selected = selectedSat.noradId == sat.noradId,
                    onClick = { selectedNoradId = sat.noradId },
                    label = { Text(sat.lotwSatName, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                )
            }
            OutlinedButton(onClick = {
                ommStatus = "Descargando OMM JSON de CelesTrak..."
                scope.launch {
                    val (merged, count) = withContext(Dispatchers.IO) {
                        liveFeeds.fetchAndMergeCelesTrakOmm(baseCatalog = catalog)
                    }
                    catalog = merged
                    ommStatus = if (count > 0) "CelesTrak OMM actualizado ($count satélites)" else "Sin conexión CelesTrak — usando catálogo offline"
                }
            }) {
                Text("↻ TLE/OMM", fontSize = 10.sp)
            }
        }

        val radarBlock: @Composable (Modifier) -> Unit = { m ->
            SatellitePolarRadarCard(
                look = look,
                nextPass = nextPass,
                compassHeadingDeg = compassHeadingDeg,
                modifier = m
            )
        }

        val telemetryBlock: @Composable (Modifier) -> Unit = { m ->
            Column(modifier = m, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Dual-VFO Uplink / Downlink Cards
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = radioColors.surfacePanel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, radioColors.rxGreen.copy(alpha = 0.7f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Text("RX DOWNLINK (${transponder.downlinkMode})", style = OmniInstrumentTextStyles.microLabel, color = radioColors.rxGreen)
                            Text(
                                String.format(Locale.US, "%.4f", doppler.rfRxHz / 1_000_000.0),
                                style = OmniInstrumentTextStyles.vfoMhz.copy(fontSize = 19.sp),
                                color = radioColors.vfoPrimaryText
                            )
                            Text(
                                String.format(Locale.US, "Doppler %+d Hz", doppler.rxDopplerShiftHz),
                                style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp),
                                color = radioColors.vfoAccentCyan
                            )
                        }
                    }
                    Surface(
                        color = radioColors.surfacePanel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, radioColors.txArmedAmber.copy(alpha = 0.7f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Text("TX UPLINK (${transponder.uplinkMode})", style = OmniInstrumentTextStyles.microLabel, color = radioColors.txArmedAmber)
                            Text(
                                String.format(Locale.US, "%.4f", doppler.rfTxHz / 1_000_000.0),
                                style = OmniInstrumentTextStyles.vfoMhz.copy(fontSize = 19.sp),
                                color = radioColors.vfoPrimaryText
                            )
                            Text(
                                String.format(Locale.US, "Doppler %+d Hz", doppler.txDopplerShiftHz),
                                style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp),
                                color = radioColors.txArmedAmber
                            )
                        }
                    }
                }

                // Detailed Telemetry + Auto Doppler CAT Toggle
                Card(
                    colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
                    border = BorderStroke(1.dp, radioColors.borderHairline)
                ) {
                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${selectedSat.name} · ${transponder.label}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = radioColors.vfoPrimaryText)
                        Text(
                            String.format(
                                Locale.US,
                                "Az %.1f° · El %.1f° · Dist %.0f km · %s",
                                look.azimuthDeg, look.elevationDeg, look.slantRangeKm,
                                if (look.inEclipse) "ECLIPSE (Sombra)" else "Iluminado (Sol)"
                            ),
                            style = OmniInstrumentTextStyles.telemetry,
                            color = radioColors.vfoAccentCyan
                        )
                        if (compassHeadingDeg >= 0f) {
                            Text(
                                String.format(Locale.US, "Brújula real (Norte verdadero): %.0f°", compassHeadingDeg),
                                fontSize = 10.sp,
                                color = radioColors.rxGreen
                            )
                        }
                        Text(ommStatus, fontSize = 10.sp, color = radioColors.vfoPrimaryText.copy(alpha = 0.7f))
                        if (selectedSat.eclipseWarningRequired && look.inEclipse) {
                            Text(
                                "AVISO AO-91 EN ECLIPSE: NO TRANSMITIR para proteger la batería del satélite.",
                                color = radioColors.txActiveRed,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            )
                        }
                        if (loConfig != TransverterLoOffsetConfig.NONE) {
                            Text(
                                String.format(
                                    Locale.US,
                                    "FI Transverter QO-100 -> RX %.4f MHz / TX %.4f MHz",
                                    doppler.radioRxHz / 1_000_000.0, doppler.radioTxHz / 1_000_000.0
                                ),
                                style = OmniInstrumentTextStyles.telemetry,
                                color = radioColors.rxGreen
                            )
                        }
                        nextPass?.let { p ->
                            Text(
                                "Próximo pase: AOS ${utcFmt.format(Date(p.aosUtcMs))} (Az ${p.aosAzimuthDeg.toInt()}°) · Máx El ${p.maxElevationDeg.toInt()}° · LOS ${utcFmt.format(Date(p.losUtcMs))}",
                                fontSize = 11.sp,
                                color = radioColors.txArmedAmber
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto-Doppler CAT 1 Hz (TX Freeze)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = radioColors.vfoPrimaryText)
                            Switch(checked = autoDopplerCat, onCheckedChange = { autoDopplerCat = it })
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onTuneRadioFrequencyHz(doppler.radioRxHz) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Sintonizar CAT RX", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { onTuneRadioFrequencyHz(doppler.radioTxHz) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Sintonizar CAT TX", fontSize = 12.sp)
                    }
                }

                // Az/El Antenna Rotator Control Panel (rotctld TCP :4533 + GS-232B + Flip 180°)
                Card(
                    colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
                    border = BorderStroke(1.dp, radioColors.borderHairline)
                ) {
                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Control de Rotor Az/El (rotctld TCP :4533 · GS-232B · Flip 180°)", style = OmniInstrumentTextStyles.microLabel, color = radioColors.vfoAccentCyan)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = rotctldHost,
                                onValueChange = { rotctldHost = it },
                                label = { Text("IP rotctld") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                            OutlinedTextField(
                                value = rotctldPort,
                                onValueChange = { rotctldPort = it.filter(Char::isDigit) },
                                label = { Text("Puerto") },
                                singleLine = true,
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                selected = flipMode180,
                                onClick = { flipMode180 = !flipMode180 },
                                label = { Text("Flip 180°", fontSize = 10.sp) }
                            )
                            Button(
                                onClick = {
                                    val pos = RotatorProtocolCodec.applyFlipMode180(look.azimuthDeg, look.elevationDeg.coerceAtLeast(0.0), flipMode180)
                                    val gsCmd = RotatorProtocolCodec.encodeGs232B(pos.azimuthDeg, pos.elevationDeg).trim()
                                    rotatorStatus = "Enviando Az ${pos.azimuthDeg.toInt()}° El ${pos.elevationDeg.toInt()}° ($gsCmd)..."
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            RotctldTcpClient(rotctldHost.trim(), rotctldPort.toIntOrNull() ?: 4533)
                                                .setPosition(pos.azimuthDeg, pos.elevationDeg)
                                        }
                                        rotatorStatus = if (ok) {
                                            "Rotor posicionado: Az ${pos.azimuthDeg.toInt()}° El ${pos.elevationDeg.toInt()}° (rotctld OK)"
                                        } else {
                                            "Sin respuesta rotctld ($rotctldHost:$rotctldPort) · Trama GS-232B lista: $gsCmd"
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Apuntar Rotor Ahora", fontSize = 11.sp)
                            }
                        }
                        Text(rotatorStatus, fontSize = 10.sp, color = radioColors.vfoPrimaryText.copy(alpha = 0.78f))
                    }
                }

                // 1-Line Quick-Log Satélite ADIF LoTW (PROP_MODE=SAT, SAT_NAME, BAND_RX, FREQ_RX!)
                Card(
                    colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
                    border = BorderStroke(1.dp, radioColors.rxGreen.copy(alpha = 0.6f))
                ) {
                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Quick-Log Satélite LoTW (PROP_MODE=SAT · ${selectedSat.lotwSatName})", style = OmniInstrumentTextStyles.microLabel, color = radioColors.rxGreen)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = quickSatCall,
                                onValueChange = { quickSatCall = it.uppercase() },
                                label = { Text("Indicativo") },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f)
                            )
                            OutlinedTextField(
                                value = quickSatGrid,
                                onValueChange = { quickSatGrid = it.uppercase() },
                                label = { Text("Grid") },
                                singleLine = true,
                                modifier = Modifier.weight(0.8f)
                            )
                            Button(onClick = {
                                if (quickSatCall.isNotBlank()) {
                                    val dFmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                                    val tFmt = SimpleDateFormat("HHmmss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                                    val nowDate = Date(nowUtcMs)
                                    val qso = SatelliteDopplerController.buildSatelliteQsoRecord(
                                        workedCall = quickSatCall,
                                        workedGrid = quickSatGrid,
                                        myCall = myCallsign,
                                        myGrid = myGrid,
                                        satellite = selectedSat,
                                        transponder = transponder,
                                        solution = doppler,
                                        qsoDateYyyymmdd = dFmt.format(nowDate),
                                        timeOnHhmmss = tFmt.format(nowDate)
                                    )
                                    onLogSatelliteQso(qso)
                                    quickSatStatus = "QSO SAT guardado: ${qso.call} vía ${selectedSat.lotwSatName} (${qso.extraAdifFields["SAT_MODE"]})"
                                    quickSatCall = ""
                                    quickSatGrid = ""
                                }
                            }) {
                                Text("LOG SAT", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        quickSatStatus?.let { Text(it, fontSize = 10.sp, color = radioColors.rxGreen) }
                    }
                }
            }
        }

        if (widthSizeClass != WindowWidthSizeClass.Compact) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                radarBlock(Modifier.weight(1f))
                telemetryBlock(Modifier.weight(1.35f))
            }
        } else {
            radarBlock(Modifier.fillMaxWidth())
            telemetryBlock(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SatellitePolarRadarCard(
    look: SatelliteLookAngle,
    nextPass: SatellitePass?,
    compassHeadingDeg: Float,
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val cardinalPx = with(density) { 11.sp.toPx() }
    val cardinalPaint = remember(radioColors.vfoAccentCyan, cardinalPx) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = radioColors.vfoAccentCyan.toArgb()
            textSize = cardinalPx
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
        border = BorderStroke(1.dp, radioColors.borderHairline),
        modifier = modifier
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(232.dp).padding(12.dp)) {
            val margin = cardinalPx + 10f
            val r = (minOf(size.width, size.height) / 2f - margin).coerceAtLeast(24f)
            val cx = size.width / 2f
            val cy = size.height / 2f

            drawCircle(radioColors.vfoAccentCyan.copy(alpha = 0.55f), r, Offset(cx, cy), style = Stroke(2f))
            drawCircle(radioColors.borderHairline, r * 0.66f, Offset(cx, cy), style = Stroke(1.2f))
            drawCircle(radioColors.borderHairline, r * 0.33f, Offset(cx, cy), style = Stroke(1.2f))
            drawLine(radioColors.borderHairline, Offset(cx - r, cy), Offset(cx + r, cy), 1.2f)
            drawLine(radioColors.borderHairline, Offset(cx, cy - r), Offset(cx, cy + r), 1.2f)

            val nc = drawContext.canvas.nativeCanvas
            nc.drawText("N", cx, cy - r - 6f, cardinalPaint)
            nc.drawText("S", cx, cy + r + cardinalPx + 4f, cardinalPaint)
            nc.drawText("E", cx + r + cardinalPx * 0.75f, cy + cardinalPx * 0.35f, cardinalPaint)
            nc.drawText("O", cx - r - cardinalPx * 0.75f, cy + cardinalPx * 0.35f, cardinalPaint)

            // Live Phone Compass Heading Vector (True North)
            if (compassHeadingDeg >= 0f) {
                val hRad = (compassHeadingDeg - 90.0) * PI / 180.0
                val hx = cx + (r * 0.92f * cos(hRad)).toFloat()
                val hy = cy + (r * 0.92f * sin(hRad)).toFloat()
                drawLine(radioColors.vfoAccentCyan, Offset(cx, cy), Offset(hx, hy), 3.5f)
                drawCircle(radioColors.vfoAccentCyan, 5f, Offset(hx, hy))
            }

            // Predicted AOS -> TCA -> LOS Pass Arc
            nextPass?.trajectoryPoints?.takeIf { it.size >= 2 }?.let { pts ->
                val arcPath = Path()
                pts.forEachIndexed { idx, (az, el) ->
                    val radial = r * (1.0 - el.coerceIn(0.0, 90.0) / 90.0).toFloat()
                    val rad = (az - 90.0) * PI / 180.0
                    val px = cx + (radial * cos(rad)).toFloat()
                    val py = cy + (radial * sin(rad)).toFloat()
                    if (idx == 0) arcPath.moveTo(px, py) else arcPath.lineTo(px, py)
                }
                drawPath(arcPath, radioColors.txArmedAmber.copy(alpha = 0.85f), style = Stroke(3f))
            }

            if (look.elevationDeg >= 0.0) {
                val radial = r * (1.0 - look.elevationDeg / 90.0).toFloat()
                val rad = (look.azimuthDeg - 90.0) * PI / 180.0
                val sx = cx + (radial * cos(rad)).toFloat()
                val sy = cy + (radial * sin(rad)).toFloat()
                drawLine(radioColors.rxGreen.copy(alpha = 0.55f), Offset(cx, cy), Offset(sx, sy), 2f)
                drawCircle(
                    color = if (look.inEclipse) radioColors.txArmedAmber else radioColors.rxGreen,
                    radius = 10f,
                    center = Offset(sx, sy)
                )
            }
        }
    }
}

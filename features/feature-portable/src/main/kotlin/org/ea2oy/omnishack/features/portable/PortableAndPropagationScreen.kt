package org.ea2oy.omnishack.features.portable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.ea2oy.omnishack.core.awards.AwardProgram
import org.ea2oy.omnishack.core.awards.MaidenheadGrid
import org.ea2oy.omnishack.core.ui.LocalOmniRadioColors
import org.ea2oy.omnishack.core.ui.OmniInstrumentTextStyles
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun PortableAndPropagationScreen(
    myGrid: String,
    onOpenNavigationUri: (String) -> Unit,
    onTuneBeaconKhz: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val importer = remember { PortableCatalogImporter() }
    val cacheFile = remember(context) { File(context.filesDir, "portable_catalogs/pota_es_cache.json") }

    var extraCatalog by remember { mutableStateOf(importer.loadOfflineCache(cacheFile)) }
    val fullCatalog = remember(extraCatalog) {
        (PortableReferenceFinder.builtInSpainSampleCatalog + extraCatalog).distinctBy { it.id }
    }

    var query by remember { mutableStateOf("") }
    var selectedProgram by remember { mutableStateOf<AwardProgram?>(null) }
    var radiusKm by remember { mutableDoubleStateOf(200.0) }
    var selectedPin by remember { mutableStateOf<NearbyReferenceMatch?>(null) }
    var catalogStatus by remember { mutableStateOf("Catálogo offline activo: ${fullCatalog.size} referencias EA") }
    var nowUtcMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var exportedPreview by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            nowUtcMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val pos = remember(myGrid) { MaidenheadGrid.toLatLon(myGrid) ?: MaidenheadGrid.toLatLon("IN92")!! }
    val nearby = remember(pos, query, selectedProgram, radiusKm, fullCatalog) {
        PortableReferenceFinder.findNearby(
            userLat = pos.lat,
            userLon = pos.lon,
            catalog = fullCatalog,
            maxRadiusKm = radiusKm,
            programs = selectedProgram?.let { setOf(it) } ?: emptySet(),
            query = query
        )
    }
    val activeBeacons = remember(nowUtcMs) { PropagationAndBeacons.activeBeaconsAtUtc(nowUtcMs) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("¿Qué hay cerca de mí? — Mapa Táctico y Buscador Offline", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = radioColors.vfoAccentCyan)
            Text(catalogStatus, fontSize = 10.sp, color = radioColors.vfoPrimaryText.copy(alpha = 0.7f))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Buscar POTA, LLOTA, SOTA, DME, DVGE, DCE, DEFE, FEA, WWBOTA...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(selected = selectedProgram == null, onClick = { selectedProgram = null }, label = { Text("Todos", fontSize = 10.sp) })
                listOf(
                    AwardProgram.POTA, AwardProgram.LLOTA, AwardProgram.SOTA, AwardProgram.WWFF,
                    AwardProgram.FEA, AwardProgram.DME, AwardProgram.DVGE, AwardProgram.DCE,
                    AwardProgram.DEFE, AwardProgram.WWBOTA
                ).forEach { prog ->
                    FilterChip(
                        selected = selectedProgram == prog,
                        onClick = { selectedProgram = if (selectedProgram == prog) null else prog },
                        label = { Text(prog.shortCode, fontSize = 10.sp) }
                    )
                }
            }

            // Radius Selector + Online POTA ES Importer
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(50.0, 200.0, 500.0, 1000.0).forEach { r ->
                    FilterChip(
                        selected = radiusKm == r,
                        onClick = { radiusKm = r },
                        label = { Text("${r.toInt()} km", fontSize = 10.sp) }
                    )
                }
                OutlinedButton(onClick = {
                    catalogStatus = "Descargando parques POTA España desde pota.app..."
                    scope.launch {
                        val fetched = withContext(Dispatchers.IO) { importer.fetchPotaSpainOnline() }
                        if (fetched.isNotEmpty()) {
                            withContext(Dispatchers.IO) { importer.saveOfflineCache(cacheFile, fetched) }
                            extraCatalog = fetched
                            catalogStatus = "Actualizado offline: +${fetched.size} parques POTA ES guardados."
                        } else {
                            catalogStatus = "Sin red o timeout pota.app — catálogo offline intacto (${fullCatalog.size} refs)."
                        }
                    }
                }) {
                    Text("↻ POTA ES Online", fontSize = 10.sp)
                }
            }
        }

        // Interactive Clickable Geo-Radar Map ("¿Qué hay cerca de mí?")
        item {
            NearbyTacticalMapCanvas(
                nearby = nearby,
                radiusKm = radiusKm,
                selectedId = selectedPin?.point?.id,
                onSelectPin = { selectedPin = it }
            )
            selectedPin?.let { pin ->
                Surface(
                    color = radioColors.surfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, radioColors.vfoAccentCyan),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${pin.point.program.shortCode} ${pin.point.reference} · ${pin.point.name}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = radioColors.vfoAccentCyan)
                            Text("${pin.distanceKm.toInt()} km (${pin.bearingDeg.toInt()}°) · ${pin.point.altitudeMeters} m · ${pin.point.notes}", fontSize = 10.sp, color = radioColors.vfoPrimaryText)
                        }
                        Button(onClick = { onOpenNavigationUri(PortableReferenceFinder.buildAndroidNavigationGeoUri(pin.point)) }) {
                            Text("Maps", fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { exportedPreview = PortableReferenceFinder.exportGpxWaypoints(nearby.map { it.point }).take(420) }) {
                    Text("Exportar GPX", fontSize = 11.sp)
                }
                OutlinedButton(onClick = { exportedPreview = PortableReferenceFinder.exportRepeatersToChirpCsv(PortableReferenceFinder.builtInSpainSampleRepeaters).take(420) }) {
                    Text("Repetidores CHIRP CSV", fontSize = 11.sp)
                }
            }
            exportedPreview?.let {
                Card(colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel)) {
                    Text(it, fontFamily = FontFamily.Monospace, fontSize = 9.sp, modifier = Modifier.padding(8.dp))
                }
            }
        }

        items(nearby, key = { it.point.id }) { m ->
            Card(
                colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
                border = BorderStroke(1.dp, if (m.isCombo) radioColors.txArmedAmber else radioColors.borderHairline)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${m.point.program.shortCode} ${m.point.reference}${if (m.isCombo) "  ★ COMBO ${m.comboLabel}" else ""}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (m.isCombo) radioColors.txArmedAmber else radioColors.vfoPrimaryText
                        )
                        Text("${m.point.name} (${m.point.altitudeMeters} m)", fontSize = 11.sp, color = radioColors.vfoPrimaryText.copy(alpha = 0.85f))
                        Text("${m.distanceKm.toInt()} km · ${m.bearingDeg.toInt()}° · ${m.point.provinceOrRegion}", style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp), color = radioColors.vfoAccentCyan)
                    }
                    Button(onClick = { onOpenNavigationUri(PortableReferenceFinder.buildAndroidNavigationGeoUri(m.point)) }) {
                        Text("Navegar", fontSize = 11.sp)
                    }
                }
            }
        }

        item {
            Text("Repetidores FM / DMR Cercanos (1-Tap CAT)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = radioColors.vfoAccentCyan)
        }

        items(PortableReferenceFinder.builtInSpainSampleRepeaters, key = { it.callsign }) { rep ->
            Card(
                colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
                border = BorderStroke(1.dp, radioColors.borderHairline)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${rep.callsign} (${rep.mode}) · ${rep.name}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = radioColors.vfoPrimaryText)
                        val toneInfo = when {
                            rep.ctcssHz != null -> "Subtono ${rep.ctcssHz} Hz"
                            rep.colorCode != null -> "DMR CC${rep.colorCode}"
                            else -> "Directo"
                        }
                        Text(
                            String.format(java.util.Locale.US, "RX %.3f MHz (Shift %+.1f MHz) · %s", rep.rxFreqMhz, rep.txOffsetMhz, toneInfo),
                            style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp),
                            color = radioColors.vfoAccentCyan
                        )
                    }
                    OutlinedButton(onClick = { onTuneBeaconKhz(rep.rxFreqMhz * 1000.0) }) {
                        Text("CAT", fontSize = 11.sp)
                    }
                }
            }
        }

        item {
            Text("Balizas NCDXF / IARU en Vivo (Reloj UTC Offline)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = radioColors.vfoAccentCyan)
        }

        items(activeBeacons, key = { it.bandLabel }) { b ->
            Card(
                colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
                border = BorderStroke(1.dp, radioColors.borderHairline)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("${b.bandLabel} (${b.freqKhz} kHz) -> ${b.beacon.callsign}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = radioColors.vfoPrimaryText)
                        Text("${b.beacon.location} [${b.beacon.grid}] · quedan ${b.secondsRemainingInSlot}s", fontSize = 10.sp, color = radioColors.vfoPrimaryText.copy(alpha = 0.75f))
                    }
                    OutlinedButton(onClick = { onTuneBeaconKhz(b.freqKhz) }) {
                        Text("CAT", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun NearbyTacticalMapCanvas(
    nearby: List<NearbyReferenceMatch>,
    radiusKm: Double,
    selectedId: String?,
    onSelectPin: (NearbyReferenceMatch) -> Unit
) {
    val radioColors = LocalOmniRadioColors.current
    val labelPaint = remember(radioColors.vfoPrimaryText) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = radioColors.vfoPrimaryText.copy(alpha = 0.85f).toArgb()
            textSize = 20f
            typeface = android.graphics.Typeface.MONOSPACE
        }
    }

    Surface(
        color = radioColors.surfacePanel,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, radioColors.borderHairline),
        modifier = Modifier.fillMaxWidth().height(210.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(nearby, radiusKm) {
                    detectTapGestures { tap ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = minOf(size.width, size.height) / 2f - 18f
                        var closest: NearbyReferenceMatch? = null
                        var bestDist = 42f
                        for (m in nearby.take(40)) {
                            val norm = (m.distanceKm / radiusKm).coerceIn(0.0, 1.0).toFloat()
                            val rad = (m.bearingDeg - 90.0) * PI / 180.0
                            val px = cx + (r * norm * cos(rad)).toFloat()
                            val py = cy + (r * norm * sin(rad)).toFloat()
                            val d = hypot(tap.x - px, tap.y - py)
                            if (d < bestDist) {
                                bestDist = d
                                closest = m
                            }
                        }
                        closest?.let(onSelectPin)
                    }
                }
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = minOf(size.width, size.height) / 2f - 18f

            // Distance rings (33%, 66%, 100% of radiusKm)
            drawCircle(radioColors.vfoAccentCyan.copy(alpha = 0.45f), r, Offset(cx, cy), style = Stroke(1.5f))
            drawCircle(radioColors.borderHairline, r * 0.66f, Offset(cx, cy), style = Stroke(1f))
            drawCircle(radioColors.borderHairline, r * 0.33f, Offset(cx, cy), style = Stroke(1f))
            drawLine(radioColors.borderHairline, Offset(cx - r, cy), Offset(cx + r, cy), 1f)
            drawLine(radioColors.borderHairline, Offset(cx, cy - r), Offset(cx, cy + r), 1f)

            // QTH center dot
            drawCircle(radioColors.vfoAccentCyan, 6f, Offset(cx, cy))
            drawContext.canvas.nativeCanvas.drawText("N · ${radiusKm.toInt()}km", cx - 36f, cy - r - 4f, labelPaint)

            // Reference pins color-coded by program
            for (m in nearby.take(40)) {
                val norm = (m.distanceKm / radiusKm).coerceIn(0.0, 1.0).toFloat()
                val rad = (m.bearingDeg - 90.0) * PI / 180.0
                val px = cx + (r * norm * cos(rad)).toFloat()
                val py = cy + (r * norm * sin(rad)).toFloat()
                val pinColor = when (m.point.program) {
                    AwardProgram.POTA, AwardProgram.WWFF -> radioColors.rxGreen
                    AwardProgram.SOTA, AwardProgram.DVGE -> radioColors.txArmedAmber
                    AwardProgram.LLOTA, AwardProgram.FEA -> radioColors.vfoAccentCyan
                    AwardProgram.WWBOTA -> radioColors.txActiveRed
                    else -> radioColors.newDxccAccent
                }
                val isSel = m.point.id == selectedId
                drawCircle(pinColor, if (isSel) 10f else 7f, Offset(px, py))
                if (isSel || m.isCombo) {
                    drawContext.canvas.nativeCanvas.drawText(m.point.reference, px + 9f, py + 4f, labelPaint)
                }
            }
        }
    }
}

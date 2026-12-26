package org.ea2oy.omnishack.features.portable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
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
    val tileLoader = remember(context) { OsmTileCacheLoader(context) }

    var extraCatalog by remember { mutableStateOf<List<PortableReferencePoint>>(emptyList()) }
    LaunchedEffect(cacheFile) {
        val loaded = withContext(Dispatchers.IO) { importer.loadOfflineCache(cacheFile) }
        if (loaded.isNotEmpty()) extraCatalog = loaded
    }

    val fullCatalog = remember(extraCatalog) {
        (PortableReferenceFinder.builtInSpainSampleCatalog + extraCatalog).distinctBy { it.id }
    }

    var query by remember { mutableStateOf("") }
    var selectedProgram by remember { mutableStateOf<AwardProgram?>(null) }
    var radiusKm by remember { mutableDoubleStateOf(200.0) }
    var mapLayer by remember { mutableStateOf(PortableMapLayer.OSM_STANDARD) }
    var selectedPin by remember { mutableStateOf<NearbyReferenceMatch?>(null) }
    var selectedRepeater by remember { mutableStateOf<LocalRepeaterInfo?>(null) }
    var catalogStatus by remember { mutableStateOf("Catálogo offline activo: ${fullCatalog.size} referencias EA") }
    var exportedPreview by remember { mutableStateOf<String?>(null) }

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

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("¿Qué hay cerca de mí? — Mapa Real OSM y Buscador", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = radioColors.vfoAccentCyan)
            Text(catalogStatus, fontSize = 10.sp, color = radioColors.vfoPrimaryText.copy(alpha = 0.7f))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Buscar POTA, LLOTA, SOTA, DME, DVGE, DCE, DEFE, FEA...") },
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

            // Map Layer + Radius + Online POTA ES Importer
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                PortableMapLayer.entries.forEach { layer ->
                    FilterChip(
                        selected = mapLayer == layer,
                        onClick = { mapLayer = layer },
                        label = { Text(layer.label, fontSize = 10.sp, maxLines = 1, softWrap = false) }
                    )
                }
                listOf(50.0, 200.0, 500.0, 1000.0).forEach { r ->
                    FilterChip(
                        selected = radiusKm == r,
                        onClick = { radiusKm = r },
                        label = { Text("${r.toInt()} km", fontSize = 10.sp, maxLines = 1, softWrap = false) }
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
                    Text("↻ POTA ES", fontSize = 10.sp)
                }
            }
        }

        // REAL INTERACTIVE OPENSTREETMAP / OPENTOPOMAP / OFFLINE RADAR MAP
        item {
            if (mapLayer == PortableMapLayer.TACTICAL_RADAR) {
                NearbyTacticalMapCanvas(
                    nearby = nearby,
                    radiusKm = radiusKm,
                    selectedId = selectedPin?.point?.id,
                    onSelectPin = {
                        selectedPin = it
                        selectedRepeater = null
                    }
                )
            } else {
                OsmInteractiveMapCard(
                    userLat = pos.lat,
                    userLon = pos.lon,
                    radiusKm = radiusKm,
                    layer = mapLayer,
                    tileLoader = tileLoader,
                    nearby = nearby,
                    repeaters = PortableReferenceFinder.builtInSpainSampleRepeaters,
                    selectedPinId = selectedPin?.point?.id,
                    selectedRepeaterCall = selectedRepeater?.callsign,
                    onSelectPin = {
                        selectedPin = it
                        selectedRepeater = null
                    },
                    onSelectRepeater = {
                        selectedRepeater = it
                        selectedPin = null
                    }
                )
            }

            selectedPin?.let { pin ->
                Surface(
                    color = radioColors.surfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, radioColors.vfoAccentCyan),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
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

            selectedRepeater?.let { rep ->
                Surface(
                    color = radioColors.surfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, radioColors.txActiveRed),
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${rep.callsign} (${rep.mode}) · ${rep.name}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = radioColors.txActiveRed)
                            Text(
                                String.format(java.util.Locale.US, "RX %.3f MHz (Shift %+.1f MHz) · %s", rep.rxFreqMhz, rep.txOffsetMhz, rep.ctcssHz?.let { "CTCSS $it Hz" } ?: "DMR CC${rep.colorCode ?: 1}"),
                                fontSize = 10.sp,
                                color = radioColors.vfoPrimaryText
                            )
                        }
                        Button(onClick = { onTuneBeaconKhz(rep.rxFreqMhz * 1000.0) }) {
                            Text("CAT", fontSize = 11.sp)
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
            NcdxfLiveBeaconsSection(onTuneBeaconKhz = onTuneBeaconKhz)
        }
    }
}

/** Isolated 1-second UTC beacon ticker so the OSM map never recomposes every second! */
@Composable
private fun NcdxfLiveBeaconsSection(onTuneBeaconKhz: (Double) -> Unit) {
    val radioColors = LocalOmniRadioColors.current
    var nowUtcMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowUtcMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val activeBeacons = remember(nowUtcMs) { PropagationAndBeacons.activeBeaconsAtUtc(nowUtcMs) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Balizas NCDXF / IARU en Vivo (Reloj UTC Offline)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = radioColors.vfoAccentCyan)
        activeBeacons.forEach { b ->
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

/**
 * Real Interactive Slippy Map powered by free OpenStreetMap & OpenTopoMap tiles (EPSG:3857 Web Mercator)
 * with local disk caching for offline field use, drag-to-pan, zoom +/-, QTH re-center, and clickable
 * POTA / SOTA / LLOTA / DME / FM-DMR Repeater markers.
 */
@Composable
private fun OsmInteractiveMapCard(
    userLat: Double,
    userLon: Double,
    radiusKm: Double,
    layer: PortableMapLayer,
    tileLoader: OsmTileCacheLoader,
    nearby: List<NearbyReferenceMatch>,
    repeaters: List<LocalRepeaterInfo>,
    selectedPinId: String?,
    selectedRepeaterCall: String?,
    onSelectPin: (NearbyReferenceMatch) -> Unit,
    onSelectRepeater: (LocalRepeaterInfo) -> Unit
) {
    val radioColors = LocalOmniRadioColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tilePx = with(density) { 180.dp.toPx().toDouble() } // Crisp Retina-scaled tile size on phones & tablets

    var centerLat by remember(userLat, userLon) { mutableDoubleStateOf(userLat) }
    var centerLon by remember(userLat, userLon) { mutableDoubleStateOf(userLon) }
    var zoom by remember(radiusKm) { mutableIntStateOf(OsmMercatorMath.recommendedZoomForRadiusKm(radiusKm)) }
    var tileInvalidateTick by remember { mutableLongStateOf(0L) }

    val labelPx = with(density) { 10.sp.toPx() }
    val labelBgPaint = remember(labelPx) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(210, 12, 20, 34)
        }
    }
    val labelTextPaint = remember(labelPx) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = labelPx
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
        }
    }

    Surface(
        color = Color(0xFF132234),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, radioColors.vfoAccentCyan.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth().height(290.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(zoom, layer) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val (cxTile, cyTile) = OsmMercatorMath.latLonToTileDouble(centerLat, centerLon, zoom)
                            val newTileX = cxTile - (dragAmount.x / tilePx)
                            val newTileY = cyTile - (dragAmount.y / tilePx)
                            val (nLat, nLon) = OsmMercatorMath.tileDoubleToLatLon(newTileX, newTileY, zoom)
                            centerLat = nLat
                            centerLon = nLon
                        }
                    }
                    .pointerInput(nearby, repeaters, zoom, centerLat, centerLon) {
                        detectTapGestures { tap ->
                            val (cxTile, cyTile) = OsmMercatorMath.latLonToTileDouble(centerLat, centerLon, zoom)
                            val halfW = size.width / 2.0
                            val halfH = size.height / 2.0

                            var bestDist = 48.0
                            var bestRef: NearbyReferenceMatch? = null
                            var bestRep: LocalRepeaterInfo? = null

                            for (m in nearby.take(80)) {
                                val (tx, ty) = OsmMercatorMath.latLonToTileDouble(m.point.lat, m.point.lon, zoom)
                                val sx = halfW + (tx - cxTile) * tilePx
                                val sy = halfH + (ty - cyTile) * tilePx
                                val d = hypot(tap.x - sx, tap.y - sy)
                                if (d < bestDist) {
                                    bestDist = d
                                    bestRef = m
                                    bestRep = null
                                }
                            }
                            for (rep in repeaters) {
                                val (tx, ty) = OsmMercatorMath.latLonToTileDouble(rep.lat, rep.lon, zoom)
                                val sx = halfW + (tx - cxTile) * tilePx
                                val sy = halfH + (ty - cyTile) * tilePx
                                val d = hypot(tap.x - sx, tap.y - sy)
                                if (d < bestDist) {
                                    bestDist = d
                                    bestRep = rep
                                    bestRef = null
                                }
                            }
                            bestRef?.let(onSelectPin)
                            bestRep?.let(onSelectRepeater)
                        }
                    }
            ) {
                @Suppress("UNUSED_VARIABLE")
                val tick = tileInvalidateTick
                val (cxTile, cyTile) = OsmMercatorMath.latLonToTileDouble(centerLat, centerLon, zoom)
                val halfW = size.width / 2.0
                val halfH = size.height / 2.0

                val minTx = floor(cxTile - halfW / tilePx).toInt()
                val maxTx = ceil(cxTile + halfW / tilePx).toInt()
                val minTy = floor(cyTile - halfH / tilePx).toInt()
                val maxTy = ceil(cyTile + halfH / tilePx).toInt()

                // 1) Render Slippy Map Tiles (OSM / OpenTopoMap)
                for (ty in minTy..maxTy) {
                    if (!OsmMercatorMath.isValidTileY(ty, zoom)) continue
                    for (tx in minTx..maxTx) {
                        val left = (halfW + (tx - cxTile) * tilePx).roundToInt()
                        val top = (halfH + (ty - cyTile) * tilePx).roundToInt()
                        val sz = tilePx.roundToInt() + 1
                        val bmp = tileLoader.getCachedOrRequest(layer, zoom, tx, ty, scope) {
                            tileInvalidateTick++
                        }
                        if (bmp != null) {
                            drawImage(
                                image = bmp.asImageBitmap(),
                                dstOffset = IntOffset(left, top),
                                dstSize = IntSize(sz, sz)
                            )
                        } else {
                            // Clean subtle cartographic grid while tile loads or offline
                            drawRect(
                                color = Color(0xFF192B40),
                                topLeft = Offset(left.toFloat(), top.toFloat()),
                                size = androidx.compose.ui.geometry.Size(sz.toFloat(), sz.toFloat())
                            )
                            drawRect(
                                color = Color(0xFF284260),
                                topLeft = Offset(left.toFloat(), top.toFloat()),
                                size = androidx.compose.ui.geometry.Size(sz.toFloat(), sz.toFloat()),
                                style = Stroke(1f)
                            )
                        }
                    }
                }

                // 2) Draw Operator QTH Beacon
                val (uxTile, uyTile) = OsmMercatorMath.latLonToTileDouble(userLat, userLon, zoom)
                val ux = (halfW + (uxTile - cxTile) * tilePx).toFloat()
                val uy = (halfH + (uyTile - cyTile) * tilePx).toFloat()
                drawCircle(Color(0x5500B8D4), 20f, Offset(ux, uy))
                drawCircle(Color.White, 10f, Offset(ux, uy))
                drawCircle(Color(0xFF0091EA), 7f, Offset(ux, uy))

                // 3) Draw Nearby Portable References (POTA/SOTA/LLOTA/DME...)
                val nc = drawContext.canvas.nativeCanvas
                for (m in nearby.take(80)) {
                    val (tx, ty) = OsmMercatorMath.latLonToTileDouble(m.point.lat, m.point.lon, zoom)
                    val px = (halfW + (tx - cxTile) * tilePx).toFloat()
                    val py = (halfH + (ty - cyTile) * tilePx).toFloat()
                    if (px < -24f || px > size.width + 24f || py < -24f || py > size.height + 24f) continue

                    val pinColor = when (m.point.program) {
                        AwardProgram.POTA, AwardProgram.WWFF -> Color(0xFF16A34A)
                        AwardProgram.SOTA, AwardProgram.DVGE -> Color(0xFFEA580C)
                        AwardProgram.LLOTA, AwardProgram.FEA -> Color(0xFF0284C7)
                        AwardProgram.WWBOTA -> Color(0xFFDC2626)
                        else -> Color(0xFF9333EA)
                    }
                    val isSel = m.point.id == selectedPinId
                    val r = if (isSel) 13f else 9f
                    drawCircle(Color.Black.copy(alpha = 0.45f), r + 2.5f, Offset(px + 1.5f, py + 1.5f))
                    drawCircle(Color.White, r + 2f, Offset(px, py))
                    drawCircle(pinColor, r, Offset(px, py))

                    if (isSel || zoom >= 8) {
                        val txt = m.point.reference
                        val tw = labelTextPaint.measureText(txt)
                        val bx = px + r + 4f
                        val by = py - labelPx * 0.6f
                        nc.drawRoundRect(bx - 4f, by - 4f, bx + tw + 4f, by + labelPx + 4f, 6f, 6f, labelBgPaint)
                        nc.drawText(txt, bx, by + labelPx - 1f, labelTextPaint)
                    }
                }

                // 4) Draw Nearby FM / DMR Repeaters (Crimson Marker with R badge)
                for (rep in repeaters) {
                    val (tx, ty) = OsmMercatorMath.latLonToTileDouble(rep.lat, rep.lon, zoom)
                    val px = (halfW + (tx - cxTile) * tilePx).toFloat()
                    val py = (halfH + (ty - cyTile) * tilePx).toFloat()
                    if (px < -24f || px > size.width + 24f || py < -24f || py > size.height + 24f) continue
                    val isSel = rep.callsign == selectedRepeaterCall
                    val r = if (isSel) 12f else 8.5f
                    drawCircle(Color.White, r + 2f, Offset(px, py))
                    drawCircle(Color(0xFFDC2626), r, Offset(px, py))
                    if (isSel || zoom >= 8) {
                        val tw = labelTextPaint.measureText(rep.callsign)
                        val bx = px + r + 4f
                        val by = py - labelPx * 0.6f
                        nc.drawRoundRect(bx - 4f, by - 4f, bx + tw + 4f, by + labelPx + 4f, 6f, 6f, labelBgPaint)
                        nc.drawText(rep.callsign, bx, by + labelPx - 1f, labelTextPaint)
                    }
                }
            }

            // Zoom + / - / Center QTH Overlay Controls (top-right)
            Column(
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MapControlChip("+") { zoom = (zoom + 1).coerceAtMost(layer.maxZoom) }
                MapControlChip("−") { zoom = (zoom - 1).coerceAtLeast(4) }
                MapControlChip("◎") {
                    centerLat = userLat
                    centerLon = userLon
                    zoom = OsmMercatorMath.recommendedZoomForRadiusKm(radiusKm)
                }
            }

            // Legend Pill (top-left)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .background(Color(0xCC0B1320), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("●POTA", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4ADE80))
                Text("●SOTA", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFB923C))
                Text("●LLOTA", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8))
                Text("●REP", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF87171))
            }

            // OSM Attribution Pill (bottom-right, required by OSM Tile Usage Policy)
            Text(
                text = "${layer.attribution} · z$zoom",
                fontSize = 8.sp,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .background(Color(0xBB0B1320), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun MapControlChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = Color(0xDD0F1B2D),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, Color(0x9938BDF8)),
        modifier = Modifier.size(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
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
    val density = LocalDensity.current
    val labelPx = with(density) { 9.5.sp.toPx() }
    val labelPaint = remember(radioColors.vfoPrimaryText, labelPx) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = radioColors.vfoPrimaryText.copy(alpha = 0.85f).toArgb()
            textSize = labelPx
            typeface = android.graphics.Typeface.MONOSPACE
        }
    }

    Surface(
        color = radioColors.surfacePanel,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, radioColors.borderHairline),
        modifier = Modifier.fillMaxWidth().height(230.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(nearby, radiusKm) {
                    detectTapGestures { tap ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = minOf(size.width, size.height) / 2f - 24f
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
            val r = minOf(size.width, size.height) / 2f - 24f

            drawCircle(radioColors.vfoAccentCyan.copy(alpha = 0.45f), r, Offset(cx, cy), style = Stroke(1.5f))
            drawCircle(radioColors.borderHairline, r * 0.66f, Offset(cx, cy), style = Stroke(1f))
            drawCircle(radioColors.borderHairline, r * 0.33f, Offset(cx, cy), style = Stroke(1f))
            drawLine(radioColors.borderHairline, Offset(cx - r, cy), Offset(cx + r, cy), 1f)
            drawLine(radioColors.borderHairline, Offset(cx, cy - r), Offset(cx, cy + r), 1f)

            drawCircle(radioColors.vfoAccentCyan, 6f, Offset(cx, cy))
            drawContext.canvas.nativeCanvas.drawText("N · ${radiusKm.toInt()}km", cx - 36f, cy - r - 6f, labelPaint)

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

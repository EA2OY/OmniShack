package org.ea2oy.omnishack.features.portable

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.ea2oy.omnishack.core.awards.AwardProgram
import org.ea2oy.omnishack.core.awards.MaidenheadGrid

@Composable
fun PortableAndPropagationScreen(
    myGrid: String,
    onOpenNavigationUri: (String) -> Unit,
    onTuneBeaconKhz: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedProgram by remember { mutableStateOf<AwardProgram?>(null) }
    var nowUtcMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var exportedPreview by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            nowUtcMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val pos = remember(myGrid) { MaidenheadGrid.toLatLon(myGrid) ?: MaidenheadGrid.toLatLon("IN92")!! }
    val nearby = remember(pos, query, selectedProgram) {
        PortableReferenceFinder.findNearby(
            userLat = pos.lat,
            userLon = pos.lon,
            maxRadiusKm = 300.0,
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
            Text("Buscador Offline de Referencias (¿Qué hay cerca de mí?)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Buscar POTA, LLOTA, SOTA, DME, DEFE, FEA, WWBOTA...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(selected = selectedProgram == null, onClick = { selectedProgram = null }, label = { Text("Todos", fontSize = 10.sp) })
                listOf(AwardProgram.POTA, AwardProgram.LLOTA, AwardProgram.SOTA, AwardProgram.WWFF, AwardProgram.FEA, AwardProgram.DME, AwardProgram.DEFE, AwardProgram.WWBOTA).forEach { prog ->
                    FilterChip(
                        selected = selectedProgram == prog,
                        onClick = { selectedProgram = if (selectedProgram == prog) null else prog },
                        label = { Text(prog.shortCode, fontSize = 10.sp) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { exportedPreview = PortableReferenceFinder.exportGpxWaypoints(nearby.map { it.point }).take(420) }) {
                    Text("Exportar GPX", fontSize = 11.sp)
                }
                OutlinedButton(onClick = { exportedPreview = PortableReferenceFinder.exportRepeatersToChirpCsv(PortableReferenceFinder.builtInSpainSampleRepeaters).take(420) }) {
                    Text("Repetidores CHIRP CSV", fontSize = 11.sp)
                }
            }
            exportedPreview?.let {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Text(it, fontFamily = FontFamily.Monospace, fontSize = 9.sp, modifier = Modifier.padding(8.dp))
                }
            }
        }

        items(nearby, key = { it.point.id }) { m ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${m.point.program.shortCode} ${m.point.reference}${if (m.isCombo) "  ★ COMBO ${m.comboLabel}" else ""}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (m.isCombo) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurface
                        )
                        Text("${m.point.name} (${m.point.altitudeMeters} m)", fontSize = 11.sp)
                        Text("${m.distanceKm.toInt()} km · ${m.bearingDeg.toInt()}° · ${m.point.provinceOrRegion}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick = { onOpenNavigationUri(PortableReferenceFinder.buildAndroidNavigationGeoUri(m.point)) }) {
                        Text("Navegar", fontSize = 11.sp)
                    }
                }
            }
        }

        item {
            Text("Balizas NCDXF / IARU en Vivo (Reloj UTC Offline)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }

        items(activeBeacons, key = { it.bandLabel }) { b ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("${b.bandLabel} (${b.freqKhz} kHz) -> ${b.beacon.callsign}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("${b.beacon.location} [${b.beacon.grid}] · quedan ${b.secondsRemainingInSlot}s", fontSize = 10.sp)
                    }
                    OutlinedButton(onClick = { onTuneBeaconKhz(b.freqKhz) }) {
                        Text("CAT", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

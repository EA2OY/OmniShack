package org.ea2oy.omnishack.features.help

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ea2oy.omnishack.core.model.AudioLevelTelemetry
import org.ea2oy.omnishack.core.model.ClockStatus
import org.ea2oy.omnishack.core.model.HealthLevel
import org.ea2oy.omnishack.core.model.RigTelemetry

@Composable
fun OfflineHelpAndDoctorScreen(
    clockStatus: ClockStatus,
    audioTelemetry: AudioLevelTelemetry,
    rigTelemetry: RigTelemetry,
    onResyncClock: () -> Unit,
    onRunTunePulse: () -> Unit,
    onStartSimulatorMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    val tabs = listOf("Doctor", "Emisoras", "Problemas", "Glosario")

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                )
            }
        }

        if (selectedTab != 0) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Buscar en el manual técnico offline") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        when (selectedTab) {
            0 -> StationDoctorTab(
                clockStatus = clockStatus,
                audioTelemetry = audioTelemetry,
                rigTelemetry = rigTelemetry,
                onResyncClock = onResyncClock,
                onRunTunePulse = onRunTunePulse,
                onStartSimulatorMode = onStartSimulatorMode
            )
            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val filtered = OfflineHelpCatalog.radioMenuCards.filter {
                    searchQuery.isBlank() || it.title.contains(searchQuery, true) || it.tips.contains(searchQuery, true)
                }
                items(filtered) { card ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(card.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(card.connectionType, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            card.criticalMenus.forEach { m ->
                                Text("• $m", fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("Consejo: ${card.tips}", fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val filtered = OfflineHelpCatalog.troubleshooting.filter {
                    searchQuery.isBlank() || it.symptom.contains(searchQuery, true)
                }
                items(filtered) { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(item.symptom, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.height(4.dp))
                            item.stepByStepFix.forEachIndexed { idx, step ->
                                Text("${idx + 1}. $step", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
            3 -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filtered = OfflineHelpCatalog.glossary.filter {
                    searchQuery.isBlank() || it.term.contains(searchQuery, true) || it.shortExplanation.contains(searchQuery, true)
                }
                items(filtered) { g ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(10.dp)) {
                            Text(g.term, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(g.shortExplanation, fontSize = 12.sp)
                            Text("Práctica: ${g.practicalTip}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StationDoctorTab(
    clockStatus: ClockStatus,
    audioTelemetry: AudioLevelTelemetry,
    rigTelemetry: RigTelemetry,
    onResyncClock: () -> Unit,
    onRunTunePulse: () -> Unit,
    onStartSimulatorMode: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                "Doctor de Estación — Verificación previa a TX",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Comprueba reloj UTC, audio Oboe y control CAT antes de transmitir. Operativo sin conexión a red.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            DoctorCheckRow(
                title = "1. Reloj UTC (< 50 ms FT2 · < 400 ms FT8)",
                status = clockStatus.badgeText,
                level = clockStatus.healthFor(400),
                hint = "Prioridad GNSS en portable; respaldo SNTP multi-muestra con red."
            )
        }
        item {
            val audioOk = audioTelemetry.rxStreamActive && !audioTelemetry.rxClipping && audioTelemetry.rxRmsDbfs > -75f
            DoctorCheckRow(
                title = "2. Audio Oboe 48 kHz (${audioTelemetry.activeInputPreset})",
                status = if (audioTelemetry.rxStreamActive) "RX ${audioTelemetry.rxRmsDbfs.toInt()} dBFS · XRuns ${audioTelemetry.rxXRunCount}" else "Entrada RX detenida",
                level = if (audioTelemetry.rxClipping) HealthLevel.ERROR else if (audioOk) HealthLevel.OK else HealthLevel.WARN,
                hint = if (audioTelemetry.otherAppPlaybackWarning) "Aviso: otra aplicación reproduce audio en el sistema." else "Sin recorte. Alertas de interfaz aisladas del bus TX."
            )
        }
        item {
            DoctorCheckRow(
                title = "3. Control CAT y verificación de banda/modo",
                status = if (rigTelemetry.connected) "${rigTelemetry.rigName} · ${rigTelemetry.frequencyHz / 1000} kHz (${rigTelemetry.modulation})" else "Sin conexión CAT",
                level = when {
                    rigTelemetry.bandWarning != null -> HealthLevel.ERROR
                    rigTelemetry.connected -> HealthLevel.OK
                    else -> HealthLevel.WARN
                },
                hint = rigTelemetry.bandWarning ?: "Tecla física Volumen Abajo: corta el PTT de inmediato."
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onResyncClock, modifier = Modifier.weight(1f)) {
                    Text("Sync NTP/GNSS", fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
                OutlinedButton(onClick = onRunTunePulse, modifier = Modifier.weight(1f)) {
                    Text("Pulso TUNE 1 s", fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onStartSimulatorMode, modifier = Modifier.fillMaxWidth()) {
                Text("Activar modo simulador (sin equipo)")
            }
        }
    }
}

@Composable
private fun DoctorCheckRow(
    title: String,
    status: String,
    level: HealthLevel,
    hint: String
) {
    val badgeColor = when (level) {
        HealthLevel.OK -> Color(0xFF22C55E)
        HealthLevel.WARN -> Color(0xFFF59E0B)
        HealthLevel.ERROR -> Color(0xFFEF4444)
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(status, color = badgeColor, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(hint, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

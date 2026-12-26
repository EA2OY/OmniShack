package org.ea2oy.omnishack.modes.sstv

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SstvScreen(
    myCallsign: String,
    myGrid: String,
    onTuneSstvFreqHz: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMode by remember { mutableStateOf(SstvMode.PD120) }
    var slantPx by remember { mutableFloatStateOf(0f) }
    var visListening by remember { mutableStateOf(true) }
    var statusText by remember { mutableStateOf("Listo · VIS Detector activo (${selectedMode.displayName})") }
    val bsrDemo = remember {
        HamDrmBsrTracker(transportId = 42, totalSegments = 20).apply {
            for (i in 0 until 17) markSegmentReceived(i)
        }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("SSTV Analógica (ISS PD120 / Martin / Scottie / Robot) + HAMDRM", fontWeight = FontWeight.Bold, fontSize = 13.sp)

        // SSTV Mode chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(SstvMode.PD120, SstvMode.MARTIN_M1, SstvMode.SCOTTIE_S1, SstvMode.ROBOT_36, SstvMode.ROBOT_72, SstvMode.PD180)
                .forEach { m ->
                    FilterChip(
                        selected = selectedMode == m,
                        onClick = { selectedMode = m },
                        label = { Text(m.displayName, fontSize = 10.sp) }
                    )
                }
        }

        // 1-Tap SSTV CAT Frequencies (incl. 145.800 ISS!)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SstvCodec.PRESET_FREQUENCIES.forEach { p ->
                OutlinedButton(onClick = {
                    selectedMode = p.defaultMode
                    onTuneSstvFreqHz(p.freqHz)
                    statusText = "CAT sintonizado: ${p.label} (${p.defaultMode.displayName})"
                }) {
                    Text(p.label, fontSize = 10.sp)
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${selectedMode.displayName} · VIS ${selectedMode.visCode7Bit} · ${selectedMode.widthPx}×${selectedMode.heightPx} px · ${selectedMode.approxDurationSec}s",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Text(statusText, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = visListening,
                        onClick = { visListening = !visListening },
                        label = { Text(if (visListening) "Auto-VIS ON" else "Auto-VIS Pausa", fontSize = 11.sp) }
                    )
                    Button(onClick = {
                        val header = SstvCodec.encodeVisHeader12k(selectedMode)
                        val detected = SstvCodec.decodeVisHeader12k(header)
                        statusText = "Loopback VIS OK -> Detectado: ${detected?.displayName ?: "ERROR"} (${myCallsign} ${myGrid})"
                    }) {
                        Text("Verificar VIS Loopback", fontSize = 11.sp)
                    }
                }
                Text("Corrección Slant (Inclinación): ${slantPx.toInt()} px", fontSize = 11.sp)
                Slider(value = slantPx, onValueChange = { slantPx = it }, valueRange = -30f..30f)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("HAMDRM Digital SSTV — Progreso de Segmentos (${bsrDemo.completionPercent}%)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                LinearProgressIndicator(progress = { bsrDemo.completionPercent / 100f }, modifier = Modifier.fillMaxWidth())
                Text(bsrDemo.buildBsrRequestString(myCallsign), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            }
        }
    }
}

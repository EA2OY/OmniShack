package org.ea2oy.omnishack.features.qsl

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ea2oy.omnishack.core.awards.CtyDatDatabase
import org.ea2oy.omnishack.core.model.QsoRecord

@Composable
fun QslManagerScreen(
    myCallsign: String,
    myGrid: String,
    qsos: List<QsoRecord>,
    ctyDb: CtyDatDatabase?,
    onExportSingleCardPdf: (QslCardSpec, List<QsoRecord>) -> String,
    onExportA4ImpositionPdf: (QslCardSpec, List<QsoRecord>) -> String,
    modifier: Modifier = Modifier
) {
    var selectedPreset by remember { mutableStateOf(QslTemplatePreset.CLASSIC_DX) }
    var selectedLabelTemplate by remember { mutableStateOf(QslLabelAndThermalEngine.APLI_01273) }
    var startLabelIndex by remember { mutableIntStateOf(1) }
    var lastActionStatus by remember { mutableStateOf<String?>(null) }

    val spec = remember(myCallsign, myGrid, selectedPreset) {
        QslCardSpec(myCallsign = myCallsign, myGrid = myGrid, preset = selectedPreset)
    }
    val bureauPackets = remember(qsos, ctyDb) { QslBureauAndSwlManager.sortForBureau(qsos, ctyDb) }
    val placedLabels = remember(qsos, selectedLabelTemplate, startLabelIndex) {
        QslLabelAndThermalEngine.layoutLabels(qsos, selectedLabelTemplate, startLabelIndex)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("QSL Manager, Diseñador 140×90 mm y Bureaux IARU/URE", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(
                "Geometría exacta ${spec.widthMm.toInt()}×${spec.heightMm.toInt()} mm · ${spec.pixelWidth}×${spec.pixelHeight} px @ 300 DPI · QR Vectorial",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QslTemplatePreset.entries.take(3).forEach { p ->
                    FilterChip(
                        selected = selectedPreset == p,
                        onClick = { selectedPreset = p },
                        label = { Text(p.name.take(10), fontSize = 10.sp) }
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { lastActionStatus = onExportSingleCardPdf(spec, qsos.take(4)) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("PDF 140×90 mm", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { lastActionStatus = onExportA4ImpositionPdf(spec, qsos) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("A4 2×2 Guillo.", fontSize = 12.sp)
                }
            }
            lastActionStatus?.let {
                Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Etiquetas A4 Europeas (${selectedLabelTemplate.name})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QslLabelAndThermalEngine.builtInEuropeanTemplates.take(3).forEach { tpl ->
                            FilterChip(
                                selected = selectedLabelTemplate.id == tpl.id,
                                onClick = { selectedLabelTemplate = tpl },
                                label = { Text(tpl.id.uppercase(), fontSize = 10.sp) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { startLabelIndex = (startLabelIndex - 1).coerceAtLeast(1) }) { Text("-1") }
                        Text("Etiqueta inicial #$startLabelIndex / ${selectedLabelTemplate.labelsPerPage} · ${placedLabels.size} etiquetas listas", fontSize = 11.sp)
                        OutlinedButton(onClick = { startLabelIndex = (startLabelIndex + 1).coerceAtMost(selectedLabelTemplate.labelsPerPage) }) { Text("+1") }
                    }
                }
            }
        }

        item {
            Text("Clasificación Bureau IARU / URE / QDURE (${bureauPackets.size} paquetes)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }

        items(bureauPackets, key = { "${it.routeCategory}_${it.bureauPrefix}" }) { pkt ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                    Text("${pkt.bureauPrefix} — ${pkt.countryName} (${pkt.cards.size} QSLs)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(
                        "${pkt.routeCategory.label} · ${pkt.cards.joinToString { it.routingCallsign }}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

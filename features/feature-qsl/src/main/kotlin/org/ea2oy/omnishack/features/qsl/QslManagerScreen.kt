package org.ea2oy.omnishack.features.qsl

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ea2oy.omnishack.core.awards.CtyDatDatabase
import org.ea2oy.omnishack.core.model.QsoRecord
import org.ea2oy.omnishack.core.ui.LocalOmniRadioColors
import org.ea2oy.omnishack.core.ui.OmniHaptics
import org.ea2oy.omnishack.core.ui.OmniInstrumentTextStyles

/**
 * Upgraded QSL Manager & Designer (Carbon HMI §5.6):
 * - Live WYSIWYG 140×90 mm QSL Card Preview with real ZXing vector QR matrix!
 * - Interactive clickable A4 Label Sheet Grid Picker (tap any cell #1..#24 visually!)
 * - IARU / URE / QDURE Bureau Sorter with QSL_VIA awareness
 */
@Composable
fun QslManagerScreen(
    myCallsign: String,
    myGrid: String,
    qsos: List<QsoRecord>,
    ctyDb: CtyDatDatabase?,
    onExportSingleCardPdf: (QslCardSpec, List<QsoRecord>, Boolean) -> String,
    onExportA4ImpositionPdf: (QslCardSpec, List<QsoRecord>, Boolean) -> String,
    onExportA4LabelsPdf: (List<PlacedQslLabel>, A4LabelSheetTemplate, Boolean) -> String = { _, _, _ -> "PDF etiquetas generado" },
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
    val view = LocalView.current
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
        modifier = modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("QSL Manager, Diseñador 140×90 mm y Bureaux IARU/URE", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = radioColors.vfoPrimaryText)
            Text(
                "Geometría exacta ${spec.widthMm.toInt()}×${spec.heightMm.toInt()} mm · ${spec.pixelWidth}×${spec.pixelHeight} px @ 300 DPI · QR Vectorial",
                style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp),
                color = radioColors.vfoAccentCyan
            )
        }

        // Live WYSIWYG 140×90 mm QSL Card Preview with Vector QR!
        item {
            QslCardPreviewCanvas(spec = spec, sampleQso = qsos.firstOrNull())
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QslTemplatePreset.entries.forEach { p ->
                    FilterChip(
                        selected = selectedPreset == p,
                        onClick = { selectedPreset = p },
                        label = { Text(p.name.substringBefore('_'), fontSize = 10.sp, maxLines = 1, softWrap = false) }
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = {
                        OmniHaptics.confirm(view)
                        lastActionStatus = onExportSingleCardPdf(spec, qsos.take(4), false)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("PDF 140×90", fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = {
                        OmniHaptics.confirm(view)
                        lastActionStatus = onExportSingleCardPdf(spec, qsos.take(4), true)
                    },
                    modifier = Modifier.weight(0.9f)
                ) {
                    Text("Imprimir", fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = {
                        OmniHaptics.confirm(view)
                        lastActionStatus = onExportA4ImpositionPdf(spec, qsos, true)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("A4 2×2", fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
            }
            lastActionStatus?.let {
                Text(it, fontSize = 11.sp, color = radioColors.rxGreen)
            }
        }

        // Interactive Clickable A4 Label Sheet Grid Picker!
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
                border = BorderStroke(1.dp, radioColors.borderHairline)
            ) {
                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Etiquetas A4 Europeas (${selectedLabelTemplate.name})", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = radioColors.vfoPrimaryText)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QslLabelAndThermalEngine.builtInEuropeanTemplates.take(4).forEach { tpl ->
                            FilterChip(
                                selected = selectedLabelTemplate.id == tpl.id,
                                onClick = {
                                    selectedLabelTemplate = tpl
                                    startLabelIndex = startLabelIndex.coerceAtMost(tpl.labelsPerPage)
                                },
                                label = { Text(tpl.id.uppercase(), fontSize = 9.sp, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    Text(
                        "Toca la etiqueta donde empezar a imprimir (#$startLabelIndex / ${selectedLabelTemplate.labelsPerPage} · ${placedLabels.size} etiquetas en cola):",
                        fontSize = 11.sp,
                        color = radioColors.vfoAccentCyan
                    )
                    InteractiveLabelSheetPicker(
                        template = selectedLabelTemplate,
                        startSlot1Based = startLabelIndex,
                        usedCount = placedLabels.size,
                        onPickStartSlot = {
                            OmniHaptics.tick(view)
                            startLabelIndex = it
                        }
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                OmniHaptics.confirm(view)
                                lastActionStatus = onExportA4LabelsPdf(placedLabels, selectedLabelTemplate, true)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Imprimir Etiquetas A4", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                OmniHaptics.confirm(view)
                                lastActionStatus = onExportA4LabelsPdf(placedLabels, selectedLabelTemplate, false)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Compartir PDF A4", fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        item {
            Text("Clasificación Bureau IARU / URE / QDURE (${bureauPackets.size} paquetes)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = radioColors.vfoPrimaryText)
        }

        items(bureauPackets, key = { "${it.routeCategory}_${it.bureauPrefix}" }) { pkt ->
            Card(
                colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
                border = BorderStroke(1.dp, radioColors.borderHairline)
            ) {
                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                    Text("${pkt.bureauPrefix} — ${pkt.countryName} (${pkt.cards.size} QSLs)", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = radioColors.vfoPrimaryText)
                    Text(
                        "${pkt.routeCategory.label} · ${pkt.cards.joinToString { it.routingCallsign }}",
                        fontSize = 11.sp,
                        color = radioColors.vfoPrimaryText.copy(alpha = 0.72f)
                    )
                }
            }
        }
    }
}

@Composable
private fun QslCardPreviewCanvas(
    spec: QslCardSpec,
    sampleQso: QsoRecord?
) {
    val qrPayload = remember(spec, sampleQso) {
        if (sampleQso != null) {
            QslCardRenderer.buildQslQrPayload(spec, sampleQso)
        } else {
            "https://www.qrz.com/db/${spec.myCallsign}"
        }
    }
    val qrMatrix = remember(qrPayload) { QslCardRenderer.generateVectorQr(qrPayload) }
    val headerBg = when (spec.preset) {
        QslTemplatePreset.CLASSIC_DX -> Color(0xFF0F2942)
        QslTemplatePreset.PORTABLE_FIELD_10S -> Color(0xFF14532D)
        QslTemplatePreset.SATELLITE_QO100 -> Color(0xFF1E1B4B)
        QslTemplatePreset.SWL_REPORT -> Color(0xFF3F2E1A)
    }

    val titlePaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 46f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
        }
    }
    val subPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(186, 230, 253)
            textSize = 22f
            typeface = android.graphics.Typeface.MONOSPACE
        }
    }
    val bodyPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(15, 23, 42)
            textSize = 22f
            typeface = android.graphics.Typeface.MONOSPACE
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, LocalOmniRadioColors.current.vfoAccentCyan),
        color = Color(0xFFF8FAFC),
        modifier = Modifier.fillMaxWidth().aspectRatio(140f / 90f)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val scale = size.width / 140f // Proportional to 140x90 mm card on ANY DPI/tablet!
            titlePaint.textSize = (8.5f * scale).coerceIn(18f, 96f)
            subPaint.textSize = (3.8f * scale).coerceIn(10f, 44f)
            bodyPaint.textSize = (3.6f * scale).coerceIn(10f, 40f)
            val padX = 5f * scale

            val headerH = size.height * 0.34f
            drawRect(headerBg, Offset.Zero, Size(size.width, headerH))
            val nc = drawContext.canvas.nativeCanvas
            nc.drawText(spec.myCallsign, padX, headerH * 0.56f, titlePaint)
            nc.drawText("GRID ${spec.myGrid} · ${spec.myQth} · ${spec.preset.displayName}", padX, headerH * 0.86f, subPaint)

            // Confirming QSO table preview
            val q = sampleQso
            val tableTop = headerH + 6.5f * scale
            val lineStep = 6.2f * scale
            nc.drawText("CONFIRMING QSO WITH: ${q?.call ?: "DX1DEMO"}", padX, tableTop, bodyPaint)
            nc.drawText(
                "DATE: ${q?.qsoDate ?: "20261226"}  UTC: ${q?.timeOn ?: "1200Z"}  BAND: ${q?.band ?: "20m"}",
                padX,
                tableTop + lineStep,
                bodyPaint
            )
            nc.drawText(
                "MODE: ${q?.submode ?: q?.mode ?: "FT8"}  RST: ${q?.rstSent ?: "-08"}  RIG: ${spec.myRigAndAntenna.take(20)}",
                padX,
                tableTop + lineStep * 2f,
                bodyPaint
            )
            nc.drawText(spec.footerNote, padX, size.height - 4.5f * scale, bodyPaint)

            // Crisp Vector ZXing QR Code bottom-right
            val qrPx = size.height * 0.44f
            val qrLeft = size.width - qrPx - 20f
            val qrTop = size.height - qrPx - 20f
            val cell = qrPx / qrMatrix.size
            for (y in 0 until qrMatrix.size) {
                for (x in 0 until qrMatrix.size) {
                    if (qrMatrix.isDark(x, y)) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(qrLeft + x * cell, qrTop + y * cell),
                            size = Size(cell + 0.5f, cell + 0.5f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveLabelSheetPicker(
    template: A4LabelSheetTemplate,
    startSlot1Based: Int,
    usedCount: Int,
    onPickStartSlot: (Int) -> Unit
) {
    val radioColors = LocalOmniRadioColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(radioColors.bgCanvas, RoundedCornerShape(8.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        for (r in 0 until template.rows) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (c in 0 until template.columns) {
                    val slot = r * template.columns + c + 1
                    val isStart = slot == startSlot1Based
                    val isSkipped = slot < startSlot1Based
                    val isWillPrint = slot >= startSlot1Based && slot < startSlot1Based + usedCount.coerceAtLeast(1)
                    val bg = when {
                        isStart -> radioColors.vfoAccentCyan
                        isWillPrint -> radioColors.rxGreen.copy(alpha = 0.35f)
                        isSkipped -> radioColors.surfaceElevated.copy(alpha = 0.35f)
                        else -> radioColors.surfaceElevated
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .background(bg, RoundedCornerShape(4.dp))
                            .clickable { onPickStartSlot(slot) }
                    ) {
                        Text(
                            text = "#$slot",
                            fontSize = 9.sp,
                            fontWeight = if (isStart) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isStart) Color.Black else radioColors.vfoPrimaryText.copy(alpha = if (isSkipped) 0.4f else 0.9f)
                        )
                    }
                }
            }
        }
    }
}

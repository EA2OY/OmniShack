package org.ea2oy.omnishack.modes.sstv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ea2oy.omnishack.core.ui.LocalOmniRadioColors
import org.ea2oy.omnishack.core.ui.OmniInstrumentTextStyles

@Composable
fun SstvScreen(
    myCallsign: String,
    myGrid: String,
    onTuneSstvFreqHz: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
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
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("SSTV Monitor 4:3 (ISS PD120 / Martin / Scottie / Robot) + HAMDRM", style = OmniInstrumentTextStyles.microLabel, color = radioColors.vfoAccentCyan)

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

        // 4:3 Live SSTV Scanline Monitor Canvas with Interactive Slant Alignment Guides!
        SstvScanlineCanvas(
            mode = selectedMode,
            myCallsign = myCallsign,
            myGrid = myGrid,
            slantPx = slantPx
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
            border = BorderStroke(1.dp, radioColors.borderHairline)
        ) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${selectedMode.displayName} · VIS ${selectedMode.visCode7Bit} · ${selectedMode.widthPx}×${selectedMode.heightPx} px · ${selectedMode.approxDurationSec}s",
                    style = OmniInstrumentTextStyles.telemetry,
                    color = radioColors.vfoPrimaryText
                )
                Text(statusText, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = radioColors.vfoAccentCyan)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = visListening,
                        onClick = { visListening = !visListening },
                        label = { Text(if (visListening) "Auto-VIS ON" else "Auto-VIS Pausa", fontSize = 11.sp) }
                    )
                    Button(onClick = {
                        val header = SstvCodec.encodeVisHeader12k(selectedMode)
                        val detected = SstvCodec.decodeVisHeader12k(header)
                        statusText = "Loopback VIS OK -> Detectado: ${detected?.displayName ?: "ERROR"} ($myCallsign $myGrid)"
                    }) {
                        Text("Verificar VIS Loopback", fontSize = 11.sp)
                    }
                }
                Text("Corrección Slant (Inclinación): ${slantPx.toInt()} px", fontSize = 11.sp, color = radioColors.vfoPrimaryText)
                Slider(value = slantPx, onValueChange = { slantPx = it }, valueRange = -30f..30f)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
            border = BorderStroke(1.dp, radioColors.borderHairline)
        ) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("HAMDRM Digital SSTV — Progreso de Segmentos (${bsrDemo.completionPercent}%)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                LinearProgressIndicator(
                    progress = { bsrDemo.completionPercent / 100f },
                    color = radioColors.rxGreen,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(bsrDemo.buildBsrRequestString(myCallsign), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun SstvScanlineCanvas(
    mode: SstvMode,
    myCallsign: String,
    myGrid: String,
    slantPx: Float
) {
    val radioColors = LocalOmniRadioColors.current
    val overlayPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 36f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            setShadowLayer(4f, 2f, 2f, android.graphics.Color.BLACK)
        }
    }
    val smpteColors = remember {
        listOf(
            Color(0xFFC0C0C0), Color(0xFFC0C000), Color(0xFF00C0C0),
            Color(0xFF00C000), Color(0xFFC000C0), Color(0xFFC00000), Color(0xFF0000C0)
        )
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, radioColors.vfoAccentCyan.copy(alpha = 0.7f)),
        color = Color.Black,
        modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Render SMPTE/ISS calibration scanlines with live slant preview
            val rows = 48
            val rowH = size.height / rows
            val barW = size.width / smpteColors.size
            for (r in 0 until rows) {
                val slantOffset = (r.toFloat() / rows) * slantPx * 2.4f
                for (b in smpteColors.indices) {
                    val x = b * barW + slantOffset
                    drawRect(
                        color = smpteColors[b].copy(alpha = if (r < rows * 0.72f) 0.92f else 0.35f),
                        topLeft = Offset(x, r * rowH),
                        size = Size(barW + 1f, rowH + 0.5f)
                    )
                }
            }
            // Bottom station telemetry ribbon
            drawRect(Color.Black.copy(alpha = 0.72f), Offset(0f, size.height * 0.76f), Size(size.width, size.height * 0.24f))
            drawContext.canvas.nativeCanvas.drawText(
                "$myCallsign · $myGrid · ${mode.displayName}",
                18f,
                size.height * 0.90f,
                overlayPaint
            )
            // Vertical slant calibration guide lines (dashed cyan)
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            for (i in 1..3) {
                val gx = size.width * (i / 4f)
                drawLine(
                    color = radioColors.vfoAccentCyan.copy(alpha = 0.8f),
                    start = Offset(gx, 0f),
                    end = Offset(gx, size.height),
                    strokeWidth = 1.8f,
                    pathEffect = dash
                )
            }
        }
    }
}

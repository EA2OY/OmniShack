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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ea2oy.omnishack.core.ui.LocalOmniRadioColors
import org.ea2oy.omnishack.core.ui.OmniInstrumentTextStyles
import kotlin.math.roundToInt

@Composable
fun SstvScreen(
    sstvController: SstvLiveController,
    myCallsign: String,
    myGrid: String,
    onTuneSstvFreqHz: (Long) -> Unit,
    onPickPhotoAndTransmit: (SstvMode) -> Unit,
    onTransmitSstvTestBars: (SstvMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
    val state by sstvController.state.collectAsState()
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
        Text("SSTV Live RX/TX 4:3 (ISS PD120 / Martin / Scottie / Robot) + HAMDRM", style = OmniInstrumentTextStyles.microLabel, color = radioColors.vfoAccentCyan)

        // SSTV Mode chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(SstvMode.PD120, SstvMode.MARTIN_M1, SstvMode.SCOTTIE_S1, SstvMode.ROBOT_36, SstvMode.ROBOT_72, SstvMode.PD180)
                .forEach { m ->
                    FilterChip(
                        selected = state.selectedMode == m,
                        onClick = { sstvController.selectMode(m) },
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
                    sstvController.selectMode(p.defaultMode)
                    onTuneSstvFreqHz(p.freqHz)
                    sstvController.setStatus("CAT sintonizado: ${p.label} (${p.defaultMode.displayName})")
                }) {
                    Text(p.label, fontSize = 10.sp)
                }
            }
        }

        // Live 4:3 SSTV Raster Monitor (displays real decoded Oboe RX image OR picked photo!)
        SstvScanlineCanvas(
            sstvController = sstvController,
            state = state,
            myCallsign = myCallsign,
            myGrid = myGrid
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
            border = BorderStroke(1.dp, radioColors.borderHairline)
        ) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${state.selectedMode.displayName} · VIS ${state.selectedMode.visCode7Bit} · ${state.selectedMode.widthPx}×${state.selectedMode.heightPx} px · ${state.selectedMode.approxDurationSec}s",
                    style = OmniInstrumentTextStyles.telemetry,
                    color = radioColors.vfoPrimaryText
                )
                Text(state.statusText, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = radioColors.vfoAccentCyan)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onPickPhotoAndTransmit(state.selectedMode) },
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Text("Elegir Foto y TX SSTV", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = { onTransmitSstvTestBars(state.selectedMode) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("TX Carta Ajuste", fontSize = 11.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = state.visListening,
                        onClick = { sstvController.setVisListening(!state.visListening) },
                        label = { Text(if (state.visListening) "Auto-VIS RX ON" else "RX Pausa", fontSize = 10.sp) }
                    )
                    OutlinedButton(onClick = { sstvController.resetRxRaster() }) {
                        Text("Limpiar Monitor", fontSize = 10.sp)
                    }
                }
                Text("Corrección Slant (Inclinación): ${state.slantPx.toInt()} px", fontSize = 11.sp, color = radioColors.vfoPrimaryText)
                Slider(value = state.slantPx, onValueChange = { sstvController.setSlantPx(it) }, valueRange = -30f..30f)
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
    sstvController: SstvLiveController,
    state: SstvLiveState,
    myCallsign: String,
    myGrid: String
) {
    val radioColors = LocalOmniRadioColors.current
    val overlayPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 34f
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
            @Suppress("UNUSED_VARIABLE")
            val v = state.rxBitmapVersion
            if (state.hasLiveImage) {
                drawImage(
                    image = sstvController.rxBitmap.asImageBitmap(),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                )
            } else {
                val rows = 48
                val rowH = size.height / rows
                val barW = size.width / smpteColors.size
                for (r in 0 until rows) {
                    val slantOffset = (r.toFloat() / rows) * state.slantPx * 2.4f
                    for (b in smpteColors.indices) {
                        val x = b * barW + slantOffset
                        drawRect(
                            color = smpteColors[b].copy(alpha = if (r < rows * 0.72f) 0.92f else 0.35f),
                            topLeft = Offset(x, r * rowH),
                            size = Size(barW + 1f, rowH + 0.5f)
                        )
                    }
                }
            }
            drawRect(Color.Black.copy(alpha = 0.68f), Offset(0f, size.height * 0.80f), Size(size.width, size.height * 0.20f))
            drawContext.canvas.nativeCanvas.drawText(
                "$myCallsign · $myGrid · ${state.selectedMode.displayName}",
                16f,
                size.height * 0.93f,
                overlayPaint
            )
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            for (i in 1..3) {
                val gx = size.width * (i / 4f)
                drawLine(
                    color = radioColors.vfoAccentCyan.copy(alpha = 0.75f),
                    start = Offset(gx, 0f),
                    end = Offset(gx, size.height),
                    strokeWidth = 1.6f,
                    pathEffect = dash
                )
            }
        }
    }
}

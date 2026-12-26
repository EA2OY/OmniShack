package org.ea2oy.omnishack.modes.freedv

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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
fun FreeDvAndNanoVnaScreen(
    myCallsign: String,
    modifier: Modifier = Modifier
) {
    var activeMode by remember { mutableStateOf(FreeDvMode.RADE_V1) }
    val sweep = remember { NanoVnaToolkit.generateSimulated40mDipoleSweep() }
    val best = sweep.bestResonancePoint

    Column(
        modifier = modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("FreeDV (RADE V1 / Codec2) + FreeDATA ARQ + NanoVNA Toolkit", fontWeight = FontWeight.Bold, fontSize = 13.sp)

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FreeDvMode.entries.forEach { m ->
                FilterChip(
                    selected = activeMode == m,
                    onClick = { activeMode = m },
                    label = { Text(m.displayName, fontSize = 10.sp) }
                )
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Modo Voz/Datos Digital HF: ${activeMode.displayName}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(
                    "Ancho de banda ${activeMode.bandwidthHz} Hz · SNR mínimo ${activeMode.minSnrDb} dB · Estación $myCallsign",
                    fontSize = 11.sp
                )
                Text(
                    if (activeMode.isNeuralRade) "Motor neuronal RADE V1 listo · Audio 48 kHz + FreeDV Reporter"
                    else "Codec2 / FreeDATA ARQ listo · Protocolo red Icom wfview (UDP Control) integrado",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // NanoVNA VSWR + Smith Chart Canvas
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF0A1220))) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = best?.let {
                        val (r, x) = it.impedanceOhms()
                        String.format(
                            Locale.US,
                            "NanoVNA ROE Mín: %.2f:1 @ %.3f MHz | Z=%.1f%+.1fj Ω | BW<2:1 %.0f kHz",
                            it.vswr, it.freqHz / 1_000_000.0, r, x, sweep.bandwidthUnder2To1Khz
                        )
                    } ?: "Conecta NanoVNA por USB-OTG",
                    color = Color(0xFF38BDF8),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
                Row(modifier = Modifier.fillMaxWidth().height(140.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // VSWR Curve
                    Canvas(modifier = Modifier.weight(1.3f).fillMaxSize()) {
                        val pts = sweep.points
                        if (pts.size < 2) return@Canvas
                        val path = Path()
                        pts.forEachIndexed { i, p ->
                            val x = (i.toFloat() / (pts.size - 1)) * size.width
                            val y = size.height - (((p.vswr.coerceIn(1.0, 5.0) - 1.0) / 4.0).toFloat() * size.height)
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        // SWR 2.0 reference line
                        val y2 = size.height * 0.75f
                        drawLine(Color(0xFFF59E0B).copy(alpha = 0.5f), Offset(0f, y2), Offset(size.width, y2), 1.5f)
                        drawPath(path, Color(0xFF22C55E), style = Stroke(3f))
                    }
                    // Smith Chart
                    Canvas(modifier = Modifier.weight(0.9f).fillMaxSize()) {
                        val r = minOf(size.width, size.height) / 2f - 4f
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        drawCircle(Color(0xFF334155), r, Offset(cx, cy), style = Stroke(1.5f))
                        drawCircle(Color(0xFF1E293B), r * 0.5f, Offset(cx + r * 0.5f, cy), style = Stroke(1f))
                        drawLine(Color(0xFF334155), Offset(cx - r, cy), Offset(cx + r, cy), 1f)
                        val smithPath = Path()
                        sweep.points.forEachIndexed { i, p ->
                            val sx = cx + (p.gammaReal * r).toFloat()
                            val sy = cy - (p.gammaImag * r).toFloat()
                            if (i == 0) smithPath.moveTo(sx, sy) else smithPath.lineTo(sx, sy)
                        }
                        drawPath(smithPath, Color(0xFF38BDF8), style = Stroke(2.5f))
                    }
                }
            }
        }
    }
}

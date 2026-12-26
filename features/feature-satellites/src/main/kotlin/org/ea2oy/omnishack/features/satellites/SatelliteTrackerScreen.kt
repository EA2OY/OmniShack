package org.ea2oy.omnishack.features.satellites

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.ea2oy.omnishack.core.awards.MaidenheadGrid
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SatelliteTrackerScreen(
    myGrid: String,
    onTuneRadioFrequencyHz: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSat by remember { mutableStateOf(BuiltInSatelliteCatalog.QO_100) }
    var nowUtcMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowUtcMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val obs = remember(myGrid) { MaidenheadGrid.toLatLon(myGrid) ?: MaidenheadGrid.toLatLon("IN92")!! }
    val look = remember(selectedSat, obs, nowUtcMs) {
        OrbitalEngine.computeLookAngle(selectedSat, obs.lat, obs.lon, 0.05, nowUtcMs)
    }
    val transponder = selectedSat.transponders.first()
    val loConfig = if (selectedSat.category == SatelliteCategory.GEO_QO100) {
        TransverterLoOffsetConfig.QO100_LNB9750_TX432
    } else TransverterLoOffsetConfig.NONE
    val doppler = remember(selectedSat, look) {
        SatelliteDopplerController(loOffsets = loConfig).computeFrequencies(transponder, look)
    }

    Column(
        modifier = modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Satellite selector chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BuiltInSatelliteCatalog.all.forEach { sat ->
                FilterChip(
                    selected = selectedSat.noradId == sat.noradId,
                    onClick = { selectedSat = sat },
                    label = { Text(sat.lotwSatName, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                )
            }
        }

        // Polar Radar 2D Canvas (zero 60 Hz recompositions)
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF0A1220))) {
            Canvas(modifier = Modifier.fillMaxWidth().height(175.dp).padding(10.dp)) {
                val r = minOf(size.width, size.height) / 2f - 8f
                val cx = size.width / 2f
                val cy = size.height / 2f

                // Horizon (0°), 30°, 60° rings + N/S/E/W crosshair
                drawCircle(Color(0xFF334155), r, Offset(cx, cy), style = Stroke(2f))
                drawCircle(Color(0xFF1E293B), r * 0.66f, Offset(cx, cy), style = Stroke(1f))
                drawCircle(Color(0xFF1E293B), r * 0.33f, Offset(cx, cy), style = Stroke(1f))
                drawLine(Color(0xFF1E293B), Offset(cx - r, cy), Offset(cx + r, cy), 1f)
                drawLine(Color(0xFF1E293B), Offset(cx, cy - r), Offset(cx, cy + r), 1f)

                if (look.elevationDeg >= 0.0) {
                    val radial = r * (1.0 - look.elevationDeg / 90.0).toFloat()
                    val rad = (look.azimuthDeg - 90.0) * PI / 180.0
                    val sx = cx + (radial * cos(rad)).toFloat()
                    val sy = cy + (radial * sin(rad)).toFloat()
                    drawLine(Color(0xFF38BDF8).copy(alpha = 0.45f), Offset(cx, cy), Offset(sx, sy), 2f)
                    drawCircle(
                        color = if (look.inEclipse) Color(0xFFF59E0B) else Color(0xFF22C55E),
                        radius = 9f,
                        center = Offset(sx, sy)
                    )
                }
            }
        }

        // Telemetry + Doppler CAT readout
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${selectedSat.name} · ${transponder.label}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(
                    String.format(
                        Locale.US,
                        "Az %.1f° · El %.1f° · Dist %.0f km · %s",
                        look.azimuthDeg, look.elevationDeg, look.slantRangeKm,
                        if (look.inEclipse) "ECLIPSE (Sombra)" else "Iluminado (Sol)"
                    ),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
                if (selectedSat.eclipseWarningRequired && look.inEclipse) {
                    Text(
                        "AVISO AO-91 EN ECLIPSE: NO TRANSMITIR para proteger la batería del satélite.",
                        color = Color(0xFFEF4444),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
                Text(
                    String.format(
                        Locale.US,
                        "RX RF: %.4f MHz (%+d Hz) | TX RF: %.4f MHz (%+d Hz)",
                        doppler.rfRxHz / 1_000_000.0, doppler.rxDopplerShiftHz,
                        doppler.rfTxHz / 1_000_000.0, doppler.txDopplerShiftHz
                    ),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
                if (loConfig != TransverterLoOffsetConfig.NONE) {
                    Text(
                        String.format(
                            Locale.US,
                            "FI Transverter QO-100 -> RX %.4f MHz / TX %.4f MHz",
                            doppler.radioRxHz / 1_000_000.0, doppler.radioTxHz / 1_000_000.0
                        ),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    "Dual-HT 5 kHz: Canal recomendado ${doppler.recommendedFmChannelSlot * 5} kHz · Modo ${transponder.satModeCode}",
                    fontSize = 11.sp
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onTuneRadioFrequencyHz(doppler.radioRxHz) },
                modifier = Modifier.weight(1f)
            ) {
                Text("Sintonizar CAT RX", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { onTuneRadioFrequencyHz(doppler.radioTxHz) },
                modifier = Modifier.weight(1f)
            ) {
                Text("Sintonizar CAT TX", fontSize = 12.sp)
            }
        }
    }
}

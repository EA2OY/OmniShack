package org.ea2oy.omnishack.features.satellites

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.ea2oy.omnishack.core.awards.MaidenheadGrid
import org.ea2oy.omnishack.core.ui.LocalOmniRadioColors
import org.ea2oy.omnishack.core.ui.OmniInstrumentTextStyles
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Upgraded Amateur Satellite Cockpit (Carbon HMI §5.5):
 * - Polar Radar with N/E/S/O cardinal labels + full predicted AOS -> TCA -> LOS pass arc!
 * - Dual-VFO Uplink/Downlink tabular cards with Doppler shift & QO-100 transverter FI
 * - Responsive 2-column layout on Expanded Tablets (Honor MagicPad 4)
 */
@Composable
fun SatelliteTrackerScreen(
    myGrid: String,
    widthSizeClass: WindowWidthSizeClass = WindowWidthSizeClass.Compact,
    onTuneRadioFrequencyHz: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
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
    val nextPasses = remember(selectedSat, obs, nowUtcMs / 60_000L) {
        OrbitalEngine.predictPasses(selectedSat, obs.lat, obs.lon, nowUtcMs, hoursAhead = 12, minElevationDeg = 5.0, stepSec = 20)
    }
    val nextPass = nextPasses.firstOrNull()

    val transponder = selectedSat.transponders.first()
    val loConfig = if (selectedSat.category == SatelliteCategory.GEO_QO100) {
        TransverterLoOffsetConfig.QO100_LNB9750_TX432
    } else TransverterLoOffsetConfig.NONE
    val doppler = remember(selectedSat, look) {
        SatelliteDopplerController(loOffsets = loConfig).computeFrequencies(transponder, look)
    }

    val utcFmt = remember {
        SimpleDateFormat("HH:mm'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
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

        val radarBlock: @Composable (Modifier) -> Unit = { m ->
            SatellitePolarRadarCard(
                look = look,
                nextPass = nextPass,
                modifier = m
            )
        }

        val telemetryBlock: @Composable (Modifier) -> Unit = { m ->
            Column(modifier = m, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Dual-VFO Uplink / Downlink Cards
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = radioColors.surfacePanel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, radioColors.rxGreen.copy(alpha = 0.7f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Text("RX DOWNLINK (${transponder.downlinkMode})", style = OmniInstrumentTextStyles.microLabel, color = radioColors.rxGreen)
                            Text(
                                String.format(Locale.US, "%.4f", doppler.rfRxHz / 1_000_000.0),
                                style = OmniInstrumentTextStyles.vfoMhz.copy(fontSize = 19.sp),
                                color = radioColors.vfoPrimaryText
                            )
                            Text(
                                String.format(Locale.US, "Doppler %+d Hz", doppler.rxDopplerShiftHz),
                                style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp),
                                color = radioColors.vfoAccentCyan
                            )
                        }
                    }
                    Surface(
                        color = radioColors.surfacePanel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, radioColors.txArmedAmber.copy(alpha = 0.7f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Text("TX UPLINK (${transponder.uplinkMode})", style = OmniInstrumentTextStyles.microLabel, color = radioColors.txArmedAmber)
                            Text(
                                String.format(Locale.US, "%.4f", doppler.rfTxHz / 1_000_000.0),
                                style = OmniInstrumentTextStyles.vfoMhz.copy(fontSize = 19.sp),
                                color = radioColors.vfoPrimaryText
                            )
                            Text(
                                String.format(Locale.US, "Doppler %+d Hz", doppler.txDopplerShiftHz),
                                style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp),
                                color = radioColors.txArmedAmber
                            )
                        }
                    }
                }

                // Detailed Telemetry & Next Pass Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
                    border = BorderStroke(1.dp, radioColors.borderHairline)
                ) {
                    Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${selectedSat.name} · ${transponder.label}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = radioColors.vfoPrimaryText)
                        Text(
                            String.format(
                                Locale.US,
                                "Az %.1f° · El %.1f° · Dist %.0f km · %s",
                                look.azimuthDeg, look.elevationDeg, look.slantRangeKm,
                                if (look.inEclipse) "ECLIPSE (Sombra)" else "Iluminado (Sol)"
                            ),
                            style = OmniInstrumentTextStyles.telemetry,
                            color = radioColors.vfoAccentCyan
                        )
                        if (selectedSat.eclipseWarningRequired && look.inEclipse) {
                            Text(
                                "AVISO AO-91 EN ECLIPSE: NO TRANSMITIR para proteger la batería del satélite.",
                                color = radioColors.txActiveRed,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            )
                        }
                        if (loConfig != TransverterLoOffsetConfig.NONE) {
                            Text(
                                String.format(
                                    Locale.US,
                                    "FI Transverter QO-100 -> RX %.4f MHz / TX %.4f MHz",
                                    doppler.radioRxHz / 1_000_000.0, doppler.radioTxHz / 1_000_000.0
                                ),
                                style = OmniInstrumentTextStyles.telemetry,
                                color = radioColors.rxGreen
                            )
                        }
                        nextPass?.let { p ->
                            Text(
                                "Próximo pase: AOS ${utcFmt.format(Date(p.aosUtcMs))} (Az ${p.aosAzimuthDeg.toInt()}°) · Máx El ${p.maxElevationDeg.toInt()}° · LOS ${utcFmt.format(Date(p.losUtcMs))}",
                                fontSize = 11.sp,
                                color = radioColors.txArmedAmber
                            )
                        }
                        Text(
                            "Dual-HT 5 kHz: Paso ${doppler.recommendedFmChannelSlot * 5} kHz · Modo ${transponder.satModeCode}",
                            fontSize = 11.sp,
                            color = radioColors.vfoPrimaryText.copy(alpha = 0.78f)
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

        if (widthSizeClass == WindowWidthSizeClass.Expanded) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                radarBlock(Modifier.weight(1f))
                telemetryBlock(Modifier.weight(1.35f))
            }
        } else {
            radarBlock(Modifier.fillMaxWidth())
            telemetryBlock(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SatellitePolarRadarCard(
    look: SatelliteLookAngle,
    nextPass: SatellitePass?,
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
    val cardinalPaint = remember(radioColors.vfoAccentCyan) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = radioColors.vfoAccentCyan.toArgb()
            textSize = 26f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
        border = BorderStroke(1.dp, radioColors.borderHairline),
        modifier = modifier
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(210.dp).padding(12.dp)) {
            val r = minOf(size.width, size.height) / 2f - 20f
            val cx = size.width / 2f
            val cy = size.height / 2f

            // Horizon (0°), 30°, 60° concentric circles + crosshairs
            drawCircle(radioColors.vfoAccentCyan.copy(alpha = 0.55f), r, Offset(cx, cy), style = Stroke(2f))
            drawCircle(radioColors.borderHairline, r * 0.66f, Offset(cx, cy), style = Stroke(1.2f))
            drawCircle(radioColors.borderHairline, r * 0.33f, Offset(cx, cy), style = Stroke(1.2f))
            drawLine(radioColors.borderHairline, Offset(cx - r, cy), Offset(cx + r, cy), 1.2f)
            drawLine(radioColors.borderHairline, Offset(cx, cy - r), Offset(cx, cy + r), 1.2f)

            // N / E / S / O Cardinal Labels
            val nc = drawContext.canvas.nativeCanvas
            nc.drawText("N", cx, cy - r - 6f, cardinalPaint)
            nc.drawText("S", cx, cy + r + 22f, cardinalPaint)
            nc.drawText("E", cx + r + 14f, cy + 9f, cardinalPaint)
            nc.drawText("O", cx - r - 14f, cy + 9f, cardinalPaint)

            // Predicted AOS -> TCA -> LOS Pass Arc!
            nextPass?.trajectoryPoints?.takeIf { it.size >= 2 }?.let { pts ->
                val arcPath = Path()
                pts.forEachIndexed { idx, (az, el) ->
                    val radial = r * (1.0 - el.coerceIn(0.0, 90.0) / 90.0).toFloat()
                    val rad = (az - 90.0) * PI / 180.0
                    val px = cx + (radial * cos(rad)).toFloat()
                    val py = cy + (radial * sin(rad)).toFloat()
                    if (idx == 0) arcPath.moveTo(px, py) else arcPath.lineTo(px, py)
                }
                drawPath(arcPath, radioColors.txArmedAmber.copy(alpha = 0.85f), style = Stroke(3f))
            }

            // Live Satellite Vector & Dot
            if (look.elevationDeg >= 0.0) {
                val radial = r * (1.0 - look.elevationDeg / 90.0).toFloat()
                val rad = (look.azimuthDeg - 90.0) * PI / 180.0
                val sx = cx + (radial * cos(rad)).toFloat()
                val sy = cy + (radial * sin(rad)).toFloat()
                drawLine(radioColors.vfoAccentCyan.copy(alpha = 0.5f), Offset(cx, cy), Offset(sx, sy), 2f)
                drawCircle(
                    color = if (look.inEclipse) radioColors.txArmedAmber else radioColors.rxGreen,
                    radius = 10f,
                    center = Offset(sx, sy)
                )
            }
        }
    }
}

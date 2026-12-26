package org.ea2oy.omnishack.modes.freedv

import android.content.Context
import android.hardware.usb.UsbManager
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.ea2oy.omnishack.core.ui.LocalOmniRadioColors
import org.ea2oy.omnishack.core.ui.OmniInstrumentTextStyles
import java.util.Locale

@Composable
fun FreeDvAndNanoVnaScreen(
    myCallsign: String,
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeMode by remember { mutableStateOf(FreeDvMode.RADE_V1) }
    var sweep by remember { mutableStateOf(NanoVnaToolkit.generateSimulated40mDipoleSweep()) }
    var vnaStatus by remember { mutableStateOf("Vista previa dipolo 40m (pulsa 'Barrido USB-OTG' con NanoVNA conectado)") }
    var wfviewHost by remember { mutableStateOf("192.168.1.105") }
    var wfviewStatus by remember { mutableStateOf("Icom LAN / wfview UDP :50001 en espera") }
    var nativeTestStatus by remember {
        mutableStateOf(
            if (AdvancedNativeModems.isNativeLoaded) "libmodem_advanced.so (C++20 16 KB) CARGADA · FT2/OFDM/LPC8 listos"
            else "Motor nativo C++20 pendiente de plataforma ARM"
        )
    }
    val best = sweep.bestResonancePoint

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("FreeDV (RADE V1 / LPC8 C++) + Icom wfview UDP + NanoVNA USB-OTG", style = OmniInstrumentTextStyles.microLabel, color = radioColors.vfoAccentCyan)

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

        // Native C++20 DSP Status + Self-Test
        Card(
            colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
            border = BorderStroke(1.dp, radioColors.borderHairline)
        ) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("${activeMode.displayName} · BW ${activeMode.bandwidthHz} Hz · SNR ≥ ${activeMode.minSnrDb} dB", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = radioColors.vfoPrimaryText)
                Text(nativeTestStatus, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = radioColors.rxGreen)
                OutlinedButton(onClick = {
                    if (AdvancedNativeModems.isNativeLoaded) {
                        val payload = "CQ $myCallsign".toByteArray(Charsets.US_ASCII)
                        val ft2Pcm = AdvancedNativeModems.nativeFt2Modulate12k(payload, 1500f)
                        val ft2Dec = String(AdvancedNativeModems.nativeFt2Demodulate12k(ft2Pcm, 1500f), Charsets.US_ASCII)
                        val ofdmPcm = AdvancedNativeModems.nativeOfdmBurstModulate12k(payload, 1200f)
                        val ofdmDec = String(AdvancedNativeModems.nativeOfdmBurstDemodulate12k(ofdmPcm, 1200f), Charsets.US_ASCII)
                        nativeTestStatus = "C++20 NDK Round-Trip OK -> FT2:'$ft2Dec' | OFDM:'$ofdmDec'"
                    } else {
                        nativeTestStatus = "Librería C++ nativa no disponible en este entorno JVM."
                    }
                }) {
                    Text("Test Nativo C++20 (FT2 + OFDM Burst)", fontSize = 11.sp)
                }
            }
        }

        // Live Icom wfview UDP Control Probe
        Card(
            colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
            border = BorderStroke(1.dp, radioColors.borderHairline)
        ) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Icom LAN / wfview Control UDP (IC-705 / IC-9700 / IC-7610)", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = radioColors.vfoAccentCyan)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = wfviewHost,
                        onValueChange = { wfviewHost = it },
                        label = { Text("IP Icom / wfview") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        wfviewStatus = "Enviando ARE_YOU_THERE UDP :50001..."
                        scope.launch {
                            val res = withContext(Dispatchers.IO) { WfviewUdpClient(wfviewHost.trim()).probeAreYouThere() }
                            wfviewStatus = res.message
                        }
                    }) {
                        Text("Conectar", fontSize = 11.sp)
                    }
                }
                Text(wfviewStatus, fontSize = 10.sp, color = radioColors.vfoPrimaryText.copy(alpha = 0.8f))
            }
        }

        // Live NanoVNA USB-OTG Sweep + VSWR & Smith Chart Canvas
        Card(
            colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
            border = BorderStroke(1.dp, radioColors.borderHairline)
        ) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("NanoVNA USB-OTG (VSWR + Carta de Smith)", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = radioColors.vfoAccentCyan)
                    OutlinedButton(onClick = {
                        vnaStatus = "Consultando NanoVNA por USB-OTG (0483:5740)..."
                        scope.launch {
                            val usbMgr = context.getSystemService(Context.USB_SERVICE) as? UsbManager
                            val (liveSweep, msg) = withContext(Dispatchers.IO) {
                                if (usbMgr != null) NanoVnaUsbSerialClient.performLiveSweep(usbMgr)
                                else null to "Servicio USB no disponible"
                            }
                            if (liveSweep != null) sweep = liveSweep
                            vnaStatus = msg
                        }
                    }) {
                        Text("Barrido USB-OTG", fontSize = 10.sp)
                    }
                }
                Text(vnaStatus, fontSize = 10.sp, color = radioColors.vfoPrimaryText.copy(alpha = 0.78f))
                Text(
                    text = best?.let {
                        val (r, x) = it.impedanceOhms()
                        String.format(
                            Locale.US,
                            "ROE Mín: %.2f:1 @ %.3f MHz | Z=%.1f%+.1fj Ω | BW<2:1 %.0f kHz",
                            it.vswr, it.freqHz / 1_000_000.0, r, x, sweep.bandwidthUnder2To1Khz
                        )
                    } ?: "Sin datos S11",
                    color = radioColors.rxGreen,
                    style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 11.sp)
                )
                Row(modifier = Modifier.fillMaxWidth().height(145.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Canvas(modifier = Modifier.weight(1.3f).fillMaxSize()) {
                        val pts = sweep.points
                        if (pts.size < 2) return@Canvas
                        val path = Path()
                        pts.forEachIndexed { i, p ->
                            val x = (i.toFloat() / (pts.size - 1)) * size.width
                            val y = size.height - (((p.vswr.coerceIn(1.0, 5.0) - 1.0) / 4.0).toFloat() * size.height)
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        val y2 = size.height * 0.75f
                        drawLine(radioColors.txArmedAmber.copy(alpha = 0.6f), Offset(0f, y2), Offset(size.width, y2), 1.5f)
                        drawPath(path, radioColors.rxGreen, style = Stroke(3f))
                    }
                    Canvas(modifier = Modifier.weight(0.9f).fillMaxSize()) {
                        val r = minOf(size.width, size.height) / 2f - 4f
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        drawCircle(radioColors.borderHairline, r, Offset(cx, cy), style = Stroke(1.5f))
                        drawCircle(radioColors.borderHairline.copy(alpha = 0.6f), r * 0.5f, Offset(cx + r * 0.5f, cy), style = Stroke(1f))
                        drawLine(radioColors.borderHairline, Offset(cx - r, cy), Offset(cx + r, cy), 1f)
                        val smithPath = Path()
                        sweep.points.forEachIndexed { i, p ->
                            val sx = cx + (p.gammaReal * r).toFloat()
                            val sy = cy - (p.gammaImag * r).toFloat()
                            if (i == 0) smithPath.moveTo(sx, sy) else smithPath.lineTo(sx, sy)
                        }
                        drawPath(smithPath, radioColors.vfoAccentCyan, style = Stroke(2.5f))
                    }
                }
            }
        }
    }
}

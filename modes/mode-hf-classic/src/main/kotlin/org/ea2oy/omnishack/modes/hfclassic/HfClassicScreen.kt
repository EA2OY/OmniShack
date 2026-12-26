package org.ea2oy.omnishack.modes.hfclassic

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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HfClassicScreen(
    myCallsign: String,
    myGrid: String,
    onSendNativeCwText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeMode by remember { mutableStateOf(HfClassicMode.BPSK31) }
    var macroProfile by remember { mutableStateOf(MacroProfile.DX) }
    var rsidAuto by remember { mutableStateOf(true) }
    var rttyRev by remember { mutableStateOf(false) }
    var rttyUos by remember { mutableStateOf(true) }
    var rttyProfile by remember { mutableStateOf(RttyDspProfile.NORMAL) }
    var cwWpm by remember { mutableIntStateOf(20) }
    var hisCall by remember { mutableStateOf("F5ABC") }
    var txBuffer by remember { mutableStateOf("") }
    var rxTranscript by remember { mutableStateOf("RX listo (${activeMode.displayName}) · Pulsa 'Loopback DSP' para verificar audio real.") }
    var xySamples by remember { mutableStateOf<List<RttyXySample>>(emptyList()) }

    val macroCtx = remember(myCallsign, myGrid, hisCall) {
        MacroContext(myCall = myCallsign, myGrid = myGrid, hisCall = hisCall)
    }

    Column(
        modifier = modifier.fillMaxSize().padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Mode chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                HfClassicMode.BPSK31, HfClassicMode.BPSK63, HfClassicMode.RTTY_45,
                HfClassicMode.CW, HfClassicMode.OLIVIA_8_250, HfClassicMode.MFSK16,
                HfClassicMode.MT63_1000, HfClassicMode.FELD_HELL, HfClassicMode.NAVTEX
            ).forEach { m ->
                FilterChip(
                    selected = activeMode == m,
                    onClick = { activeMode = m },
                    label = { Text(m.displayName, fontSize = 10.sp) }
                )
            }
        }

        // Mode-specific specialist controls (RSID, RTTY REV/UOS/Profile, CW WPM)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(selected = rsidAuto, onClick = { rsidAuto = !rsidAuto }, label = { Text("RxID Auto", fontSize = 10.sp) })
            if (activeMode.name.startsWith("RTTY")) {
                FilterChip(selected = rttyRev, onClick = { rttyRev = !rttyRev }, label = { Text("REV", fontSize = 10.sp) })
                FilterChip(selected = rttyUos, onClick = { rttyUos = !rttyUos }, label = { Text("UOS", fontSize = 10.sp) })
                RttyDspProfile.entries.forEach { p ->
                    FilterChip(selected = rttyProfile == p, onClick = { rttyProfile = p }, label = { Text(p.label, fontSize = 10.sp) })
                }
            }
            if (activeMode == HfClassicMode.CW) {
                OutlinedButton(onClick = { cwWpm = (cwWpm - 2).coerceAtLeast(8) }) { Text("-WPM", fontSize = 10.sp) }
                Text("$cwWpm WPM", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
                OutlinedButton(onClick = { cwWpm = (cwWpm + 2).coerceAtMost(45) }) { Text("+WPM", fontSize = 10.sp) }
            }
        }

        // RTTY XY Tuning Oscilloscope + RX Terminal
        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0A1220)),
                modifier = Modifier.weight(1f).fillMaxSize()
            ) {
                Text(
                    text = rxTranscript,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = Color(0xFF4ADE80),
                    modifier = Modifier.padding(10.dp)
                )
            }
            if (activeMode.name.startsWith("RTTY")) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF050A12)),
                    modifier = Modifier.height(140.dp).weight(0.45f)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        drawLine(Color(0xFF1E293B), Offset(cx, 0f), Offset(cx, size.height), 1f)
                        drawLine(Color(0xFF1E293B), Offset(0f, cy), Offset(size.width, cy), 1f)
                        for (s in xySamples) {
                            val mx = (s.markMag * size.width * 1.4f).coerceAtMost(cx - 4f)
                            val sy = (s.spaceMag * size.height * 1.4f).coerceAtMost(cy - 4f)
                            drawLine(Color(0xFF22C55E), Offset(cx - mx, cy), Offset(cx + mx, cy), 2f)
                            drawLine(Color(0xFF38BDF8), Offset(cx, cy - sy), Offset(cx, cy + sy), 2f)
                        }
                    }
                }
            }
        }

        // Macro bar
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MacroProfile.entries.forEach { prof ->
                FilterChip(selected = macroProfile == prof, onClick = { macroProfile = prof }, label = { Text(prof.label, fontSize = 10.sp) })
            }
            HfMacroEngine.presetsFor(macroProfile).forEach { m ->
                OutlinedButton(onClick = { txBuffer = HfMacroEngine.expand(m.template, macroCtx) }) {
                    Text(m.title, fontSize = 10.sp)
                }
            }
        }

        // TX input + live loopback DSP verification button
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = txBuffer,
                onValueChange = { txBuffer = it },
                label = { Text("Texto TX (${activeMode.displayName})") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                val msg = txBuffer.ifBlank { "CQ DE $myCallsign $myGrid K" }
                when {
                    activeMode == HfClassicMode.CW -> {
                        onSendNativeCwText(msg)
                        val pcm = CwModemAndKeyer.synthesizeCwAudio12k(msg, cwWpm)
                        val dec = CwModemAndKeyer.decodeCwAudio12k(pcm, cwWpm)
                        rxTranscript = "TX CW ($cwWpm WPM) -> Loopback RX: $dec"
                    }
                    activeMode.name.startsWith("RTTY") -> {
                        val pcm = RttyModem.modulate12k(msg, baudRate = activeMode.baudRate, reversePolarity = rttyRev)
                        val (dec, xy) = RttyModem.demodulate12k(pcm, baudRate = activeMode.baudRate, reversePolarity = rttyRev, uosEnabled = rttyUos)
                        xySamples = xy
                        rxTranscript = "TX RTTY -> Loopback RX: $dec"
                    }
                    else -> {
                        val pcm = BpskModem.modulate12k(msg, baudRate = activeMode.baudRate)
                        val dec = BpskModem.demodulate12k(pcm, baudRate = activeMode.baudRate)
                        rxTranscript = "TX ${activeMode.displayName} (IMD ${HfMacroEngine.estimateImdOverdrivePercent(pcm)}%) -> Loopback RX: $dec"
                    }
                }
            }) {
                Text("TX / Test")
            }
        }
    }
}

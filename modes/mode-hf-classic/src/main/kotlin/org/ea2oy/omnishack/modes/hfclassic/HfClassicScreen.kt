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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
    session: HfClassicLiveSession,
    myCallsign: String,
    myGrid: String,
    onSendNativeCwText: (String) -> Unit,
    onTransmitPcm12k: (FloatArray, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val liveState by session.state.collectAsState()
    var macroProfile by remember { mutableStateOf(MacroProfile.DX) }
    var hisCall by remember { mutableStateOf("F5ABC") }
    var txBuffer by remember { mutableStateOf("") }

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
                HfClassicMode.BPSK31, HfClassicMode.BPSK63, HfClassicMode.BPSK125,
                HfClassicMode.RTTY_45, HfClassicMode.CW, HfClassicMode.OLIVIA_8_250,
                HfClassicMode.MFSK16, HfClassicMode.MT63_1000, HfClassicMode.FELD_HELL, HfClassicMode.NAVTEX
            ).forEach { m ->
                FilterChip(
                    selected = liveState.activeMode == m,
                    onClick = { session.setActiveMode(m) },
                    label = { Text(m.displayName, fontSize = 10.sp) }
                )
            }
        }

        // Mode-specific specialist controls (RSID, RTTY REV/UOS/Profile, CW WPM, Clear)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = liveState.rsidAuto,
                onClick = { session.setRsidAuto(!liveState.rsidAuto) },
                label = { Text("RxID Auto", fontSize = 10.sp) }
            )
            if (liveState.activeMode.name.startsWith("RTTY")) {
                FilterChip(selected = liveState.rttyRev, onClick = { session.setRttyOptions(rev = !liveState.rttyRev) }, label = { Text("REV", fontSize = 10.sp) })
                FilterChip(selected = liveState.rttyUos, onClick = { session.setRttyOptions(uos = !liveState.rttyUos) }, label = { Text("UOS", fontSize = 10.sp) })
                RttyDspProfile.entries.forEach { p ->
                    FilterChip(selected = liveState.rttyProfile == p, onClick = { session.setRttyOptions(profile = p) }, label = { Text(p.label, fontSize = 10.sp) })
                }
            }
            if (liveState.activeMode == HfClassicMode.CW) {
                OutlinedButton(onClick = { session.setCwWpm(liveState.cwWpm - 2) }) { Text("-WPM", fontSize = 10.sp) }
                Text("${liveState.cwWpm} WPM", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
                OutlinedButton(onClick = { session.setCwWpm(liveState.cwWpm + 2) }) { Text("+WPM", fontSize = 10.sp) }
            }
            OutlinedButton(onClick = { session.clearTranscript() }) { Text("Limpiar", fontSize = 10.sp) }
        }

        // Live Oboe RX Terminal + RTTY XY Tuning Oscilloscope
        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0A1220)),
                modifier = Modifier.weight(1f).fillMaxSize()
            ) {
                Text(
                    text = liveState.rxTranscript,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = Color(0xFF4ADE80),
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp)
                )
            }
            if (liveState.activeMode.name.startsWith("RTTY")) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF050A12)),
                    modifier = Modifier.height(140.dp).weight(0.45f)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        drawLine(Color(0xFF1E293B), Offset(cx, 0f), Offset(cx, size.height), 1f)
                        drawLine(Color(0xFF1E293B), Offset(0f, cy), Offset(size.width, cy), 1f)
                        for (s in liveState.xySamples) {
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

        // Real TX over Oboe + CAT PTT!
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = txBuffer,
                onValueChange = { txBuffer = it },
                label = { Text("TX ${liveState.activeMode.displayName} @ ${liveState.rxFreqHz.toInt()} Hz") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                val msg = txBuffer.ifBlank { "CQ DE $myCallsign $myGrid K" }
                if (liveState.activeMode == HfClassicMode.CW) {
                    onSendNativeCwText(msg)
                }
                val pcm = session.buildTxPcm12k(msg)
                onTransmitPcm12k(pcm, "TX ${liveState.activeMode.displayName}")
                txBuffer = ""
            }) {
                Text("TX Oboe")
            }
        }
    }
}

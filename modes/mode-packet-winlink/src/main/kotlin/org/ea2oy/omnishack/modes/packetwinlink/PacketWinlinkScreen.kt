package org.ea2oy.omnishack.modes.packetwinlink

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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PacketWinlinkScreen(
    packetController: PacketLiveController,
    myCallsign: String,
    myGrid: String,
    onTuneFreqHz: (Long) -> Unit,
    onTransmitAfskPcm12k: (FloatArray, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val liveState by packetController.state.collectAsState()
    var pathPreset by remember { mutableStateOf("WIDE1-1,WIDE2-1") }
    var targetCall by remember { mutableStateOf("EA2RCF-10") }
    var msgText by remember { mutableStateOf("QRV PORTABLE OMNISHACK") }
    var ardopBw by remember { mutableStateOf(ArdopBandwidth.BW_500) }

    Column(
        modifier = modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Packet / APRS Live TNC (144.800 & ISS 145.825) + KISS :8001 + Winlink", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { onTuneFreqHz(144_800_000L); pathPreset = "WIDE1-1,WIDE2-1" }) {
                Text("144.800 EU", fontSize = 10.sp)
            }
            OutlinedButton(onClick = { onTuneFreqHz(145_825_000L); pathPreset = "ARISS" }) {
                Text("ISS 145.825", fontSize = 10.sp)
            }
            FilterChip(
                selected = liveState.kissServerRunning,
                onClick = {
                    packetController.toggleKissServer { ax25 ->
                        val pcm = Ax25AprsKissCodec.synthesizeBell202Afsk12k(ax25)
                        onTransmitAfskPcm12k(pcm, "KISS TCP TX")
                    }
                },
                label = { Text(if (liveState.kissServerRunning) "KISS :${liveState.kissPort} ON" else "KISS OFF", fontSize = 10.sp) }
            )
            FilterChip(
                selected = ardopBw == ArdopBandwidth.BW_500,
                onClick = { ardopBw = if (ardopBw == ArdopBandwidth.BW_500) ArdopBandwidth.BW_2000 else ArdopBandwidth.BW_500 },
                label = { Text("ARDOP ${ardopBw.hz}", fontSize = 10.sp) }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = targetCall,
                onValueChange = { targetCall = it.uppercase() },
                label = { Text("Destino / RMS") },
                singleLine = true,
                modifier = Modifier.weight(0.8f)
            )
            OutlinedTextField(
                value = msgText,
                onValueChange = { msgText = it },
                label = { Text("Mensaje APRS / Winlink") },
                singleLine = true,
                modifier = Modifier.weight(1.2f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val info = Ax25AprsKissCodec.buildAprsMessageInfo(targetCall, msgText)
                    val frame = Ax25UiFrame(
                        destination = Ax25Address("APZOMS", 0),
                        source = Ax25Address(myCallsign, 9),
                        digipeaters = pathPreset.split(',').map { Ax25Address(it.substringBefore('-'), it.substringAfter('-', "0").toIntOrNull() ?: 0) },
                        info = info.toByteArray(Charsets.US_ASCII)
                    )
                    val raw = Ax25AprsKissCodec.encodeAx25UiFrame(frame)
                    val pcm = Ax25AprsKissCodec.synthesizeBell202Afsk12k(raw)
                    onTransmitAfskPcm12k(pcm, "TX APRS Bell 202 ($pathPreset)")
                    packetController.setStatus("TX Oboe AFSK Bell 202 (${raw.size} B, ${pcm.size} muestras) -> $info")
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("TX APRS Oboe", fontSize = 11.sp)
            }
            OutlinedButton(
                onClick = {
                    val draft = WinlinkAndEmcommCodec.formatIcs213AsWinlinkMessage(
                        myCallsign, targetCall,
                        Ics213EmergencyForm("EMCOMM-EA", targetCall, myCallsign, "Situación", "2026-12-26", "1200", msgText, myCallsign)
                    )
                    packetController.setStatus(WinlinkAndEmcommCodec.formatB2fMessage(draft))
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Generar ICS-213 B2F", fontSize = 11.sp)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
            Text(liveState.statusLog, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.padding(8.dp))
        }

        Text("Tramas RX Bell 202 Decodificadas (${liveState.decodedPackets.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(liveState.decodedPackets) { pkt ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                    Text(pkt, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.padding(6.dp))
                }
            }
        }
    }
}

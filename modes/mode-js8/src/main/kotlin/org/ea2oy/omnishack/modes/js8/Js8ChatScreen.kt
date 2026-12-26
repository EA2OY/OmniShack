package org.ea2oy.omnishack.modes.js8

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Js8ChatScreen(
    state: Js8State,
    widthSizeClass: WindowWidthSizeClass,
    onSelectSpeed: (Js8Speed) -> Unit,
    onSelectThread: (String) -> Unit,
    onSendMessage: (String, String) -> Unit,
    onSendDirected: (String, Js8DirectedCommand) -> Unit,
    onSendHeartbeat: () -> Unit,
    onSimulateJs8Traffic: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draftText by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Speed & Groups bar
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Js8Speed.entries.forEach { spd ->
                FilterChip(
                    selected = state.speed == spd,
                    onClick = { onSelectSpeed(spd) },
                    label = { Text("${spd.name} ${spd.cycleSeconds}s", fontSize = 10.sp) }
                )
            }
            OutlinedButton(onClick = onSendHeartbeat) { Text("HB", fontSize = 10.sp) }
            OutlinedButton(onClick = onSimulateJs8Traffic) { Text("Simular JS8", fontSize = 10.sp) }
        }

        if (widthSizeClass == WindowWidthSizeClass.Expanded) {
            // TABLET: Master-Detail (Heard + Groups left | Chat Thread right)
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeardAndGroupsPane(
                    state = state,
                    onSelectThread = onSelectThread,
                    modifier = Modifier.weight(0.9f).fillMaxHeight()
                )
                ChatThreadPane(
                    state = state,
                    draftText = draftText,
                    onDraftChange = { draftText = it },
                    onSend = {
                        if (draftText.isNotBlank()) {
                            onSendMessage(state.selectedThreadId, draftText)
                            draftText = ""
                        }
                    },
                    onSendDirected = { cmd -> onSendDirected(state.selectedThreadId, cmd) },
                    modifier = Modifier.weight(1.4f).fillMaxHeight()
                )
            }
        } else {
            // SMARTPHONE: Compact horizontal Heard chips + Chat Bubbles
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("@ALLCALL", "@EMCOMM", "@HB").plus(state.heardStations.map { it.callsign }).distinct().forEach { id ->
                    FilterChip(
                        selected = state.selectedThreadId == id,
                        onClick = { onSelectThread(id) },
                        label = { Text(id, fontSize = 10.sp) }
                    )
                }
            }
            ChatThreadPane(
                state = state,
                draftText = draftText,
                onDraftChange = { draftText = it },
                onSend = {
                    if (draftText.isNotBlank()) {
                        onSendMessage(state.selectedThreadId, draftText)
                        draftText = ""
                    }
                },
                onSendDirected = { cmd -> onSendDirected(state.selectedThreadId, cmd) },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
    }
}

@Composable
private fun HeardAndGroupsPane(
    state: Js8State,
    onSelectThread: (String) -> Unit,
    modifier: Modifier
) {
    LazyColumn(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item {
            Text("Grupos & Buzón (${state.unreadInboxCount} nuevos)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        items(listOf("@ALLCALL", "@EMCOMM", "@HB", "@APRSIS")) { grp ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (state.selectedThreadId == grp) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth().clickable { onSelectThread(grp) }
            ) {
                Text(grp, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
            }
        }
        item {
            Text("Estaciones Escuchadas (${state.heardStations.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        items(state.heardStations, key = { it.callsign }) { st ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (state.selectedThreadId == st.callsign) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth().clickable { onSelectThread(st.callsign) }
            ) {
                Column(Modifier.padding(8.dp)) {
                    Text("${st.callsign}  (${st.lastSnrDb} dB)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("${st.audioFreqHz.toInt()} Hz · Grid ${st.grid ?: "--"} · ${st.distanceKm ?: 0} km", fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun ChatThreadPane(
    state: Js8State,
    draftText: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onSendDirected: (Js8DirectedCommand) -> Unit,
    modifier: Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Hilo JS8: ${state.selectedThreadId} (Cola TX: ${state.txQueue.size} tramas)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        // 1-Tap directed actions
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                Js8DirectedCommand.SNR_QUERY,
                Js8DirectedCommand.GRID_QUERY,
                Js8DirectedCommand.INFO_QUERY,
                Js8DirectedCommand.HEARING_QUERY,
                Js8DirectedCommand.APRS_GRID
            ).forEach { cmd ->
                OutlinedButton(onClick = { onSendDirected(cmd) }) {
                    Text(cmd.token.take(8), fontSize = 10.sp)
                }
            }
        }

        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(state.activeThreadMessages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isOutgoing) Arrangement.End else Arrangement.Start
                ) {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (msg.isOutgoing) Color(0xFF1D4ED8) else Color(0xFF1E293B))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${msg.senderCall}${msg.snrDb?.let { " (${it} dB)" } ?: ""}",
                            fontSize = 10.sp,
                            color = Color(0xFF93C5FD),
                            fontWeight = FontWeight.Bold
                        )
                        Text(msg.text, fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = Color.White)
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draftText,
                onValueChange = onDraftChange,
                label = { Text("Mensaje JS8 para ${state.selectedThreadId}") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = onSend) { Text("TX") }
        }
    }
}

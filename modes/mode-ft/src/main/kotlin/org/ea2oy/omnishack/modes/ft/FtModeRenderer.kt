package org.ea2oy.omnishack.modes.ft

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ea2oy.omnishack.core.model.ModeId
import org.ea2oy.omnishack.modes.api.ModeCommand
import org.ea2oy.omnishack.modes.api.ModeScreenRenderer

/**
 * Adaptive FT8 / FT4 Compose UI Renderer (Smartphone vertical + Tablet horizontal split console).
 */
class FtModeRenderer(
    private val onSwitchSubMode: (ModeId) -> Unit,
    private val onUpdateFilters: ((FtFilterState) -> FtFilterState) -> Unit,
    private val onPickFreeTxSlot: () -> Unit,
    private val onArmWaitAndPounce: (String, Float) -> Unit,
    private val onSimulateCycleNow: () -> Unit,
    private val onTriggerSotamatSpot: () -> Unit = {}
) : ModeScreenRenderer<FtModeState> {

    override val modeId: ModeId = ModeId.FT8

    @Composable
    override fun Content(
        state: FtModeState,
        widthSizeClass: WindowWidthSizeClass,
        onCommand: (ModeCommand) -> Unit,
        modifier: Modifier
    ) {
        val visibleDecodes = state.decodes.filter { msg ->
            (!state.filters.cqOnly || msg.isCq) &&
                (!state.filters.potaSotaOnly || msg.isPotaOrSota) &&
                (!state.filters.hideWorkedBefore || !msg.isWorkedBefore) &&
                msg.snrDb >= state.filters.minSnrDb
        }

        Column(modifier = modifier.fillMaxSize()) {
            // Cycle progress bar (crucial for synchronous slots)
            LinearProgressIndicator(
                progress = { state.cycleProgress },
                color = if (state.isCurrentlyTransmittingSlot) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().height(5.dp)
            )

            // Quick mode & filter chip bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = state.activeMode == ModeId.FT8,
                    onClick = { onSwitchSubMode(ModeId.FT8) },
                    label = { Text("FT8 15s", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = state.activeMode == ModeId.FT4,
                    onClick = { onSwitchSubMode(ModeId.FT4) },
                    label = { Text("FT4 7.5s", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = state.activeMode == ModeId.FT2,
                    onClick = { onSwitchSubMode(ModeId.FT2) },
                    label = { Text("FT2 3.8s", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = state.activeMode == ModeId.WSPR,
                    onClick = { onSwitchSubMode(ModeId.WSPR) },
                    label = { Text("WSPR", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = false,
                    onClick = onTriggerSotamatSpot,
                    label = { Text("SOTAmat", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = state.filters.cqOnly,
                    onClick = { onUpdateFilters { it.copy(cqOnly = !it.cqOnly) } },
                    label = { Text("Solo CQ", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = state.filters.potaSotaOnly,
                    onClick = { onUpdateFilters { it.copy(potaSotaOnly = !it.potaSotaOnly) } },
                    label = { Text("POTA/SOTA", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = state.holdTxFreq,
                    onClick = { onCommand(ModeCommand.SetHoldTxFreq(!state.holdTxFreq)) },
                    label = { Text("Hold TX", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = state.qsoLockEnabled,
                    onClick = { onCommand(ModeCommand.SetQsoLock(!state.qsoLockEnabled)) },
                    label = { Text("QSO Lock", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = state.filters.cardViewMode,
                    onClick = { onUpdateFilters { it.copy(cardViewMode = !it.cardViewMode) } },
                    label = { Text(if (state.filters.cardViewMode) "Tarjetas" else "Lista", fontSize = 11.sp) }
                )
            }

            if (widthSizeClass == WindowWidthSizeClass.Expanded) {
                // TABLET HORIZONTAL: Dual-pane console (Band Activity left | Directed + QSO Control right)
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    DecodeFeedPane(
                        decodes = visibleDecodes,
                        cardView = state.filters.cardViewMode,
                        onCall = { msg ->
                            msg.callerCallsign?.let {
                                onCommand(ModeCommand.SelectCallsign(it, msg.audioFreqHz, msg.gridOrReport))
                            }
                        },
                        onQueueOrWnp = { msg ->
                            msg.callerCallsign?.let {
                                if (msg.isCq) onCommand(ModeCommand.QueueCallsign(it, msg.audioFreqHz))
                                else onArmWaitAndPounce(it, msg.audioFreqHz)
                            }
                        },
                        modifier = Modifier.weight(1.3f).fillMaxHeight()
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Dirigidos a ${state.myCallsign}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        DecodeFeedPane(
                            decodes = state.directedToMe,
                            cardView = false,
                            onCall = { msg ->
                                msg.callerCallsign?.let {
                                    onCommand(ModeCommand.SelectCallsign(it, msg.audioFreqHz, msg.gridOrReport))
                                }
                            },
                            onQueueOrWnp = {},
                            modifier = Modifier.weight(1f)
                        )
                        QsoControlDock(
                            state = state,
                            onCommand = onCommand,
                            onPickFreeTxSlot = onPickFreeTxSlot,
                            onSimulateCycleNow = onSimulateCycleNow
                        )
                    }
                }
            } else {
                // SMARTPHONE COMPACT / MEDIUM: Single thumb-friendly list + bottom control dock
                DecodeFeedPane(
                    decodes = visibleDecodes,
                    cardView = state.filters.cardViewMode,
                    onCall = { msg ->
                        msg.callerCallsign?.let {
                            onCommand(ModeCommand.SelectCallsign(it, msg.audioFreqHz, msg.gridOrReport))
                        }
                    },
                    onQueueOrWnp = { msg ->
                        msg.callerCallsign?.let {
                            if (msg.isCq) onCommand(ModeCommand.QueueCallsign(it, msg.audioFreqHz))
                            else onArmWaitAndPounce(it, msg.audioFreqHz)
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                QsoControlDock(
                    state = state,
                    onCommand = onCommand,
                    onPickFreeTxSlot = onPickFreeTxSlot,
                    onSimulateCycleNow = onSimulateCycleNow
                )
            }
        }
    }

    override fun onWaterfallTap(audioFreqHz: Float, isLongPress: Boolean, onCommand: (ModeCommand) -> Unit) {
        if (isLongPress) {
            onCommand(ModeCommand.SetTxFrequency(audioFreqHz))
        } else {
            onCommand(ModeCommand.SetRxFrequency(audioFreqHz))
        }
    }
}

@Composable
private fun DecodeFeedPane(
    decodes: List<FtDecodedMessage>,
    cardView: Boolean,
    onCall: (FtDecodedMessage) -> Unit,
    onQueueOrWnp: (FtDecodedMessage) -> Unit,
    modifier: Modifier = Modifier
) {
    if (decodes.isEmpty()) {
        Column(
            modifier = modifier.padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Esperando decodificaciones...", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "En Modo Simulador pulsa 'Simular Ciclo' abajo para practicar un QSO completo sin radio.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(decodes, key = { it.id }) { msg ->
            if (cardView) {
                FtTouchCard(msg = msg, onCall = { onCall(msg) }, onQueue = { onQueueOrWnp(msg) })
            } else {
                FtCompactLine(msg = msg, onCall = { onCall(msg) })
            }
        }
    }
}

@Composable
private fun FtTouchCard(
    msg: FtDecodedMessage,
    onCall: () -> Unit,
    onQueue: () -> Unit
) {
    val bg = when {
        msg.isDirectedToMe -> Color(0xFF7F1D1D)
        msg.isPotaOrSota -> Color(0xFF1E3A5F)
        msg.isCq -> Color(0xFF0E3A25)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = bg),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onCall)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = msg.rawText,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                    if (msg.isPotaOrSota) {
                        Text(
                            text = "PORTABLE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFFFBBF24))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                val meta = buildString {
                    append("${msg.utcTimeLabel}Z · ${msg.audioFreqHz.toInt()} Hz · DT ${String.format("%.1f", msg.dtSec)}s")
                    msg.dxccName?.let { append(" · $it") }
                    msg.distanceKm?.let { append(" · ${it}km") }
                    msg.azimuthDeg?.let { append(" ${it}°") }
                }
                Text(meta, fontSize = 10.sp, color = Color.White.copy(alpha = 0.78f))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (msg.snrDb >= 0) "+" else ""}${msg.snrDb} dB",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = if (msg.snrDb >= -10) Color(0xFF4ADE80) else Color(0xFFFBBF24)
                )
                Text(
                    text = "+Cola/W&P",
                    fontSize = 10.sp,
                    color = Color(0xFF7DD3FC),
                    modifier = Modifier.clickable(onClick = onQueue).padding(top = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun FtCompactLine(msg: FtDecodedMessage, onCall: () -> Unit) {
    val bg = when {
        msg.isDirectedToMe -> Color(0xFF7F1D1D)
        msg.isCq -> Color(0xFF0E3A25)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .clickable(onClick = onCall)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "${msg.utcTimeLabel} ${String.format("%+3d", msg.snrDb)} ${String.format("%4d", msg.audioFreqHz.toInt())} ${msg.rawText}",
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = Color.White
        )
    }
}

@Composable
private fun QsoControlDock(
    state: FtModeState,
    onCommand: (ModeCommand) -> Unit,
    onPickFreeTxSlot: () -> Unit,
    onSimulateCycleNow: () -> Unit
) {
    Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TX: ${state.pendingTxMessage}",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = if (state.txEnabled) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "RX ${state.rxFreqHz.toInt()} / TX ${state.txFreqHz.toInt()} Hz",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (state.pileupQueue.isNotEmpty() || state.waitAndPounceTarget != null) {
                val info = buildString {
                    state.waitAndPounceTarget?.let { append("W&P: $it  ") }
                    if (state.pileupQueue.isNotEmpty()) {
                        append("Cola (${state.pileupQueue.size}): ${state.pileupQueue.joinToString { it.callsign }}")
                    }
                }
                Text(info, fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onCommand(ModeCommand.StartCq(null)) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("CQ", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onCommand(ModeCommand.StartCq("POTA")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("CQ POTA", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = onPickFreeTxSlot,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Hueco TX", fontSize = 11.sp)
                }
                Button(
                    onClick = { onCommand(ModeCommand.ToggleTxEnabled(!state.txEnabled)) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.txEnabled) Color(0xFFDC2626) else Color(0xFF16A34A)
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (state.txEnabled) "STOP" else "TX ON", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            if (state.simulatorMode) {
                OutlinedButton(onClick = onSimulateCycleNow, modifier = Modifier.fillMaxWidth()) {
                    Text("Simular Siguiente Ciclo FT (Práctica sin Radio)", fontSize = 12.sp)
                }
            }
        }
    }
}

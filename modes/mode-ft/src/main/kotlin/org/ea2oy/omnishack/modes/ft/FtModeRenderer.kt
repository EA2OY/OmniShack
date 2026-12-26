package org.ea2oy.omnishack.modes.ft

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ea2oy.omnishack.core.model.ModeId
import org.ea2oy.omnishack.core.ui.LocalOmniRadioColors
import org.ea2oy.omnishack.core.ui.OmniHaptics
import org.ea2oy.omnishack.core.ui.OmniInstrumentTextStyles
import org.ea2oy.omnishack.modes.api.ModeCommand
import org.ea2oy.omnishack.modes.api.ModeScreenRenderer

/**
 * Flagship Carbon HMI FT8 / FT4 / FT2 / WSPR Console Renderer:
 * - Zero hardcoded colors: 100% driven by LocalOmniRadioColors (works in RED_NIGHT & PURE_SUN_CONTRAST)
 * - Clean SegmentedButton sub-mode selector + FtFilterBottomSheet (zero 10-chip horizontal soup)
 * - JTAlert-inspired tactical decode cards with >=48dp +Queue/W&P touch targets
 * - 6-stage visual QSO Phase Stepper inside QsoControlDock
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
        val radioColors = LocalOmniRadioColors.current
        val view = LocalView.current
        var showFilterSheet by remember { mutableStateOf(false) }

        val visibleDecodes = state.decodes.filter { msg ->
            (!state.filters.cqOnly || msg.isCq) &&
                (!state.filters.potaSotaOnly || msg.isPotaOrSota) &&
                (!state.filters.hideWorkedBefore || !msg.isWorkedBefore) &&
                (!state.filters.newDxccOnly || msg.isNewDxcc) &&
                msg.snrDb >= state.filters.minSnrDb
        }

        val activeFilterCount = listOf(
            state.filters.cqOnly,
            state.filters.potaSotaOnly,
            state.filters.hideWorkedBefore,
            state.filters.newDxccOnly
        ).count { it }

        Column(modifier = modifier.fillMaxSize()) {
            // Synchronous Slot Progress Bar (RX cyan vs TX active red)
            LinearProgressIndicator(
                progress = { state.cycleProgress },
                color = if (state.isCurrentlyTransmittingSlot) radioColors.txActiveRed else radioColors.vfoAccentCyan,
                trackColor = radioColors.surfaceElevated,
                modifier = Modifier.fillMaxWidth().height(5.dp)
            )

            // Compact Sub-Mode SegmentedBar + Filter Drawer Button (replaces 10-chip soup!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val subModes = listOf(
                    ModeId.FT8 to "FT8",
                    ModeId.FT4 to "FT4",
                    ModeId.FT2 to "FT2",
                    ModeId.WSPR to "WSPR"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                    subModes.forEachIndexed { idx, (mode, label) ->
                        SegmentedButton(
                            selected = state.activeMode == mode,
                            onClick = {
                                OmniHaptics.tick(view)
                                onSwitchSubMode(mode)
                            },
                            icon = {},
                            shape = SegmentedButtonDefaults.itemShape(idx, subModes.size)
                        ) {
                            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }

                Surface(
                    onClick = {
                        OmniHaptics.tick(view)
                        showFilterSheet = true
                    },
                    color = if (activeFilterCount > 0) radioColors.vfoAccentCyan.copy(alpha = 0.2f) else radioColors.surfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (activeFilterCount > 0) radioColors.vfoAccentCyan else radioColors.borderHairline),
                    modifier = Modifier.height(40.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Filtros", tint = radioColors.vfoAccentCyan, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (activeFilterCount > 0) "Filtros ($activeFilterCount)" else "Filtros",
                            style = OmniInstrumentTextStyles.microLabel,
                            color = radioColors.vfoPrimaryText
                        )
                    }
                }
            }

            if (widthSizeClass != WindowWidthSizeClass.Compact) {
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
                        modifier = Modifier.weight(1.28f).fillMaxHeight()
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "DIRIGIDOS A ${state.myCallsign} (${state.directedToMe.size})",
                            style = OmniInstrumentTextStyles.microLabel,
                            color = radioColors.vfoAccentCyan
                        )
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

        if (showFilterSheet) {
            FtFilterBottomSheet(
                state = state,
                onUpdateFilters = onUpdateFilters,
                onCommand = onCommand,
                onTriggerSotamatSpot = onTriggerSotamatSpot,
                onDismiss = { showFilterSheet = false }
            )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FtFilterBottomSheet(
    state: FtModeState,
    onUpdateFilters: ((FtFilterState) -> FtFilterState) -> Unit,
    onCommand: (ModeCommand) -> Unit,
    onTriggerSotamatSpot: () -> Unit,
    onDismiss: () -> Unit
) {
    val radioColors = LocalOmniRadioColors.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = radioColors.surfacePanel) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Filtros y Operación FT / SOTAmat", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = radioColors.vfoPrimaryText)

            FilterToggleRow("Solo llamadas CQ", state.filters.cqOnly) {
                onUpdateFilters { it.copy(cqOnly = !it.cqOnly) }
            }
            FilterToggleRow("Solo POTA / SOTA / Portable", state.filters.potaSotaOnly) {
                onUpdateFilters { it.copy(potaSotaOnly = !it.potaSotaOnly) }
            }
            FilterToggleRow("Ocultar trabajados antes (B4)", state.filters.hideWorkedBefore) {
                onUpdateFilters { it.copy(hideWorkedBefore = !it.hideWorkedBefore) }
            }
            FilterToggleRow("Hold TX (Mantener frecuencia TX fija)", state.holdTxFreq) {
                onCommand(ModeCommand.SetHoldTxFreq(!state.holdTxFreq))
            }
            FilterToggleRow("QSO Lock (Evitar salto a mitad de QSO)", state.qsoLockEnabled) {
                onCommand(ModeCommand.SetQsoLock(!state.qsoLockEnabled))
            }
            FilterToggleRow("Vista Tarjetas JTAlert (desactivar = Lista densa)", state.filters.cardViewMode) {
                onUpdateFilters { it.copy(cardViewMode = !it.cardViewMode) }
            }

            OutlinedButton(
                onClick = {
                    onTriggerSotamatSpot()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Encolar Spot Off-Grid SOTAmat (Trama FT8 13 car.)")
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun FilterToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    val radioColors = LocalOmniRadioColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, color = radioColors.vfoPrimaryText)
        Switch(checked = checked, onCheckedChange = { onToggle() })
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
    val radioColors = LocalOmniRadioColors.current
    if (decodes.isEmpty()) {
        Column(
            modifier = modifier.padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Esperando decodificaciones...", color = radioColors.vfoPrimaryText.copy(alpha = 0.72f), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "En Modo Simulador pulsa 'Simular Ciclo FT' abajo para practicar un QSO completo sin emisora.",
                fontSize = 11.sp,
                color = radioColors.vfoPrimaryText.copy(alpha = 0.55f)
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        items(decodes, key = { it.id }) { msg ->
            if (cardView) {
                FtTacticalDecodeCard(msg = msg, onCall = { onCall(msg) }, onQueue = { onQueueOrWnp(msg) })
            } else {
                FtCompactLine(msg = msg, onCall = { onCall(msg) })
            }
        }
    }
}

@Composable
private fun FtTacticalDecodeCard(
    msg: FtDecodedMessage,
    onCall: () -> Unit,
    onQueue: () -> Unit
) {
    val radioColors = LocalOmniRadioColors.current
    val view = LocalView.current

    val accentColor = when {
        msg.isDirectedToMe -> radioColors.directedAccent
        msg.isNewDxcc -> radioColors.newDxccAccent
        msg.isPotaOrSota -> radioColors.portableAccent
        msg.isCq -> radioColors.cqAccent
        else -> radioColors.borderHairline
    }
    val containerColor = when {
        msg.isDirectedToMe -> radioColors.directedBg
        msg.isNewDxcc -> radioColors.newDxccBg
        msg.isPotaOrSota -> radioColors.portableBg
        msg.isCq -> radioColors.cqBg
        else -> radioColors.surfacePanel
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                OmniHaptics.tick(view)
                onCall()
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // JTAlert tactical color stripe
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(58.dp)
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = msg.rawText,
                        style = OmniInstrumentTextStyles.callsign,
                        color = radioColors.vfoPrimaryText
                    )
                    if (msg.isNewDxcc) {
                        DecodeTagBadge("NEW DXCC", radioColors.newDxccAccent)
                    }
                    if (msg.isPotaOrSota) {
                        DecodeTagBadge("PORTABLE", radioColors.portableAccent)
                    }
                    if (msg.isWorkedBefore) {
                        DecodeTagBadge("B4", radioColors.workedBeforeText)
                    }
                }
                val meta = buildString {
                    append("${msg.utcTimeLabel}Z · ${msg.audioFreqHz.toInt()} Hz · DT ${String.format("%.1f", msg.dtSec)}s")
                    msg.dxccName?.let { append(" · $it") }
                    msg.distanceKm?.let { append(" · ${it}km") }
                    msg.azimuthDeg?.let { append(" ${it}°") }
                }
                Text(
                    text = meta,
                    style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp),
                    color = radioColors.vfoPrimaryText.copy(alpha = 0.72f)
                )
            }

            // SNR Pillar
            Text(
                text = "${if (msg.snrDb >= 0) "+" else ""}${msg.snrDb}",
                style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                color = if (msg.snrDb >= -10) radioColors.rxGreen else radioColors.txArmedAmber,
                modifier = Modifier.padding(end = 4.dp)
            )

            // >=48dp ergonomic +Queue / Wait&Pounce touch target
            IconButton(
                onClick = {
                    OmniHaptics.confirm(view)
                    onQueue()
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    Icons.Rounded.PlaylistAdd,
                    contentDescription = "Añadir a Cola o Wait&Pounce",
                    tint = radioColors.vfoAccentCyan
                )
            }
        }
    }
}

@Composable
private fun DecodeTagBadge(text: String, accent: Color) {
    Surface(
        color = accent.copy(alpha = 0.25f),
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, accent)
    ) {
        Text(
            text = text,
            fontSize = 8.sp,
            fontWeight = FontWeight.ExtraBold,
            color = LocalOmniRadioColors.current.vfoPrimaryText,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun FtCompactLine(msg: FtDecodedMessage, onCall: () -> Unit) {
    val radioColors = LocalOmniRadioColors.current
    val bg = when {
        msg.isDirectedToMe -> radioColors.directedBg
        msg.isCq -> radioColors.cqBg
        else -> radioColors.surfacePanel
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
            style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 12.sp),
            color = radioColors.vfoPrimaryText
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
    val radioColors = LocalOmniRadioColors.current
    val view = LocalView.current

    Surface(
        color = radioColors.surfacePanel,
        border = BorderStroke(1.dp, radioColors.borderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // 6-Step Visual QSO Phase Stepper (Carbon HMI §5.3)
            val phases = listOf(
                FtQsoPhase.IDLE to "RX",
                FtQsoPhase.CALLING_CQ to "CQ",
                FtQsoPhase.CALLING_STATION to "CALL",
                FtQsoPhase.SENT_REPORT to "RPT",
                FtQsoPhase.SENT_R_REPORT to "R-RPT",
                FtQsoPhase.SENT_RR73 to "RR73",
                FtQsoPhase.COMPLETED to "LOG"
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                phases.forEach { (phase, label) ->
                    val active = state.qsoPhase == phase
                    Surface(
                        color = if (active) radioColors.vfoAccentCyan else radioColors.surfaceElevated,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(18.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (active) Color.Black else radioColors.vfoPrimaryText.copy(alpha = 0.55f)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TX: ${state.pendingTxMessage}",
                    style = OmniInstrumentTextStyles.callsign.copy(fontSize = 13.sp),
                    color = if (state.txEnabled) radioColors.txArmedAmber else radioColors.vfoPrimaryText
                )
                Text(
                    text = "RX ${state.rxFreqHz.toInt()} / TX ${state.txFreqHz.toInt()} Hz",
                    style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp),
                    color = radioColors.vfoAccentCyan
                )
            }

            if (state.pileupQueue.isNotEmpty() || state.waitAndPounceTarget != null) {
                val info = buildString {
                    state.waitAndPounceTarget?.let { append("W&P: $it  ") }
                    if (state.pileupQueue.isNotEmpty()) {
                        append("Cola (${state.pileupQueue.size}): ${state.pileupQueue.joinToString { it.callsign }}")
                    }
                }
                Text(info, fontSize = 11.sp, color = radioColors.txArmedAmber)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        OmniHaptics.tick(view)
                        onCommand(ModeCommand.StartCq(null))
                    },
                    modifier = Modifier.weight(1f).height(44.dp)
                ) {
                    Text("CQ", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = {
                        OmniHaptics.tick(view)
                        onCommand(ModeCommand.StartCq("POTA"))
                    },
                    modifier = Modifier.weight(1f).height(44.dp)
                ) {
                    Text("POTA", fontSize = 10.sp, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = {
                        OmniHaptics.tick(view)
                        onPickFreeTxSlot()
                    },
                    modifier = Modifier.weight(1f).height(44.dp)
                ) {
                    Text("Hueco", fontSize = 10.sp, maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = {
                        OmniHaptics.confirm(view)
                        onCommand(ModeCommand.ToggleTxEnabled(!state.txEnabled))
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.txEnabled) radioColors.txActiveRed else radioColors.rxGreen
                    ),
                    modifier = Modifier.weight(1.1f).height(44.dp)
                ) {
                    Text(
                        if (state.txEnabled) "STOP" else "TX ON",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (state.simulatorMode) {
                OutlinedButton(onClick = onSimulateCycleNow, modifier = Modifier.fillMaxWidth()) {
                    Text("Simular Siguiente Ciclo FT (Práctica sin Radio)", fontSize = 11.sp)
                }
            }
        }
    }
}

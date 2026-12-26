package org.ea2oy.omnishack.modes.voicekeyer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ea2oy.omnishack.core.ui.LocalOmniRadioColors
import org.ea2oy.omnishack.core.ui.OmniHaptics
import org.ea2oy.omnishack.core.ui.OmniInstrumentTextStyles

/**
 * Broadcast-Console Voice Keyer (DVK) Screen (Carbon HMI §5.4):
 * - PrimaryTabRow for the 4 DVK banks (RUN / S&P / POTA-SOTA / CUSTOM)
 * - Explicit "AIRE SEGURO" vs "GRABAR / EDITAR" mode guard so live contest taps can NEVER overwrite clips!
 * - Keyboard F1..F8 labeled pads + <15 ms emergency ABORT bar
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceKeyerScreen(
    state: VoiceKeyerState,
    widthSizeClass: WindowWidthSizeClass,
    onSelectBank: (DvkBank) -> Unit,
    onSelectBackend: (DvkBackendMode) -> Unit,
    onTriggerSlot: (Int) -> Unit,
    onToggleAutoCq: (Boolean, Int) -> Unit,
    onToggleBandpass: () -> Unit,
    onToggleAutoTrim: () -> Unit,
    onToggleLiveMicRecordSlot: (Int) -> Unit,
    onAbort: () -> Unit,
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
    val view = LocalView.current
    val columns = when (widthSizeClass) {
        WindowWidthSizeClass.Expanded -> 4
        WindowWidthSizeClass.Medium -> 3
        else -> 2
    }
    var editRecordMode by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxSize().padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Bank PrimaryTabRow
        PrimaryTabRow(
            selectedTabIndex = DvkBank.entries.indexOf(state.activeBank),
            containerColor = radioColors.surfacePanel
        ) {
            DvkBank.entries.forEach { bank ->
                Tab(
                    selected = state.activeBank == bank,
                    onClick = {
                        OmniHaptics.tick(view)
                        onSelectBank(bank)
                    },
                    text = { Text(bank.label, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                )
            }
        }

        // Broadcast Safety Toggle: AIRE SEGURO vs GRABAR/EDITAR + Backend selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1.25f)) {
                SegmentedButton(
                    selected = !editRecordMode,
                    onClick = { editRecordMode = false },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    icon = { Icon(Icons.Rounded.Shield, null, modifier = Modifier.size(14.dp)) }
                ) { Text("AIRE SEGURO", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                SegmentedButton(
                    selected = editRecordMode,
                    onClick = { editRecordMode = true },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    icon = { Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(14.dp)) }
                ) { Text("GRABAR/TEST", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            }

            FilterChip(
                selected = state.backendMode != DvkBackendMode.AUDIO_OBOE_WAV,
                onClick = {
                    val next = when (state.backendMode) {
                        DvkBackendMode.AUTO -> DvkBackendMode.ICOM_CIV_NATIVE
                        DvkBackendMode.ICOM_CIV_NATIVE -> DvkBackendMode.AUDIO_OBOE_WAV
                        DvkBackendMode.AUDIO_OBOE_WAV -> DvkBackendMode.AUTO
                    }
                    onSelectBackend(next)
                },
                label = {
                    Text(
                        when (state.backendMode) {
                            DvkBackendMode.AUTO -> "Auto"
                            DvkBackendMode.ICOM_CIV_NATIVE -> "CI-V"
                            DvkBackendMode.AUDIO_OBOE_WAV -> "WAV"
                        },
                        fontSize = 10.sp
                    )
                }
            )
            FilterChip(
                selected = state.dspOptions.bandpass300To2700Hz,
                onClick = onToggleBandpass,
                label = { Text("300-2.7k", fontSize = 10.sp) }
            )
        }

        // Status + Auto-CQ Console
        Card(
            colors = CardDefaults.cardColors(containerColor = radioColors.surfacePanel),
            border = BorderStroke(1.dp, if (state.playingSlotIndex != null) radioColors.txActiveRed else radioColors.borderHairline)
        ) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(state.statusMessage, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = radioColors.vfoPrimaryText)
                    FilterChip(
                        selected = state.dspOptions.autoTrimSilence,
                        onClick = onToggleAutoTrim,
                        label = { Text("Auto-Trim", fontSize = 9.sp) }
                    )
                }
                if (state.autoCqCountdownMs > 0L) {
                    val frac = (state.autoCqCountdownMs.toFloat() / (state.autoCqIntervalSec * 1000f)).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { frac },
                        color = radioColors.txArmedAmber,
                        modifier = Modifier.fillMaxWidth().height(5.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.autoCqEnabled,
                        onClick = { onToggleAutoCq(!state.autoCqEnabled, state.autoCqIntervalSec) },
                        label = { Text("Auto-CQ (${state.autoCqIntervalSec}s)", fontSize = 11.sp) }
                    )
                    Slider(
                        value = state.autoCqIntervalSec.toFloat(),
                        onValueChange = { onToggleAutoCq(state.autoCqEnabled, it.toInt()) },
                        valueRange = 1f..15f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Broadcast F1..F8 Tactile Pads
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(state.activeBankSlots, key = { "${it.bank}_${it.index1To8}" }) { slot ->
                val isPlaying = state.playingSlotIndex == slot.index1To8
                val isRecording = state.recordingSlotIndex == slot.index1To8
                val padBorder = when {
                    isRecording -> radioColors.txActiveRed
                    isPlaying -> radioColors.txActiveRed
                    editRecordMode -> radioColors.txArmedAmber
                    else -> radioColors.borderHairline
                }
                val padBg = when {
                    isRecording -> radioColors.txActiveRed.copy(alpha = 0.88f)
                    isPlaying -> radioColors.txActiveRed
                    editRecordMode -> radioColors.surfaceElevated
                    else -> Color(slot.colorHex).copy(alpha = 0.85f)
                }

                Surface(
                    onClick = {
                        if (editRecordMode) {
                            OmniHaptics.confirm(view)
                            onToggleLiveMicRecordSlot(slot.index1To8)
                        } else {
                            OmniHaptics.tick(view)
                            onTriggerSlot(slot.index1To8)
                        }
                    },
                    color = padBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(if (isPlaying || isRecording || editRecordMode) 2.dp else 1.dp, padBorder),
                    modifier = Modifier.height(94.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isRecording) "● REC F${slot.index1To8}" else "F${slot.index1To8}",
                                style = OmniInstrumentTextStyles.telemetry.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (isRecording) Color.White else if (editRecordMode) radioColors.txArmedAmber else Color.White.copy(alpha = 0.85f)
                            )
                            Icon(
                                imageVector = if (editRecordMode) Icons.Rounded.Mic else Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = if (isRecording) Color.White else if (editRecordMode) radioColors.txArmedAmber else Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = slot.label,
                            color = if (editRecordMode && !isRecording) radioColors.vfoPrimaryText else Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = when {
                                isRecording -> "HABLA AL MIC · Toca para GUARDAR"
                                editRecordMode -> "Toca para GRABAR MIC 48 kHz"
                                slot.hasRecording -> "${slot.durationMs} ms WAV listo"
                                else -> "Disparo CI-V 0x28 nativo"
                            },
                            color = if (isRecording) Color.White else if (editRecordMode) radioColors.txArmedAmber else Color.White.copy(alpha = 0.8f),
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        // Giant <15 ms ABORT button
        Button(
            onClick = {
                OmniHaptics.reject(view)
                onAbort()
            },
            colors = ButtonDefaults.buttonColors(containerColor = radioColors.txActiveRed),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) {
            Text("ABORTAR DVK / PTT OFF (<15 ms · ESC / VOL-)", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
        }
    }
}

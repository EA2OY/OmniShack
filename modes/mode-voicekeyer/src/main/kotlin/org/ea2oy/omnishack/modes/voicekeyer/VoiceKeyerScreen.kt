package org.ea2oy.omnishack.modes.voicekeyer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    onQuickSynthesizeDemoClip: (Int) -> Unit,
    onAbort: () -> Unit,
    modifier: Modifier = Modifier
) {
    val columns = if (widthSizeClass == WindowWidthSizeClass.Expanded) 4 else 2

    Column(
        modifier = modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Bank selector (RUN / S&P / POTA-SOTA / CUSTOM)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DvkBank.entries.forEach { bank ->
                FilterChip(
                    selected = state.activeBank == bank,
                    onClick = { onSelectBank(bank) },
                    label = { Text(bank.label, fontSize = 11.sp) }
                )
            }
        }

        // Backend & DSP controls
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DvkBackendMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.backendMode == mode,
                    onClick = { onSelectBackend(mode) },
                    label = {
                        Text(
                            when (mode) {
                                DvkBackendMode.AUTO -> "Auto"
                                DvkBackendMode.ICOM_CIV_NATIVE -> "CI-V 0x28"
                                DvkBackendMode.AUDIO_OBOE_WAV -> "WAV Oboe"
                            },
                            fontSize = 11.sp
                        )
                    }
                )
            }
            FilterChip(
                selected = state.dspOptions.bandpass300To2700Hz,
                onClick = onToggleBandpass,
                label = { Text("300-2700Hz", fontSize = 10.sp) }
            )
            FilterChip(
                selected = state.dspOptions.autoTrimSilence,
                onClick = onToggleAutoTrim,
                label = { Text("Auto-Trim", fontSize = 10.sp) }
            )
        }

        // Status + Auto-CQ countdown progress
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(state.statusMessage, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                if (state.autoCqCountdownMs > 0L) {
                    val frac = (state.autoCqCountdownMs.toFloat() / (state.autoCqIntervalSec * 1000f)).coerceIn(0f, 1f)
                    LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().height(6.dp))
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

        // Big tactile 8-slot DVK pad
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(state.activeBankSlots, key = { "${it.bank}_${it.index1To8}" }) { slot ->
                val isPlaying = state.playingSlotIndex == slot.index1To8
                Card(
                    onClick = { onTriggerSlot(slot.index1To8) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isPlaying) Color(0xFFDC2626) else Color(slot.colorHex)
                    ),
                    modifier = Modifier.height(92.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(slot.label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (slot.hasRecording) "${slot.durationMs} ms WAV" else "CI-V / Sin WAV",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 10.sp
                            )
                            OutlinedButton(
                                onClick = { onQuickSynthesizeDemoClip(slot.index1To8) },
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Grabar/Test", color = Color.White, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
        }

        // Giant <15 ms ABORT button
        Button(
            onClick = onAbort,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) {
            Text("ABORTAR DVK / PTT OFF (<15 ms)", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        }
    }
}

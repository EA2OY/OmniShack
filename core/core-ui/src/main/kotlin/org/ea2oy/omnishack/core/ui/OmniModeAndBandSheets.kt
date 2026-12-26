package org.ea2oy.omnishack.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.ea2oy.omnishack.core.model.Band

data class OmniModeDeckItem(
    val id: Int,
    val title: String,
    val subtitle: String,
    val category: String,
    val icon: ImageVector,
    val supportsWaterfall: Boolean = true
)

object OmniModeDeckCatalog {
    val allModes: List<OmniModeDeckItem> = listOf(
        OmniModeDeckItem(9, "Consola Remota SDR (Icom / Yaesu)", "Control total + Espectro RF 0x27 HD + Audio RX/TX", "Control & Voz", Icons.Rounded.Tune, false),
        OmniModeDeckItem(0, "FT8 / FT4 / FT2 / WSPR", "Señal débil síncrona + SOTAmat", "Señal Débil", Icons.Rounded.GraphicEq, true),
        OmniModeDeckItem(3, "JS8Call Chat", "Slow / Normal / Fast / Turbo + Inbox", "Señal Débil", Icons.Rounded.Chat, true),
        OmniModeDeckItem(5, "PSK / RTTY / CW / RSID", "Modos HF clásicos + XY Scope + Keyer", "Teclado HF & Voz", Icons.Rounded.Keyboard, true),
        OmniModeDeckItem(1, "Voice Keyer (DVK)", "Consola Contest/POTA CI-V + Oboe WAV", "Teclado HF & Voz", Icons.Rounded.Mic, false),
        OmniModeDeckItem(8, "FreeDV / NanoVNA", "RADE V1, FreeDATA ARQ y Carta de Smith", "Teclado HF & Voz", Icons.Rounded.CellTower, false),
        OmniModeDeckItem(2, "Satélites & QO-100", "Radar Polar, Doppler CAT, Hams.at y Rotores", "Espacio & Imagen", Icons.Rounded.SatelliteAlt, false),
        OmniModeDeckItem(6, "SSTV & ISS PD120", "Robot/Martin/Scottie/PD120 + HAMDRM", "Espacio & Imagen", Icons.Rounded.Image, true),
        OmniModeDeckItem(7, "Packet / APRS / Winlink", "AX.25, KISS TCP, ARDOP e ICS-213", "Campo & Datos", Icons.Rounded.Router, true),
        OmniModeDeckItem(4, "Portable & Balizas NCDXF", "POTA/SOTA/DME cerca + 18 Balizas IARU", "Campo & Datos", Icons.Rounded.Explore, false)
    )

    fun byId(id: Int): OmniModeDeckItem = allModes.firstOrNull { it.id == id } ?: allModes.first()
}

/**
 * Categorized Mode Deck BottomSheet replacing the 17-chip horizontal soup (Carbon HMI Redesign §4.2).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OmniModeDeckSheet(
    activeModeId: Int,
    onSelectMode: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val radioColors = LocalOmniRadioColors.current
    val view = LocalView.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = radioColors.surfacePanel
    ) {
        val grouped = remember { OmniModeDeckCatalog.allModes.groupBy { it.category } }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text("Selector de Modo — Mode Deck", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = radioColors.vfoPrimaryText)
            }
            grouped.forEach { (cat, items) ->
                item {
                    Text(cat.uppercase(), style = OmniInstrumentTextStyles.microLabel, color = radioColors.vfoAccentCyan)
                }
                items.forEach { item ->
                    item(key = item.id) {
                        val selected = item.id == activeModeId
                        Surface(
                            onClick = {
                                OmniHaptics.confirm(view)
                                onSelectMode(item.id)
                                onDismiss()
                            },
                            color = if (selected) radioColors.vfoAccentCyan.copy(alpha = 0.16f) else radioColors.surfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) radioColors.vfoAccentCyan else radioColors.borderHairline),
                            modifier = Modifier.fillMaxWidth().height(60.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(item.icon, contentDescription = item.title, tint = if (selected) radioColors.vfoAccentCyan else radioColors.vfoPrimaryText, modifier = Modifier.size(26.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = radioColors.vfoPrimaryText)
                                    Text(item.subtitle, fontSize = 11.sp, color = radioColors.vfoPrimaryText.copy(alpha = 0.72f))
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/**
 * Icom IC-7300 Style 3x5 Tactile Band Matrix BottomSheet covering all 13 bands + direct kHz tuning.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BandMatrixBottomSheet(
    currentBand: Band?,
    onSelectBand: (Band) -> Unit,
    onDirectTuneKhz: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    val radioColors = LocalOmniRadioColors.current
    val view = LocalView.current
    var directKhz by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = radioColors.surfacePanel
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Matriz de Bandas (160m – 70cm) & Sintonía Directa", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = radioColors.vfoPrimaryText)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = directKhz,
                    onValueChange = { directKhz = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Frecuencia directa (kHz, ej. 14230)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        directKhz.toDoubleOrNull()?.let { khz ->
                            OmniHaptics.confirm(view)
                            onDirectTuneKhz(khz)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("IR", fontWeight = FontWeight.Bold)
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 260.dp)
            ) {
                items(Band.entries) { band ->
                    val selected = band == currentBand
                    Surface(
                        onClick = {
                            OmniHaptics.tick(view)
                            onSelectBand(band)
                            onDismiss()
                        },
                        color = if (selected) radioColors.vfoAccentCyan.copy(alpha = 0.22f) else radioColors.surfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) radioColors.vfoAccentCyan else radioColors.borderHairline),
                        modifier = Modifier.height(56.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(4.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(band.label, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = if (selected) radioColors.vfoAccentCyan else radioColors.vfoPrimaryText)
                            Text(
                                String.format(java.util.Locale.US, "%.3f", band.ft8DialHz / 1_000_000.0),
                                style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 9.sp),
                                color = radioColors.vfoPrimaryText.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/**
 * Pocket-safe Lock Guard Overlay (Carbon HMI Redesign §5.8):
 * Immune to accidental thigh touches — requires holding unlock button for 2.0 continuous seconds!
 */
@Composable
fun PocketLockGuardOverlay(
    statusSummary: String,
    onUnlock: () -> Unit
) {
    val radioColors = LocalOmniRadioColors.current
    val view = LocalView.current
    var holding by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(holding) {
        if (holding) {
            val steps = 40
            for (i in 1..steps) {
                delay(50L) // 40 * 50ms = 2.0 seconds hold
                progress = i / steps.toFloat()
            }
            OmniHaptics.confirm(view)
            onUnlock()
        } else {
            progress = 0f
        }
    }

    val animatedProgress by animateFloatAsState(targetValue = progress, label = "pocketUnlock")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.94f))
            .pointerInput(Unit) { detectTapGestures { /* absorb all stray pocket taps */ } },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = "Bloqueado", tint = radioColors.txArmedAmber, modifier = Modifier.size(40.dp))
            Text("MODO BOLSILLO PROTEGIDO", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            Text(statusSummary, style = OmniInstrumentTextStyles.telemetry, color = radioColors.vfoAccentCyan)
            Text("Tecla física VOLUMEN ABAJO = STOP TX inmediato", color = radioColors.txArmedAmber, fontSize = 12.sp)

            Spacer(Modifier.height(10.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(116.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                holding = true
                                tryAwaitRelease()
                                holding = false
                            }
                        )
                    }
            ) {
                CircularProgressIndicator(
                    progress = { animatedProgress },
                    color = radioColors.rxGreen,
                    trackColor = radioColors.borderHairline,
                    strokeWidth = 6.dp,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = radioColors.surfaceElevated,
                    shape = RoundedCornerShape(58.dp),
                    border = BorderStroke(1.dp, radioColors.vfoAccentCyan),
                    modifier = Modifier.size(94.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (holding) "Soltar no...\n${(animatedProgress * 100).toInt()}%" else "MANTENER\n2 SEG",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

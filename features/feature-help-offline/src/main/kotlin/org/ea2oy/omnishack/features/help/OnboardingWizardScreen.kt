package org.ea2oy.omnishack.features.help

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class OnboardingDoor {
    CONNECT_RADIO,
    SWL_LISTEN_ONLY,
    SIMULATOR_SANDBOX
}

/**
 * 4-Step First-Run Onboarding Wizard (UX-MICROFEATURES-AND-HELP-SPEC §5.1):
 * 1) 3 Doors (Connect Radio / SWL / Simulator)
 * 2) Callsign + Maidenhead Grid
 * 3) Safety & Battery Guardrails (Volume Down = PTT OFF, DTR/RTS OFF, Unprocessed Audio)
 * 4) Ready to Operate!
 */
@Composable
fun OnboardingWizardScreen(
    initialCallsign: String,
    initialGrid: String,
    batteryOptimizationOk: Boolean,
    onComplete: (door: OnboardingDoor, callsign: String, grid: String) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var selectedDoor by remember { mutableStateOf(OnboardingDoor.SIMULATOR_SANDBOX) }
    var callsign by remember { mutableStateOf(initialCallsign) }
    var grid by remember { mutableStateOf(initialGrid) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Configuración Inicial OmniShack (${step + 1}/4)",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            when (step) {
                0 -> {
                    Text(
                        "Selecciona el modo de inicio de estación:",
                        fontSize = 13.sp
                    )
                    DoorCard(
                        title = "1. Conectar transceptor (USB / Hub / Jack)",
                        subtitle = "Icom, Yaesu, Kenwood, mcHF, QMX, Xiegu o tarjeta de sonido USB.",
                        selected = selectedDoor == OnboardingDoor.CONNECT_RADIO,
                        onClick = { selectedDoor = OnboardingDoor.CONNECT_RADIO }
                    )
                    DoorCard(
                        title = "2. Solo escucha (SWL / TX bloqueado)",
                        subtitle = "Decodifica mediante micrófono o cable de audio con PTT desactivado.",
                        selected = selectedDoor == OnboardingDoor.SWL_LISTEN_ONLY,
                        onClick = { selectedDoor = OnboardingDoor.SWL_LISTEN_ONLY }
                    )
                    DoorCard(
                        title = "3. Modo simulador (sin equipo conectado)",
                        subtitle = "Opera cascada, FT8/FT4, secuenciador automático y Logbook con señales locales.",
                        selected = selectedDoor == OnboardingDoor.SIMULATOR_SANDBOX,
                        onClick = { selectedDoor = OnboardingDoor.SIMULATOR_SANDBOX }
                    )
                }

                1 -> {
                    Text(
                        "Introduce tu indicativo y tu cuadrícula Maidenhead. Puedes modificarlos en cualquier momento desde Radio/Audio.",
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = callsign,
                        onValueChange = { callsign = it.uppercase().trim() },
                        label = { Text("Indicativo (ej. EA2OY o SWL)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = grid,
                        onValueChange = { grid = it.uppercase().trim() },
                        label = { Text("Locator Maidenhead (4 o 6 caracteres, ej. IN92)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                2 -> {
                    Text("Reglas de seguridad RF y operación en Android:", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("• Tecla física Volumen Abajo: corta el PTT de inmediato aunque la RFI bloquee la pantalla táctil.", fontSize = 12.sp)
                            Text("• Líneas serie USB: DTR y RTS se fijan en OFF antes de abrir el puerto.", fontSize = 12.sp)
                            Text("• Temporizador TOT: corta cualquier transmisión que supere el límite configurado.", fontSize = 12.sp)
                            Text(
                                text = if (batteryOptimizationOk) {
                                    "• Batería Android: sin restricciones activas."
                                } else {
                                    "• Batería Android: optimización activa. Configura OmniShack en Sin restricciones en Ajustes de Android."
                                },
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                3 -> {
                    Text("Estación configurada", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        "Inicio: ${selectedDoor.name}\nIndicativo: ${callsign.ifBlank { "EA2OY" }}\nLocator: ${grid.ifBlank { "IN92" }}",
                        fontSize = 13.sp
                    )
                    Text(
                        "La pestaña Doctor contiene guías offline de menús para Icom, Yaesu, mcHF, hubs USB y adaptadores Jack.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (step > 0) {
                OutlinedButton(onClick = { step-- }, modifier = Modifier.weight(1f)) {
                    Text("Atrás")
                }
            } else {
                OutlinedButton(
                    onClick = { onComplete(OnboardingDoor.SIMULATOR_SANDBOX, callsign.ifBlank { "EA2OY" }, grid.ifBlank { "IN92" }) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Omitir")
                }
            }
            Button(
                onClick = {
                    if (step < 3) {
                        step++
                    } else {
                        onComplete(selectedDoor, callsign.ifBlank { "EA2OY" }, grid.ifBlank { "IN92" })
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (step < 3) "Siguiente" else "Empezar a Operar")
            }
        }
    }
}

@Composable
private fun DoorCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

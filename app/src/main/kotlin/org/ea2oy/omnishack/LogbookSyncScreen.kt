package org.ea2oy.omnishack

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ea2oy.omnishack.core.sync.SyncService
import org.ea2oy.omnishack.core.sync.SyncServiceConfig
import org.ea2oy.omnishack.core.ui.LocalOmniRadioColors
import org.ea2oy.omnishack.core.ui.OmniInstrumentTextStyles

/**
 * Encrypted Cloud Logbook Synchronization Manager (QRZ, eQSL >=11.5s, ClubLog, Wavelog, HRDLog, LoTW).
 * Credentials are stored via Android Keystore AES-256-GCM (`SyncCredentialsStore`).
 */
@Composable
fun LogbookSyncScreen(
    controller: OmniShackController,
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
    val savedConfigs by controller.syncConfigs.collectAsState()
    val syncResults by controller.lastSyncResults.collectAsState()
    val syncStatus by controller.syncStatusMessage.collectAsState()
    var editableConfigs by remember(savedConfigs) { mutableStateOf(savedConfigs) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                color = radioColors.surfacePanel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, radioColors.borderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Sincronización Cloud Segura (Android Keystore AES-256-GCM)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = radioColors.vfoAccentCyan)
                    Text(syncStatus, style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 11.sp), color = radioColors.vfoPrimaryText)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { controller.saveSyncConfigs(editableConfigs) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Guardar Cuentas", fontSize = 11.sp)
                        }
                        Button(
                            onClick = {
                                controller.saveSyncConfigs(editableConfigs)
                                controller.syncRecentQsosNow()
                            },
                            modifier = Modifier.weight(1.2f)
                        ) {
                            Text("Sincronizar Ahora", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (syncResults.isNotEmpty()) {
            item {
                Surface(
                    color = radioColors.surfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, radioColors.borderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Últimos resultados de envío:", style = OmniInstrumentTextStyles.microLabel, color = radioColors.vfoAccentCyan)
                        syncResults.take(8).forEach { r ->
                            Text(
                                text = "${if (r.success) "✓" else "✗"} ${r.service.displayName} (HTTP ${r.httpCode}): ${r.message.take(70)}",
                                fontSize = 10.sp,
                                color = if (r.success) radioColors.rxGreen else radioColors.txArmedAmber
                            )
                        }
                    }
                }
            }
        }

        itemsIndexed(editableConfigs, key = { _, c -> c.service.name }) { idx, cfg ->
            Surface(
                color = radioColors.surfacePanel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (cfg.enabled) radioColors.vfoAccentCyan else radioColors.borderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(cfg.service.displayName, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = radioColors.vfoPrimaryText)
                            Text(
                                if (cfg.service == SyncService.EQSL_CC) "Rate-limit anti-ban ≥11.5 s activo" else cfg.endpointUrl,
                                fontSize = 10.sp,
                                color = radioColors.vfoPrimaryText.copy(alpha = 0.65f)
                            )
                        }
                        Switch(
                            checked = cfg.enabled,
                            onCheckedChange = { on ->
                                editableConfigs = editableConfigs.toMutableList().apply { this[idx] = cfg.copy(enabled = on) }
                            }
                        )
                    }

                    if (cfg.enabled) {
                        if (cfg.service == SyncService.WAVELOG_CLOUDLOG || cfg.service == SyncService.QSONET_ADIF) {
                            OutlinedTextField(
                                value = cfg.endpointUrl,
                                onValueChange = { v -> editableConfigs = editableConfigs.toMutableList().apply { this[idx] = cfg.copy(endpointUrl = v) } },
                                label = { Text(if (cfg.service == SyncService.QSONET_ADIF) "URL Endpoint ADIF (panel qsonet.es)" else "URL API Wavelog / Cloudlog") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (cfg.service in listOf(SyncService.QRZ_LOGBOOK, SyncService.CLUB_LOG, SyncService.WAVELOG_CLOUDLOG, SyncService.QSONET_ADIF)) {
                            OutlinedTextField(
                                value = cfg.apiKey,
                                onValueChange = { v -> editableConfigs = editableConfigs.toMutableList().apply { this[idx] = cfg.copy(apiKey = v) } },
                                label = { Text("API Key / Token") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (cfg.service == SyncService.QSONET_ADIF) {
                            Text(
                                "Introduce la URL de subida ADIF y la clave de tu panel en qsonet.es. También puedes exportar .adi desde Logbook o enviar por UDP 2237.",
                                fontSize = 10.sp,
                                color = radioColors.vfoPrimaryText.copy(alpha = 0.72f)
                            )
                        }
                        if (cfg.service !in listOf(SyncService.QRZ_LOGBOOK, SyncService.WAVELOG_CLOUDLOG, SyncService.QSONET_ADIF)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = cfg.username,
                                    onValueChange = { v -> editableConfigs = editableConfigs.toMutableList().apply { this[idx] = cfg.copy(username = v) } },
                                    label = { Text("Usuario / Email") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = cfg.password,
                                    onValueChange = { v -> editableConfigs = editableConfigs.toMutableList().apply { this[idx] = cfg.copy(password = v) } },
                                    label = { Text("Contraseña / Upload Code") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

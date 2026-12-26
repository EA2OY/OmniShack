package org.ea2oy.omnishack.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.ea2oy.omnishack.core.model.AudioLevelTelemetry
import org.ea2oy.omnishack.core.model.ClockStatus
import org.ea2oy.omnishack.core.model.HealthLevel
import org.ea2oy.omnishack.core.model.RigTelemetry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Flagship Icom/SDR-Control Style VFO Instrument Header (Carbon HMI Redesign §4.1):
 * - Dominant tabular VFO readout (14.074.00 MHz) with clickable Band Matrix & Mode Deck pills
 * - Active LSB sideband guardrail badge when operating digital modes in wrong sideband
 * - Calibrated segmented S-Meter (S1..S9..+40 dB) that auto-switches to Po / ALC / SWR during TX
 * - Compact 4-LED Health Cluster + live UTC clock (HH:MM:SS Z)
 * - Permanent >=48dp 3-state STOP TX safety button (RX / ARMED / TX)
 */
@Composable
fun OmniVfoInstrumentHeader(
    activeModeLabel: String,
    clockStatus: ClockStatus,
    audioTelemetry: AudioLevelTelemetry,
    rigTelemetry: RigTelemetry,
    txArmed: Boolean,
    maxAllowedClockMs: Int,
    batteryOptimizationOk: Boolean,
    isExpandedTablet: Boolean,
    onOpenBandMatrix: () -> Unit,
    onOpenModeDeck: () -> Unit,
    onOpenDoctor: () -> Unit,
    onOpenContextualHelp: () -> Unit,
    onTogglePocketLock: () -> Unit,
    onFixSidebandToUsbData: () -> Unit,
    onStopTxEmergency: () -> Unit,
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
    val view = LocalView.current

    var nowUtcMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowUtcMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val utcText = remember(nowUtcMs) {
        SimpleDateFormat("HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(nowUtcMs))
    }

    val clockLevel = clockStatus.healthFor(maxAllowedClockMs)
    val audioLevel = when {
        audioTelemetry.rxClipping -> HealthLevel.ERROR
        audioTelemetry.rxStreamActive && audioTelemetry.rxRmsDbfs > -62f -> HealthLevel.OK
        else -> HealthLevel.WARN
    }
    val catLevel = when {
        rigTelemetry.lastError != null -> HealthLevel.ERROR
        rigTelemetry.isWrongSidebandForDigital -> HealthLevel.WARN
        rigTelemetry.connected -> HealthLevel.OK
        else -> HealthLevel.WARN
    }
    val sysLevel = if (batteryOptimizationOk) HealthLevel.OK else HealthLevel.WARN

    val freqMhzWhole = rigTelemetry.frequencyHz / 1_000_000L
    val freqKhz = (rigTelemetry.frequencyHz % 1_000_000L) / 1_000L
    val freqTensHz = (rigTelemetry.frequencyHz % 1_000L) / 10L
    val mainFreqStr = String.format(Locale.US, "%d.%03d", freqMhzWhole, freqKhz)
    val subHzStr = String.format(Locale.US, ".%02d", freqTensHz)

    val isTx = rigTelemetry.isTransmitting || audioTelemetry.txStreamActive

    Surface(
        color = radioColors.surfacePanel,
        border = BorderStroke(1.dp, if (isTx) radioColors.txActiveRed else radioColors.borderHairline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // ROW 1: Band Pill | Giant Tabular VFO | Mode Deck Pill | (Tablet: Meter) | Permanent STOP TX >=48dp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Band Matrix Button
                Surface(
                    onClick = {
                        OmniHaptics.tick(view)
                        onOpenBandMatrix()
                    },
                    color = radioColors.surfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, radioColors.vfoAccentCyan.copy(alpha = 0.5f)),
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = rigTelemetry.currentBand?.label ?: "VFO",
                            style = OmniInstrumentTextStyles.telemetry,
                            fontWeight = FontWeight.ExtraBold,
                            color = radioColors.vfoAccentCyan
                        )
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Banda", tint = radioColors.vfoAccentCyan, modifier = Modifier.size(18.dp))
                    }
                }

                // Giant Tabular VFO Frequency Display
                Column(
                    modifier = Modifier
                        .clickable { onOpenBandMatrix() }
                        .padding(horizontal = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = mainFreqStr,
                            style = OmniInstrumentTextStyles.vfoMhz.copy(fontSize = if (isExpandedTablet) 30.sp else 22.sp),
                            color = if (isTx) radioColors.txActiveRed else radioColors.vfoPrimaryText
                        )
                        Text(
                            text = subHzStr,
                            style = OmniInstrumentTextStyles.vfoSubHz.copy(fontSize = if (isExpandedTablet) 18.sp else 14.sp),
                            color = radioColors.vfoPrimaryText.copy(alpha = 0.72f),
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (rigTelemetry.connected) rigTelemetry.rigName.take(18) else "VOX / Simulador",
                            style = OmniInstrumentTextStyles.microLabel,
                            color = radioColors.vfoPrimaryText.copy(alpha = 0.65f)
                        )
                        Text(
                            text = utcText,
                            style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp),
                            color = radioColors.vfoAccentCyan
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                // Mode Deck Button (or pulsing LSB Guardrail warning!)
                val wrongLsb = rigTelemetry.isWrongSidebandForDigital
                Surface(
                    onClick = {
                        OmniHaptics.tick(view)
                        if (wrongLsb) onFixSidebandToUsbData() else onOpenModeDeck()
                    },
                    color = if (wrongLsb) radioColors.txArmedAmber else radioColors.surfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (wrongLsb) radioColors.txActiveRed else radioColors.borderHairline),
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        if (wrongLsb) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = "LSB", tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("¡LSB!→USB", style = OmniInstrumentTextStyles.microLabel, color = Color.Black)
                        } else {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(activeModeLabel, style = OmniInstrumentTextStyles.microLabel, color = radioColors.vfoPrimaryText)
                                Text(rigTelemetry.modulation.name, fontSize = 9.sp, color = radioColors.vfoAccentCyan)
                            }
                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Modos", tint = radioColors.vfoPrimaryText, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Permanent >=48dp 3-State STOP TX Button (RX / ARMED / TX)
                val stopBg = when {
                    isTx -> radioColors.txActiveRed
                    txArmed -> radioColors.txArmedAmber
                    else -> radioColors.surfaceElevated
                }
                val stopFg = if (isTx || txArmed) Color.White else radioColors.vfoPrimaryText.copy(alpha = 0.7f)
                Surface(
                    onClick = {
                        OmniHaptics.reject(view)
                        onStopTxEmergency()
                    },
                    color = stopBg,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (isTx) Color.White else radioColors.borderHairline),
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = "STOP TX", tint = stopFg, modifier = Modifier.size(18.dp))
                        Text(
                            text = when {
                                isTx -> "STOP TX"
                                txArmed -> "ARMED"
                                else -> "RX"
                            },
                            style = OmniInstrumentTextStyles.microLabel,
                            color = stopFg
                        )
                    }
                }
            }

            // ROW 2: Calibrated Segmented S-Meter / Po-ALC-SWR | 4-LED Health Cluster | Pocket & Help buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OmniCalibratedSegmentedMeter(
                    rigTelemetry = rigTelemetry,
                    audioTelemetry = audioTelemetry,
                    modifier = Modifier.weight(1f)
                )

                // Compact 4-LED Health Cluster (tap opens Doctor)
                Surface(
                    onClick = onOpenDoctor,
                    color = radioColors.surfaceElevated,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, radioColors.borderHairline)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        LedDot("C", clockLevel)
                        LedDot("A", audioLevel)
                        LedDot("R", catLevel)
                        LedDot("S", sysLevel)
                    }
                }

                IconButton(onClick = onTogglePocketLock, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.ScreenLockPortrait, contentDescription = "Modo Bolsillo", tint = radioColors.vfoPrimaryText.copy(alpha = 0.8f), modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = onOpenContextualHelp, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = "Ayuda rápida", tint = radioColors.vfoAccentCyan, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}

@Composable
private fun LedDot(code: String, level: HealthLevel) {
    val radioColors = LocalOmniRadioColors.current
    val c = when (level) {
        HealthLevel.OK -> radioColors.rxGreen
        HealthLevel.WARN -> radioColors.txArmedAmber
        HealthLevel.ERROR -> radioColors.txActiveRed
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Surface(color = c, shape = CircleShape, modifier = Modifier.size(7.dp)) {}
        Text(code, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = radioColors.vfoPrimaryText.copy(alpha = 0.8f))
    }
}

/**
 * Calibrated Segmented Instrument Meter:
 * - In RX: S1..S9..+40dB segmented bar + RX AF dBFS badge
 * - In TX: Auto-switches to Po / ALC / SWR bars (like an IC-7300!)
 */
@Composable
fun OmniCalibratedSegmentedMeter(
    rigTelemetry: RigTelemetry,
    audioTelemetry: AudioLevelTelemetry,
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
    val isTx = rigTelemetry.isTransmitting || audioTelemetry.txStreamActive

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = if (isTx) "ALC/SWR" else "S-MTR",
            style = OmniInstrumentTextStyles.microLabel.copy(fontSize = 9.sp),
            color = if (isTx) radioColors.txActiveRed else radioColors.vfoAccentCyan
        )

        val levelFraction = if (isTx) {
            (rigTelemetry.alcRaw / 255f).coerceIn(0f, 1f)
        } else {
            val sFrac = rigTelemetry.sMeterRaw / 255f
            if (sFrac > 0.01f) sFrac else ((audioTelemetry.rxRmsDbfs + 60f) / 60f).coerceIn(0f, 1f)
        }

        Canvas(modifier = Modifier.weight(1f).height(14.dp)) {
            val segments = 20
            val gap = 2.dp.toPx()
            val segW = (size.width - gap * (segments - 1)) / segments
            val litCount = (levelFraction * segments).toInt()
            for (i in 0 until segments) {
                val active = i < litCount
                val segColor = when {
                    i >= 16 -> radioColors.txActiveRed
                    i >= 11 -> radioColors.txArmedAmber
                    else -> radioColors.rxGreen
                }
                drawRoundRect(
                    color = if (active) segColor else radioColors.borderHairline.copy(alpha = 0.55f),
                    topLeft = Offset(i * (segW + gap), 1f),
                    size = Size(segW, size.height - 2f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }

        Text(
            text = if (isTx) {
                "P:${rigTelemetry.rfPowerPercent}%"
            } else {
                "${audioTelemetry.rxRmsDbfs.toInt()}dB"
            },
            style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp),
            color = if (audioTelemetry.rxClipping) radioColors.txActiveRed else radioColors.vfoPrimaryText.copy(alpha = 0.85f)
        )
    }
}

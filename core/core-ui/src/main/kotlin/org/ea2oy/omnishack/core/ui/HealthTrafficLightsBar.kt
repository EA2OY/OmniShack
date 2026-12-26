package org.ea2oy.omnishack.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ea2oy.omnishack.core.model.AudioLevelTelemetry
import org.ea2oy.omnishack.core.model.ClockStatus
import org.ea2oy.omnishack.core.model.HealthLevel
import org.ea2oy.omnishack.core.model.RigTelemetry

/**
 * The 4 Permanent Clickable Traffic Lights Header (UX-MICROFEATURES-AND-HELP-SPEC §2.1)
 * + always-accessible emergency STOP TX button.
 */
@Composable
fun HealthTrafficLightsBar(
    clockStatus: ClockStatus,
    audioTelemetry: AudioLevelTelemetry,
    rigTelemetry: RigTelemetry,
    maxAllowedClockMs: Int,
    batteryOptimizationOk: Boolean,
    onOpenDoctor: () -> Unit,
    onStopTxEmergency: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clockHealth = clockStatus.healthFor(maxAllowedClockMs)
    val audioHealth = when {
        audioTelemetry.rxClipping || audioTelemetry.otherAppPlaybackWarning -> HealthLevel.ERROR
        !audioTelemetry.rxStreamActive -> HealthLevel.WARN
        audioTelemetry.rxRmsDbfs < -75f -> HealthLevel.WARN
        else -> HealthLevel.OK
    }
    val catHealth = when {
        rigTelemetry.bandWarning != null || rigTelemetry.lastError != null -> HealthLevel.ERROR
        !rigTelemetry.connected -> HealthLevel.WARN
        else -> HealthLevel.OK
    }
    val sysHealth = if (batteryOptimizationOk) HealthLevel.OK else HealthLevel.WARN

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                TrafficLightChip("Reloj", clockStatus.badgeText, clockHealth, onOpenDoctor)
                TrafficLightChip("Audio", "${audioTelemetry.rxRmsDbfs.toInt()}dB", audioHealth, onOpenDoctor)
                TrafficLightChip(
                    "CAT",
                    if (rigTelemetry.connected) "${rigTelemetry.frequencyHz / 1000}k" else "OFF",
                    catHealth,
                    onOpenDoctor
                )
                TrafficLightChip("Sis", if (batteryOptimizationOk) "OK" else "Doze", sysHealth, onOpenDoctor)
            }

            if (rigTelemetry.isTransmitting) {
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = onStopTxEmergency,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("STOP TX", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun TrafficLightChip(
    label: String,
    value: String,
    level: HealthLevel,
    onClick: () -> Unit
) {
    val dotColor = when (level) {
        HealthLevel.OK -> Color(0xFF22C55E)
        HealthLevel.WARN -> Color(0xFFF59E0B)
        HealthLevel.ERROR -> Color(0xFFEF4444)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(Modifier.width(4.dp))
        Column {
            Text(label, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 10.sp)
            Text(value, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, lineHeight = 11.sp)
        }
    }
}

/**
 * Compact Icom-style instrument bar showing S-Meter, ALC, SWR and Audio RX level with clipping warning.
 */
@Composable
fun StationMetersBar(
    rigTelemetry: RigTelemetry,
    audioTelemetry: AudioLevelTelemetry,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val rxNorm = ((audioTelemetry.rxRmsDbfs + 80f) / 75f).coerceIn(0f, 1f)
        MeterGauge(
            title = if (audioTelemetry.rxClipping) "RX CLIP!" else "RX AF",
            progress = rxNorm,
            color = if (audioTelemetry.rxClipping) Color(0xFFEF4444) else Color(0xFF22C55E),
            modifier = Modifier.weight(1f)
        )
        MeterGauge(
            title = "S-MTR",
            progress = (rigTelemetry.sMeterRaw / 255f).coerceIn(0f, 1f),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        MeterGauge(
            title = "ALC",
            progress = (rigTelemetry.alcRaw / 255f).coerceIn(0f, 1f),
            color = if (rigTelemetry.alcRaw > 80) Color(0xFFEF4444) else Color(0xFFF59E0B),
            modifier = Modifier.weight(1f)
        )
        MeterGauge(
            title = "SWR",
            progress = (rigTelemetry.swrRaw / 255f).coerceIn(0f, 1f),
            color = if (rigTelemetry.swrRaw > 120) Color(0xFFEF4444) else Color(0xFF38BDF8),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MeterGauge(
    title: String,
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(title, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = color)
        LinearProgressIndicator(
            progress = { progress },
            color = color,
            trackColor = Color.Black.copy(alpha = 0.35f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

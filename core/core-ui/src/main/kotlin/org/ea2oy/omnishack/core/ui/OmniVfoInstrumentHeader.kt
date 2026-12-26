package org.ea2oy.omnishack.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.ea2oy.omnishack.core.model.AudioLevelTelemetry
import org.ea2oy.omnishack.core.model.ClockStatus
import org.ea2oy.omnishack.core.model.HealthLevel
import org.ea2oy.omnishack.core.model.RigTelemetry
import org.ea2oy.omnishack.core.model.SMeterStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
    sMeterStyle: SMeterStyle = SMeterStyle.ICOM_SEGMENTED,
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
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isNarrowPhone = maxWidth < 385.dp
            val vfoMainSp = when {
                isExpandedTablet -> 30.sp
                isNarrowPhone -> 18.sp
                else -> 22.sp
            }
            val vfoSubSp = when {
                isExpandedTablet -> 18.sp
                isNarrowPhone -> 12.sp
                else -> 14.sp
            }
            val rowPadH = if (isNarrowPhone) 6.dp else 8.dp
            val rowGap = if (isNarrowPhone) 4.dp else 6.dp

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = rowPadH, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // ROW 1: Band Pill | Giant Tabular VFO | Mode Deck Pill | Permanent STOP TX >=48dp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(rowGap)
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
                        modifier = Modifier.padding(horizontal = if (isNarrowPhone) 5.dp else 8.dp)
                    ) {
                        Text(
                            text = rigTelemetry.currentBand?.label ?: "VFO",
                            style = OmniInstrumentTextStyles.telemetry.copy(fontSize = if (isNarrowPhone) 11.sp else 12.sp),
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false,
                            color = radioColors.vfoAccentCyan
                        )
                        if (!isNarrowPhone) {
                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Banda", tint = radioColors.vfoAccentCyan, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Giant Tabular VFO Frequency Display (auto-scales cleanly down to 320dp veteran phones!)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenBandMatrix() }
                        .padding(horizontal = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = mainFreqStr,
                            style = OmniInstrumentTextStyles.vfoMhz.copy(fontSize = vfoMainSp),
                            maxLines = 1,
                            softWrap = false,
                            color = if (isTx) radioColors.txActiveRed else radioColors.vfoPrimaryText
                        )
                        Text(
                            text = subHzStr,
                            style = OmniInstrumentTextStyles.vfoSubHz.copy(fontSize = vfoSubSp),
                            maxLines = 1,
                            softWrap = false,
                            color = radioColors.vfoPrimaryText.copy(alpha = 0.72f),
                            modifier = Modifier.padding(bottom = 1.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!isNarrowPhone) {
                            Text(
                                text = if (rigTelemetry.connected) rigTelemetry.rigName.take(16) else "VOX / Simulador",
                                style = OmniInstrumentTextStyles.microLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = radioColors.vfoPrimaryText.copy(alpha = 0.65f),
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        Text(
                            text = utcText,
                            style = OmniInstrumentTextStyles.telemetry.copy(fontSize = 10.sp),
                            maxLines = 1,
                            softWrap = false,
                            color = radioColors.vfoAccentCyan
                        )
                    }
                }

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
                        modifier = Modifier.padding(horizontal = if (isNarrowPhone) 6.dp else 8.dp)
                    ) {
                        if (wrongLsb) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = "LSB", tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("LSB→USB", style = OmniInstrumentTextStyles.microLabel, maxLines = 1, softWrap = false, color = Color.Black)
                        } else {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    activeModeLabel.take(if (isNarrowPhone) 7 else 11),
                                    style = OmniInstrumentTextStyles.microLabel,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    color = radioColors.vfoPrimaryText
                                )
                                Text(
                                    rigTelemetry.modulation.name.replace("_DATA", "-D"),
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = radioColors.vfoAccentCyan
                                )
                            }
                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Modos", tint = radioColors.vfoPrimaryText, modifier = Modifier.size(16.dp))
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
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = if (isNarrowPhone) 7.dp else 10.dp)
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = "STOP TX", tint = stopFg, modifier = Modifier.size(18.dp))
                        Text(
                            text = when {
                                isTx -> if (isNarrowPhone) "STOP" else "STOP TX"
                                txArmed -> if (isNarrowPhone) "ARM" else "ARMED"
                                else -> "RX"
                            },
                            style = OmniInstrumentTextStyles.microLabel,
                            maxLines = 1,
                            softWrap = false,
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
                    sMeterStyle = sMeterStyle,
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

                IconButton(onClick = onTogglePocketLock, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.ScreenLockPortrait, contentDescription = "Modo Bolsillo", tint = radioColors.vfoPrimaryText.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onOpenContextualHelp, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = "Ayuda", tint = radioColors.vfoAccentCyan, modifier = Modifier.size(20.dp))
                }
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
    sMeterStyle: SMeterStyle = SMeterStyle.ICOM_SEGMENTED,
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

        val meterHeight = if (sMeterStyle == SMeterStyle.YAESU_ANALOG_ARC) 28.dp else 16.dp
        Canvas(modifier = Modifier.weight(1f).height(meterHeight)) {
            when (sMeterStyle) {
                SMeterStyle.ICOM_SEGMENTED -> {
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
                            topLeft = Offset(i * (segW + gap), 2f),
                            size = Size(segW, size.height - 4f),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    }
                }

                SMeterStyle.YAESU_ANALOG_ARC -> {
                    // Iconic Yaesu FTX-1 / FTDX10 Analog-Digital Arc Meter with live luminous needle!
                    val arcW = size.width.coerceAtMost(size.height * 3.8f)
                    val left = (size.width - arcW) / 2f
                    val arcRadius = arcW * 0.62f
                    val pivotX = size.width / 2f
                    val pivotY = size.height + arcRadius * 0.36f
                    val arcTopLeft = Offset(pivotX - arcRadius, pivotY - arcRadius)
                    val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

                    // Background arc (-135° to -45° = 90° sweep)
                    drawArc(
                        color = radioColors.borderHairline.copy(alpha = 0.7f),
                        startAngle = 225f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )
                    // Green S1..S9 zone (first 58°)
                    drawArc(
                        color = radioColors.rxGreen,
                        startAngle = 225f,
                        sweepAngle = 56f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )
                    // Red +20/+40/+60 dB zone (last 32°)
                    drawArc(
                        color = radioColors.txActiveRed,
                        startAngle = 283f,
                        sweepAngle = 32f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )
                    // Sweeping luminous needle
                    val needleAngleDeg = 225.0 + levelFraction * 90.0
                    val rad = needleAngleDeg * PI / 180.0
                    val tipX = pivotX + (arcRadius * 0.96f * cos(rad)).toFloat()
                    val tipY = pivotY + (arcRadius * 0.96f * sin(rad)).toFloat()
                    val baseX = pivotX + (arcRadius * 0.55f * cos(rad)).toFloat()
                    val baseY = pivotY + (arcRadius * 0.55f * sin(rad)).toFloat()
                    drawLine(
                        color = radioColors.vfoAccentCyan,
                        start = Offset(baseX, baseY),
                        end = Offset(tipX, tipY),
                        strokeWidth = 3.2f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = Color.White, radius = 3.2f, center = Offset(tipX, tipY))
                }

                SMeterStyle.KENWOOD_LAB_DUAL -> {
                    // Iconic Kenwood TS-890S / TS-990S Studio Dual-Track Bar + Precision Ticks!
                    val barH = size.height * 0.52f
                    drawRoundRect(
                        color = radioColors.borderHairline.copy(alpha = 0.5f),
                        topLeft = Offset(0f, 1f),
                        size = Size(size.width, barH),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    val fillW = size.width * levelFraction
                    val fillColor = when {
                        levelFraction > 0.8f -> radioColors.txActiveRed
                        levelFraction > 0.58f -> radioColors.vfoAccentCyan
                        else -> radioColors.rxGreen
                    }
                    drawRoundRect(
                        color = fillColor,
                        topLeft = Offset(0f, 1f),
                        size = Size(fillW, barH),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    // Floating gold peak marker
                    val peakX = (fillW + 4f).coerceAtMost(size.width - 2f)
                    drawLine(radioColors.vfoAccentCyan, Offset(peakX, 0f), Offset(peakX, barH + 2f), 2.5f)
                    // Fine lower laboratory scale ticks (S1..S9..+60)
                    val tickTop = barH + 4f
                    for (t in 0..12) {
                        val tx = (t / 12f) * size.width
                        val major = t % 3 == 0
                        drawLine(
                            color = if (t >= 9) radioColors.txActiveRed else radioColors.vfoPrimaryText.copy(alpha = if (major) 0.7f else 0.35f),
                            start = Offset(tx, tickTop),
                            end = Offset(tx, if (major) size.height else tickTop + 3f),
                            strokeWidth = if (major) 1.5f else 1f
                        )
                    }
                }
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

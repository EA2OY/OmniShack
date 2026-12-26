package org.ea2oy.omnishack.core.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ea2oy.omnishack.core.model.OmniThemeMode
import org.ea2oy.omnishack.modes.api.WaterfallMarker
import org.ea2oy.omnishack.modes.api.WaterfallMarkerStyle
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Zero-recomposition HD Spectrum + Waterfall Buffer (Carbon HMI Redesign §5.1):
 * - Upgraded to 512x144 for crisp rendering on 3000x1920 Honor MagicPad 4 OLED displays
 * - Pre-allocated smoothedSpectrumBins & peakHoldBins (zero allocations per frame)
 */
class WaterfallBitmapStore(
    val widthBins: Int = 512,
    val heightRows: Int = 144
) {
    val bitmapLock = Any()
    val bitmap: Bitmap = Bitmap.createBitmap(widthBins, heightRows, Bitmap.Config.ARGB_8888)
    private val rowPixels = IntArray(widthBins)
    private val allPixels = IntArray(widthBins * heightRows)
    val smoothedSpectrumBins = FloatArray(widthBins)
    val peakHoldBins = FloatArray(widthBins)
    var frameCounter by mutableLongStateOf(0L)
        private set

    fun pushRow(normalizedBins: FloatArray, themeMode: OmniThemeMode) {
        synchronized(bitmapLock) {
            System.arraycopy(allPixels, 0, allPixels, widthBins, widthBins * (heightRows - 1))
            val count = minOf(widthBins, normalizedBins.size)
            for (x in 0 until count) {
                val v = normalizedBins[x].coerceIn(0f, 1f)
                // Fast attack / smooth release for SDR-Control style Panadapter
                val prev = smoothedSpectrumBins[x]
                smoothedSpectrumBins[x] = if (v > prev) prev * 0.45f + v * 0.55f else prev * 0.82f + v * 0.18f
                // Slow-decay Peak Hold trace
                val prevPeak = peakHoldBins[x]
                peakHoldBins[x] = if (v >= prevPeak) v else (prevPeak - 0.006f).coerceAtLeast(v)
                rowPixels[x] = mapIntensityToColor(v, themeMode)
            }
            System.arraycopy(rowPixels, 0, allPixels, 0, widthBins)
            bitmap.setPixels(allPixels, 0, widthBins, 0, 0, widthBins, heightRows)
        }
        frameCounter++
    }

    private fun mapIntensityToColor(v: Float, themeMode: OmniThemeMode): Int {
        if (themeMode == OmniThemeMode.RED_NIGHT) {
            val r = (v * 255f).roundToInt().coerceIn(0, 255)
            return (0xFF shl 24) or (r shl 16)
        }
        if (themeMode == OmniThemeMode.PURE_SUN_CONTRAST) {
            val g = ((1f - v) * 255f).roundToInt().coerceIn(0, 255)
            return (0xFF shl 24) or (g shl 16) or (g shl 8) or g
        }
        if (themeMode == OmniThemeMode.YAESU_FTDX_CONSOLE) {
            // Iconic Yaesu FTX-1 / FTDX10 3D-DSS multicolor palette: Obsidian -> Sapphire -> Violet -> Yaesu Orange-Gold -> White
            return when {
                v < 0.25f -> {
                    val t = v / 0.25f
                    argb(255, (8 * t).roundToInt(), (10 + 25 * t).roundToInt(), (24 + 130 * t).roundToInt())
                }
                v < 0.55f -> {
                    val t = (v - 0.25f) / 0.30f
                    argb(255, (8 + 150 * t).roundToInt(), (35 + 45 * t).roundToInt(), (154 + 65 * t).roundToInt())
                }
                v < 0.82f -> {
                    val t = (v - 0.55f) / 0.27f
                    argb(255, (158 + 97 * t).roundToInt(), (80 + 100 * t).roundToInt(), (219 * (1f - t)).roundToInt())
                }
                else -> {
                    val t = (v - 0.82f) / 0.18f
                    argb(255, 255, (180 + 75 * t).roundToInt(), (240 * t).roundToInt())
                }
            }
        }
        if (themeMode == OmniThemeMode.KENWOOD_TS990_CONSOLE) {
            // Iconic Kenwood TS-890S / TS-990S lab palette: Charcoal -> Emerald -> Phosphor Green -> Warm Gold -> White
            return when {
                v < 0.30f -> {
                    val t = v / 0.30f
                    argb(255, (10 * t).roundToInt(), (18 + 80 * t).roundToInt(), (18 + 52 * t).roundToInt())
                }
                v < 0.60f -> {
                    val t = (v - 0.30f) / 0.30f
                    argb(255, (10 + 60 * t).roundToInt(), (98 + 110 * t).roundToInt(), (70 + 35 * t).roundToInt())
                }
                v < 0.85f -> {
                    val t = (v - 0.60f) / 0.25f
                    argb(255, (70 + 180 * t).roundToInt(), (208 + 12 * t).roundToInt(), (105 * (1f - t)).roundToInt())
                }
                else -> {
                    val t = (v - 0.85f) / 0.15f
                    argb(255, 255, (220 + 35 * t).roundToInt(), (220 * t).roundToInt())
                }
            }
        }
        return when {
            v < 0.25f -> {
                val t = v / 0.25f
                argb(255, (4 * t).roundToInt(), (14 + 28 * t).roundToInt(), (36 + 115 * t).roundToInt())
            }
            v < 0.55f -> {
                val t = (v - 0.25f) / 0.30f
                argb(255, (4 + 26 * t).roundToInt(), (42 + 158 * t).roundToInt(), (151 + 85 * t).roundToInt())
            }
            v < 0.80f -> {
                val t = (v - 0.55f) / 0.25f
                argb(255, (30 + 225 * t).roundToInt(), (200 + 40 * t).roundToInt(), (236 * (1f - t)).roundToInt())
            }
            else -> {
                val t = (v - 0.80f) / 0.20f
                argb(255, 255, (240 * (1f - 0.7f * t)).roundToInt(), (40 * t).roundToInt())
            }
        }
    }

    private fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
}

/**
 * SDR-Control / SkyRoof inspired coupled Panadapter 2D + Calibrated Ruler + HD Waterfall Dock.
 * Supports tap (RX), long-press (TX), continuous horizontal drag scrubbing with floating magnifier pill
 * and mechanical-encoder CLOCK_TICK haptic feedback.
 */
@Composable
fun OmniSpectrumWaterfallDock(
    store: WaterfallBitmapStore,
    markers: List<WaterfallMarker>,
    dialFreqHz: Long = 14_074_000L,
    maxFreqHz: Float = 3200f,
    height: Dp = 164.dp,
    onTapFreq: (Float) -> Unit,
    onLongPressFreq: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val radioColors = LocalOmniRadioColors.current
    val view = LocalView.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    var dragFreqHz by remember { mutableStateOf<Float?>(null) }
    var lastHapticFreq by remember { mutableFloatStateOf(0f) }

    val labelTextPx = with(density) { 10.sp.toPx() }
    val flagTextPx = with(density) { 9.5.sp.toPx() }

    val labelPaint = remember(radioColors.vfoPrimaryText, labelTextPx) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = radioColors.vfoPrimaryText.copy(alpha = 0.85f).toArgb()
            textSize = labelTextPx
            typeface = android.graphics.Typeface.MONOSPACE
        }
    }
    val flagPaint = remember(radioColors.vfoPrimaryText, flagTextPx) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = radioColors.vfoPrimaryText.toArgb()
            textSize = flagTextPx
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth().height(height),
        color = radioColors.bgCanvas,
        border = BorderStroke(1.dp, radioColors.borderHairline)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(maxFreqHz) {
                        detectTapGestures(
                            onTap = { offset ->
                                val hz = ((offset.x / size.width.coerceAtLeast(1)) * maxFreqHz).coerceIn(100f, maxFreqHz)
                                OmniHaptics.tick(view)
                                onTapFreq(hz)
                            },
                            onLongPress = { offset ->
                                val hz = ((offset.x / size.width.coerceAtLeast(1)) * maxFreqHz).coerceIn(100f, maxFreqHz)
                                OmniHaptics.confirm(view)
                                onLongPressFreq(hz)
                            }
                        )
                    }
                    .pointerInput(maxFreqHz) {
                        detectHorizontalDragGestures(
                            onDragEnd = { dragFreqHz = null },
                            onDragCancel = { dragFreqHz = null },
                            onHorizontalDrag = { change, _ ->
                                val hz = ((change.position.x / size.width.coerceAtLeast(1)) * maxFreqHz).coerceIn(100f, maxFreqHz)
                                dragFreqHz = hz
                                if (abs(hz - lastHapticFreq) >= 25f) {
                                    OmniHaptics.tick(view)
                                    lastHapticFreq = hz
                                }
                                onTapFreq(hz)
                            }
                        )
                    }
            ) {
                @Suppress("UNUSED_VARIABLE")
                val tick = store.frameCounter

                val rulerH = 20.dp.toPx()
                val panH = (size.height - rulerH) * 0.34f
                val wfTop = panH + rulerH
                val wfH = (size.height - wfTop).coerceAtLeast(1f)

                // 1) PANADAPTER 2D (Top 34%)
                drawRect(radioColors.surfacePanel, Offset.Zero, Size(size.width, panH))
                val bins = store.smoothedSpectrumBins
                val peaks = store.peakHoldBins
                if (bins.size >= 2) {
                    val fillPath = Path().apply { moveTo(0f, panH) }
                    val strokePath = Path()
                    val peakPath = Path()
                    val stepX = size.width / (bins.size - 1).coerceAtLeast(1)
                    for (i in bins.indices) {
                        val x = i * stepX
                        val y = panH - (bins[i].coerceIn(0f, 1f) * (panH - 6f)) - 2f
                        val py = panH - (peaks[i].coerceIn(0f, 1f) * (panH - 6f)) - 2f
                        if (i == 0) {
                            fillPath.lineTo(x, y)
                            strokePath.moveTo(x, y)
                            peakPath.moveTo(x, py)
                        } else {
                            fillPath.lineTo(x, y)
                            strokePath.lineTo(x, y)
                            peakPath.lineTo(x, py)
                        }
                    }
                    fillPath.lineTo(size.width, panH)
                    fillPath.close()
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                radioColors.spectrumFillTop.copy(alpha = 0.42f),
                                radioColors.spectrumFillTop.copy(alpha = 0.04f)
                            ),
                            startY = 0f,
                            endY = panH
                        )
                    )
                    drawPath(peakPath, radioColors.spectrumPeakLine.copy(alpha = 0.45f), style = Stroke(1.2f))
                    drawPath(strokePath, radioColors.vfoAccentCyan, style = Stroke(2f))
                }

                // 2) CALIBRATED FREQUENCY RULER (Middle 20.dp — exact X-aligned!)
                drawRect(radioColors.surfaceElevated, Offset(0f, panH), Size(size.width, rulerH))
                drawLine(radioColors.borderHairline, Offset(0f, panH), Offset(size.width, panH), 1f)
                drawLine(radioColors.borderHairline, Offset(0f, wfTop), Offset(size.width, wfTop), 1f)

                var f = 250f
                while (f < maxFreqHz) {
                    val x = (f / maxFreqHz) * size.width
                    val isMajor = (f.toInt() % 500) == 0
                    drawLine(
                        color = radioColors.vfoPrimaryText.copy(alpha = if (isMajor) 0.45f else 0.18f),
                        start = Offset(x, panH),
                        end = Offset(x, if (isMajor) panH + 8f else panH + 4f),
                        strokeWidth = if (isMajor) 1.5f else 1f
                    )
                    if (isMajor) {
                        val txt = "${(f / 1000f)}k"
                        drawContext.canvas.nativeCanvas.drawText(txt, x - 18f, wfTop - 5f, labelPaint)
                    }
                    f += 250f
                }

                // 3) HIGH-DEF WATERFALL (Bottom 66%) — synchronized against DSP background writer
                synchronized(store.bitmapLock) {
                    drawImage(
                        image = store.bitmap.asImageBitmap(),
                        dstOffset = IntOffset(0, wfTop.roundToInt()),
                        dstSize = IntSize(size.width.roundToInt(), wfH.roundToInt())
                    )
                }

                // Gridlines across Panadapter + Waterfall
                var gf = 500f
                while (gf < maxFreqHz) {
                    val x = (gf / maxFreqHz) * size.width
                    drawLine(
                        color = radioColors.vfoPrimaryText.copy(alpha = 0.12f),
                        start = Offset(x, 0f),
                        end = Offset(x, panH),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.14f),
                        start = Offset(x, wfTop),
                        end = Offset(x, size.height),
                        strokeWidth = 1f
                    )
                    gf += 500f
                }

                // 4) PASSBAND CURTAINS + SKYROOF FLOATING CALLSIGN FLAGS (anti-collision 2-lane)
                var lastLabelRightLane0 = -100f
                for (marker in markers) {
                    val xCenter = (marker.centerFreqHz / maxFreqHz) * size.width
                    val bwPx = ((marker.bandwidthHz / maxFreqHz) * size.width).coerceAtLeast(8f)
                    val color = when (marker.style) {
                        WaterfallMarkerStyle.RX_BRACKET -> radioColors.rxGreen
                        WaterfallMarkerStyle.TX_BRACKET -> radioColors.txActiveRed
                        WaterfallMarkerStyle.RTTY_MARK_SPACE -> radioColors.txArmedAmber
                        WaterfallMarkerStyle.WIDE_BANDPASS -> radioColors.vfoAccentCyan
                        WaterfallMarkerStyle.SIGNAL_BROWSER_SLOT -> radioColors.newDxccAccent
                    }
                    // Curtain across waterfall
                    drawRect(
                        color = color.copy(alpha = 0.22f),
                        topLeft = Offset(xCenter - bwPx / 2f, wfTop),
                        size = Size(bwPx, wfH)
                    )
                    // Bracket on ruler edge
                    val bracketY = if (marker.style == WaterfallMarkerStyle.TX_BRACKET) wfTop + 2f else wfTop + 14f
                    drawRect(
                        color = color,
                        topLeft = Offset(xCenter - bwPx / 2f, bracketY),
                        size = Size(bwPx, 9f),
                        style = Stroke(width = 2.5f)
                    )
                    // SkyRoof floating callsign/role flag inside Panadapter
                    val flagLabel = marker.label
                    if (!flagLabel.isNullOrBlank()) {
                        val textW = flagPaint.measureText(flagLabel) + 12f
                        val lane = if (xCenter - textW / 2f < lastLabelRightLane0 + 6f) 1 else 0
                        val flagTop = if (lane == 0) 4f else 28f
                        if (lane == 0) lastLabelRightLane0 = xCenter + textW / 2f
                        drawLine(color.copy(alpha = 0.7f), Offset(xCenter, flagTop + 20f), Offset(xCenter, panH), 1.5f)
                        drawRect(color.copy(alpha = 0.85f), Offset(xCenter - textW / 2f, flagTop), Size(textW, 20f))
                        drawContext.canvas.nativeCanvas.drawText(
                            flagLabel,
                            xCenter - textW / 2f + 6f,
                            flagTop + 15f,
                            flagPaint
                        )
                    }
                }
            }

            // Floating drag magnifier pill when scrubbing frequency with thumb
            dragFreqHz?.let { hz ->
                Surface(
                    color = radioColors.surfaceElevated.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, radioColors.vfoAccentCyan),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp)
                ) {
                    val rfKhz = (dialFreqHz + hz.toLong()) / 1_000.0
                    Text(
                        text = String.format(java.util.Locale.US, "AF %4d Hz · RF %.3f kHz", hz.toInt(), rfKhz),
                        style = OmniInstrumentTextStyles.telemetry,
                        color = radioColors.vfoAccentCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

/** Backward-compatible alias calling the new coupled Panadapter + Waterfall instrument. */
@Composable
fun OmniWaterfallView(
    store: WaterfallBitmapStore,
    markers: List<WaterfallMarker>,
    maxFreqHz: Float = 3200f,
    height: Dp = 154.dp,
    dialFreqHz: Long = 14_074_000L,
    onTapFreq: (Float) -> Unit,
    onLongPressFreq: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    OmniSpectrumWaterfallDock(
        store = store,
        markers = markers,
        dialFreqHz = dialFreqHz,
        maxFreqHz = maxFreqHz,
        height = height,
        onTapFreq = onTapFreq,
        onLongPressFreq = onLongPressFreq,
        modifier = modifier
    )
}

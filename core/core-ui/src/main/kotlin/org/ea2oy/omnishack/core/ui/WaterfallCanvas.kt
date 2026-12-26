package org.ea2oy.omnishack.core.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ea2oy.omnishack.core.model.OmniThemeMode
import org.ea2oy.omnishack.modes.api.WaterfallMarker
import org.ea2oy.omnishack.modes.api.WaterfallMarkerStyle
import kotlin.math.roundToInt

/**
 * Zero-recomposition waterfall bitmap buffer (Carbon Review §2.4):
 * Only updates pixel rows imperatively in an ARGB_8888 Bitmap and triggers a lightweight draw invalidation.
 */
class WaterfallBitmapStore(
    val widthBins: Int = 256,
    val heightRows: Int = 96
) {
    val bitmap: Bitmap = Bitmap.createBitmap(widthBins, heightRows, Bitmap.Config.ARGB_8888)
    private val rowPixels = IntArray(widthBins)
    private val allPixels = IntArray(widthBins * heightRows)
    var frameCounter by mutableLongStateOf(0L)
        private set

    fun pushRow(normalizedBins: FloatArray, themeMode: OmniThemeMode) {
        // Shift existing rows down by 1 line
        System.arraycopy(allPixels, 0, allPixels, widthBins, widthBins * (heightRows - 1))
        val count = minOf(widthBins, normalizedBins.size)
        for (x in 0 until count) {
            rowPixels[x] = mapIntensityToColor(normalizedBins[x].coerceIn(0f, 1f), themeMode)
        }
        System.arraycopy(rowPixels, 0, allPixels, 0, widthBins)
        bitmap.setPixels(allPixels, 0, widthBins, 0, 0, widthBins, heightRows)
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
        // Classic Icom / Inferno-blue high-visibility waterfall palette
        return when {
            v < 0.25f -> {
                val t = v / 0.25f
                argb(255, (6 * t).roundToInt(), (18 + 30 * t).roundToInt(), (45 + 115 * t).roundToInt())
            }
            v < 0.55f -> {
                val t = (v - 0.25f) / 0.30f
                argb(255, (6 + 24 * t).roundToInt(), (48 + 152 * t).roundToInt(), (160 + 75 * t).roundToInt())
            }
            v < 0.80f -> {
                val t = (v - 0.55f) / 0.25f
                argb(255, (30 + 225 * t).roundToInt(), (200 + 40 * t).roundToInt(), (235 * (1f - t)).roundToInt())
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

@Composable
fun OmniWaterfallView(
    store: WaterfallBitmapStore,
    markers: List<WaterfallMarker>,
    maxFreqHz: Float = 3200f,
    height: Dp = 132.dp,
    onTapFreq: (Float) -> Unit,
    onLongPressFreq: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    // Reading frameCounter ONLY inside Canvas scope prevents parent Compose tree recomposition!
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(Color(0xFF050B14))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(maxFreqHz) {
                    detectTapGestures(
                        onTap = { offset ->
                            val hz = ((offset.x / size.width.coerceAtLeast(1)) * maxFreqHz).coerceIn(100f, maxFreqHz)
                            onTapFreq(hz)
                        },
                        onLongPress = { offset ->
                            val hz = ((offset.x / size.width.coerceAtLeast(1)) * maxFreqHz).coerceIn(100f, maxFreqHz)
                            onLongPressFreq(hz)
                        }
                    )
                }
        ) {
            @Suppress("UNUSED_VARIABLE")
            val tick = store.frameCounter
            drawImage(
                image = store.bitmap.asImageBitmap(),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
            )

            // Draw 500 Hz frequency gridlines
            var f = 500f
            while (f < maxFreqHz) {
                val x = (f / maxFreqHz) * size.width
                drawLine(
                    color = Color.White.copy(alpha = 0.16f),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f
                )
                f += 500f
            }

            // Draw typed mode overlays (RX green bracket, TX red bracket, RTTY Mark/Space, etc.)
            for (marker in markers) {
                val xCenter = (marker.centerFreqHz / maxFreqHz) * size.width
                val bwPx = ((marker.bandwidthHz / maxFreqHz) * size.width).coerceAtLeast(8f)
                val color = when (marker.style) {
                    WaterfallMarkerStyle.RX_BRACKET -> Color(0xFF22C55E)
                    WaterfallMarkerStyle.TX_BRACKET -> Color(0xFFFF4D4F)
                    WaterfallMarkerStyle.RTTY_MARK_SPACE -> Color(0xFFF59E0B)
                    WaterfallMarkerStyle.WIDE_BANDPASS -> Color(0xFF38BDF8)
                    WaterfallMarkerStyle.SIGNAL_BROWSER_SLOT -> Color(0xFFA855F7)
                }
                val topY = if (marker.style == WaterfallMarkerStyle.TX_BRACKET) 2f else 18f
                drawRect(
                    color = color.copy(alpha = 0.22f),
                    topLeft = Offset(xCenter - bwPx / 2f, 0f),
                    size = Size(bwPx, size.height)
                )
                drawRect(
                    color = color,
                    topLeft = Offset(xCenter - bwPx / 2f, topY),
                    size = Size(bwPx, 12f),
                    style = Stroke(width = 3f)
                )
            }
        }

        Text(
            text = "0.5k · 1.0k · 1.5k · 2.0k · 2.5k · 3.0k Hz  (Toque=RX · Mantener=TX)",
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 10.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
        )
    }
}

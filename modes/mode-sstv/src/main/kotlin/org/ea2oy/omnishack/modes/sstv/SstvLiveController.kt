package org.ea2oy.omnishack.modes.sstv

import android.graphics.Bitmap
import android.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

data class SstvLiveState(
    val selectedMode: SstvMode = SstvMode.PD120,
    val visListening: Boolean = true,
    val slantPx: Float = 0f,
    val rxLinesDecoded: Int = 0,
    val rxTotalLines: Int = 120,
    val rxBitmapVersion: Long = 0L,
    val hasLiveImage: Boolean = false,
    val statusText: String = "Listo · VIS Detector activo (PD120 ISS)"
)

/**
 * Live SSTV RX/TX Engine wired directly to Oboe 12 kHz PCM & Android Bitmaps:
 * - TX: Encodes any picked Gallery/Camera Bitmap into VIS Header + FM Luminance scanlines @ 12 kHz PCM
 * - RX: Consumes live 12 kHz PCM chunks from Oboe, detects VIS headers, and draws incoming FM scanlines
 *   line-by-line into `rxBitmap` with live slant deskew!
 */
class SstvLiveController {
    private val _state = MutableStateFlow(SstvLiveState())
    val state: StateFlow<SstvLiveState> = _state.asStateFlow()

    val rasterWidth = 320
    val rasterHeight = 240
    val rxBitmap: Bitmap = Bitmap.createBitmap(rasterWidth, rasterHeight, Bitmap.Config.ARGB_8888)
    private val rawArgb = IntArray(rasterWidth * rasterHeight) { Color.rgb(12, 18, 28) }
    private val pcmAccum = ArrayList<Float>(16_384)
    private val lock = Any()
    private var currentRow = 0
    private var visLocked = false

    init {
        rxBitmap.setPixels(rawArgb, 0, rasterWidth, 0, 0, rasterWidth, rasterHeight)
    }

    fun selectMode(mode: SstvMode) {
        _state.update {
            it.copy(
                selectedMode = mode,
                statusText = "Modo SSTV: ${mode.displayName} (VIS ${mode.visCode7Bit})"
            )
        }
    }

    fun setVisListening(enabled: Boolean) {
        _state.update { it.copy(visListening = enabled) }
    }

    fun setSlantPx(slant: Float) {
        _state.update { it.copy(slantPx = slant) }
        refreshRasterWithSlant(slant)
    }

    fun setStatus(msg: String) {
        _state.update { it.copy(statusText = msg) }
    }

    fun resetRxRaster() {
        synchronized(lock) {
            rawArgb.fill(Color.rgb(12, 18, 28))
            currentRow = 0
            visLocked = false
            pcmAccum.clear()
        }
        refreshRasterWithSlant(_state.value.slantPx)
        _state.update { it.copy(rxLinesDecoded = 0, hasLiveImage = false, statusText = "Monitor SSTV limpio · Esperando VIS...") }
    }

    /** Feeds continuous 12 kHz Oboe RX audio into the live VIS detector and scanline rasterizer. */
    fun feedRxPcm12k(chunk12k: FloatArray) {
        if (!_state.value.visListening || chunk12k.isEmpty()) return
        synchronized(lock) {
            for (s in chunk12k) pcmAccum.add(s)

            // 1) Try VIS detection when enough samples (~950 ms) are buffered
            val visMinSamples = (950.0 * SstvCodec.SAMPLE_RATE_HZ / 1000.0).roundToInt()
            if (!visLocked && pcmAccum.size >= visMinSamples) {
                val window = FloatArray(visMinSamples) { pcmAccum[it] }
                val detected = SstvCodec.decodeVisHeader12k(window)
                if (detected != null) {
                    visLocked = true
                    currentRow = 0
                    pcmAccum.subList(0, visMinSamples).clear()
                    _state.update {
                        it.copy(
                            selectedMode = detected,
                            rxLinesDecoded = 0,
                            hasLiveImage = true,
                            statusText = "VIS Detectado: ${detected.displayName} — Decodificando líneas en vivo..."
                        )
                    }
                } else if (pcmAccum.size > visMinSamples * 2) {
                    pcmAccum.subList(0, visMinSamples / 2).clear()
                }
            }

            // 2) Decode scanlines (100 ms FM luminance slices) while receiving
            val lineSamples = (100.0 * SstvCodec.SAMPLE_RATE_HZ / 1000.0).roundToInt()
            var updated = false
            while (visLocked && pcmAccum.size >= lineSamples && currentRow < rasterHeight) {
                val linePcm = FloatArray(lineSamples) { pcmAccum[it] }
                pcmAccum.subList(0, lineSamples).clear()
                val lumaRow = SstvCodec.decodeLuminanceLine12k(linePcm, rasterWidth)
                val rowOff = currentRow * rasterWidth
                for (x in 0 until rasterWidth) {
                    val v = lumaRow[x].coerceIn(0, 255)
                    rawArgb[rowOff + x] = Color.rgb(v, v, v)
                }
                currentRow++
                updated = true
                if (currentRow >= rasterHeight) {
                    visLocked = false
                }
            }
            if (updated) {
                refreshRasterWithSlant(_state.value.slantPx)
                _state.update {
                    it.copy(
                        rxLinesDecoded = currentRow,
                        rxTotalLines = rasterHeight,
                        hasLiveImage = true,
                        statusText = if (visLocked) "RX SSTV línea $currentRow / $rasterHeight" else "Imagen SSTV recibida ($rasterWidth×$rasterHeight)"
                    )
                }
            }
        }
    }

    private fun refreshRasterWithSlant(slant: Float) {
        val corrected = SstvCodec.applySlantCorrection(rawArgb, rasterWidth, rasterHeight, slant)
        rxBitmap.setPixels(corrected, 0, rasterWidth, 0, 0, rasterWidth, rasterHeight)
        _state.update { it.copy(rxBitmapVersion = it.rxBitmapVersion + 1L) }
    }

    /**
     * Loads a picked user Bitmap (from Android Gallery/Camera), scales to 320×240, displays it in the monitor,
     * and encodes VIS header + real FM scanlines @ 12 kHz PCM for Oboe TX + CAT PTT!
     */
    fun encodeBitmapToSstv12k(sourceBitmap: Bitmap, mode: SstvMode, maxLines: Int = 60): FloatArray {
        val scaled = Bitmap.createScaledBitmap(sourceBitmap, rasterWidth, rasterHeight, true)
        synchronized(lock) {
            scaled.getPixels(rawArgb, 0, rasterWidth, 0, 0, rasterWidth, rasterHeight)
            rxBitmap.setPixels(rawArgb, 0, rasterWidth, 0, 0, rasterWidth, rasterHeight)
        }
        _state.update {
            it.copy(
                hasLiveImage = true,
                rxBitmapVersion = it.rxBitmapVersion + 1L,
                statusText = "Codificando foto real a ${mode.displayName} (VIS ${mode.visCode7Bit})..."
            )
        }

        val vis = SstvCodec.encodeVisHeader12k(mode)
        val linesToEncode = maxLines.coerceIn(16, rasterHeight)
        val lineDurationMs = 100.0
        val lineSamples = (lineDurationMs * SstvCodec.SAMPLE_RATE_HZ / 1000.0).roundToInt()
        val out = FloatArray(vis.size + linesToEncode * lineSamples)
        System.arraycopy(vis, 0, out, 0, vis.size)
        var pos = vis.size
        val rowLuma = IntArray(rasterWidth)
        for (lineIdx in 0 until linesToEncode) {
            val srcY = (lineIdx * rasterHeight) / linesToEncode
            val rowOff = srcY * rasterWidth
            for (x in 0 until rasterWidth) {
                val px = rawArgb[rowOff + x]
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                rowLuma[x] = (0.299 * r + 0.587 * g + 0.114 * b).roundToInt().coerceIn(0, 255)
            }
            val linePcm = SstvCodec.encodeLuminanceLine12k(rowLuma, lineDurationMs = lineDurationMs)
            val copyLen = minOf(linePcm.size, out.size - pos)
            System.arraycopy(linePcm, 0, out, pos, copyLen)
            pos += copyLen
        }
        return out
    }
}

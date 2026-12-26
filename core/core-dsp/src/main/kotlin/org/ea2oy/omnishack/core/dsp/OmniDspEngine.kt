package org.ea2oy.omnishack.core.dsp

/**
 * Native SIMD ARM NEON DSP helper (PFFFT + 48kHz<->12kHz anti-aliasing FIR resampler).
 * Graphic waterfall FFT can be paused on Activity ON_STOP to save 35-45% battery (Carbon Review §2.4).
 */
class OmniDspEngine {
    companion object {
        init {
            System.loadLibrary("omnishack_dsp")
        }
    }

    @Volatile
    private var nativeHandle: Long = nativeCreate()

    @Volatile
    var waterfallFftPaused: Boolean = false

    fun decimate48kTo12k(in48k: FloatArray, inCount: Int, out12k: FloatArray): Int {
        val h = nativeHandle
        if (h == 0L || inCount <= 0) return 0
        return nativeDecimate48kTo12k(h, in48k, inCount, out12k)
    }

    fun interpolate12kTo48k(in12k: FloatArray, inCount: Int, out48k: FloatArray): Int {
        val h = nativeHandle
        if (h == 0L || inCount <= 0) return 0
        return nativeInterpolate12kTo48k(h, in12k, inCount, out48k)
    }

    fun computeWaterfallRow(
        in12k: FloatArray,
        inCount: Int,
        sampleRateHz: Float = 12_000f,
        maxFreqHz: Float = 3_200f,
        outBins: FloatArray
    ): Boolean {
        val h = nativeHandle
        if (h == 0L || waterfallFftPaused || inCount <= 0) return false
        nativeComputeWaterfallRow(h, in12k, inCount, sampleRateHz, maxFreqHz, outBins)
        return true
    }

    fun release() {
        val h = nativeHandle
        nativeHandle = 0L
        if (h != 0L) {
            nativeDestroy(h)
        }
    }

    private external fun nativeCreate(): Long
    private external fun nativeDestroy(handle: Long)
    private external fun nativeDecimate48kTo12k(handle: Long, in48k: FloatArray, inCount: Int, out12k: FloatArray): Int
    private external fun nativeInterpolate12kTo48k(handle: Long, in12k: FloatArray, inCount: Int, out48k: FloatArray): Int
    private external fun nativeComputeWaterfallRow(
        handle: Long,
        in12k: FloatArray,
        inCount: Int,
        sampleRateHz: Float,
        maxFreqHz: Float,
        outBins: FloatArray
    )
}

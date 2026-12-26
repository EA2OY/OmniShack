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

    private var nativeHandle: Long = nativeCreate()

    @Volatile
    var waterfallFftPaused: Boolean = false

    fun decimate48kTo12k(in48k: FloatArray, inCount: Int, out12k: FloatArray): Int {
        if (nativeHandle == 0L || inCount <= 0) return 0
        return nativeDecimate48kTo12k(nativeHandle, in48k, inCount, out12k)
    }

    fun interpolate12kTo48k(in12k: FloatArray, inCount: Int, out48k: FloatArray): Int {
        if (nativeHandle == 0L || inCount <= 0) return 0
        return nativeInterpolate12kTo48k(nativeHandle, in12k, inCount, out48k)
    }

    fun computeWaterfallRow(
        in12k: FloatArray,
        inCount: Int,
        sampleRateHz: Float = 12_000f,
        maxFreqHz: Float = 3_200f,
        outBins: FloatArray
    ): Boolean {
        if (nativeHandle == 0L || waterfallFftPaused || inCount <= 0) return false
        nativeComputeWaterfallRow(nativeHandle, in12k, inCount, sampleRateHz, maxFreqHz, outBins)
        return true
    }

    fun release() {
        if (nativeHandle != 0L) {
            nativeDestroy(nativeHandle)
            nativeHandle = 0L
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

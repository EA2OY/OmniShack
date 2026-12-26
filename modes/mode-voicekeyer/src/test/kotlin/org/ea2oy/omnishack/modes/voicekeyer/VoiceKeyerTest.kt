package org.ea2oy.omnishack.modes.voicekeyer

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.ea2oy.omnishack.core.cat.RigController
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class VoiceKeyerTest {

    @Test
    fun autoTrimRemovesLeadingAndTrailingSilence() {
        val fs = VoiceKeyerAudioProcessor.SAMPLE_RATE_HZ
        val buf = FloatArray(fs * 2) // 2 s
        // Place speech burst in middle 0.5 s .. 1.0 s
        for (i in (fs / 2) until fs) {
            buf[i] = (0.4 * sin(2.0 * PI * 1000.0 * i / fs)).toFloat()
        }
        val trimmed = VoiceKeyerAudioProcessor.autoTrim(buf, fs, thresholdDb = -30f)
        // Expected ~0.5 s + 2 * 30 ms margin = ~0.56 s (26880 samples), well below 2 s (96000)
        assertThat(trimmed.size).isLessThan(32_000)
        assertThat(trimmed.size).isGreaterThan(22_000)
    }

    @Test
    fun bandpass300To2700HzAttenuates50HzHumAnd8000HzHissAndLimitsAtMinus1Dbfs() {
        val fs = VoiceKeyerAudioProcessor.SAMPLE_RATE_HZ
        val n = fs / 2 // 0.5 s
        fun sine(freqHz: Double, amp: Double = 0.5): FloatArray =
            FloatArray(n) { i -> (amp * sin(2.0 * PI * freqHz * i / fs)).toFloat() }

        val optsNoNorm = VoiceDspOptions(
            autoTrimSilence = false,
            bandpass300To2700Hz = true,
            compressAndNormalize = false
        )
        val out50 = VoiceKeyerAudioProcessor.processRecording(sine(50.0), fs, optsNoNorm)
        val out1000 = VoiceKeyerAudioProcessor.processRecording(sine(1000.0), fs, optsNoNorm)
        val out8000 = VoiceKeyerAudioProcessor.processRecording(sine(8000.0), fs, optsNoNorm)

        val db50 = VoiceKeyerAudioProcessor.computeRmsDb(out50)
        val db1000 = VoiceKeyerAudioProcessor.computeRmsDb(out1000)
        val db8000 = VoiceKeyerAudioProcessor.computeRmsDb(out8000)

        assertThat(db1000 - db50).isGreaterThan(20f)
        assertThat(db1000 - db8000).isGreaterThan(15f)

        // Full chain with heavy clipping input must obey strict -1 dBFS ceiling (0.89125)
        val hotSignal = sine(1000.0, amp = 2.5)
        val limited = VoiceKeyerAudioProcessor.processRecording(hotSignal, fs, VoiceDspOptions())
        val maxPeak = limited.maxOf { abs(it) }
        assertThat(maxPeak).isAtMost(0.892f)
    }

    @Test
    fun wav16BitRoundTripAndControllerPlaybackAndInstantAbortWork() = runTest {
        val tmpDir = File(System.getProperty("java.io.tmpdir"), "omnishack_dvk_test_${System.currentTimeMillis()}")
        tmpDir.mkdirs()
        try {
            val fs = VoiceKeyerAudioProcessor.SAMPLE_RATE_HZ
            val raw = FloatArray(fs / 4) { i -> (0.35 * sin(2.0 * PI * 900.0 * i / fs)).toFloat() }

            var playedSamples = 0
            val rig = RigController(this)
            val dvk = VoiceKeyerController(
                scope = this,
                rigController = rig,
                clipsDir = tmpDir,
                audioPlaybackSink = DvkAudioPlaybackSink { samples, isCancelled ->
                    playedSamples = samples.size
                    var count = 0
                    while (!isCancelled() && count < 10) {
                        delay(10L)
                        count++
                    }
                }
            )
            dvk.setBackendMode(DvkBackendMode.AUDIO_OBOE_WAV)
            val wavFile = dvk.saveProcessedRecording(DvkBank.RUN, 1, raw)
            assertThat(wavFile.exists()).isTrue()

            val (sr, readBack) = VoiceKeyerAudioProcessor.readWavMono16(wavFile)
            assertThat(sr).isEqualTo(48_000)
            assertThat(readBack.size).isGreaterThan(1000)

            dvk.triggerSlot(1)
            delay(100L)
            dvk.abortImmediately("Aborto test")
            delay(50L)

            assertThat(playedSamples).isGreaterThan(1000)
            assertThat(dvk.state.value.playingSlotIndex).isNull()
            assertThat(rig.telemetry.value.isTransmitting).isFalse()
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}

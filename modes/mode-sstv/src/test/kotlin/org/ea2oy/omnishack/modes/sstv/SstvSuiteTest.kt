package org.ea2oy.omnishack.modes.sstv

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SstvSuiteTest {

    @Test
    fun visHeaderRoundTripDetectsRobot36MartinM1ScottieS1AndIssPd120() {
        val modes = listOf(SstvMode.ROBOT_36, SstvMode.MARTIN_M1, SstvMode.SCOTTIE_S1, SstvMode.PD120, SstvMode.PD180)
        for (mode in modes) {
            val pcm = SstvCodec.encodeVisHeader12k(mode)
            val decoded = SstvCodec.decodeVisHeader12k(pcm)
            assertThat(decoded).isEqualTo(mode)
        }
    }

    @Test
    fun luminanceScanlineFmModulationAndSlantDeskewWork() {
        // Test bar pattern: dark (20) -> mid (128) -> bright (235)
        val line = IntArray(24) { idx ->
            when {
                idx < 8 -> 20
                idx < 16 -> 128
                else -> 235
            }
        }
        val audio = SstvCodec.encodeLuminanceLine12k(line, lineDurationMs = 240.0)
        val decoded = SstvCodec.decodeLuminanceLine12k(audio, widthPx = 24)
        // Average of bright segment must be significantly above dark segment
        val avgDark = decoded.slice(1..6).average()
        val avgBright = decoded.slice(17..22).average()
        assertThat(avgBright - avgDark).isGreaterThan(150.0)

        // Slant deskew verification on a 4x4 grid shifted by 2 px at bottom
        val img = IntArray(16) { it }
        val deskewed = SstvCodec.applySlantCorrection(img, width = 4, height = 4, slantPixelsTotalBottom = 2f)
        assertThat(deskewed[0]).isEqualTo(0) // top row untouched
        assertThat(deskewed[12]).isEqualTo(14) // bottom row shifted by +2 mod 4
    }

    @Test
    fun hamDrmBsrTrackerReportsExactMissingSegments() {
        val tracker = HamDrmBsrTracker(transportId = 7, totalSegments = 10)
        listOf(0, 1, 2, 4, 5, 6, 8, 9).forEach { tracker.markSegmentReceived(it) }
        assertThat(tracker.completionPercent).isEqualTo(80)
        assertThat(tracker.missingSegments()).containsExactly(3, 7).inOrder()
        assertThat(tracker.buildBsrRequestString("EA2OY")).contains("MISSING=3,7")
    }
}

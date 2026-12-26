package org.ea2oy.omnishack.core.clock

import com.google.common.truth.Truth.assertThat
import org.ea2oy.omnishack.core.model.ClockSyncSource
import org.junit.Test

class VirtualPrecisionClockTest {

    @Test
    fun gnssSampleAppliesDefault18LeapSecondsWhenHasLeapSecondIsFalse() {
        var fakeMonoNs = 1_000_000_000L
        // 2026-06-01T12:00:00Z in Unix ms
        val expectedUtcMs = 1_780_315_200_000L
        val gpsEpochUnixMs = 315_964_800_000L
        val gpsTotalMs = (expectedUtcMs - gpsEpochUnixMs) + 18_000L

        val clock = VirtualPrecisionClock(
            elapsedRealtimeNanosProvider = { fakeMonoNs },
            wallClockMillisProvider = { expectedUtcMs + 420L } // Phone wall clock is 420ms fast
        )

        val accepted = clock.onGnssClockSample(
            gpsTimeNanos = gpsTotalMs * 1_000_000L,
            fullBiasNanos = 0L,
            hasLeapSecond = false, // Simulates Qualcomm/MediaTek cold-start bug!
            gnssLeapSeconds = 0,
            uncertaintyNanos = 2_000_000.0
        )

        assertThat(accepted).isTrue()
        assertThat(clock.status.value.source).isEqualTo(ClockSyncSource.GNSS_CLOCK)
        assertThat(clock.status.value.leapSecondsApplied).isEqualTo(18)
        assertThat(clock.currentUtcMillis()).isEqualTo(expectedUtcMs)

        // Advance monotonic clock by 3.8s (one FT2 slot)
        fakeMonoNs += 3_800_000_000L
        assertThat(clock.currentUtcMillis()).isEqualTo(expectedUtcMs + 3_800L)
    }

    @Test
    fun bandDtMedianFallbackAdjustsClockWhenOffline() {
        var fakeMonoNs = 5_000_000_000L
        val wallMs = 1_780_315_200_000L
        val clock = VirtualPrecisionClock(
            elapsedRealtimeNanosProvider = { fakeMonoNs },
            wallClockMillisProvider = { wallMs }
        )

        assertThat(clock.recordDecodedDtSeconds(0.45)).isFalse()
        assertThat(clock.recordDecodedDtSeconds(0.50)).isFalse()
        assertThat(clock.recordDecodedDtSeconds(0.55)).isTrue()

        assertThat(clock.status.value.source).isEqualTo(ClockSyncSource.BAND_DT_MEDIAN)
        assertThat(clock.currentUtcMillis()).isEqualTo(wallMs - 500L)
    }

    @Test
    fun sntpDoesNotDowngradeFreshGnssFix() {
        var fakeMonoNs = 10_000_000_000L
        val expectedUtcMs = 1_780_315_200_000L
        val gpsTotalMs = (expectedUtcMs - 315_964_800_000L) + 18_000L

        val clock = VirtualPrecisionClock(
            elapsedRealtimeNanosProvider = { fakeMonoNs },
            wallClockMillisProvider = { expectedUtcMs }
        )
        clock.onGnssClockSample(gpsTotalMs * 1_000_000L, 0L, true, 18, 2_000_000.0)
        clock.applySntpSample(SntpSample("time.google.com", offsetMs = 120L, roundTripMs = 40L, estimatedUncertaintyMs = 20L))

        assertThat(clock.status.value.source).isEqualTo(ClockSyncSource.GNSS_CLOCK)
    }

    @Test
    fun manualDtOffsetShiftsCyclePhase() {
        val fakeMonoNs = 1_000_000_000L
        val clock = VirtualPrecisionClock(
            elapsedRealtimeNanosProvider = { fakeMonoNs },
            wallClockMillisProvider = { 15_000L }
        )
        assertThat(clock.cyclePhaseMillis(15_000L)).isEqualTo(0L)
        clock.adjustManualDtOffsetMs(150L)
        assertThat(clock.cyclePhaseMillis(15_000L)).isEqualTo(150L)
    }
}

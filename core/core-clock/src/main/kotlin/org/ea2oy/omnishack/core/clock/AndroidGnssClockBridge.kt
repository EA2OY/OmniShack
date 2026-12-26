package org.ea2oy.omnishack.core.clock

import android.annotation.SuppressLint
import android.content.Context
import android.location.GnssMeasurementsEvent
import android.location.LocationManager
import android.os.Build
import java.util.concurrent.Executors

/**
 * Android hardware GNSS clock bridge feeding VirtualPrecisionClock for <5 ms offline accuracy in SOTA/POTA.
 */
class AndroidGnssClockBridge(
    private val context: Context,
    private val clock: VirtualPrecisionClock
) {
    private val executor = Executors.newSingleThreadExecutor()
    private var registered = false

    private val callback = object : GnssMeasurementsEvent.Callback() {
        override fun onGnssMeasurementsReceived(eventArgs: GnssMeasurementsEvent) {
            val gnssClock = eventArgs.clock
            if (!gnssClock.hasFullBiasNanos()) return
            val hasLeap = gnssClock.hasLeapSecond()
            val leap = if (hasLeap) gnssClock.leapSecond else VirtualPrecisionClock.DEFAULT_GPS_UTC_LEAP_SECONDS
            val uncertainty = if (gnssClock.hasTimeUncertaintyNanos()) {
                gnssClock.timeUncertaintyNanos
            } else {
                5_000_000.0
            }
            clock.onGnssClockSample(
                gpsTimeNanos = gnssClock.timeNanos,
                fullBiasNanos = gnssClock.fullBiasNanos,
                hasLeapSecond = hasLeap,
                gnssLeapSeconds = leap,
                uncertaintyNanos = uncertainty
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (registered) return true
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                lm.registerGnssMeasurementsCallback(executor, callback)
            } else {
                @Suppress("DEPRECATION")
                lm.registerGnssMeasurementsCallback(callback)
            }
            registered = true
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun stop() {
        if (registered) {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            try {
                lm?.unregisterGnssMeasurementsCallback(callback)
            } catch (_: Exception) {
                // Safe cleanup
            } finally {
                registered = false
            }
        }
        executor.shutdownNow()
    }
}

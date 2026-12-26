package org.ea2oy.omnishack.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ClockSyncSource {
    GNSS_CLOCK,
    SNTP_MIN_RTT,
    BAND_DT_MEDIAN,
    SYSTEM_UNSYNCED
}

enum class HealthLevel {
    OK,
    WARN,
    ERROR
}

data class ClockStatus(
    val source: ClockSyncSource = ClockSyncSource.SYSTEM_UNSYNCED,
    val offsetMs: Long = 0L,
    val manualDtOffsetMs: Long = 0L,
    val estimatedUncertaintyMs: Long = 1000L,
    val leapSecondsApplied: Int = 18,
    val lastSyncElapsedMs: Long = 0L
) {
    fun healthFor(maxAllowedErrorMs: Int): HealthLevel = when {
        source == ClockSyncSource.SYSTEM_UNSYNCED -> HealthLevel.WARN
        estimatedUncertaintyMs <= maxAllowedErrorMs -> HealthLevel.OK
        estimatedUncertaintyMs <= maxAllowedErrorMs * 2 -> HealthLevel.WARN
        else -> HealthLevel.ERROR
    }

    val badgeText: String
        get() = when (source) {
            ClockSyncSource.GNSS_CLOCK -> "GNSS ±${estimatedUncertaintyMs}ms"
            ClockSyncSource.SNTP_MIN_RTT -> "NTP ±${estimatedUncertaintyMs}ms"
            ClockSyncSource.BAND_DT_MEDIAN -> "DT ±${estimatedUncertaintyMs}ms"
            ClockSyncSource.SYSTEM_UNSYNCED -> "SYS (sin sync)"
        }
}

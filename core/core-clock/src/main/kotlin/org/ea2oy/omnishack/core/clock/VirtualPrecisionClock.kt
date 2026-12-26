package org.ea2oy.omnishack.core.clock

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.ea2oy.omnishack.core.model.ClockStatus
import org.ea2oy.omnishack.core.model.ClockSyncSource
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.math.abs

/**
 * Virtual high-precision UTC clock (<50 ms without root) implementing ADR-005 & Carbon Review §1.3:
 * 1) GNSS_CLOCK (with DEFAULT_GPS_UTC_LEAP_SECONDS = 18 fallback when GnssClock.hasLeapSecond() == false)
 * 2) SNTP_MIN_RTT (multi-sample min-RTT filter, runs in parallel at t=0 so indoor users never block on GPS)
 * 3) BAND_DT_MEDIAN (statistical fallback from decoded signals when offline & indoors)
 * 4) Manual fine DT offset (±50ms/±100ms)
 */
class VirtualPrecisionClock(
    private val elapsedRealtimeNanosProvider: () -> Long = { System.nanoTime() },
    private val wallClockMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    companion object {
        /** Current GPS - UTC leap seconds offset (updatable via offline JSON config). */
        const val DEFAULT_GPS_UTC_LEAP_SECONDS = 18
        private const val GPS_EPOCH_UNIX_OFFSET_MS = 315_964_800_000L // 1980-01-06T00:00:00Z
        private const val NTP_EPOCH_UNIX_OFFSET_SEC = 2_208_988_800L  // 1900 -> 1970
        private const val GNSS_SANITY_MAX_DIFF_MS = 3_000L
        private const val MAX_DT_HISTORY = 16

        val DEFAULT_NTP_SERVERS = listOf(
            "time.cloudflare.com",
            "time.google.com",
            "pool.ntp.org"
        )
    }

    @Volatile
    private var refUtcMillis: Long = wallClockMillisProvider()

    @Volatile
    private var refElapsedNanos: Long = elapsedRealtimeNanosProvider()

    @Volatile
    private var leapSeconds: Int = DEFAULT_GPS_UTC_LEAP_SECONDS

    private val recentDtSamplesMs = ArrayDeque<Long>(MAX_DT_HISTORY)

    private val _status = MutableStateFlow(
        ClockStatus(
            source = ClockSyncSource.SYSTEM_UNSYNCED,
            offsetMs = 0L,
            manualDtOffsetMs = 0L,
            estimatedUncertaintyMs = 1000L,
            leapSecondsApplied = leapSeconds
        )
    )
    val status: StateFlow<ClockStatus> = _status.asStateFlow()

    fun setConfiguredLeapSeconds(seconds: Int) {
        if (seconds in 15..30) {
            leapSeconds = seconds
            _status.update { it.copy(leapSecondsApplied = seconds) }
        }
    }

    /** Current high-precision UTC epoch in milliseconds anchored to monotonic elapsed time. */
    fun currentUtcMillis(): Long {
        val elapsedDeltaMs = (elapsedRealtimeNanosProvider() - refElapsedNanos) / 1_000_000L
        return refUtcMillis + elapsedDeltaMs + _status.value.manualDtOffsetMs
    }

    /**
     * Seconds elapsed inside the current synchronous cycle (15.0s FT8, 7.5s FT4, 3.8s FT2, 120s WSPR).
     */
    fun cyclePhaseMillis(cycleDurationMs: Long): Long {
        require(cycleDurationMs > 0L)
        val utc = currentUtcMillis()
        val rem = utc % cycleDurationMs
        return if (rem >= 0) rem else rem + cycleDurationMs
    }

    /**
     * Slot parity (0 = even/first, 1 = odd/second) for synchronous weak-signal modes.
     */
    fun currentSlotParity(cycleDurationMs: Long): Int {
        require(cycleDurationMs > 0L)
        return ((currentUtcMillis() / cycleDurationMs) % 2L).toInt()
    }

    /**
     * Adjusts manual DT offset (e.g., +/- 50 ms) without losing underlying reference.
     */
    fun adjustManualDtOffsetMs(deltaMs: Long) {
        _status.update { it.copy(manualDtOffsetMs = (it.manualDtOffsetMs + deltaMs).coerceIn(-5_000L, 5_000L)) }
    }

    fun resetManualDtOffset() {
        _status.update { it.copy(manualDtOffsetMs = 0L) }
    }

    /**
     * Feeds a raw GNSS hardware clock reading (Android GnssClock).
     * Handles Qualcomm/MediaTek cold-start bug where hasLeapSecond() == false for 12.5 minutes (or forever)
     * by falling back to DEFAULT_GPS_UTC_LEAP_SECONDS = 18 and cross-checking sanity against wall/band clock.
     */
    fun onGnssClockSample(
        gpsTimeNanos: Long,
        fullBiasNanos: Long,
        hasLeapSecond: Boolean,
        gnssLeapSeconds: Int,
        uncertaintyNanos: Double
    ): Boolean {
        val effectiveLeap = if (hasLeapSecond && gnssLeapSeconds in 15..30) gnssLeapSeconds else leapSeconds
        val gpsTotalNanos = gpsTimeNanos - fullBiasNanos
        val utcMillis = GPS_EPOCH_UNIX_OFFSET_MS + (gpsTotalNanos / 1_000_000L) - (effectiveLeap * 1_000L)
        val wallMillis = wallClockMillisProvider()
        val sanityDiff = abs(utcMillis - wallMillis)

        // Sanity guard against corrupted OEM HAL fullBiasNanos or missing leap second drift
        if (sanityDiff > GNSS_SANITY_MAX_DIFF_MS && _status.value.source != ClockSyncSource.SYSTEM_UNSYNCED) {
            return false
        }

        val nowElapsed = elapsedRealtimeNanosProvider()
        refUtcMillis = utcMillis
        refElapsedNanos = nowElapsed
        val uncertaintyMs = (uncertaintyNanos / 1_000_000.0).toLong().coerceIn(1L, 50L)

        _status.update {
            it.copy(
                source = ClockSyncSource.GNSS_CLOCK,
                offsetMs = utcMillis - wallMillis,
                estimatedUncertaintyMs = uncertaintyMs,
                leapSecondsApplied = effectiveLeap,
                lastSyncElapsedMs = nowElapsed / 1_000_000L
            )
        }
        return true
    }

    /**
     * Multi-sample SNTP sync with minimum-RTT outlier rejection (Kronos pattern).
     * Runs immediately at startup in parallel with GNSS so indoor stations sync in <1s.
     */
    suspend fun syncSntp(
        servers: List<String> = DEFAULT_NTP_SERVERS,
        samplesPerServer: Int = 2,
        timeoutMs: Int = 1500
    ): SntpSample? = withContext(ioDispatcher) {
        val validSamples = mutableListOf<SntpSample>()
        for (host in servers) {
            repeat(samplesPerServer) {
                querySingleNtp(host, timeoutMs)?.let { validSamples.add(it) }
            }
        }
        if (validSamples.isEmpty()) return@withContext null

        // Minimum-RTT sample minimizes asymmetric network path jitter
        val best = validSamples.minBy { it.roundTripMs }
        applySntpSample(best)
        best
    }

    internal fun applySntpSample(sample: SntpSample) {
        // Do not downgrade an active high-precision GNSS fix unless GNSS is stale (>5 min)
        val current = _status.value
        val nowElapsedMs = elapsedRealtimeNanosProvider() / 1_000_000L
        if (current.source == ClockSyncSource.GNSS_CLOCK &&
            (nowElapsedMs - current.lastSyncElapsedMs) < 300_000L &&
            current.estimatedUncertaintyMs < sample.estimatedUncertaintyMs
        ) {
            return
        }

        val wallNow = wallClockMillisProvider()
        val nowElapsed = elapsedRealtimeNanosProvider()
        refUtcMillis = wallNow + sample.offsetMs
        refElapsedNanos = nowElapsed

        _status.update {
            it.copy(
                source = ClockSyncSource.SNTP_MIN_RTT,
                offsetMs = sample.offsetMs,
                estimatedUncertaintyMs = sample.estimatedUncertaintyMs,
                lastSyncElapsedMs = nowElapsed / 1_000_000L
            )
        }
    }

    /**
     * Level 3 fallback (JTSync pattern): feeds decoded DT offsets (in seconds) when neither GNSS nor NTP is available.
     * Requires at least 3 stations before adjusting the virtual clock via median.
     */
    fun recordDecodedDtSeconds(dtSeconds: Double): Boolean {
        val dtMs = (dtSeconds * 1000.0).toLong()
        if (abs(dtMs) > 2_500L) return false
        synchronized(recentDtSamplesMs) {
            if (recentDtSamplesMs.size >= MAX_DT_HISTORY) {
                recentDtSamplesMs.removeFirst()
            }
            recentDtSamplesMs.addLast(dtMs)
            if (recentDtSamplesMs.size < 3) return false

            val currentSource = _status.value.source
            if (currentSource == ClockSyncSource.GNSS_CLOCK || currentSource == ClockSyncSource.SNTP_MIN_RTT) {
                return false
            }

            val sorted = recentDtSamplesMs.sorted()
            val medianDtMs = sorted[sorted.size / 2]
            if (abs(medianDtMs) < 25L) return false

            val nowElapsed = elapsedRealtimeNanosProvider()
            val currentUtc = currentUtcMillis()
            // Positive decoded DT means remote stations appear late -> our clock is fast -> subtract median
            refUtcMillis = currentUtc - medianDtMs - _status.value.manualDtOffsetMs
            refElapsedNanos = nowElapsed
            recentDtSamplesMs.clear()

            _status.update {
                it.copy(
                    source = ClockSyncSource.BAND_DT_MEDIAN,
                    offsetMs = refUtcMillis - wallClockMillisProvider(),
                    estimatedUncertaintyMs = 45L,
                    lastSyncElapsedMs = nowElapsed / 1_000_000L
                )
            }
            return true
        }
    }

    private fun querySingleNtp(host: String, timeoutMs: Int): SntpSample? {
        return try {
            val address = InetAddress.getByName(host)
            DatagramSocket().use { socket ->
                socket.soTimeout = timeoutMs
                val buffer = ByteArray(48)
                buffer[0] = 0x1B // LI=0, VN=3, Mode=3 (Client)

                val t1Wall = wallClockMillisProvider()
                val t1Mono = elapsedRealtimeNanosProvider()
                writeNtpTimestamp(buffer, 40, t1Wall)

                socket.send(DatagramPacket(buffer, buffer.size, address, 123))
                val response = DatagramPacket(buffer, buffer.size)
                socket.receive(response)

                val t4Mono = elapsedRealtimeNanosProvider()
                val rttMs = ((t4Mono - t1Mono) / 1_000_000L).coerceAtLeast(1L)
                val t4Wall = t1Wall + rttMs

                val t2 = readNtpTimestampMillis(buffer, 32)
                val t3 = readNtpTimestampMillis(buffer, 40)
                if (t2 == 0L || t3 == 0L) return null

                val offsetMs = ((t2 - t1Wall) + (t3 - t4Wall)) / 2L
                SntpSample(
                    server = host,
                    offsetMs = offsetMs,
                    roundTripMs = rttMs,
                    estimatedUncertaintyMs = (rttMs / 2L).coerceAtLeast(5L)
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun writeNtpTimestamp(buf: ByteArray, offset: Int, unixMillis: Long) {
        val seconds = (unixMillis / 1000L) + NTP_EPOCH_UNIX_OFFSET_SEC
        val fraction = ((unixMillis % 1000L) * 0x100000000L) / 1000L
        buf[offset] = (seconds shr 24).toByte()
        buf[offset + 1] = (seconds shr 16).toByte()
        buf[offset + 2] = (seconds shr 8).toByte()
        buf[offset + 3] = seconds.toByte()
        buf[offset + 4] = (fraction shr 24).toByte()
        buf[offset + 5] = (fraction shr 16).toByte()
        buf[offset + 6] = (fraction shr 8).toByte()
        buf[offset + 7] = fraction.toByte()
    }

    private fun readNtpTimestampMillis(buf: ByteArray, offset: Int): Long {
        val sec = ((buf[offset].toLong() and 0xFF) shl 24) or
            ((buf[offset + 1].toLong() and 0xFF) shl 16) or
            ((buf[offset + 2].toLong() and 0xFF) shl 8) or
            (buf[offset + 3].toLong() and 0xFF)
        val frac = ((buf[offset + 4].toLong() and 0xFF) shl 24) or
            ((buf[offset + 5].toLong() and 0xFF) shl 16) or
            ((buf[offset + 6].toLong() and 0xFF) shl 8) or
            (buf[offset + 7].toLong() and 0xFF)
        if (sec == 0L && frac == 0L) return 0L
        val unixSec = sec - NTP_EPOCH_UNIX_OFFSET_SEC
        val ms = (frac * 1000L) / 0x100000000L
        return unixSec * 1000L + ms
    }
}

data class SntpSample(
    val server: String,
    val offsetMs: Long,
    val roundTripMs: Long,
    val estimatedUncertaintyMs: Long
)

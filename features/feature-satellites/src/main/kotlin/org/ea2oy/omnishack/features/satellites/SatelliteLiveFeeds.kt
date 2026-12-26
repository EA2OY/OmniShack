package org.ea2oy.omnishack.features.satellites

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

@Serializable
data class HamsAtRoverAlert(
    val id: String = "",
    val callsign: String,
    @SerialName("sat_name") val satName: String,
    val grids: List<String> = emptyList(),
    @SerialName("aos_at") val aosAtIso: String = "",
    val mode: String = "FM",
    val comment: String = ""
) {
    fun hasNewVuccGrid(workedGrids4: Set<String>): Boolean =
        grids.any { it.take(4).uppercase() !in workedGrids4 }
}

@Serializable
enum class AmsatSatHealth { ACTIVE, INTERMITTENT, INACTIVE, BEACON_ONLY, UNKNOWN }

data class AmsatStatusSummary(
    val satName: String,
    val health: AmsatSatHealth,
    val recentReportsCount: Int
)

/**
 * Live Satellite Community Feeds (research/10-satelites-radioaficionados.md):
 * - Hams.at Rover Alerts API (flags NEW VUCC GRID rovers automatically!)
 * - AMSAT Live OSCAR Status API v1 traffic-light aggregator.
 */
class SatelliteLiveFeedsClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun fetchHamsAtAlerts(
        endpointUrl: String = "https://hams.at/api/alerts",
        bearerToken: String? = null
    ): List<HamsAtRoverAlert> {
        val reqBuilder = Request.Builder().url(endpointUrl).get()
        if (!bearerToken.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $bearerToken")
        }
        return runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string().orEmpty()
                parseHamsAtAlertsJson(body)
            }
        }.getOrDefault(emptyList())
    }

    fun parseHamsAtAlertsJson(rawJson: String): List<HamsAtRoverAlert> {
        return runCatching {
            json.decodeFromString<List<HamsAtRoverAlert>>(rawJson)
        }.getOrDefault(emptyList())
    }

    fun summarizeAmsatStatus(satName: String, recentStatusTokens: List<String>): AmsatStatusSummary {
        if (recentStatusTokens.isEmpty()) return AmsatStatusSummary(satName, AmsatSatHealth.UNKNOWN, 0)
        val heard = recentStatusTokens.count { it.equals("Transponder/Repeater active", ignoreCase = true) || it.equals("ACTIVE", ignoreCase = true) }
        val notHeard = recentStatusTokens.count { it.equals("Not heard", ignoreCase = true) || it.equals("INACTIVE", ignoreCase = true) }
        val beaconOnly = recentStatusTokens.count { it.contains("Telemetry", ignoreCase = true) || it.contains("Beacon", ignoreCase = true) }
        val health = when {
            heard > 0 && notHeard == 0 -> AmsatSatHealth.ACTIVE
            heard > 0 && notHeard > 0 -> AmsatSatHealth.INTERMITTENT
            beaconOnly > 0 -> AmsatSatHealth.BEACON_ONLY
            notHeard > 0 -> AmsatSatHealth.INACTIVE
            else -> AmsatSatHealth.UNKNOWN
        }
        return AmsatStatusSummary(satName, health, recentStatusTokens.size)
    }
}

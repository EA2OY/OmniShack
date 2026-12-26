package org.ea2oy.omnishack.features.portable

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.ea2oy.omnishack.core.awards.AwardProgram
import java.util.Locale
import java.util.concurrent.TimeUnit

data class PortableSpotRequest(
    val activatorCallsign: String,
    val program: AwardProgram,
    val reference: String,
    val freqKhz: Double,
    val mode: String,
    val comment: String = "CQ Portable via OmniShack"
)

enum class SpottingLayerUsed {
    LAYER_1_HTTP_API,
    LAYER_2_SMS_GATEWAY,
    LAYER_3_SOTAMAT_FT8_OFFGRID
}

data class SpotDispatchResult(
    val layerUsed: SpottingLayerUsed,
    val deliveredDirectly: Boolean,
    val formattedPayload: String,
    val statusMessage: String
)

/**
 * 3-Layer Resilient Portable Spotting Engine (LOGBOOK-AND-PORTABLE-SPEC.md §2.1):
 * - Layer 1: Direct HTTP API (pota.app / llota.app / sotawatch) when data coverage exists
 * - Layer 2: Compact SMS Gateway text payload when only 2G/SMS signal exists
 * - Layer 3: Off-grid SOTAmat FT8 13-char frame when zero cellular signal exists!
 */
class ThreeLayerSpotter(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {
    fun dispatchSpot(
        req: PortableSpotRequest,
        hasInternet: Boolean,
        hasSmsSignal: Boolean,
        potaSpotUrl: String = DEFAULT_POTA_SPOT_URL
    ): SpotDispatchResult {
        if (hasInternet && req.program == AwardProgram.POTA) {
            val payload = buildJsonObject {
                put("activator", req.activatorCallsign.uppercase())
                put("spotter", req.activatorCallsign.uppercase())
                put("frequency", String.format(Locale.US, "%.1f", req.freqKhz))
                put("reference", req.reference.uppercase())
                put("mode", req.mode.uppercase())
                put("source", "OmniShack")
                put("comments", req.comment)
            }.toString()
            val ok = runCatching {
                val httpReq = Request.Builder()
                    .url(potaSpotUrl)
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                httpClient.newCall(httpReq).execute().use { it.isSuccessful }
            }.getOrDefault(false)
            if (ok) {
                return SpotDispatchResult(SpottingLayerUsed.LAYER_1_HTTP_API, true, payload, "Spot enviado a pota.app (Capa 1 HTTP)")
            }
        }

        if (hasSmsSignal) {
            val smsText = formatSmsSpotText(req)
            return SpotDispatchResult(SpottingLayerUsed.LAYER_2_SMS_GATEWAY, false, smsText, "Listo para enviar por SMS Gateway (Capa 2)")
        }

        val cleanCall = req.activatorCallsign.uppercase().substringBefore('/').take(6)
        val ft8Frame = "STM $cleanCall S1".take(13)
        return SpotDispatchResult(SpottingLayerUsed.LAYER_3_SOTAMAT_FT8_OFFGRID, false, ft8Frame, "Sin cobertura: usar trama FT8 SOTAmat '$ft8Frame' (Capa 3)")
    }

    fun formatSmsSpotText(req: PortableSpotRequest): String {
        return String.format(
            Locale.US,
            "!%s %s %.1f %s %s",
            req.reference.uppercase(),
            req.activatorCallsign.uppercase(),
            req.freqKhz,
            req.mode.uppercase(),
            req.comment.take(24)
        ).trim()
    }

    companion object {
        const val DEFAULT_POTA_SPOT_URL = "https://api.pota.app/spot"
        fun createDefault(): ThreeLayerSpotter = ThreeLayerSpotter()
    }
}

data class NcdxfBeacon(
    val slotIndex0To17: Int,
    val callsign: String,
    val location: String,
    val grid: String
)

data class ActiveBeaconTransmission(
    val bandLabel: String,
    val freqKhz: Double,
    val beacon: NcdxfBeacon,
    val secondsRemainingInSlot: Int
)

/**
 * 100% Offline Synchronized NCDXF / IARU International Beacon Project Clock (18 Beacons × 5 Bands)
 * + Solar Flux / K-Index HF Band Condition Estimator.
 */
object PropagationAndBeacons {

    val NCDXF_BEACONS: List<NcdxfBeacon> = listOf(
        NcdxfBeacon(0, "4U1UN", "New York (UN)", "FN30"),
        NcdxfBeacon(1, "VE8AT", "Nunavut, Canada", "EQ79"),
        NcdxfBeacon(2, "W6WX", "California, USA", "CM97"),
        NcdxfBeacon(3, "KH6RS", "Maui, Hawaii", "BL10"),
        NcdxfBeacon(4, "ZL6B", "New Zealand", "RE78"),
        NcdxfBeacon(5, "VK6RBP", "Perth, Australia", "OF87"),
        NcdxfBeacon(6, "JA2IGY", "Japan", "PM84"),
        NcdxfBeacon(7, "RR9O", "Novosibirsk", "NO14"),
        NcdxfBeacon(8, "VR2B", "Hong Kong", "OL72"),
        NcdxfBeacon(9, "4S7B", "Sri Lanka", "MJ96"),
        NcdxfBeacon(10, "ZS6DN", "Johannesburg", "KG44"),
        NcdxfBeacon(11, "5Z4B", "Kenya", "KI88"),
        NcdxfBeacon(12, "4X6TU", "Tel Aviv, Israel", "KM72"),
        NcdxfBeacon(13, "OH2B", "Espoo, Finland", "KP20"),
        NcdxfBeacon(14, "CS3B", "Madeira (EA vecino!)", "IM12"),
        NcdxfBeacon(15, "LU4AA", "Buenos Aires", "GF05"),
        NcdxfBeacon(16, "OA4B", "Lima, Peru", "FH17"),
        NcdxfBeacon(17, "YV5B", "Caracas, Venezuela", "FK60")
    )

    val BEACON_BANDS: List<Pair<String, Double>> = listOf(
        "20m" to 14_100.0,
        "17m" to 18_110.0,
        "15m" to 21_150.0,
        "12m" to 24_930.0,
        "10m" to 28_200.0
    )

    /**
     * Exact UTC math: every 180 seconds (3 minutes), the 18 beacons cycle through 10-second slots
     * shifting by 1 band every 10 seconds across 20m -> 17m -> 15m -> 12m -> 10m.
     */
    fun activeBeaconsAtUtc(utcMillis: Long): List<ActiveBeaconTransmission> {
        val totalSec = (utcMillis / 1_000L)
        val secInCycle = ((totalSec % 180L) + 180L) % 180L
        val slot20m = (secInCycle / 10L).toInt() // 0..17
        val remaining = 10 - (secInCycle % 10L).toInt()

        return BEACON_BANDS.mapIndexed { bandOffset, (bandLabel, freqKhz) ->
            val beaconIdx = ((slot20m - bandOffset) % 18 + 18) % 18
            ActiveBeaconTransmission(
                bandLabel = bandLabel,
                freqKhz = freqKhz,
                beacon = NCDXF_BEACONS[beaconIdx],
                secondsRemainingInSlot = remaining
            )
        }
    }

    fun estimateHfBandCondition(sfi: Int, kIndex: Int, isHighBand20mTo10m: Boolean): String {
        if (kIndex >= 5) return "POBRE (Tormenta Geomagnética K=$kIndex)"
        return if (isHighBand20mTo10m) {
            when {
                sfi >= 150 && kIndex <= 2 -> "EXCELENTE (10m–20m abiertas DX)"
                sfi >= 100 && kIndex <= 3 -> "BUENA"
                else -> "REGULAR"
            }
        } else {
            when {
                kIndex <= 2 -> "BUENA (40m–80m limpias)"
                kIndex <= 4 -> "REGULAR"
                else -> "POBRE"
            }
        }
    }
}

package org.ea2oy.omnishack.core.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.ea2oy.omnishack.core.logbook.AdifCodec
import org.ea2oy.omnishack.core.model.QsoRecord
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@Serializable
enum class SyncService(val displayName: String, val minIntervalMs: Long = 500L) {
    QRZ_LOGBOOK("QRZ.com Logbook", 500L),
    EQSL_CC("eQSL.cc", 11_500L), // Strict anti-ban rate limit (>= 11 s per QSL-MANAGER-AND-DESIGNER-SPEC!)
    CLUB_LOG("Club Log", 500L),
    WAVELOG_CLOUDLOG("Wavelog / Cloudlog", 250L),
    QSONET_ADIF("QSOnet.es / Webhook ADIF", 500L),
    HRDLOG("HRDLog.net", 1_000L),
    HAMQTH("HamQTH", 1_000L),
    LOTW("ARRL LoTW", 2_000L)
}

@Serializable
data class SyncServiceConfig(
    val service: SyncService,
    val enabled: Boolean = false,
    val endpointUrl: String,
    val apiKey: String = "",
    val username: String = "",
    val password: String = "",
    val stationProfileId: String = "1"
)

data class SyncUploadResult(
    val service: SyncService,
    val qsoUuid: String,
    val success: Boolean,
    val httpCode: Int = 0,
    val message: String = "",
    val retryable: Boolean = false
)

/**
 * Offline-First Fan-Out Logbook Synchronization Engine (LOGBOOK-AND-PORTABLE-SPEC.md §4):
 * - Supports QRZ.com, eQSL.cc (with strict >=11.5s rate limit), Club Log, Wavelog/Cloudlog, HRDLog, LoTW
 * - Enforces per-service rate limiting and exponential retry backoff.
 */
class SyncFanOutEngine(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val clockMsProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val lastRequestTimestampMs = ConcurrentHashMap<SyncService, Long>()

    fun uploadQsoToAllEnabled(
        qso: QsoRecord,
        configs: List<SyncServiceConfig>
    ): List<SyncUploadResult> {
        return configs.filter { it.enabled }.map { cfg -> uploadQso(qso, cfg) }
    }

    fun uploadQso(qso: QsoRecord, config: SyncServiceConfig): SyncUploadResult {
        val now = clockMsProvider()
        val prev = lastRequestTimestampMs[config.service] ?: 0L
        val elapsed = now - prev
        if (prev > 0L && elapsed < config.service.minIntervalMs) {
            return SyncUploadResult(
                service = config.service,
                qsoUuid = qso.uuid,
                success = false,
                httpCode = 429,
                message = "Rate-limit local activo (${config.service.minIntervalMs - elapsed} ms restantes)",
                retryable = true
            )
        }
        lastRequestTimestampMs[config.service] = now

        val adifSingle = AdifCodec.formatSingleRecord(qso)
        return try {
            when (config.service) {
                SyncService.QRZ_LOGBOOK -> uploadQrz(qso.uuid, adifSingle, config)
                SyncService.EQSL_CC -> uploadEqsl(qso.uuid, adifSingle, config)
                SyncService.CLUB_LOG -> uploadClubLog(qso, adifSingle, config)
                SyncService.WAVELOG_CLOUDLOG -> uploadWavelog(qso.uuid, adifSingle, config)
                SyncService.QSONET_ADIF -> uploadQsonetWebhook(qso.uuid, adifSingle, config)
                SyncService.HRDLOG -> uploadHrdLog(qso, adifSingle, config)
                SyncService.HAMQTH -> uploadGenericFormAdif(qso.uuid, adifSingle, config)
                SyncService.LOTW -> SyncUploadResult(
                    service = SyncService.LOTW,
                    qsoUuid = qso.uuid,
                    success = false,
                    message = "LoTW requiere firma .tq8 previa con certificado PKCS#12 (LotwCertificateBridge)",
                    retryable = false
                )
            }
        } catch (e: Exception) {
            SyncUploadResult(
                service = config.service,
                qsoUuid = qso.uuid,
                success = false,
                message = e.message ?: "Error de red",
                retryable = true
            )
        }
    }

    fun fetchLotwConfirmations(username: String, password: String, sinceIsoDate: String, baseUrl: String = DEFAULT_LOTW_REPORT_URL): List<QsoRecord> {
        val url = "$baseUrl?login=$username&password=$password&qso_query=1&qso_qsl=yes&qso_qslsince=$sinceIsoDate&qso_qsldetail=yes"
        val req = Request.Builder().url(url).get().build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val body = resp.body?.string().orEmpty()
            return AdifCodec.parseAdif(body)
        }
    }

    private fun uploadQrz(uuid: String, adif: String, cfg: SyncServiceConfig): SyncUploadResult {
        val body = FormBody.Builder()
            .add("KEY", cfg.apiKey)
            .add("ACTION", "INSERT")
            .add("OPTION", "REPLACE")
            .add("ADIF", adif)
            .build()
        val req = Request.Builder().url(cfg.endpointUrl).post(body).build()
        httpClient.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            val ok = resp.isSuccessful && (text.contains("RESULT=OK") || text.contains("RESULT=REPLACE"))
            return SyncUploadResult(SyncService.QRZ_LOGBOOK, uuid, ok, resp.code, text.take(160), retryable = !ok && resp.code >= 500)
        }
    }

    private fun uploadEqsl(uuid: String, adif: String, cfg: SyncServiceConfig): SyncUploadResult {
        val wrapped = "<ADIF_VER:5>3.1.4<EQSL_USER:${cfg.username.length}>${cfg.username}<EQSL_PSWD:${cfg.password.length}>${cfg.password}<EOH>\r\n$adif"
        val body = FormBody.Builder().add("ADIFData", wrapped).build()
        val req = Request.Builder().url(cfg.endpointUrl).post(body).build()
        httpClient.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            val ok = resp.isSuccessful && (text.contains("Result: 1 out of 1") || text.contains("duplicate", ignoreCase = true))
            return SyncUploadResult(SyncService.EQSL_CC, uuid, ok, resp.code, text.take(160), retryable = !ok)
        }
    }

    private fun uploadClubLog(qso: QsoRecord, adif: String, cfg: SyncServiceConfig): SyncUploadResult {
        val body = FormBody.Builder()
            .add("email", cfg.username)
            .add("password", cfg.password)
            .add("callsign", qso.stationCallsign.ifBlank { cfg.username })
            .add("api", cfg.apiKey)
            .add("adif", adif)
            .build()
        val req = Request.Builder().url(cfg.endpointUrl).post(body).build()
        httpClient.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            val ok = resp.isSuccessful
            return SyncUploadResult(SyncService.CLUB_LOG, qso.uuid, ok, resp.code, text.take(160), retryable = resp.code >= 500)
        }
    }

    private fun uploadWavelog(uuid: String, adif: String, cfg: SyncServiceConfig): SyncUploadResult {
        val payload = buildJsonObject {
            put("key", cfg.apiKey)
            put("station_profile_id", cfg.stationProfileId)
            put("type", "adif")
            put("string", adif)
        }.toString()
        val req = Request.Builder()
            .url(cfg.endpointUrl)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            val ok = resp.isSuccessful && (text.contains("created", ignoreCase = true) || text.contains("ok", ignoreCase = true) || resp.code in 200..201)
            return SyncUploadResult(SyncService.WAVELOG_CLOUDLOG, uuid, ok, resp.code, text.take(160), retryable = resp.code >= 500)
        }
    }

    private fun uploadQsonetWebhook(uuid: String, adif: String, cfg: SyncServiceConfig): SyncUploadResult {
        val url = cfg.endpointUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return SyncUploadResult(SyncService.QSONET_ADIF, uuid, false, 0, "Configura una URL https:// válida desde tu panel qsonet.es", retryable = false)
        }
        val payload = buildJsonObject {
            put("key", cfg.apiKey)
            put("type", "adif")
            put("adif", adif)
            put("string", adif)
            put("app", "OmniShack")
        }.toString()
        val builder = Request.Builder()
            .url(url)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
        if (cfg.apiKey.isNotBlank()) {
            builder.addHeader("X-API-Key", cfg.apiKey)
        }
        httpClient.newCall(builder.build()).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            return SyncUploadResult(SyncService.QSONET_ADIF, uuid, resp.isSuccessful, resp.code, text.take(160), retryable = resp.code >= 500)
        }
    }

    private fun uploadHrdLog(qso: QsoRecord, adif: String, cfg: SyncServiceConfig): SyncUploadResult {
        val body = FormBody.Builder()
            .add("Callsign", qso.stationCallsign)
            .add("Code", cfg.apiKey)
            .add("App", "OmniShack")
            .add("ADIFData", adif)
            .build()
        val req = Request.Builder().url(cfg.endpointUrl).post(body).build()
        httpClient.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            return SyncUploadResult(SyncService.HRDLOG, qso.uuid, resp.isSuccessful, resp.code, text.take(160), retryable = resp.code >= 500)
        }
    }

    private fun uploadGenericFormAdif(uuid: String, adif: String, cfg: SyncServiceConfig): SyncUploadResult {
        val body = FormBody.Builder()
            .add("u", cfg.username)
            .add("p", cfg.password)
            .add("adif", adif)
            .build()
        val req = Request.Builder().url(cfg.endpointUrl).post(body).build()
        httpClient.newCall(req).execute().use { resp ->
            return SyncUploadResult(cfg.service, uuid, resp.isSuccessful, resp.code, resp.body?.string().orEmpty().take(160), retryable = resp.code >= 500)
        }
    }

    companion object {
        const val DEFAULT_QRZ_URL = "https://logbook.qrz.com/api"
        const val DEFAULT_EQSL_URL = "https://www.eQSL.cc/qslcard/importADIF.cfm"
        const val DEFAULT_CLUBLOG_URL = "https://clublog.org/realtime.php"
        const val DEFAULT_HRDLOG_URL = "https://robot.hrdlog.net/newentry.aspx"
        const val DEFAULT_LOTW_REPORT_URL = "https://lotw.arrl.org/lotwuser/lotwreport.adi"

        fun createDefault(): SyncFanOutEngine = SyncFanOutEngine()

        fun computeBackoffDelayMs(attempt: Int): Long {
            val exp = 1L shl attempt.coerceIn(0, 8)
            return minOf(exp * 5_000L, 1_800_000L) // 5s .. max 30 min
        }
    }
}

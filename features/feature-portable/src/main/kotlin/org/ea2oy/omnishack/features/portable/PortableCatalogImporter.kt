package org.ea2oy.omnishack.features.portable

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.ea2oy.omnishack.core.awards.AwardProgram
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Online & Offline Portable Reference Catalog Importer (LOGBOOK-AND-PORTABLE-SPEC.md §6):
 * - Parses official pota.app CSV (`all_parks_ext.csv`), SOTA `summitslist.csv`, and Spain DME/URE CSVs
 * - Persists downloaded catalogs offline in JSON cache so portable field operation works 100% off-grid!
 */
class PortableCatalogImporter(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun parsePotaParksCsv(csvText: String, countryFilterPrefix: String = "ES-"): List<PortableReferencePoint> {
        val out = mutableListOf<PortableReferencePoint>()
        val lines = csvText.lineSequence().drop(1)
        for (line in lines) {
            if (line.isBlank()) continue
            val cols = splitCsvRow(line)
            if (cols.size < 7) continue
            val ref = cols[0].trim().uppercase()
            if (countryFilterPrefix.isNotEmpty() && !ref.startsWith(countryFilterPrefix)) continue
            val name = cols[1].trim()
            val lat = cols[5].trim().toDoubleOrNull() ?: continue
            val lon = cols[6].trim().toDoubleOrNull() ?: continue
            val loc = cols.getOrNull(4)?.trim().orEmpty()
            out.add(
                PortableReferencePoint(
                    id = "pota_${ref.lowercase().replace('-', '_')}",
                    program = AwardProgram.POTA,
                    reference = ref,
                    name = name,
                    lat = lat,
                    lon = lon,
                    provinceOrRegion = loc,
                    notes = "Importado de pota.app CSV"
                )
            )
        }
        return out
    }

    fun parseSotaSummitsCsv(csvText: String, associationFilter: String = "EA"): List<PortableReferencePoint> {
        val out = mutableListOf<PortableReferencePoint>()
        for (line in csvText.lineSequence()) {
            if (line.isBlank() || line.startsWith("SummitCode") || line.startsWith("SOTA")) continue
            val cols = splitCsvRow(line)
            if (cols.size < 11) continue
            val code = cols[0].trim().uppercase()
            if (associationFilter.isNotEmpty() && !code.startsWith(associationFilter)) continue
            val name = cols[3].trim()
            val altM = cols[4].trim().toIntOrNull() ?: 0
            val lon = cols[8].trim().toDoubleOrNull() ?: continue
            val lat = cols[9].trim().toDoubleOrNull() ?: continue
            val pts = cols[10].trim().toIntOrNull() ?: 1
            out.add(
                PortableReferencePoint(
                    id = "sota_${code.lowercase().replace('/', '_').replace('-', '_')}",
                    program = AwardProgram.SOTA,
                    reference = code,
                    name = name,
                    lat = lat,
                    lon = lon,
                    altitudeMeters = altM,
                    provinceOrRegion = code.substringBefore('/'),
                    points = pts,
                    notes = "Importado de SOTA summitslist.csv ($pts pts)"
                )
            )
        }
        return out
    }

    fun parseSpainDmeCsv(csvText: String): List<PortableReferencePoint> {
        val out = mutableListOf<PortableReferencePoint>()
        for (line in csvText.lineSequence().drop(1)) {
            if (line.isBlank()) continue
            val cols = splitCsvRow(line)
            if (cols.size < 5) continue
            val code = cols[0].trim()
            val name = cols[1].trim()
            val prov = cols[2].trim().uppercase()
            val lat = cols[3].trim().toDoubleOrNull() ?: continue
            val lon = cols[4].trim().toDoubleOrNull() ?: continue
            out.add(
                PortableReferencePoint(
                    id = "dme_$code",
                    program = AwardProgram.DME,
                    reference = code,
                    name = name,
                    lat = lat,
                    lon = lon,
                    provinceOrRegion = prov,
                    notes = "Municipio DME España"
                )
            )
        }
        return out
    }

    fun fetchPotaSpainOnline(url: String = DEFAULT_POTA_CSV_URL, limit: Int = 500): List<PortableReferencePoint> {
        val req = Request.Builder().url(url).get().build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val text = resp.body?.string().orEmpty()
                parsePotaParksCsv(text, "ES-").take(limit)
            }
        }.getOrDefault(emptyList())
    }

    fun saveOfflineCache(cacheFile: File, points: List<PortableReferencePoint>) {
        cacheFile.parentFile?.mkdirs()
        cacheFile.writeText(json.encodeToString(points))
    }

    fun loadOfflineCache(cacheFile: File): List<PortableReferencePoint> {
        if (!cacheFile.exists()) return emptyList()
        return runCatching { json.decodeFromString<List<PortableReferencePoint>>(cacheFile.readText()) }.getOrDefault(emptyList())
    }

    private fun splitCsvRow(line: String): List<String> {
        val res = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    res.add(cur.toString())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
        }
        res.add(cur.toString())
        return res
    }

    companion object {
        const val DEFAULT_POTA_CSV_URL = "https://pota.app/all_parks_ext.csv"
    }
}

package org.ea2oy.omnishack.core.awards

import java.io.InputStream

data class DxccEntity(
    val name: String,
    val primaryPrefix: String,
    val cqZone: Int,
    val ituZone: Int,
    val continent: String,
    val latitude: Double,
    val longitude: Double
)

/**
 * Offline Big CTY (`cty.dat`, AD1C) parser and longest-prefix DXCC entity resolver.
 */
class CtyDatDatabase private constructor(
    private val exactMatches: Map<String, DxccEntity>,
    private val prefixMatches: Map<String, DxccEntity>
) {
    val entityCount: Int get() = prefixMatches.values.map { it.primaryPrefix }.toSet().size

    fun lookup(callsign: String): DxccEntity? {
        val parsed = CallsignParser.parse(callsign)
        val probe = (parsed?.lookupPrefix ?: callsign.trim().uppercase()).uppercase()
        if (probe.isEmpty()) return null

        // 1. Check exact full-call exception first (e.g. =EA9/..., =TO1A)
        exactMatches[callsign.trim().uppercase()]?.let { return it }
        exactMatches[probe]?.let { return it }

        // 2. Longest prefix match
        for (len in probe.length downTo 1) {
            val sub = probe.substring(0, len)
            prefixMatches[sub]?.let { return it }
        }
        return null
    }

    companion object {
        private val OVERRIDE_PATTERN = Regex("([(=\\[<~{].*)$")

        fun loadBundled(): CtyDatDatabase {
            val stream = CtyDatDatabase::class.java.getResourceAsStream("/cty.dat")
                ?: error("Bundled cty.dat resource not found in core-awards")
            return parse(stream)
        }

        fun parse(inputStream: InputStream): CtyDatDatabase {
            val exact = HashMap<String, DxccEntity>(4096)
            val prefixes = HashMap<String, DxccEntity>(8192)
            val text = inputStream.bufferedReader(Charsets.UTF_8).readText()

            var currentEntity: DxccEntity? = null
            val aliasBuffer = StringBuilder()

            fun flushAliases() {
                val ent = currentEntity ?: return
                val rawAliases = aliasBuffer.toString().trim().removeSuffix(";")
                if (rawAliases.isNotEmpty()) {
                    for (token in rawAliases.split(',')) {
                        val cleaned = token.trim()
                        if (cleaned.isEmpty()) continue
                        val isExact = cleaned.startsWith("=")
                        val withoutEq = if (isExact) cleaned.substring(1) else cleaned
                        val overrideCq = Regex("\\((\\d+)\\)").find(withoutEq)?.groupValues?.get(1)?.toIntOrNull()
                        val overrideItu = Regex("\\[(\\d+)]").find(withoutEq)?.groupValues?.get(1)?.toIntOrNull()
                        val key = withoutEq.replace(Regex("[(\\[<{~].*$"), "").trim().uppercase()
                        if (key.isEmpty()) continue
                        val resolved = if (overrideCq != null || overrideItu != null) {
                            ent.copy(
                                cqZone = overrideCq ?: ent.cqZone,
                                ituZone = overrideItu ?: ent.ituZone
                            )
                        } else {
                            ent
                        }
                        if (isExact) {
                            exact[key] = resolved
                        } else {
                            prefixes[key] = resolved
                        }
                    }
                }
                aliasBuffer.clear()
            }

            for (rawLine in text.lineSequence()) {
                if (rawLine.isBlank()) continue
                if (!rawLine[0].isWhitespace() && rawLine.contains(':')) {
                    flushAliases()
                    val cols = rawLine.split(':')
                    if (cols.size >= 8) {
                        val name = cols[0].trim()
                        val cq = cols[1].trim().toIntOrNull() ?: 0
                        val itu = cols[2].trim().toIntOrNull() ?: 0
                        val cont = cols[3].trim()
                        val lat = cols[4].trim().toDoubleOrNull() ?: 0.0
                        // Note: cty.dat stores West longitude as positive -> negate to standard East-positive!
                        val lon = -(cols[5].trim().toDoubleOrNull() ?: 0.0)
                        val primary = cols[7].trim().removePrefix("*").uppercase()
                        currentEntity = DxccEntity(
                            name = name,
                            primaryPrefix = primary,
                            cqZone = cq,
                            ituZone = itu,
                            continent = cont,
                            latitude = lat,
                            longitude = lon
                        )
                        if (primary.isNotEmpty()) {
                            prefixes[primary] = currentEntity
                        }
                    }
                } else {
                    aliasBuffer.append(rawLine.trim())
                }
            }
            flushAliases()
            return CtyDatDatabase(exact, prefixes)
        }
    }
}

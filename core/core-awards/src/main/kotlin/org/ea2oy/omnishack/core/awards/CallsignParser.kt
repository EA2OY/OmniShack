package org.ea2oy.omnishack.core.awards

/**
 * Compound amateur radio callsign parser inspired by ham2k/lib-callsigns (MIT).
 * Cleanly resolves portable/mobile/QRP modifiers and CEPT prefix overrides (e.g. EA2OY/P, F/EA2OY/P, EA8/DL1ABC).
 */
data class ParsedCallsign(
    val raw: String,
    val baseCall: String,
    val lookupPrefix: String,
    val modifiers: List<String>,
    val isPortable: Boolean,
    val isMobile: Boolean,
    val isMaritimeMobile: Boolean,
    val isQrp: Boolean
)

object CallsignParser {
    private val KNOWN_SUFFIX_MODIFIERS = setOf(
        "P", "M", "MM", "AM", "QRP", "QRPP", "A", "B", "LH", "R", "T", "KT", "AG", "AE"
    )
    private val BASIC_CALL_REGEX = Regex("^[A-Z0-9]{1,3}[0-9][A-Z0-9]{0,4}$")

    fun parse(input: String): ParsedCallsign? {
        val clean = input.trim().uppercase()
        if (clean.length < 3 || clean.contains(' ')) return null

        val parts = clean.split('/').filter { it.isNotBlank() }
        if (parts.isEmpty()) return null

        if (parts.size == 1) {
            val base = parts[0]
            if (!BASIC_CALL_REGEX.matches(base)) return null
            return ParsedCallsign(
                raw = clean,
                baseCall = base,
                lookupPrefix = base,
                modifiers = emptyList(),
                isPortable = false,
                isMobile = false,
                isMaritimeMobile = false,
                isQrp = false
            )
        }

        val modifiers = mutableListOf<String>()
        val nonModifiers = mutableListOf<String>()

        for (p in parts) {
            if (p in KNOWN_SUFFIX_MODIFIERS) {
                modifiers.add(p)
            } else {
                nonModifiers.add(p)
            }
        }

        val baseCall: String
        val lookupPrefix: String

        when (nonModifiers.size) {
            0 -> return null
            1 -> {
                baseCall = nonModifiers[0]
                lookupPrefix = baseCall
            }
            else -> {
                // Two non-modifier parts: e.g. EA2/K1ABC (prefix override / home call) or K1ABC/EA8
                val first = nonModifiers[0]
                val second = nonModifiers[1]
                val firstLooksLikeFullCall = first.length >= 4 && first.any { it.isDigit() } && first.last().isLetter()
                val secondLooksLikeFullCall = second.length >= 4 && second.any { it.isDigit() } && second.last().isLetter()

                if (!firstLooksLikeFullCall && secondLooksLikeFullCall) {
                    // e.g. F/EA2OY, EA8/DL1ABC
                    baseCall = second
                    lookupPrefix = first
                } else if (firstLooksLikeFullCall && !secondLooksLikeFullCall) {
                    // e.g. EA2OY/6, W1AW/KH6
                    baseCall = first
                    lookupPrefix = if (second.length == 1 && second[0].isDigit()) {
                        // Replace call area digit in baseCall
                        replaceAreaDigit(first, second[0])
                    } else {
                        second
                    }
                } else {
                    // Both look like calls (e.g. EA2/K1ABC): shorter prefix precedes full call
                    if (first.length <= second.length) {
                        baseCall = second
                        lookupPrefix = first
                    } else {
                        baseCall = first
                        lookupPrefix = second
                    }
                }
            }
        }

        return ParsedCallsign(
            raw = clean,
            baseCall = baseCall,
            lookupPrefix = lookupPrefix,
            modifiers = modifiers,
            isPortable = "P" in modifiers,
            isMobile = "M" in modifiers,
            isMaritimeMobile = "MM" in modifiers,
            isQrp = "QRP" in modifiers || "QRPP" in modifiers
        )
    }

    private fun replaceAreaDigit(call: String, newDigit: Char): String {
        val idx = call.indexOfLast { it.isDigit() }
        return if (idx >= 0) call.substring(0, idx) + newDigit + call.substring(idx + 1) else call
    }
}

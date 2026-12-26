package org.ea2oy.omnishack.modes.ft

/**
 * Clean-room off-grid FT8 self-spotting frame generator compatible with public SOTAmat / FT8-skimmer
 * command conventions (strictly zero code copied from unlicensed repositories — ADR-001).
 *
 * Allows POTA/SOTA/LLOTA activators on summits or beaches with zero cellular coverage to emit a
 * valid 13-character FT8 free-text trigger frame heard by PSKReporter/RBN skimmers.
 */
object SotamatFrameEncoder {

    const val FT8_MAX_FREE_TEXT_LEN = 13

    enum class OffGridAction(val code: String) {
        SELF_SPOT("S"),
        ALERT("A"),
        SMS_GATEWAY("M")
    }

    /**
     * Builds a compact FT8 free-text message (<=13 chars, legal FT8 alphabet: A-Z 0-9 + - . / ? space).
     * Example: "STM EA2OY S1" or "POTA ES0123"
     */
    fun buildCompactCommandFrame(
        myCallsign: String,
        action: OffGridAction = OffGridAction.SELF_SPOT,
        presetSlot1To99: Int = 1
    ): String {
        val cleanCall = myCallsign.trim().uppercase()
            .substringBefore('/')
            .filter { it in 'A'..'Z' || it in '0'..'9' }
            .take(6)
        val slot = presetSlot1To99.coerceIn(1, 99)
        val raw = "STM $cleanCall ${action.code}$slot"
        return sanitizeForFt8FreeText(raw)
    }

    /**
     * Builds an explicit POTA/SOTA/LLOTA reference free-text beacon (<=13 chars) for skimmers/hunters.
     */
    fun buildPortableReferenceBeacon(programTag: String, reference: String): String {
        val prog = programTag.trim().uppercase().take(4)
        val ref = reference.trim().uppercase().replace(" ", "")
        val combined = "$prog $ref"
        return sanitizeForFt8FreeText(combined)
    }

    fun sanitizeForFt8FreeText(input: String): String {
        val allowed = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ +-./?"
        return input.uppercase()
            .filter { it in allowed }
            .trim()
            .take(FT8_MAX_FREE_TEXT_LEN)
    }

    fun isValidFt8FreeText(text: String): Boolean {
        if (text.isEmpty() || text.length > FT8_MAX_FREE_TEXT_LEN) return false
        val allowed = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ +-./?"
        return text.all { it in allowed }
    }
}

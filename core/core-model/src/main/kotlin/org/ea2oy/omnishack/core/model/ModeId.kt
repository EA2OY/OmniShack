package org.ea2oy.omnishack.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ModeCategory {
    WEAK_SIGNAL,
    CHAT,
    KEYBOARD_HF,
    IMAGE,
    VOICE,
    PACKET
}

/**
 * Digital and voice operating modes supported by OmniShack, with strict ADIF 3.1.4+ MODE/SUBMODE mapping.
 */
@Serializable
enum class ModeId(
    val displayName: String,
    val category: ModeCategory,
    val adifMode: String,
    val adifSubmode: String? = null,
    val cycleDurationMs: Long = 0L,
    val nominalBandwidthHz: Int = 50,
    val requiresTimeSync: Boolean = false,
    val maxClockErrorMs: Int = 1000
) {
    FT8("FT8", ModeCategory.WEAK_SIGNAL, "FT8", null, 15_000L, 50, true, 400),
    FT4("FT4", ModeCategory.WEAK_SIGNAL, "MFSK", "FT4", 7_500L, 90, true, 250),
    FT2("FT2", ModeCategory.WEAK_SIGNAL, "MFSK", "FT2", 3_800L, 160, true, 50),
    WSPR("WSPR", ModeCategory.WEAK_SIGNAL, "MFSK", "WSPR", 120_000L, 6, true, 1000),
    JS8("JS8", ModeCategory.CHAT, "MFSK", "JS8", 15_000L, 50, true, 500),
    PSK31("PSK31", ModeCategory.KEYBOARD_HF, "PSK", "PSK31", 0L, 31, false),
    PSK63("PSK63", ModeCategory.KEYBOARD_HF, "PSK", "PSK63", 0L, 63, false),
    RTTY("RTTY", ModeCategory.KEYBOARD_HF, "RTTY", null, 0L, 170, false),
    CW("CW", ModeCategory.KEYBOARD_HF, "CW", null, 0L, 100, false),
    OLIVIA("Olivia", ModeCategory.KEYBOARD_HF, "OLIVIA", "OLIVIA 8/250", 0L, 250, false),
    NAVTEX("NAVTEX", ModeCategory.KEYBOARD_HF, "TOR", "AMTORFEC", 0L, 170, false),
    SSTV("SSTV", ModeCategory.IMAGE, "SSTV", null, 0L, 2400, false),
    VOICE_KEYER("Voice Keyer (SSB)", ModeCategory.VOICE, "SSB", "USB", 0L, 2700, false),
    FREEDV("FreeDV / RADE", ModeCategory.VOICE, "DIGITALVOICE", "FREEDV", 0L, 1600, false),
    FREEDATA("FreeDATA", ModeCategory.CHAT, "MFSK", "FREEDATA", 0L, 1700, false),
    RATTLEGRAM("Rattlegram", ModeCategory.PACKET, "MFSK", "RATTLEGRAM", 0L, 1600, false),
    APRS("APRS / Packet", ModeCategory.PACKET, "PKT", null, 0L, 2400, false);

    companion object {
        fun fromAdif(mode: String, submode: String?): ModeId? {
            val m = mode.trim().uppercase()
            val s = submode?.trim()?.uppercase()
            if (s != null) {
                entries.firstOrNull { it.adifSubmode?.uppercase() == s }?.let { return it }
            }
            return entries.firstOrNull { it.adifMode.uppercase() == m }
        }
    }
}

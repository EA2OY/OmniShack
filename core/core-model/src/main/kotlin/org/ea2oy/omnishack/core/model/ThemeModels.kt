package org.ea2oy.omnishack.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SMeterStyle(val displayName: String) {
    ICOM_SEGMENTED("Barra Icom"),
    YAESU_ANALOG_ARC("Arco Analógico Yaesu"),
    KENWOOD_LAB_DUAL("Laboratorio Kenwood")
}

/**
 * The 7 switchable OmniShack Transceiver Console Skins & Field Themes:
 * - 3 Flagship Manufacturer Consoles: Icom (IC-7300/7610/7760), Yaesu (FTX-1/FT-710/FTDX10/101), Kenwood (TS-890/TS-990)
 * - 4 Field/Accessibility Themes: AMOLED Dark, Daylight Light, Pure Sun High-Contrast, Red Night Scotopic.
 */
@Serializable
enum class OmniThemeMode(
    val displayName: String,
    val defaultMeterStyle: SMeterStyle = SMeterStyle.ICOM_SEGMENTED
) {
    ICOM_CONSOLE("Icom IC-7300 / 7610", SMeterStyle.ICOM_SEGMENTED),
    YAESU_FTDX_CONSOLE("Yaesu FTX-1 / FTDX10", SMeterStyle.YAESU_ANALOG_ARC),
    KENWOOD_TS990_CONSOLE("Kenwood TS-890 / 990", SMeterStyle.KENWOOD_LAB_DUAL),
    AMOLED_DARK("Oscuro AMOLED", SMeterStyle.ICOM_SEGMENTED),
    LIGHT("Claro", SMeterStyle.ICOM_SEGMENTED),
    PURE_SUN_CONTRAST("Sol Alto Contraste", SMeterStyle.KENWOOD_LAB_DUAL),
    RED_NIGHT("Rojo Nocturno", SMeterStyle.ICOM_SEGMENTED)
}

@Serializable
enum class ExperienceLevel {
    BASIC,
    EXPERT
}

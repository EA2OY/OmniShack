package org.ea2oy.omnishack.core.model

import kotlinx.serialization.Serializable

/**
 * The 5 official themes of OmniShack (ADR-008 & ADR-011).
 */
@Serializable
enum class OmniThemeMode(val displayName: String) {
    ICOM_CONSOLE("Consola Icom"),
    AMOLED_DARK("Oscuro AMOLED"),
    LIGHT("Claro"),
    PURE_SUN_CONTRAST("Sol Alto Contraste"),
    RED_NIGHT("Rojo Nocturno")
}

@Serializable
enum class ExperienceLevel {
    BASIC,
    EXPERT
}

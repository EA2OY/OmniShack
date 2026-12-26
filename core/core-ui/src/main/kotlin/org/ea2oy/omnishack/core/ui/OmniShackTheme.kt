package org.ea2oy.omnishack.core.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import org.ea2oy.omnishack.core.model.OmniThemeMode

/**
 * 5 official OmniShack themes (ADR-008 & ADR-011):
 * - ICOM_CONSOLE: IC-7300 / Fénix inspired deep blue-black + crisp cyan/amber instrument contrast
 * - AMOLED_DARK: True #000000 battery-saving OLED theme
 * - LIGHT: Clean daytime theme
 * - PURE_SUN_CONTRAST: Stark white/black zero-gray palette for direct sunlight in POTA/SOTA
 * - RED_NIGHT: Night-vision preserving monochrome red/black palette
 */
private val IcomConsoleColors = darkColorScheme(
    primary = Color(0xFF38BDF8),        // Crisp Icom cyan
    onPrimary = Color(0xFF001E2E),
    primaryContainer = Color(0xFF0B3553),
    onPrimaryContainer = Color(0xFFD0F0FF),
    secondary = Color(0xFFF59E0B),      // Instrument amber (TX / S9+)
    onSecondary = Color(0xFF2B1700),
    secondaryContainer = Color(0xFF422800),
    onSecondaryContainer = Color(0xFFFFE1B0),
    tertiary = Color(0xFF22C55E),       // RX / CQ green
    onTertiary = Color(0xFF00210B),
    background = Color(0xFF070E18),     // Deep navy-black console
    onBackground = Color(0xFFE6F1FF),
    surface = Color(0xFF0D1726),
    onSurface = Color(0xFFE6F1FF),
    surfaceVariant = Color(0xFF15253B),
    onSurfaceVariant = Color(0xFF9FB7D4),
    error = Color(0xFFFF4D4F),
    onError = Color(0xFFFFFFFF)
)

private val AmoledDarkColors = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF001B3D),
    primaryContainer = Color(0xFF102A4C),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF002114),
    tertiary = Color(0xFFFBBF24),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF090D12),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF141B24),
    onSurfaceVariant = Color(0xFF94A3B8),
    error = Color(0xFFEF4444),
    onError = Color(0xFFFFFFFF)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0369A1),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFFD97706),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF15803D),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF334155),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF)
)

private val PureSunContrastColors = lightColorScheme(
    primary = Color(0xFF000000),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE5E5E5),
    onPrimaryContainer = Color(0xFF000000),
    secondary = Color(0xFF0044CC),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF006600),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFEEEEEE),
    onSurfaceVariant = Color(0xFF000000),
    error = Color(0xFFCC0000),
    onError = Color(0xFFFFFFFF)
)

private val RedNightColors = darkColorScheme(
    primary = Color(0xFFFF3B30),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF3B0808),
    onPrimaryContainer = Color(0xFFFF8A80),
    secondary = Color(0xFFD32F2F),
    onSecondary = Color(0xFF000000),
    tertiary = Color(0xFFFF6E40),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFF5252),
    surface = Color(0xFF0D0000),
    onSurface = Color(0xFFFF5252),
    surfaceVariant = Color(0xFF1F0505),
    onSurfaceVariant = Color(0xFFCC3333),
    error = Color(0xFFFF1744),
    onError = Color(0xFF000000)
)

fun colorSchemeFor(mode: OmniThemeMode): ColorScheme = when (mode) {
    OmniThemeMode.ICOM_CONSOLE -> IcomConsoleColors
    OmniThemeMode.AMOLED_DARK -> AmoledDarkColors
    OmniThemeMode.LIGHT -> LightColors
    OmniThemeMode.PURE_SUN_CONTRAST -> PureSunContrastColors
    OmniThemeMode.RED_NIGHT -> RedNightColors
}

@Composable
fun OmniShackTheme(
    themeMode: OmniThemeMode = OmniThemeMode.ICOM_CONSOLE,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = colorSchemeFor(themeMode),
        content = content
    )
}

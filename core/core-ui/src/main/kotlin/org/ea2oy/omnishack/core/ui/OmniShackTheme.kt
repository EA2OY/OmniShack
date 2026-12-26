package org.ea2oy.omnishack.core.ui

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.ea2oy.omnishack.core.model.OmniThemeMode

/**
 * Semantic Radio Instrument Colors synced across all 5 OmniShack themes (Carbon HMI Redesign §3.1).
 * Eliminates hardcoded RGB values so RED_NIGHT preserves scotopic vision and PURE_SUN stays readable in direct sun.
 */
@Immutable
data class OmniRadioSemanticColors(
    val bgCanvas: Color,
    val surfacePanel: Color,
    val surfaceElevated: Color,
    val borderHairline: Color,
    val vfoPrimaryText: Color,
    val vfoAccentCyan: Color,
    val txActiveRed: Color,
    val txArmedAmber: Color,
    val rxGreen: Color,
    val cqBg: Color,
    val cqAccent: Color,
    val directedBg: Color,
    val directedAccent: Color,
    val newDxccBg: Color,
    val newDxccAccent: Color,
    val portableBg: Color,
    val portableAccent: Color,
    val workedBeforeText: Color,
    val spectrumFillTop: Color,
    val spectrumPeakLine: Color
)

private val IcomRadioColors = OmniRadioSemanticColors(
    bgCanvas = Color(0xFF040810),
    surfacePanel = Color(0xFF0B1320),
    surfaceElevated = Color(0xFF121F33),
    borderHairline = Color(0xFF1E3350),
    vfoPrimaryText = Color(0xFFF0F7FF),
    vfoAccentCyan = Color(0xFF38BDF8),
    txActiveRed = Color(0xFFEF4444),
    txArmedAmber = Color(0xFFF59E0B),
    rxGreen = Color(0xFF22C55E),
    cqBg = Color(0xFF092E1E),
    cqAccent = Color(0xFF22C55E),
    directedBg = Color(0xFF3B0D11),
    directedAccent = Color(0xFFFCA5A5),
    newDxccBg = Color(0xFF2E1045),
    newDxccAccent = Color(0xFFE879F9),
    portableBg = Color(0xFF0F2942),
    portableAccent = Color(0xFF38BDF8),
    workedBeforeText = Color(0xFF526A87),
    spectrumFillTop = Color(0xFF38BDF8),
    spectrumPeakLine = Color(0xFFF59E0B)
)

private val AmoledRadioColors = IcomRadioColors.copy(
    bgCanvas = Color(0xFF000000),
    surfacePanel = Color(0xFF070A0F),
    surfaceElevated = Color(0xFF101620),
    borderHairline = Color(0xFF1E293B),
    vfoPrimaryText = Color(0xFFFFFFFF),
    vfoAccentCyan = Color(0xFF60A5FA),
    cqBg = Color(0xFF062417),
    cqAccent = Color(0xFF34D399)
)

/** Signature Yaesu FTX-1 / FT-710 / FTDX10 / FTDX101 Obsidian + Amber-Orange + Sapphire Console */
private val YaesuFtdxRadioColors = OmniRadioSemanticColors(
    bgCanvas = Color(0xFF050508),
    surfacePanel = Color(0xFF0E1016),
    surfaceElevated = Color(0xFF181C26),
    borderHairline = Color(0xFF2D3548),
    vfoPrimaryText = Color(0xFFFFFFFF),
    vfoAccentCyan = Color(0xFFFF9E1B), // Iconic Yaesu amber-orange VFO/mode accent
    txActiveRed = Color(0xFFFF2E3B),
    txArmedAmber = Color(0xFFFFB703),
    rxGreen = Color(0xFF00E676),
    cqBg = Color(0xFF0D2B1F),
    cqAccent = Color(0xFF00E676),
    directedBg = Color(0xFF3D0C14),
    directedAccent = Color(0xFFFF6B7A),
    newDxccBg = Color(0xFF2B1945),
    newDxccAccent = Color(0xFFC084FC),
    portableBg = Color(0xFF102447),
    portableAccent = Color(0xFF60A5FA),
    workedBeforeText = Color(0xFF6B7280),
    spectrumFillTop = Color(0xFF3B82F6), // Sapphire blue 3D-DSS fill
    spectrumPeakLine = Color(0xFFFF9E1B)  // Warm orange-gold peak trace
)

/** Signature Kenwood TS-890S / TS-990S Charcoal-Graphite + Warm Gold + Emerald Lab Console */
private val KenwoodTs990RadioColors = OmniRadioSemanticColors(
    bgCanvas = Color(0xFF0A0D10),
    surfacePanel = Color(0xFF13181F),
    surfaceElevated = Color(0xFF1C232D),
    borderHairline = Color(0xFF334150),
    vfoPrimaryText = Color(0xFFFDF6E3), // Phosphor warm white VFO
    vfoAccentCyan = Color(0xFFF5C438),  // Iconic Kenwood warm amber-gold
    txActiveRed = Color(0xFFEF4444),
    txArmedAmber = Color(0xFFF59E0B),
    rxGreen = Color(0xFF10B981),        // Emerald studio green
    cqBg = Color(0xFF0A2E23),
    cqAccent = Color(0xFF10B981),
    directedBg = Color(0xFF3A1215),
    directedAccent = Color(0xFFFCA5A5),
    newDxccBg = Color(0xFF33270B),
    newDxccAccent = Color(0xFFF5C438),
    portableBg = Color(0xFF122830),
    portableAccent = Color(0xFF2DD4BF),
    workedBeforeText = Color(0xFF64748B),
    spectrumFillTop = Color(0xFF10B981), // Emerald phosphor spectrum
    spectrumPeakLine = Color(0xFFF5C438) // Gold peak hold
)

private val LightRadioColors = OmniRadioSemanticColors(
    bgCanvas = Color(0xFFF1F5F9),
    surfacePanel = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFE2E8F0),
    borderHairline = Color(0xFFCBD5E1),
    vfoPrimaryText = Color(0xFF0F172A),
    vfoAccentCyan = Color(0xFF0284C7),
    txActiveRed = Color(0xFFDC2626),
    txArmedAmber = Color(0xFFD97706),
    rxGreen = Color(0xFF15803D),
    cqBg = Color(0xFFDCFCE7),
    cqAccent = Color(0xFF15803D),
    directedBg = Color(0xFFFEE2E2),
    directedAccent = Color(0xFFB91C1C),
    newDxccBg = Color(0xFFFAE8FF),
    newDxccAccent = Color(0xFF86198F),
    portableBg = Color(0xFFE0F2FE),
    portableAccent = Color(0xFF0369A1),
    workedBeforeText = Color(0xFF64748B),
    spectrumFillTop = Color(0xFF0284C7),
    spectrumPeakLine = Color(0xFFD97706)
)

private val PureSunRadioColors = OmniRadioSemanticColors(
    bgCanvas = Color(0xFFFFFFFF),
    surfacePanel = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF0F0F0),
    borderHairline = Color(0xFF000000),
    vfoPrimaryText = Color(0xFF000000),
    vfoAccentCyan = Color(0xFF0033AA),
    txActiveRed = Color(0xFFCC0000),
    txArmedAmber = Color(0xFF994400),
    rxGreen = Color(0xFF006600),
    cqBg = Color(0xFFE6FFE6),
    cqAccent = Color(0xFF005500),
    directedBg = Color(0xFF000000),
    directedAccent = Color(0xFFFFFFFF),
    newDxccBg = Color(0xFFFFF0CC),
    newDxccAccent = Color(0xFF660066),
    portableBg = Color(0xFFE6F0FF),
    portableAccent = Color(0xFF002288),
    workedBeforeText = Color(0xFF555555),
    spectrumFillTop = Color(0xFF0033AA),
    spectrumPeakLine = Color(0xFFCC0000)
)

private val RedNightRadioColors = OmniRadioSemanticColors(
    bgCanvas = Color(0xFF000000),
    surfacePanel = Color(0xFF0C0000),
    surfaceElevated = Color(0xFF180303),
    borderHairline = Color(0xFF3D0A0A),
    vfoPrimaryText = Color(0xFFFF4D4D),
    vfoAccentCyan = Color(0xFFFF5252),
    txActiveRed = Color(0xFFFF1744),
    txArmedAmber = Color(0xFFCC3300),
    rxGreen = Color(0xFFFF6E40),
    cqBg = Color(0xFF1F0404),
    cqAccent = Color(0xFFFF6E40),
    directedBg = Color(0xFF380000),
    directedAccent = Color(0xFFFF8A80),
    newDxccBg = Color(0xFF260505),
    newDxccAccent = Color(0xFFFF5252),
    portableBg = Color(0xFF1A0505),
    portableAccent = Color(0xFFDD2C00),
    workedBeforeText = Color(0xFF7A1C1C),
    spectrumFillTop = Color(0xFFFF3B30),
    spectrumPeakLine = Color(0xFFFF8A80)
)

val LocalOmniRadioColors = staticCompositionLocalOf { IcomRadioColors }

/**
 * Tabular + slashed-zero instrument typography so live readouts never jitter horizontally.
 */
object OmniInstrumentTextStyles {
    val vfoMhz = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum, zero"
    )
    val vfoSubHz = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        fontFeatureSettings = "tnum, zero"
    )
    val telemetry = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        fontFeatureSettings = "tnum, zero"
    )
    val callsign = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 15.sp,
        fontFeatureSettings = "tnum, zero"
    )
    val microLabel = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        letterSpacing = 0.5.sp
    )
}

object OmniHaptics {
    fun tick(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun confirm(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    fun reject(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
}

private val IcomConsoleColors = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF001E2E),
    primaryContainer = Color(0xFF0B3553),
    onPrimaryContainer = Color(0xFFD0F0FF),
    secondary = Color(0xFFF59E0B),
    onSecondary = Color(0xFF2B1700),
    secondaryContainer = Color(0xFF422800),
    onSecondaryContainer = Color(0xFFFFE1B0),
    tertiary = Color(0xFF22C55E),
    onTertiary = Color(0xFF00210B),
    background = Color(0xFF040810),
    onBackground = Color(0xFFF0F7FF),
    surface = Color(0xFF0B1320),
    onSurface = Color(0xFFF0F7FF),
    surfaceVariant = Color(0xFF121F33),
    onSurfaceVariant = Color(0xFF9FB7D4),
    error = Color(0xFFEF4444),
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
    surface = Color(0xFF070A0F),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF101620),
    onSurfaceVariant = Color(0xFF94A3B8),
    error = Color(0xFFEF4444),
    onError = Color(0xFFFFFFFF)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFFD97706),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF15803D),
    background = Color(0xFFF1F5F9),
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
    secondary = Color(0xFF0033AA),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF006600),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFF0F0F0),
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
    onBackground = Color(0xFFFF4D4D),
    surface = Color(0xFF0C0000),
    onSurface = Color(0xFFFF4D4D),
    surfaceVariant = Color(0xFF180303),
    onSurfaceVariant = Color(0xFFCC3333),
    error = Color(0xFFFF1744),
    onError = Color(0xFF000000)
)

private val OmniTypography = Typography(
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFeatureSettings = "tnum"),
    bodyMedium = TextStyle(fontSize = 13.sp, fontFeatureSettings = "tnum"),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 11.sp, fontFeatureSettings = "tnum")
)

private val YaesuFtdxColors = darkColorScheme(
    primary = Color(0xFFFF9E1B),
    onPrimary = Color(0xFF1A0D00),
    primaryContainer = Color(0xFF472700),
    onPrimaryContainer = Color(0xFFFFE4BE),
    secondary = Color(0xFF3B82F6),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF142B52),
    onSecondaryContainer = Color(0xFFD6E6FF),
    tertiary = Color(0xFF00E676),
    onTertiary = Color(0xFF00210D),
    background = Color(0xFF050508),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF0E1016),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF181C26),
    onSurfaceVariant = Color(0xFFB3BDD0),
    error = Color(0xFFFF2E3B),
    onError = Color(0xFFFFFFFF)
)

private val KenwoodTs990Colors = darkColorScheme(
    primary = Color(0xFFF5C438),
    onPrimary = Color(0xFF1C1400),
    primaryContainer = Color(0xFF3F3108),
    onPrimaryContainer = Color(0xFFFFF0C2),
    secondary = Color(0xFF10B981),
    onSecondary = Color(0xFF002116),
    secondaryContainer = Color(0xFF0A3326),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = Color(0xFF2DD4BF),
    onTertiary = Color(0xFF00201D),
    background = Color(0xFF0A0D10),
    onBackground = Color(0xFFFDF6E3),
    surface = Color(0xFF13181F),
    onSurface = Color(0xFFFDF6E3),
    surfaceVariant = Color(0xFF1C232D),
    onSurfaceVariant = Color(0xFF9FB0C2),
    error = Color(0xFFEF4444),
    onError = Color(0xFFFFFFFF)
)

fun colorSchemeFor(mode: OmniThemeMode): ColorScheme = when (mode) {
    OmniThemeMode.ICOM_CONSOLE -> IcomConsoleColors
    OmniThemeMode.YAESU_FTDX_CONSOLE -> YaesuFtdxColors
    OmniThemeMode.KENWOOD_TS990_CONSOLE -> KenwoodTs990Colors
    OmniThemeMode.AMOLED_DARK -> AmoledDarkColors
    OmniThemeMode.LIGHT -> LightColors
    OmniThemeMode.PURE_SUN_CONTRAST -> PureSunContrastColors
    OmniThemeMode.RED_NIGHT -> RedNightColors
}

fun radioColorsFor(mode: OmniThemeMode): OmniRadioSemanticColors = when (mode) {
    OmniThemeMode.ICOM_CONSOLE -> IcomRadioColors
    OmniThemeMode.YAESU_FTDX_CONSOLE -> YaesuFtdxRadioColors
    OmniThemeMode.KENWOOD_TS990_CONSOLE -> KenwoodTs990RadioColors
    OmniThemeMode.AMOLED_DARK -> AmoledRadioColors
    OmniThemeMode.LIGHT -> LightRadioColors
    OmniThemeMode.PURE_SUN_CONTRAST -> PureSunRadioColors
    OmniThemeMode.RED_NIGHT -> RedNightRadioColors
}

@Composable
fun OmniShackTheme(
    themeMode: OmniThemeMode = OmniThemeMode.ICOM_CONSOLE,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalOmniRadioColors provides radioColorsFor(themeMode)) {
        MaterialTheme(
            colorScheme = colorSchemeFor(themeMode),
            typography = OmniTypography,
            content = content
        )
    }
}

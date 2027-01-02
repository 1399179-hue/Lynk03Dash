package com.lynk03.dash.ui.theme

import androidx.compose.ui.graphics.Color
import com.lynk03.dash.data.DashThemeMode

data class DashPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val dialFace: Color,
    val border: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val needleColor: Color,
    val warning: Color,
    val danger: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val onPrimaryAccent: Color,
    val isLight: Boolean,
    val stripeColors: List<Color> = emptyList(),
)

/**
 * Curated 3-theme daylight white-series palette (zero dark themes) tuned for crisp contrast
 * on the Lynk & Co 03 (`CS11_A4`) center display.
 */
fun paletteFor(mode: DashThemeMode): DashPalette = when (mode) {
    // 1. Classic ceramic pure white dial + Guards Red needle (default)
    DashThemeMode.PORSCHE_WHITE -> DashPalette(
        background = Color(0xFFF1F3F6),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFE7EBF1),
        dialFace = Color(0xFFFFFFFF),
        border = Color(0xFFCBD2DD),
        primaryAccent = Color(0xFFD91E18),
        secondaryAccent = Color(0xFF1F2937),
        needleColor = Color(0xFFDC2626),
        warning = Color(0xFFD97706),
        danger = Color(0xFFDC2626),
        textPrimary = Color(0xFF0F172A),
        textMuted = Color(0xFF475569),
        onPrimaryAccent = Color.White,
        isLight = true,
    )
    // 2. Touring monochrome: pearl white dial + jet-black precision needle
    DashThemeMode.WHITE_BLACK_CLASSIC -> DashPalette(
        background = Color(0xFFF4F6F9),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFE9EDF3),
        dialFace = Color(0xFFFFFFFF),
        border = Color(0xFFCBD5E1),
        primaryAccent = Color(0xFF0F172A),
        secondaryAccent = Color(0xFF334155),
        needleColor = Color(0xFF0F172A),
        warning = Color(0xFFD97706),
        danger = Color(0xFFDC2626),
        textPrimary = Color(0xFF0F172A),
        textMuted = Color(0xFF475569),
        onPrimaryAccent = Color.White,
        isLight = true,
    )
    // 3. Glacier porcelain white sport cockpit + cobalt/ice-blue needle & accents
    DashThemeMode.WHITE_BLUE_SPORT -> DashPalette(
        background = Color(0xFFEEF4FA),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFE0ECF7),
        dialFace = Color(0xFFFFFFFF),
        border = Color(0xFFBDD0E6),
        primaryAccent = Color(0xFF0284C7),
        secondaryAccent = Color(0xFF1D4ED8),
        needleColor = Color(0xFF0369A1),
        warning = Color(0xFFD97706),
        danger = Color(0xFFDC2626),
        textPrimary = Color(0xFF0C1A2B),
        textMuted = Color(0xFF48627E),
        onPrimaryAccent = Color.White,
        isLight = true,
        stripeColors = listOf(Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFF1D4ED8)),
    )
}

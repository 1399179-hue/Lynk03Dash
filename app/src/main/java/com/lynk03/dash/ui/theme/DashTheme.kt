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
)

fun paletteFor(mode: DashThemeMode): DashPalette = when (mode) {
    // Community #1 classic motorsport favorite: Porsche Guards-Red needle on ceramic white dial.
    DashThemeMode.PORSCHE_WHITE -> DashPalette(
        background = Color(0xFFF1F3F6),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFE7EBF1),
        dialFace = Color(0xFFFFFFFF),
        border = Color(0xFFCBD2DD),
        primaryAccent = Color(0xFFD91E18), // Guards Red
        secondaryAccent = Color(0xFF1F2937), // Graphite / Black
        needleColor = Color(0xFFDC2626),
        warning = Color(0xFFD97706),
        danger = Color(0xFFDC2626),
        textPrimary = Color(0xFF0F172A),
        textMuted = Color(0xFF475569),
        onPrimaryAccent = Color.White,
        isLight = true,
    )
    // Pure white dial with precision jet-black needle & subtle red redline zone.
    DashThemeMode.WHITE_BLACK_CLASSIC -> DashPalette(
        background = Color(0xFFF4F6F9),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFE9EDF3),
        dialFace = Color(0xFFFFFFFF),
        border = Color(0xFFCBD5E1),
        primaryAccent = Color(0xFF0F172A), // Jet Black
        secondaryAccent = Color(0xFFDC2626), // Redline Accent
        needleColor = Color(0xFF0F172A),
        warning = Color(0xFFD97706),
        danger = Color(0xFFDC2626),
        textPrimary = Color(0xFF0F172A),
        textMuted = Color(0xFF475569),
        onPrimaryAccent = Color.White,
        isLight = true,
    )
    DashThemeMode.LYNK_SPORT -> DashPalette(
        background = Color(0xFF07090E),
        surface = Color(0xFF111622),
        surfaceElevated = Color(0xFF171E2E),
        dialFace = Color(0xFF0B0F18),
        border = Color(0xFF28324A),
        primaryAccent = Color(0xFFFF3B30),
        secondaryAccent = Color(0xFF38BDF8),
        needleColor = Color(0xFFFF3B30),
        warning = Color(0xFFF59E0B),
        danger = Color(0xFFFF2D55),
        textPrimary = Color(0xFFF8FAFC),
        textMuted = Color(0xFF8B99B5),
        onPrimaryAccent = Color.White,
        isLight = false,
    )
    DashThemeMode.NORDIC_MINIMAL -> DashPalette(
        background = Color(0xFF080D12),
        surface = Color(0xFF101923),
        surfaceElevated = Color(0xFF162230),
        dialFace = Color(0xFF0C141D),
        border = Color(0xFF25374B),
        primaryAccent = Color(0xFF2DD4BF),
        secondaryAccent = Color(0xFF60A5FA),
        needleColor = Color(0xFF2DD4BF),
        warning = Color(0xFFFBBF24),
        danger = Color(0xFFFB7185),
        textPrimary = Color(0xFFF1F5F9),
        textMuted = Color(0xFF7FA0BE),
        onPrimaryAccent = Color(0xFF061014),
        isLight = false,
    )
    DashThemeMode.TRACK_TELEMETRY -> DashPalette(
        background = Color(0xFF05070A),
        surface = Color(0xFF0E131B),
        surfaceElevated = Color(0xFF151C28),
        dialFace = Color(0xFF090D14),
        border = Color(0xFF233044),
        primaryAccent = Color(0xFFF97316),
        secondaryAccent = Color(0xFFA3E635),
        needleColor = Color(0xFFF97316),
        warning = Color(0xFFFACC15),
        danger = Color(0xFFEF4444),
        textPrimary = Color(0xFFF8FAFC),
        textMuted = Color(0xFF8CA0B8),
        onPrimaryAccent = Color(0xFF0A0A0A),
        isLight = false,
    )
}
